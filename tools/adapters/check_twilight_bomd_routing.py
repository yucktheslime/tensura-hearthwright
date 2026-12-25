#!/usr/bin/env python3
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
ERRORS = []
CHECKS = 0

def expect(cond, msg):
    global CHECKS
    CHECKS += 1
    if not cond:
        ERRORS.append(msg)

pins_path = ROOT / "tools/stories/adapters/twilight_bomd_pins.json"
probe_path = ROOT / "verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/MirrorBreachBossRoutingProbe.java"

expect(pins_path.exists(), f"Missing pins JSON: {pins_path}")
expect(probe_path.exists(), f"Missing probe Java: {probe_path}")

if pins_path.exists():
    data = json.loads(pins_path.read_text(encoding="utf-8"))
    expect(data.get("minecraft_version") == "1.21.1", "MC version must be 1.21.1")
    expect(data.get("loader") == "neoforge", "Loader must be neoforge")
    mods = {m["mod_id"]: m for m in data.get("mods", [])}
    expect(set(mods.keys()) == {"twilightforest", "bosses_of_mass_destruction"}, "Expected twilightforest and bosses_of_mass_destruction")

    tf = mods["twilightforest"]
    expect(tf["version"] == "4.8.3345", "TF version must be 4.8.3345")
    expect(tf["curseforge"]["project_id"] == 227639, "TF CF project_id mismatch")
    expect(tf["curseforge"]["file_id"] == 7797302, "TF CF file_id mismatch")
    expect(tf["sha256"] == "UNVERIFIED_OFFLINE", "TF SHA-256 must stay UNVERIFIED_OFFLINE")
    expect(tf["modrinth"]["status"] == "UNVERIFIED_OFFLINE", "Official TF Modrinth must be UNVERIFIED_OFFLINE")
    expect(tf["native_story_route"]["family_number"] == 36, "TF family must be 36")
    expect(tf["native_story_route"]["story_id"] == "twilight_mirror_breach", "TF story mismatch")
    tf_ids = tf["native_story_route"]["existing_entity_ids_in_NativeStoryRoutes"]
    expect(len(tf_ids) == len(set(tf_ids)) == 8, "TF must have 8 unique entity IDs")

    bomd = mods["bosses_of_mass_destruction"]
    expect(bomd["version"] == "1.3.3", "BOMD version must be 1.3.3")
    expect(bomd["curseforge"]["project_id"] == 941573, "BOMD CF project_id mismatch")
    expect(bomd["curseforge"]["file_id"] == 8448640, "BOMD CF file_id mismatch")
    expect(bomd["modrinth"]["version_id"] == "snhDYBxP", "BOMD Modrinth version_id mismatch")
    expect(bomd["modrinth"]["size_bytes"] == 1952017, "BOMD byte size mismatch")
    expect(len(bomd["modrinth"]["sha1"]) == 40, "BOMD SHA-1 length mismatch")
    expect(len(bomd["modrinth"]["sha512"]) == 128, "BOMD SHA-512 length mismatch")
    expect(bomd["sha256"] == "UNVERIFIED_OFFLINE", "BOMD SHA-256 must stay UNVERIFIED_OFFLINE")
    dep_slugs = {d["slug"] for d in bomd["required_dependencies"]}
    expect(dep_slugs == {"geckolib", "cloth-config", "cerbons-api"}, f"BOMD deps mismatch: {dep_slugs}")
    expect(bomd["native_story_route"]["family_number"] == 36, "BOMD family must be 36")
    expect(bomd["native_story_route"]["story_id"] == "twilight_mirror_breach", "BOMD story mismatch")
    bomd_ids = bomd["native_story_route"]["existing_entity_ids_in_NativeStoryRoutes"]
    expect(len(bomd_ids) == len(set(bomd_ids)) == 4, "BOMD must have 4 unique entity IDs")

if probe_path.exists():
    src = probe_path.read_text(encoding="utf-8")
    expect('@GameTestHolder("hearthwright_runtime_probe")' in src, "Missing GameTestHolder annotation")
    expect("class MirrorBreachBossRoutingProbe" in src, "Must use separate class name MirrorBreachBossRoutingProbe")
    expect("twilightforest:naga" in src, "Missing safe TF boss fixture")
    expect("bosses_of_mass_destruction:lich" in src, "Missing safe BOMD boss fixture")
    expect("twilight_mirror_breach" in src, "Missing family 36 story assertion")
    expect("ModList.get().isLoaded(TF_MOD_ID)" in src, "Missing TF optional-mod guard")
    expect("ModList.get().isLoaded(BOMD_MOD_ID)" in src, "Missing BOMD optional-mod guard")
    expect("net.minecraft.client." not in src, "Forbidden client import in probe")
    expect("RuntimeDistCleaner" not in src, "Forbidden RuntimeDistCleaner leak in probe")

if ERRORS:
    print(f"FAILED: {len(ERRORS)} error(s) across {CHECKS} checks:")
    for e in ERRORS:
        print("  -", e)
    sys.exit(1)

print(f"OK: {CHECKS}/{CHECKS} checks passed, 1/1 JSON pin manifest valid, probe verified.")
