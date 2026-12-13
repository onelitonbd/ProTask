# Stable Android signing setup

The workflow publishes a GitHub prerelease only when all four repository secrets are present. Without them, it uploads a runner-debug-signed test APK only as a short-lived Actions artifact; it does not publish that unstable signing identity as a release.

## Create and protect a release key

Generate the key on a trusted machine and keep a secure, offline backup. Do not commit the keystore, its passwords, or a Base64 export.

```sh
keytool -genkeypair -v \
  -keystore protask-release.jks \
  -alias protask-release \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w 0 protask-release.jks > protask-release.jks.base64
```

Add these values in the repository's **Settings → Secrets and variables → Actions**. Paste the Base64 file content only into GitHub's secret field; do not send it in chat, email, an issue, or source control.

- `ANDROID_SIGNING_KEYSTORE_BASE64` — Base64 keystore contents.
- `ANDROID_SIGNING_KEYSTORE_PASSWORD` — keystore password.
- `ANDROID_SIGNING_KEY_ALIAS` — alias used above.
- `ANDROID_SIGNING_KEY_PASSWORD` — private-key password.

The workflow writes the temporary keystore under the runner's temporary directory with restrictive permissions, uses it only for the signed release build, verifies the APK signature, then the hosted runner is discarded. The app ID remains `com.onelitonbd.protask`; the workflow uses monotonically increasing version codes. Android accepts an in-place update only when the installed APK and update have the same signing certificate. If the key is lost, that update path cannot be recovered—keep multiple protected backups.

Until the repository secrets are configured, the workflow clearly labels the artifact as debug-signed and not a stable update channel. Do not publish it as a production release.
