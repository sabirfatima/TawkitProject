-- Fonctions admin : fonds d'écran et ajustements des horaires de prière.
-- Peut être relancé sans danger :
--   psql -U salat_user -d salat_db -f sql/admin_features.sql
-- (Le décalage hégirien utilise la table app_setting déjà existante.)

CREATE TABLE IF NOT EXISTS wallpaper (
  id SERIAL PRIMARY KEY,
  name VARCHAR(150) NOT NULL,
  image BYTEA NOT NULL,
  approved BOOLEAN NOT NULL DEFAULT FALSE,
  created_by INT REFERENCES app_user(id) ON DELETE SET NULL,
  created_at TIMESTAMP NOT NULL DEFAULT now()
);

-- Corrections en minutes, par ville, ajoutées aux horaires calculés
CREATE TABLE IF NOT EXISTS prayer_adjustment (
  city_id INT PRIMARY KEY REFERENCES city(id) ON DELETE CASCADE,
  fajr INT NOT NULL DEFAULT 0 CHECK (fajr BETWEEN -30 AND 30),
  sunrise INT NOT NULL DEFAULT 0 CHECK (sunrise BETWEEN -30 AND 30),
  dhuhr INT NOT NULL DEFAULT 0 CHECK (dhuhr BETWEEN -30 AND 30),
  asr INT NOT NULL DEFAULT 0 CHECK (asr BETWEEN -30 AND 30),
  maghrib INT NOT NULL DEFAULT 0 CHECK (maghrib BETWEEN -30 AND 30),
  isha INT NOT NULL DEFAULT 0 CHECK (isha BETWEEN -30 AND 30)
);
