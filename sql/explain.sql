-- Plans d'exécution à relever (avant puis après optimisation) et à analyser dans le rapport de performance.
USE place_marche;

-- 1. Recherche plein texte (index FULLTEXT ft_produit_recherche)
EXPLAIN SELECT p.id, p.nom, MIN(o.prix) AS prix_min
FROM produit p JOIN offre o ON o.produit_id = p.id JOIN boutique b ON b.id = o.boutique_id
WHERE o.actif = TRUE AND b.statut = 'VALIDEE' AND MATCH(p.nom, p.description) AGAINST ('+casserole*' IN BOOLEAN MODE)
GROUP BY p.id ORDER BY p.id DESC LIMIT 20;

-- Même recherche sans FULLTEXT (LIKE) : balayage complet de la table produit
EXPLAIN SELECT p.id, p.nom, MIN(o.prix) AS prix_min
FROM produit p JOIN offre o ON o.produit_id = p.id JOIN boutique b ON b.id = o.boutique_id
WHERE o.actif = TRUE AND b.statut = 'VALIDEE' AND (p.nom LIKE '%casserole%' OR p.description LIKE '%casserole%')
GROUP BY p.id ORDER BY p.id DESC LIMIT 20;

-- 2. Facette sur un attribut (index composite idx_attribut_facette)
EXPLAIN SELECT ap.valeur, COUNT(DISTINCT p.id)
FROM produit p JOIN offre o ON o.produit_id = p.id JOIN boutique b ON b.id = o.boutique_id
JOIN attribut_produit ap ON ap.produit_id = p.id
WHERE o.actif = TRUE AND b.statut = 'VALIDEE' AND ap.nom = 'couleur'
GROUP BY ap.nom, ap.valeur;

-- 3. Filtre de prix + tri (index idx_offre_produit / idx_offre_prix)
EXPLAIN SELECT p.id, MIN(o.prix) AS prix_min
FROM produit p JOIN offre o ON o.produit_id = p.id JOIN boutique b ON b.id = o.boutique_id
WHERE o.actif = TRUE AND b.statut = 'VALIDEE' AND o.prix BETWEEN 5000 AND 30000
GROUP BY p.id ORDER BY prix_min ASC LIMIT 20;

-- 4. Pagination : OFFSET profond (lit et jette 20 000 lignes) ...
EXPLAIN SELECT p.id FROM produit p ORDER BY p.id DESC LIMIT 50 OFFSET 20000;
-- ... contre pagination par curseur (keyset) : accès direct par la clé primaire
EXPLAIN SELECT p.id FROM produit p WHERE p.id < 5000 ORDER BY p.id DESC LIMIT 50;

-- 5. Fiche produit : offres d'un produit (idx_offre_produit)
EXPLAIN SELECT o.id, b.nom, o.prix FROM offre o JOIN boutique b ON b.id = o.boutique_id
WHERE o.produit_id = 100 AND o.actif = TRUE ORDER BY o.prix;

-- 6. Relevé vendeur (idx_sc_boutique, idx_commande_client)
EXPLAIN SELECT c.numero, lc.quantite, lc.commission FROM ligne_commande lc
JOIN sous_commande sc ON sc.id = lc.sous_commande_id JOIN commande c ON c.id = sc.commande_id
WHERE sc.boutique_id = 10 AND sc.statut IN ('PAYEE','LIVREE') AND c.date_creation >= '2026-12-01';
