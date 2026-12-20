@echo off
rem windows.bat: double-click this file to open the menu in a terminal window (Windows).
rem Windows opens a console window by itself for a .bat file. On Windows 11 that window is Windows Terminal.

rem The window title.
title Prepaid printing terminal
rem Go to the folder this file is in (%~dp0), so the program finds the cards.txt next to it.
cd /d "%~dp0"
rem Start the program. This needs Java 25.
java -jar printing-terminal.jar %*
rem Keep the window open after the program ends, so any error message can still be read.
pause
