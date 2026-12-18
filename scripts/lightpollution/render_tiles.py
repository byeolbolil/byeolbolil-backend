"""world_skyglow.py의 조각과 위성 불빛을 웹 지도용 타일(webp, 512px, XYZ)로 그린다.

    python render_tiles.py <조각 폴더> <tile_source.py의 출력 .tif> <출력 폴더> [--bounds 서 남 동 북] [--workers 3]

rasterio와 Pillow가 필요하다. 레이어는 프론트 저장소의 scripts/render_light_layers.py가 그리던 세 장과 같은 구성이다.

    dark/{z}/{x}/{y}.webp    하늘이 어두운 곳 (z0~7)
    glow/{z}/{x}/{y}.webp    은하수가 보이지 않는 하늘(10배 이상) 둘레의 빛무리 (z0~7)
    lights/{z}/{x}/{y}.webp  위성이 본 불빛 (z0~8)

아무것도 그릴 것이 없는 타일은 만들지 않는다. 지도에서는 없는 타일을 빈 타일로 다뤄야 한다. 가장 큰 배율은 자료의
간격보다 촘촘한 첫 배율이다. 경도 1도에 하늘 밝기(30초각)는 자료가 120칸, 타일이 182픽셀이고, 불빛(15초각)은 자료가
240칸, 타일이 364픽셀이다. 그보다 확대하면 지도가 늘려 그린다.
256px 타일로 한 배율 더 그리는 것과 화질은 같고, 지도가 보내는 요청은 4분의 1이다.

어두운 곳의 색은 자연 밤하늘의 5배에서 1배까지는 한국 지도와 같은 푸른빛이 진해진다. 한국에는 1배보다 어두운 땅이
거의 없어 거기서 끝났지만 세계에는 넓게 있어서, 1배 아래는 0.01배까지 푸른빛에서 청록빛으로 바꿔 가며 나눈다.
0.01배는 Falchi et al., Science Advances 2, e1600377 (2016)이 인공 불빛이 없는 것과 같다고 본 1%에서 가져왔다(그 논문은
천정 밝기의 비이고 여기서는 하늘 전체 평균의 비라서 그대로 같지는 않다). 색과 투명도는 보기 좋게 고른 값이다.

낮은 배율의 타일은 한 단계 높은 배율의 타일 네 장을 절반으로 줄여 만든다. 원본을 건너뛰며 읽으면 작은 도시가 빠진다.
"""
import argparse
import math
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
import rasterio
from PIL import Image
from rasterio.windows import Window
from scipy.ndimage import gaussian_filter

from world_skyglow import CHUNK_DEGREES, WORLD_BOUNDS, chunk_name, read_wrapped

SIZE = 512
LEVELS = {"dark": 7, "glow": 7, "lights": 8}
BLUR_PIXELS = 1.8     # 불빛 둘레의 번짐. 가장 큰 배율에서의 표준편차
BLUR_MARGIN = 8       # 번짐이 타일 경계에서 끊기지 않게 둘레로 더 그리는 픽셀
MAX_LATITUDE = 85.0511
BLUE = np.array([111, 168, 255], np.float32)
TEAL = np.array([64, 224, 208], np.float32)
WARM = np.array([255, 184, 104], np.float32)
HOT = np.array([255, 236, 205], np.float32)


def paint_dark(log_ratio):
    near = np.clip(1 - log_ratio / math.log10(5), 0, 1)   # 5배에서 0, 1배에서 1
    far = np.clip(-log_ratio / 2, 0, 1)                   # 1배에서 0, 0.01배에서 1
    return BLUE + (TEAL - BLUE) * far[..., None], near ** 1.2 * 0.45 + far * 0.1


def paint_glow(log_ratio):
    t = np.clip((log_ratio - math.log10(8)) / math.log10(150 / 8), 0, 1)
    return WARM + (HOT - WARM) * np.clip((t - 0.5) / 0.5, 0, 1)[..., None], t ** 1.4 * 0.62


def paint_lights(radiance):
    # 0.6 nW/cm2/sr 아래는 배경 잡음이라 버리고 150에서 끝까지 찬다
    level = np.clip((np.log1p(radiance) - math.log1p(0.6)) / (math.log1p(150) - math.log1p(0.6)), 0, 1)
    spot = np.clip(level * 0.85 + gaussian_filter(level, BLUR_PIXELS, truncate=4) * 0.5, 0, 1)
    return WARM + (HOT - WARM) * np.clip((spot - 0.55) / 0.45, 0, 1)[..., None], spot ** 1.15 * 0.9


PAINT = {"dark": paint_dark, "glow": paint_glow, "lights": paint_lights}


def pixel_centers(z: int, x: int, y: int, margin: int = 0):
    offset = (np.arange(-margin, SIZE + margin) + 0.5) / SIZE
    lon = (x + offset) / 2 ** z * 360 - 180
    lat = np.degrees(np.arctan(np.sinh(np.pi * (1 - 2 * (y + offset) / 2 ** z))))
    return lat, lon


def bilinear(read, north: float, west: float, step: float, lat, lon):
    """read(줄, 칸, 높이, 너비)로 필요한 네모만 읽어 칸 중심 사이를 쌍선형으로 보간한다."""
    gy, gx = (north - lat) / step - 0.5, (lon - west) / step - 0.5
    r, c = np.floor(gy).astype(int), np.floor(gx).astype(int)
    top, left = r.min(), c.min()
    g = read(top, left, r.max() - top + 2, c.max() - left + 2)
    fy, fx = (gy - r)[:, None], (gx - c)[None, :]
    r, c = r - top, c - left
    return (g[np.ix_(r, c)] * (1 - fx) + g[np.ix_(r, c + 1)] * fx) * (1 - fy) \
        + (g[np.ix_(r + 1, c)] * (1 - fx) + g[np.ix_(r + 1, c + 1)] * fx) * fy


