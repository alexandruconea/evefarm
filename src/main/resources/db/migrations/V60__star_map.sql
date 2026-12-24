CREATE TABLE sde_map_system (
  system_id           INTEGER PRIMARY KEY,
  name                TEXT NOT NULL,
  security            REAL NOT NULL,
  constellation_id    INTEGER NOT NULL,
  constellation_name  TEXT NOT NULL,
  region_id           INTEGER NOT NULL,
  region_name         TEXT NOT NULL,
  map_x               REAL NOT NULL,
  map_y               REAL NOT NULL,
  x                   REAL NOT NULL,
  y                   REAL NOT NULL,
  z                   REAL NOT NULL
);

CREATE TABLE sde_map_gate (
  from_system_id  INTEGER NOT NULL,
  to_system_id    INTEGER NOT NULL,
  PRIMARY KEY (from_system_id, to_system_id)
) WITHOUT ROWID;

CREATE TABLE sde_map_station (
  station_id  INTEGER PRIMARY KEY,
  system_id   INTEGER NOT NULL,
  name        TEXT NOT NULL
);
