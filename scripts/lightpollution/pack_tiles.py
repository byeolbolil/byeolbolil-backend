"""render_tiles.py가 그린 타일을 레이어마다 PMTiles 파일 하나로 묶는다.

    python pack_tiles.py <타일 폴더> <출력 폴더>

PMTiles(https://docs.protomaps.com/pmtiles/)는 타일의 목록과 내용을 한 파일에 담아, 브라우저가 필요한 부분만 범위
요청으로 읽는 형식이다. 타일 수만 장을 하나씩 올리지 않아도 되고, 없는 타일을 목록에서 미리 알아서 404가 나지 않는다.
"""
import sys
from pathlib import Path

from pmtiles.tile import Compression, TileType, zxy_to_tileid
from pmtiles.writer import Writer

from render_tiles import LEVELS, MAX_LATITUDE

ATTRIBUTION = "VIIRS Nighttime Lights V2 2024, Earth Observation Group, Payne Institute for Public Policy"


def main(tiles: str, out: str) -> None:
    Path(out).mkdir(parents=True, exist_ok=True)
    for layer in LEVELS:
        found = []
        for path in (Path(tiles) / layer).glob("*/*/*.webp"):
            z, x, y = int(path.parts[-3]), int(path.parts[-2]), int(path.stem)
            found.append((zxy_to_tileid(z, x, y), z, path))
        found.sort(key=lambda item: item[0])
        target = Path(out) / f"{layer}.pmtiles"
        with open(target, "wb") as f:
            writer = Writer(f)
            for tile_id, _, path in found:
                writer.write_tile(tile_id, path.read_bytes())
            writer.finalize({
                "tile_type": TileType.WEBP,
                "tile_compression": Compression.NONE,
                "min_zoom": min(z for _, z, _ in found),
                "max_zoom": max(z for _, z, _ in found),
                "min_lon_e7": -1800000000, "max_lon_e7": 1800000000,
                "min_lat_e7": int(-MAX_LATITUDE * 1e7), "max_lat_e7": int(MAX_LATITUDE * 1e7),
                "center_zoom": 2, "center_lon_e7": 0, "center_lat_e7": 0,
            }, {"name": layer, "attribution": ATTRIBUTION})
        print(f"{target.name}: {len(found)}장, {target.stat().st_size / 1e6:.1f}MB")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
