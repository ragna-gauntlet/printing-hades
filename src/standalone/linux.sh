#!/bin/sh
# linux.sh: starts the menu on Linux. Run it in a terminal with ./linux.sh, or double-click it and pick
# "Run in Terminal" if your file manager asks.

# Go to the folder this file is in, so the program finds the cards.txt next to it.
cd "$(dirname "$0")"
# Start the program. This needs Java 25.
java -jar printing-terminal.jar "$@"
