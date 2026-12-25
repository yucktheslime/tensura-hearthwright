# True Dragon models

These scripts build the ten True Dragons and nine hatchlings: `geo/<name>.geo.json`, `textures/<name>.png` and `textures/<name>_glow.png`.
They do not touch the animation files or the eggs. Bones, joints and parents come out exactly as they were, so every approved animation still fits.

## Build

Needs Python 3 with numpy, scipy, Pillow and OpenCV, and gcc for the checker.

```
python3 build.py                                  # all 19, into out/assets/tensura_hearthwright
python3 build.py elemental hatchling_elemental    # just these
python3 samebones.py out/assets/tensura_hearthwright/geo elemental hatchling_elemental
```

Copy the files from `out/` into `src/main/resources` when the checks below pass.

## Check for gaps

```
gcc -O3 -march=native -ffast-math -shared -fPIC gap.c -o gap.so -lm
./sweep.sh "$PWD/out/assets/tensura_hearthwright" /tmp/result.txt
```

`rig.py` poses a model the way GeckoLib does. `holes.py` then looks at it from 30 angles in every animation and counts the pixels where you can see the inside of the dragon.
The models before this change had about 1,500 of those per million. A good build has about 1.
`compare.py out.png <name> shots.json` draws old and new side by side with the same camera.

## How the shapes stay closed

- **One skin.** `tube()` lays rings along a path and joins them with flat pieces that meet edge to edge. Parts are not stacked boxes any more, so there are no steps and no open corners.
- **Joints.** Where two bones can turn apart, a hidden socket sits inside the opening. `SW` and `SWB` in `pack.py` hold how far each joint turns, in degrees. If a new animation bends a joint further, raise its number and rebuild.
- **Wings.** The outer sheet reaches over the inner one at the elbow and slides on it when the wing folds.
- **Scales on the back.** Each one has side walls that run down into the skin, so none of them float.
- **Bent pieces.** Minecraft only has rectangles. A piece that is not flat is two rectangles with their outline cut out of the texture.
- **Texture windows.** Every face reads a hair inside its own patch, so an edge never picks up a pixel of the patch next to it.
- **Babies** use the same shapes with their own proportions (`grow()` in `pack.py`).

Most pieces are cubes with a single face. `OptimizedDragonRenderer` skips the missing faces, so the cost is the number of faces: about 10,000 for an adult and 6,000 for a baby, the same as before.
