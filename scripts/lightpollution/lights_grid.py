"""남한 땅 전체에서 지형 너머로 직접 보이는 먼 불빛(terrain.py의 direct_light)을 100m 칸마다 계산한다.

terrain.py는 명소 한 곳을 정밀하게 계산한다(방위 0.25도, 60m 둘레 9점의 중앙값, 점 하나에 3초쯤). 지도에서 아무 데나
누른 자리에도 값을 주려고 같은 식을 전국 1,176만 칸에 돌리려면 그대로는 너무 느려서, 식과 상수는 그대로 두고 계산
방법만 바꾼다. 상수는 terrain.py에서 가져온다.
- 방위각 간격 2도(terrain.py는 0.25도), 거리 표본 간격 max(30m, 거리의 2%)(terrain.py는 15km까지 30m, 그 뒤 0.2%씩).
- 60m 둘레 9점의 중앙값 대신 100m 칸 가운데 한 점.
- DEM 타일을 한 장의 모자이크(.npy, 고도를 0.1m 단위 int16으로 반올림)로 이어 붙이고 프로세스들이 memmap으로 함께 읽는다.
- 올려다본 각 arctan2(y, r)를 기울기 y / r로 비교한다(r > 0이라 순서가 같다). 같은 위도 줄에서는 방위선 표본의 위도와
  경도 차이가 같으므로 한 줄에 한 번만 계산한다.
명소 66곳에서 terrain.py와의 순위 상관은 0.9997이었다(2026-12-20 파일럿). 결과와 한계는 docs/SCORING.md의
"직접 보이는 불빛" 절에 있다.

칸
- 100m 칸은 10/3초(1/1080도, 약 103m x 82m), 그 3 x 3이 10초 칸(약 309m x 245m)이다. 10초 칸 3 x 3은 하늘 밝기 격자의
  30초 칸 하나와 경계가 맞는다(북 38.7에서 시작하고, 서쪽은 124.5에서 10분 더 간 124.3333에서 시작한다).
- 땅: south_korea.poly(Geofabrik, 영해 포함) 안이면서 칸 가운데의 DEM 고도가 0m보다 높은 칸. 나머지는 값이 없다.
  DEM 타일이 없는 동경 131도 동쪽(독도)은 빠진다.

    python lights_grid.py mosaic <DEM 폴더> <작업 폴더> [--tiles 32 39 124 131]
    python lights_grid.py run <작업 폴더> <crop_radiance.py의 출력 .tif> <south_korea.poly> [--workers 8] [--strips a,b,..]
    python lights_grid.py assemble <작업 폴더>
    python lights_grid.py point <작업 폴더> <crop_radiance.py의 출력 .tif> <위도> <경도>

mosaic은 1.3GB의 모자이크를 만든다(15초). run은 칸 30줄씩 띠(strip_NNN.npz)로 나눠 계산하고, 끝난 띠는 다시 돌릴 때
건너뛴다(8프로세스로 1시간 반쯤). assemble은 띠를 이어 아래 형식의 두 파일을 작업 폴더에 쓴다. 앱이 읽는 파일은
export_lights.py가 lights_10s.bin.gz에서 만든다. point는 한 점의 값을 같은 방법으로 계산해 보여 준다.

중간 파일 형식(빅엔디언, gzip으로 감쌈). lights_100m.bin.gz는 1층(칸 가운데 한 점), lights_10s.bin.gz는 2층(칸 안
100m 칸 가운데 땅인 것의 중앙값, 최댓값)이다.
    4바이트  "LIVG"
    int32    형식 버전 (1)
    int32    줄 수, int32 칸 수, int32 층 수
    float64  북쪽 끝 위도, float64 서쪽 끝 경도, float64 칸 간격(도)
    int16[]  층마다 줄 수 x 칸 수. 줄은 북쪽부터, 줄 안에서는 서쪽에서 동쪽으로.
             값은 round(1000 * log10(max(v, 0.001))), -32768은 값 없음(땅이 아님), -32767은 계산이 실패한 칸
"""
import argparse
import gzip
import json
import math
import os
import struct
import sys
import time
import warnings
from multiprocessing import Pool

