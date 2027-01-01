#!/bin/bash
# Rebuild the strongSwan IKEv2 libraries used by Mundi.
# Uses the strongSwan 6.2.0 Android ndk-build (MONOLITHIC, static plugin
# constructors, OpenSSL libcrypto linked statically). Writes armeabi-v7a and
# arm64-v8a only.
#
# Required: ANDROID_NDK_ROOT
# Optional: STRONGSWAN_SRC (prepared 6.2.0 tree with src/frontends/android),
#           OPENSSL_SRC (OpenSSL 3.4.1 sources). Missing trees are downloaded
#           into WORKDIR (default /tmp/mundi-ikev2-natives).
set -euo pipefail
: "${ANDROID_NDK_ROOT:?set ANDROID_NDK_ROOT to an Android NDK with ndk-build}"
ROOT=$(cd "$(dirname "$0")/.." && pwd)
WORKDIR=${WORKDIR:-/tmp/mundi-ikev2-natives}
STRONGSWAN_VERSION=6.2.0
OPENSSL_VERSION=3.4.1
ABIS="armeabi-v7a arm64-v8a"
MIN_SDK=26
mkdir -p "$WORKDIR"

download() {
  local url=$1 dest=$2
  if [ ! -f "$dest" ]; then
    echo "Downloading $url"
    curl -fsSL "$url" -o "$dest"
  fi
}

if [ -z "${STRONGSWAN_SRC:-}" ]; then
  STRONGSWAN_SRC="$WORKDIR/strongswan-$STRONGSWAN_VERSION"
  if [ ! -f "$STRONGSWAN_SRC/src/libstrongswan/library.c" ]; then
    download "https://download.strongswan.org/strongswan-$STRONGSWAN_VERSION.tar.bz2" \
      "$WORKDIR/strongswan-$STRONGSWAN_VERSION.tar.bz2"
    tar -xf "$WORKDIR/strongswan-$STRONGSWAN_VERSION.tar.bz2" -C "$WORKDIR"
  fi
  # The release tarball omits the Android frontend; take it from the same tag.
  if [ ! -f "$STRONGSWAN_SRC/src/frontends/android/app/src/main/jni/Android.mk" ]; then
    if [ ! -d "$WORKDIR/strongswan-git/.git" ]; then
      git clone --depth 1 --branch "$STRONGSWAN_VERSION" \
        https://github.com/strongswan/strongswan.git "$WORKDIR/strongswan-git"
    fi
    mkdir -p "$STRONGSWAN_SRC/src"
    rm -rf "$STRONGSWAN_SRC/src/frontends"
    cp -a "$WORKDIR/strongswan-git/src/frontends" "$STRONGSWAN_SRC/src/"
  fi
fi

if [ -z "${OPENSSL_SRC:-}" ]; then
  OPENSSL_SRC="$WORKDIR/openssl-$OPENSSL_VERSION"
  if [ ! -f "$OPENSSL_SRC/Configure" ]; then
    download "https://www.openssl.org/source/openssl-$OPENSSL_VERSION.tar.gz" \
      "$WORKDIR/openssl-$OPENSSL_VERSION.tar.gz"
    tar -xf "$WORKDIR/openssl-$OPENSSL_VERSION.tar.gz" -C "$WORKDIR"
  fi
fi

JNI="$STRONGSWAN_SRC/src/frontends/android/app/src/main/jni"
test -f "$JNI/Android.mk"
test -f "$STRONGSWAN_SRC/src/libstrongswan/library.c"
test -x "$ANDROID_NDK_ROOT/ndk-build"

export ANDROID_NDK_ROOT OPENSSL_SRC
export NO_DOCKER=1 ABIS MIN_SDK
bash "$STRONGSWAN_SRC/src/frontends/android/openssl/build.sh"

# FastVPN uses EAP username/password. BYOD plugins are unused and left out.
if grep -q 'strongswan_USE_BYOD := true' "$JNI/Android.mk"; then
  sed -i 's/strongswan_USE_BYOD := true/strongswan_USE_BYOD :=/' "$JNI/Android.mk"
fi

# Official Android CFLAGS already set -DMONOLITHIC so plugins are linked into
# libstrongswan/libcharon. Android's dlsym(RTLD_DEFAULT) still misses symbols
# that live in libcharon unless they are registered by static constructors.
python3 - "$STRONGSWAN_SRC" "$JNI" <<'PY'
import pathlib, subprocess, sys
src = pathlib.Path(sys.argv[1])
jni = pathlib.Path(sys.argv[2])
android_mk = (jni / "Android.mk").read_text()
if "-DSTATIC_PLUGIN_CONSTRUCTORS" not in android_mk:
    android_mk = android_mk.replace(
        "\t-DMONOLITHIC \\\n",
        "\t-DMONOLITHIC \\\n\t-DSTATIC_PLUGIN_CONSTRUCTORS \\\n",
    )
    (jni / "Android.mk").write_text(android_mk)

