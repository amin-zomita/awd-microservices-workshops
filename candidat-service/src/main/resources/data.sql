-- Données d'exemple du microservice candidat (reprises de database/awd_db.sql du monolithe)
INSERT INTO address (street, house_number, zip_code) VALUES
  ('Avenue Habib Bourguiba', '12', '1001'),
  ('Rue de Marseille',       '5',  '1000'),
  ('Rue du Lac Leman',       '27', '1053');

INSERT INTO candidate (firstname, lastname, email, address_id) VALUES
  ('Amine',   'Ben Salah', 'amine.bensalah@example.com', 1),
  ('Sarra',   'Trabelsi',  'sarra.trabelsi@example.com', 2),
  ('Yassine', 'Gharbi',    'yassine.gharbi@example.com', 3),
  ('Lina',    'Mansour',   'lina.mansour@example.com',   NULL);
