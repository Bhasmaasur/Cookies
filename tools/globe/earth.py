"""Writes app/src/main/res/raw/earth: where the home page's Earth has land, and where its cities shine at night.

    python3 tools/globe/earth.py land-50m.json

The outlines are Natural Earth's (public domain), as packed in the npm package world-atlas 2.0.2. Needs numpy and Pillow.

The dots lie in rows from the North Pole to the South Pole, all about as far apart. The file holds the number of rows (one
byte), how many dots each has (two bytes, the larger one first), and then two bits for every dot, the first in the lowest:
0 sea, 1 land, 2 land beside a great city, 3 land with a city.
"""
import json
import math
import pathlib
import sys

import numpy as np
from PIL import Image, ImageDraw

DOTS = 14000
FINE = 8  # parts of a degree
OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/res/raw/earth"

# The largest cities and those around which a country's lights gather: latitude, longitude, and 2 for the very largest.
CITIES = """
35.7 139.7 2;34.7 135.5 2;35.2 136.9 1;33.6 130.4 1;43.1 141.3 1;37.6 127.0 2;35.2 129.1 1;39.0 125.8 1;39.9 116.4 2;
39.1 117.2 2;31.2 121.5 2;32.1 118.8 1;30.3 120.2 1;30.6 114.3 1;23.1 113.3 2;22.5 114.1 2;29.6 106.5 2;30.7 104.1 2;
34.3 108.9 1;36.1 120.4 1;41.8 123.4 1;45.8 126.5 1;38.9 121.6 1;34.8 113.7 1;36.7 117.0 1;28.2 113.0 1;25.0 102.7 1;
26.1 119.3 1;43.8 87.6 1;36.1 103.8 1;25.0 121.5 2;22.6 120.3 1;14.6 121.0 2;10.3 123.9 1;7.1 125.6 1;21.0 105.8 1;
10.8 106.7 2;13.8 100.5 2;16.8 96.2 1;11.6 104.9 1;3.1 101.7 2;1.35 103.8 2;-6.2 106.8 2;-7.3 112.7 1;-6.9 107.6 1;
3.6 98.7 1;-5.1 119.4 1;23.8 90.4 2;22.3 91.8 1;22.6 88.4 2;28.6 77.2 2;19.1 72.9 2;13.0 77.6 2;13.1 80.3 2;
17.4 78.5 2;23.0 72.6 2;18.5 73.9 1;21.2 72.8 1;26.9 75.8 1;26.8 80.9 1;26.4 80.3 1;21.1 79.1 1;22.7 75.9 1;
23.3 77.4 1;25.6 85.1 1;30.9 75.9 1;31.6 74.9 1;9.9 76.3 1;11.0 77.0 1;17.7 83.3 1;20.3 85.8 1;26.1 91.7 1;
23.4 85.3 1;34.1 74.8 1;22.3 73.2 1;22.3 70.8 1;8.5 76.9 1;25.3 83.0 1;27.7 85.3 1;6.9 79.9 1;24.9 67.0 2;
31.5 74.3 2;31.4 73.1 1;33.6 73.1 1;30.2 71.5 1;34.0 71.5 1;34.5 69.2 1;41.3 69.3 1;43.2 76.9 1;35.7 51.4 2;
36.3 59.6 1;32.7 51.7 1;29.6 52.5 1;38.1 46.3 1;33.3 44.4 2;30.5 47.8 1;29.4 48.0 1;24.7 46.7 2;21.5 39.2 1;
26.4 50.1 1;25.2 55.3 2;24.5 54.4 1;25.3 51.5 1;23.6 58.5 1;15.4 44.2 1;33.5 36.3 1;33.9 35.5 1;32.1 34.8 1;
31.9 35.9 1;41.0 29.0 2;39.9 32.9 1;38.4 27.1 1;37.0 35.3 1;40.4 49.9 1;41.7 44.8 1;30.0 31.2 2;31.2 29.9 1;
15.6 32.5 1;9.0 38.7 1;-1.3 36.8 1;0.3 32.6 1;-6.8 39.3 1;2.0 45.3 1;6.5 3.4 2;7.4 3.9 1;9.1 7.5 1;12.0 8.5 1;
5.6 -0.2 1;5.3 -4.0 1;14.7 -17.4 1;12.6 -8.0 1;-4.3 15.3 2;-8.8 13.2 1;-15.4 28.3 1;-17.8 31.0 1;-26.2 28.0 2;
-25.7 28.2 1;-29.9 31.0 1;-33.9 18.4 1;-25.9 32.6 1;-18.9 47.5 1;36.8 3.1 1;36.8 10.2 1;33.6 -7.6 1;34.0 -6.8 1;
32.9 13.2 1;51.5 -0.1 2;53.5 -2.2 1;52.5 -1.9 1;55.9 -4.3 1;53.3 -6.3 1;48.9 2.4 2;45.8 4.8 1;43.3 5.4 1;43.6 1.4 1;
50.8 4.4 2;52.4 4.9 2;51.5 7.2 2;50.1 8.7 1;53.6 10.0 1;52.5 13.4 2;48.1 11.6 1;48.8 9.2 1;47.4 8.5 1;48.2 16.4 1;
50.1 14.4 1;52.2 21.0 1;50.3 19.0 1;47.5 19.0 1;44.4 26.1 1;42.7 23.3 1;44.8 20.5 1;38.0 23.7 1;45.5 9.2 2;
41.9 12.5 1;40.9 14.3 1;45.1 7.7 1;40.4 -3.7 2;41.4 2.2 1;39.5 -0.4 1;37.4 -6.0 1;38.7 -9.1 1;41.2 -8.6 1;
55.7 12.6 1;59.3 18.1 1;57.7 12.0 1;59.9 10.8 1;60.2 24.9 1;59.9 30.3 1;56.9 24.1 1;55.8 37.6 2;56.3 44.0 1;
55.8 49.1 1;53.2 50.2 1;56.8 60.6 1;55.2 61.4 1;55.0 82.9 1;55.0 73.4 1;56.0 92.9 1;48.7 44.5 1;47.2 39.7 1;
43.1 131.9 1;52.3 104.3 1;50.5 30.5 1;50.0 36.2 1;46.5 30.7 1;53.9 27.6 1;40.7 -74.0 2;40.0 -75.2 1;39.0 -76.9 2;
42.4 -71.1 1;43.7 -79.4 2;45.5 -73.6 1;45.4 -75.7 1;41.9 -87.6 2;42.3 -83.0 1;41.5 -81.7 1;40.4 -80.0 1;40.0 -83.0 1;
39.1 -84.5 1;38.6 -90.2 1;39.1 -94.6 1;45.0 -93.3 1;33.7 -84.4 2;35.2 -80.8 1;28.5 -81.4 1;27.9 -82.5 1;25.8 -80.2 2;
30.0 -90.1 1;29.8 -95.4 2;32.8 -96.8 2;30.3 -97.7 1;29.4 -98.5 1;36.2 -86.8 1;35.5 -97.5 1;39.7 -105.0 1;
33.4 -112.1 1;36.2 -115.1 1;40.8 -111.9 1;34.0 -118.2 2;32.7 -117.1 1;37.8 -122.4 2;38.6 -121.5 1;45.5 -122.7 1;
47.6 -122.3 1;49.3 -123.1 1;51.0 -114.1 1;53.5 -113.5 1;49.9 -97.1 1;61.2 -149.9 1;21.3 -157.9 1;19.4 -99.1 2;
20.7 -103.3 1;25.7 -100.3 1;19.0 -98.2 1;32.5 -117.0 1;21.1 -101.7 1;21.0 -89.6 1;14.6 -90.5 1;13.7 -89.2 1;
9.9 -84.1 1;9.0 -79.5 1;23.1 -82.4 1;18.5 -69.9 1;18.5 -72.3 1;18.4 -66.1 1;18.0 -76.8 1;4.7 -74.1 2;6.2 -75.6 1;
3.4 -76.5 1;11.0 -74.8 1;10.5 -66.9 1;10.7 -71.6 1;-0.2 -78.5 1;-2.2 -79.9 1;-12.0 -77.0 2;-16.5 -68.1 1;
-17.8 -63.2 1;-23.5 -46.6 2;-22.9 -43.2 2;-19.9 -43.9 1;-15.8 -47.9 1;-12.97 -38.5 1;-8.05 -34.9 1;-3.7 -38.5 1;
-1.5 -48.5 1;-3.1 -60.0 1;-25.4 -49.3 1;-30.0 -51.2 1;-16.7 -49.3 1;-34.6 -58.4 2;-31.4 -64.2 1;-32.9 -60.7 1;
-34.9 -56.2 1;-25.3 -57.6 1;-33.4 -70.6 2;-36.8 -73.0 1;-33.9 151.2 2;-37.8 145.0 2;-27.5 153.0 1;-32.0 115.9 1;
-34.9 138.6 1;-36.8 174.8 1;-41.3 174.8 1;-9.4 147.2 1;-12.5 130.8 1;
"""


