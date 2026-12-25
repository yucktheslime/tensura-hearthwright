"""build.py [name ...] : builds dragons into out/ (all 19 when no name is given). hatchling_<name> is the baby.
Models and textures only. The animation files in the mod are approved and are not touched by this."""
import os,sys,time
names=sys.argv[1:] or [p+n for p in('','hatchling_') for n in 'base storm frost scorch elemental chaos elemental_wind elemental_earth elemental_sky elemental_water'.split() if p+n!='hatchling_base']
sys.argv=sys.argv[:1]; t=time.time()
import water,pack
R=os.path.dirname(os.path.abspath(__file__))+'/out/assets/tensura_hearthwright'; pack.ROOT=R
for d in('geo','textures'): os.makedirs(f'{R}/{d}',exist_ok=True)
for v in names:
    b=v.startswith('hatchling_'); pack.save(v,*(pack.make(v[10:],True,pack.S_BABY) if b else pack.make(v)),('geometry.hearthwright.'+v if b else 'geometry.hearthwright.chaos' if v=='chaos' else f'geometry.hearthwright.true_dragon_{v}'))
print(round(time.time()-t,1),'s')
