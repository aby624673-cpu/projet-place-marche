SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS place_marche;
USE place_marche;

-- Module A : comptes et vendeurs

CREATE TABLE utilisateur (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    nom               VARCHAR(100) NOT NULL,
    email             VARCHAR(150) NOT NULL,
    mot_de_passe_hash VARCHAR(255) NOT NULL,          -- PBKDF2 (RG-15)
    sel               VARCHAR(64)  NOT NULL,
    telephone         VARCHAR(30),
    role              ENUM('CLIENT','VENDEUR','ADMIN') NOT NULL DEFAULT 'CLIENT',
    date_creation     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_utilisateur_email UNIQUE (email)    -- EF-01
);

-- Réinitialisation du mot de passe : code à usage unique, haché, valable 15 minutes
CREATE TABLE reinitialisation_mdp (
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

CREATE TABLE adresse (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id BIGINT NOT NULL,
    libelle        VARCHAR(60) NOT NULL,
    rue            VARCHAR(200) NOT NULL,
    ville          VARCHAR(100) NOT NULL,
    region         VARCHAR(100),
    pays           VARCHAR(100) NOT NULL DEFAULT 'Senegal',
    telephone      VARCHAR(30),
    par_defaut     BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_adresse_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur(id) ON DELETE CASCADE,
    INDEX idx_adresse_utilisateur (utilisateur_id)
);

CREATE TABLE boutique (
    id                      BIGINT AUTO_INCREMENT PRIMARY KEY,
    proprietaire_id         BIGINT NOT NULL,
    nom                     VARCHAR(120) NOT NULL,
    description             TEXT,
    coordonnees_reversement VARCHAR(255) NOT NULL,
    statut                  ENUM('EN_ATTENTE','VALIDEE','SUSPENDUE') NOT NULL DEFAULT 'EN_ATTENTE',
    taux_commission         DECIMAL(5,4) NULL,        -- taux propre au vendeur (RG-08), ex 0.0800
    date_creation           DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_boutique_proprietaire FOREIGN KEY (proprietaire_id)
        REFERENCES utilisateur(id),
    CONSTRAINT uq_boutique_nom UNIQUE (nom),
    CONSTRAINT ck_boutique_taux CHECK (taux_commission IS NULL OR (taux_commission >= 0 AND taux_commission <= 1)),
    INDEX idx_boutique_proprietaire (proprietaire_id),
    INDEX idx_boutique_statut (statut)
);

-- Module B : catalogue
CREATE TABLE categorie (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id       BIGINT NULL,                      -- auto-association (EF-05)
    nom             VARCHAR(100) NOT NULL,
    taux_commission DECIMAL(5,4) NULL,                -- taux de categorie (RG-08)
    CONSTRAINT fk_categorie_parent FOREIGN KEY (parent_id)
        REFERENCES categorie(id),
    CONSTRAINT ck_categorie_taux CHECK (taux_commission IS NULL OR (taux_commission >= 0 AND taux_commission <= 1)),
    INDEX idx_categorie_parent (parent_id)
);

CREATE TABLE produit (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    categorie_id  BIGINT NOT NULL,
    nom           VARCHAR(200) NOT NULL,
    description   TEXT,
    marque        VARCHAR(100),
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_produit_categorie FOREIGN KEY (categorie_id)
        REFERENCES categorie(id),
    INDEX idx_produit_categorie (categorie_id),
    INDEX idx_produit_marque (marque),
    INDEX idx_produit_date (date_creation),
    FULLTEXT INDEX ft_produit_recherche (nom, description)   -- EF-09
);

CREATE TABLE attribut_produit (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    produit_id BIGINT NOT NULL,
    nom        VARCHAR(60)  NOT NULL,                 -- ex: couleur
    valeur     VARCHAR(100) NOT NULL,                 -- ex: rouge
    CONSTRAINT fk_attribut_produit FOREIGN KEY (produit_id)
        REFERENCES produit(id) ON DELETE CASCADE,
    INDEX idx_attribut_facette (nom, valeur, produit_id),    -- facettes EF-11
    INDEX idx_attribut_produit (produit_id)
);

CREATE TABLE offre (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    produit_id     BIGINT NOT NULL,
    boutique_id    BIGINT NOT NULL,
    etat           ENUM('NEUF','OCCASION') NOT NULL DEFAULT 'NEUF',
    prix           DECIMAL(12,2) NOT NULL,
    stock_physique INT NOT NULL DEFAULT 0,
    stock_reserve  INT NOT NULL DEFAULT 0,
    seuil_alerte   INT NOT NULL DEFAULT 5,
    actif          BOOLEAN NOT NULL DEFAULT TRUE,
    date_expiration DATE NULL,                        -- produit périmé : plus vendable à partir de cette date
    version        INT NOT NULL DEFAULT 0,            -- verrou optimiste (RG-07)
    date_creation  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_offre_produit  FOREIGN KEY (produit_id)  REFERENCES produit(id),
    CONSTRAINT fk_offre_boutique FOREIGN KEY (boutique_id) REFERENCES boutique(id),
    CONSTRAINT uq_offre_unique UNIQUE (boutique_id, produit_id, etat),          -- RG-02
    CONSTRAINT ck_offre_prix  CHECK (prix >= 0),
    CONSTRAINT ck_offre_stock CHECK (stock_physique >= 0 AND stock_reserve >= 0
                                     AND stock_reserve <= stock_physique),      -- RG-03
    INDEX idx_offre_produit (produit_id, actif, prix),
    INDEX idx_offre_boutique (boutique_id, actif),
    INDEX idx_offre_prix (prix),
    INDEX idx_offre_expiration (boutique_id, date_expiration)
);

-- Module D : historique des stocks
CREATE TABLE mouvement_stock (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    offre_id       BIGINT NOT NULL,
    utilisateur_id BIGINT NULL,
    type           ENUM('ENTREE','SORTIE','RESERVATION','LIBERATION','AJUSTEMENT') NOT NULL,
    quantite       INT NOT NULL,
    commentaire    VARCHAR(255),
    date_mouvement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mvt_offre FOREIGN KEY (offre_id) REFERENCES offre(id),
    CONSTRAINT fk_mvt_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur(id),
    INDEX idx_mvt_offre_date (offre_id, date_mouvement)
);

-- Module E : panier et commandes
CREATE TABLE panier (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id BIGINT NOT NULL,
    date_maj       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_panier_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur(id) ON DELETE CASCADE,
    CONSTRAINT uq_panier_utilisateur UNIQUE (utilisateur_id)
);

CREATE TABLE ligne_panier (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    panier_id BIGINT NOT NULL,
    offre_id  BIGINT NOT NULL,
    quantite  INT NOT NULL,
    CONSTRAINT fk_lp_panier FOREIGN KEY (panier_id) REFERENCES panier(id) ON DELETE CASCADE,
    CONSTRAINT fk_lp_offre  FOREIGN KEY (offre_id)  REFERENCES offre(id),
    CONSTRAINT uq_lp UNIQUE (panier_id, offre_id),
    CONSTRAINT ck_lp_qte CHECK (quantite > 0)
);

CREATE TABLE commande (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    numero             VARCHAR(30) NOT NULL,
    client_id          BIGINT NOT NULL,
    adresse_livraison_id BIGINT NOT NULL,
    statut             ENUM('EN_ATTENTE','PAYEE','EXPIREE','ANNULEE','LIVREE') NOT NULL DEFAULT 'EN_ATTENTE',
    total              DECIMAL(12,2) NOT NULL,
    date_creation      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_expiration    DATETIME NOT NULL,             -- creation + 15 min (RG-06)
    CONSTRAINT fk_commande_client  FOREIGN KEY (client_id) REFERENCES utilisateur(id),
    CONSTRAINT fk_commande_adresse FOREIGN KEY (adresse_livraison_id) REFERENCES adresse(id),
    CONSTRAINT uq_commande_numero UNIQUE (numero),
    INDEX idx_commande_client (client_id, date_creation),
    INDEX idx_commande_expiration (statut, date_expiration)
);

CREATE TABLE sous_commande (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    commande_id      BIGINT NOT NULL,
    boutique_id      BIGINT NOT NULL,
    statut           ENUM('EN_ATTENTE','PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE','ANNULEE')
                     NOT NULL DEFAULT 'EN_ATTENTE',
    sous_total       DECIMAL(12,2) NOT NULL,
    total_commission DECIMAL(12,2) NOT NULL DEFAULT 0,
    montant_net      DECIMAL(12,2) NOT NULL DEFAULT 0,
    CONSTRAINT fk_sc_commande FOREIGN KEY (commande_id) REFERENCES commande(id) ON DELETE CASCADE,
    CONSTRAINT fk_sc_boutique FOREIGN KEY (boutique_id) REFERENCES boutique(id),
    CONSTRAINT uq_sc UNIQUE (commande_id, boutique_id),          -- une par vendeur (EF-17)
    INDEX idx_sc_boutique (boutique_id, statut)
);

CREATE TABLE ligne_commande (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    sous_commande_id BIGINT NOT NULL,
    offre_id         BIGINT NOT NULL,
    quantite         INT NOT NULL,
    prix_unitaire    DECIMAL(12,2) NOT NULL,                     -- fige (RG-05)
    taux_commission  DECIMAL(5,4)  NOT NULL,
    commission       DECIMAL(12,2) NOT NULL,                     -- RG-09
    montant_net      DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_lc_sc    FOREIGN KEY (sous_commande_id) REFERENCES sous_commande(id) ON DELETE CASCADE,
    CONSTRAINT fk_lc_offre FOREIGN KEY (offre_id) REFERENCES offre(id),
    CONSTRAINT ck_lc_qte CHECK (quantite > 0),
    INDEX idx_lc_offre (offre_id),
    INDEX idx_lc_sc (sous_commande_id)
);

-- Module F : paiement et parametres
CREATE TABLE paiement (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    commande_id        BIGINT NOT NULL,
    id_transaction     VARCHAR(100) NOT NULL,
    montant            DECIMAL(12,2) NOT NULL,
    statut             ENUM('INITIE','REUSSI','ECHOUE','REMBOURSE') NOT NULL DEFAULT 'INITIE',
    date_paiement      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_remboursement DATETIME NULL,
    CONSTRAINT fk_paiement_commande FOREIGN KEY (commande_id) REFERENCES commande(id),
    CONSTRAINT uq_paiement_transaction UNIQUE (id_transaction),  -- idempotence (RG-10)
    INDEX idx_paiement_commande (commande_id)
);

CREATE TABLE parametre_plateforme (
    cle    VARCHAR(60) PRIMARY KEY,
    valeur VARCHAR(255) NOT NULL
);

INSERT INTO parametre_plateforme (cle, valeur) VALUES ('taux_commission_defaut', '0.10');  -- RG-08

-- Module G : livraison et avis
CREATE TABLE expedition (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    sous_commande_id BIGINT NOT NULL,
    transporteur     VARCHAR(80) NOT NULL,
    numero_suivi     VARCHAR(80) NOT NULL,
    date_expedition  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_exp_sc FOREIGN KEY (sous_commande_id) REFERENCES sous_commande(id),
    CONSTRAINT uq_exp_sc UNIQUE (sous_commande_id),
    CONSTRAINT uq_exp_suivi UNIQUE (numero_suivi)
);

CREATE TABLE evenement_suivi (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    expedition_id  BIGINT NOT NULL,
    statut         ENUM('PREPAREE','EXPEDIEE','EN_TRANSIT','LIVREE','ECHEC') NOT NULL,
    description    VARCHAR(255),
    date_evenement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ev_exp FOREIGN KEY (expedition_id) REFERENCES expedition(id) ON DELETE CASCADE,
    INDEX idx_ev_exp_date (expedition_id, date_evenement)
);

CREATE TABLE avis (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    ligne_commande_id  BIGINT NOT NULL,
    utilisateur_id     BIGINT NOT NULL,
    offre_id           BIGINT NOT NULL,
    note               TINYINT NOT NULL,
    commentaire        TEXT,
    date_avis          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_avis_lc    FOREIGN KEY (ligne_commande_id) REFERENCES ligne_commande(id),
    CONSTRAINT fk_avis_user  FOREIGN KEY (utilisateur_id) REFERENCES utilisateur(id),
    CONSTRAINT fk_avis_offre FOREIGN KEY (offre_id) REFERENCES offre(id),
    CONSTRAINT uq_avis_ligne UNIQUE (ligne_commande_id),         -- un avis par ligne (RG-14)
    CONSTRAINT ck_avis_note CHECK (note BETWEEN 1 AND 5),
    INDEX idx_avis_offre (offre_id, note)
);
