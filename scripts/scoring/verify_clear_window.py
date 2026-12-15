"""예보가 말한 추천 시간대에 하늘이 실제로 맑았는지 확인한다.

docs/SCORING.md "맑은 구간 둘레의 구름"의 표를 만든 스크립트다. 전날 예보를 NightAssessmentEngine과 같은 규칙으로 읽어
추천 구간을 고르고, 그 구간의 실제 운량을 기상 관측소의 SYNOP 전문과 맞춰 본다. 달과 불빛은 보지 않는다.

  예보: Open-Meteo Previous Runs API(ecmwf_ifs025), https://open-meteo.com/en/docs/previous-runs-api
  관측: NOAA Global Hourly(ISD), https://noaa-global-hourly-pds.s3.amazonaws.com/index.html

사용법: python scripts/scoring/verify_clear_window.py <내려받은 자료를 둘 폴더> [--obscured missing|cloudy]
pandas가 필요하다.
"""
import argparse
import json
import math
import urllib.request
from pathlib import Path

import pandas as pd

STATIONS = {
    47100: ("대관령", 37.683, 128.717), 47101: ("춘천", 37.900, 127.733), 47105: ("강릉", 37.771, 128.868),
    47114: ("원주", 37.338, 127.947), 47131: ("청주", 36.633, 127.450), 47135: ("추풍령", 36.217, 127.983),
    47136: ("안동", 36.567, 128.700), 47146: ("전주", 35.833, 127.117), 47184: ("제주", 33.517, 126.533),
    47192: ("진주", 35.167, 128.033),
}
START, END = "2024-01-01", "2025-08-24"
HOUR = pd.Timedelta(hours=1)
CLEAR_FORECAST = 30  # %, 엔진의 CLEAR_CLOUD_COVER_MAX
CLEAR_OKTAS = 2      # 8분위 2는 25%. 30% 이하에 드는 가장 큰 값이다


def download(url, path):
    if not path.exists():
        with urllib.request.urlopen(url, timeout=180) as response:
            path.write_bytes(response.read())
    return path


def sun_altitude(lat, lon, time):
    """Astronomical Almanac의 저정밀 태양 위치 식. 어두운 칸을 가르기에 충분하다."""
    d = time.timestamp() / 86400 + 2440587.5 - 2451545.0
    g = math.radians((357.529 + 0.98560028 * d) % 360)
    ecliptic = math.radians((280.459 + 0.98564736 * d) % 360 + 1.915 * math.sin(g) + 0.020 * math.sin(2 * g))
    obliquity = math.radians(23.439)
    ra = math.atan2(math.cos(obliquity) * math.sin(ecliptic), math.cos(ecliptic))
    dec = math.asin(math.sin(obliquity) * math.sin(ecliptic))
    hour_angle = math.radians((280.46061837 + 360.98564736629 * d + lon) % 360) - ra
    phi = math.radians(lat)
    return math.degrees(math.asin(
        math.sin(phi) * math.sin(dec) + math.cos(phi) * math.cos(dec) * math.cos(hour_angle)))


def observed_oktas(station, folder, obscured):
    frames = []
    for year in (2024, 2025):
        url = f"https://noaa-global-hourly-pds.s3.amazonaws.com/{year}/{station}099999.csv"
        path = download(url, folder / f"{year}-{station}.csv")
        frames.append(pd.read_csv(path, low_memory=False, usecols=["DATE", "GF1", "REM"]))
    rows = pd.concat(frames)
    # GF1은 운량이 0인 전문을 빈칸으로 남긴다. 그래서 전문의 Nddff 묶음에서 N을 먼저 읽는다.
    oktas = pd.to_numeric(rows.REM.str.extract(r"47\d{3} [\d/]{5} (\d)[\d/]{4}")[0])
    oktas = oktas.fillna(pd.to_numeric(rows.GF1.str[:2]))
    # 9는 하늘을 가려낼 수 없었다는 뜻이다
    rows["oktas"] = oktas.where(oktas <= 8, 8 if obscured == "cloudy" else float("nan")).where(oktas.notna())
    rows["time"] = pd.to_datetime(rows.DATE, utc=True)
    rows = rows[rows.time.dt.minute == 0].dropna(subset=["oktas"])
    return rows.sort_values("oktas").drop_duplicates("time").set_index("time").oktas


def forecast_cloud(station, lat, lon, folder):
    url = ("https://previous-runs-api.open-meteo.com/v1/forecast?models=ecmwf_ifs025"
           f"&latitude={lat}&longitude={lon}&hourly=cloud_cover_previous_day1&start_date={START}&end_date={END}")
    hourly = json.loads(download(url, folder / f"forecast-{station}.json").read_text())["hourly"]
    return pd.Series(hourly["cloud_cover_previous_day1"], index=pd.to_datetime(hourly["time"], utc=True))


def clear_windows(clear):
    windows, start = [], None
    for i, value in enumerate([*clear, False]):
        if value and start is None:
            start = i
        elif not value and start is not None:
            windows.append((start, i))
            start = None
    return windows


def nights(station, lat, lon, folder, obscured):
    forecast = forecast_cloud(station, lat, lon, folder)
    observed = observed_oktas(station, folder, obscured)
    for date in pd.date_range(START, pd.Timestamp(END) - pd.Timedelta(days=2), tz="Asia/Seoul"):
        slots = [date + (12 + i) * HOUR for i in range(24)]
        dark = [t for t in slots if max(sun_altitude(lat, lon, t), sun_altitude(lat, lon, t + HOUR)) <= -12]
        cloud = forecast.reindex([t.tz_convert("UTC") for t in dark]).tolist()
        if any(pd.isna(c) for c in cloud):
            continue
        windows = clear_windows([c <= CLEAR_FORECAST for c in cloud])
        if not windows:
            continue
        early = [t + HOUR <= date + 26 * HOUR for t in dark]
        start, end = max(windows, key=lambda w: sum(
            (100 - cloud[i]) * (1 if early[i] else 0.5) for i in range(*w)))
        sky = observed.reindex([t.tz_convert("UTC") for t in dark[start:end]])
        if sky.isna().any():
            continue
        yield {
            "early_hours": sum(early[start:end]),
            "mostly_clear": sum(b - a for a, b in windows) * 2 >= len(dark),
            "cloudy_both_sides": start > 0 and end < len(dark),
            "clear_share": (sky <= CLEAR_OKTAS).mean(),
            "all_cloudy": not (sky <= CLEAR_OKTAS).any(),
        }


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("folder", type=Path)
    parser.add_argument("--obscured", choices=["missing", "cloudy"], default="missing",
                        help="하늘을 가려낼 수 없었던 시간을 빼거나(missing) 흐린 것으로 센다(cloudy)")
    args = parser.parse_args()
    args.folder.mkdir(parents=True, exist_ok=True)

    table = pd.DataFrame(
        row for station, (_, lat, lon) in STATIONS.items()
        for row in nights(station, lat, lon, args.folder, args.obscured))
    three_hours = table[table.early_hours >= 3]
    print(three_hours.groupby(["mostly_clear", "cloudy_both_sides"]).agg(
        nights=("clear_share", "size"), clear_share=("clear_share", "mean"),
        all_cloudy=("all_cloudy", "mean")).round(2).to_string())


if __name__ == "__main__":
    main()
