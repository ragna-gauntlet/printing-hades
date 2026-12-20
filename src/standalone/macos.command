#!/bin/sh
# macos.command: double-click this file to open the menu in a terminal window (macOS).
# macOS opens a .command file in Terminal.app by itself.

# Go to the folder this file is in, so the program finds the cards.txt next to it.
cd "$(dirname "$0")"
# Start the program. This needs Java 25.
java -jar printing-terminal.jar "$@"
