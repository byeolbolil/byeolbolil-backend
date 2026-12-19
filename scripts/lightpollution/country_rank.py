"""나라마다 땅의 하늘 밝기 분포를 백 칸으로 나눈 표를 만든다. 앱은 이 표로 한국 밖에서 "이 나라 상위 몇 %"를 말한다.

    python country_rank.py <조각 폴더> <Natural Earth 나라 경계 .geojson> <출력 .tsv.gz>

남한은 korea_rank.py의 표를 그대로 쓴다(고도 자료로 땅을 가리고 휴전선을 따로 긋는다). 이 표는 그 밖의 나라에 쓴다.

만드는 방법
- 나라 경계는 Natural Earth 1:50m Admin 0 – Countries(퍼블릭 도메인)다. 바다는 경계에 들어 있지 않아서 땅을 따로
  가리지 않는다. 해안선이 1km쯤 단순해져 있어 물가의 칸은 빠지거나 바다가 섞인다.
- world_skyglow.py가 만든 조각(30초각)마다 경계를 같은 격자로 칠해 나라별로 하늘 밝기 값을 센다. 고위도의 칸은
  땅 넓이가 좁으므로 cos(위도)로 무게를 준다.
- 프랑스와 노르웨이는 본국에 합쳐져 있는 먼 땅(SPLITS)을 따로 센다.
- 자료는 남위 70도에서 북위 80도까지다. 남극은 뺀다.
- 칸이 MIN_CELLS보다 적은 나라는 뺀다. 분포를 말하기에 땅이 너무 좁다.

조각의 값은 0.001(자연 하늘의 0.1%)에서 잘려 있다. 사막이나 오지가 넓은 나라는 여러 칸의 상한이 이 값으로 같고, 앱은
값이 들어가는 첫 칸을 순위로 쓰므로 그런 땅은 모두 1이 된다.

출력은 나라마다 한 줄, 탭으로 나눈 네 칸이다: ADM0_A3 코드, 한국어 이름, ALR 상한 100개(쉼표), 경계(WKT).
앱(`CountrySkyRank`)은 좌표가 어느 나라 경계 안인지를 같은 WKT로 찾으므로 표와 판정이 같은 경계를 쓴다.
"""
import gzip
import json
import sys
from pathlib import Path

import numpy as np
import rasterio
from rasterio import features
from shapely.geometry import MultiPolygon, box, shape

# 분포를 말할 만한 최소 칸 수. 근거 자료가 없는 정책값이다. 100칸은 적도에서 약 85km²로, 모나코나 바티칸 같은 도시국가가 빠진다.
MIN_CELLS = 100

# Natural Earth의 NAME_KO는 정식 국호라서, 화면에서 흔히 부르는 이름으로 바꾼다.
NAMES = {"CHN": "중국", "TWN": "대만", "PRK": "북한", "KOR": "한국", "COD": "콩고민주공화국", "COG": "콩고공화국",
         "AUS": "호주", "TUR": "튀르키예"}

# Natural Earth가 본국에 합쳐 둔 먼 땅. 넓이가 본국 분포를 바꿀 만큼 커서(프랑스령 기아나는 프랑스의 13%, 스발바르는
# 노르웨이의 16%) 따로 센다. (본국 코드, 새 코드, 이름, 서, 남, 동, 북): 중심이 이 상자 안인 조각을 떼어 낸다.
SPLITS = [
    ("FRA", "GUF", "프랑스령 기아나", -55.0, 2.0, -51.0, 6.0),
    ("FRA", "GLP", "과들루프", -62.0, 15.8, -61.0, 16.6),
    ("FRA", "MTQ", "마르티니크", -61.3, 14.3, -60.7, 15.0),
    ("FRA", "REU", "레위니옹", 55.0, -21.5, 56.0, -20.8),
    ("FRA", "MYT", "마요트", 44.9, -13.1, 45.4, -12.5),
    ("NOR", "SJM", "스발바르 얀마옌", -10.0, 70.5, -7.0, 71.5),
    ("NOR", "SJM", "스발바르 얀마옌", 9.0, 74.0, 35.0, 81.0),
]

VALUE_MIN, VALUE_MAX = -3000, 4000  # round(1000 * log10(ALR))의 범위


def split(code: str, name: str, geom) -> list:
    """SPLITS에 적힌 먼 땅을 본국에서 떼어 (코드, 이름, 경계) 목록으로 돌려준다."""
    parts = {(code, name): []}
    for part in getattr(geom, "geoms", [geom]):
        key = (code, name)
        for home, new_code, new_name, west, south, east, north in SPLITS:
            if home == code and west <= part.centroid.x <= east and south <= part.centroid.y <= north:
                key = (new_code, new_name)
        parts.setdefault(key, []).append(part)
    return [(c, n, MultiPolygon(polygons)) for (c, n), polygons in parts.items() if polygons]


def main(chunk_dir: str, borders_path: str, out_path: str) -> None:
    countries = []
    for feature in json.load(open(borders_path, encoding="utf-8"))["features"]:
        props = {k.upper(): v for k, v in feature["properties"].items()}
        code = props["ADM0_A3"]
        if code == "ATA":
            continue
        name = NAMES.get(code) or props.get("NAME_KO") or props["NAME"]
        countries.extend(split(code, name, shape(feature["geometry"])))

    weights = np.zeros((len(countries) + 1, VALUE_MAX - VALUE_MIN + 1))
    cells = np.zeros(len(countries) + 1, dtype=np.int64)
    chunks = sorted(Path(chunk_dir).glob("*.tif"))
    for chunk in chunks:
        with rasterio.open(chunk) as src:
            values = src.read(1)
            transform = src.transform
            area = box(*src.bounds)
        inside = [(geom, i + 1) for i, (_, _, geom) in enumerate(countries) if geom.intersects(area)]
        if not inside:
            continue
        ids = features.rasterize(inside, out_shape=values.shape, transform=transform, fill=0, dtype="int16")
        lat = transform.f + (np.arange(values.shape[0]) + 0.5) * transform.e
        weight = np.repeat(np.cos(np.radians(lat))[:, None], values.shape[1], axis=1)
        land = ids > 0
        index = np.clip(values[land].astype(np.int64), VALUE_MIN, VALUE_MAX) - VALUE_MIN
        np.add.at(weights, (ids[land], index), weight[land])
        np.add.at(cells, ids[land], 1)

    written = 0
    with gzip.GzipFile(out_path, "wb", mtime=0) as f:
        f.write("# 나라별 땅의 하늘 밝기(ALR) 분포와 경계. scripts/lightpollution/country_rank.py가 만든다\n".encode())
        for i, (code, name, geom) in enumerate(countries, start=1):
            if cells[i] < MIN_CELLS:
                continue
            share = np.cumsum(weights[i]) / weights[i].sum()
            bounds = [10 ** ((int(np.searchsorted(share, k / 100 - 1e-12)) + VALUE_MIN) / 1000) for k in range(1, 101)]
            line = "\t".join([code, name, ",".join(f"{b:.5g}" for b in bounds), geom.wkt])
            f.write((line + "\n").encode())
            written += 1
            if code in ("JPN", "CHN", "USA", "AUS", "FRA", "GUF", "NOR", "SJM"):
                print(f"{code} {name}: {cells[i]}칸, 10% {bounds[9]:.3g}, 50% {bounds[49]:.3g}, 90% {bounds[89]:.3g}")
    print(f"조각 {len(chunks)}개, 나라 {written}개, {Path(out_path).stat().st_size / 1e6:.2f}MB")


if __name__ == "__main__":
    main(*sys.argv[1:4])
