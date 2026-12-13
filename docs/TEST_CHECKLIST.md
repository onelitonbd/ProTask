# ProTask post-implementation test checklist

This prototype has not yet received a full Android-device acceptance pass. Work through the checks on a supported ARM64 Android device and report the failing step plus device/API level. Use a disposable test workspace and non-production provider key.

## M2 — Ubuntu PRoot sandbox

1. Install the APK on a clean supported arm64-v8a device. Confirm the Settings → Local Sandbox page discloses the approximate download/rootfs storage requirement and PRoot's lack of VM/root isolation.
2. Confirm Ubuntu is absent before user action, then tap **Install Ubuntu**. Verify visible download/extraction progress and that Settings can be left/reopened without losing the worker state.
3. While downloading, test Cancel; retry installation. Test low-storage behavior using a device with less than the stated reserve and ensure no partial rootfs is reported as installed.
4. After install, force-stop/reopen ProTask and confirm Ubuntu remains installed. Run **Run harmless shell test**; expected output includes `PROTASK_UBUNTU_OK` and UID `0` inside PRoot.
5. Create a project in a user-selected folder; reset Ubuntu. Verify project files are unchanged and the Ubuntu usage returns to zero. Reinstall afterward if desired.
6. If possible, interrupt network during download and during extraction, kill the app, and resume. Confirm a failure is retryable and no stale staging tree is exposed.

## M3 — BYOK provider

1. Configure an OpenAI-compatible HTTPS endpoint, test connection, discover models, choose one, and save.
2. Send a short request and confirm streamed deltas, Stop response, timeout, bad-key, offline, and invalid-URL errors.
3. Check that secrets do not appear in workspace files, conversation backup JSON, provider errors, or Ubuntu environment.
4. Remove the provider and confirm its stored credentials no longer load.

## M4 — Bounded agent and approvals

1. In a disposable workspace, ask the sparkle-button agent to list, read, and search files. Verify it sees only the selected SAF tree and responses respect bounds.
2. Ask it to replace a small file. Verify the before/after card appears and the source remains unchanged until **Approve edit**.
3. Deny a proposal and confirm no change. Approve a proposal and verify it; tap Undo and verify the original is restored.
4. Change the file externally between proposal and approval/undo; confirm conflict checks refuse to overwrite newer content.
5. Try prompts containing `../`, absolute paths, backslashes, and symlink-like paths. Confirm no outside file is read or changed. Confirm arbitrary shell/terminal execution is not exposed.

## M5 — project workflow

1. Create multiple projects and conversations; close/reopen ProTask and confirm titles, messages, tool output, and project instructions persist.
2. Browse/edit a text file; edit it externally before saving and confirm the editor reports a conflict rather than overwriting.
3. On a disposable Git repository, inspect status/diff, commit a change offline, then verify `git status`/`git log` using a trusted Git client. Repeat with a folder that is not a Git repository and verify initialization is explicit.
4. Export a backup, inspect that it contains project source/history but no API key or `.git` internals, then restore into a test folder. Existing files must be skipped, never overwritten.
5. Verify backup limits fail with a clear message and do not alter existing files.

## M6 — update signing

1. First configure the four secrets described in `RELEASE_SIGNING.md` and retain a protected offline keystore backup.
2. Download two consecutive release-signed APKs, install the first and update with the second. Verify the update installs in place and preserves a test project and conversation history.
3. Verify the reported version code increases. Do not use debug-signed fallback builds to judge update compatibility.

## Report back

Include the run/build version, Android version, device architecture, exact step, visible error text, and whether existing project files were preserved. Do not include API keys, keystore files, or signing passwords in a report.
