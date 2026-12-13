#!/bin/sh
# Compiles the pure-Kotlin parts (maths engine, prefs codec, flow rules) with kotlinc and runs the known-answer tests.
# Needs kotlinc 2.0.x and a JRE. Run from the project root:  sh tools/engine-tests/run.sh
set -e
B=app/src/main/java/com/cartoniq/magnus
kotlinc $B/engine/*.kt $B/data/Prefs.kt $B/core/Flow.kt tools/engine-tests/Test.kt -include-runtime -d /tmp/magnus-engine-tests.jar
java -Dfile.encoding=UTF-8 -jar /tmp/magnus-engine-tests.jar