def rings(path):
    atlas = json.loads(pathlib.Path(path).read_text())
    (sx, sy), (tx, ty) = atlas["transform"]["scale"], atlas["transform"]["translate"]
    arcs = []
    for arc in atlas["arcs"]:
        x = y = 0
        line = []
        for dx, dy in arc:
            x, y = x + dx, y + dy
            line.append((x * sx + tx, y * sy + ty))
        arcs.append(line)
    for shape in atlas["objects"]["land"]["geometries"]:
        for polygon in shape["arcs"] if shape["type"] == "MultiPolygon" else [shape["arcs"]]:
            for i, ring in enumerate(polygon):
                line = []
                for a in ring:
                    part = arcs[a] if a >= 0 else arcs[~a][::-1]
                    line += part[1:] if line else part
                yield i > 0, line


def land(path):
    picture = Image.new("L", (360 * FINE, 180 * FINE), 0)
    draw = ImageDraw.Draw(picture)
    for hole, ring in rings(path):
        # A shape that crosses 180 degrees goes on beyond it, and is drawn on both sides.
        line = [ring[0]]
        for x, y in ring[1:]:
            line.append((x - 360 * round((x - line[-1][0]) / 360), y))
        if abs(line[-1][0] - line[0][0]) > 180:  # Antarctica, all the way round
            line += [(line[-1][0], -90), (line[0][0], -90)]
        for turn in (-360, 0, 360):
            draw.polygon([((x + turn + 180) * FINE, (90 - y) * FINE) for x, y in line], fill=0 if hole else 255)
    return np.asarray(picture) > 0


