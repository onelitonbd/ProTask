# ProTask — Android Coding Agent Project Plan

**Status:** Prototype 0.1 and persistent-workspace Milestone 1 are complete. Milestone 2 (optional ARM64 Ubuntu/PRoot sandbox) is in progress; later milestones remain sequenced behind its tests.

## 1. Product goal

Build **ProTask**, an Android-first coding agent that lets a user select a project, choose their own model/provider, and delegate bounded coding work from a native Kotlin app. The app should remain small to install, keep project work recoverable, and make tool activity and file changes reviewable.

The attached Antigravity screenshots are the visual reference. Agora's local sandbox is the runtime reference: an Android UI with an optional, locally installed Linux userland, rather than a remote-only coding service.

## 2. Decisions to carry forward

1. **Native Android host:** Kotlin + Jetpack Compose. The application and settings stay Android-native.
2. **Ubuntu on demand:** Ubuntu is the first Linux distribution to support. Its root filesystem is downloaded only when the user installs the local sandbox; it is not bundled in the base APK. Alpine/Debian can be considered after Ubuntu works.
3. **PRoot, not root:** run an ARM64 Linux userland with PRoot. It does not need Android root, but it is not a VM or a strong security boundary: Linux commands still run with the Android app's granted permissions. Never describe it as a secure hostile-code container.
4. **Separate user work from Linux system files:** each distro has its own resettable root filesystem; the user's workspace and ProTask history are separate. Changing or resetting Ubuntu must not remove project files.
5. **Persistent user-owned workspace:** use Android's folder picker to connect a folder the user owns, then maintain a controlled bridge between it and the PRoot-visible workspace. Resolve the SAF-to-POSIX-path/mirroring design with a technical spike before implementing shell tools.
6. **Bring your own provider:** support user-configured API keys, Base URL, protocol, and model. Provider credentials must never be copied into the Ubuntu rootfs, shell environment, project files, or agent-visible logs.
7. **Review before mutation:** the agent can inspect and propose changes first. File writes, shell commands, network use, and Git pushes must have explicit permission policies and visible activity.
8. **Learn from Agora; do not copy its implementation:** use public behavior and architectural ideas as references. Do not copy GPL-licensed source into ProTask unless the project explicitly chooses to comply with that license.

## 3. Target architecture

```text
Jetpack Compose UI
  ├── Projects / conversations / prompt composer
  ├── Provider settings (BYOK)
  ├── Local Sandbox settings (install, usage, reset)
  └── Review panel (plan, tool activity, diff, terminal)
          │
          ▼
App services / repositories
  ├── Room: conversations, messages, task events
  ├── Android Keystore + encrypted settings: provider credentials
  ├── WorkspaceRepository: selected SAF tree and project metadata
  └── AgentRuntime: model loop, permission gate, bounded tools
          │
          ├── WorkspaceBridge: safe project files ↔ user-selected storage
          └── SandboxManager interface
                └── PRootSandbox (Ubuntu first)
                      ├── per-distro rootfs + installed packages
                      └── separate shared project/home directory
```

Keep the UI, agent loop, workspace policy, and sandbox implementation behind separate interfaces. That makes it possible to test the agent's file policy without launching Ubuntu and to add another sandbox backend later without rewriting screens.

### Data ownership and recovery

- **Ubuntu rootfs and packages:** app-managed storage; can be reinstalled/reset independently. Do not store the only copy of project files here.
- **Projects:** user-selected workspace outside the distro rootfs. Prefer direct access through a verified shared-storage path; otherwise implement an explicit, crash-safe mirror/sync bridge from SAF. Never silently overwrite a newer copy.
- **Conversations and task history:** Room for fast local access, plus a portable, versioned export/backup in a user-selected location. Never put provider secrets in the export.
- **API credentials:** Android Keystore-backed encrypted storage only. A reinstall may require the user to re-enter credentials; recovery of a workspace must not restore API keys.
- **Uninstall/clear-data behavior:** app-private state and the local Ubuntu install can be removed by Android when the app is uninstalled or its data is cleared. User-owned workspace files outside the app folder should remain; after reinstall the user may need to grant the folder again and import/restore app history.

## 4. Roadmap and acceptance criteria

### Milestone 0 — UI prototype 0.1 (complete)

- Dark project list, chat shell, composer, settings, provider form, folder-picker preview, and task/review/terminal panels.
- GitHub Actions builds, verifies, uploads, and publishes a versioned prototype APK without provider secrets.
- **Not implemented:** real folder access, model requests, local Ubuntu, shell, or code-editing tools.

### Milestone 1 — Persistent workspace foundation (complete)

- Replace the mock folder picker with Android's Storage Access Framework folder picker.
- Save the selected tree grant and project metadata; restore the project list after process restart and app update.
- Build `WorkspaceRepository` and `WorkspaceBridge` interfaces, with file/path tests for traversal, invalid paths, and write boundaries.
- Define atomic-save, conflict, and interrupted-sync behavior before exposing project writes.

