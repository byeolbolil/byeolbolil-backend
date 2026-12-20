"""직접 보이는 불빛 격자를 명소의 정밀한 값(data.sql의 lights_in_view, terrain.py로 계산)과 견준다.

열린 관측지 가운데 lights_in_view가 있는 곳마다 명소가 든 칸의 값을 읽어, 순위 상관과 엔진의 경계(0.2, 0.63, 2.0)로
나눈 네 구간이 같은 비율을 적는다. 파일은 앱이 읽는 lights_korea.bin.gz와 lights_grid.py의 중간 파일(lights_10s.bin.gz,
lights_100m.bin.gz)을 모두 읽는다. scipy가 더 필요하다.

    python validate_lights.py <data.sql> <격자 파일> [<격자 파일> ...]
"""
import gzip
import math
import re
import struct
import sys

import numpy as np
from scipy.stats import spearmanr

THRESHOLDS = [0.2, 0.2 * 10 ** 0.5, 2.0]   # NightAssessmentEngine: 감점 시작, 주의 문구, 끝까지 감점
FLOOR = 0.01                              # 배수 차를 잴 때의 하한. 이보다 작은 값은 모두 "없음"으로 본다

ROW = re.compile(r"^\s*\((\d+),\s*'((?:[^']|'')*)',\s*'(?:[^']|'')*',\s*([0-9.]+),\s*([0-9.]+),.*'(OPEN_SITE|FACILITY)',\s*'(\w+)'")
LIV = re.compile(r"^\s*WHEN\s+(\d+)\s+THEN\s+([0-9.]+)")


def read_spots(sql_path: str):
    spots, liv, in_liv = {}, {}, False
    for line in open(sql_path, encoding="utf-8"):
        m = ROW.match(line)
        if m:
            spots[int(m[1])] = (m[2], float(m[3]), float(m[4]), m[5])
        if "SET lights_in_view" in line:
            in_liv = True
            continue
        if in_liv:
            m = LIV.match(line)
            if m:
                liv[int(m[1])] = float(m[2])
            elif line.strip().startswith("END"):
                in_liv = False
    return [(name, lat, lon, liv[i]) for i, (name, lat, lon, kind) in sorted(spots.items())
            if kind == "OPEN_SITE" and i in liv]


def read_grid(path: str):
    """층마다 값의 배열(값 없음은 NaN)과 북, 서, 간격."""
    raw = gzip.open(path).read()
    magic = raw[:4]
    version, rows, cols, layers = struct.unpack(">iiii", raw[4:20])
    north, west, step = struct.unpack(">ddd", raw[20:44])
    if magic == b"LIVG":
        q = np.frombuffer(raw[44:], ">i2").reshape(layers, rows, cols).astype(np.int32)
        values = np.where(q <= -32767, np.nan, 10 ** (q / 1000.0))
    elif magic == b"SKYL":
        origin, width = struct.unpack(">dd", raw[44:60])
        code = np.frombuffer(raw[60:], np.uint8).reshape(layers, rows, cols)
        values = np.where(code == 255, np.nan, 10 ** (origin + (code + 0.5) * width))
    else:
        raise ValueError(f"모르는 파일: {path}")
    return values, north, west, step


def report(label, reference, values):
    bands = lambda v: np.digitize(v, THRESHOLDS)
    diff = np.abs(np.log10(np.maximum(values, FLOOR)) - np.log10(np.maximum(reference, FLOOR)))
    print(f"| {label} | {spearmanr(reference, values).statistic:.3f} | {10 ** np.median(diff):.2f}배 | "
          f"{10 ** np.percentile(diff, 90):.1f}배 | {(bands(values) == bands(reference)).mean() * 100:.0f}% | "
          f"{((values >= 2.0) == (reference >= 2.0)).mean() * 100:.0f}% |")


def main(sql_path: str, grid_paths) -> None:
    spots = read_spots(sql_path)
    print(f"열린 관측지 가운데 lights_in_view가 있는 곳 {len(spots)}")
    print("| 파일, 층 | 순위 상관 | 전형적 배수 차 | 90% 배수 차 | 네 구간 같음 | 2.0 같은 쪽 |")
    print("|---|---|---|---|---|---|")
    for path in grid_paths:
        values, north, west, step = read_grid(path)
        for layer in range(values.shape[0]):
            got, reference, missing = [], [], []
            for name, lat, lon, stored in spots:
                i, j = math.floor((north - lat) / step), math.floor((lon - west) / step)
                v = values[layer, i, j]
                if np.isnan(v):
                    missing.append(name)
                    continue
                got.append(v)
                reference.append(stored)
            report(f"{path.replace(chr(92), '/').split('/')[-1]}, {layer + 1}층 ({len(got)}곳, 값 없음 {missing})",
                   np.array(reference), np.array(got))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:])
