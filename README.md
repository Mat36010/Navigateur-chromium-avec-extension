# VibeBrowser

Navigateur web Android natif (Kotlin + Jetpack Compose) basé sur `android.webkit.WebView`, avec à terme un moteur d'extensions web compatible avec la structure des extensions Chromium (`manifest.json` v3).

## Stack

- Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9
- Jetpack Compose (Material 3, BOM 2024.12.01), thème clair/sombre dynamique
- Architecture MVVM (ViewModels, StateFlow, Repositories) — en cours
- `androidx.webkit:webkit:1.12.1`
- compileSdk 35 / targetSdk 35 / minSdk 26

## Build

Ouvrir le projet dans Android Studio (Ladybug+), ou :

```bash
./gradlew :app:assembleDebug
```

> Note : le wrapper Gradle (`gradle-wrapper.jar`) est régénéré automatiquement à l'ouverture du projet par Android Studio ; sinon lancer `gradle wrapper` avec une installation locale de Gradle 8.9+.

## Avancement

- [x] Étape 1 — Squelette compilable : configuration Gradle KTS, manifest, `MainActivity`, `BrowserScreen` (barre d'adresse + WebView DuckDuckGo)
- [ ] Étape 2 — Multi-onglets, navigation privée, blocage de traqueurs
- [ ] Étape 3 — Moteur d'extensions (`ExtensionEngine`), gestion des `.zip`, `manifest.json` v3
- [ ] Étape 4 — Bridge `chrome.*`, popups dans `ModalBottomSheet`
