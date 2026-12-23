#!/usr/bin/env bash
# Builds the Windows installer target/installer/LANtern-<version>.exe with Java inside.
# Runs on GitHub Actions (windows-2025, Git Bash). Needs a JDK 17+ and the WiX Toolset 3 for jpackage --type exe.
#   bash packaging/build-windows.sh 2.0
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION="${1:-3.0.0}"
APP_NAME="LANtern"      # S15: new name. The bundle id / upgrade UUID below stay the same, so it is still "v3" and never replaces the v2 app

echo "1/4 Building target/quizapp.jar ..."
mvn -q -B package

echo "2/4 Checking for secrets ..."
bash packaging/check-no-secrets.sh target/quizapp.jar

rm -rf target/jpackage-input target/app-image target/installer
mkdir -p target/jpackage-input
cp target/quizapp.jar target/jpackage-input/

echo "3/4 Making the LANtern folder with its own Java ..."
jpackage --type app-image \
    --name "$APP_NAME" \
    --app-version "$VERSION" \
    --vendor LANtern \
    --input target/jpackage-input \
    --main-jar quizapp.jar \
    --main-class com.quizapp.Main \
    --java-options "-Dfile.encoding=UTF-8 --enable-native-access=ALL-UNNAMED" \
    --icon packaging/icons/LANtern.ico \
    --dest target/app-image

bash packaging/check-no-secrets.sh target/quizapp.jar "target/app-image/$APP_NAME/app"

echo "4/4 Making the .exe ..."
# per-user install: no administrator password needed (school laptops); the upgrade UUID stays the same forever (v3 has its own, different from v2),
# so a newer installer replaces the old version instead of installing a second copy.
jpackage --type exe \
    --name "$APP_NAME" \
    --app-version "$VERSION" \
    --vendor LANtern \
    --app-image "target/app-image/$APP_NAME" \
    --win-per-user-install \
    --win-menu --win-menu-group "$APP_NAME" \
    --win-shortcut \
    --win-dir-chooser \
    --win-upgrade-uuid b4a0c1fa-87b6-483c-ad0e-2007b44e8eee \
    --dest target/installer

ls -l target/installer
