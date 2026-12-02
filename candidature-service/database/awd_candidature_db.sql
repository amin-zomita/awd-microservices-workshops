-- =====================================================================
--  AWD - microservice CANDIDATURE - base MySQL awd_candidature_db
--  Contient uniquement la table du module candidature : application.
--
--  Exécuter avec :  mysql -u root -p < database/awd_candidature_db.sql
--  (ou l'importer dans phpMyAdmin / MySQL Workbench)
-- =====================================================================

CREATE DATABASE IF NOT EXISTS awd_candidature_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE awd_candidature_db;

DROP TABLE IF EXISTS application;

-- ---------------------------------------------------------------------
--  Table: application   (relie un candidat à un job)
--    un candidat -> plusieurs candidatures
--    un job      -> plusieurs candidatures
--    un candidat postule au plus une fois au même job
--
--  Pas de clé étrangère sur candidate_id ni sur job_id : chaque microservice
--  a sa propre base. La table candidate est dans la base H2 du service candidat,
--  la table job dans la base awd_job_db du service job. Une clé étrangère ne peut
--  pas pointer vers la base d'un autre service : c'est le service candidature qui
--  vérifiera l'existence du candidat et du job par REST (séance OpenFeign).
-- ---------------------------------------------------------------------
CREATE TABLE application (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    application_date DATE          NOT NULL,
    motivation       VARCHAR(2000) NULL,
    candidate_id     BIGINT        NOT NULL,
    job_id           BIGINT        NOT NULL,
    CONSTRAINT pk_application PRIMARY KEY (id),
    CONSTRAINT uk_application_candidate_job UNIQUE (candidate_id, job_id)
) ENGINE = InnoDB;

-- =====================================================================
--  Données d'exemple (reprises de database/awd_db.sql du monolithe)
--  Les ids 1 à 5 sont générés dans le même ordre que dans le monolithe.
--  candidate_id et job_id correspondent aux données d'exemple des services
--  candidat (data.sql) et job (awd_job_db.sql).
-- =====================================================================
INSERT INTO application (application_date, motivation, candidate_id, job_id) VALUES
  ('2026-09-12', 'Two years of experience with Spring Boot and REST APIs.', 1, 1),
  ('2026-09-14', 'Passionate about front-end development with Angular.',    2, 2),
  ('2026-09-15', 'Interested in backend development as well.',              2, 1),
  ('2026-09-20', 'Strong SQL skills and Power BI certification.',           3, 3),
  ('2026-09-22', 'Hands-on experience with Docker and GitHub Actions.',     1, 5);
