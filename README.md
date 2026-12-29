# Pharmacy Manager

Application de bureau de gestion d'une pharmacie, dÃ©veloppÃ©e dans le cadre d'un projet acadÃ©mique Ã  l'ENSA Marrakech.

Pharmacy Manager centralise les opÃ©rations quotidiennes de la pharmacie : catalogue de produits, suivi des lots et du stock, rÃ©ceptions, ventes, tickets, gestion des clients et des fournisseurs, alertes et bilans. L'application utilise une interface JavaFX en franÃ§ais et une base de donnÃ©es SQLite locale.

## Installation rapide â€” Windows

**[TÃ©lÃ©charger PharmacyManager-v1.0.0-build.6.exe](https://github.com/GG-Theodore89/Pharmacy-Manager/releases/download/v1.0.0-build.6/PharmacyManager-v1.0.0-build.6.exe)**

[Voir la version de rÃ©fÃ©rence et ses fichiers](https://github.com/GG-Theodore89/Pharmacy-Manager/releases/tag/v1.0.0-build.6) Â· [Code source de cette version](https://github.com/GG-Theodore89/Pharmacy-Manager/tree/v1.0.0-build.6)

| Version de livraison | Branche de compilation | Commit |
| --- | --- | --- |
| `v1.0.0-build.6` | `main` | `8a0cb0b` |

1. TÃ©lÃ©charger l'installateur Windows (.exe).
2. ExÃ©cuter le fichier et suivre les Ã©tapes d'installation.
3. Ouvrir **Pharmacy Manager** depuis le menu DÃ©marrer ou le raccourci du Bureau.
4. Se connecter et terminer la configuration de sÃ©curitÃ© initiale.

L'installateur inclut l'environnement d'exÃ©cution Java et les dÃ©pendances nÃ©cessaires : **aucune installation prÃ©alable de Java, JavaFX, Maven ou SQLite n'est requise**.

Si le tÃ©lÃ©chargement direct est indisponible, l'installateur a Ã©galement Ã©tÃ© gÃ©nÃ©rÃ© par le [workflow GitHub Actions](https://github.com/GG-Theodore89/Pharmacy-Manager/actions). Ouvrir le run rÃ©ussi correspondant au commit `8a0cb0b` et tÃ©lÃ©charger l'artefact `PharmacyManager-main-v1.0.0-build.6`, puis extraire l'archive. Les artefacts Actions ont une durÃ©e de conservation limitÃ©e et leur tÃ©lÃ©chargement nÃ©cessite un accÃ¨s au dÃ©pÃ´t.

### PremiÃ¨re connexion

Sur une installation disposant d'une **nouvelle base de donnÃ©es**, les identifiants initiaux sont :

| Champ | Valeur |
| --- | --- |
| Nom d'utilisateur | `admin` |
| Mot de passe initial | `admin` |

Le premier accÃ¨s impose le changement du mot de passe, puis la gÃ©nÃ©ration et la confirmation d'un code de rÃ©cupÃ©ration administrateur. Ce code doit Ãªtre conservÃ© en lieu sÃ»r. Il permet de rÃ©cupÃ©rer l'accÃ¨s administrateur en cas d'oubli du mot de passe.

Si une base existe dÃ©jÃ , les comptes et mots de passe existants sont conservÃ©s. Les identifiants initiaux ci-dessus ne rÃ©initialisent pas un compte dÃ©jÃ  configurÃ©.

## FonctionnalitÃ©s

| Module | FonctionnalitÃ©s principales |
| --- | --- |
| **Accueil** | Tableau de bord, chiffre d'affaires journalier, nombre de ventes, produits disponibles, alertes et raccourcis. |
| **Authentification et comptes** | Connexion, dÃ©connexion, administrateur unique, crÃ©ation de comptes utilisateur et rÃ©cupÃ©ration administrateur. |
| **Produits** | Catalogue de mÃ©dicaments et de produits de parapharmacie, recherche, crÃ©ation, modification, activation, dÃ©sactivation et seuil d'alerte. |
| **Stock et lots** | Suivi des quantitÃ©s disponibles, dates de pÃ©remption, consultation des lots et calcul du stock vendable. |
| **Approvisionnements** | RÃ©ception de plusieurs lots et produits dans une mÃªme opÃ©ration, avec fournisseur facultatif et historique des rÃ©ceptions. |
| **Ventes** | Recherche de produits, panier, association facultative Ã  un client, validation et annulation d'une vente. |
| **Tickets** | GÃ©nÃ©ration, aperÃ§u, rÃ©affichage et commande d'impression des tickets. |
| **Clients et fournisseurs** | Consultation, ajout, modification et gestion du statut actif. |
| **Alertes** | DÃ©tection des lots pÃ©rimÃ©s ou proches de la pÃ©remption, ruptures et stocks bas ; filtres et configuration des seuils. |
| **Bilans** | Historique des ventes et indicateurs financiers sur une pÃ©riode. |

### Parcours de dÃ©monstration

Sur une base nouvellement crÃ©Ã©e, le catalogue et le stock sont initialement vides. Le parcours suivant permet de dÃ©couvrir les fonctionnalitÃ©s sans utiliser de donnÃ©es rÃ©elles :

1. Configurer le compte administrateur.
2. CrÃ©er un produit fictif dans **Stock â†’ Produits** et dÃ©finir un seuil d'alerte.
3. Enregistrer un fournisseur fictif, puis une rÃ©ception dans **Stock â†’ Approvisionnements**, avec une quantitÃ© et une date de pÃ©remption valides.
4. Ouvrir **Nouvelle vente**, ajouter le produit au panier et valider la vente. Consulter le ticket et le stock restant.
5. Consulter les **Alertes** et le **Bilan**. Pour observer une alerte de stock bas, dÃ©finir un seuil supÃ©rieur ou Ã©gal au stock vendable restant (si ce stock est strictement positif).
6. Annuler la vente depuis l'Ã©cran prÃ©vu Ã  cet effet et vÃ©rifier la restitution des quantitÃ©s aux lots d'origine.

## RÃ¨gles mÃ©tier principales

- **Stock calculÃ©** : le stock vendable correspond Ã  la somme des quantitÃ©s disponibles des lots non pÃ©rimÃ©s.
- **FEFO (First Expired, First Out)** : lors d'une vente, les lots dont la date de pÃ©remption est la plus proche sont utilisÃ©s en prioritÃ©.
- **PÃ©remption** : un lot dont la date de pÃ©remption prÃ©cÃ¨de la date du jour est exclu de la vente.
- **TraÃ§abilitÃ©** : les prÃ©lÃ¨vements sont associÃ©s aux lignes de vente ; une annulation restitue les quantitÃ©s aux lots d'origine.
- **Transactions** : les Ã©critures liÃ©es Ã  une vente, Ã  son annulation ou Ã  une rÃ©ception groupÃ©e sont traitÃ©es de maniÃ¨re transactionnelle.
- **Alertes calculÃ©es Ã  la demande** : les alertes ne sont pas stockÃ©es dans une table dÃ©diÃ©e ; elles sont recalculÃ©es Ã  partir des donnÃ©es courantes.
- **Montants** : les calculs monÃ©taires utilisent `BigDecimal`.

Les quatre types d'alertes sont les suivants :

| Type | Condition |
| --- | --- |
| `PERIME` | Lot de quantitÃ© positive dont la date de pÃ©remption est antÃ©rieure Ã  aujourd'hui. |
| `PEREMPTION_PROCHE` | Lot de quantitÃ© positive, non pÃ©rimÃ©, dont la date de pÃ©remption est comprise entre aujourd'hui et le dÃ©lai d'avertissement. |
| `RUPTURE` | Produit actif dont le stock vendable est nul. |
| `STOCK_BAS` | Produit actif dont le stock vendable est strictement positif et infÃ©rieur ou Ã©gal au seuil configurÃ©. |

## Architecture du projet

L'application adopte une architecture en couches afin de sÃ©parer la prÃ©sentation, les rÃ¨gles mÃ©tier et l'accÃ¨s aux donnÃ©es.

```mermaid
flowchart TD
    I["Interface JavaFX : vues FXML et CSS"] --> C["ContrÃ´leurs JavaFX"]
    C --> S["Interfaces et implÃ©mentations des services"]
    S --> D["Interfaces DAO"]
    D --> J["DAO JDBC"]
    D -.-> M["DAO mÃ©moire / tests"]
    J --> B[("Base SQLite")]
    S -.-> T["ModÃ¨les et DTO"]
    C -.-> T
```

| Dossier / fichier | ResponsabilitÃ© |
| --- | --- |
| `src/main/java/com/pharmacie/model/` | EntitÃ©s du domaine mÃ©tier. |
| `src/main/java/com/pharmacie/dto/` | Objets de transfert de donnÃ©es et formulaires. |
| `src/main/java/com/pharmacie/dao/` | Contrats d'accÃ¨s aux donnÃ©es et implÃ©mentations JDBC ou mÃ©moire. |
| `src/main/java/com/pharmacie/service/` | Contrats mÃ©tier, implÃ©mentations et services simulÃ©s. |
| `src/main/java/com/pharmacie/ui/` | Navigation, Ã©tat de l'application et contrÃ´leurs JavaFX. |
| `src/main/java/com/pharmacie/config/` | Configuration, connexions SQLite, initialisation et assemblage des services. |
| `src/main/java/com/pharmacie/security/` | Hachage des mots de passe, rÃ©cupÃ©ration et gestion de session. |
| `src/main/java/com/pharmacie/transaction/` | Contrats de transaction pour les approvisionnements. |
| `src/main/java/com/pharmacie/exception/` | Exceptions mÃ©tier et techniques. |
| `src/main/resources/fxml/` | Vues JavaFX dÃ©claratives. |
| `src/main/resources/css/` | Styles de l'interface. |
| `src/test/java/` | Tests automatisÃ©s. |
| `pom.xml` | DÃ©pendances et configuration Maven. |
| `.github/workflows/ci-cd.yml` | Compilation, tests, packaging Windows et tagging Git. |

Le point d'entrÃ©e JavaFX est `com.pharmacie.App`. Le point d'entrÃ©e du programme empaquetÃ© est `com.pharmacie.Launcher`.

Le document de conception initial est disponible dans [Conception_pharmacie_v final.md](Conception_pharmacie_v%20final.md). Il dÃ©crit les choix de conception du projet ; certaines fonctionnalitÃ©s ont ensuite Ã©voluÃ© lors de l'intÃ©gration (notamment les rÃ©ceptions multi-lots et l'authentification).

## Technologies utilisÃ©es

| Technologie | Version / rÃ´le |
| --- | --- |
| Java | JDK 25 |
| JavaFX | 21.0.6 |
| SQLite JDBC | 3.50.3.0 |
| jBCrypt | 0.4 â€” hachage des mots de passe |
| Lombok | 1.18.48 |
| JUnit Jupiter | 5.13.4 |
| Maven | Gestion des dÃ©pendances et compilation |
| Git / GitHub Actions | Gestion de versions et intÃ©gration continue |
| jlink / jpackage / WiX | Runtime autonome et installateur Windows |

## ExÃ©cution depuis le code source

Cette mÃ©thode est destinÃ©e Ã  la consultation du code, au dÃ©veloppement ou Ã  l'Ã©valuation technique. Elle est indÃ©pendante de l'installation Windows.

**PrÃ©requis :** Git, JDK 25 et Maven. VÃ©rifier l'environnement avec `java -version` et `mvn -v`.

```powershell
git clone https://github.com/GG-Theodore89/Pharmacy-Manager.git
cd Pharmacy-Manager

git switch main
mvn clean compile
mvn javafx:run
```

Pour examiner exactement le code source de l'installateur de rÃ©fÃ©rence, utiliser `git switch --detach v1.0.0-build.6` avant de compiler.

En dÃ©veloppement, la base existante du dÃ©pÃ´t peut Ãªtre copiÃ©e vers le dossier de donnÃ©es utilisateur si ce dernier n'existe pas encore. Pour une Ã©valuation sur une base isolÃ©e et vierge, lancer l'application avec une URL de base spÃ©cifique depuis PowerShell :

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

La nouvelle base est crÃ©Ã©e dans le dossier courant. Ne pas ajouter ces fichiers d'Ã©valuation au dÃ©pÃ´t.

### Tests automatisÃ©s

```powershell
mvn test
```

Les tests couvrent notamment la connexion SQLite, la validation d'une vente et le prÃ©lÃ¨vement FEFO, la rÃ©solution du chemin de la base, la gestion des comptes et la rÃ©cupÃ©ration administrateur.

## Base de donnÃ©es et sÃ©curitÃ©

La version installÃ©e crÃ©e automatiquement sa base SQLite au premier dÃ©marrage. Elle ne livre pas de base d'utilisateurs prÃ©existante.

| SystÃ¨me | Emplacement par dÃ©faut |
| --- | --- |
| Windows | `%LOCALAPPDATA%\PharmacyManager\pharmacie.db` |
| macOS | `~/Library/Application Support/PharmacyManager/pharmacie.db` |
| Linux | `${XDG_DATA_HOME:-~/.local/share}/PharmacyManager/pharmacie.db` |

Les donnÃ©es sont stockÃ©es indÃ©pendamment du dossier d'installation. L'application initialise les tables et les contraintes via `DatabaseInitializer` et conserve les donnÃ©es lors des mises Ã  jour ordinaires. Pour sauvegarder les donnÃ©es, fermer l'application puis copier le fichier SQLite vers un emplacement sÃ»r.

L'accÃ¨s administrateur est protÃ©gÃ© par des rÃ¨gles mÃ©tier et des contraintes SQLite. Les mots de passe sont conservÃ©s sous forme hachÃ©e ; le code de rÃ©cupÃ©ration n'est pas stockÃ© en clair.

## Compilation et livraison

Le [workflow CI/CD](.github/workflows/ci-cd.yml) est dÃ©clenchÃ© lors des pushes vers `main` et `last-dance`. Il rÃ©alise les Ã©tapes suivantes :

1. Compilation et exÃ©cution des tests Maven.
2. Construction du JAR et collecte des dÃ©pendances d'exÃ©cution.
3. CrÃ©ation d'un environnement Java autonome avec `jlink`.
4. GÃ©nÃ©ration de l'installateur Windows avec `jpackage` et WiX.
5. Mise Ã  disposition de l'installateur et de `build-info.properties` sous forme d'artefact Actions, puis crÃ©ation d'un tag Git associÃ© au commit compilÃ©.

Le fichier `build-info.properties` indique la version, la branche, le SHA Git, le numÃ©ro de build et la date de compilation. Il permet de relier l'installateur au code source correspondant.

## PÃ©rimÃ¨tre et limites

Pharmacy Manager constitue un projet acadÃ©mique de gestion locale de pharmacie. Le dÃ©lai global des alertes de pÃ©remption, fixÃ© initialement Ã  30 jours, est modifiable pendant l'exÃ©cution mais n'est pas conservÃ© aprÃ¨s fermeture ; les seuils individuels des produits sont persistÃ©s. Les alertes sont consultables dans l'application et ne dÃ©clenchent pas de notifications externes. La chaÃ®ne d'installation automatisÃ©e cible Windows ; l'exÃ©cution depuis le source nÃ©cessite un environnement Java adaptÃ©.

---

**Pharmacy Manager â€” Projet acadÃ©mique, ENSA Marrakech**

