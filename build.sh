#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

if [ -z "${JAVA_HOME:-}" ]; then
    for candidate in "$HOME"/.config/craft-anything/engines/jdk/* "$HOME"/.local/share/PrismLauncher/java/*; do
        if [ -x "$candidate/bin/javac" ]; then
            export JAVA_HOME="$candidate"
            break
        fi
    done
fi

if [ -z "${JAVA_HOME:-}" ]; then
    echo "JAVA_HOME nicht gefunden. Bitte JAVA_HOME auf ein JDK 17+ setzen." >&2
    exit 1
fi

exec ./gradlew "$@"
