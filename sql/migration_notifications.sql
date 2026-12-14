-- Tables des notifications (Super Admin -> utilisateurs).
-- Sans risque : une table déjà présente est conservée telle quelle.
CREATE TABLE IF NOT EXISTS notification (
  id SERIAL PRIMARY KEY,
  title VARCHAR(200) NOT NULL,
  message TEXT NOT NULL,
  category VARCHAR(30) NOT NULL DEFAULT 'RELIGIEUSE',
  priority VARCHAR(20) NOT NULL DEFAULT 'NORMALE',
  image_url TEXT,
  target_url TEXT,
  target_type VARCHAR(20) NOT NULL DEFAULT 'ALL',
  target_country_id INT REFERENCES country(id),
  target_city_id INT REFERENCES city(id),
  status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
  scheduled_at TIMESTAMP,
  sent_at TIMESTAMP,
  created_by INT REFERENCES app_user(id) ON DELETE SET NULL,
  created_at TIMESTAMP NOT NULL DEFAULT now(),
  updated_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_notification (
  notification_id INT NOT NULL REFERENCES notification(id) ON DELETE CASCADE,
  user_id INT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  delivered_at TIMESTAMP NOT NULL DEFAULT now(),
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  toast_shown BOOLEAN NOT NULL DEFAULT FALSE,
  PRIMARY KEY (notification_id, user_id)
);
