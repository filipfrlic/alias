#!/usr/bin/env bash
# Build the Play-signed release bundle and roll it out on Google Play.
#
#   scripts/release.sh                      # next versionCode, production, 100 %
#   scripts/release.sh --rollout 0.2        # staged rollout to 20 % (raise later in Play Console)
#   scripts/release.sh --track internal     # internal-testing track instead of production
#   scripts/release.sh --version-code 105   # explicit versionCode (must be above what Play has)
#   scripts/release.sh --dry-run            # build + verify only, upload nothing
#
# Needs: JDK 17 (JAVA_HOME or /opt/homebrew/opt/openjdk@17), the upload keystore configured in
# ~/.gradle/gradle.properties (see docs/release.md §1–2), uv, and the Play service-account JSON at
# ~/keystores/alias-play-service-account.json (or $ALIAS_PLAY_CREDENTIALS).
set -euo pipefail

cd "$(dirname "$0")/.."

TRACK=production
ROLLOUT=1
VERSION_CODE=""
DRY_RUN=0
NOTES=store/release-notes   # one <locale>.txt per language
UPLOAD_CERT_SHA1="CE:F7:77:D5:92:3A:9C:7B:DB:DB:09:75:C9:D2:B0:C8:9F:B0:7A:E9"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --track) TRACK="$2"; shift 2 ;;
    --rollout) ROLLOUT="$2"; shift 2 ;;
    --version-code) VERSION_CODE="$2"; shift 2 ;;
    --notes) NOTES="$2"; shift 2 ;;
    --dry-run) DRY_RUN=1; shift ;;
    -h|--help) sed -n '2,15p' "$0"; exit 0 ;;
    *) echo "unknown argument: $1" >&2; exit 2 ;;
  esac
done

if [[ -z "${JAVA_HOME:-}" && -d /opt/homebrew/opt/openjdk@17 ]]; then
  export JAVA_HOME=/opt/homebrew/opt/openjdk@17
fi
command -v uv >/dev/null || { echo "uv is required (brew install uv)" >&2; exit 1; }
grep -q '^ALIAS_STORE_FILE=' ~/.gradle/gradle.properties 2>/dev/null \
  || { echo "ALIAS_STORE_FILE is not set in ~/.gradle/gradle.properties — see docs/release.md §2" >&2; exit 1; }

UPLOADER=(uv run --quiet scripts/play_upload.py)

# 1. versionCode: one above whatever Play already has, unless given explicitly.
if [[ -z "$VERSION_CODE" ]]; then
  if [[ $DRY_RUN -eq 1 ]]; then
    VERSION_CODE=$(sed -n 's/^ALIAS_VERSION_CODE=//p' gradle.properties)
  else
    LIVE=$("${UPLOADER[@]}" latest-version-code)
    VERSION_CODE=$((LIVE + 1))
    echo "Play's highest versionCode is $LIVE → releasing $VERSION_CODE"
  fi
fi

# 2. Build.
echo "building bundle with versionCode $VERSION_CODE …"
./gradlew --quiet :app:bundleRelease "-PALIAS_VERSION_CODE=$VERSION_CODE"
AAB=app/build/outputs/bundle/release/app-release.aab
MAPPING=app/build/outputs/mapping/release/mapping.txt

# 3. Refuse to ship anything not signed with the upload key.
SHA1=$(keytool -printcert -jarfile "$AAB" | sed -n 's/.*SHA1: //p' | head -1)
if [[ "$SHA1" != "$UPLOAD_CERT_SHA1" ]]; then
  echo "bundle is signed with $SHA1, not the Play upload key $UPLOAD_CERT_SHA1 — not uploading" >&2
  exit 1
fi
echo "bundle signed with the upload key: $AAB"

if [[ $DRY_RUN -eq 1 ]]; then
  echo "dry run — nothing uploaded"
  exit 0
fi

# 4. Upload + roll out.
"${UPLOADER[@]}" upload "$AAB" \
  --version-code "$VERSION_CODE" --track "$TRACK" --rollout "$ROLLOUT" \
  --notes "$NOTES" --mapping "$MAPPING"

# 5. Record the shipped versionCode so the repo tracks what is live.
sed -i '' "s/^ALIAS_VERSION_CODE=.*/ALIAS_VERSION_CODE=$VERSION_CODE/" gradle.properties
echo "gradle.properties now says ALIAS_VERSION_CODE=$VERSION_CODE — commit it."
echo "https://play.google.com/console/u/0/developers/8234973491350440657/app/4973802677450201728/tracks/$TRACK"
