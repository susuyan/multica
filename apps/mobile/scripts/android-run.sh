#!/usr/bin/env bash
# Build and run the Android app, re-applying app.config.ts to android/ first.
#
# Mirrors scripts/ios-run.sh: `expo run:android` skips prebuild when android/
# already exists, so config plugins and package name drift until prebuild runs.
# android/ is gitignored and regenerated; avoid --clean in the normal loop.
set -euo pipefail

pnpm exec expo prebuild -p android --no-install
exec pnpm exec expo run:android "$@"