import numpy as np

from terrain import (EARTH_RADIUS_M, EXTINCTION_PER_KM, EYE_HEIGHT_M, LIGHT_HEIGHT_M, LIGHT_MIN_RANGE_M, MAX_RANGE_M,
                     MIN_RANGE_M, REFRACTION, destination)

AZIMUTH_STEP_DEG = 2.0
RANGE_GROWTH = 0.02          # 거리 표본 간격 = max(RANGE_MIN_STEP_M, RANGE_GROWTH x 거리)
RANGE_MIN_STEP_M = 30.0      # DEM 화소 간격

PX = 3600                    # Copernicus GLO-30은 위도 50도 아래 타일이 1도에 3600 화소다
DM = 0.1                     # 모자이크는 고도를 0.1m 단위 int16으로 담는다(한라산 1,947m = 19,470)
TILES = (32, 39, 124, 131)   # 모자이크의 남, 북, 서, 동 (정수 위경도)

COARSE = 10 / 3600           # 10초 칸
FINE = COARSE / 3            # 100m 칸
NORTH = 38.7
WEST = 124.5 - 60 * COARSE
SOUTH_EDGE = 32.36076        # south_korea.poly의 남쪽 끝
COARSE_ROWS = math.ceil((NORTH - SOUTH_EDGE) / COARSE)
COARSE_COLS = int(round((131.0 - WEST) / COARSE))
FINE_ROWS, FINE_COLS = COARSE_ROWS * 3, COARSE_COLS * 3
STRIP_ROWS = 30              # 한 띠의 100m 칸 줄 수
N_STRIPS = math.ceil(FINE_ROWS / STRIP_ROWS)

FLOOR = 0.001                # export_grid.py와 같다
NO_DATA = -32768
FAILED = -32767


# ---- 계산 ----

class Geometry:
    """방위선 위 표본의 거리와 무게. terrain.py analyse()의 drop, 투과율, dr / r, dθ와 같다."""

    def __init__(self):
        r = [MIN_RANGE_M]
        while r[-1] < MAX_RANGE_M:
            r.append(r[-1] + max(RANGE_MIN_STEP_M, RANGE_GROWTH * r[-1]))
        self.r = np.array(r)
        self.az = np.radians(np.arange(0.0, 360.0, AZIMUTH_STEP_DEG))
        self.inv_r = 1.0 / self.r
        self.drop_over_r = self.r * (1 - REFRACTION) / (2 * EARTH_RADIUS_M)
        transmission = np.exp(-EXTINCTION_PER_KM * self.r / 1000.0)
        self.weight = transmission * np.gradient(self.r) / self.r * (self.r >= LIGHT_MIN_RANGE_M) \
            * math.radians(AZIMUTH_STEP_DEG)
        self.light_over_r = LIGHT_HEIGHT_M / self.r


class Dem:
    """모자이크에서 terrain.py의 Elevation.sample과 같은 화소를 고른다(타일 안 인덱스를 3599에서 자르는 것까지)."""

    def __init__(self, work: str):
        bounds = json.load(open(os.path.join(work, "dem_mosaic.json")))
        self.a = np.load(os.path.join(work, "dem_mosaic.npy"), mmap_mode="r")
        self.lat_n, self.lon_w = bounds["north"], bounds["west"]
        self.rows, self.cols = self.a.shape

    def sample(self, lat, lon):
        lat, lon = np.asarray(lat, dtype=float), np.asarray(lon, dtype=float)
        tile_lat, tile_lon = np.floor(lat), np.floor(lon)
        k_r = np.minimum(np.floor((tile_lat + 1 - lat) * PX + 0.5), PX - 1)
        k_c = np.minimum(np.floor((lon - tile_lon) * PX + 0.5), PX - 1)
        R = ((self.lat_n - 1 - tile_lat) * PX + k_r).astype(np.int64)
        C = ((tile_lon - self.lon_w) * PX + k_c).astype(np.int64)
        inside = (R >= 0) & (R < self.rows) & (C >= 0) & (C < self.cols)
        out = np.zeros(lat.shape, dtype=np.float32)
        out[inside] = self.a[R[inside], C[inside]].astype(np.float32) * np.float32(DM)
        return out


