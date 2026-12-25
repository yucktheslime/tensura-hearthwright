#!/usr/bin/env python3
import json
import pathlib
import sys
import re

ROOT = pathlib.Path(__file__).resolve().parents[2]
ERRORS = []
CHECKS = 0

def expect(cond, msg):
    global CHECKS
    CHECKS += 1
    if not cond:
        ERRORS.append(msg)

pins_path = ROOT / "tools/stories/adapters/cataclysm_mowzie_pins.json"
probe_path = ROOT / "verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/CrossModBossRoutingProbe.java"
routes_path = ROOT / "src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/routing/NativeStoryRoutes.java"

expect(pins_path.exists(), f"Missing pins JSON: {pins_path}")
expect(probe_path.exists(), f"Missing probe Java: {probe_path}")

if pins_path.exists():
    data = json.loads(pins_path.read_text(encoding="utf-8"))
    expect(data.get("minecraft_version") == "1.21.1", "MC version must be 1.21.1")
    expect(data.get("loader") == "neoforge", "Loader must be neoforge")
    mods = {m["mod_id"]: m for m in data.get("mods", [])}
    expect(set(mods.keys()) == {"cataclysm", "lionfishapi", "mowziesmobs"}, "Expected cataclysm, lionfishapi, mowziesmobs pins")

    for mid, m in mods.items():
        cf = m.get("curseforge", {})
        mr = m.get("modrinth", {})
        expect(isinstance(cf.get("project_id"), int) and cf["project_id"] > 0, f"{mid}: invalid CF project_id")
        expect(isinstance(cf.get("file_id"), int) and cf["file_id"] > 0, f"{mid}: invalid CF file_id")
        expect(isinstance(mr.get("version_id"), str) and len(mr["version_id"]) >= 6, f"{mid}: invalid Modrinth version_id")
        expect(isinstance(mr.get("size_bytes"), int) and mr["size_bytes"] > 0, f"{mid}: invalid Modrinth size_bytes")
        expect(isinstance(mr.get("sha1"), str) and len(mr["sha1"]) == 40, f"{mid}: invalid SHA-1")
        expect(isinstance(mr.get("sha512"), str) and len(mr["sha512"]) == 128, f"{mid}: invalid SHA-512")
        expect(bool(re.fullmatch(r"[0-9a-f]{64}", m.get("sha256", ""))), f"{mid}: locally verified SHA-256 required")
        expect(bool(m.get("verified_toml_dependencies")), f"{mid}: actual TOML dependencies required")

    expect(mods["cataclysm"]["version"] == "3.33", "cataclysm version must be 3.33")
    expect(mods["lionfishapi"]["version"] == "3.1", "lionfishapi version must be 3.1")
    expect(mods["mowziesmobs"]["version"] == "1.8.2", "mowziesmobs version must be 1.8.2")

    expect(mods["cataclysm"]["native_story_route"]["family_number"] == 33, "cataclysm family must be 33")
    expect(mods["cataclysm"]["native_story_route"]["story_id"] == "ancient_foundry_abyssal", "cataclysm story mismatch")
    expect(mods["mowziesmobs"]["native_story_route"]["family_number"] == 34, "mowziesmobs family must be 34")
    expect(mods["mowziesmobs"]["native_story_route"]["story_id"] == "sun_cult_frost_giant", "mowziesmobs story mismatch")

    cat_ids = mods["cataclysm"]["native_story_route"]["existing_entity_ids_in_NativeStoryRoutes"]
    mow_ids = mods["mowziesmobs"]["native_story_route"]["existing_entity_ids_in_NativeStoryRoutes"]
    expect(len(cat_ids) == len(set(cat_ids)) == 8, "cataclysm must have 8 unique entity IDs")
    expect(len(mow_ids) == len(set(mow_ids)) == 4, "mowziesmobs must have 4 unique entity IDs")

if probe_path.exists():
    src = probe_path.read_text(encoding="utf-8")
    expect('@GameTestHolder("hearthwright_runtime_probe")' in src, "Missing GameTestHolder annotation")
    expect("cataclysm:netherite_monstrosity" in src, "Missing Cataclysm boss fixture")
    expect("mowziesmobs:ferrous_wroughtnaut" in src, "Missing Mowzie boss fixture")
    expect("ancient_foundry_abyssal" in src, "Missing family 33 story assertion")
    expect("sun_cult_frost_giant" in src, "Missing family 34 story assertion")
    expect("ModList.get().isLoaded(CATACLYSM_MOD_ID)" in src, "Missing cataclysm optional-mod guard")
    expect("ModList.get().isLoaded(MOWZIE_MOD_ID)" in src, "Missing mowziesmobs optional-mod guard")
    expect("net.minecraft.client." not in src, "Forbidden client import in probe")
    expect("RuntimeDistCleaner" not in src, "Forbidden RuntimeDistCleaner leak in probe")
    expect("BedPart.FOOT == null" not in src, "Clean up ternary typo in bed placement")

# Verify NativeStoryRoutes.java itself is NOT duplicated/modified here
if routes_path.exists():
    rsrc = routes_path.read_text(encoding="utf-8")
    expect("cataclysm:netherite_monstrosity" in rsrc and "mowziesmobs:ferrous_wroughtnaut" in rsrc, "Existing NativeStoryRoutes must remain intact")

if ERRORS:
    print(f"FAILED: {len(ERRORS)} error(s) across {CHECKS} checks:")
    for e in ERRORS:
        print("  -", e)
    sys.exit(1)

print(f"OK: {CHECKS}/{CHECKS} checks passed, 1/1 JSON pin manifest valid, probe verified.")
