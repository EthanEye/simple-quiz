@echo off
rem Makes dist\Quiz\Quiz.exe, a standalone Windows app that runs without Java installed. Needs JDK 17 or newer.
setlocal
cd /d "%~dp0"

call build.bat || goto :failed
if exist dist rmdir /s /q dist
if exist build rmdir /s /q build
mkdir build\package
copy Quiz.jar build\package\ >nul
xcopy quizzes build\package\quizzes\ /e /i /q >nul
jpackage --type app-image --name Quiz --input build\package --main-jar Quiz.jar --main-class quizapp.QuizApp --add-modules java.desktop,java.prefs,jdk.charsets --jlink-options "--strip-debug --no-header-files --no-man-pages" --dest dist || goto :failed
rmdir /s /q build

echo Made dist\Quiz\Quiz.exe (copy the whole dist\Quiz folder to install it).
exit /b 0

:failed
echo Packaging failed.
exit /b 1
