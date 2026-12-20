"""lights_grid.py가 만든 10초 칸 파일(lights_10s.bin.gz)을 앱이 읽는 파일로 바꾼다.

앱의 JVM 힙이 320MB라서 값 하나를 1바이트로 줄인다. 두 층(중앙값, 최댓값) 2,283 x 2,400칸이 메모리에서 11MB다.

형식(빅엔디언, gzip으로 감쌈)
    4바이트  "SKYL"
    int32    형식 버전 (1)
    int32    줄 수, int32 칸 수, int32 층 수 (2)
    float64  북쪽 끝 위도, float64 서쪽 끝 경도, float64 칸 간격(도)
    float64  코드 0의 아래 경계 log10(v), float64 코드 한 단계의 폭(log10)
    uint8[]  층마다 줄 수 x 칸 수. 줄은 북쪽부터, 줄 안에서는 서쪽에서 동쪽으로. 첫 층이 칸 안 100m 값의 중앙값,
             둘째 층이 최댓값이다. 255는 값 없음(남한 땅이 아닌 칸, 계산이 실패한 칸)

값
- 코드 c는 log10(v)가 [아래 경계 + c x 폭, 아래 경계 + (c + 1) x 폭)에 드는 칸이다. 읽을 때는 가운데 값
  10^(아래 경계 + (c + 0.5) x 폭)으로 되돌린다.
- 폭은 0.02(한 단계 4.7%)이고, 경계를 log10(2.0)에 맞췄다. 그래서 엔진의 경계 0.2, 0.63(= 0.2 x √10), 2.0이 모두 코드의
  경계와 겹친다(2.0에서 25단계, 50단계 아래). 되돌린 값을 이 셋과 견주면 원래 값을 견준 것과 같다.
- 코드 0은 0.0105 아래를 모두(0.01로 읽힌다), 254는 1,200 위를 모두 담는다. 전국 100m 칸의 최댓값이 599라서 위로 잘리는 칸은 없다.
- 계산 자체의 오차(terrain.py와 견준 순위 상관 0.937, 명소마다 1.3배 안팎)에 견주면 4.7% 단계는 충분히 잘다.

    python export_lights.py <lights_10s.bin.gz> <출력 .bin.gz>
"""
import gzip
import math
import struct
import sys

import numpy as np

STEP = 0.02
ANCHOR = math.log10(2.0)      # NightAssessmentEngine.LIGHTS_IN_VIEW_STRONG
ANCHOR_CODE = 115             # 2.0이 코드 114와 115의 경계다
ORIGIN = ANCHOR - ANCHOR_CODE * STEP
TOP = 254
NO_VALUE = 255


def read_source(path: str):
    raw = gzip.open(path).read()
    assert raw[:4] == b"LIVG", "lights_grid.py의 중간 파일이 아니다"
    version, rows, cols, layers = struct.unpack(">iiii", raw[4:20])
    assert version == 1
    north, west, step = struct.unpack(">ddd", raw[20:44])
    q = np.frombuffer(raw[44:], ">i2").reshape(layers, rows, cols).astype(np.int32)
    return q, north, west, step


def encode(q: np.ndarray) -> np.ndarray:
    """중간 파일의 int16 값(1000 x log10 v)을 코드로. 코드 경계는 0.001 단위의 값과 겹치지 않는다."""
    code = np.clip(np.floor((q / 1000.0 - ORIGIN) / STEP), 0, TOP).astype(np.uint8)
    return np.where(q <= -32767, NO_VALUE, code).astype(np.uint8)


def decode(code: np.ndarray) -> np.ndarray:
    return np.where(code == NO_VALUE, np.nan, 10 ** (ORIGIN + (code.astype(float) + 0.5) * STEP))


def main(source: str, target: str) -> None:
    q, north, west, step = read_source(source)
    layers, rows, cols = q.shape
    codes = encode(q)
    header = b"SKYL" + struct.pack(">iiii", 1, rows, cols, layers) + struct.pack(">ddddd", north, west, step, ORIGIN, STEP)
    with gzip.GzipFile(target, "wb", mtime=0) as f:
        f.write(header)
        f.write(codes.tobytes())

    # 확인: 값 없음이 그대로인지, 되돌린 값이 원래 값과 얼마나 다른지, 엔진의 경계에서 같은 쪽인지
    land = q > -32767
    assert ((codes != NO_VALUE) == land).all()
    original = 10 ** (q[land] / 1000.0)
    restored = decode(codes)[land]
    within = (original >= 0.0105) & (original < 1200)
    ratio = np.abs(np.log10(restored[within] / original[within]))
    same = all(((restored >= t) == (original >= t)).all() for t in (0.2, 0.2 * 10 ** 0.5, 2.0))
    print(f"{rows} 줄 x {cols} 칸 x {layers} 층, 북 {north}, 서 {west}, 간격 {step}")
    print(f"땅 칸 {int(land[0].sum())}, 되돌린 값의 차이 최대 {(10 ** ratio.max() - 1) * 100:.2f}%, "
          f"0.2 / 0.63 / 2.0의 같은 쪽: {same}, 코드 0 {int((codes[land] == 0).sum())}칸, 코드 {TOP} {int((codes[land] == TOP).sum())}칸")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
