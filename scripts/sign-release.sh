#!/usr/bin/env bash
# Runs on main CI only: never falls back to debug signing.
set -euo pipefail
umask 077
: "${ANKA_KEYSTORE_BASE64:?ANKA permanent key is missing}"
: "${ANKA_KEYSTORE_PASSWORD:?ANKA permanent password is missing}"
: "${ANDROID_HOME:?Android SDK is missing}"
tools="$ANDROID_HOME/build-tools/35.0.0"
expected="$(tr -d '[:space:]' < scripts/release-cert.sha256)"
[[ "$expected" =~ ^[a-f0-9]{64}$ ]]
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
printf '%s' "$ANKA_KEYSTORE_BASE64" | base64 --decode > "$tmp/anka-release.p12"
actual="$(keytool -exportcert -storetype PKCS12 -keystore "$tmp/anka-release.p12" -storepass:env ANKA_KEYSTORE_PASSWORD -alias anka-release | sha256sum | awk '{print $1}')"
[[ "$actual" == "$expected" ]] || { echo "Wrong permanent signing certificate" >&2; exit 1; }
mkdir -p dist
"$tools/zipalign" -f -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk "$tmp/aligned.apk"
"$tools/apksigner" sign --ks "$tmp/anka-release.p12" --ks-type PKCS12 --ks-key-alias anka-release --ks-pass env:ANKA_KEYSTORE_PASSWORD --key-pass env:ANKA_KEYSTORE_PASSWORD --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --out "$tmp/ANKA-release.apk" "$tmp/aligned.apk"
"$tools/zipalign" -c -P 16 4 "$tmp/ANKA-release.apk"
"$tools/apksigner" verify --verbose --print-certs "$tmp/ANKA-release.apk" > "$tmp/verification.txt"
cat "$tmp/verification.txt"
python3 - "$expected" "$tmp/verification.txt" <<'PY'
import pathlib, re, sys
txt=pathlib.Path(sys.argv[2]).read_text()
digests=re.findall(r"Signer #\d+ certificate SHA-256 digest:\s*([0-9a-fA-F]{64})",txt)
assert [d.lower() for d in digests] == [sys.argv[1]], "Unexpected APK signer"
assert re.search(r"Verified using v2 scheme[^\n]*:\s*true",txt), "APK v2 signing is required"
assert re.search(r"Verified using v3 scheme[^\n]*:\s*true",txt), "APK v3 signing is required"
PY
"$tools/aapt" dump badging "$tmp/ANKA-release.apk" > "$tmp/badging.txt"
if grep -q 'application-debuggable' "$tmp/badging.txt"; then echo "Debuggable APK must not be distributed" >&2; exit 1; fi
grep -q "^package: name='com.anka.teklif'" "$tmp/badging.txt"
grep -q "versionCode='${GITHUB_RUN_NUMBER:?Missing CI build number}'" "$tmp/badging.txt"
grep '^package:' "$tmp/badging.txt"
cp "$tmp/ANKA-release.apk" dist/ANKA-release.apk
echo "Verified permanent ANKA release signing: $expected"
