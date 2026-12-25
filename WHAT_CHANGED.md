# What changed since tensura_hearthwright-0.6.7-rodwave-learning

Everything Claude had waiting is merged into this source. Nothing here has been compiled against Minecraft or run in game.
All Java files parse, and the new logic was tested on stand-ins.

- Water True Dragon: adult, baby, egg, sea serpent hunt, swimming, attacks. Rare egg drops at 1 in 1,000.
- Race looks: MCA-style orc (snout and ears), dragonewt men keep the lizard look with wings, women look human, wings clear the shoulders, two-layer lion mane.
- Race heights follow Tensura: Reincarnated. Orcs are about 2.4 blocks on purpose.
- Ascended Ice and Fire dragons can take human form (IafPerson, IafPersonRenderer, IafPersonPayload, two mixins).
- True Dragons change form both ways: the owner sneaks and right-clicks with an empty hand (DragonFormToggle).
- Breath sigils are back in front of the mouth and under the dragon (DragonSigil). They use the original circle_*.png sheets, plus new ones for Water and a rainbow one for Elemental. The Elemental dragon's breath cycles through the colors.
- New slime change: puddle, stretch to person height, pop (SlimeFormMorph, SlimeMorphTiming, ShapedBuffers).
- Slime villagers get one of 18 Tensura slime colors as hair the first time they load, unless already dyed.
- The Water True Dragon's special move is a tsunami (TsunamiEntity, TsunamiShape, TsunamiRenderer). It rises behind the dragon, rolls forward and sweeps people along. It changes no blocks.
- The Chaos Dragon Egg is now a world trigger (ChaosDragonEggRitualHandler, ChaosWorld). Any three deaths of anything with a boss bar, in any dimension, set it off for good. After that every Ender Dragon Egg becomes a Chaos Dragon Egg once it stands on the ground. Counts from the old ritual (per egg, within 64 blocks) are not carried over.
- Placed dragon eggs can be picked up: the keeper sneaks and right-clicks with an empty hand (DragonEggPickup). The egg keeps half its hatching progress.
- Goblin raids now start outside a nearby village and march into it (GoblinRaidMarch). Raiders fight the village men and guards, never children. A badly hurt man either runs away for two minutes or fights on and can die (GoblinRaidVictims). Raiders break glass, panes and shut wooden doors in their way, if mobGriefing allows it (GoblinRaidBreaking). A leader walks his captive to the goblin village when one is near, and she is freed there with a right-click. Otherwise the old Missing Person Poster still applies.
- Ascended Ice and Fire dragons now show the form change (shrink, sigils, person steps out, and back), walk with moving legs and punch when they hit (IafPersonRenderer, IafPerson).
- True Dragons switch form in a fight. Rod Wave's combat draft (note atkv0k20wn) is merged into TrueDragonEntity, BossTacticalBrain, BossSpellController and DragonBreathController. Added on top: 50 mana to take human form, no change while ridden or in the middle of a signature attack, room check before turning back, the target is kept, and signature attacks only hit the one they were aimed at (SignatureAttacks). Bonded dragons now defend themselves and their owner.
- Sword tooltips: story line, awakening bar, magicules, traits with Shift for details, record (WeaponLegendTooltipHandler). New saved record for traits and stored magicules: WeaponTraitsComponent, component id weapon_traits. The eight trait names are display text only; nothing gives or applies a trait yet.
- Villagers talk about learning spells (SpellTeachingTalk). Right-click a villager you named with a scroll to teach it, or with a spell book to ask what they know.
- Fixed: only the owner of the change may edit a body (yourself, operator, MCA Villager Editor in hand, family, or the namer), with a range check, a rate limit and a size limit on the packet (SyncHearthwrightBodyPayload, HearthwrightBodyData).
- Fixed: a child without a home village keeps the reputation carryover for later (DescendantReputationHandler).
- Fixed: spending magicules marks Tensura's storage as changed, which is what sends the bar to the client (TensuraBridge.spendMagicules). Check this one in game.
- Fixed: when a Goblin King dies, the strongest of his own group becomes king at once (NativeTensuraGoblinSociety).
- Works around MCA Colony Integration when it is installed: villagers it hires or returns keep their Tensura race, race parts, body sliders, height and hair color (ColonyCarryOver, CitizenRaceLayer). Rod Wave's MineColonies spawn-gate patch is not included on purpose.
- Ice and Fire dragons keep Ice and Fire's own breath, also after they ascend. Our extra beam and sigils for them are removed (IafTrueDragonBreath, IafWyvernAscension).
- A player's husband can be killed in a goblin raid. About one in three of them turns out to have lived and walks back 5 to 15 days later (GoblinRaidWidows). MCA buries and mourns him first, so the player is widowed and can marry again. If they did, he comes back as an ex-husband.
- The look editor also works on Ice and Fire people, and its preview is no longer dimmed.

Approved True Dragon, baby and egg models, textures and animations are unchanged. Only new Water files were added.
