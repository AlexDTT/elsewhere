#!/usr/bin/env bash
# Creates the private key that signs published versions. Run it once, then back up the folder it prints.
# Without this key, nobody can update an app that people already installed.
set -euo pipefail
cd "$(dirname "$0")/.."
folder="${1:-$HOME/elsewhere-signing-key}"
if [ -e "$folder" ] || [ -e keystore.properties ]; then
    echo "A key already exists. Nothing was changed." >&2
    exit 1
fi
umask 077
mkdir -p "$folder"
KEY_PASSWORD=$(head -c 32 /dev/urandom | base64 | tr -d '/+=\n')
export KEY_PASSWORD
keytool -genkeypair -keystore "$folder/elsewhere.jks" -alias elsewhere -keyalg RSA -keysize 4096 -validity 10950 \
    -dname "CN=Elsewhere" -storepass:env KEY_PASSWORD -keypass:env KEY_PASSWORD 2>/dev/null
printf 'storeFile=%s\nstorePassword=%s\nkeyAlias=elsewhere\n' "$folder/elsewhere.jks" "$KEY_PASSWORD" > "$folder/keystore.properties"
cp "$folder/keystore.properties" keystore.properties
echo "The key is in $folder. Copy that folder somewhere safe that is not this computer."
