SET NAMES utf8mb4;
-- Jeu de données de démonstration (à charger après schema.sql)
-- Comptes de test :
--   admin@placemarche.sn      / Admin2026!      (administrateur)
--   vendeur1@placemarche.sn   / Vendeur2026!    (vendeur : Atelier Wolof)
--   vendeur2@placemarche.sn   / Vendeur2026!    (vendeur : Quincaillerie Teranga)
--   client@placemarche.sn     / Client2026!     (client, une adresse enregistrée)
--   candidat@placemarche.sn   / Candidat2026!   (client avec une demande de boutique en attente)
-- Les mots de passe sont stockés hachés (PBKDF2-HMAC-SHA256, 65 536 itérations, sel aléatoire).
USE place_marche;

INSERT INTO utilisateur (id, nom, email, mot_de_passe_hash, sel, telephone, role) VALUES  (1, 'Administrateur Plateforme', 'admin@placemarche.sn', 'MvXU+TvVV8wxAWw3dijfFcMKH8+cr1NTn3MDH/IEQqA=', 'Mgd/PUUlmKc2N/4Fx6UQuQ==', '770000001', 'ADMIN'),
  (2, 'Awa Diop', 'vendeur1@placemarche.sn', 'qL+/D3ogRFDt6ODWpwTXsbWTuTHwcQoZtu1hLIXlkXA=', '69Yb8MfeYfKXYgRJXS193w==', '770000002', 'VENDEUR'),
  (3, 'Moussa Ndiaye', 'vendeur2@placemarche.sn', 'Yuzm+mCW11OFCK87dpv75fIUUBY3rHbGS9B9u9yeEPc=', 'PfO6sQ3UZD0tJRrWS18VXg==', '770000003', 'VENDEUR'),
  (4, 'Fatou Sow', 'client@placemarche.sn', 'mcY8NNgCqvY34tIJZYXSQlGbwaYPY6e4SgZQt3VhLIM=', 'W4x9rBTR/efP2Zafpq3u9w==', '770000004', 'CLIENT'),
  (5, 'Ibrahima Fall', 'candidat@placemarche.sn', 'AbpKSXQhrUCkRWgYjEVMfELatWHrwQ4qZMADuvWZW6o=', 'RGlzpLk63BsTWgdvEpRjSg==', '770000005', 'CLIENT');

INSERT INTO adresse (utilisateur_id, libelle, rue, ville, region, pays, telephone, par_defaut) VALUES
  (4, 'Domicile', 'Cité Keur Gorgui, villa 12', 'Dakar', 'Dakar', 'Sénégal', '770000004', TRUE),
  (4, 'Bureau', 'Rue 10 x Avenue Cheikh Anta Diop', 'Diamniadio', 'Dakar', 'Sénégal', '770000004', FALSE);

INSERT INTO boutique (id, proprietaire_id, nom, description, coordonnees_reversement, statut, taux_commission) VALUES
  (1, 2, 'Atelier Wolof', 'Artisanat et décoration faits main', 'Wave 77 000 00 02', 'VALIDEE', NULL),
  (2, 3, 'Quincaillerie Teranga', 'Outillage et équipement de maison', 'Orange Money 77 000 00 03', 'VALIDEE', 0.0800),
  (3, 5, 'Mode Baobab', 'Vêtements et tissus wax', 'Wave 77 000 00 05', 'EN_ATTENTE', NULL);
UPDATE utilisateur SET role = 'VENDEUR' WHERE id IN (2, 3);

INSERT INTO categorie (id, parent_id, nom, taux_commission) VALUES
  (1, NULL, 'Maison', NULL), (2, 1, 'Cuisine', NULL), (3, 1, 'Décoration', 0.1200),
  (4, NULL, 'Mode', 0.1500), (5, 4, 'Vêtements', NULL), (6, 4, 'Chaussures', NULL),
  (7, NULL, 'Outillage', 0.0600), (8, NULL, 'Alimentation', NULL);

