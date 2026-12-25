import hashlib,json,pathlib,subprocess,zipfile,urllib.parse,concurrent.futures
root=pathlib.Path('.')
tool=root/'tools'; mods=root/'optional_jars'
def fetch(url,path):
    partial=path.with_suffix(path.suffix+'.partial')
    subprocess.run(['curl','--fail','-LsS','--retry','2','--connect-timeout','20','--max-time','240',url,'-o',str(partial)],check=True)
    partial.replace(path)
def stage_tool(name,url,expected=None):
    dest=tool/name
    if not dest.exists():fetch(url,dest)
    if expected is None:
        checksum=dest.with_suffix(dest.suffix+'.sha256')
        if not checksum.exists():fetch(url+'.sha256',checksum)
        expected=checksum.read_text().split()[0]
    got=hashlib.sha256(dest.read_bytes()).hexdigest()
    if got!=expected: raise RuntimeError(f'{name} SHA mismatch {got}')
    print('VERIFIED TOOL',str(dest),got,flush=True)
    return dest
def gradle():
    p=stage_tool('gradle-8.12.1-bin.zip','https://downloads.gradle.org/distributions/gradle-8.12.1-bin.zip','8d97a97984f6cbd2b85fe4c60a743440a347544bf18818048e611f5288d46c94')
    if not (tool/'gradle-8.12.1').exists():subprocess.run(['unzip','-q',str(p),'-d',str(tool)],check=True)
def jdk():
    p=stage_tool('openjdk-21.0.2_linux-x64_bin.tar.gz','https://download.java.net/java/GA/jdk21.0.2/f2283984656d49d69e91c558476027ac/13/GPL/openjdk-21.0.2_linux-x64_bin.tar.gz')
    if not (tool/'jdk21').exists():
        (tool/'jdk21').mkdir()
        subprocess.run(['tar','-xzf',str(p),'--strip-components=1','-C',str(tool/'jdk21')],check=True)
z=zipfile.ZipFile('Akashic-Hearthwright-Combat-Controls-NeoForge-1.21.1-Fixed.zip')
selected=json.loads(z.read('overrides/pack-audit/selected.json'))['selected']
ids={643695,855414,1140214,280510,535291,388172,1492763,309927,661293,619025,419699,658587,1023259,228525,348521,940057}
jobs=[(a['fileId'],a['fileName'],a['website']+'/files/'+str(a['fileId'])) for a in selected if a['projectId'] in ids]
# These official versions are not in the original manifest; user added CE during playtest.
jobs.extend([
(10404828,'IceAndFireCE-1.21.1-neoforge-2.2.3.jar','https://www.curseforge.com/minecraft/mc-mods/iceandfire-ce/files/10404828'),
(7738312,'jupiter-2.3.7-1.21.1-neoforge.jar','https://www.curseforge.com/minecraft/mc-mods/jupiter/files/7738312'),
(10400162,'uranus-3.0-1.21.1-neoforge.jar','https://www.curseforge.com/minecraft/mc-mods/uranus/files/10400162'),
])
def mod(job):
    i,n,page=job
    d=mods/n
    url='https://edge.forgecdn.net/files/'+str(i//1000)+'/'+str(i%1000)+'/'+urllib.parse.quote(n)
    if not d.exists():fetch(url,d)
    with zipfile.ZipFile(d) as zz:
        bad=zz.testzip()
        if bad:raise RuntimeError('invalid jar member '+bad)
        metadata=[n for n in ('META-INF/neoforge.mods.toml','META-INF/mods.toml','fabric.mod.json') if n in zz.namelist()]
        if not metadata: raise RuntimeError('no published mod metadata')
    rec={'fileId':i,'fileName':n,'filePage':page,'sha256':hashlib.sha256(d.read_bytes()).hexdigest(),'bytes':d.stat().st_size,'metadata':metadata}
    print('VERIFIED MOD',n,rec['sha256'],flush=True)
    return rec
records=[]; failures=[]
with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
    futs={pool.submit(gradle):'Gradle',pool.submit(jdk):'JDK'}
    futs.update({pool.submit(mod,j):j[1] for j in jobs})
    for f in concurrent.futures.as_completed(futs):
        try:
            x=f.result()
            if x: records.append(x)
        except Exception as e:
            failures.append({'item':futs[f],'error':str(e)})
            print('FAILED',futs[f],e,flush=True)
(root/'staged_mods.json').write_text(json.dumps({'mods':sorted(records,key=lambda x:x['fileName']),'failures':failures},indent=2)+'\n')
print('STAGING',len(records),'mods;',len(failures),'failures',flush=True)
