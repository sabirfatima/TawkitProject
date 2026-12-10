-- Import des hadiths (arabe + anglais) : Sahih al-Bukhari, Sahih Muslim, Riyad as-Salihin.
-- Source : dépôt AhmedBaset/hadith-json (données issues de Sunnah.com), version v1.2.0.
-- À lancer depuis la racine du projet (TawkitProject) avec psql.
-- Fichiers attendus dans sql/data/ : bukhari.json, muslim.json, riyad_assalihin.json
-- Le script peut être relancé sans danger : les hadiths déjà présents (même livre,
-- même numéro) ne sont pas réinsérés. La colonne text_fr reste vide (traduction à ajouter plus tard).

\set ON_ERROR_STOP on
\encoding UTF8

BEGIN;

-- Chaque fichier JSON tient sur une seule ligne : il est lu tel quel dans une table temporaire.
CREATE TEMP TABLE raw_bukhari (id SERIAL, j TEXT);
CREATE TEMP TABLE raw_muslim (id SERIAL, j TEXT);
CREATE TEMP TABLE raw_riyad (id SERIAL, j TEXT);

\copy raw_bukhari (j) FROM 'sql/data/bukhari.json' WITH (FORMAT csv, DELIMITER E'\x02', QUOTE E'\x01')
\copy raw_muslim (j) FROM 'sql/data/muslim.json' WITH (FORMAT csv, DELIMITER E'\x02', QUOTE E'\x01')
\copy raw_riyad (j) FROM 'sql/data/riyad_assalihin.json' WITH (FORMAT csv, DELIMITER E'\x02', QUOTE E'\x01')

-- Fonction temporaire : crée le livre s'il n'existe pas, puis insère ses hadiths.
-- Les espaces multiples et les retours à la ligne du texte arabe sont ramenés à un seul espace.
CREATE FUNCTION pg_temp.import_book(doc jsonb, p_name_fr TEXT) RETURNS INT AS $$
DECLARE
    v_book_id INT;
    v_count INT;
BEGIN
    SELECT id INTO v_book_id
    FROM hadith_book
    WHERE name_en = doc #>> '{metadata,english,title}'
    LIMIT 1;

    IF v_book_id IS NULL THEN
        INSERT INTO hadith_book (name_ar, name_fr, name_en)
        VALUES (doc #>> '{metadata,arabic,title}', p_name_fr, doc #>> '{metadata,english,title}')
        RETURNING id INTO v_book_id;
    END IF;

    INSERT INTO hadith (book_id, number, text_ar, text_en, source)
    SELECT v_book_id,
           (h ->> 'idInBook')::int,
           btrim(regexp_replace(h ->> 'arabic', '\s+', ' ', 'g')),
           NULLIF(btrim(regexp_replace(
               concat_ws(' ', h #>> '{english,narrator}', h #>> '{english,text}'),
               '\s+', ' ', 'g')), ''),
           p_name_fr
    FROM jsonb_array_elements(doc -> 'hadiths') h
    WHERE btrim(coalesce(h ->> 'arabic', '')) <> ''
      AND NOT EXISTS (
          SELECT 1 FROM hadith x
          WHERE x.book_id = v_book_id AND x.number = (h ->> 'idInBook')::int
      );

    GET DIAGNOSTICS v_count = ROW_COUNT;
    RETURN v_count;
END;
$$ LANGUAGE plpgsql;

SELECT 'Sahih al-Bukhari' AS livre,
       pg_temp.import_book((SELECT string_agg(j, E'\n' ORDER BY id) FROM raw_bukhari)::jsonb, 'Sahih al-Bukhari') AS ajoutes;
SELECT 'Sahih Muslim' AS livre,
       pg_temp.import_book((SELECT string_agg(j, E'\n' ORDER BY id) FROM raw_muslim)::jsonb, 'Sahih Muslim') AS ajoutes;
SELECT 'Riyad as-Salihin' AS livre,
       pg_temp.import_book((SELECT string_agg(j, E'\n' ORDER BY id) FROM raw_riyad)::jsonb, 'Riyad as-Salihin') AS ajoutes;

-- Contrôles : 7277 + 7459 + 1896 = 16632 hadiths attendus si la table était vide au départ.
SELECT b.name_en AS livre, count(h.id) AS hadiths
FROM hadith_book b LEFT JOIN hadith h ON h.book_id = b.id
GROUP BY b.id, b.name_en
ORDER BY b.id;

SELECT count(*) AS total_hadiths FROM hadith;

COMMIT;