#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if ! command -v mvn >/dev/null 2>&1; then
  echo 'Install JDK 17+ and Apache Maven, then run this launcher again.'
  read -r -p 'Press Enter to close.'
  exit 1
fi
mvn -q javafx:run
