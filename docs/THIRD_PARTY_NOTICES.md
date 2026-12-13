# Third-party components

## PRoot (Android arm64-v8a component)

- Upstream: [termux/proot](https://github.com/termux/proot)
- Version: `v5.1.107.105`, pinned commit `313522956f1b189a231ae26e06b345c323eb8f44`
- License: GNU General Public License, version 2 or (at the licensee's option) any later version.
- ProTask builds PRoot as a separate executable component; it is not statically or dynamically linked into the Android application code.

## Eclipse JGit (offline Git status, diff, and commit)

- Upstream: [eclipse-jgit/jgit](https://github.com/eclipse-jgit/jgit)
- Version: `6.10.0.202406032230-r`
- License: Eclipse Distribution License 1.0 (BSD-style); the required license and upstream notice are included in `assets/third-party/JGIT-EDL-1.0.txt` and `assets/third-party/JGIT-NOTICE.md`.

## Talloc (statically linked into PRoot)

- Upstream: [Samba talloc](https://www.samba.org/ftp/talloc/)
- Version: `2.5.0`, pinned source archive SHA-256 `912afa237510ae542a7733998eb18a12bcda35ab6729c8e2ddb43e8d0ebab007`
- License: GNU Lesser General Public License, version 3 or (at the licensee's option) any later version.

Every APK release that contains these components includes `proot-component-source.tar.gz`, containing the exact upstream source trees, license texts, and the build script used for that release. The app package also includes the PRoot and Talloc license texts under `assets/third-party/`. If either source or notice artifact is missing, do not distribute the APK.

PRoot is not a virtual machine or a strong security boundary. Commands still run under the Android application's UID and permissions.
