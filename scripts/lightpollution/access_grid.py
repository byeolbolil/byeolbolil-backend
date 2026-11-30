"""하늘 밝기 격자의 칸마다 차로 닿을 수 있는지를 OpenStreetMap에서 뽑아 앱이 읽는 파일로 만든다.

"더 어두운 가까운 곳 찾기"가 후보를 고를 때 쓴다. 하늘이 어두운 칸은 대개 산 능선이나 바다라서, 일반 도로가
지나는 칸만 후보로 삼는다.

    python access_grid.py <south-korea-latest.osm.pbf> <skyglow_korea.bin.gz> <출력 .bin.gz>

원본은 Geofabrik의 한국 추출본(https://download.geofabrik.de/asia/south-korea.html)이다. 추출본이 남한만 담고
있어서 휴전선 북쪽은 따로 빼지 않아도 된다. Python 3.10 이상에 `osmium`, `numpy`, `scipy`, `shapely`가 있으면 된다.

칸이 후보가 되는 조건
- 일반 도로(CANDIDATE_ROADS)가 지나거나, 일반 도로 가까이에 주차장이나 전망대가 있다.
- 터널과 다리 위, 출입이 막힌 길(access=no, private 등), 자동차전용도로(motorroad=yes)는 세지 않는다.
- 고속도로와 국도(trunk)는 후보 도로가 아니다. 차를 세울 수 없거나 세우기 위험하다.
- 고속도로에 붙은 주차장(휴게소, 졸음쉼터)과 군사 시설 안은 뺀다.
도로의 종류를 이렇게 가른 것은 정책이다. 근거는 docs/SCORING.md의 "더 어두운 가까운 곳" 절에 적었다.

칸마다 적는 것
- 표시: 후보인지, 작은 도로가 지나는지, 주차장이 있는지, 전망대가 있는지
- 대표 지점: 주차장, 전망대, 작은 도로, 큰 도로의 순서로 고른 한 점. 로드뷰와 길찾기가 이 자리에서 열린다
- 도로망 덩어리의 번호: 길로 이어진 칸끼리 같은 번호다. 배를 타야 닿는 섬을 가르는 데 쓴다

도로망이 이어졌는지는 격자 한 칸을 FINE x FINE으로 쪼갠 잔칸(약 90m)으로 본다. 한 길의 이웃한 두 점이 놓인
잔칸을 잇고, 같은 잔칸을 지나는 길은 이어진 것으로 친다. 교차하지 않는 고가도로와 아랫길이 이어진 것으로 잡히지만
둘 다 뭍의 길이라 결과가 달라지지 않는다. 뭍의 길에서 90m 안에 있는 다리 없는 섬은 뭍으로 잡힐 수 있다.

형식(빅엔디언, gzip으로 감쌈)
    4바이트  "SKYA"
    int32    형식 버전 (1)
    int32    줄 수, int32 칸 수
    float64  북쪽 끝 위도, float64 서쪽 끝 경도, float64 칸 간격(도)
    uint8[]  표시. 줄마다 서쪽에서 동쪽으로, 북쪽 줄부터. 0이면 후보가 아니다
    int16[]  도로망 덩어리의 번호. 후보가 아니면 0. 1이 가장 큰 덩어리(뭍)다
    uint8[]  대표 지점이 칸의 북쪽 끝에서 남쪽으로 얼마나 내려와 있는지(칸의 1/256 단위)
    uint8[]  대표 지점이 칸의 서쪽 끝에서 동쪽으로 얼마나 들어와 있는지(같은 단위)
앱에서는 `AccessGrid`가 읽는다.

© OpenStreetMap contributors. 자료는 Open Database License(ODbL) 1.0을 따른다. 이 스크립트가 만든 파일도 OSM에서
파생한 자료이므로 같은 조건으로 쓴다.
"""
import gzip
import struct
import sys

import numpy as np
import osmium
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components
from shapely import STRtree, points, wkb

# 차를 세울 수 있는 길로 보는 종류. 앞의 둘은 큰 도로, 나머지는 작은 도로다
MAIN_ROADS = {"primary", "secondary"}
SMALL_ROADS = {"tertiary", "unclassified", "residential", "living_street"}
CANDIDATE_ROADS = MAIN_ROADS | SMALL_ROADS

