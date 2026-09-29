#!/usr/bin/env bash
# Reproducible compileJava for the 26.1.2 port, isolated from the developer's ~/.gradle and ~/.m2.
# Writes the full log to build/port-compile.log and prints the error census.
#
#   scripts/port-compile.sh              # normal run (reuses the isolated Gradle cache)
#   scripts/port-compile.sh --refresh    # also passes --refresh-dependencies (clean-resolution proof)
#
# compileJava is EXPECTED to fail while the port is incomplete; exit status is the census, not the build.
set -uo pipefail
cd "$(dirname "$0")/.."

JAVA_HOME="$(scripts/ensure-jdk25.sh)" || exit 1
export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"
export GRADLE_USER_HOME="${PORT_GRADLE_USER_HOME:-/tmp/create-cloud-gradle-home}"

extra=()
[ "${1:-}" = "--refresh" ] && extra+=(--refresh-dependencies)

mkdir -p build
./gradlew compileJava --no-daemon -Dmaven.repo.local=/tmp/create-cloud-m2 "${extra[@]}" > build/port-compile.log 2>&1
status=$?

grep -m1 '^Java:' build/port-compile.log
if grep -qE 'Could not resolve|Could not find|Could not download' build/port-compile.log; then
    echo "DEPENDENCY RESOLUTION FAILURE - this is an environment problem, not a port error count:"
    grep -E 'Could not (resolve|find|download)' build/port-compile.log | head -20
    exit 2
fi
python3 scripts/error-census.py build/port-compile.log --summary
exit $status
