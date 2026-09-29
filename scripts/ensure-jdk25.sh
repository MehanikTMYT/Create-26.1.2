#!/usr/bin/env bash
# Prints a JAVA_HOME for a Java 25 JDK, downloading Temurin 25 into /opt/jdk when none is present.
# Usage: export JAVA_HOME="$(scripts/ensure-jdk25.sh)"; export PATH="$JAVA_HOME/bin:$PATH"
set -euo pipefail

is_25() { [ -x "$1/bin/java" ] && "$1/bin/java" -version 2>&1 | grep -qE 'version "25(\.|")'; }

for candidate in "${JAVA_HOME:-}" /opt/jdk/jdk-25* /usr/lib/jvm/*25*; do
    if [ -n "$candidate" ] && is_25 "$candidate"; then echo "$candidate"; exit 0; fi
done

dest="${JDK_INSTALL_DIR:-/opt/jdk}"
mkdir -p "$dest"
curl -fsSL -o "$dest/jdk25.tar.gz" \
    "https://api.adoptium.net/v3/binary/latest/25/ga/linux/x64/jdk/hotspot/normal/eclipse" >&2
tar xzf "$dest/jdk25.tar.gz" -C "$dest" >&2
rm -f "$dest/jdk25.tar.gz"
for candidate in "$dest"/jdk-25*; do
    if is_25 "$candidate"; then echo "$candidate"; exit 0; fi
done
echo "ensure-jdk25: failed to provision Java 25" >&2
exit 1