# 도로망이 이어졌는지 볼 때 세는 길. 후보가 아닌 길도 길을 잇는다
NETWORK_ROADS = CANDIDATE_ROADS | {
    "motorway", "motorway_link", "trunk", "trunk_link", "primary_link", "secondary_link", "tertiary_link",
    "service", "track", "road",
}
MOTORWAYS = {"motorway", "motorway_link"}
# 주차장과 전망대가 길가에 있다고 볼 때 세는 길. 진입로(service)와 농로(track)만 닿는 곳은 넣지 않는다
PUBLIC_ROADS = CANDIDATE_ROADS | {"trunk", "trunk_link", "primary_link", "secondary_link", "tertiary_link"}

CLOSED_ACCESS = {"no", "private", "military", "permit", "customers", "delivery", "forestry", "agricultural"}

FLAG_CANDIDATE = 1
FLAG_SMALL_ROAD = 2
FLAG_PARKING = 4
FLAG_VIEWPOINT = 8

FINE = 10            # 격자 한 칸을 한 변에 몇 잔칸으로 쪼개는지
NEAR_ROAD = 2        # 주차장과 전망대는 이 잔칸 수(약 200m) 안에 일반 도로가 있어야 한다
NEAR_MOTORWAY = 2    # 이 잔칸 수 안에 고속도로가 있으면 고속도로에 붙은 시설로 본다

# 대표 지점을 고르는 순서. 작을수록 먼저다
RANK_PARKING, RANK_VIEWPOINT, RANK_SMALL, RANK_MAIN = 0, 1, 2, 3


def is_closed(tags) -> bool:
    return any(tags.get(key) in CLOSED_ACCESS for key in ("access", "motor_vehicle", "vehicle"))


def is_on(tags, key: str) -> bool:
    return tags.get(key, "no") != "no"


class Grid:
    def __init__(self, sky_path: str):
        with gzip.open(sky_path) as f:
            header = f.read(40)
        if header[:4] != b"SKYG":
            raise ValueError(f"하늘 밝기 격자 파일이 아닙니다: {sky_path}")
        _, self.rows, self.cols = struct.unpack(">iii", header[4:16])
        self.north, self.west, self.step = struct.unpack(">ddd", header[16:40])
        self.fine_rows = self.rows * FINE
        self.fine_cols = self.cols * FINE
        self.fine_step = self.step / FINE

    def fine_index(self, lat: np.ndarray, lon: np.ndarray):
        """잔칸의 줄과 칸. 격자 밖이면 inside가 거짓이다"""
        row = np.floor((self.north - lat) / self.fine_step).astype(np.int64)
        col = np.floor((lon - self.west) / self.fine_step).astype(np.int64)
        inside = (row >= 0) & (row < self.fine_rows) & (col >= 0) & (col < self.fine_cols)
        return row, col, inside


def dilate(mask: np.ndarray, reach: int) -> np.ndarray:
    """참인 잔칸을 사방으로 reach칸 넓힌다"""
    out = mask.copy()
    for d in range(1, reach + 1):
        out[d:, :] |= mask[:-d, :]
        out[:-d, :] |= mask[d:, :]
    wide = out.copy()
    for d in range(1, reach + 1):
        wide[:, d:] |= out[:, :-d]
        wide[:, :-d] |= out[:, d:]
    return wide