CELLS = CHUNK_DEGREES * 120
WORLD_COLS = 360 * 120


def sky_reader(folder: Path):
    """조각들을 북위 90도, 서경 180도에서 시작하는 한 격자처럼 읽는다. 없는 조각은 NaN이다."""
    def read(row, col, height, width):
        out = np.full((height, width), np.nan, np.float32)
        for cr in range(row // CELLS, (row + height - 1) // CELLS + 1):
            for cc in range(col // CELLS, (col + width - 1) // CELLS + 1):
                west = (cc % (WORLD_COLS // CELLS)) * CHUNK_DEGREES - 180
                path = folder / chunk_name(90 - cr * CHUNK_DEGREES, west)
                if not path.exists():
                    continue
                r0, r1 = max(row, cr * CELLS), min(row + height, (cr + 1) * CELLS)
                c0, c1 = max(col, cc * CELLS), min(col + width, (cc + 1) * CELLS)
                with rasterio.open(path) as src:
                    part = src.read(1, window=Window(c0 - cc * CELLS, r0 - cr * CELLS, c1 - c0, r1 - r0))
                out[r0 - row:r1 - row, c0 - col:c1 - col] = part / 1000
        return out
    return read


def save(image: np.ndarray, path: Path) -> None:
    if image[..., 3].any():
        path.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(image).save(path, "webp", quality=85, method=4)


def render_column(layer: str, z: int, x: int, ys: range, folder: str, lights: str, out: str) -> None:
    """가장 큰 배율의 한 세로줄을 자료에서 바로 그린다."""
    with rasterio.open(lights) as src:
        if layer == "lights":
            t = src.transform
            grid = (lambda *box: np.maximum(read_wrapped(src, *box), 0), t.f, t.c, t.a)
        else:
            grid = (sky_reader(Path(folder)), 90.0, -180.0, 1 / 120)
        margin = BLUR_MARGIN if layer == "lights" else 0
        inner = slice(margin, margin + SIZE)
        for y in ys:
            lat, lon = pixel_centers(z, x, y, margin)
            values = bilinear(*grid, lat, lon)
            known = np.isfinite(values)
            rgb, alpha = PAINT[layer](np.where(known, values, 0))
            image = np.dstack([rgb, np.where(known, alpha, 0) * 255]).round().astype(np.uint8)
            save(image[inner, inner], Path(out) / layer / str(z) / str(x) / f"{y}.webp")


def shrink_column(layer: str, z: int, x: int, ys: range, out: str) -> None:
    """한 단계 높은 배율의 타일 네 장을 절반으로 줄인다. 투명한 픽셀의 색이 섞이지 않게 투명도를 곱해 평균한다."""
    base = Path(out) / layer
    for y in ys:
        big = np.zeros((SIZE * 2, SIZE * 2, 4), np.float32)
        for dx in (0, 1):
            for dy in (0, 1):
                path = base / str(z + 1) / str(2 * x + dx) / f"{2 * y + dy}.webp"
                if path.exists():
                    big[dy * SIZE:(dy + 1) * SIZE, dx * SIZE:(dx + 1) * SIZE] = np.asarray(
                        Image.open(path).convert("RGBA"), np.float32)
        big[..., :3] *= big[..., 3:]
        mean = (big[::2, ::2] + big[1::2, ::2] + big[::2, 1::2] + big[1::2, 1::2]) / 4
        mean[..., :3] /= np.maximum(mean[..., 3:], 1e-6)
        save(np.clip(mean, 0, 255).round().astype(np.uint8), base / str(z) / str(x) / f"{y}.webp")


def tile_range(z: int, bounds):
    west, south, east, north = bounds
    n = 2 ** z

    def row(lat):
        lat = max(-MAX_LATITUDE, min(MAX_LATITUDE, lat))
        return (1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * n
    xs = range(max(0, int((west + 180) / 360 * n)), min(n, math.ceil((east + 180) / 360 * n)))
    return xs, range(max(0, int(row(north))), min(n, math.ceil(row(south))))


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("chunks")
    parser.add_argument("lights")
    parser.add_argument("out")
    parser.add_argument("--bounds", nargs=4, type=float, default=WORLD_BOUNDS, metavar=("서", "남", "동", "북"))
    parser.add_argument("--workers", type=int, default=3)
    args = parser.parse_args()
    with ProcessPoolExecutor(args.workers) as pool:
        for layer, top in LEVELS.items():
            for z in range(top, -1, -1):
                xs, ys = tile_range(z, args.bounds)
                if z == top:
                    jobs = [pool.submit(render_column, layer, z, x, ys, args.chunks, args.lights, args.out) for x in xs]
                else:
                    jobs = [pool.submit(shrink_column, layer, z, x, ys, args.out) for x in xs]
                for job in jobs:
                    job.result()
            sizes = [p.stat().st_size for p in (Path(args.out) / layer).rglob("*.webp")]
            print(f"{layer}: {len(sizes)}장, {sum(sizes) / 1e6:.1f}MB", flush=True)


if __name__ == "__main__":
    main()