s_plugins = "openssl nonce pkcs1 pem x509 xcbc kdf revocation".split()
c_plugins = "android-log socket-default eap-identity eap-mschapv2 eap-md5 eap-gtc eap-tls".split()
py = src / "src/libstrongswan/plugins/plugin_constructors.py"
for plugins, dest in (
    (s_plugins, src / "src/libstrongswan/plugin_constructors.c"),
    (c_plugins, src / "src/libcharon/plugin_constructors.c"),
):
    dest.write_text(subprocess.check_output(["python3", str(py), *plugins], text=True))

def add_constructors(mk: pathlib.Path) -> None:
    text = mk.read_text()
    if "plugin_constructors.c" not in text:
        text = text.replace(
            "LOCAL_SRC_FILES := $(libstrongswan_la_SOURCES)",
            "LOCAL_SRC_FILES := $(libstrongswan_la_SOURCES) plugin_constructors.c",
        )
        text = text.replace(
            "LOCAL_SRC_FILES := $(filter %.c,$(libcharon_la_SOURCES))",
            "LOCAL_SRC_FILES := $(filter %.c,$(libcharon_la_SOURCES)) plugin_constructors.c",
        )
        mk.write_text(text)

add_constructors(src / "src/libstrongswan/Android.mk")
add_constructors(src / "src/libcharon/Android.mk")
print("static plugin constructors:", " ".join(s_plugins + c_plugins))
PY

# Keep 16 KB LOAD alignment for Android 15 devices.
if ! grep -q 'APP_SUPPORT_FLEXIBLE_PAGE_SIZES' "$JNI/Application.mk"; then
  printf '\nAPP_SUPPORT_FLEXIBLE_PAGE_SIZES := true\n' >> "$JNI/Application.mk"
fi

"$ANDROID_NDK_ROOT/ndk-build" -C "$JNI" -j"$(nproc)" \
  APP_ABI="$ABIS" APP_PLATFORM="android-$MIN_SDK" \
  NDK_PROJECT_PATH=. APP_BUILD_SCRIPT=Android.mk NDK_APPLICATION_MK=Application.mk \
  APP_LDFLAGS="-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384"

STRIP="$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip"
READELF="$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
NM="$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-nm"
PLUGINS="android_log_plugin_create socket_default_plugin_create openssl_plugin_create nonce_plugin_create pkcs1_plugin_create pem_plugin_create x509_plugin_create xcbc_plugin_create kdf_plugin_create revocation_plugin_create eap_identity_plugin_create eap_mschapv2_plugin_create eap_md5_plugin_create eap_gtc_plugin_create eap_tls_plugin_create plugin_constructor_register"

for abi in $ABIS; do
  mkdir -p "$ROOT/app/src/main/jniLibs/$abi"
  for so in libstrongswan.so libcharon.so libipsec.so libandroidbridge.so; do
    cp "$JNI/libs/$abi/$so" "$ROOT/app/src/main/jniLibs/$abi/$so"
    "$STRIP" --strip-unneeded "$ROOT/app/src/main/jniLibs/$abi/$so"
  done
  echo "== $abi plugin symbols =="
  defined=$(
    for so in libstrongswan.so libcharon.so libipsec.so libandroidbridge.so; do
      "$NM" -D --defined-only "$ROOT/app/src/main/jniLibs/$abi/$so"
    done
  )
  for sym in $PLUGINS; do
    grep -q " ${sym}$" <<<"$defined" || { echo "missing $sym in $abi"; exit 1; }
    echo "  $sym"
  done
  echo "== $abi LOAD alignment =="
  for so in libstrongswan.so libcharon.so libipsec.so libandroidbridge.so; do
    align=$(readelf -l "$ROOT/app/src/main/jniLibs/$abi/$so" | awk '/LOAD/{getline; print $NF; exit}')
    echo "  $so align=$align"
    case "$align" in
      0x4000|16384) ;;
      *) echo "$abi/$so is not 16 KB aligned ($align)"; exit 1 ;;
    esac
  done
  # Constructors must be present so plugins register without dlsym.
  if ! readelf -s "$JNI/obj/local/$abi/libcharon.so" | grep -q register_plugins; then
    echo "$abi libcharon.so is missing static plugin constructors"
    exit 1
  fi
done
echo "IKEv2 natives rebuilt for $ABIS"
