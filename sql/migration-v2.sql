-- Mise à jour d'une base existante (créée avec l'ancienne version de schema.sql)
-- Ajoute : la date d'expiration des offres et la table de réinitialisation des mots de passe.
-- Commande : mysql --default-character-set=utf8mb4 -u root -p < sql/migration-v2.sql
SET NAMES utf8mb4;
USE place_marche;

ALTER TABLE offre ADD COLUMN date_expiration DATE NULL AFTER actif;
ALTER TABLE offre ADD INDEX idx_offre_expiration (boutique_id, date_expiration);

CREATE TABLE IF NOT EXISTS reinitialisation_mdp (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id BIGINT NOT NULL,
    code_hash      VARCHAR(255) NOT NULL,
    sel            VARCHAR(64)  NOT NULL,
    expire_le      DATETIME NOT NULL,
    tentatives     INT NOT NULL DEFAULT 0,
    utilise        BOOLEAN NOT NULL DEFAULT FALSE,
    date_creation  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reinit_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur(id) ON DELETE CASCADE,
    INDEX idx_reinit_utilisateur (utilisateur_id, utilise)
);
