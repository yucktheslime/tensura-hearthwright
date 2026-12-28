"""Pinned, client-only showcase dependencies; no third-party code bundled in the mod."""
import hashlib, pathlib, urllib.request, sys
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
(base/"config").mkdir(exist_ok=True)
(base/"config/iris.properties").write_text("enableShaders=true\nshaderPack=MakeUp-UltraFast-9.6b.zip\n")
# Conservative software-renderer profile with genuine shadows, bloom, water, godrays.
(base/"shaderpacks/MakeUp-UltraFast-9.6b.zip.txt").write_text("SHADOW_CASTING=true\nSHADOW_QTY_SLIDER=1\nSHADOW_DISTANCE_SLIDER=0\nBLOOM=true\nBLOOM_SAMPLES=3.0\nV_CLOUDS=0\nCLOUD_REFLECTION=false\nREFLECTION_SLIDER=1\nAO=1\nAOSTEPS=3\nAA_TYPE=1\nVOL_LIGHT=1\nCOLORED_SHADOW=false\nMOTION_BLUR=false\nDOF=false\nNIGHT_BRIGHT=0.65\nCOLOR_SCHEME=1\n")
