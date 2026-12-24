ALTER TABLE sde_map_station ADD COLUMN type_id INTEGER;
ALTER TABLE sde_map_station ADD COLUMN corporation_id INTEGER;
ALTER TABLE sde_map_station ADD COLUMN corporation_name TEXT;
ALTER TABLE sde_map_station ADD COLUMN faction_id INTEGER;
ALTER TABLE sde_map_station ADD COLUMN faction_name TEXT;
ALTER TABLE sde_map_station ADD COLUMN services TEXT NOT NULL DEFAULT '';

CREATE INDEX idx_sde_agent_station ON sde_agent(station_id);

DELETE FROM app_settings WHERE key = 'star_map_imported_at';
