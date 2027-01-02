#!/usr/bin/env bash
set -euo pipefail
tools="${ANDROID_HOME:?Set ANDROID_HOME}/build-tools/35.0.0"
inspect() {
    local info cert code
    info=$("$tools/aapt" dump badging "$1" | sed -n '/^package: /p')
    [[ $info == "package: name='studio.hanjul.writing.studio.paper.start' "* ]] || { echo "Unexpected package" >&2; return 1; }
    cert=$("$tools/apksigner" verify --print-certs "$1" | sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p')
    [[ $cert == 62233497ab665b5136fadb9c975f4430602c6aa3b113e12438c3e23e3d277b2b ]] || { echo "Unexpected signing identity" >&2; return 1; }
    code=$(sed -n "s/.* versionCode='\([0-9]*\)'.*/\1/p" <<< "$info")
    [[ $code =~ ^[0-9]+$ ]] || return 1
    echo "$code"
}
old=$(inspect "${1:?Previous APK required}")
new=$(inspect "${2:-app/build/outputs/apk/release/app-release.apk}")
(( new > old )) || { echo "Increase versionCode" >&2; exit 1; }
echo "Start package and signing certificate match. versionCode $old -> $new."
