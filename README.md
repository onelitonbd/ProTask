# ProTask Android

ProTask is an Android-first coding-agent prototype inspired by the attached Antigravity screenshots: a dark project launcher, compact project/conversation list, bottom prompt composer, and a task inspector for files, artifacts, terminals, and background work.

## Current prototype scope

- Native Android app using **Kotlin + Jetpack Compose**.
- Projects and workspace metadata persist locally; projects use Android's Storage Access Framework with a retained folder grant.
- A bounded workspace bridge supports workspace-relative file listing and UTF-8 reads/writes; path traversal is rejected.
- Ubuntu/PRoot is optional and user-installed on supported ARM64 devices. Its resettable root filesystem is separate from the selected SAF project folder; the app does not mount the workspace into Ubuntu or expose arbitrary shell execution.
- OpenAI-compatible BYOK settings are encrypted with an Android Keystore key. Model discovery, connection tests, streamed chat responses, cancellation, and sanitized errors run directly between the app and the provider.
- The bounded workspace agent can list/read/search selected project files and propose one file replacement at a time. Every write needs explicit approval, is conflict-checked, and can be undone while the reviewed content remains unchanged.
- Conversations and project instructions persist locally. The file browser/editor uses conflict-aware writes; offline Git status, diff and commit run through a size-limited private mirror. Portable backups include project files (within strict limits), metadata, instructions and history; they exclude provider secrets, `.git` internals and generated dependency/build folders and never overwrite existing files on restore.
- Stable package ID: `com.onelitonbd.protask`. Keep it unchanged after users install the first build.

## Build locally

Install JDK 17 and Android SDK (API 35). The APK can be built without the optional native sandbox; to include PRoot locally, install NDK `27.2.12479018` and run the source build first:

```bash
ANDROID_NDK_HOME="$ANDROID_HOME/ndk/27.2.12479018" scripts/build-proot-arm64.sh
./gradlew :app:assembleDebug
```

## Versioned prototype APKs

Every push to a branch and every manual workflow run invokes `.github/workflows/android-apk.yml`. It builds the arm64 PRoot component from pinned upstream sources, runs Gradle lint/unit tests, verifies the APK, and uploads a version-named Actions artifact. A versioned GitHub **prerelease** is published only when all stable-signing secrets are configured, and includes the matching PRoot source bundle. Without those secrets, CI produces only a clearly labelled runner-debug-signed test artifact; it is not published as a release because its signing identity cannot guarantee updates.

The app ID remains `com.onelitonbd.protask`. Stable updates require a persistent signing key; the repository contains no private key. See [`docs/RELEASE_SIGNING.md`](docs/RELEASE_SIGNING.md) for the secure GitHub-secret setup. Never commit or send the keystore or its passwords in chat.

For a stable release, download the APK from the GitHub **Releases** page (prerelease). Debug-signed test builds, when signing secrets are absent, are available only from the completed workflow's **Artifacts** section and may not update any installed build. On Android, allow installation from the source you downloaded it from. Device/runtime acceptance tests remain scheduled after implementation, as requested.

## Project plan

See [`docs/PROJECT_PLAN.md`](docs/PROJECT_PLAN.md) for the phased roadmap, Ubuntu/PRoot architecture, persistence model, security boundaries, and acceptance criteria.

## Project layout

```text
app/                         Kotlin Android app
.github/workflows/android-apk.yml   Versioned prototype APK CI
```
