#!/usr/bin/env bash
# Kalil — create the ONE permanent release signing key (task T010). OWNER runs this ONCE
# on his own computer (not in a cloud/CI container). Requires: JDK (keytool), gh CLI
# logged in to GitHub with access to tomerar/kalil.
#
# What it does:
#   1. Creates ~/kalil-signing/kalil-release.jks (RSA 4096, valid 30 years) + passwords.txt
#   2. Uploads 4 GitHub Actions secrets used by release.yml (the public app app.kalil, D-92)
#   3. Reminds you to back up ~/kalil-signing/ to your password manager.
# Losing this key = future updates can't install over the app (uninstall = data loss).
set -euo pipefail
REPO="${1:-tomerar/kalil}"
DIR="$HOME/kalil-signing"
JKS="$DIR/kalil-release.jks"
ALIAS="kalil"

if [ -e "$JKS" ]; then
  echo "Keystore already exists at $JKS — refusing to overwrite. (Re-upload secrets only? Run with REUPLOAD=1)"
  [ "${REUPLOAD:-0}" = "1" ] || exit 1
else
  mkdir -p "$DIR"; chmod 700 "$DIR"
  STORE_PW="$(openssl rand -base64 32 | tr -d '/+=' | cut -c1-32)"
  KEY_PW="$STORE_PW"   # PKCS12 keystores use the same password for store and key
  keytool -genkeypair -v -keystore "$JKS" -storetype PKCS12 -alias "$ALIAS" \
    -keyalg RSA -keysize 4096 -validity 10950 \
    -storepass "$STORE_PW" -keypass "$KEY_PW" \
    -dname "CN=Kalil"   # neutral: the subject is permanent and public in every APK (A-3)
  printf 'KALIL_KEY_ALIAS=%s\nKALIL_KEYSTORE_PASSWORD=%s\nKALIL_KEY_PASSWORD=%s\n' "$ALIAS" "$STORE_PW" "$KEY_PW" > "$DIR/passwords.txt"
  chmod 600 "$JKS" "$DIR/passwords.txt"
fi

# shellcheck disable=SC1091
source <(sed 's/^/export /' "$DIR/passwords.txt")
base64 < "$JKS" | tr -d '\n' | gh secret set KALIL_KEYSTORE_B64 --repo "$REPO"
printf '%s' "$KALIL_KEYSTORE_PASSWORD" | gh secret set KALIL_KEYSTORE_PASSWORD --repo "$REPO"
printf '%s' "$KALIL_KEY_ALIAS" | gh secret set KALIL_KEY_ALIAS --repo "$REPO"
printf '%s' "$KALIL_KEY_PASSWORD" | gh secret set KALIL_KEY_PASSWORD --repo "$REPO"

echo
echo "✅ Secrets set on $REPO."
echo "‼️  NOW back up $DIR (kalil-release.jks + passwords.txt) to your password manager."
echo "    Then, when the release is merged to main: Actions → release → Run workflow (branch main)."
