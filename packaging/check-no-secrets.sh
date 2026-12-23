#!/usr/bin/env bash
# Fails (exit 1) if a secret could end up in an installer. Used by build-mac.sh and the GitHub Actions workflow.
#   bash packaging/check-no-secrets.sh <quizapp.jar> [app folder made by jpackage]
# It checks:
#   1. no secret FILES inside the jar (db.properties, config.properties, teacher.properties, H2 databases, keys, .env);
#   2. no QuizApp settings line (db.host=, db.user=, db.password=, teacher.password.hash= ...) in any text settings
#      file inside the jar: that would be db.properties or teacher.properties copied in under another name;
#   3. the app folder holds only quizapp.jar and jpackage's own launcher settings (QuizApp.cfg, or "QuizApp v3.cfg" for v3).
# It never prints a password: it prints only the NAME of the file that failed.
set -euo pipefail

JAR="$1"
APP_DIR="${2:-}"
FAIL=0
SECRET_NAMES='(^|/)(db\.properties|config\.properties|teacher\.properties|\.env|[^/]*\.mv\.db|[^/]*\.trace\.db|[^/]*\.pem|[^/]*\.key|[^/]*\.p12|[^/]*\.jks)$'

echo "Checking $JAR for secrets..."
if jar tf "$JAR" | grep -Ei "$SECRET_NAMES"; then
    echo "FAIL: the jar contains a secret file (listed above)."
    FAIL=1
fi

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
JAR_ABS="$(cd "$(dirname "$JAR")" && pwd)/$(basename "$JAR")"
(cd "$TMP" && jar xf "$JAR_ABS")
# A line that SETS one of our keys. (Compiled code may contain the key NAME "db.password", but never "db.password=...".)
while IFS= read -r -d '' f; do
    if grep -Eiq '^[[:space:]]*(db\.[a-z0-9.]+|teacher\.password\.hash)[[:space:]]*[=:]' "$f"; then
        echo "FAIL: ${f#"$TMP"/} contains QuizApp database or password settings."
        FAIL=1
    fi
done < <(find "$TMP" -type f \( -name '*.properties' -o -name '*.cfg' -o -name '*.conf' -o -name '*.yml' -o -name '*.yaml' -o -name '*.json' \) -print0)

if [ -n "$APP_DIR" ]; then
    echo "Checking the app folder $APP_DIR ..."
    OTHER="$(find "$APP_DIR" -type f ! -name quizapp.jar ! -name 'QuizApp.cfg' ! -name 'QuizApp v3.cfg' ! -name '.jpackage.xml')"
    if [ -n "$OTHER" ]; then
        echo "FAIL: unexpected files next to the jar:"
        echo "$OTHER"
        FAIL=1
    fi
fi

if [ "$FAIL" -ne 0 ]; then
    exit 1
fi
echo "OK: no secrets found."
