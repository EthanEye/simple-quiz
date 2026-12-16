#!/bin/sh
# Builds Quiz.jar from the Java sources (macOS / Linux). Needs JDK 17 or newer.
set -e
cd "$(dirname "$0")"

rm -rf build
mkdir -p build/classes
javac --release 17 -encoding UTF-8 -d build/classes src/quizapp/*.java
jar --create --file Quiz.jar --main-class quizapp.QuizApp -C build/classes .
rm -rf build

echo "Built Quiz.jar. Double-click it, or run: java -jar Quiz.jar"
