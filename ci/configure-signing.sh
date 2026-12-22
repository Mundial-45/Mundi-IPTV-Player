#!/usr/bin/env bash
# Run only from a trusted checkout with the ORIGINAL private archive.
set -euo pipefail
set +x
cd "$(dirname "$0")/.."
store=${1:?Absolute path to the original PKCS12}
password=${2:?Absolute path to the password file}
repo=Mundial-45/Mundi-IPTV-Player
actual=$(keytool -exportcert -alias mundi -keystore "$store" -storepass:file "$password" | sha256sum | cut -d' ' -f1)
[[ "$actual" == "$(cat ci/signing.sha256)" ]] || { echo 'Certificado incorrecto' >&2; exit 1; }
gh api "repos/$repo/actions/secrets/public-key" --silent
gh secret set KEY_ALIAS -R "$repo" --body mundi
gh secret set STORE_PASS -R "$repo" < "$password"
gh secret set KEY_PASS -R "$repo" < "$password"
base64 -w0 "$store" | gh secret set KEYSTORE_BASE64 -R "$repo"
