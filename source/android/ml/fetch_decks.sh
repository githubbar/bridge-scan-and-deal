#!/bin/bash
# Open card artwork used to draw training decks. Needs git, npm, rsvg-convert and some system fonts.
set -e; cd "$(dirname "$0")"; mkdir -p decks/npm; cd decks
[ -d vector-playing-cards ] || git clone --depth 1 https://github.com/notpeter/vector-playing-cards
[ -d SVG-cards ] || git clone --depth 1 https://github.com/htdebeer/SVG-cards
cd npm && npm i --ignore-scripts deck-of-cards
