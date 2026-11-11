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