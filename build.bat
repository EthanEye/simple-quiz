@echo off
rem Builds Quiz.jar from the Java sources (Windows). Needs JDK 17 or newer.
setlocal
cd /d "%~dp0"

if exist build rmdir /s /q build
mkdir build\classes
javac --release 17 -encoding UTF-8 -d build\classes src\quizapp\*.java || goto :failed
jar --create --file Quiz.jar --main-class quizapp.QuizApp -C build\classes . || goto :failed
rmdir /s /q build

echo Built Quiz.jar. Double-click it, or run: java -jar Quiz.jar
exit /b 0

:failed
echo Build failed.
exit /b 1
