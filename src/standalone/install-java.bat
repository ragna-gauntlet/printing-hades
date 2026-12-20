@echo off
rem install-java.bat: installs Java with winget, if the program says java is missing (Windows).
rem I picked Amazon Corretto 27, the newest Java release when I wrote this. It is a free build of OpenJDK.
rem The program is built for Java 25, and a newer Java runs it fine.
rem For a newer release, change 27 below (winget search Corretto lists them all).

title Install Java (Amazon Corretto 27)
winget install --id Amazon.Corretto.27.JDK --exact --source winget --accept-package-agreements --accept-source-agreements
rem winget sets errorlevel to 1 or more when something went wrong, for example a failed download,
rem a cancelled install, or Java already being installed. Only report success when it really worked.
echo.
if errorlevel 1 (
    echo winget reported a problem, see the messages above. If Java is already installed, you can ignore this.
    echo Otherwise install Java 25 or newer by hand, for example from https://corretto.aws
) else (
    echo Done. Close this window and start windows.bat again, so it picks up the new Java.
)
pause
