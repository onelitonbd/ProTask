# ProTask Android

ProTask is an Android-first coding-agent prototype inspired by the attached Antigravity screenshots: a dark project launcher, compact project/conversation list, bottom prompt composer, and a task inspector for files, artifacts, terminals, and background work.

## Current prototype scope

- Native Android app using **Kotlin + Jetpack Compose**.
- Projects and workspace metadata persist locally; projects use Android's Storage Access Framework with a retained folder grant.
- A bounded workspace bridge supports workspace-relative file listing and UTF-8 reads/writes; path traversal is rejected.
- The Ubuntu/PRoot Local Sandbox flow is under active development. Ubuntu is not bundled in the APK and installs only after the user requests it on a supported ARM64 device.
- The provider form does **not** persist API keys or send model requests yet. Arbitrary shell execution, workspace mirroring into Ubuntu, approval-gated agent edits, and persistent conversations remain later milestones.
- Stable package ID: `com.onelitonbd.protask`. Keep it unchanged after users install the first build.

## Build locally

Install JDK 17 and Android SDK (API 35). The APK can be built without the optional native sandbox; to include PRoot locally, install NDK `27.2.12479018` and run the source build first:

```bash
ANDROID_NDK_HOME="$ANDROID_HOME/ndk/27.2.12479018" scripts/build-proot-arm64.sh
./gradlew :app:assembleDebug
```

## Versioned prototype APKs

Every push to a branch and every manual workflow run invokes `.github/workflows/android-apk.yml`. It builds the arm64 PRoot component from pinned upstream sources, builds and tests the debug app, increments `versionCode` on every run, verifies the APK, uploads a version-named Actions artifact, and publishes a versioned GitHub **prerelease** with the corresponding GPL source bundle. No provider API keys or signing secrets are required for this prototype build.

The app keeps the final package ID, `com.onelitonbd.protask`. For this initial prototype, GitHub Actions uses its runner-generated Android debug signing key. That makes the APK installable for testing, but the key may change between runners. Android requires the same signing key for in-place updates, so later builds may require uninstall/reinstall unless we switch to a persistent release key. A stable production/update channel will need a privately stored signing key; do not commit one to the repository.

Download the APK from the GitHub **Releases** page (prerelease) or from the completed workflow's **Artifacts** section. On Android, allow installation from the source you downloaded it from. Check the signing note above before expecting a later build to update it in place.

## Project plan

See [`docs/PROJECT_PLAN.md`](docs/PROJECT_PLAN.md) for the phased roadmap, Ubuntu/PRoot architecture, persistence model, security boundaries, and acceptance criteria.

## Project layout

```text
app/                         Kotlin Android app
.github/workflows/android-apk.yml   Versioned prototype APK CI
```
