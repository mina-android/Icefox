# Changelog

All notable changes to the **Icefox** web browser will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [1.1.1] - 2026-12-10

### Fixed
- **Startup Crash / Splash Screen Hang**:
  - Fixed native startup crash (`RustBuffer length exceeds capacity` UniFFI ABI mismatch and `libart.so` `SIGSEGV` on Android 17) by aligning `geckoview-omni` (`161.0.20261130185826`), `ApplicationServices` (`161.0`), and `Glean` (`71.0.0`), and patching unused FxA/Autofill/Nimbus references (`AccountStorage.kt`, `FirefoxAccount.kt`, `FxaAccountManager.kt`, `WorkManagerSyncManager.kt`, `AutofillCrypto.kt`, `Types.kt`, `AutofillCreditCardsAddressesStorage.kt`, `NimbusSetup.kt`).
- **Release Signing & Upgrade Note**:
  - Bumped to `1.1.1` (`versionCode 4`). Note: `v1.0.1` was signed with the Android Debug key, whereas `v1.1.0+` is signed with the Icefox release key (`icefox.jks`), so upgrading from `v1.0.1` requires a one-time uninstall before installing `v1.1.1`.
- **CI `glean_parser` Alignment**:
  - Updated `.github/workflows/release.yml` to install `glean_parser~=22.0` for Glean `71.0.0`.

---

## [1.1.0] - 2026-12-09

### Added
- **In-App Auto-Updater (`org.mozilla.fenix.updater`)**:
  - Added silent, 24-hour rate-limited background update checks on launch (`HomeActivity.onResume`) via the GitHub Releases API (`mina-android/Icefox`), controlled by a new **Automatic update checks** toggle in Settings (enabled by default).
  - Added a manual **Check for updates** entry in **Settings → About Icefox**.
  - Added a Material update dialog displaying version, APK size, release notes, and **Update** / **Later** / **Skip this version** actions.
  - Added ABI-matched APK download (`arm64-v8a`, `armeabi-v7a`, `x86_64`) into `cacheDir/updates/`, **SHA-256** verification against `SHA256SUMS.txt`, and Android package installer handoff via `FileProvider`.
- **GitHub Actions CI/CD Workflows**:
  - Added `.github/workflows/release.yml` (triggered on `v*` tags and `workflow_dispatch`) to build signed `forkRelease` split APKs, generate `SHA256SUMS.txt`, extract changelog notes, and publish GitHub Releases.
  - Added `.github/workflows/geckoview-update-check.yml` (weekly Monday schedule + `workflow_dispatch`) to poll `maven.mozilla.org` for newer stable `geckoview-omni` releases and open a PR updating `version.txt` and `buildid.h`.
- **Configurable GeckoView Channel**:
  - Updated `gradle/mozconfig.gradle` to support `-PgeckoChannel=release|beta|nightly` or `local.properties` `geckoChannel=...` (defaulting to `release`).

### Changed
- **GeckoView 162.0 Upgrade**:
  - Upgraded `geckoview-omni` from `158.0.20261021001945` (`158.0.2`) to **`162.0.20261204170453`** (`162.0`) in `version.txt` and `buildid.h`.
  - Patched `GeckoIPProtectionDelegate.kt` in `android-components/components/browser/engine-gecko` to remove the dropped `SERVICE_STATE_OPTED_OUT` constant in GeckoView 162.
  - Retained `ApplicationServices` (`158.0.1`) and `Glean` (`70.2.0`) for binary compatibility with vendored `android-components`.
- **Version Bump**:
  - Bumped application `versionName` to `1.1.0` and `versionCode` to `3` in `app/build.gradle`.

---

## [1.0.1] - 2026-10-29

### Changed
- **README, License & GitHub Releases**: Added Mozilla Public License 2.0 (`LICENSE`, matching upstream Firefox / Iceraven Browser), updated `README.md` to adopt `README_TEMPLATE.md` (`style=flat` badges, pinned Developer/Donate badge bars, MPL-2.0 license section, FAQs removed), and aligned GitHub release notes (`v1.0.0`–`v1.0.1`) with the `IT-Box` release note format.

