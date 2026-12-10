-- Tawkit : jours fériés du Maroc et événements islamiques (table holiday).
-- Script SANS DOUBLONS : on peut le relancer sans risque (rien n'est modifié ni supprimé).
-- Les fêtes ISLAMIC sont définies par la date hégirienne (le calendrier les calcule chaque année);
-- les fêtes NATIONAL par la date grégorienne.
-- Les dates réelles des fêtes mobiles dépendent de l'observation de la lune et de l'annonce officielle:
-- l'utilisateur peut les corriger avec « Ajustement hégirien » (Paramètres).
\encoding UTF8

INSERT INTO holiday (type, country_id, hijri_month, hijri_day, greg_month, greg_day, name_fr, name_ar, name_en)
SELECT v.type,
       (SELECT id FROM country WHERE iso_code = 'MA'),
       v.hm, v.hd, v.gm, v.gd,
       v.fr, v.ar, v.en
FROM (VALUES
    -- ---- Islamiques (mois hégirien, jour hégirien) ----
    ('ISLAMIC',  1,  1, NULL::int, NULL::int, 'Nouvel An hégirien',                'رأس السنة الهجرية',             'Islamic New Year'),
    ('ISLAMIC',  1, 10, NULL::int, NULL::int, 'Achoura',                           'عاشوراء',                      'Ashura'),
    ('ISLAMIC',  3, 12, NULL::int, NULL::int, 'Mawlid (Naissance du Prophète)',    'المولد النبوي الشريف',         'Mawlid (Prophet''s Birthday)'),
    ('ISLAMIC',  3, 13, NULL::int, NULL::int, 'Mawlid (2e jour)',                  'المولد النبوي (اليوم الثاني)',  'Mawlid (day 2)'),
    ('ISLAMIC',  7, 27, NULL::int, NULL::int, 'Isra et Mi''raj',                   'الإسراء والمعراج',             'Isra and Mi''raj'),
    ('ISLAMIC',  8, 15, NULL::int, NULL::int, 'Nuit de la mi-Cha''bane',           'ليلة النصف من شعبان',          'Mid-Sha''ban Night'),
    ('ISLAMIC',  9,  1, NULL::int, NULL::int, 'Début du Ramadan',                  'بداية شهر رمضان',              'Start of Ramadan'),
    ('ISLAMIC',  9, 27, NULL::int, NULL::int, 'Nuit du Destin (27e nuit)',         'ليلة القدر (27 رمضان)',        'Laylat al-Qadr (27th night)'),
    ('ISLAMIC', 10,  1, NULL::int, NULL::int, 'Aïd al-Fitr',                       'عيد الفطر',                    'Eid al-Fitr'),
    ('ISLAMIC', 10,  2, NULL::int, NULL::int, 'Aïd al-Fitr (2e jour)',             'عيد الفطر (اليوم الثاني)',      'Eid al-Fitr (day 2)'),
    ('ISLAMIC', 12,  9, NULL::int, NULL::int, 'Jour de Arafat',                    'يوم عرفة',                     'Day of Arafah'),
    ('ISLAMIC', 12, 10, NULL::int, NULL::int, 'Aïd al-Adha',                       'عيد الأضحى',                   'Eid al-Adha'),
    ('ISLAMIC', 12, 11, NULL::int, NULL::int, 'Aïd al-Adha (2e jour)',             'عيد الأضحى (اليوم الثاني)',     'Eid al-Adha (day 2)'),

    -- ---- Nationales (mois grégorien, jour grégorien) ----
    ('NATIONAL', NULL::int, NULL::int,  1,  1, 'Nouvel An',                                    'رأس السنة الميلادية',                      'New Year''s Day'),
    ('NATIONAL', NULL::int, NULL::int,  1, 11, 'Manifeste de l''Indépendance',                 'ذكرى تقديم وثيقة الاستقلال',               'Independence Manifesto Day'),
    ('NATIONAL', NULL::int, NULL::int,  1, 14, 'Nouvel An amazigh (Yennayer)',                 'رأس السنة الأمازيغية',                     'Amazigh New Year (Yennayer)'),
    ('NATIONAL', NULL::int, NULL::int,  5,  1, 'Fête du Travail',                              'عيد الشغل',                                'Labour Day'),
    ('NATIONAL', NULL::int, NULL::int,  7, 30, 'Fête du Trône',                                'عيد العرش',                                'Throne Day'),
    ('NATIONAL', NULL::int, NULL::int,  8, 14, 'Allégeance Oued Eddahab',                      'ذكرى استرجاع إقليم وادي الذهب',            'Oued Ed-Dahab Day'),
    ('NATIONAL', NULL::int, NULL::int,  8, 20, 'Révolution du Roi et du Peuple',               'ذكرى ثورة الملك والشعب',                   'Revolution of the King and the People'),
    ('NATIONAL', NULL::int, NULL::int,  8, 21, 'Fête de la Jeunesse',                          'عيد الشباب',                               'Youth Day'),
    ('NATIONAL', NULL::int, NULL::int, 10, 31, 'Fête de l''Unité',                             'عيد الوحدة',                               'Unity Day'),
    ('NATIONAL', NULL::int, NULL::int, 11,  6, 'Marche verte',                                 'ذكرى المسيرة الخضراء',                     'Green March Day'),
    ('NATIONAL', NULL::int, NULL::int, 11, 18, 'Fête de l''Indépendance',                      'عيد الاستقلال',                            'Independence Day')
) AS v(type, hm, hd, gm, gd, fr, ar, en)
WHERE NOT EXISTS (SELECT 1 FROM holiday h WHERE h.name_fr = v.fr);

-- Vérification
SELECT id, type, hijri_month, hijri_day, greg_month, greg_day, name_fr FROM holiday ORDER BY id;