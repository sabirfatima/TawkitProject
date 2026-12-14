-- Colonnes utilisées par la gestion des annonces nationales et le bandeau visiteur.
-- Sans risque : une colonne déjà présente est conservée telle quelle.
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS media_type  VARCHAR(20) DEFAULT 'TEXT';
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS media_url   TEXT;
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS target_url  TEXT;
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS source_type VARCHAR(30) DEFAULT 'MANUAL';
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS status      VARCHAR(20) DEFAULT 'PENDING';
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS approved_by INT REFERENCES app_user(id) ON DELETE SET NULL;
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP;
