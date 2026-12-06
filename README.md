# VibeChrome

Navigateur Android natif (Kotlin + Jetpack Compose Material 3) avec un **moteur d'extensions hybride** capable de charger des **extensions Chrome** (Manifest V2/V3) et des **add-ons Firefox** (`.xpi` / WebExtensions) sur une base `android.webkit.WebView`.

## Fonctionnalités

### Navigateur (Bloc A)
- Navigation WebView complète : omnibox (URL ou recherche), retour / avancer / accueil / recharger.
- **Onglets multiples** (feuille modale : sélection, fermeture, nouvel onglet).
- **Onglets privés (incognito)** : WebView dédié, données effacées à la fermeture, sans injection d'extensions.
- **Moteurs de recherche** configurables : Google, Bing, DuckDuckGo, Qwant, Startpage, Brave.
- **Téléchargements** avec barre de progression en direct (états : en cours / terminé / annulé / échec), stockage dans `filesDir/Downloads` + copie dans `Download/`.
- **Paramètres** : moteur de recherche, page d'accueil, JavaScript, mode bureau, blocage d'images, moteur d'extensions on/off.
- **Thème** : Sombre (défaut), Clair ou Système.
- **Menu développeur (Bloc C)** : 5 appuis sur le numéro de version `0.2.0` dans *Paramètres → À propos* activent le **mode développeur** (persistant), avec compteur d'appuis restants et ouverture directe du Diagnostic.

### Diagnostic & Outils développeur (Bloc C)
- **Collecteur centralisé** `DiagnosticRepository` (buffer 500 événements, `StateFlow`) branché aux vrais points du code :
  - **WebView** : `onReceivedError`, `onReceivedHttpError`, `onRenderProcessGone` (recréation de l'onglet), navigations, bascule User-Agent bureau.
  - **Réseau** : URLs d'images réellement bloquées via `shouldInterceptRequest` (option « bloquer les images »).
  - **Extensions** : chargement/activation/désactivation, erreurs de parsing, correspondances `matches`, injections JS/CSS (succès et échecs), appels/erreurs du bridge `chrome.*`/`browser.*`.
  - **Téléchargements** : démarrages, réussites, annulations, échecs.
- **Écran Diagnostic** : résumé système (appareil, Android, version WebView, User-Agent, RAM libre/total, onglets actifs, extensions chargées/actives), journal filtrable en temps réel (catégories Tout/WebView/Extensions/Réseau/Téléchargements + niveaux INFO/WARN/ERROR + recherche texte + auto-scroll), actions **Copier le rapport complet**, **Tester un événement**, **Exporter** (fichier `.log`) et **Effacer les logs**.

### Moteur d'extensions (Bloc B)
- **Import** : archives `.zip` / `.xpi` (SAF) **ou dossier décompressé**, extraction protégée contre le **Zip Slip** dans `filesDir/extensions/<extension_id>/`.
- **Détection automatique** du format : Chrome (`manifest.json`, MV2/MV3) ou Firefox (`browser_specific_settings.gecko` / `applications.gecko`).
- **Écran Extensions** : liste avec icône, badge de type (Chrome / Firefox), interrupteur Activer/Désactiver persistant, permissions affichées, page d'options (si déclarée), suppression avec nettoyage des fichiers et données.
- **Injection des `content_scripts`** : évaluation des règles `matches` / `exclude_matches` (patterns Chrome) sur `onPageFinished`, injection JS via `evaluateJavascript` et CSS par `<style>`, erreurs journalisées `[inject]`.
- **Bridge JavaScript unifié `chrome.*` et `browser.*`** :
  - `storage.local` (get / set / remove / clear) → fichier `__storage.json` isolé par `extension_id`.
  - `runtime.getURL`, `runtime.getManifest`, `runtime.sendMessage`, `runtime.onMessage`.
  - `tabs.query`, `tabs.sendMessage` (routage vers l'onglet actif avec réponse).
  - `browser.*` expose les mêmes APIs en promesses ES6 (style Firefox).
- **Popups et options** : accès rapide depuis l'omnibox → `ModalBottomSheet` avec WebView dédié connecté au bridge.
- **2 extensions de démonstration pré-packagées** dans `assets/extensions/`, installées au premier lancement :
  1. `Vibe Dark Mode` (Chrome MV3) : popup `chrome.storage.local` + content script qui applique un filtre sombre.
  2. `Vibe Page Inspector` (Firefox, gecko id `page-inspector@vibe.chrome`) : popup `browser.*` (promesses) + `tabs.sendMessage` (mots, liens, images), rapport enregistré dans `storage.local`.

## Build

```bash
# Prérequis : JDK 17, Android SDK 35
./gradlew :app:assembleDebug
# APK : app/build/outputs/apk/debug/app-debug.apk
```

Tests unitaires (patterns d'URL, parsing de manifest, storage, Zip Slip) :

```bash
./gradlew :app:testDebugUnitTest
```

## Tester les extensions de démonstration

1. Installer l'APK et lancer VibeChrome.
0. **Vérifier les logs de diagnostic** : *Paramètres → À propos* → 5 appuis sur `0.2.0` → l'écran Diagnostic s'ouvre ; naviguer sur une page et ouvrir un popup d'extension : les entrées `[WEBVIEW]`, `[EXTENSION]` (injections, bridge) et `[DOWNLOAD]` remontent en temps réel (bouton *Tester un événement* pour valider le flux).
2. Icône extensions (omnibox) → `Vibe Dark Mode` et `Vibe Page Inspector` doivent apparaître.
3. **Dark Mode (Chrome)** : ouvrir le popup, activer le mode sombre → les pages http(s) reçoivent le filtre ; l'état persiste (rechargement inclus).
4. **Page Inspector (Firefox)** : naviguer sur une page http(s), ouvrir le popup → compteurs mots/liens/images via `browser.tabs.sendMessage` ; bouton « Enregistrer le rapport » → `storage.local`.
5. Importer votre propre `.zip` / `.xpi` depuis l'écran Extensions (bouton **Importer**).

## Structure

```
app/src/main/java/com/vibe/chrome/
├── browser/       # BrowserViewModel, onglets, WebView registry, injection
├── extensions/    # ManifestParser, MatchPattern, ExtensionImporter,
│                  # ExtensionEngine, ScriptInjector, ExtensionBridge,
│                  # ExtensionsScreen, ExtensionPopupSheet
├── downloads/     # DownloadsManager (progression via StateFlow)
├── settings/      # SettingsRepository + moteurs de recherche
├── diagnostics/   # DiagnosticBuffer (logs + crash handler)
├── ui/            # Thème Material 3 + écrans Téléchargements/Paramètres/Diagnostic
└── MainActivity.kt / VibeChromeApp.kt
```

## Limites connues

- Le mode incognito simule la confidentialité (WebView dédiée + effacement des données à la fermeture) ; le moteur WebView Android ne fournit pas de session réellement isolée.
- APIs d'extensions limitées à `storage.local`, `runtime` (getURL/getManifest/sendMessage/onMessage) et `tabs` (query/sendMessage) — suffisant pour la plupart des popups et content scripts simples.

## Licence

Voir [LICENSE](LICENSE).
