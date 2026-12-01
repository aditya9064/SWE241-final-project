#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ "$(uname -s)" != "Darwin" ]]; then
  echo 'This script creates a macOS app. Use mvn javafx:run on other systems.' >&2
  exit 1
fi
# Keep each release's classpath separate so an older application jar cannot be bundled.
mvn -q package dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/package-1.5.0
cp target/chrono-shift-1.5.0.jar target/package-1.5.0/
if [[ -e 'target/desktop/Chrono Shift.app' ]]; then
  mkdir -p target/desktop-archives
  chrono_stamp="$(date +%Y%m%d-%H%M%S)"
  mv 'target/desktop/Chrono Shift.app' "target/desktop-archives/Chrono Shift-$chrono_stamp.app"
fi
jpackage --type app-image --name 'Chrono Shift' --app-version 1.5.0 \
  --input target/package-1.5.0 --main-jar chrono-shift-1.5.0.jar \
  --main-class com.chronoshift.Launcher --dest target/desktop \
  --description 'Echoes of Time — recorded echoes and pressure-plate puzzles' \
  --vendor 'CHRONO SHIFT'
echo 'Created target/desktop/Chrono Shift.app'
