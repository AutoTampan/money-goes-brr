#!/usr/bin/env bash
# Takes the README's pictures of the app again, after its screens changed. The money in them is made up.
# Needs ANDROID_HOME, and Playwright for Node (npm install -g playwright).
set -euo pipefail
cd "$(dirname "$0")/.."
raw=$(mktemp -d)
trap 'rm -rf "$raw"' EXIT

README_PICTURES=$raw WIDGET_PICTURES=$raw ./gradlew testDebugUnitTest --rerun \
    --tests '*ReadmePicturesTest*' --tests '*SpendingWidgetTest*'
NODE_PATH=${NODE_PATH:-$(npm root -g)} node tools/readme_pictures.js "$raw" docs/readme
