# Pharmacy Manager

Application de bureau de gestion d'une pharmacie, développée dans le cadre d'un projet académique à l'ENSA Marrakech.

Pharmacy Manager centralise les opérations quotidiennes de la pharmacie : catalogue de produits, suivi des lots et du stock, réceptions, ventes, tickets, gestion des clients et des fournisseurs, alertes et bilans. L'application utilise une interface JavaFX en français et une base de données SQLite locale.

## Installation rapide — Windows

**[Télécharger PharmacyManager-v1.0.0-build.6.exe](https://github.com/GG-Theodore89/Pharmacy-Manager/releases/download/v1.0.0-build.6/PharmacyManager-v1.0.0-build.6.exe)**

[Voir la version de référence et ses fichiers](https://github.com/GG-Theodore89/Pharmacy-Manager/releases/tag/v1.0.0-build.6) · [Code source de cette version](https://github.com/GG-Theodore89/Pharmacy-Manager/tree/v1.0.0-build.6)

| Version de livraison | Branche de compilation | Commit |
| --- | --- | --- |
| `v1.0.0-build.6` | `main` | `8a0cb0b` |

1. Télécharger l'installateur Windows (.exe).
2. Exécuter le fichier et suivre les étapes d'installation.
3. Ouvrir **Pharmacy Manager** depuis le menu Démarrer ou le raccourci du Bureau.
4. Se connecter et terminer la configuration de sécurité initiale.

L'installateur inclut l'environnement d'exécution Java et les dépendances nécessaires : **aucune installation préalable de Java, JavaFX, Maven ou SQLite n'est requise**.

Si le téléchargement direct est indisponible, l'installateur a également été généré par le [workflow GitHub Actions](https://github.com/GG-Theodore89/Pharmacy-Manager/actions). Ouvrir le run réussi correspondant au commit `8a0cb0b` et télécharger l'artefact `PharmacyManager-main-v1.0.0-build.6`, puis extraire l'archive. Les artefacts Actions ont une durée de conservation limitée et leur téléchargement nécessite un accès au dépôt.

### Première connexion

Sur une installation disposant d'une **nouvelle base de données**, les identifiants initiaux sont :

| Champ | Valeur |
| --- | --- |
| Nom d'utilisateur | `admin` |
| Mot de passe initial | `admin` |

Le premier accès impose le changement du mot de passe, puis la génération et la confirmation d'un code de récupération administrateur. Ce code doit être conservé en lieu sûr. Il permet de récupérer l'accès administrateur en cas d'oubli du mot de passe.

Si une base existe déjà, les comptes et mots de passe existants sont conservés. Les identifiants initiaux ci-dessus ne réinitialisent pas un compte déjà configuré.

## Fonctionnalités

| Module | Fonctionnalités principales |
| --- | --- |
| **Accueil** | Tableau de bord, chiffre d'affaires journalier, nombre de ventes, produits disponibles, alertes et raccourcis. |
| **Authentification et comptes** | Connexion, déconnexion, administrateur unique, création de comptes utilisateur et récupération administrateur. |
| **Produits** | Catalogue de médicaments et de produits de parapharmacie, recherche, création, modification, activation, désactivation et seuil d'alerte. |
| **Stock et lots** | Suivi des quantités disponibles, dates de péremption, consultation des lots et calcul du stock vendable. |
| **Approvisionnements** | Réception de plusieurs lots et produits dans une même opération, avec fournisseur facultatif et historique des réceptions. |
| **Ventes** | Recherche de produits, panier, association facultative à un client, validation et annulation d'une vente. |
| **Tickets** | Génération, aperçu, réaffichage et commande d'impression des tickets. |
| **Clients et fournisseurs** | Consultation, ajout, modification et gestion du statut actif. |
| **Alertes** | Détection des lots périmés ou proches de la péremption, ruptures et stocks bas ; filtres et configuration des seuils. |
| **Bilans** | Historique des ventes et indicateurs financiers sur une période. |

### Parcours de démonstration

Sur une base nouvellement créée, le catalogue et le stock sont initialement vides. Le parcours suivant permet de découvrir les fonctionnalités sans utiliser de données réelles :

1. Configurer le compte administrateur.
2. Créer un produit fictif dans **Stock → Produits** et définir un seuil d'alerte.
3. Enregistrer un fournisseur fictif, puis une réception dans **Stock → Approvisionnements**, avec une quantité et une date de péremption valides.
4. Ouvrir **Nouvelle vente**, ajouter le produit au panier et valider la vente. Consulter le ticket et le stock restant.
5. Consulter les **Alertes** et le **Bilan**. Pour observer une alerte de stock bas, définir un seuil supérieur ou égal au stock vendable restant (si ce stock est strictement positif).
6. Annuler la vente depuis l'écran prévu à cet effet et vérifier la restitution des quantités aux lots d'origine.

## Règles métier principales

- **Stock calculé** : le stock vendable correspond à la somme des quantités disponibles des lots non périmés.
- **FEFO (First Expired, First Out)** : lors d'une vente, les lots dont la date de péremption est la plus proche sont utilisés en priorité.
- **Péremption** : un lot dont la date de péremption précède la date du jour est exclu de la vente.
- **Traçabilité** : les prélèvements sont associés aux lignes de vente ; une annulation restitue les quantités aux lots d'origine.
- **Transactions** : les écritures liées à une vente, à son annulation ou à une réception groupée sont traitées de manière transactionnelle.
- **Alertes calculées à la demande** : les alertes ne sont pas stockées dans une table dédiée ; elles sont recalculées à partir des données courantes.
- **Montants** : les calculs monétaires utilisent `BigDecimal`.

Les quatre types d'alertes sont les suivants :

| Type | Condition |
| --- | --- |
| `PERIME` | Lot de quantité positive dont la date de péremption est antérieure à aujourd'hui. |
| `PEREMPTION_PROCHE` | Lot de quantité positive, non périmé, dont la date de péremption est comprise entre aujourd'hui et le délai d'avertissement. |
| `RUPTURE` | Produit actif dont le stock vendable est nul. |
| `STOCK_BAS` | Produit actif dont le stock vendable est strictement positif et inférieur ou égal au seuil configuré. |

## Architecture du projet

L'application adopte une architecture en couches afin de séparer la présentation, les règles métier et l'accès aux données.

```mermaid
flowchart TD
    I["Interface JavaFX : vues FXML et CSS"] --> C["Contrôleurs JavaFX"]
    C --> S["Interfaces et implémentations des services"]
    S --> D["Interfaces DAO"]
    D --> J["DAO JDBC"]
    D -.-> M["DAO mémoire / tests"]
    J --> B[("Base SQLite")]
    S -.-> T["Modèles et DTO"]
    C -.-> T
```

| Dossier / fichier | Responsabilité |
| --- | --- |
| `src/main/java/com/pharmacie/model/` | Entités du domaine métier. |
| `src/main/java/com/pharmacie/dto/` | Objets de transfert de données et formulaires. |
| `src/main/java/com/pharmacie/dao/` | Contrats d'accès aux données et implémentations JDBC ou mémoire. |
| `src/main/java/com/pharmacie/service/` | Contrats métier, implémentations et services simulés. |
| `src/main/java/com/pharmacie/ui/` | Navigation, état de l'application et contrôleurs JavaFX. |
| `src/main/java/com/pharmacie/config/` | Configuration, connexions SQLite, initialisation et assemblage des services. |
| `src/main/java/com/pharmacie/security/` | Hachage des mots de passe, récupération et gestion de session. |
| `src/main/java/com/pharmacie/transaction/` | Contrats de transaction pour les approvisionnements. |
| `src/main/java/com/pharmacie/exception/` | Exceptions métier et techniques. |
| `src/main/resources/fxml/` | Vues JavaFX déclaratives. |
| `src/main/resources/css/` | Styles de l'interface. |
| `src/test/java/` | Tests automatisés. |
| `pom.xml` | Dépendances et configuration Maven. |
| `.github/workflows/ci-cd.yml` | Compilation, tests, packaging Windows et tagging Git. |

Le point d'entrée JavaFX est `com.pharmacie.App`. Le point d'entrée du programme empaqueté est `com.pharmacie.Launcher`.

Le document de conception initial est disponible dans [Conception_pharmacie_v final.md](Conception_pharmacie_v%20final.md). Il décrit les choix de conception du projet ; certaines fonctionnalités ont ensuite évolué lors de l'intégration (notamment les réceptions multi-lots et l'authentification).

## Technologies utilisées

| Technologie | Version / rôle |
| --- | --- |
| Java | JDK 25 |
| JavaFX | 21.0.6 |
| SQLite JDBC | 3.50.3.0 |
| jBCrypt | 0.4 — hachage des mots de passe |
| Lombok | 1.18.48 |
| JUnit Jupiter | 5.13.4 |
| Maven | Gestion des dépendances et compilation |
| Git / GitHub Actions | Gestion de versions et intégration continue |
| jlink / jpackage / WiX | Runtime autonome et installateur Windows |

## Exécution depuis le code source

Cette méthode est destinée à la consultation du code, au développement ou à l'évaluation technique. Elle est indépendante de l'installation Windows.

**Prérequis :** Git, JDK 25 et Maven. Vérifier l'environnement avec `java -version` et `mvn -v`.

```powershell
git clone https://github.com/GG-Theodore89/Pharmacy-Manager.git
cd Pharmacy-Manager

git switch main
mvn clean compile
mvn javafx:run
```

Pour examiner exactement le code source de l'installateur de référence, utiliser `git switch --detach v1.0.0-build.6` avant de compiler.

En développement, la base existante du dépôt peut être copiée vers le dossier de données utilisateur si ce dernier n'existe pas encore. Pour une évaluation sur une base isolée et vierge, lancer l'application avec une URL de base spécifique depuis PowerShell :

```powershell
$oldOptions = $env:JDK_JAVA_OPTIONS
try {
    $dbName = "pharmacie-evaluation-$([guid]::NewGuid().ToString('N')).db"
    $env:JDK_JAVA_OPTIONS = "$oldOptions -Dpharmacie.db.url=jdbc:sqlite:$dbName".Trim()
    mvn javafx:run
} finally {
    $env:JDK_JAVA_OPTIONS = $oldOptions
}
```

La nouvelle base est créée dans le dossier courant. Ne pas ajouter ces fichiers d'évaluation au dépôt.

### Tests automatisés

```powershell
mvn test
```

Les tests couvrent notamment la connexion SQLite, la validation d'une vente et le prélèvement FEFO, la résolution du chemin de la base, la gestion des comptes et la récupération administrateur.

## Base de données et sécurité

La version installée crée automatiquement sa base SQLite au premier démarrage. Elle ne livre pas de base d'utilisateurs préexistante.

| Système | Emplacement par défaut |
| --- | --- |
| Windows | `%LOCALAPPDATA%\PharmacyManager\pharmacie.db` |
| macOS | `~/Library/Application Support/PharmacyManager/pharmacie.db` |
| Linux | `${XDG_DATA_HOME:-~/.local/share}/PharmacyManager/pharmacie.db` |

Les données sont stockées indépendamment du dossier d'installation. L'application initialise les tables et les contraintes via `DatabaseInitializer` et conserve les données lors des mises à jour ordinaires. Pour sauvegarder les données, fermer l'application puis copier le fichier SQLite vers un emplacement sûr.

L'accès administrateur est protégé par des règles métier et des contraintes SQLite. Les mots de passe sont conservés sous forme hachée ; le code de récupération n'est pas stocké en clair.

## Compilation et livraison

Le [workflow CI/CD](.github/workflows/ci-cd.yml) est déclenché lors des pushes vers `main` et `last-dance`. Il réalise les étapes suivantes :

1. Compilation et exécution des tests Maven.
2. Construction du JAR et collecte des dépendances d'exécution.
3. Création d'un environnement Java autonome avec `jlink`.
4. Génération de l'installateur Windows avec `jpackage` et WiX.
5. Mise à disposition de l'installateur et de `build-info.properties` sous forme d'artefact Actions, puis création d'un tag Git associé au commit compilé.

Le fichier `build-info.properties` indique la version, la branche, le SHA Git, le numéro de build et la date de compilation. Il permet de relier l'installateur au code source correspondant.

## Périmètre et limites

Pharmacy Manager constitue un projet académique de gestion locale de pharmacie. Le délai global des alertes de péremption, fixé initialement à 30 jours, est modifiable pendant l'exécution mais n'est pas conservé après fermeture ; les seuils individuels des produits sont persistés. Les alertes sont consultables dans l'application et ne déclenchent pas de notifications externes. La chaîne d'installation automatisée cible Windows ; l'exécution depuis le source nécessite un environnement Java adapté.

---

**Pharmacy Manager — Projet académique, ENSA Marrakech**

