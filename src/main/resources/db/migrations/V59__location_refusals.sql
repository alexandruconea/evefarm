CREATE TABLE location_refusal (
  location_id   INTEGER NOT NULL,
  character_id  INTEGER NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
  refused_at    TEXT NOT NULL,
  PRIMARY KEY (location_id, character_id)
);
