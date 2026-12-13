#!/usr/bin/env bash
set -euo pipefail

KEYSTORE_FILE="${1:-my-upload-key.jks}"
KEY_ALIAS="upload"

if [ -f "$KEYSTORE_FILE" ]; then
  echo "Error: '$KEYSTORE_FILE' already exists. Remove or pass a different filename to avoid overwriting your signing key."
  exit 1
fi

echo "Generating Google Play upload keystore: $KEYSTORE_FILE (alias: $KEY_ALIAS)"
echo "Keep this file and your passwords in a secure password manager — NEVER commit it to Git."
echo ""

keytool -genkeypair -v \
  -keystore "$KEYSTORE_FILE" \
  -alias "$KEY_ALIAS" \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000

B64_OUT="${KEYSTORE_FILE}.b64"
base64 < "$KEYSTORE_FILE" | tr -d '\r\n' > "$B64_OUT"
chmod 600 "$KEYSTORE_FILE" "$B64_OUT"

echo ""
echo "=================================================================="
echo "Upload keystore created successfully!"
echo "  Keystore file : $KEYSTORE_FILE (ignored by .gitignore)"
echo "  Base64 output : $B64_OUT (ignored by .gitignore)"
echo ""
echo "Next: Add these 3 secrets in GitHub -> Settings -> Secrets and variables -> Actions:"
echo "  1. KEYSTORE_BASE64  -> contents of $B64_OUT"
echo "  2. STORE_PASSWORD   -> the keystore password you just entered"
echo "  3. KEY_PASSWORD     -> the key password you just entered"
echo ""
echo "Delete '$B64_OUT' once you have saved the secret in GitHub."
echo "=================================================================="
