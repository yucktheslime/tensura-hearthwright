"""samebones.py geo_dir names... : bones, joints and parents must be exactly those of the files in the mod, so every animation still fits"""
import json,os,sys; G=os.path.dirname(os.path.abspath(__file__))+'/../../src/main/resources/assets/tensura_hearthwright/geo/'
bad=0
for n in sys.argv[2:]:
    f=lambda d:[(b['name'],b.get('parent'),b['pivot'],b.get('rotation')) for b in json.load(open(f'{d}/{n}.geo.json'))['minecraft:geometry'][0]['bones']]; a,b=f(G),f(sys.argv[1])
    d=[(x,y) for x,y in zip(a,b) if x!=y]; bad+=len(d)+(len(a)!=len(b)); print(n,len(a),'bones','same' if a==b else ('DIFFERENT',d[:2]))
print('problems',bad)
