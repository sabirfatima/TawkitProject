-- Import du Coran depuis les fichiers Tanzil : texte arabe + traductions française et anglaise.
-- À lancer depuis la racine du projet (TawkitProject) avec psql.
-- Fichiers attendus dans sql/data/ :
--   quran-uthmani.txt, fr.hamidullah.txt, en.ahmedali.txt
-- Le script peut être relancé sans danger : il met à jour les lignes existantes.

\set ON_ERROR_STOP on
\encoding UTF8

BEGIN;

-- Tables temporaires : chaque ligne du fichier est lue telle quelle.
CREATE TEMP TABLE stage_ar (line TEXT);
CREATE TEMP TABLE stage_fr (line TEXT);
CREATE TEMP TABLE stage_en (line TEXT);

\copy stage_ar FROM 'sql/data/quran-uthmani.txt' WITH (FORMAT csv, DELIMITER E'\x02', QUOTE E'\x01')
\copy stage_fr FROM 'sql/data/fr.hamidullah.txt' WITH (FORMAT csv, DELIMITER E'\x02', QUOTE E'\x01')
\copy stage_en FROM 'sql/data/en.ahmedali.txt' WITH (FORMAT csv, DELIMITER E'\x02', QUOTE E'\x01')

-- Texte arabe : lignes "sourate|verset|texte" (les lignes de commentaire # sont ignorées).
INSERT INTO ayah (surah_id, number, text_ar)
SELECT m[1]::int, m[2]::int, btrim(m[3], E' \r')
FROM (SELECT regexp_match(line, '^([0-9]+)\|([0-9]+)\|(.*)$') AS m FROM stage_ar) s
WHERE m IS NOT NULL
ON CONFLICT (surah_id, number) DO UPDATE SET text_ar = EXCLUDED.text_ar;

-- Traduction française.
INSERT INTO ayah_translation (ayah_id, lang, translator, text)
SELECT a.id, 'fr', 'Hamidullah', btrim(s.m[3], E' \r')
FROM (SELECT regexp_match(line, '^([0-9]+)\|([0-9]+)\|(.*)$') AS m FROM stage_fr) s
JOIN ayah a ON a.surah_id = s.m[1]::int AND a.number = s.m[2]::int
WHERE s.m IS NOT NULL
ON CONFLICT (ayah_id, lang, translator) DO UPDATE SET text = EXCLUDED.text;

-- Traduction anglaise.
INSERT INTO ayah_translation (ayah_id, lang, translator, text)
SELECT a.id, 'en', 'Ahmed Ali', btrim(s.m[3], E' \r')
FROM (SELECT regexp_match(line, '^([0-9]+)\|([0-9]+)\|(.*)$') AS m FROM stage_en) s
JOIN ayah a ON a.surah_id = s.m[1]::int AND a.number = s.m[2]::int
WHERE s.m IS NOT NULL
ON CONFLICT (ayah_id, lang, translator) DO UPDATE SET text = EXCLUDED.text;

-- Contrôles : doivent donner 6236 versets et 6236 traductions par langue.
SELECT count(*) AS versets FROM ayah;
SELECT lang, translator, count(*) AS traductions FROM ayah_translation GROUP BY lang, translator ORDER BY lang;

-- Sourates dont le nombre de versets annoncé ne correspond pas aux versets importés
-- (aucune ligne attendue si la table surah est complète et correcte).
SELECT s.id, s.ayah_count AS annonce, count(a.id) AS importe
FROM surah s LEFT JOIN ayah a ON a.surah_id = s.id
GROUP BY s.id, s.ayah_count
HAVING s.ayah_count <> count(a.id)
ORDER BY s.id
LIMIT 10;

COMMIT;