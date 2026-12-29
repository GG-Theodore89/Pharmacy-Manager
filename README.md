# Pharmacy-Manager

Application de bureau JavaFX + SQLite pour la gestion d'une pharmacie (authentification avec administrateur unique et code de récupération, catalogue produits, stock/lots FEFO, approvisionnements, ventes, tickets, clients, fournisseurs, alertes et bilans).

## Prérequis de développement local

- **JDK 25** (`maven.compiler.release` = `25`)
- **Maven**
- JavaFX `21.0.6`, SQLite JDBC `3.50.3.0`, jBCrypt `0.4`, Lombok `1.18.48`, JUnit Jupiter `5.13.4`

Commandes locales :

```powershell
mvn compile
mvn test
mvn javafx:run
```

Pour cibler explicitement une base SQLite locale lors du développement :

```powershell
mvn javafx:run -Dpharmacie.db.url=jdbc:sqlite:pharmacie.db
```

## Emplacement persistant de la base SQLite

L'application ne stocke **jamais** la base de données dans le répertoire d'installation ni dans un dossier temporaire :

- **Windows :** `%LOCALAPPDATA%\PharmacyManager\pharmacie.db`
- **macOS :** `~/Library/Application Support/PharmacyManager/pharmacie.db`
- **Linux :** `${XDG_DATA_HOME:-~/.local/share}/PharmacyManager/pharmacie.db`

Comportement garanti :

- La base n'est pas incluse dans l'installateur `.exe`.
- La mise à jour (même `UpgradeCode` WiX) et la désinstallation ne suppriment pas `%LOCALAPPDATA%\PharmacyManager\pharmacie.db`.
- Au premier lancement sur une nouvelle machine, `DatabaseInitializer` crée automatiquement toutes les tables, index, contraintes d'administrateur unique et le compte `admin` / `admin` (changement de mot de passe et code de récupération obligatoires).
- En mode développement (non packagé), si la base cible n'existe pas encore mais qu'un `pharmacie.db` existe dans le répertoire courant, il est **copié** (sans jamais être supprimé) vers le répertoire de données utilisateur.
- En mode packagé (`-Dpharmacie.mode=packaged`), l'application ignore toujours tout fichier `pharmacie.db` présent dans le répertoire d'installation.

---

## CI/CD Pipeline (GitHub Actions)

Le workflow [`.github/workflows/ci-cd.yml`](.github/workflows/ci-cd.yml) automatise la compilation, les tests, le packaging Windows (`.exe`) et le tagging Git.

### Périmètre de déclenchement

Le pipeline s'exécute **exclusivement** sur les pushes vers la branche **`last-dance`** :

- Push sur `last-dance` → exécution complète (`build-and-test` → `package-windows` → `create-tag`).
- Push sur `main` ou toute autre branche → aucune exécution.
- Push de tags Git → aucune exécution (aucune boucle infinie possible).
- Pull requests → aucune exécution.

La concurrence est sérialisée (`cancel-in-progress: false`) afin d'éviter les conflits de tags entre deux pushes rapprochés.

### Étapes du pipeline

1. **`build-and-test`** (`permissions: contents: read`) :
   - Checkout du dépôt.
   - Calcul de la version unique et des métadonnées à partir de `pom.xml`.
   - Installation de Temurin **JDK 25** avec cache Maven.
   - Compilation (`mvn -B compile`) et exécution complète des tests (`mvn -B test`).
2. **`package-windows`** (`needs: build-and-test`, `permissions: contents: read`) :
   - Génération de `build-info.properties` (version, tag, branche, SHA, run number, attempt, timestamp).
   - Construction du JAR applicatif (`Main-Class: com.pharmacie.Launcher`).
   - Collecte des dépendances **runtime uniquement** (`lombok` et `junit-jupiter` exclus) + vérification qu'aucune base `.db` n'est embarquée.
   - Installation automatique de **WiX Toolset v3** si absent.
   - Construction d'un runtime Java autonome via **`jlink`**.
   - Génération de l'installateur Windows `.exe` via **`jpackage`** (`--win-per-user-install`, raccourcis menu Démarrer/Bureau, `UpgradeCode` fixe).
   - Upload de l'installateur et de `build-info.properties` comme artifact GitHub Actions (conservation : **30 jours**).
3. **`create-tag`** (`needs: [build-and-test, package-windows]`, `permissions: contents: write`) :
   - Vérification que le tag n'existe ni en local ni sur `origin` (jamais d'écrasement ni de `--force`).
   - Création et push d'un tag annoté pointant vers le commit exact (`github.sha`).

Si la compilation, un test ou le packaging échoue, **aucun installateur n'est publié et aucun tag Git n'est créé**.

### Versioning automatique

La version de base est lue dans `pom.xml` (`1.0-SNAPSHOT` → `1.0.0`), puis enrichie avec le numéro de run et de tentative :

- Première exécution réussie : `v1.0.0-build.15` → installateur `PharmacyManager-v1.0.0-build.15.exe`
- Exécution suivante : `v1.0.0-build.16` → installateur `PharmacyManager-v1.0.0-build.16.exe`
- Relance (re-run) : `v1.0.0-build.16-attempt.2` → installateur `PharmacyManager-v1.0.0-build.16-attempt.2.exe`

Pour compatibilité avec Windows MSI/WiX (`jpackage --app-version`), la version interne de l'installateur utilise le format strictement numérique `MAJOR.MINOR.<run_number>` (ex. `1.0.15`).

### Télécharger les installateurs et consulter les logs

1. Ouvrir l'onglet **Actions** du dépôt GitHub.
2. Sélectionner le workflow **CI/CD Windows Installer (last-dance)**.
3. Cliquer sur un run réussi pour :
   - Inspecter les logs de chaque job (`build-and-test`, `package-windows`, `create-tag`).
   - Télécharger l'artifact nommé `PharmacyManager-last-dance-<tag>`.
4. L'archive contient :
   - `PharmacyManager-<tag>.exe` (installateur autonome, aucun JDK/JavaFX requis sur la machine cible)
   - `build-info.properties` (branche, SHA exact du commit, version, run number, attempt, date UTC)

### Identifier le commit d'un installateur

- Consulter `build-info.properties` dans l'artifact (champ `git.sha`), ou
- Exécuter `git show <tag>` (ex. `git show v1.0.0-build.15`) pour afficher le commit et le message annoté du tag.

### Après installation

1. Lancer `PharmacyManager-<tag>.exe` (aucun Java/Maven/JavaFX à installer).
2. Ouvrir **Pharmacy Manager** depuis le menu Démarrer ou le raccourci Bureau.
3. À la première exécution : se connecter avec `admin` / `admin`, définir un nouveau mot de passe, puis sauvegarder et confirmer le code de récupération administrateur.

### Configuration requise dans GitHub

Dans **Settings → Actions → General → Workflow permissions** :
- S'assurer que le `GITHUB_TOKEN` dispose des droits **Read and write permissions** (pour permettre au job `create-tag` de pousser les tags Git).
- Aucune GitHub Release automatique n'est créée ; les tags Git annotés et les artifacts Actions servent de référence.

### Tester le pipeline

```powershell
git checkout last-dance
git status
git add .
git commit -m "Implement auth, admin recovery, and Windows CI/CD pipeline"
git push origin last-dance
```
