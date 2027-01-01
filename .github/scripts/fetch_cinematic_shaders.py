"""Pinned, client-only showcase dependencies; no third-party code bundled in the mod."""
import hashlib, pathlib, urllib.request, sys, zipfile
base=pathlib.Path(sys.argv[1])
pins=[
 ("mods/iris-neoforge-1.8.12+mc1.21.1.jar","https://cdn.modrinth.com/data/YL57xq9U/versions/t3ruzodq/iris-neoforge-1.8.12%2Bmc1.21.1.jar","57b8026a3c3c433cf6123d63dc6ce7e11f6d480a72926370db1fc7f2b06059bc16a753ecd7e7af659c19e90b592103196b0e89585ce4f0744a4ca433f59bcf1a"),
 ("mods/sodium-neoforge-0.6.13+mc1.21.1.jar","https://cdn.modrinth.com/data/AANobbMI/versions/Pb3OXVqC/sodium-neoforge-0.6.13%2Bmc1.21.1.jar","ce58f34d05d96c0a109a5cea23c741f6bdb2e6be31fc087c5989274cefca5f10ba0c08c62083cf554a51f2c7667bf46e4164383f675c844e77633aef2659996b"),
 ("shaderpacks/MakeUp-UltraFast-9.6b.zip","https://cdn.modrinth.com/data/izsIPI7a/versions/lmC9ppNR/MakeUp-UltraFast-9.6b.zip","a44b5d1fc74d62aae61b91c76ee84d2213547586b79119ab84926b78e30cafd01ed7ded3451f478fd1634f2e7026e839b828a4eb197ccf4408f599d23dc2dce4")
]
for path,url,sha in pins:
    p=base/path
    p.parent.mkdir(parents=True,exist_ok=True)
    data=urllib.request.urlopen(urllib.request.Request(url,headers={"User-Agent":"Hearthwright cinematic showcase"}),timeout=120).read()
    if hashlib.sha512(data).hexdigest()!=sha: raise RuntimeError("Hash mismatch: "+path)
    p.write_bytes(data)
    print("Verified",path,flush=True)
# Local-only grading variant. Preserve the original download and all license files.
original=base/"shaderpacks/MakeUp-UltraFast-9.6b.zip"
derived=base/"shaderpacks/MakeUp-UltraFast-9.6b-Hearthwright-Cinematic.zip"
patches={
 "shaders/common/composite1_fragment.glsl": (
   "blockColor.rgb += bloom;",
   "blockColor.rgb += bloom * 0.24;"),
 "shaders/common/final_fragment.glsl": (
   "blockColor *= vec3(exposure);",
   """blockColor *= vec3(exposure);
    // Hue-preserving highlight shoulder: retain purple, crimson and blue
    // emissive spell detail while letting genuinely white magic remain white.
    float peak = max(max(blockColor.r, blockColor.g), blockColor.b);
    float min_channel = min(min(blockColor.r, blockColor.g), blockColor.b);
    float neutral = smoothstep(0.50, 0.82, min_channel / max(0.001, peak)) * smoothstep(0.8, 2.0, peak);
    blockColor = mix(blockColor, vec3(peak), neutral * 0.72);
    if (peak > 1.25) {
        float shoulder = 1.25 + 0.55 * (1.0 - exp(-(peak - 1.25) * 0.65));
        blockColor *= shoulder / peak;
    }"""),
}
with zipfile.ZipFile(original) as src, zipfile.ZipFile(derived,"w",compression=zipfile.ZIP_DEFLATED) as dst:
    for entry in src.infolist():
        data=src.read(entry)
        if entry.filename in patches:
            old,new=patches[entry.filename]
            text=data.decode("utf-8")
            if text.count(old)!=1: raise RuntimeError("Unexpected shader source: "+entry.filename)
            data=text.replace(old,new).encode("utf-8")
        dst.writestr(entry,data)
print("Local cinematic grading variant created",flush=True)
(base/"config").mkdir(exist_ok=True)
(base/"config/iris.properties").write_text("enableShaders=true\nshaderPack=MakeUp-UltraFast-9.6b-Hearthwright-Cinematic.zip\n")
# Conservative software-renderer profile with genuine shadows, bloom, water, godrays.
(base/"shaderpacks/MakeUp-UltraFast-9.6b-Hearthwright-Cinematic.zip.txt").write_text("SHADOW_CASTING=true\nSHADOW_QTY_SLIDER=1\nSHADOW_DISTANCE_SLIDER=0\nBLOOM=true\nBLOOM_SAMPLES=3.0\nV_CLOUDS=0\nCLOUD_REFLECTION=false\nREFLECTION_SLIDER=1\nAO=1\nAOSTEPS=3\nAA_TYPE=1\nVOL_LIGHT=1\nCOLORED_SHADOW=false\nMOTION_BLUR=false\nDOF=false\nNIGHT_BRIGHT=0.70\nCOLOR_SCHEME=1\n")
