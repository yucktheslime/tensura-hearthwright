#!/usr/bin/env bash
# Requires JAVA_HOME pointing to a full Java 21 JDK and Python 3. Tests only controlled API doubles.
set -euo pipefail
cd "$(dirname "$0")"
p=src/main/java/dev/yucktheslime/tensurahearthwright
temp="$(mktemp -d)"
trap 'rm -rf "$temp"' EXIT
java="${JAVA_HOME:?set JAVA_HOME to a JDK 21}/bin/java"
javac="$JAVA_HOME/bin/javac"
mkdir -p "$temp/pure" "$temp/entry"
"$javac" -d "$temp/pure" "$p"/compat/learned/SpellLessonPolicy.java tests/SpellLessonPolicyTest.java
"$java" -cp "$temp/pure" dev.yucktheslime.tensurahearthwright.compat.learned.SpellLessonPolicyTest
python3 tests/make_test_stubs.py "$temp/stubs"
mapfile -d '' stubs < <(find "$temp/stubs" -name '*.java' -print0)
"$javac" -d "$temp/entry" "${stubs[@]}" "$p"/compat/learned/{SpellLearningEvents,SpellLearningLedger,SpellLessonPolicy,SpellLearningConfig}.java "$p"/modules/combat/McaIronsSpellsGoal.java tests/SpellLearningEntryTest.java
"$java" -cp "$temp/entry" dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningEntryTest
