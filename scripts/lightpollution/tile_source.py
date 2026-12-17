"""VIIRS 전 지구 합성(gzip)을 아무 데나 바로 읽을 수 있는 압축 타일 GeoTIFF로 바꾼다.

gzip 안의 파일은 남쪽을 읽으려면 앞에서부터 다 풀어야 해서, 세계를 조각으로 나눠 계산할 때 조각마다 몇 분씩 버린다.
한 번 바꿔 두면 풀린 11GB를 디스크에 두지 않고도 필요한 네모만 읽는다.

    python tile_source.py <VNL .tif.gz> <출력 .tif>
"""
import os
import sys
import time

import rasterio.shutil


def main(source: str, target: str) -> None:
    path = f"/vsigzip/{source}" if source.endswith(".gz") else source
    part = target + ".part"
    began = time.time()
    rasterio.shutil.copy(path, part, driver="GTiff", tiled=True, blockxsize=512, blockysize=512,
                         compress="deflate", predictor=3, num_threads="4", bigtiff="yes")
    os.replace(part, target)
    print(f"{os.path.getsize(target) / 1e6:.0f}MB, {time.time() - began:.0f}초")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
