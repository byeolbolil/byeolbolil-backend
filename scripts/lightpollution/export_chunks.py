"""world_skyglow.py의 조각을 앱이 읽는 파일로 바꾼다. 조각 하나가 파일 하나다(N40E120.tif -> N40E120.bin.gz).

형식은 export_grid.py와 같다. 조각은 이미 round(1000 * log10(값))으로 적혀 있어서 값은 그대로 옮긴다.
앱에서는 `WorldSkyGrid`가 한국 격자 밖의 좌표를 물을 때 필요한 조각만 받아 읽는다.

    python export_chunks.py <조각 폴더> <출력 폴더>
"""
import gzip
import struct
import sys
from pathlib import Path

import rasterio


def main(source: str, target: str) -> None:
    out = Path(target)
    out.mkdir(parents=True, exist_ok=True)
    total = 0
    chunks = sorted(Path(source).glob("*.tif"))
    for chunk in chunks:
        with rasterio.open(chunk) as src:
            layers = src.read()
            transform = src.transform
        header = b"SKYG" + struct.pack(">iii", 1, layers.shape[1], layers.shape[2]) \
            + struct.pack(">ddd", transform.f, transform.c, transform.a)
        path = out / f"{chunk.stem}.bin.gz"
        with gzip.GzipFile(path, "wb", mtime=0) as f:
            f.write(header)
            for layer in layers:
                f.write(layer.astype(">i2").tobytes())
        total += path.stat().st_size
    print(f"조각 {len(chunks)}개, {total / 1e6:.1f}MB")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