class Radiance:
    def __init__(self, path: str):
        import rasterio
        with rasterio.open(path) as src:
            self.data = np.clip(src.read(1), 0, None).astype(np.float32)
            t = src.transform
        self.c, self.a, self.f, self.e = t.c, t.a, t.f, t.e

    def sample(self, lat, lon):
        cols = np.clip(((lon - self.c) / self.a).astype(np.int64), 0, self.data.shape[1] - 1)
        rows = np.clip(((lat - self.f) / self.e).astype(np.int64), 0, self.data.shape[0] - 1)
        return self.data[rows, cols]


class RowOffsets:
    """한 위도에서 방위선 표본까지의 위도와 경도 차이."""

    def __init__(self, geom: Geometry, lat: float):
        self.lat = lat
        self.lat_abs, self.dlon = destination(lat, 0.0, geom.az[:, None], geom.r[None, :])


def direct_light(lat: float, lon: float, geom: Geometry, dem: Dem, rad: Radiance, offs: RowOffsets | None = None):
    """terrain.py analyse()의 direct_light."""
    if offs is None or offs.lat != lat:
        offs = RowOffsets(geom, lat)
    glat, glon = offs.lat_abs, offs.dlon + lon
    eye = float(dem.sample(np.array([lat]), np.array([lon]))[0]) + EYE_HEIGHT_M
    slope = (dem.sample(glat, glon) - eye) * geom.inv_r[None, :] - geom.drop_over_r[None, :]
    before = np.maximum.accumulate(slope, axis=1)
    visible = np.empty(slope.shape, dtype=bool)
    visible[:, 0] = True
    np.greater_equal(slope[:, 1:] + geom.light_over_r[None, 1:], before[:, :-1], out=visible[:, 1:])
    element = rad.sample(glat, glon) * geom.weight[None, :]
    return float((element * visible).sum())


def fine_lat(row):
    return NORTH - (row + 0.5) * FINE


def fine_lon(col):
    return WEST + (np.asarray(col) + 0.5) * FINE


def read_poly(path: str):
    import shapely
    from shapely.geometry import Polygon
    polys, holes = [], []
    lines = [line.strip() for line in open(path)]
    i = 1
    while i < len(lines) and lines[i] != "END":
        name = lines[i]
        i += 1
        points = []
        while lines[i] != "END":
            x, y = lines[i].split()
            points.append((float(x), float(y)))
            i += 1
        i += 1
        (holes if name.startswith("!") else polys).append(Polygon(points))
    area = shapely.union_all(polys)
    for hole in holes:
        area = area.difference(hole)
    shapely.prepare(area)
    return area


# ---- 명령 ----

def mosaic(dem_folder: str, work: str, tiles) -> None:
    import rasterio
    south, north, west, east = tiles
    path = os.path.join(work, "dem_mosaic.npy")
    tmp = path + ".tmp.npy"
    m = np.lib.format.open_memmap(tmp, mode="w+", dtype=np.int16, shape=((north - south) * PX, (east - west) * PX))
    worst = 0.0
    for lat in range(south, north):
        for lon in range(west, east):
            name = os.path.join(dem_folder, f"Copernicus_DSM_COG_10_N{lat:02d}_00_E{lon:03d}_00_DEM.tif")
            r0, c0 = (north - 1 - lat) * PX, (lon - west) * PX
            if not os.path.exists(name):
                m[r0:r0 + PX, c0:c0 + PX] = 0   # 타일이 없는 곳은 바다다(terrain.py와 같다)
                continue
            with rasterio.open(name) as src:
                d = src.read(1)
            assert d.shape == (PX, PX), (name, d.shape)
            q = np.round(d / DM)
            m[r0:r0 + PX, c0:c0 + PX] = q.astype(np.int16)
            worst = max(worst, float(np.abs(q * DM - d).max()))
    m.flush()
    del m
    os.replace(tmp, path)
    json.dump(dict(north=north, west=west), open(os.path.join(work, "dem_mosaic.json"), "w"))
    print(f"모자이크 {north - south} x {east - west} 타일, 반올림 오차 최대 {worst:.3f} m")


