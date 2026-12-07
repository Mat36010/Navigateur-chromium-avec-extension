# VibeChrome Desktop (Windows / macOS / Linux) + fondations iOS

Portage Compose Multiplatform de VibeChrome, dans un build Gradle **indépendant** du projet Android.

## Contenu

- **Moteur web réel** : Chromium via [KCEF](https://github.com/DatL4g/KCEF) (Desktop) et
  WKWebView (iOS), au travers de
  [compose-webview-multiplatform](https://github.com/KevinnZou/compose-webview-multiplatform) 2.0.3.
- **Onglets** : multi-onglets avec barre d'onglets, barre d'adresse (URL ou recherche
  DuckDuckGo), retour/avant/actualiser.
- **Onglet Téléchargements** : téléchargements réels (redirections suivies,
  `Content-Disposition`, noms uniques, progression, ouverture du fichier/dossier),
  persistés dans `~/.vibechrome-desktop/downloads.json`.
- **Cibles** : `jvm` (Desktop), `iosArm64`, `iosSimulatorArm64` (fondations iOS).

## Lancer sur votre machine (dev)

```bash
cd desktop
gradle :run   # ou ./gradlew si wrapper installé
```

Au **premier lancement**, KCEF télécharge les binaires Chromium (~150 Mo) depuis GitHub ;
une barre de progression s'affiche, puis le navigateur s'ouvre. Les lancements suivants
utilisent le cache local (`~/.vibechrome-desktop/kcef-bundle`).

## Windows portable

Voir la publication sur la page gh-pages : `VibeChrome-Desktop-<version>-windows-portable.zip`
(JAR auto-suffisant + JRE Temurin 17 x64 embarqué + `VibeChrome.bat`).
Fonctionne sur Windows x86-64 et Windows ARM64 (via l'émulation x64 de Windows).

```bat
VibeChrome.bat
```

## iOS (fondations — assemblage final sur macOS uniquement)

Le framework statique `VibeChromeKit` est exposé pour `iosArm64` et `iosSimulatorArm64` :

```bash
cd desktop
gradle :linkReleaseFrameworkVibeChromeKitIosArm64
gradle :linkReleaseFrameworkVibeChromeKitIosSimulatorArm64
```

L'assemblage d'un `.ipa` (même non signé) exige Xcode/macOS — impossible depuis un
environnement Linux. Étapes sur un Mac :

1. `gradle :syncFramework` puis intégrer `VibeChromeKit.xcframework` dans un projet Xcode.
2. Ajouter une `AppDelegate` SwiftUI qui monte la vue Compose (`MainKtViewController`
   via `MainViewController.kt` — à ajouter dans `iosMain`).
3. `xcodebuild archive` + `xcodebuild -exportArchive` (signature requise pour
   l'installation ; un `.ipa` non signé s'obtient avec `-allowProvisioningUpdates` désactivé
   et `CODE_SIGNING_ALLOWED=NO`).

Le code UI partagé (barre d'onglets, barre d'adresse, onglet Téléchargements, WebView)
est déjà compilable pour iOS via le module common.
