# ProTask — Android Coding Agent Project Plan

**Status:** Milestones 0–6 are implemented in the current branch. GitHub Actions has built and tested the M2 baseline; integrated/device acceptance and provider/Git runtime checks remain intentionally deferred until the user tests the finished prototype. Stable update signing is supported by CI, but the owner must configure protected Android keystore secrets. Unstable runner-debug-signed builds are now artifact-only and are not published as GitHub releases.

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
  ├── Atomic local history store: conversations, messages, task events, project instructions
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

### Milestone 2 — Optional local Ubuntu sandbox (implemented; device acceptance deferred)

- Add `SandboxManager` interface and a PRoot implementation for supported ARM64 Android devices.
- Build PRoot/Talloc from pinned upstream sources in CI; distribute their corresponding source and license notices with every APK that contains the GPL component.
- Keep the Ubuntu rootfs download checksum-pinned and install-on-demand. Do not bundle the rootfs in the APK.
- Keep the SAF workspace outside the resettable distro. Do not expose it to Ubuntu until the M4 mirror/sync conflict contract is implemented and tested.
- Add Settings → Local Sandbox: choose Ubuntu, show download/storage progress, install/retry, show usage, and reset Ubuntu.
- Download/extract the Ubuntu rootfs only after user action. Keep rootfs/packages distinct from the persistent workspace; share the same project directory when switching/resetting environments.
- Add lifecycle handling for cancellation, low storage, process death, app backgrounding, and failed extraction. Do not claim Android root or VM-level isolation.

**Done when:** Ubuntu installs on demand, runs a harmless fixed smoke-test command, survives app updates/restarts, and resetting the distro leaves the user's project files intact. The install size and PRoot limitations are visible in the UI. The SAF workspace stays outside the rootfs and is not bind-mounted into Ubuntu until M4's crash-safe mirror/conflict tests pass.

### Milestone 3 — BYOK provider connectivity (implemented; runtime test deferred)

- Implement OpenAI Chat Completions-compatible provider settings for Base URL, key, and model ID, with `/models` discovery and a connection test.
- Encrypt the complete provider record with AES-GCM under an Android Keystore key. Keep secrets out of project/history backup and never pass them to Ubuntu or workspace tools.
- Require HTTPS, reject credential/query/fragment URL components, disable redirects to avoid forwarding authorization headers, use bounded prompts/responses and timeouts, and avoid displaying untrusted provider error bodies.
- Stream assistant text, support cancellation, and send requests directly from the device to the configured provider. ProTask does not host a model relay or subscription.

**Done when:** a user can configure a compatible endpoint, verify it, select a model, and see streamed output without sending credentials to ProTask servers.

### Milestone 4 — Bounded agent tools and approvals (implemented; abuse/runtime tests deferred)

- OpenAI-compatible tool calls can list files, read text files, and search a bounded portion of the selected SAF workspace (file, entry, result, byte, and path limits).
- The model can propose one full-file replacement at a time. The user sees a before/after review card and must approve; conditional writes reject stale edits. Approved edits have an app-private undo journal and are reversible only if the file still matches the applied version.
- Tool execution uses only the selected project tree. No arbitrary shell, terminal, Android storage, or Ubuntu access is exposed. Workspace mapping into Ubuntu is intentionally still withheld until the mirror/sync contract has been exercised on devices.
- Tool calls are capped per agent turn; output errors, stop/cancel, and provider timeouts are surfaced in the chat.

**Done when:** tests confirm tools cannot read/write outside the workspace via `..`, absolute paths, malformed URIs, or symlink-like provider entries; denied actions make no changes; accepted edits are reviewable and reversible.

### Milestone 5 — Project workflow (implemented; device and repository interoperability deferred)

- Persist conversations/tool history and project instructions in an app-private AtomicFile store; provider keys are in a separate Keystore-encrypted vault.
- Add a SAF file browser and bounded text editor with staged writes and optimistic conflict checks.
- Add offline Git status/diff and local commit through Eclipse JGit in a private mirror. Before synchronizing `.git` metadata, revalidate project and Git state; changes are size-bounded, transactionally staged, and synced without network access. Push/fetch and terminal commands remain disabled.
- Export/restore project source, metadata, conversations, and instructions through user-selected JSON backup. Backups are bounded (12 MB project file payload / 30 MB JSON), exclude `.git`, generated build/dependency directories, and provider secrets, and restore skips existing files rather than overwriting them.
- No background agent tasks are currently scheduled; foreground work can be stopped. Ubuntu install remains WorkManager-managed with visible progress and cancellation.

**Done when:** user can reopen a project, inspect an agent patch, restore a backup, and confirm Ubuntu reset does not affect their files or conversations export.

### Milestone 6 — Stable release and updates (CI path implemented; release key setup remains owner-controlled)

- GitHub prereleases remain the initial distribution target; store policy review is still required before Play/F-Droid distribution.
- CI supports a persistent release keystore from four repository secrets, creates a release-signed APK when configured, verifies its signature, and keeps a clearly labelled debug-signed test artifact fallback. GitHub prereleases are published only with the persistent key configured; debug-signed builds remain Actions artifacts. No key is committed or generated by the agent.
- Keep `applicationId` stable and monotonically increase `versionCode`; document key creation, backup, and secret setup in `docs/RELEASE_SIGNING.md`.
- Add release checksum and backup instructions; device matrix and migration tests are deliberately deferred to the user's later testing phase.

**Done when:** the owner configures and safely backs up one persistent key, then verifies the signed update installs over an earlier APK and preserves workspace/history. Until repository secrets are set, no GitHub prerelease is published; debug builds are available as test artifacts only. A persistent key cannot replace a different/lost key on an APK already installed on a device.

## 5. Security and resource guardrails

- PRoot is a Linux userland, not a security boundary against hostile code. The Android app sandbox still applies, but PRoot does not create a separate kernel/VM.
- Never mount the whole device or Android app data into Ubuntu by default. Expose only the chosen workspace and explicitly enabled shared storage.
- Bound file size, command duration, output size, background work, and concurrent tasks. Show storage before/after Linux installation and allow the user to reset the rootfs without deleting workspace files.
- Keep network access and destructive shell commands behind explicit controls; do not promise network isolation that PRoot does not provide.
- Do not store the only copy of user code, chats, or provider credentials in a disposable rootfs.

## 6. Current task

Implement the remaining roadmap sequentially through **Milestone 6**, then stop for the owner's integrated/device testing pass. Current code includes the optional Ubuntu PRoot sandbox, direct BYOK provider connectivity, approval-gated bounded workspace tools, persistent conversation/project workflow, offline Git/backup functions, and a configurable stable-signing release path. Device/runtime acceptance, provider interoperability, SAF/Git provider compatibility, and signing-key setup remain to be exercised by the user; do not claim they have passed.
