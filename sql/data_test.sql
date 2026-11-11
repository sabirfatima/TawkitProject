INSERT INTO country(iso_code,name_fr,name_ar,name_en) VALUES
 ('MA','Maroc','المغرب','Morocco'),
 ('FR','France','فرنسا','France'),
 ('SA','Arabie saoudite','السعودية','Saudi Arabia');

INSERT INTO calculation_method(name,adhan_code,fajr_angle,isha_angle) VALUES
 ('Ligue islamique mondiale','MUSLIM_WORLD_LEAGUE',18,17),
 ('Egypte','EGYPTIAN',19.5,17.5),
 ('Umm al-Qura (La Mecque)','UMM_AL_QURA',NULL,NULL),
 ('Karachi','KARACHI',18,18),
 ('Amérique du Nord (ISNA)','NORTH_AMERICA',15,15),
 ('Maroc (angles personnalisés)','OTHER',19,17);

INSERT INTO city(country_id,method_id,name_fr,name_ar,name_en,latitude,longitude,timezone) VALUES
 (1,6,'Fès','فاس','Fez',34.0331,-5.0003,'Africa/Casablanca'),
 (1,6,'Casablanca','الدار البيضاء','Casablanca',33.5731,-7.5898,'Africa/Casablanca'),
 (1,6,'Rabat','الرباط','Rabat',34.0209,-6.8416,'Africa/Casablanca'),
 (1,6,'Marrakech','مراكش','Marrakesh',31.6295,-7.9811,'Africa/Casablanca'),
 (2,1,'Paris','باريس','Paris',48.8566,2.3522,'Europe/Paris'),
 (3,3,'La Mecque','مكة المكرمة','Mecca',21.3891,39.8579,'Asia/Riyadh');

INSERT INTO app_user(username,email,password_hash,role,city_id) VALUES
 ('admin','admin@salat.local','$2a$12$gSUiaGIwyihC49TJZ51dpuL7lYtlEYXr6KPAB3V52aXcrulJqgkLO','SUPER_ADMIN',1);

INSERT INTO holiday(type,hijri_month,hijri_day,name_fr,name_ar,name_en) VALUES
 ('ISLAMIC',1,1,'Nouvel an hégirien','رأس السنة الهجرية','Islamic New Year'),
 ('ISLAMIC',1,10,'Achoura','عاشوراء','Ashura'),
 ('ISLAMIC',3,12,'Mawlid','المولد النبوي','Mawlid'),
 ('ISLAMIC',7,27,'Al-Isra wal-Miraj','الإسراء والمعراج','Isra and Miraj'),
 ('ISLAMIC',9,1,'Début du Ramadan','بداية رمضان','Start of Ramadan'),
 ('ISLAMIC',9,27,'Laylat al-Qadr','ليلة القدر','Laylat al-Qadr'),
 ('ISLAMIC',10,1,'Aïd al-Fitr','عيد الفطر','Eid al-Fitr'),
 ('ISLAMIC',12,9,'Jour d''Arafat','يوم عرفة','Day of Arafah'),
 ('ISLAMIC',12,10,'Aïd al-Adha','عيد الأضحى','Eid al-Adha');

INSERT INTO holiday(type,country_id,greg_month,greg_day,name_fr,name_ar,name_en) VALUES
 ('NATIONAL',1,1,1,'Nouvel an','رأس السنة الميلادية','New Year''s Day'),
 ('NATIONAL',1,1,11,'Manifeste de l''Indépendance','تقديم وثيقة الاستقلال','Independence Manifesto Day'),
 ('NATIONAL',1,1,14,'Nouvel an amazigh','رأس السنة الأمازيغية','Amazigh New Year'),
 ('NATIONAL',1,5,1,'Fête du Travail','عيد الشغل','Labour Day'),
 ('NATIONAL',1,7,30,'Fête du Trône','عيد العرش','Throne Day'),
 ('NATIONAL',1,8,14,'Oued Eddahab','ذكرى استرجاع وادي الذهب','Oued Ed-Dahab Day'),
 ('NATIONAL',1,8,20,'Révolution du Roi et du Peuple','ثورة الملك والشعب','Revolution of the King and the People'),
 ('NATIONAL',1,8,21,'Fête de la Jeunesse','عيد الشباب','Youth Day'),
 ('NATIONAL',1,11,6,'Marche verte','المسيرة الخضراء','Green March'),
 ('NATIONAL',1,11,18,'Fête de l''Indépendance','عيد الاستقلال','Independence Day');

INSERT INTO reciter(name,audio_base_url) VALUES
 ('Mishary Alafasy','https://cdn.islamic.network/quran/audio/128/ar.alafasy/');

INSERT INTO app_setting(key,value) VALUES ('default_language','fr'),('default_theme','light');