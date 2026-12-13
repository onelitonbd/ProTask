# ProTask Android

ProTask is an Android-first coding-agent prototype inspired by the attached Antigravity screenshots: a dark project launcher, compact project/conversation list, bottom prompt composer, and a task inspector for files, artifacts, terminals, and background work.

## Prototype 0.1 scope

- Native Android app using **Kotlin + Jetpack Compose**.
- Projects home, sample project/conversation rows, project creation and Quick Start sheets.
- Chat workspace shell, task-inspector sheet, settings, model picker, and custom provider form.
- UI-only prototype: the provider form does **not** persist API keys or send model requests yet. Project folders, file picking, agent execution, terminal, diffs, and model/tool permissions are planned for later iterations.
- Stable package ID: `com.onelitonbd.protask`. Keep it unchanged after users install the first build.

## Build locally

Install JDK 17 and Android SDK (API 35), then run:

```bash
./gradlew :app:assembleDebug
```

## Versioned prototype APKs

Every push to a branch and every manual workflow run invokes `.github/workflows/android-apk.yml`. It builds and tests the debug prototype, increments `versionCode` on every run, verifies the APK, uploads a version-named Actions artifact, and publishes a versioned GitHub **prerelease**. No API keys or signing secrets are required for this prototype build.

The app keeps the final package ID, `com.onelitonbd.protask`. For this initial prototype, GitHub Actions uses its runner-generated Android debug signing key. That makes the APK installable for testing, but the key may change between runners. Android requires the same signing key for in-place updates, so later builds may require uninstall/reinstall unless we switch to a persistent release key. A stable production/update channel will need a privately stored signing key; do not commit one to the repository.

Download the APK from the GitHub **Releases** page (prerelease) or from the completed workflow's **Artifacts** section. On Android, allow installation from the source you downloaded it from. Check the signing note above before expecting a later build to update it in place.

## Project plan

See [`docs/PROJECT_PLAN.md`](docs/PROJECT_PLAN.md) for the phased roadmap, Ubuntu/PRoot architecture, persistence model, security boundaries, and acceptance criteria.

## Project layout

```text
app/                         Kotlin Android app
.github/workflows/android-apk.yml   Versioned prototype APK CI
```
