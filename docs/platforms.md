# Platforms

How the Android and desktop clients are built and packaged. The JVM/desktop
build needs no Android SDK; see [`development.md#prerequisites`](development.md#prerequisites).

## Android

The app's `minSdk` is **27** (Android 8.1), read from `android-minSdk` in
`gradle/libs.versions.toml`. It is the first level where
`SQLiteDatabase.openDatabase(File, OpenParams)` exists, so the Android
dictionary-pack reader needs no deprecation workaround.

```sh
./gradlew :app:assembleDebug             # build the debug APK
./gradlew :app:installDebug              # install on a running device/emulator
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### The release APK

```sh
./gradlew :app:assembleRelease -Plekto.android=true   # the APK a release ships
```

The release lane publishes it as `Lekto-<version>-android.apk`. Its `versionCode`
is derived from `lekto.version` rather than kept as a second number:
`major * 10000 + minor * 100 + patch`, so `1.0.0` is `10000`, `1.1.0` `10100`
and `1.1.1` `10101`. It rises with every published APK, because that is what lets
an installed copy be updated. A preview is named by its git tag, not by
`lekto.version` — jpackage rejects a version suffix — so a preview and its final
share a `versionCode`, which Android still installs as an update because the same
key signs both. `minor` and `patch` stay below 100; the build fails rather than
emit a colliding code.

The APK is signed with the project's release key, never a per-machine one: the
key must sign every release or an installed copy can never be updated again. The
release lane decodes the key from `ANDROID_KEYSTORE_BASE64` into `$RUNNER_TEMP`,
so it never enters the workspace, and passes its path in
`lekto.android.keystore`; the alias and the two passwords arrive as
`ANDROID_KEY_ALIAS`, `ANDROID_KEYSTORE_PASSWORD` and `ANDROID_KEY_PASSWORD`, so no
secret reaches a command line or a Gradle property. `apksigner verify
--print-certs` checks the file that is actually published, and `aapt dump
badging` checks it carries the version it claims.

A build without those inputs stays unsigned, which is what a fork and the `fast`
lane rely on; a build given the keystore but not the rest fails rather than
publishing an unsigned APK. To sign locally:

```sh
ANDROID_KEYSTORE_PASSWORD=… ANDROID_KEY_ALIAS=lekto ANDROID_KEY_PASSWORD=… \
  ./gradlew :app:assembleRelease -Plekto.android=true \
  -Plekto.android.keystore=/path/to/lekto-release.jks
```

A signed build writes `app/build/outputs/apk/release/app-release.apk`; an unsigned
one writes `app-release-unsigned.apk` beside it. R8 is off in this build: the
release APK is not minified or shrunk. A minified build needs its own tests before
it can ship.

The debug entry (`OfflineTranslatorDebugActivity`) lives in the debug-only Android
source set (`app/src/androidDebug/kotlin`) and is declared only in
`app/src/debug/AndroidManifest.xml`, with `android:exported="false"`. Neither the
class nor the manifest entry is part of a release build, so the shipped floor has
no path to it.

## The offline translator engine

The **Offline translator** runs on the device through
[Llamatik](https://github.com/llamatik/Llamatik) (MIT), named only by
`integrations/offline-translation` (ARCHITECTURE.md). One version is in the
catalogue; each target resolves the artefact it can run:

- **Android** resolves `com.llamatik:core-android` under the module's
  `androidMain`. Its AAR metadata declares `minCompileSdk=37` while the project
  pins `compileSdk=36`. `android.suppressUnsupportedCompileSdk=37,37.0` silences
  AGP's unsupported-SDK warning but does **not** waive the AAR metadata check, so
  `gradle.properties` also sets `android.experimental.disableCompileSdkChecks=true`.
  That keeps every module on platform 36, which CI installs. The risk is
  explicit: if the engine ever calls an API that only exists in 37, the check will
  have hidden it — raise `compileSdk` and install that platform in CI before
  shipping such a version. The AAR carries native libraries for four ABIs
  (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`) and is about 86 MB, so the debug
  APK grows to roughly 237 MB with no ABI filters. The build adds none; trimming
  the APK with splits or ABI filters is a packaging decision recorded for later.