_G = {}


def _init(work, radiance, poly):
    _G["geom"] = Geometry()
    _G["dem"] = Dem(work)
    _G["rad"] = Radiance(radiance)
    _G["poly"] = read_poly(poly) if poly else None
    _G["work"] = work


def _land(lat, lons):
    import shapely
    inside = shapely.contains_xy(_G["poly"], lons, np.full(lons.shape, lat))
    return inside & (_G["dem"].sample(np.full(lons.shape, lat), lons) > 0)


def _strip_rows(s):
    return range(s * STRIP_ROWS, min(FINE_ROWS, (s + 1) * STRIP_ROWS))


def _count(s):
    lons = fine_lon(np.arange(FINE_COLS))
    return s, int(sum(_land(fine_lat(r), lons).sum() for r in _strip_rows(s)))


def _strip(s):
    path = os.path.join(_G["work"], "strips", f"strip_{s:03d}.npz")
    if os.path.exists(path):
        return s, None
    t0 = time.perf_counter()
    rows = _strip_rows(s)
    out = np.full((len(rows), FINE_COLS), np.nan, dtype=np.float32)   # NaN: 땅이 아님, -1: 실패
    lons = fine_lon(np.arange(FINE_COLS))
    n_land = n_fail = 0
    for k, r in enumerate(rows):
        lat = fine_lat(r)
        mask = _land(lat, lons)
        if not mask.any():
            continue
        offs = RowOffsets(_G["geom"], lat)
        for c in np.nonzero(mask)[0]:
            n_land += 1
            try:
                d = direct_light(lat, float(lons[c]), _G["geom"], _G["dem"], _G["rad"], offs)
                if not np.isfinite(d) or d < 0:
                    raise ValueError(d)
                out[k, c] = d
            except Exception:
                n_fail += 1
                out[k, c] = -1.0
    seconds = time.perf_counter() - t0
    tmp = path + ".tmp.npz"
    np.savez_compressed(tmp, direct=out, row0=rows[0], land=n_land, fail=n_fail, seconds=seconds)
    os.replace(tmp, path)
    return s, dict(land=n_land, fail=n_fail, seconds=seconds)


def run(work: str, radiance: str, poly: str, workers: int, strips) -> None:
    os.makedirs(os.path.join(work, "strips"), exist_ok=True)
    log_path = os.path.join(work, "run.log")

    def log(msg):
        line = f"{time.strftime('%Y-%m-%d %H:%M:%S')} {msg}"
        print(line, flush=True)
        with open(log_path, "a", encoding="utf-8") as f:
            f.write(line + "\n")

    todo = [s for s in (strips or range(N_STRIPS))
            if not os.path.exists(os.path.join(work, "strips", f"strip_{s:03d}.npz"))]
    with Pool(workers, initializer=_init, initargs=(work, radiance, poly)) as pool:
        # 땅이 많은 띠부터 해서 끝에 한 프로세스만 오래 도는 일을 줄인다
        counts = dict(pool.imap_unordered(_count, todo))
        todo.sort(key=lambda s: -counts[s])
        log(f"띠 {len(todo)}개, 땅 {sum(counts.values())}칸, 프로세스 {workers}개")
        t0 = time.perf_counter()
        done = 0
        for s, info in pool.imap_unordered(_strip, todo):
            if info is None:
                continue
            done += info["land"]
            log(f"띠 {s:03d}: 땅 {info['land']}, 실패 {info['fail']}, CPU {info['seconds']:.0f}초; "
                f"누적 {done}칸, {time.perf_counter() - t0:.0f}초")


