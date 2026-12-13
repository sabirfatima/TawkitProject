-- Fonctions admin : fonds d'écran et ajustements des horaires de prière.
-- Peut être relancé sans danger :
--   psql -U salat_user -d salat_db -f sql/admin_features.sql
-- (Le décalage hégirien, calculé automatiquement par l'API, utilise la table app_setting déjà existante.)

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

-- Horaires reçus de l'API Aladhan, gardés par ville et par jour (évite de réinterroger l'API à chaque lancement)
CREATE TABLE IF NOT EXISTS prayer_time_cache (
  city_id INT NOT NULL REFERENCES city(id) ON DELETE CASCADE,
  day DATE NOT NULL,
  method_id INT NOT NULL,
  fajr TIME NOT NULL,
  sunrise TIME NOT NULL,
  dhuhr TIME NOT NULL,
  asr TIME NOT NULL,
  maghrib TIME NOT NULL,
  isha TIME NOT NULL,
  fetched_at TIMESTAMP NOT NULL DEFAULT now(),
  PRIMARY KEY (city_id, day)
);
