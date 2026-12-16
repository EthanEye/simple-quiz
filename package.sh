#!/bin/sh
# Makes dist/Quiz.app, a standalone macOS app that runs without Java installed. Needs JDK 17 or newer.
set -e
cd "$(dirname "$0")"

./build.sh
rm -rf dist build
mkdir -p build/package
cp -R Quiz.jar quizzes build/package/
jpackage --type app-image --name Quiz --input build/package \
    --main-jar Quiz.jar --main-class quizapp.QuizApp \
    --add-modules java.desktop,java.prefs,jdk.charsets \
    --jlink-options "--strip-debug --no-header-files --no-man-pages" \
    --dest dist
rm -rf build

echo "Made dist/Quiz.app (drag it into Applications if you like)."
