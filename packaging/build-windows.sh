#!/usr/bin/env bash
# Builds the Windows installer target/installer/QuizApp-<version>.exe with Java inside.
# Runs on GitHub Actions (windows-2025, Git Bash). Needs a JDK 17+ and the WiX Toolset 3 for jpackage --type exe.
#   bash packaging/build-windows.sh 2.0
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION="${1:-2.0.0}"

echo "1/4 Building target/quizapp.jar ..."
mvn -q -B package

echo "2/4 Checking for secrets ..."
bash packaging/check-no-secrets.sh target/quizapp.jar

rm -rf target/jpackage-input target/app-image target/installer
mkdir -p target/jpackage-input
cp target/quizapp.jar target/jpackage-input/

echo "3/4 Making the QuizApp folder with its own Java ..."
jpackage --type app-image \
    --name QuizApp \
    --app-version "$VERSION" \
    --vendor QuizApp \
    --input target/jpackage-input \
    --main-jar quizapp.jar \
    --main-class com.quizapp.Main \
    --java-options "-Dfile.encoding=UTF-8 --enable-native-access=ALL-UNNAMED" \
    --dest target/app-image

bash packaging/check-no-secrets.sh target/quizapp.jar target/app-image/QuizApp/app

echo "4/4 Making the .exe ..."
# per-user install: no administrator password needed (school laptops); the upgrade UUID stays the same forever,
# so a newer installer replaces the old version instead of installing a second copy.
jpackage --type exe \
    --name QuizApp \
    --app-version "$VERSION" \
    --vendor QuizApp \
    --app-image target/app-image/QuizApp \
    --win-per-user-install \
    --win-menu --win-menu-group QuizApp \
    --win-shortcut \
    --win-dir-chooser \
    --win-upgrade-uuid 4565542a-037c-4ff0-9645-3e33098dd40f \
    --dest target/installer

ls -l target/installer
