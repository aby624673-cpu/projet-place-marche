-- Campagne de mesure « AVANT optimisation » : retire les index ajoutés pour la recherche.
-- (les index nécessaires aux clés étrangères et aux contraintes d'unicité restent en place)
-- À utiliser avec : -Ddb.pool.taille=0 -Dcache.actif=false -Drecherche.fulltext=false
USE place_marche;
ALTER TABLE produit DROP INDEX ft_produit_recherche;
ALTER TABLE produit DROP INDEX idx_produit_marque;
ALTER TABLE produit DROP INDEX idx_produit_date;
ALTER TABLE attribut_produit DROP INDEX idx_attribut_facette;
ALTER TABLE offre DROP INDEX idx_offre_prix;
