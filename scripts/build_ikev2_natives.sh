#!/bin/bash
# Rebuild the strongSwan IKEv2 libraries used by Mundi.
# Needs ANDROID_NDK_ROOT, a strongSwan 6.2.0 tree with the Android frontend,
# and OpenSSL 3 sources in OPENSSL_SRC. Writes armeabi-v7a and arm64-v8a only.
set -euo pipefail
: "${ANDROID_NDK_ROOT:?}"
: "${STRONGSWAN_SRC:?}"
: "${OPENSSL_SRC:?}"
ROOT=$(cd "$(dirname "$0")/.." && pwd)
JNI="$STRONGSWAN_SRC/src/frontends/android/app/src/main/jni"
export NO_DOCKER=1 ABIS="armeabi-v7a arm64-v8a" MIN_SDK=26
bash "$STRONGSWAN_SRC/src/frontends/android/openssl/build.sh"
# BYOD is unused for FastVPN EAP and is left off to save space.
sed -i 's/strongswan_USE_BYOD := true/strongswan_USE_BYOD :=/' "$JNI/Android.mk"
"$ANDROID_NDK_ROOT/ndk-build" -C "$JNI" -j"$(nproc)" APP_ABI="armeabi-v7a arm64-v8a" \
  NDK_PROJECT_PATH=. APP_BUILD_SCRIPT=Android.mk NDK_APPLICATION_MK=Application.mk
STRIP="$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip"
for abi in armeabi-v7a arm64-v8a; do
  mkdir -p "$ROOT/app/src/main/jniLibs/$abi"
  for so in libstrongswan.so libcharon.so libipsec.so libandroidbridge.so; do
    cp "$JNI/libs/$abi/$so" "$ROOT/app/src/main/jniLibs/$abi/$so"
    "$STRIP" --strip-unneeded "$ROOT/app/src/main/jniLibs/$abi/$so"
  done
done
