
CREATE TABLE country (
  id SERIAL PRIMARY KEY,
  iso_code CHAR(2) UNIQUE NOT NULL,
  name_fr VARCHAR(100) NOT NULL, name_ar VARCHAR(100), name_en VARCHAR(100)
);

CREATE TABLE calculation_method (
  id SERIAL PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  adhan_code VARCHAR(40) NOT NULL,
  fajr_angle NUMERIC(4,1), isha_angle NUMERIC(4,1)
);

CREATE TABLE city (
  id SERIAL PRIMARY KEY,
  country_id INT NOT NULL REFERENCES country(id),
  method_id INT REFERENCES calculation_method(id),
  name_fr VARCHAR(100) NOT NULL, name_ar VARCHAR(100), name_en VARCHAR(100),
  latitude NUMERIC(9,6) NOT NULL, longitude NUMERIC(9,6) NOT NULL,
  timezone VARCHAR(60) NOT NULL
);

CREATE TABLE reciter (
  id SERIAL PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  audio_base_url VARCHAR(300),
  active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE app_user (
  id SERIAL PRIMARY KEY,
  username VARCHAR(50) UNIQUE NOT NULL,
  email VARCHAR(120) UNIQUE NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  role VARCHAR(20) NOT NULL DEFAULT 'USER' CHECK (role IN ('SUPER_ADMIN','ADMIN','USER')),
  city_id INT REFERENCES city(id),
  active BOOLEAN NOT NULL DEFAULT TRUE,
  failed_attempts INT NOT NULL DEFAULT 0,
  locked_until TIMESTAMP,
  created_at TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE user_preference (
  user_id INT PRIMARY KEY REFERENCES app_user(id) ON DELETE CASCADE,
  language VARCHAR(5) NOT NULL DEFAULT 'fr',
  theme VARCHAR(10) NOT NULL DEFAULT 'light',
  time_format INT NOT NULL DEFAULT 24,
  notifications BOOLEAN NOT NULL DEFAULT TRUE,
  quote_mode VARCHAR(12) NOT NULL DEFAULT 'RANDOM',
  quote_duration_sec INT NOT NULL DEFAULT 30,
  reciter_id INT REFERENCES reciter(id),
  play_mode VARCHAR(12) NOT NULL DEFAULT 'CONTINUOUS',
  volume INT NOT NULL DEFAULT 70,
  font_size INT NOT NULL DEFAULT 18,
  hijri_offset INT NOT NULL DEFAULT 0,
  last_surah INT, last_ayah INT
);

CREATE TABLE app_setting (
  key VARCHAR(60) PRIMARY KEY,
  value VARCHAR(300) NOT NULL
);

CREATE TABLE holiday (
  id SERIAL PRIMARY KEY,
  type VARCHAR(10) NOT NULL CHECK (type IN ('ISLAMIC','NATIONAL')),
  country_id INT REFERENCES country(id),
  hijri_month INT, hijri_day INT,
  greg_month INT, greg_day INT,
  name_fr VARCHAR(150) NOT NULL, name_ar VARCHAR(150), name_en VARCHAR(150)
);

-- Tables complémentaires (audit, Coran, hadiths, annonces)
CREATE TABLE IF NOT EXISTS audit_log (
  id BIGSERIAL PRIMARY KEY,
  user_id INT REFERENCES app_user(id) ON DELETE SET NULL,
  action VARCHAR(60) NOT NULL, entity VARCHAR(60), details TEXT,
  created_at TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS surah (
  id INT PRIMARY KEY,
  name_ar VARCHAR(60) NOT NULL, name_fr VARCHAR(60), name_en VARCHAR(60),
  ayah_count INT NOT NULL, revelation_type VARCHAR(10)
);

CREATE TABLE IF NOT EXISTS ayah (
  id SERIAL PRIMARY KEY,
  surah_id INT NOT NULL REFERENCES surah(id),
  number INT NOT NULL,
  text_ar TEXT NOT NULL,
  UNIQUE (surah_id, number)
);

CREATE TABLE IF NOT EXISTS ayah_translation (
  ayah_id INT NOT NULL REFERENCES ayah(id) ON DELETE CASCADE,
  lang VARCHAR(5) NOT NULL,
  translator VARCHAR(80) NOT NULL,
  text TEXT NOT NULL,
  PRIMARY KEY (ayah_id, lang, translator)
);

CREATE TABLE IF NOT EXISTS hadith_book (
  id SERIAL PRIMARY KEY,
  name_ar VARCHAR(100) NOT NULL, name_fr VARCHAR(100), name_en VARCHAR(100)
);

CREATE TABLE IF NOT EXISTS hadith (
  id SERIAL PRIMARY KEY,
  book_id INT NOT NULL REFERENCES hadith_book(id),
  number INT,
  text_ar TEXT NOT NULL, text_fr TEXT, text_en TEXT,
  source VARCHAR(200)
);

CREATE TABLE IF NOT EXISTS announcement (
  id SERIAL PRIMARY KEY,
  city_id INT REFERENCES city(id),
  title_fr VARCHAR(200) NOT NULL, title_ar VARCHAR(200), title_en VARCHAR(200),
  body_fr TEXT, body_ar TEXT, body_en TEXT,
  start_date DATE NOT NULL, end_date DATE NOT NULL,
  created_by INT REFERENCES app_user(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_ayah_surah   ON ayah(surah_id);
CREATE INDEX IF NOT EXISTS idx_hadith_book  ON hadith(book_id);
CREATE INDEX IF NOT EXISTS idx_audit_created ON audit_log(created_at);