def main(path):
    ground = land(path)
    apart = math.sqrt(4 * math.pi / DOTS)
    rows = round(math.pi / apart)
    counts, places = [], []
    for k in range(rows):
        lat = 90 - (k + 0.5) * 180 / rows
        n = max(1, round(2 * math.pi * math.cos(math.radians(lat)) / apart))
        counts.append(n)
        places += [(lat, 360 * (j + (k % 2) * 0.5) / n - 180) for j in range(n)]
    lat, lon = np.array(places).T
    dots = ground[((90 - lat) * FINE).astype(int), ((lon + 180) * FINE).astype(int) % (360 * FINE)].astype(int)

    def direction(a, o):
        a, o = np.radians(a), np.radians(o)
        return np.stack([np.cos(a) * np.sin(o), np.sin(a), np.cos(a) * np.cos(o)], -1)

    at = direction(lat, lon)
    for city in CITIES.replace("\n", "").strip(";").split(";"):
        a, o, size = map(float, city.split())
        near = np.argsort(-(at @ direction(a, o)))[:7]
        # An island that fell between the dots gets one for its city.
        near = [i for i in near if dots[i]] or near[:1]
        dots[near[0]] = 3
        if size == 2:
            for i in near[1:3]:
                dots[i] = max(dots[i], 2)
    dots = np.concatenate([dots, np.zeros(-len(dots) % 4, int)]).reshape(-1, 4)
    packed = (dots << np.array([0, 2, 4, 6])).sum(1).astype("uint8").tobytes()
    OUT.write_bytes(bytes([rows]) + b"".join(n.to_bytes(2, "big") for n in counts) + packed)
    print(f"{OUT.stat().st_size} bytes: {rows} rows, {sum(counts)} dots, {(dots > 0).sum()} on land, {(dots == 3).sum()} with a city")


main(sys.argv[1])