def _encode(v):
    out = np.full(v.shape, NO_DATA, dtype=np.int32)
    land = np.isfinite(v)
    ok = land & (v >= 0)
    out[ok] = np.round(1000 * np.log10(np.maximum(v[ok], FLOOR)))
    out[land & (v < 0)] = FAILED
    return out.astype(">i2")


def _write(path, layers, step):
    rows, cols = layers[0].shape
    header = b"LIVG" + struct.pack(">iiii", 1, rows, cols, len(layers)) + struct.pack(">ddd", NORTH, WEST, step)
    with gzip.GzipFile(path, "wb", mtime=0) as f:
        f.write(header)
        for layer in layers:
            f.write(_encode(layer).tobytes())
    return os.path.getsize(path)


def assemble(work: str) -> None:
    fine = np.full((FINE_ROWS, FINE_COLS), np.nan, dtype=np.float32)
    missing, land, fail = [], 0, 0
    for s in range(N_STRIPS):
        path = os.path.join(work, "strips", f"strip_{s:03d}.npz")
        if not os.path.exists(path):
            missing.append(s)
            continue
        z = np.load(path)
        d = z["direct"]
        fine[int(z["row0"]):int(z["row0"]) + d.shape[0]] = d
        land += int(z["land"])
        fail += int(z["fail"])
    if missing:
        sys.exit(f"계산하지 않은 띠: {missing}")
    # 10초 칸: 100m 칸 3 x 3 가운데 땅인 것(실패한 칸은 뺀다)의 중앙값과 최댓값. 해안에서는 9개보다 적다
    b = fine.reshape(COARSE_ROWS, 3, COARSE_COLS, 3).transpose(0, 2, 1, 3).reshape(COARSE_ROWS, COARSE_COLS, 9)
    b = np.where(b < 0, np.nan, b)
    with warnings.catch_warnings():
        warnings.simplefilter("ignore", RuntimeWarning)
        median = np.nanmedian(b, axis=-1).astype(np.float32)
        maximum = np.nanmax(b, axis=-1).astype(np.float32)
    size_fine = _write(os.path.join(work, "lights_100m.bin.gz"), [fine], FINE)
    size_coarse = _write(os.path.join(work, "lights_10s.bin.gz"), [median, maximum], COARSE)
    print(f"땅 100m 칸 {land}, 실패 {fail}; 10초 칸 중 땅이 있는 칸 {int(np.isfinite(median).sum())}; "
          f"lights_100m.bin.gz {size_fine} 바이트, lights_10s.bin.gz {size_coarse} 바이트")


def point(work: str, radiance: str, lat: float, lon: float) -> None:
    value = direct_light(lat, lon, Geometry(), Dem(work), Radiance(radiance))
    print(f"{lat}, {lon}: {value:.4f}")


def main():
    p = argparse.ArgumentParser()
    p.add_argument("command", choices=["mosaic", "run", "assemble", "point"])
    p.add_argument("args", nargs="*")
    p.add_argument("--tiles", type=int, nargs=4, default=TILES, metavar=("SOUTH", "NORTH", "WEST", "EAST"))
    p.add_argument("--workers", type=int, default=8)
    p.add_argument("--strips")
    a = p.parse_args()
    if a.command == "mosaic":
        mosaic(a.args[0], a.args[1], a.tiles)
    elif a.command == "run":
        strips = [int(x) for x in a.strips.split(",")] if a.strips else None
        run(a.args[0], a.args[1], a.args[2], a.workers, strips)
    elif a.command == "assemble":
        assemble(a.args[0])
    else:
        point(a.args[0], a.args[1], float(a.args[2]), float(a.args[3]))


if __name__ == "__main__":
    main()
