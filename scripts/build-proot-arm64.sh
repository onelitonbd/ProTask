#!/usr/bin/env bash
# Reproducibly build the standalone PRoot/Talloc component for arm64-v8a.
# Sources are fetched at pinned versions and are included in the release source archive.
set -eEuo pipefail
trap 'status=$?; echo "::error title=PRoot build stopped::line ${LINENO}: ${BASH_COMMAND} (exit ${status})"' ERR

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK_DIR="${RUNNER_TEMP:-$ROOT_DIR/build}/proot-component"
NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_HOME:-}/ndk/27.2.12479018}"
if [[ ! -d "$NDK_HOME" ]]; then
  echo "Android NDK r27d not found at $NDK_HOME" >&2
  exit 1
fi

PROOT_TAG="v5.1.107.105"
PROOT_COMMIT="313522956f1b189a231ae26e06b345c323eb8f44"
TALLOC_VERSION="2.5.0"
TALLOC_SHA256="912afa237510ae542a7733998eb18a12bcda35ab6729c8e2ddb43e8d0ebab007"
TOOLCHAIN="$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
CC="$TOOLCHAIN/aarch64-linux-android26-clang"
AR="$TOOLCHAIN/llvm-ar"
STRIP="$TOOLCHAIN/llvm-strip"
mkdir -p "$WORK_DIR/src" "$WORK_DIR/out"
rm -rf "$WORK_DIR/src/proot" "$WORK_DIR/src/talloc" "$WORK_DIR/out"/*

curl --fail --location --retry 3 "https://codeload.github.com/termux/proot/tar.gz/$PROOT_COMMIT" \
  | tar -xz --strip-components=1 -C "$WORK_DIR/src" --one-top-level=proot
curl --fail --location --retry 3 "https://www.samba.org/ftp/talloc/talloc-${TALLOC_VERSION}.tar.gz" \
  -o "$WORK_DIR/talloc.tar.gz"
printf '%s  %s\n' "$TALLOC_SHA256" "$WORK_DIR/talloc.tar.gz" | sha256sum --check --status
mkdir -p "$WORK_DIR/src/talloc"
tar -xzf "$WORK_DIR/talloc.tar.gz" --strip-components=1 -C "$WORK_DIR/src/talloc"

# Build talloc with its documented cross answers and archive the exact object
# Waf compiled for the shared library. Static linking keeps Android paths out of Ubuntu.
TALLOC_DIR="$WORK_DIR/src/talloc"
cat > "$TALLOC_DIR/cross-answers.txt" <<'ANSWERS'
Checking uname sysname type: "Linux"
Checking uname machine type: "dontcare"
Checking uname release type: "dontcare"
Checking uname version type: "dontcare"
Checking simple C program: OK
building library support: OK
Checking for large file support: OK
Checking for -D_FILE_OFFSET_BITS=64: OK
Checking for WORDS_BIGENDIAN: OK
Checking for C99 vsnprintf: OK
Checking for HAVE_SECURE_MKSTEMP: OK
rpath library support: OK
-Wl,--version-script support: FAIL
Checking correct behavior of strtoll: OK
Checking correct behavior of strptime: OK
Checking for HAVE_IFACE_GETIFADDRS: OK
Checking for HAVE_IFACE_IFCONF: OK
Checking for HAVE_IFACE_IFREQ: OK
Checking getconf LFS_CFLAGS: OK
Checking for large file support without additional flags: OK
Checking for working strptime: OK
Checking for HAVE_SHARED_MMAP: OK
Checking for HAVE_MREMAP: OK
Checking for HAVE_INCOHERENT_MMAP: OK
Checking getconf large file support flags work: OK
ANSWERS
(
  cd "$TALLOC_DIR"
  CC="$CC" AR="$AR" ./configure --prefix="$WORK_DIR/out/talloc" \
    --disable-rpath --disable-python --cross-compile --cross-answers=cross-answers.txt
  make -j2
)
TALLOC_BUILD="$TALLOC_DIR/bin/default"
TALLOC_OBJECT=$(python3 - "$TALLOC_BUILD/compile_commands.json" "$TALLOC_DIR/talloc.c" <<'PY'
import json, pathlib, shlex, sys
compile_db = pathlib.Path(sys.argv[1])
source_name = pathlib.Path(sys.argv[2]).name
for entry in json.loads(compile_db.read_text()):
    if pathlib.Path(entry["file"]).name != source_name:
        continue
    directory = pathlib.Path(entry["directory"])
    args = entry.get("arguments") or shlex.split(entry.get("command", ""))
    output = entry.get("output")
    if not output and "-o" in args:
        output = args[args.index("-o") + 1]
    if not output:
        continue
    output_path = pathlib.Path(output)
    if not output_path.is_absolute():
        output_path = pathlib.Path(entry["directory"]) / output_path
    print(output_path)
    break
else:
    raise SystemExit("Waf compile database has no object for talloc.c")
PY
)
test -s "$TALLOC_OBJECT"
"$AR" rcs "$WORK_DIR/out/talloc/libtalloc.a" "$TALLOC_OBJECT"
mkdir -p "$WORK_DIR/out/talloc/include"
cp "$TALLOC_DIR"/talloc.h "$WORK_DIR/out/talloc/include/"

PROOT_DIR="$WORK_DIR/src/proot/src"
(
  cd "$PROOT_DIR"
  export CC STRIP
  export CPPFLAGS="-I$WORK_DIR/out/talloc/include -I$TALLOC_BUILD -D_FILE_OFFSET_BITS=64 -D_GNU_SOURCE"
  export LDFLAGS="-L$WORK_DIR/out/talloc -Wl,-z,noexecstack"
  # The upstream checks try to execute target binaries during cross-compilation;
  # omit those optional host probes. Runtime smoke tests exercise the built target.
  make -j2 CC="$CC" STRIP="$STRIP" CROSS_COMPILE="aarch64-linux-android26-" \
    CHECK_FEATURES= PROOT_UNBUNDLE_LOADER="/protask-runtime" GIT=/bin/true proot
)

ABI_OUT="$ROOT_DIR/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$ABI_OUT"
"$STRIP" --strip-all "$PROOT_DIR/proot" -o "$ABI_OUT/libproot_exec.so"
cp "$PROOT_DIR/loader/loader" "$ABI_OUT/libproot_loader.so"
test -s "$ABI_OUT/libproot_exec.so"
test -s "$ABI_OUT/libproot_loader.so"
"$TOOLCHAIN/llvm-readelf" -h "$ABI_OUT/libproot_exec.so" | grep -q 'AArch64'

# Make the exact corresponding sources and licenses available alongside every APK.
SOURCE_DIR="$WORK_DIR/proot-component-source"
rm -rf "$SOURCE_DIR"
mkdir -p "$SOURCE_DIR"
cp -a "$WORK_DIR/src/proot" "$SOURCE_DIR/proot"
cp -a "$WORK_DIR/src/talloc" "$SOURCE_DIR/talloc"
cp "$ROOT_DIR/scripts/build-proot-arm64.sh" "$SOURCE_DIR/"
cat > "$SOURCE_DIR/BUILD-VERSIONS.txt" <<VERSIONS
PRoot: $PROOT_TAG ($PROOT_COMMIT), GPL-2.0-or-later
Talloc: $TALLOC_VERSION (SHA-256 $TALLOC_SHA256), GPL-3.0-or-later
Target: Android arm64-v8a, min API 26
The PRoot binary is built from these sources and the build script in this archive.
VERSIONS
mkdir -p "$ROOT_DIR/build"
tar -czf "$ROOT_DIR/build/proot-component-source.tar.gz" -C "$WORK_DIR" proot-component-source
mkdir -p "$ROOT_DIR/app/src/main/assets/third-party"
cp "$WORK_DIR/src/proot/COPYING" "$ROOT_DIR/app/src/main/assets/third-party/PRoot-COPYING"
cp "$WORK_DIR/src/talloc/COPYING" "$ROOT_DIR/app/src/main/assets/third-party/TALLOC-COPYING"
echo "Built PRoot arm64 component and corresponding source archive."
