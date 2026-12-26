#!/usr/bin/env bash
# Exercise Gym's storage and workout model without a phone or emulator.
set -euo pipefail
cd "$(dirname "$0")/.."
studio="/Applications/Android Studio.app/Contents"
if [[ -z ${JAVA_HOME:-} && -x "$studio/jbr/Contents/Home/bin/java" ]]; then
    export JAVA_HOME="$studio/jbr/Contents/Home"
fi
if [[ -n ${JAVA_HOME:-} ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
if command -v kotlinc >/dev/null 2>&1; then
    compiler=(kotlinc)
elif [[ -r "${KOTLIN_HOME:-$studio/plugins/Kotlin/kotlinc}/bin/kotlinc" ]]; then
    compiler=(bash "${KOTLIN_HOME:-$studio/plugins/Kotlin/kotlinc}/bin/kotlinc")
else
    echo 'Install the Kotlin command-line compiler or set KOTLIN_HOME.' >&2
    exit 1
fi
mkdir -p build
"${compiler[@]}" tool/src/main/kotlin/dev/rackleff/gym/core tool/src/test/kotlin \
    -include-runtime -d build/gym-tests.jar
java -ea -jar build/gym-tests.jar
