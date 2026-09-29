#!/usr/bin/env bash
# Cloud sessions: make Java 25 available (the image ships 21) and export it for the session.
set -euo pipefail
[ "${CLAUDE_CODE_REMOTE:-}" = "true" ] || exit 0
cd "$CLAUDE_PROJECT_DIR"
jh="$(scripts/ensure-jdk25.sh)"
if [ -n "${CLAUDE_ENV_FILE:-}" ]; then
    echo "export JAVA_HOME=\"$jh\"" >> "$CLAUDE_ENV_FILE"
    echo "export PATH=\"$jh/bin:\$PATH\"" >> "$CLAUDE_ENV_FILE"
    echo "export GRADLE_USER_HOME=/tmp/create-cloud-gradle-home" >> "$CLAUDE_ENV_FILE"
fi