def main(pbf_path: str, sky_path: str, out_path: str) -> None:
    grid = Grid(sky_path)
    fine_shape = (grid.fine_rows, grid.fine_cols)
    public_road = np.zeros(fine_shape, dtype=bool)
    motorway = np.zeros(fine_shape, dtype=bool)
    network = np.zeros(fine_shape, dtype=bool)
    edges_a, edges_b = [], []
    # 대표 지점의 후보: 순위, 위도, 경도
    spots = {RANK_PARKING: [], RANK_VIEWPOINT: [], RANK_SMALL: [], RANK_MAIN: []}
    military = []
    wkb_factory = osmium.geom.WKBFactory()
    counts = {"길": 0, "후보 도로": 0, "주차장": 0, "전망대": 0}

    def way_coords(way):
        lat, lon = [], []
        for node in way.nodes:
            if node.location.valid():
                lat.append(node.lat)
                lon.append(node.lon)
        return np.array(lat), np.array(lon)

    processor = osmium.FileProcessor(pbf_path) \
        .with_locations() \
        .with_areas(osmium.filter.KeyFilter("landuse", "military")) \
        .with_filter(osmium.filter.KeyFilter("highway", "amenity", "tourism", "landuse", "military"))
    for obj in processor:
        tags = obj.tags
        if obj.is_area():
            if tags.get("landuse") == "military" or "military" in tags:
                try:
                    military.append(wkb.loads(wkb_factory.create_multipolygon(obj), hex=True))
                except Exception:  # 닫히지 않은 다각형은 건너뛴다
                    pass
            continue

        parking = tags.get("amenity") == "parking" \
            and tags.get("parking", "surface") not in ("underground", "multi-storey", "rooftop") \
            and not is_closed(tags)
        viewpoint = tags.get("tourism") == "viewpoint" and not is_closed(tags)
        if parking or viewpoint:
            if obj.is_node():
                lat, lon = np.array([obj.lat]), np.array([obj.lon])
            elif obj.is_way():
                lat, lon = way_coords(obj)
            else:
                continue
            if lat.size:
                # 넓이로 그린 주차장은 꼭짓점의 평균을 자리로 삼는다
                spots[RANK_PARKING if parking else RANK_VIEWPOINT].append((lat.mean(), lon.mean()))
                counts["주차장" if parking else "전망대"] += 1
            continue

        if not obj.is_way():
            continue
        kind = tags.get("highway")
        if kind not in NETWORK_ROADS or is_on(tags, "area"):
            continue
        lat, lon = way_coords(obj)
        if lat.size < 2:
            continue
        counts["길"] += 1
        row, col, inside = grid.fine_index(lat, lon)
        cell = row * grid.fine_cols + col
        both = inside[:-1] & inside[1:]
        edges_a.append(cell[:-1][both])
        edges_b.append(cell[1:][both])
        row, col, lat, lon = row[inside], col[inside], lat[inside], lon[inside]
        network[row, col] = True
        if kind in MOTORWAYS:
            motorway[row, col] = True
            continue
        covered = is_on(tags, "tunnel") or is_on(tags, "bridge")
        if kind in PUBLIC_ROADS and not covered:
            public_road[row, col] = True
        if kind in CANDIDATE_ROADS and not covered and not is_closed(tags) and tags.get("motorroad") != "yes":
            counts["후보 도로"] += 1
            spots[RANK_SMALL if kind in SMALL_ROADS else RANK_MAIN].append(np.column_stack([lat, lon]))
    print(", ".join(f"{name} {count}" for name, count in counts.items()), f", 군사 시설 {len(military)}")

    # 도로망 덩어리. 길이 지나는 잔칸끼리만 번호를 다시 매겨 그래프를 작게 만든다
    used = np.flatnonzero(network.ravel())
    a = np.searchsorted(used, np.concatenate(edges_a))
    b = np.searchsorted(used, np.concatenate(edges_b))
    graph = coo_matrix((np.ones(a.size, dtype=np.int8), (a, b)), shape=(used.size, used.size))
    _, labels = connected_components(graph, directed=False)
    component = np.full(grid.fine_rows * grid.fine_cols, -1, dtype=np.int64)
    component[used] = labels
    component = component.reshape(fine_shape)

    near_road = dilate(public_road, NEAR_ROAD)
    near_motorway = dilate(motorway, NEAR_MOTORWAY)
    military_tree = STRtree(military) if military else None

    cells = grid.rows * grid.cols
    best_rank = np.full(cells, 9, dtype=np.int8)
    best_dist = np.full(cells, np.inf)
    best_lat = np.zeros(cells)
    best_lon = np.zeros(cells)
    best_component = np.full(cells, -1, dtype=np.int64)
    flags = np.zeros(cells, dtype=np.uint8)

    for rank, flag in ((RANK_PARKING, FLAG_PARKING), (RANK_VIEWPOINT, FLAG_VIEWPOINT),
                       (RANK_SMALL, FLAG_SMALL_ROAD), (RANK_MAIN, 0)):
        if not spots[rank]:
            continue
        coords = np.array(spots[rank]) if rank in (RANK_PARKING, RANK_VIEWPOINT) else np.concatenate(spots[rank])
        lat, lon = coords[:, 0], coords[:, 1]
        row, col, keep = grid.fine_index(lat, lon)
        row, col, lat, lon = row[keep], col[keep], lat[keep], lon[keep]
        if rank in (RANK_PARKING, RANK_VIEWPOINT):
            keep = near_road[row, col] & ~near_motorway[row, col]
            row, col, lat, lon = row[keep], col[keep], lat[keep], lon[keep]
        if military_tree is not None and lat.size:
            inside_military = np.zeros(lat.size, dtype=bool)
            hit, _ = military_tree.query(points(lon, lat), predicate="within")
            inside_military[hit] = True
            row, col, lat, lon = row[~inside_military], col[~inside_military], lat[~inside_military], \
                lon[~inside_military]

        # 그 자리가 속한 도로망. 주차장과 전망대는 길에서 조금 떨어져 있으므로 둘레에서 찾는다
        comp = component[row, col]
        if rank in (RANK_PARKING, RANK_VIEWPOINT):
            for dr in range(-NEAR_ROAD, NEAR_ROAD + 1):
                for dc in range(-NEAR_ROAD, NEAR_ROAD + 1):
                    r = np.clip(row + dr, 0, grid.fine_rows - 1)
                    c = np.clip(col + dc, 0, grid.fine_cols - 1)
                    around = np.where(public_road[r, c], component[r, c], -1)
                    comp = np.where(comp < 0, around, comp)
        keep = comp >= 0
        row, col, lat, lon, comp = row[keep], col[keep], lat[keep], lon[keep], comp[keep]

        cell = (row // FINE) * grid.cols + (col // FINE)
        center_lat = grid.north - (row // FINE + 0.5) * grid.step
        center_lon = grid.west + (col // FINE + 0.5) * grid.step
        dist = np.hypot(lat - center_lat, (lon - center_lon) * np.cos(np.radians(center_lat)))
        np.bitwise_or.at(flags, cell, np.uint8(FLAG_CANDIDATE | flag))
        # 칸마다 가운데에 가장 가까운 점을 남긴다. 먼 것부터 적어 가까운 것이 마지막에 덮어쓴다
        for i in np.argsort(-dist):
            c = cell[i]
            if rank < best_rank[c] or (rank == best_rank[c] and dist[i] < best_dist[c]):
                best_rank[c], best_dist[c] = rank, dist[i]
                best_lat[c], best_lon[c], best_component[c] = lat[i], lon[i], comp[i]

    candidate = flags > 0
    # 덩어리 번호를 후보 칸이 많은 순서로 다시 매긴다. 1이 뭍이다
    ids, sizes = np.unique(best_component[candidate], return_counts=True)
    order = ids[np.argsort(-sizes)]
    if order.size > 32767:
        raise ValueError(f"도로망 덩어리가 너무 많습니다: {order.size}")
    renumber = {old: new for new, old in enumerate(order, start=1)}
    component_out = np.zeros(cells, dtype=">i2")
    component_out[candidate] = [renumber[old] for old in best_component[candidate]]

    cell_row = np.arange(cells) // grid.cols
    cell_col = np.arange(cells) % grid.cols
    off_y = np.clip(((grid.north - best_lat) / grid.step - cell_row) * 256, 0, 255).astype(np.uint8)
    off_x = np.clip(((best_lon - grid.west) / grid.step - cell_col) * 256, 0, 255).astype(np.uint8)
    off_y[~candidate] = 0
    off_x[~candidate] = 0

    header = b"SKYA" + struct.pack(">iii", 1, grid.rows, grid.cols) \
        + struct.pack(">ddd", grid.north, grid.west, grid.step)
    with gzip.GzipFile(out_path, "wb", mtime=0) as f:
        f.write(header)
        f.write(flags.tobytes())
        f.write(component_out.tobytes())
        f.write(off_y.tobytes())
        f.write(off_x.tobytes())

    sizes = np.sort(sizes)[::-1]
    print(f"후보 {candidate.sum()}칸 / {cells}칸. 작은 도로 {np.count_nonzero(flags & FLAG_SMALL_ROAD)}, "
          f"주차장 {np.count_nonzero(flags & FLAG_PARKING)}, 전망대 {np.count_nonzero(flags & FLAG_VIEWPOINT)}")
    print(f"도로망 덩어리 {order.size}개. 큰 것부터 {sizes[:5].tolist()}칸")


if __name__ == "__main__":
    main(*sys.argv[1:4])