INSERT INTO produit (id, categorie_id, nom, description, marque) VALUES
  (1, 2, 'Casserole inox 24 cm', 'Casserole en acier inoxydable avec couvercle en verre, fond épais compatible induction.', 'Tefal'),
  (2, 2, 'Mortier et pilon en bois', 'Mortier traditionnel en bois de caïlcédrat, idéal pour piler épices et condiments.', 'Artisanat local'),
  (3, 3, 'Vase en terre cuite', 'Vase décoratif en terre cuite peint à la main.', 'Artisanat local'),
  (4, 3, 'Tableau batik', 'Tableau batik coloré sur tissu de coton, encadré.', 'Atelier Wolof'),
  (5, 5, 'Boubou en wax', 'Boubou en tissu wax, coupe ample, fabriqué à Dakar.', 'Baobab Style'),
  (6, 6, 'Sandales en cuir', 'Sandales en cuir véritable, semelle souple.', 'Cuir du Sahel'),
  (7, 7, 'Perceuse sans fil 18 V', 'Perceuse-visseuse sans fil 18 V avec deux batteries et chargeur.', 'Bosch'),
  (8, 7, 'Marteau de menuisier', 'Marteau de menuisier, manche en bois, tête acier forgé 500 g.', 'Stanley'),
  (9, 8, 'Beurre de karité bio 250 g', 'Beurre de karité pur, pressé à froid, pot de 250 g.', 'Karité du Sahel'),
  (10, 8, 'Jus de bissap artisanal 1 L', 'Jus de bissap (hibiscus) sans conservateur, bouteille de 1 litre.', 'Délices du Sine');

INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES
  (1, 'matière', 'inox'), (1, 'taille', '24 cm'),
  (2, 'matière', 'bois'),
  (3, 'couleur', 'orange'), (3, 'matière', 'terre cuite'),
  (4, 'couleur', 'multicolore'), (4, 'matière', 'coton'),
  (5, 'couleur', 'bleu'), (5, 'taille', 'L'), (5, 'matière', 'coton'),
  (6, 'couleur', 'marron'), (6, 'taille', '42'), (6, 'matière', 'cuir'),
  (7, 'couleur', 'bleu'), (8, 'matière', 'acier'), (9, 'contenance', '250 g'), (10, 'contenance', '1 L');

INSERT INTO offre (produit_id, boutique_id, etat, prix, stock_physique, stock_reserve, seuil_alerte, actif, date_expiration) VALUES
  (1, 2, 'NEUF', 18500, 40, 0, 5, TRUE, NULL),
  (1, 1, 'NEUF', 19900, 12, 0, 5, TRUE, NULL),
  (1, 2, 'OCCASION', 9000, 3, 0, 5, TRUE, NULL),
  (2, 1, 'NEUF', 7500, 25, 0, 5, TRUE, NULL),
  (3, 1, 'NEUF', 12000, 8, 0, 5, TRUE, NULL),
  (4, 1, 'NEUF', 35000, 4, 0, 3, TRUE, NULL),
  (7, 2, 'NEUF', 89000, 10, 0, 3, TRUE, NULL),
  (8, 2, 'NEUF', 6500, 60, 0, 10, TRUE, NULL),
  -- Produits à date d'expiration (démonstration des alertes du vendeur) : dates relatives à aujourd'hui
  (9, 1, 'NEUF', 4500, 15, 0, 5, TRUE, CURRENT_DATE - INTERVAL 3 DAY),      -- déjà expiré
  (10, 1, 'NEUF', 1500, 30, 0, 5, TRUE, CURRENT_DATE + INTERVAL 5 DAY);     -- expire bientôt

INSERT INTO mouvement_stock (offre_id, utilisateur_id, type, quantite, commentaire)
  SELECT id, boutique_id + 1, 'ENTREE', stock_physique, 'Stock initial (jeu de démonstration)' FROM offre;
