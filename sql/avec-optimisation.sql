-- Campagne de mesure « APRÈS optimisation » : recrée les index retirés par sans-optimisation.sql.
USE place_marche;
ALTER TABLE produit ADD FULLTEXT INDEX ft_produit_recherche (nom, description);   -- EF-09
ALTER TABLE produit ADD INDEX idx_produit_marque (marque);
ALTER TABLE produit ADD INDEX idx_produit_date (date_creation);
ALTER TABLE attribut_produit ADD INDEX idx_attribut_facette (nom, valeur, produit_id);   -- facettes EF-11
ALTER TABLE offre ADD INDEX idx_offre_prix (prix);
ANALYZE TABLE produit, attribut_produit, offre, avis, ligne_commande, sous_commande, commande;
