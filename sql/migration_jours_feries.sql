-- L'application utilise maintenant une seule table : holiday.
-- Si une table "holidays" existe (ancien écran admin), ses lignes sont copiées dans holiday,
-- puis elle est renommée en holidays_old (rien n'est supprimé).
DO $$
BEGIN
  IF to_regclass('holidays') IS NOT NULL THEN
    INSERT INTO holiday (type, country_id, hijri_month, hijri_day, greg_month, greg_day, name_fr, name_ar, name_en)
    SELECT o.type, o.country_id, o.hijri_month, o.hijri_day, o.greg_month, o.greg_day, o.name_fr, o.name_ar, o.name_en
    FROM holidays o
    WHERE NOT EXISTS (
      SELECT 1 FROM holiday h
      WHERE h.name_fr = o.name_fr AND h.country_id IS NOT DISTINCT FROM o.country_id
    );
    ALTER TABLE holidays RENAME TO holidays_old;
  END IF;
END $$;