**Done when:** a user can select a folder, create/reopen a project, and verify project files remain after closing/reopening ProTask; tests prove a workspace-relative operation cannot escape the selected workspace. No shell execution yet.

### Milestone 2 — Optional local Ubuntu sandbox (in progress)

- Add `SandboxManager` interface and a PRoot implementation for supported ARM64 Android devices.
- Build PRoot/Talloc from pinned upstream sources in CI; distribute their corresponding source and license notices with every APK that contains the GPL component.
- Keep the Ubuntu rootfs download checksum-pinned and install-on-demand. Do not bundle the rootfs in the APK.
- Keep the SAF workspace outside the resettable distro. Do not expose it to Ubuntu until the M4 mirror/sync conflict contract is implemented and tested.
- Add Settings → Local Sandbox: choose Ubuntu, show download/storage progress, install/retry, show usage, and reset Ubuntu.
- Download/extract the Ubuntu rootfs only after user action. Keep rootfs/packages distinct from the persistent workspace; share the same project directory when switching/resetting environments.
- Add lifecycle handling for cancellation, low storage, process death, app backgrounding, and failed extraction. Do not claim Android root or VM-level isolation.

**Done when:** Ubuntu installs on demand, runs a harmless fixed smoke-test command, survives app updates/restarts, and resetting the distro leaves the user's project files intact. The install size and PRoot limitations are visible in the UI. The SAF workspace stays outside the rootfs and is not bind-mounted into Ubuntu until M4's crash-safe mirror/conflict tests pass.

### Milestone 3 — BYOK provider connectivity

- Implement provider records for protocol, Base URL, key, and model ID; add connection test and model discovery where supported.
- Store credentials encrypted with Android Keystore; redact secrets from logs, crash reports, exports, and shell/tool output.
- Add streaming responses, cancellation, timeout, and clear provider errors. Do not require a ProTask-hosted model subscription.

**Done when:** a user can configure a compatible endpoint, verify it, select a model, and see streamed output without sending credentials to ProTask servers.

### Milestone 4 — Bounded agent tools and approvals

- Start with read-only tools: list files, read file, search within workspace.
- Add plan → approve → write flow, patch/diff review, and undo/checkpoint.
- Add sandbox command execution only after Ubuntu, workspace mapping, permission UI, and output limits pass tests. Require per-command or policy-based approval; make network-enabled commands explicit.
- Display tool-call timeline, changed-file count, output/artifacts, and stop/cancel control.

**Done when:** tests confirm tools cannot read/write outside the workspace via `..`, absolute paths, malformed URIs, or symlink-like provider entries; denied actions make no changes; accepted edits are reviewable and reversible.

### Milestone 5 — Project workflow

- Persist conversations and project instructions; add file browser/editor, Git status/diff, and basic commit flow.
- Add background tasks only with visible state, cancellation, and recovery after process death.
- Add portable workspace/history backup and restore; exclude API keys by default.

**Done when:** user can reopen a project, inspect an agent patch, restore a backup, and confirm Ubuntu reset does not affect their files or conversations export.

### Milestone 6 — Stable release and updates

- Decide distribution targets (GitHub/F-Droid/Google Play) and which flavors may include PRoot/native binaries. Verify each store's current policies before release.
- Establish one persistent app-signing key and protect it in GitHub Actions secrets; never commit it. Keep `applicationId` stable and monotonically increase `versionCode`.
- Add release notes, checksums, backup/restore guidance, tested device matrix, and migration tests.

**Done when:** a signed update installs over the previous release without uninstalling and preserves the user's workspace/history. The current prototype uses a runner-generated debug key, so it is not yet the stable update channel.

## 5. Security and resource guardrails

- PRoot is a Linux userland, not a security boundary against hostile code. The Android app sandbox still applies, but PRoot does not create a separate kernel/VM.
- Never mount the whole device or Android app data into Ubuntu by default. Expose only the chosen workspace and explicitly enabled shared storage.
- Bound file size, command duration, output size, background work, and concurrent tasks. Show storage before/after Linux installation and allow the user to reset the rootfs without deleting workspace files.
- Keep network access and destructive shell commands behind explicit controls; do not promise network isolation that PRoot does not provide.
- Do not store the only copy of user code, chats, or provider credentials in a disposable rootfs.

## 6. Current task

Implement and validate **Milestone 2**: optional ARM64 Ubuntu installation via a separately built PRoot component, safe staging/extraction, storage/progress/retry/reset controls, and a fixed smoke test. Do not expose arbitrary shell commands or mount the SAF workspace until the later approval-gated tools and crash-safe workspace mirror are ready. The next milestone after M2 is encrypted BYOK provider connectivity (M3).
