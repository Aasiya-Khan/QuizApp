#!/usr/bin/env bash
# Builds the macOS installer: target/installer/LANtern-<version>.dmg, with Java inside (the teacher installs nothing else).
#   bash packaging/build-mac.sh            (version 2.0.0)
#   bash packaging/build-mac.sh 2.0.1
# Needs a JDK 17+ (jpackage is part of the JDK). Steps:
#   1. mvn package -> target/quizapp.jar (tests run; db.properties is left out by the shade plugin)
#   2. check the jar for secrets
#   3. jpackage --type app-image -> LANtern.app (the jar + a small Java runtime made by jlink)
#   4. check the app folder again, then jpackage --type dmg from that exact app
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION="${1:-3.0.0}"    # jpackage wants numbers only (2.0.0, not 2.0-beta1)
APP_NAME="LANtern"      # S15: new name. The bundle id / upgrade UUID below stay the same, so it is still "v3" and never replaces the v2 app

# Maven: "mvn" if it is on the PATH, else the copy inside IntelliJ IDEA.
if command -v mvn >/dev/null 2>&1; then
    MVN=(mvn)
else
    MVN=(sh "/Applications/IntelliJ IDEA CE.app/Contents/plugins/maven/lib/maven3/bin/mvn")
fi

echo "1/4 Building target/quizapp.jar ..."
"${MVN[@]}" -q -B package

echo "2/4 Checking for secrets ..."
bash packaging/check-no-secrets.sh target/quizapp.jar

# jpackage copies EVERYTHING in --input into the app, so the input folder gets only the jar.
rm -rf target/jpackage-input target/app-image target/installer
mkdir -p target/jpackage-input
cp target/quizapp.jar target/jpackage-input/

echo "3/4 Making LANtern.app with its own Java ..."
jpackage --type app-image \
    --name "$APP_NAME" \
    --app-version "$VERSION" \
    --vendor LANtern \
    --input target/jpackage-input \
    --main-jar quizapp.jar \
    --main-class com.quizapp.Main \
    --java-options "-Dfile.encoding=UTF-8 --enable-native-access=ALL-UNNAMED" \
    --icon packaging/icons/LANtern.icns \
    --mac-package-identifier com.quizapp.QuizAppV3 \
    --dest target/app-image

bash packaging/check-no-secrets.sh target/quizapp.jar "target/app-image/$APP_NAME.app/Contents/app"

echo "4/4 Making the .dmg ..."
jpackage --type dmg \
    --name "$APP_NAME" \
    --app-version "$VERSION" \
    --vendor LANtern \
    --app-image "target/app-image/$APP_NAME.app" \
    --dest target/installer

ls -lh target/installer/*.dmg