### 🎨 Icon Polish & Universal Asset Refresh
- **Generous Safe-Zone Homescreen Adaptive Icon**:
  - Scaled adaptive icon foreground artwork (`ic_launcher_foreground.png`) and Android 12+ `<monochrome>` layer (`ic_launcher_monochrome.png`) to **50%** canvas scale, providing ~4.2dp of breathing clearance around the fox ear tips and tail, eliminating edge clipping on all circular, squircle, and OEM launcher masks.
- **Normal & Standalone Launcher Icon Margins**:
  - Scaled normal standalone launcher icons inside their circular badges to ~55% diameter (11px margin on 48px base) across all densities (`mdpi`, `hdpi`, `xhdpi`, `xxhdpi`, `xxxhdpi`) ensuring generous breathing room and zero edge cutting.
- **Icefox Splash Screen Icon**:
  - Updated `ic_splash_logo` in `forkRelease` and `forkDebug` to display the clean floating Icefox brand mark centered at a compact `72dp × 72dp` on the splash screen background, ensuring the fox ears and contours remain completely unclipped by Android's circular splash mask.
- **Universal Brand Mark Refresh**:
  - Updated `ic_wordmark_logo` in `res/drawable-nodpi/` for both `forkRelease` and `forkDebug` with high-resolution Icefox artwork for the homepage header, search widget, and authentication screens.
  - Updated store and web icons (`ic_launcher-web.png`, `ic_launcher-playstore.png`) with safe margins.
  - Updated `README.md` to follow the universal template structure (`flat-square` badges, engineering-focused sections, FAQ, self-building steps, donation links, and MPL-2.0 license details).
- **Launcher Bloat Reduction & Manifest Cleanliness**:
  - Excised all obsolete alternative app icon `<activity-alias>` entries (20+ aliases) from `AndroidManifest.xml` to prevent launcher bloat and unnecessary manifest size.
  - Excised the "App icon" / "Select App Icon" preference category from `customization_preferences.xml`.
- **Dynamic Themed Icon & Theme Matching Background**:
  - Added full Android 12+ Material You Themed Icon (`ic_launcher_monochrome.png`) support for homescreen icon tinting.
  - Configured adaptive icon background to match theme luminance (`#FFFFFF` in light mode, `#1C1B1F` in dark mode).
- **Developer Attribution**:
  - Updated developer profile link in the About screen (`AboutFragment.kt`) to point directly to developer Mina Android's portfolio (`https://portfolio.minaashraf285.workers.dev/`).
- **Version Bump**:
  - Bumped application `versionName` to `1.0.1` and `versionCode` to `2` in `app/build.gradle`.

---

## [1.0.0] - 2026-10-27

### Initial Release: Icefox Zero-Account Edition (Forked from Iceraven Browser)

This initial release establishes **Icefox**, an offline-first, unencumbered fork of Iceraven Browser built on Mozilla GeckoView `158.0.2` and Android Components.

#### 🛡️ Zero-Account & Zero-Sync Architecture
- **Mozilla Account (FxA) Excision**:
  - Completely excised `FxaAccountManager`, Mozilla Account login, signup, authentication flows, and QR constellation / device pairing.
  - Stripped "Sync and save data", "Send tab to device", and account preferences from main menus, navigation graphs, and share sheets.
- **Sync Engines Disconnected**:
  - Permanently unbound all Sync engines (`SyncEngine.History`, `SyncEngine.Bookmarks`, `SyncEngine.Passwords`, `SyncEngine.Tabs`, `SyncEngine.CreditCards`, `SyncEngine.Addresses`) from `GlobalSyncableStoreProvider`.
- **Tabs Tray Streamlining**:
  - Fixed the Tabs Tray to a clean 2-page or 3-page layout (Normal Tabs, Private Tabs, and optional Tab Groups).
  - Permanently removed the `SyncedTabs` page, cloud tab sync indicators, and empty-state sync cards.

