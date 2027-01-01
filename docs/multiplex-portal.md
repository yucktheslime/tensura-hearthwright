# Multiplex Magic portal

Casting Multiplex Magic opens a portal about four blocks in front of the caster. It fires nothing on its own.

- Wait window: `crossReverie.multiplexPortalSeconds` (default 6, range 1 to 9).
- Empty close: if nothing is fed in, the portal pulses once and closes, refunding 50% of the magicules spent. The cooldown still applies.
- Input: the first projectile owned by the caster that crosses the portal from front to back. Any `Projectile` entity qualifies (except a fishing hook), as does any other non-living `TraceableEntity` spell entity. Each portal takes one input.
- Copies: the original keeps its own path. Up to `crossReverie.multiplexCopies` (default 5, max 8) clones of the same entity type, with the same saved data, owner, damage and speed, leave the far side. The first homes on the aimed target and the rest on the nearest visible enemies within 16 blocks.
- Loop and cap guards: the original and every copy are tagged so they cannot feed another portal. At most 24 copies exist at once, and a copy is removed after 5 seconds.
- Void: each copy hit also applies lingering `tensura:space_elemental` damage worth 60% of the Multiplex Magic damage over 4.5 seconds, scaled by the copy share (100% for the first copy, 50% for the others).
- Black Hole Arrow: while the portal waits, Black Hole Arrow (its own mode, or Dark Arc Seek held to the second charge) can be cast through it despite the shared cooldown. Its copies are virtual homing shots that deal Black Hole Arrow damage plus void.
- Look: the original Multiplex Magic visuals. The charge and the portal use the hexagram seal, the ground pentagram sits under the caster, the portal swirls with the magenta vortex, every copy wears the black comet and purple trail, and the lingering void opens the original red and black wound on each victim.
- Camera: none while the portal waits, so the caster can aim the input. Once something is fed in, a short cutscene shows the split, follows the copies to their targets and shows the wound before returning control. Sneak skips it.
