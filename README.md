# Place de marché multi-vendeurs — Java Swing / JDBC / MySQL

Projet ISEP Amadou Trawaré (2026-2027) : application de bureau, Java 17, sans framework.
Le client achète chez plusieurs vendeurs en une commande et un paiement ; la plateforme encaisse, prélève sa
commission, chaque vendeur prépare et expédie sa part.

## Prérequis
JDK 17 ou plus, Maven 3.9+, MySQL 8 (un utilisateur `isep` / mot de passe `isep` par défaut, voir `config.properties`).

## Installation
```bash
mysql --default-character-set=utf8mb4 -u root -p < sql/schema.sql      # crée la base place_marche (18 tables)
mysql --default-character-set=utf8mb4 -u root -p < sql/data.sql        # comptes de test, catégories, produits, offres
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

## Scénario de démonstration (soutenance)
1. Administrateur : valider la boutique « Mode Baobab » (Modération boutiques), régler un taux (Commissions).
2. Vendeur : publier une offre (Mes offres → Nouveau produit, ou « Vendre un produit existant »).
3. Client : rechercher à facettes, ajouter des offres de deux vendeurs au panier, « Commander et payer ».
4. Vendeur : Sous-commandes → Commencer la préparation → Expédier → imprimer le bon de préparation et l'étiquette.
5. « Avancer le suivi » (transporteur simulé) jusqu'à LIVREE ; le client suit son colis et laisse un avis.
6. Client : Mes commandes → Facture (aperçu avant impression). Vendeur : Relevé → imprimer.

## Architecture (packages `com.placemarche`)
`modele` (POJO, enums, exceptions) → `dao` (interfaces + JDBC, `PreparedStatement` partout) → `service` (règles de gestion,
transactions explicites, contrôle des rôles) → `ui` (Swing, impression) ; `util` (config, pool de connexions, cache, hachage).
`service.Services` assemble le tout ; `perf` contient le peuplement et l'injecteur de charge.
La passerelle de paiement (`PasserellePaiement` / `PasserelleSimulee`) et le transporteur (`Transporteur` / `TransporteurSimule`)
sont isolés derrière des interfaces.

## Sécurité
- Mots de passe : PBKDF2-HMAC-SHA256, sel aléatoire, 65 536 itérations ; politique (8 à 128 caractères, lettre + chiffre).
- Connexion : même message d'erreur pour e-mail inconnu et mot de passe faux, temps de réponse équivalent, blocage de 15 min
  après 5 échecs.
- SQL : uniquement des `PreparedStatement` ; la saisie de recherche est transformée en termes FULLTEXT sûrs / jokers LIKE échappés.
- Rôles vérifiés dans la couche service avant chaque action ; un vendeur n'accède qu'à ses boutiques, offres, stocks et
  sous-commandes ; un client qu'à ses commandes, paiements et colis (aucun identifiant reçu de l'écran n'est cru sans contrôle).
- Paiement : le montant vient de la base, jamais de l'écran ; données de carte jamais stockées ni journalisées ;
  confirmation idempotente ; paiement tardif remboursé automatiquement.
- Concurrence : verrous `SELECT ... FOR UPDATE`, réservation de stock par ordre d'offre croissant (pas d'interblocage).
- Journal : les retours à la ligne sont neutralisés (pas de fausses lignes). Erreurs techniques jamais affichées en détail.
- Le mot de passe de la base peut être fourni par variable d'environnement ; ne commitez pas de vrais mots de passe.

## Performance (J4)
```bash
mvn -q exec:java -Dexec.mainClass=com.placemarche.perf.Peuplement          # 50 vendeurs, 20 000 produits, 50 000 offres, 10 000 commandes
mvn -q exec:java -Dexec.mainClass=com.placemarche.perf.InjecteurCharge -Dexec.args="--threads 100 --duree 300 --etiquette apres"
mvn -q exec:java -Dexec.mainClass=com.placemarche.perf.ComparaisonPagination
```
Campagne « avant » : `mysql < sql/sans-optimisation.sql` puis `-Ddb.pool.taille=0 -Dcache.actif=false -Drecherche.fulltext=false`.
Campagne « après » : `mysql < sql/avec-optimisation.sql`, configuration par défaut. Plans : `sql/explain.sql`.
Protocole et tableaux à remplir : `docs/rapport-performance.md`.


## Version 2 : nouveautés
- **Page d'accueil** (bandeau d'accroche, recherche, catégories, nouveautés, atouts, invitation à vendre), recherche rapide en haut de chaque écran, police et espacements agrandis.
- **Modifier un produit** (nom, description, marque, catégorie, attributs) **et son offre** (prix, quantité en stock, seuil d'alerte, date d'expiration) : écran *Mes offres* → « Modifier le produit / l'offre ».
  Un vendeur ne peut changer la fiche que s'il est le seul à vendre ce produit ; l'administrateur peut toujours la modifier.
- **Modifier une catégorie** : nom, taux et catégorie parente (déplacement sans boucle) : écran *Catégories*.
- **Mon compte** : modifier ses informations, son identifiant de connexion (e-mail) et son mot de passe. **Mot de passe oublié ?** sur l'écran de connexion (code à 6 chiffres valable 15 minutes ; en mode démonstration il s'affiche à l'écran, sinon il est écrit dans journal.log).
  Réglage : `reinitialisation.mode.demo` dans config.properties (mettre `false` en production).
- **Date d'expiration des produits** : facultative. À partir de cette date l'offre n'est plus vendable (invisible dans le catalogue, refusée au panier et à la commande). Le vendeur est averti à sa connexion et sur son tableau de bord (produits expirés et produits qui expirent dans 7 jours) et peut les retirer de la vente en un clic.
- **Paiement** : la date d'expiration de la carte n'est plus demandée (numéro, titulaire et CVV suffisent en mode test).

