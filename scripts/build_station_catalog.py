"""Build the Android station database from three Île-de-France Mobilités JSON exports."""

import argparse
from collections import Counter, defaultdict
from contextlib import closing
import json
from pathlib import Path
import re
import sqlite3
from tempfile import TemporaryDirectory


DEPARTMENTS = {"75", "77", "78", "91", "92", "93", "94", "95"}
MODES = {"Metro": "METRO", "RapidTransit": "RER", "LocalTrain": "TRANSILIEN"}
OPERATORS = {"RATP": "RATP", "SNCF": "SNCF", "SVCO": "SNCF"}


def read_export(directory, name):
    return json.loads((directory / f"{name}.json").read_text(encoding="utf-8"))


def parse_rgb(value):
    value = (value or "").strip().removeprefix("#")
    return int(value, 16) if re.fullmatch(r"[0-9a-fA-F]{6}", value) else None


def build_catalog(directory, destination):
    reference_lines = {
        row["id_line"]: row for row in read_export(directory, "referentiel-des-lignes")
    }
    operator_names = {
        row["operatorref"]: row["operatorname"] for row in reference_lines.values()
    }
    zones_by_stop = {"arrid": defaultdict(set), "zdaid": defaultdict(set)}
    for row in read_export(directory, "relations"):
        if row["zdcid"]:
            for field, index in zones_by_stop.items():
                if row[field]:
                    index[row[field]].add((row["zdcid"], row["pdeid"]))

    stations = defaultdict(dict)
    interchanges = {}
    lines = {}
    station_lines = set()
    for stop in read_export(directory, "arrets-lignes"):
        mode = MODES.get(stop["mode"])
        if mode is None or (stop["code_insee"] or "")[:2] not in DEPARTMENTS:
            continue

        line_id = stop["id"].removeprefix("IDFM:")
        line = reference_lines[line_id]
        if line["status"] != "active":
            continue
        secondary_codes = re.findall(r"\d+", line["additionaloperators"] or "")
        operators = [
            stop["operatorname"],
            line["operatorname"],
            *(operator_names[code] for code in secondary_codes),
        ]
        labels = sorted({OPERATORS[name] for name in operators if name in OPERATORS})
        if not labels:
            continue

        stop_id = stop["stop_id"]
        id_type = "zdaid" if stop_id.startswith("IDFM:monomodalStopPlace:") else "arrid"
        matches = zones_by_stop[id_type][stop_id.rsplit(":", 1)[-1]]
        if len(matches) != 1:
            raise ValueError(f"{stop_id}: expected one correspondence zone, found {matches}")
        zone, interchange = next(iter(matches))
        if zone in interchanges and interchanges[zone] != interchange:
            raise ValueError(f"Conflicting interchanges for zone {zone}")
        interchanges[zone] = interchange
        point = stop["pointgeo"]
        stations[zone][stop_id] = (stop["stop_name"], point["lat"], point["lon"])
        lines[line_id] = (
            line_id,
            mode,
            line["shortname_line"] or stop["shortname"],
            " · ".join(labels),
            parse_rgb(line.get("colourweb_hexa")),
            parse_rgb(line.get("textcolourweb_hexa")),
        )
        station_lines.add((zone, line_id))

    station_rows = []
    for zone, stops in sorted(stations.items()):
        entries = sorted(stops.values())
        name = Counter(entry[0] for entry in entries).most_common(1)[0][0]
        coordinates = sorted({(lat, lon) for _, lat, lon in entries})
        latitude = sum(lat for lat, _ in coordinates) / len(coordinates)
        longitude = sum(lon for _, lon in coordinates) / len(coordinates)
        station_rows.append((zone, name, latitude, longitude, interchanges[zone]))
    if not station_rows:
        raise ValueError("No stations found in the selected region and modes")

    destination.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=destination.parent) as temp_dir:
        database_path = Path(temp_dir, "stations.sqlite3")
        with closing(sqlite3.connect(database_path)) as database, database:
            database.executescript("""
                PRAGMA user_version = 2;
                PRAGMA foreign_keys = ON;
                CREATE TABLE stations (
                    id TEXT PRIMARY KEY NOT NULL,
                    name TEXT NOT NULL,
                    latitude REAL NOT NULL,
                    longitude REAL NOT NULL,
                    interchange_id TEXT
                );
                CREATE TABLE lines (
                    id TEXT PRIMARY KEY NOT NULL,
                    mode TEXT NOT NULL,
                    name TEXT NOT NULL,
                    operators TEXT NOT NULL,
                    background_rgb INTEGER,
                    foreground_rgb INTEGER
                );
                CREATE TABLE station_lines (
                    station_id TEXT NOT NULL REFERENCES stations(id),
                    line_id TEXT NOT NULL REFERENCES lines(id),
                    PRIMARY KEY (station_id, line_id)
                ) WITHOUT ROWID;
            """)
            database.executemany("INSERT INTO stations VALUES (?, ?, ?, ?, ?)", station_rows)
            database.executemany("INSERT INTO lines VALUES (?, ?, ?, ?, ?, ?)", sorted(lines.values()))
            database.executemany("INSERT INTO station_lines VALUES (?, ?)", sorted(station_lines))
        database_path.replace(destination)

    print(f"{len(stations)} stations, {len(lines)} lines, {len(station_lines)} station–line links")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("exports", type=Path, help="directory containing the three IDFM JSON exports")
    parser.add_argument(
        "--output",
        type=Path,
        default=Path(__file__).resolve().parents[1] / "app/src/main/assets/stations.sqlite3",
    )
    args = parser.parse_args()
    build_catalog(args.exports, args.output)
