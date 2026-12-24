CREATE TABLE sde_jump_ship (
  type_id                   INTEGER PRIMARY KEY,
  name                      TEXT NOT NULL,
  group_id                  INTEGER NOT NULL,
  group_name                TEXT NOT NULL,
  jump_range                REAL NOT NULL,
  fuel_type_id              INTEGER NOT NULL,
  fuel_name                 TEXT NOT NULL,
  fuel_volume               REAL NOT NULL,
  fuel_per_light_year       REAL NOT NULL,
  fuel_saving               REAL NOT NULL,
  fuel_bay                  REAL NOT NULL,
  fatigue_share             REAL NOT NULL,
  low_slots                 INTEGER NOT NULL,
  allowed_in_high_security  INTEGER NOT NULL
);

CREATE TABLE sde_jump_ship_skill (
  type_id   INTEGER NOT NULL,
  skill_id  INTEGER NOT NULL,
  level     INTEGER NOT NULL,
  PRIMARY KEY (type_id, skill_id)
) WITHOUT ROWID;
