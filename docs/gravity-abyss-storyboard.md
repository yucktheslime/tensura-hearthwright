# Gravity Abyss storyboard

Boss-buster cinematic for the fourth dark-family hold (`MULTIPLEX_MAGIC`). This is an authored in-game sequence: composed shots, anticipation, sequential reveal, dramatic pause, then the wound. It is not a camera tour of ordinary gameplay.

Server damage timing stays on the V51 clock. Cancelling the camera never changes damage, magicules, or hit results.

Clock zero is the descent cue. One tick is 1/20 second.

## Safety

- Start in normal control. Ease into the first shot.
- Caster only. Other players keep their own cameras.
- No camera-entity swap, no spectator, no teleport. Player position stays put.
- Camera collision clips against loaded blocks from the caster’s eye.
- Cancel: sneak skip, `/diablocinema skip` or `off`, movement, perspective change, screen, death, displacement, obstruction.
- Multiplayer: remote observers see world VFX only.
- Return control immediately when the last shot ends or any cancel fires.
- Reduced-flash / low screen-effect settings skip the detached camera.

## Shots

| Shot | Ticks | Hold | Frame | Beat |
|---|---|---|---|---|
| 0. Enter | 0–8 | Ease from the player eye | Caster and raised origin | Leave gameplay view without a jump |
| 1. Caster and mirror | 8–28 | Hold, small drift only | Side three-quarter. Caster feet and rear mirror both in frame. Mirror clears the ground | Anticipation. The mirror is the first object |
| 2. Arrow seal | 30–56 | Hold after a short ease | Closer side shot of the independent seal in front of the caster | Second object. Not the mirror, not a bow |
| 3. Well reveal | 60–74 | Hold | Wider frame. Well sits elevated in front of the target, not in the dirt | Third object. Target still fully visible |
| 4. Arrow flight | 74–96 | Follow | Arrow leaves its seal and enters the well | Loading reads before flight |
| 5. Pause | 96–100 | Hold on well and target | Almost still | Dramatic pause. Four ticks of quiet before the hit |
| 6. Beam | 100–112 | Hold, slight settle | Huge opaque black beam angled down through the entire target | The finisher. Target body stays readable |
| 7. Silence | 112–142 | Hold on the target | Same framing, little motion | Quiet beat. No new seal spam |
| 8. Wound | 142–176 | Hold, slight pull to show the whole body | Black streams and crimson bloom on survivors, scaled to the victim | Bleeding, blindness, paralysis stay on the native wound |
| 9. Return | 176–192 | Ease back to the original eye | Gameplay camera | Control returns at once |

Letterbox and the Gravity Abyss title run for the local caster while the shot is live. Sneak still skips.

## What V50/V51 got wrong

The old track moved the camera from tick 0 to 130 and then gave control back. The wound starts at tick 142. IMPACT also cancelled the shot. The result was a moving view of seals, then ordinary gameplay before the bloom. Tests passing camera restore did not make that a cutscene.

## Implementation map

- Story clock and shot marks: `GravityAbyssCameraTimeline`
- Client adapter, collision, cancel, restore: `CrossReverieCinematics`
- World staging: `DiabloFluidScenes.darkFamilyScene` for `MULTIPLEX_MAGIC`
- Wound: `DiabloHitScenes` multiplex case, delay 42, lifetime 170
- Audio: existing gravity abyss charge / release / impact clips, with the silence beat left quiet
