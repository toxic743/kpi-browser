#!/usr/bin/env bash
# Збирання KPI Browser для Linux або macOS: застосунок із вбудованою Java.
# Потрібно: JDK 17 або 21 (з jpackage) і Apache Maven.
# Результат: target/dist/KPI Browser/ (Linux) або target/dist/KPI Browser.app (macOS)
set -euo pipefail
cd "$(dirname "$0")"

mvn -q -B clean package
rm -rf target/jpackage-input && mkdir -p target/jpackage-input
cp target/kpi-browser-1.0.jar target/jpackage-input/

# До JDK 21 включно криптографія для HTTPS (SunEC) лежить в окремому модулі jdk.crypto.ec.
MODULES=java.desktop,java.net.http,java.sql,java.logging,jdk.httpserver,jdk.charsets
if java --list-modules 2>/dev/null | grep -q "^jdk.crypto.ec@"; then MODULES="$MODULES,jdk.crypto.ec"; fi

jpackage --type app-image \
  --name "KPI Browser" --app-version 1.0 --vendor "KPI" \
  --input target/jpackage-input --main-jar kpi-browser-1.0.jar --main-class ua.kpi.browser.Main \
  --dest target/dist \
  --add-modules "$MODULES" \
  --jlink-options "--strip-debug --no-man-pages --no-header-files" \
  --add-launcher "KPI Browser 2=packaging/second-profile.properties"

echo "Готово: target/dist/"
