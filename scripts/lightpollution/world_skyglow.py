"""skyglow.py의 계산을 세계로 넓힌다. 위경도 10도 네모(조각)마다 따로 계산해 파일 하나씩으로 남긴다.

조각마다 둘레 300km의 불빛까지 읽어서 계산하므로 이웃 조각과 이어 붙여도 경계가 생기지 않는다. 이미 있는 조각은
건너뛰므로 도중에 멈췄으면 같은 명령을 다시 돌리면 된다.

    python world_skyglow.py <tile_source.py의 출력 .tif> <출력 폴더> [--bounds 서 남 동 북] [--workers 6]

출력은 조각의 북서쪽 모서리를 이름으로 한 GeoTIFF다(N40E120.tif). 밴드 1은 하늘 밝기(ALR), 밴드 2는 둘레 1km의 평균
레이디언스이고, 값의 인코딩은 export_grid.py와 같은 round(1000 * log10(값))이다.

위성 합성은 북위 75도에서 남위 65도까지만 있다. 이 끝에서 300km 안은 바깥의 불빛이 빠져 있어 실제보다 어둡게 나올 수
있다.
"""
import argparse
import os
import time
from concurrent.futures import ProcessPoolExecutor, as_completed
from pathlib import Path

import numpy as np
import rasterio
from rasterio.transform import from_origin
from rasterio.windows import Window

from export_grid import FLOOR
from grid import OUTPUT_STEP
from skyglow import KM_PER_DEGREE, RADIUS_KM, all_sky_ratio, nearby_mean, resample

CHUNK_DEGREES = 10
WORLD_BOUNDS = (-180, -70, 180, 80)
MARGIN_CELLS = 4  # 300km에 더하는 여유. 커널의 반올림과 쌍선형 보간에 쓰인다


def chunk_name(north: int, west: int) -> str:
    return f"{'N' if north >= 0 else 'S'}{abs(north):02d}{'E' if west >= 0 else 'W'}{abs(west):03d}.tif"


def read_wrapped(src, row: int, col: int, height: int, width: int) -> np.ndarray:
    """격자 밖의 줄은 0으로 채우고, 동경 180도를 넘는 칸은 반대편에서 이어 읽는다."""
    around = round(360 / src.transform.a)  # 합성의 마지막 칸은 첫 칸과 같은 자리라서 폭이 아니라 360도로 센다
    out = np.zeros((height, width), dtype=np.float32)
    top, bottom = max(row, 0), min(row + height, src.height)
    if top >= bottom:
        return out
    done = 0
    while done < width:
        start = (col + done) % around
        count = min(width - done, around - start)
        out[top - row:bottom - row, done:done + count] = src.read(1, window=Window(start, top, count, bottom - top))
        done += count
    return out


def encode(values: np.ndarray) -> np.ndarray:
    return np.round(1000 * np.log10(np.maximum(values, FLOOR))).astype(np.int16)


def compute(source: str, folder: str, north: int, west: int) -> tuple[str, float, bool]:
    began = time.time()
    south, east = north - CHUNK_DEGREES, west + CHUNK_DEGREES
    target = Path(folder) / chunk_name(north, west)
    with rasterio.open(source) as src:
        cell = src.transform.a
        # 조각에서 극에 가장 가까운 줄이 경도로 가장 넓은 둘레를 쓴다
        widest = np.cos(np.radians(min(max(abs(north), abs(south)), 80)))
        pad_rows = int(np.ceil(RADIUS_KM / (cell * KM_PER_DEGREE))) + MARGIN_CELLS
        pad_cols = int(np.ceil(RADIUS_KM / (cell * KM_PER_DEGREE * widest))) + MARGIN_CELLS
        inner = round(CHUNK_DEGREES / cell)
        row = int(np.floor((src.transform.f - north) / cell)) - pad_rows
        col = int(np.floor((west - src.transform.c) / cell)) - pad_cols
        radiance = read_wrapped(src, row, col, inner + 2 * pad_rows, inner + 2 * pad_cols)
        transform = from_origin(src.transform.c + col * cell, src.transform.f - row * cell, cell, cell)
        crs = src.crs

    size = round(CHUNK_DEGREES / OUTPUT_STEP)
    lit = bool((radiance > 0).any())
    if lit:
        needed = (pad_rows - MARGIN_CELLS, pad_rows + inner + MARGIN_CELLS)
        bounds = (west, south, east, north)
        ratio, _ = resample(all_sky_ratio(radiance, transform, needed), transform, bounds, OUTPUT_STEP)
        nearby, _ = resample(nearby_mean(radiance, transform, needed), transform, bounds, OUTPUT_STEP)
    else:
        ratio = nearby = np.zeros((size, size), dtype=np.float32)

    part = target.with_suffix(".part")
    with rasterio.open(part, "w", driver="GTiff", dtype="int16", count=2, height=size, width=size, crs=crs,
                       transform=from_origin(west, north, OUTPUT_STEP, OUTPUT_STEP), compress="deflate",
                       predictor=2, tiled=True, blockxsize=256, blockysize=256, interleave="band") as dst:
        dst.write(encode(ratio), 1)
        dst.write(encode(nearby), 2)
    os.replace(part, target)
    return target.name, time.time() - began, lit


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("source")
    parser.add_argument("folder")
    parser.add_argument("--bounds", nargs=4, type=int, default=WORLD_BOUNDS, metavar=("서", "남", "동", "북"))
    parser.add_argument("--workers", type=int, default=6)
    args = parser.parse_args()
    if any(value % CHUNK_DEGREES for value in args.bounds):
        parser.error(f"범위는 {CHUNK_DEGREES}도 단위로 적는다")
    west, south, east, north = args.bounds
    Path(args.folder).mkdir(parents=True, exist_ok=True)
    chunks = [(n, w) for n in range(north, south, -CHUNK_DEGREES) for w in range(west, east, CHUNK_DEGREES)]
    todo = [c for c in chunks if not (Path(args.folder) / chunk_name(*c)).exists()]
    print(f"조각 {len(chunks)}개 중 {len(todo)}개를 계산한다", flush=True)

    began = time.time()
    with ProcessPoolExecutor(args.workers) as pool:
        jobs = [pool.submit(compute, args.source, args.folder, *c) for c in todo]
        for count, job in enumerate(as_completed(jobs), 1):
            name, seconds, lit = job.result()
            print(f"[{count}/{len(todo)}] {name} {seconds:.0f}초{'' if lit else ' (불빛 없음)'}", flush=True)
    total = sum((Path(args.folder) / chunk_name(*c)).stat().st_size for c in chunks)
    print(f"{time.time() - began:.0f}초, 조각 {len(chunks)}개의 크기 {total / 1e6:.1f}MB")


if __name__ == "__main__":
    main()