- **Desktop** resolves `com.llamatik:core-jvm` under the module's `jvmMain`. The
  JAR carries llama.cpp natives for **Linux x86-64, Windows x86-64 and macOS
  arm64**; `DesktopEngineSupport` probes `os.name`/`os.arch` and wires no engine
  elsewhere, so macOS Intel and a Linux arm64 source build report the feature
  unavailable instead of offering a download that could not load. Linux arm64 has
  no installer today. The artefact is about **146 MiB compressed** (393 MiB
  unpacked), so every installer carries it — including the macOS Intel DMG, where
  the feature stays off; excluding it per architecture is deliberately deferred.
  The runtime extracts its native library to a temporary directory at load time,
  which a future signed and notarized macOS bundle could not do under the
  hardened runtime without disabling library validation
  ([research note](research/offline-translator-desktop-targets.md#82-macos-signing-hardened-runtime-and-entitlements),
  §8.2).

The desktop composition root, `app.lekto.desktopOfflineTranslation`, mirrors
`androidOfflineTranslation`: it builds the model store under the app-private
`models/` root (outside the **Vault**), the engine choice and run marker under
`settings/`, the published catalogue with the shipped entry as fallback, the JVM
downloader, and the translator whose **Memory floor** is the JVM's reported total
physical memory. It gates on the same OS/architecture matrix — injected as a probe,
so the five cases are tested on any host — and returns no services at all on an
uncovered pair. The screen therefore never receives services with a null
translator and never offers a download that could not load.

The bridge that drives the runtime is written once in `jvmSharedMain` and
compiled for both targets; only the artefact differs. The adapter's mapping is
proved on the host with a fake engine. The one test that loads a real native is
opt-in and runs in the CI `native-smoke` job —
[`development.md#the-native-smoke-lane`](development.md#the-native-smoke-lane).

## Desktop

```sh
./gradlew :app:run                        # run the desktop app
```

The desktop client is packaged for the three desktop systems:

- **Windows** — a `.msi` and a `.exe`, both built by jpackage. The MSI is the
  Windows Installer package: Add/Remove Programs, silent install and managed
  deployment, with `upgradeUuid` replacing the previous version. The EXE is the
  double-click installer.
- **macOS** — a `.dmg`, built by jpackage, for Apple Silicon and for Intel.
- **Linux** — a portable `.AppImage`. jpackage has no single-file Linux format
  that runs on every distribution, so the lane builds the jpackage application
  image and `tools/packaging/appimage.sh` wraps it: an AppDir with the
  application, icon, desktop entry and `AppRun`, assembled with the pinned
  `appimagetool`.

A distribution can only be built on its own operating system — jpackage does not
cross-compile — so each runner builds its own artefacts. On Windows and macOS:

```sh
./gradlew :app:packageDistributionForCurrentOS -Plekto.android=false
```

jpackage writes the MSI and EXE under
`app/build/compose/binaries/main/{msi,exe}` and the DMG under `dmg/`. On Linux:

```sh
./gradlew :app:createDistributable -Plekto.android=false
tools/packaging/appimage.sh app/build/compose/binaries/main/app/Lekto \
  app/src/desktopMain/resources/app-icon/app-icon.png dist/lekto-<version>-linux-x64.AppImage
```

The Android variant is switched off so the lane needs no Android SDK and is the
same on every runner. The release lane (`.github/workflows/release.yml`) runs
these on Linux, Windows, Apple Silicon macOS and Intel macOS, uploads five desktop
files plus the signed Android APK, and attaches them to the release when the
commit carries a `v*` tag. The release body is the changelog link: a GitHub
compare between the previous `v*` tag and this one. A tag with a pre-release
suffix (`v1.0.0-preview`) publishes a pre-release that never becomes the
`/releases/latest` download; a manual run builds the installers without
publishing. The Windows installers need WiX, which the runner carries; the Linux
lane downloads `appimagetool` at the pinned version and checks its digest.

The application version lives in `gradle.properties` (`lekto.version`), read by
Android's `versionName` and the installers' `packageVersion`, so one release's
APK and installers cannot claim different versions. Its first number is at least
1: jpackage's macOS bundler rejects an `app-version` that starts at zero. The
packaging names its identity explicitly: bundle id `app.lekto` and dock name
`Lekto` on macOS, and a stable `upgradeUuid` on Windows so an upgrade replaces the
previous install instead of sitting beside it. The runtime image carries the
modules `:app:suggestRuntimeModules` reports — `java.sql` for sqlite-jdbc,
`java.net.http` for the desktop WebDAV transport and the AnkiConnect driver,
`jdk.unsupported` for JNA — plus
`jdk.accessibility`, which makes the Java Access Bridge reachable on Windows.

On Linux, AWT assumes a **reparenting** X11 window manager and otherwise keeps
the window at the size it first requested, so a tiling or scrolling compositor
(Umbriel, Niri, Sway, Hyprland) would tile a window whose client still paints
only an 800 × 600 corner. The JDK only recognises a short hard-coded list of
non-reparenting managers (JDK-8058197), so the desktop client sets the documented
`_JAVA_AWT_WM_NONREPARENTING` environment variable itself, through JNA, before
anything loads AWT (`app.lekto.treatWindowManagerAsNonReparenting`). Reparenting
managers keep their decorations; the hint is harmless there.

The desktop's accessibility is limited by Compose Desktop, not by a Lekto
setting: macOS is fully supported, Windows works through the Java Access Bridge
(off by default; the user enables it with `jabswitch /enable`), and Linux is
unsupported. ADR-0007 records the limitation; the end-user guide states it where
a downloader meets it ([`guide/desktop.md`](../guide/desktop.md) and the download
section of the home page).

## Icon pipeline

`tools/icons/fetch.sh` regenerates the icon set committed under
`app/src/commonMain/kotlin/app/lekto/ui/icons/`. It fetches the fourteen SVGs at
the pinned Lucide tag, runs the pinned Valkyrie CLI with its zip digest checked,
and writes the `ImageVector` Kotlin. Nothing is generated at build time and the
app declares no icon dependency: the output is committed, and `LektoIconsTest`
pins its geometry in `./gradlew check`. The licences are in
`THIRD-PARTY-NOTICES.md`; the design rule is [`design.md`](design.md) §5, and the
reasoning is [`research/icones-compose.md`](research/icones-compose.md).

`tools/icons/mark.sh` regenerates the launcher mark from the SVGs in
`tools/icons/mark/`, which are its only source of truth: `mark.svg` is the
letter, with its paper rim and the four Mastery level colours; `letter.svg` is
the same letter in one ink for Android 13's monochrome layer. It converts them
into the adaptive icon's two layers under `app/src/androidMain/res/` — the launch
screen reuses the foreground, because the rim carries the mark onto the Dark
paper and the system masks the same third of both — writes
`guide/public/favicon.svg`, and renders the desktop rasters into
`app/src/desktopMain/resources/app-icon/`: a PNG for the Linux package and the
window icon, a multi-resolution ICO for Windows and an ICNS for macOS. The
conversion is `tools/icons/mark/Convert.java`, a single-file JDK program; the
renderer is `app.lekto.tools.RenderAppIcon`, run by
`./gradlew :app:renderAppIcon`, which draws with the Skia already on the desktop
classpath.

The pipeline adds no dependency, and every output is committed:
`LauncherIconTest` pins the manifest-and-resource wiring, `AppIconTest`'s golden
pins the geometry, and a raster is regenerated by hand rather than compared in CI.
The desktop distribution's `nativeDistributions` consumes the three rasters: the
Linux AppImage and window icon use the PNG, Windows the ICO and macOS the ICNS.