#### 🔒 Zero-Password & Zero-Autofill Storage
- **GeckoView Autocomplete Storage Nullified**:
  - Hardened `GeckoRuntime.autocompleteStorageDelegate` to strictly remain `null`.
  - Suppressed all engine-level prompts to save credentials, website logins, credit cards, and postal addresses.
- **Password Manager Excised**:
  - Disabled `feature-logins`, saved logins preferences, and exception lists. Credential management is delegated to external OS-level autofill providers (e.g. Bitwarden, KeePassDX).

#### 📑 Zero-Bookmarks & Zero-AI Hygiene
- **Bookmarks Purged**:
  - Permanently removed bookmark creation buttons, bookmark star toolbar icons, bookmark folders, import/export tools, and settings.
  - Stripped `bookmarksStorage.warmUp()` from application boot.
  - Excised bookmarks shortcut (`BOOKMARKS_SEARCH_ENGINE_ID`) from the homepage search shortcuts sheet.
- **AI Controls & Summarization Removed**:
  - Permanently disabled and stripped AI page summaries ("shake to summarize"), AI preference toggles, and generative telemetry.
  - Preserved standard offline page translation.

#### 🎨 Interface Polish & Branding
- **Icefox Identity & Versioning**:
  - Rebranded application name to **Icefox** across all system manifests, shortcuts, strings, and settings.
  - Updated application ID to `com.ma.icefox` and URL schemes to `icefox://` and `icefox-debug://`.
  - Set application version to `1.0.0` across default configurations and split architecture APK outputs.
- **Dynamic Wordmark Typography**:
  - Replaced legacy bitmap wordmarks in `WordmarkAndLogo.kt` with dynamic Jetpack Compose Material 3 typography (`headlineMedium`), adapting crisply to wallpaper palette and theme luminance.
- **About Dev Section**:
  - Added dedicated developer attribution items to the top of the About screen:
    - **Mina Android** (`https://portfolio.minaashraf285.workers.dev/`)
    - **Source code** (`https://github.com/mina-android/Icefox`)
    - **Other Projects by Mina Android** (`https://github.com/mina-android`)
- **App Icon & Dynamic Theming**:
  - Replaced legacy launcher icons with a custom Icefox adaptive icon (`app_icon.png`), optimized with calculated safe-zone margins (60% canvas ratio) to ensure zero clipping on circular launcher masks while eliminating excessive blank space.
  - Implemented Android 12+ homescreen Material You Themed Icon (`themed_icon.png`) via `<monochrome>` layer for dynamic wallpaper and system palette tinting.
  - Configured adaptive launcher background to match the system theme luminance (`#FFFFFF` in light mode, `#1C1B1F` in dark mode).
  - Removed "App icon" / "Select App Icon" preference category from Customize Settings.
  - Excised 20+ obsolete alternative icon `<activity-alias>` entries from `AndroidManifest.xml` to prevent launcher bloat.
- **Nag Banner & Shortcut Removal**:
  - Removed "Set as default browser" prompt cards from the 3-dots menu (`MenuDialogFragment.kt`).
  - Excised default browser onboarding prompts from first-run onboarding (`OnboardingFragment.kt`) and hidden settings toggles.
  - Removed homepage news / Pocket stories entry button (`showStoriesButton = false`) and no-op'd "Discover More" screen navigation.
  - Excised the voice typing / search microphone button from both the search toolbar and display toolbar (`shouldShowVoiceSearch = false`).

#### 🧹 Cold-Start Zero-Trace Hygiene
- **`AccountAndLoginPurge`**:
  - Introduced startup hygiene task running during cold application boot to actively detect and shred obsolete SQLite database files: `logins.db`, `autofill.db`, `remote_tabs.db`, `pocket.db`, and `bookmarks.db`.
  - Purged legacy FxA sync tokens and obsolete SharedPreferences keys.

#### 🔧 Repository & Build Configuration
- Added all AI instruction documents (`AGENTS.md`, `AI_INSTRUCTIONS.md`, `CLAUDE.md`, `GEMINI.md`, implementation plans) and `.gitignore` itself to `.gitignore`, keeping internal assistant files local and untracked.
