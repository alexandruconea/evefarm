ALTER TABLE location_cache ADD COLUMN type_id INTEGER;

UPDATE location_cache SET cached_at = '' WHERE location_type IN ('station', 'structure');

UPDATE table_column_state
SET columns_json = replace(replace(columns_json, '"location",', ''), ',"location"', '')
WHERE panel_key = 'assets';
