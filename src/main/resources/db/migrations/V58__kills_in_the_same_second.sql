CREATE TABLE character_kills_new (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  character_id  INTEGER NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
  killed_at     TEXT NOT NULL,
  npc_name      TEXT NOT NULL,
  occurrence    INTEGER NOT NULL DEFAULT 1,
  faction_label TEXT NOT NULL,
  solar_system  TEXT,
  bounty        REAL,
  UNIQUE(character_id, killed_at, npc_name, occurrence)
);

INSERT INTO character_kills_new(id, character_id, killed_at, npc_name, faction_label, solar_system, bounty)
SELECT id, character_id, killed_at, npc_name, faction_label, solar_system, bounty FROM character_kills;

DROP TABLE character_kills;

ALTER TABLE character_kills_new RENAME TO character_kills;

CREATE INDEX idx_character_kills_char_time ON character_kills(character_id, killed_at);
CREATE INDEX idx_character_kills_faction ON character_kills(faction_label);
