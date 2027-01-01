#!/bin/bash
# sweep.sh dir out : every dragon and baby, every animation (NAMES="a b" for some, QUICK=1 for a short test)
cd "$(dirname "$0")"; G=$PWD/../../src/main/resources/assets/tensura_hearthwright; D=$1; O=$2; : > $O; K=$(basename $O .txt)
one(){ n=$1; a=true_dragon; p=animation.true_dragon; s=1; [ $n = chaos ] && a=chaos && p=animation.chaos; [ $n = elemental_water ] && a=elemental_water; case $n in hatchling_*) a=$n; p=animation.$n; s=.21;; esac; echo "== $n"; SCALE=$s python3 holes.py $D/geo/$n.geo.json $D/textures/$n.png $G/animations/$a.animation.json $p $QUICK; }
export -f one; export G D QUICK
A="storm frost scorch elemental chaos elemental_wind elemental_earth elemental_sky elemental_water base"; for n in $A; do [ $n != base ] && A="$A hatchling_$n"; done
printf '%s\n' ${NAMES:-$A} | xargs -P2 -I{} bash -c "one {} > /tmp/${K}_{}.txt 2>&1; echo {} >> /tmp/${K}_progress.txt"
for n in ${NAMES:-$A}; do cat /tmp/${K}_$n.txt >> $O; done; echo done >> $O
