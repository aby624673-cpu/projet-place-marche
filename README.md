# Place de marché multi-vendeurs — Java Swing / JDBC / MySQL

Projet ISEP Amadou Trawaré (2026-2027) : application de bureau, Java 17, sans framework.
Le client achète chez plusieurs vendeurs en une commande et un paiement ; la plateforme encaisse, prélève sa
commission, chaque vendeur prépare et expédie sa part.

## Prérequis
JDK 17 ou plus, Maven 3.9+, MySQL 8 (un utilisateur `isep` / mot de passe `isep` par défaut, voir `config.properties`).

## Installation
```bash
mysql -u root -p < sql/schema.sql      # crée la base place_marche (18 tables)
mysql -u root -p < sql/data.sql        # comptes de test, catégories, produits, offres
```
Configuration : `src/main/resources/config.properties`. Sans recompiler, on peut la surcharger par
`-Dconfig=/chemin/config.properties`, ou par les variables d'environnement `DB_URL`, `DB_USER`, `DB_PASSWORD`
(le mot de passe n'a alors pas besoin d'être dans le dépôt).

## Commandes Maven
```bash
mvn clean compile
mvn test                  # tests unitaires + tests d'intégration (MySQL requis, schema.sql chargé)
mvn package               # JAR exécutable (shade) : java -jar target/place-marche-1.0-SNAPSHOT.jar
mvn exec:java             # lance l'interface Swing
mvn exec:java -Dexec.args="--test-connexion"     # vérifie seulement la connexion à la base
```

## Comptes de test (data.sql)
| Rôle | E-mail | Mot de passe |
|---|---|---|
| Administrateur | admin@placemarche.sn | Admin2026! |
| Vendeur (Atelier Wolof) | vendeur1@placemarche.sn | Vendeur2026! |
| Vendeur (Quincaillerie Teranga) | vendeur2@placemarche.sn | Vendeur2026! |
| Client (une adresse enregistrée) | client@placemarche.sn | Client2026! |
| Client avec demande de boutique en attente | candidat@placemarche.sn | Candidat2026! |

Carte de paiement de test : `4242 4242 4242 4242` (acceptée), `4000 0000 0000 0002` (refusée), date future, CVV 3 chiffres.

