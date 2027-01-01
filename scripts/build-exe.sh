#!/usr/bin/env bash
# Builds the Windows installer (Electron + NSIS). On Linux the installer step needs Wine (apt install wine64).
# Same version as the APK: the one in package.json.
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="$(node -p "require('./package.json').version")"
npm run build
npx electron-builder --win --x64 --publish never
ls -l "release/Inkmap-Setup-$VERSION.exe"
