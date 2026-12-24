#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tools="${ANDROID_HOME:?}/build-tools/35.0.0"
expected=$(cat ci/signing.sha256)
[[ $expected =~ ^[0-9a-f]{64}$ ]]
version=${1:?versionCode}
dir=app/build/outputs/apk/release
variants=(universal)
if [[ "${2:-}" != universal-only ]]; then variants+=(arm64-v8a armeabi-v7a); fi
if [[ -f "$dir/app-lite-release.apk" ]]; then
  variants+=(lite)
  unzip -Z1 "$dir/app-lite-release.apk" > "$dir/lite-entries.txt"
  if grep -Eq '/libvlc(jni)?[.]so$' "$dir/lite-entries.txt"; then exit 1; fi
fi
files=()
for abi in "${variants[@]}"; do
  files+=("app-$abi-release.apk")
  apk="$dir/app-$abi-release.apk"
  certificate=$("$tools/apksigner" verify --print-certs "$apk")
  actual=$(awk '/^Signer #[0-9]+ certificate SHA-256 digest:/ {print $NF}' <<<"$certificate")
  [[ "$actual" == "$expected" ]] || { echo "Firma inesperada en $apk" >&2; exit 1; }
  info=$("$tools/aapt" dump badging "$apk")
  [[ "$info" == "package: name='com.mundi.iptvplayer' versionCode='$version' versionName='0.1.$version' "* ]]
  grep -qx "sdkVersion:'26'" <<<"$info"
  if grep -q '^application-debuggable' <<<"$info"; then exit 1; fi
  echo "$abi · $actual"
done
(cd "$dir"; sha256sum "${files[@]}" > SHA256SUMS)
