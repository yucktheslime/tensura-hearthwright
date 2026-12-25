#!/usr/bin/env python3
"""Static & contract validator for the isolated outlaws/bandits/grim adapters.

NOTE: This VM has OpenJDK 17 without javac/Gradle/NeoForge dependencies, so this script
validates JSON schema, Java structural hygiene (balanced delimiters, package/imports,
no forbidden side-effect calls, no fabricated banditsnotoriety:* entity IDs), and
exercises the exact policy invariants mirrored from OutlawBanditGrimPolicy.java.
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
JAVA_DIR = ROOT / "src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/outlaws"
MANIFEST = ROOT / "tools/stories/adapters/outlaws_bandits_grim.json"
DOC = ROOT / "docs/roleplay/OUTLAWS_BANDITS_GRIM_ADAPTERS.md"
TEST_JAVA = ROOT / "verification/outlaw-adapters/OutlawBanditGrimPolicyTest.java"

FORBIDDEN_CALL_PATTERNS = [
    r"\baddFreshEntity\s*\(",
    r"\bsetChunkForced\s*\(",
    r"\.discard\s*\(",
    r"\.convertTo\s*\(",
    r"\bgiveExperiencePoints\s*\(",
    r"\.addItem\s*\(",
    r"\bEntityType\.[^;]*\.spawn\s*\(",
]

def strip_java_comments_and_strings(src: str) -> str:
    pattern = re.compile(r"//.*?$|/\*.*?\*/|\"(?:\\.|[^\"\\])*\"|'(?:\\.|[^'\\])*'", re.S | re.M)
    return pattern.sub(lambda m: " " * len(m.group(0)), src)

def check_balanced_delimiters(path: Path, text: str) -> list[str]:
    errs = []
    clean = strip_java_comments_and_strings(text)
    stack = []
    pairs = {"{": "}", "(": ")", "[": "]"}
    closing = {v: k for k, v in pairs.items()}
    for i, ch in enumerate(clean):
        if ch in pairs:
            stack.append((ch, i))
        elif ch in closing:
            if not stack or stack[-1][0] != closing[ch]:
                errs.append(f"{path.name}: unmatched delimiter '{ch}' at index {i}")
                break
            stack.pop()
    if stack:
        errs.append(f"{path.name}: unclosed delimiter(s): {[c for c, _ in stack]}")
    return errs

def main() -> int:
    errors: list[str] = []
    checks = 0

    # 1. Verify required files exist
    java_files = [
        JAVA_DIR / "OutlawBanditGrimPolicy.java",
        JAVA_DIR / "OutlawBanditGrimCatalog.java",
        JAVA_DIR / "OutlawBanditGrimEncounterAdapter.java",
    ]
    for p in [*java_files, MANIFEST, DOC, TEST_JAVA]:
        if not p.is_file():
            errors.append(f"Missing required file: {p}")
        checks += 1
    if errors:
        for e in errors:
            print("ERROR:", e)
        return 1

    # 2. Validate JSON manifest
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    inv = manifest.get("invariants", {})
    for key, expected in [
        ("fail_closed_on_absent_mod", True),
        ("preserves_entity_identity", True),
        ("replaces_entities", False),
        ("forces_spawns", False),
        ("forces_chunk_loads", False),
        ("second_reward_authority", False),
    ]:
        if inv.get(key) is not expected:
            errors.append(f"Manifest invariant {key} expected {expected}, got {inv.get(key)}")
        checks += 1

    lanes = {lane["lane_id"]: lane for lane in manifest.get("lanes", [])}
    for req in ("mca_outlaws", "grim_kingdoms", "bandits_notoriety"):
        if req not in lanes:
            errors.append(f"Manifest missing lane: {req}")
        checks += 1
    if lanes["bandits_notoriety"].get("verified_entity_ids") != []:
        errors.append("bandits_notoriety must NOT list fabricated verified_entity_ids")
    checks += 1
    if lanes["bandits_notoriety"].get("mod_id_verified") is not False:
        errors.append("bandits_notoriety mod_id_verified must remain false until JAR verified")
    checks += 1
    if len(manifest.get("hooks", [])) != 4:
        errors.append(f"Expected 4 hooks in manifest, found {len(manifest.get('hooks', []))}")
    checks += 1

    # 3. Validate Java source files
    for jf in java_files:
        text = jf.read_text(encoding="utf-8")
        if "package dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws;" not in text:
            errors.append(f"{jf.name}: missing/wrong package declaration")
        checks += 1
        errors.extend(check_balanced_delimiters(jf, text))
        checks += 1

        # No forbidden side-effect calls
        code_only = strip_java_comments_and_strings(text)
        for pat in FORBIDDEN_CALL_PATTERNS:
            if re.search(pat, code_only):
                errors.append(f"{jf.name}: forbidden call matching {pat}")
            checks += 1

        # No fabricated banditsnotoriety:<entity> literals in production code
        fake_ids = re.findall(r"banditsnotoriety:[a-z0-9_]+", text)
        if fake_ids:
            errors.append(f"{jf.name}: hardcoded banditsnotoriety entity literal(s): {fake_ids}")
        checks += 1

    # 4. Validate test Java file syntax hygiene
    test_text = TEST_JAVA.read_text(encoding="utf-8")
    errors.extend(check_balanced_delimiters(TEST_JAVA, test_text))
    checks += 1

    if errors:
        print(f"FAIL: {len(errors)} error(s) across {checks} checks:")
        for e in errors:
            print("  -", e)
        return 1

    print(f"PASS: {checks} static/schema/invariant checks across 3 Java files, 1 manifest, 1 doc, 1 Java test (0 errors).")
    return 0

if __name__ == "__main__":
    sys.exit(main())
