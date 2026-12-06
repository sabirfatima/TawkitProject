-- Tawkit : import du pays (Maroc), de la méthode de calcul (Habous) et de villes marocaines.
-- Script SANS DOUBLONS : on peut le relancer sans risque (rien n'est modifié ni supprimé).
\encoding UTF8

-- 1) Pays : Maroc
INSERT INTO country (iso_code, name_fr, name_ar, name_en)
VALUES ('MA', 'Maroc', 'المغرب', 'Morocco')
ON CONFLICT (iso_code) DO NOTHING;

-- 2) Méthode de calcul : Maroc (Habous) = Fajr 19°, Isha 17°
INSERT INTO calculation_method (name, fajr_angle, isha_angle)
SELECT 'Maroc (Habous)', 19.0, 17.0
WHERE NOT EXISTS (SELECT 1 FROM calculation_method WHERE name = 'Maroc (Habous)');

-- 3) Villes
INSERT INTO city (country_id, method_id, name_fr, name_ar, name_en, latitude, longitude, timezone)
SELECT
    (SELECT id FROM country WHERE iso_code = 'MA'),
    (SELECT id FROM calculation_method WHERE name = 'Maroc (Habous)'),
    v.name_fr, v.name_ar, v.name_en, v.lat, v.lon, v.tz
FROM (VALUES
    ('Casablanca',  'الدار البيضاء', 'Casablanca',  33.573100,  -7.589800, 'Africa/Casablanca'),
    ('Rabat',       'الرباط',        'Rabat',       34.020900,  -6.841600, 'Africa/Casablanca'),
    ('Marrakech',   'مراكش',         'Marrakesh',   31.629500,  -7.981100, 'Africa/Casablanca'),
    ('Fès',         'فاس',           'Fez',         34.033100,  -5.000300, 'Africa/Casablanca'),
    ('Tanger',      'طنجة',          'Tangier',     35.759500,  -5.834000, 'Africa/Casablanca'),
    ('Agadir',      'أكادير',        'Agadir',      30.427800,  -9.598100, 'Africa/Casablanca'),
    ('Meknès',      'مكناس',         'Meknes',      33.893500,  -5.547300, 'Africa/Casablanca'),
    ('Oujda',       'وجدة',          'Oujda',       34.686700,  -1.911400, 'Africa/Casablanca'),
    ('Kénitra',     'القنيطرة',      'Kenitra',     34.261000,  -6.580200, 'Africa/Casablanca'),
    ('Tétouan',     'تطوان',         'Tetouan',     35.578500,  -5.368400, 'Africa/Casablanca'),
    ('Salé',        'سلا',           'Sale',        34.053100,  -6.798500, 'Africa/Casablanca'),
    ('El Jadida',   'الجديدة',       'El Jadida',   33.231600,  -8.500700, 'Africa/Casablanca'),
    ('Safi',        'آسفي',          'Safi',        32.299400,  -9.237200, 'Africa/Casablanca'),
    ('Béni Mellal', 'بني ملال',      'Beni Mellal', 32.337300,  -6.349800, 'Africa/Casablanca'),
    ('Nador',       'الناظور',       'Nador',       35.168100,  -2.933500, 'Africa/Casablanca'),
    ('Essaouira',   'الصويرة',       'Essaouira',   31.508500,  -9.759500, 'Africa/Casablanca'),
    ('Ouarzazate',  'ورزازات',       'Ouarzazate',  30.933500,  -6.937000, 'Africa/Casablanca'),
    ('Errachidia',  'الراشيدية',     'Errachidia',  31.931400,  -4.424400, 'Africa/Casablanca'),
    ('Al Hoceïma',  'الحسيمة',       'Al Hoceima',  35.251700,  -3.937200, 'Africa/Casablanca'),
    ('Chefchaouen', 'شفشاون',        'Chefchaouen', 35.168800,  -5.263600, 'Africa/Casablanca'),
    ('Laâyoune',    'العيون',        'Laayoune',    27.125300, -13.162500, 'Africa/El_Aaiun'),
    ('Dakhla',      'الداخلة',       'Dakhla',      23.684800, -15.957900, 'Africa/El_Aaiun')
) AS v(name_fr, name_ar, name_en, lat, lon, tz)
WHERE NOT EXISTS (SELECT 1 FROM city c WHERE c.name_fr = v.name_fr);

-- 4) Vérification
SELECT id, name_fr, timezone, method_id FROM city ORDER BY id;