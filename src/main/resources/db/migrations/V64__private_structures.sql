ALTER TABLE location_cache ADD COLUMN looked_up_at TEXT;

UPDATE location_cache SET name = 'Private Structure #' || location_id
WHERE name = 'Unknown Structure #' || location_id;
