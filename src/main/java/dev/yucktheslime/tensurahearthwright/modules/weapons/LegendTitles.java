package dev.yucktheslime.tensurahearthwright.modules.weapons;

import java.util.List;
import java.util.UUID;

/**
 * The title a weapon earns the moment it awakens: what its last victim was, and what the weapon is like. "The Wither's Ruin, Ender of
 * Bloodlines". Two weapons with the same victim and power still differ, but one weapon always gets the same title. No Minecraft in here.
 */
public final class LegendTitles {
    private LegendTitles() {}

    /**
     * @param type     the last victim's entity id, or empty when an operator awakened the weapon
     * @param variant  which True Dragon it was, "ascended" for an Ice and Fire True Dragon, otherwise empty
     * @param victim   how the victim's kind is called, such as "Zombie"
     * @param personal the victim's own name when it had a famous one (a player or a True Dragon), otherwise empty
     */
    public static String of(UUID legend, String type, String variant, String victim, String personal, String power, WeaponAlignment alignment, boolean decree) {
        String nature = pick(nature(power, alignment), legend, 7);
        if (decree || victim == null || victim.isBlank()) return capital(nature) + (decree ? ", Awakened by Decree" : "");
        boolean famous = personal != null && !personal.isBlank();
        String great = great(type, variant);
        if (great != null) return famous ? possessive(personal.trim()) + " End, " + great : capital(great) + ", " + nature;
        if (famous) return "Slayer of " + personal.trim() + ", " + nature;
        String deed = switch (Math.floorMod(mix(legend, 3), 14)) {
            case 0 -> "Bane of the " + victim;
            case 1 -> "The " + possessive(victim) + " Last Sight";
            case 2 -> victim + " Reaper";
            case 3 -> "Doom of the " + victim;
            case 4 -> "The " + possessive(victim) + " End";
            case 5 -> "Grave of the " + victim;
            case 6 -> "The " + possessive(victim) + " Regret";
            case 7 -> "Nightmare of the " + victim;
            case 8 -> "The Fallen " + victim;
            case 9 -> victim + " Breaker";
            case 10 -> "Hunter of the " + victim;
            case 11 -> "The " + possessive(victim) + " Farewell";
            case 12 -> "Whisper of the " + victim;
            default -> "Sorrow of the " + victim;
        };
        return deed + ", " + nature;
    }

    /** Victims nobody forgets have words of their own. */
    static String great(String type, String variant) {
        String v = variant == null ? "" : variant;
        return switch (type == null ? "" : type) {
            case "tensura_hearthwright:true_dragon" -> switch (v) {
                case "storm" -> "the Storm's Last Thunder";
                case "frost" -> "the Death of Winter";
                case "scorch" -> "the Fire That Went Out";
                case "elemental" -> "the Unmaking of Elements";
                case "elemental_wind" -> "the Silence After the Wind";
                case "elemental_earth" -> "the Splitter of Mountains";
                case "elemental_sky" -> "the Tear in the Sky";
                case "elemental_water" -> "the Ebb of All Tides";
                case "chaos" -> "the End of Chaos";
                default -> "the Dragon's Fall";
            };
            case "iceandfire:fire_dragon" -> v.equals("ascended") ? "the Fire That Went Out" : null;
            case "iceandfire:ice_dragon" -> v.equals("ascended") ? "the Death of Winter" : null;
            case "iceandfire:lightning_dragon" -> v.equals("ascended") ? "the Storm's Last Thunder" : null;
            case "minecraft:wither" -> "the Wither's Ruin";
            case "minecraft:ender_dragon" -> "the Sunderer of the End";
            case "minecraft:warden" -> "the Silence of the Deep Dark";
            case "minecraft:elder_guardian" -> "the Drowned Temple's Grief";
            case "minecraft:ravager" -> "the Breaker of Raids";
            case "minecraft:evoker" -> "the Last Spell of the Evoker";
            case "minecraft:blaze" -> "the Snuffed Flame";
            case "minecraft:enderman" -> "the Stare Returned";
            case "minecraft:ghast" -> "the End of Weeping";
            case "minecraft:creeper" -> "the Silence Before the Blast";
            case "minecraft:witch" -> "the Spilled Cauldron";
            case "minecraft:wither_skeleton" -> "the Black Bone's Splitter";
            case "minecraft:piglin_brute" -> "the Fall of the Bastion";
            case "minecraft:shulker" -> "the Opened Shell";
            case "minecraft:phantom" -> "the Restful Night";
            case "minecraft:iron_golem" -> "the Broken Protector";
            case "minecraft:breeze" -> "the Stilled Wind";
            case "tensura_hearthwright:secondary_dragon" -> switch (v) {
                case "cave_drake" -> "the Cave Drake's Tomb";
                case "gale_wyvern" -> "the Clipped Gale";
                case "marsh_drake" -> "the Drained Marsh";
                default -> null;
            };
            case "tensura:charybdis" -> "the Fall of the Sky Tyrant";
            case "tensura:orc_disaster" -> "the End of the Great Hunger";
            case "tensura:orc_lord" -> "the Breaker of the Orc Crown";
            default -> null;
        };
    }

    private static List<String> nature(String power, WeaponAlignment alignment) {
        return switch (power == null ? "" : power) {
            case "genocide" -> List.of("Ender of Bloodlines", "Extinction's Herald", "Silencer of Hordes", "the Last Thing They Share", "the Empty Nest", "Undoer of Tribes");
            case "true_edge" -> List.of("Unmaker of Armor", "the Unstoppable Cut", "the Edge Without Mercy", "the Truth in Steel", "Scorner of Shells", "the Straight Answer");
            case "sovereign_vitality" -> List.of("Heart of the Sovereign", "the Undying Grip", "Crown of Endless Life", "the Tireless Arm", "the Unbending King", "Pulse of a Thousand Years");
            case "life_reaver" -> List.of("Drinker of Last Breaths", "the Crimson Harvest", "Thief of Heartbeats", "the Red Feast", "Reaper of Warm Blood", "the Borrowed Life");
            case "skyfall" -> List.of("Herald of Skyfall", "Swift as Falling Stars", "the Meteor's Path", "Chaser of Comets", "the Unseen Arrival", "Outrunner of Thunder");
            case "abyssal_feast" -> List.of("Maw of the Abyss", "the Bottomless Hunger", "Devourer of Magicules", "the Feast Below", "the Hole in the World", "Swallower of Spells");
            case "demon_lords_ambition" -> List.of("the Demon Lord's Ambition", "Bender of Knees", "the Weight of a Throne", "the Crown Unspoken", "Master of Lesser Things", "the Order to Kneel");
            case "law_of_collapse" -> List.of("the Law of Collapse", "Breaker of Ranks", "the Shockwave's Heart", "the Ground's Answer", "the Falling Wall", "Sentence of Ruin");
            case "stormcaller" -> List.of("Caller of Storms", "the Chain of Thunder", "Voice of the Black Cloud", "the Sky's Verdict", "Weaver of Lightning", "the Crackling Oath");
            case "winters_grasp" -> List.of("Winter's Grasp", "the Shattering Cold", "Breath of the Glacier", "the Long Night's Edge", "Keeper of Still Hearts", "the Frost That Follows");
            case "ashen_wake" -> List.of("the Ashen Wake", "Kindler of Pyres", "the Ember Road", "Bringer of the Last Fire", "the Burning Farewell", "Cinder's Crown");
            case "gravity_well" -> List.of("the Point of No Return", "Gatherer of the Lost", "the Unseen Pull", "Center of the Storm", "the Black Star's Edge", "the Closing Circle");
            case "blood_tempo" -> List.of("the Quickening Blood", "Drum of the Slaughter", "the Endless Charge", "Rhythm of War", "the Racing Heart", "the Hunt Unbroken");
            case "second_dawn" -> List.of("the Second Dawn", "the Refused Grave", "Promise of Morning", "the Light After Death", "the Sun That Returned", "Cheater of Endings");
            case "final_judgment" -> List.of("the Final Judgment", "the Headsman's Word", "Closer of Eyes", "the Verdict", "Mercy of the Quick", "the Last Bell");
            case "crimson_pact" -> List.of("the Crimson Pact", "the Thirsting Oath", "Bond of Red", "the Vampire's Envy", "the Paid Price", "the Shared Wound");
            case "plague_bearer" -> List.of("Bearer of Plagues", "the Withering Touch", "the Rot That Spreads", "the Black Harvest", "the Whispered Sickness", "the Sower of Ash");
            case "starfall" -> List.of("the Eighth Star", "Caller of Falling Skies", "the Night's Hammer", "the Wish Undone", "the Constellation's End", "the Bright Ruin");
            case "mirage" -> List.of("the Vanishing Hand", "the Blade Unseen", "Ghost of the Battlefield", "the Smoke That Kills", "the Empty Footprint", "the Forgotten Face");
            case "bulwark" -> List.of("the Living Wall", "Guardian's Resolve", "the Unbroken Gate", "Shell of the Victorious", "the Last to Fall", "Bearer of the Burden");
            case "all_seeing" -> List.of("the All-Seeing", "the Eye That Hunts", "Finder of the Hidden", "the Lantern of Truth", "Witness in the Dark", "the Unblinking");
            case "warlords_banner" -> List.of("the Warlord's Banner", "Leader of the Charge", "the Rallying Cry", "Hope of the Company", "the Army's Heart", "First Among Comrades");
            case "absolute_severance" -> List.of("the Absolute Severance", "Cutter of Fate", "the Clean Divide", "the Parting of All Things", "the Severed Thread", "the Final Line");
            case "mirror_reflection" -> List.of("the Mirror's Answer", "Returner of Harm", "the Glass Reprisal", "the Turned Blade", "the Echoed Wound", "the Unwelcome Reflection");
            case "predators_gluttony" -> List.of("the Predator's Gluttony", "Eater of the Strong", "the Growing Hunger", "the Stolen Strength", "the Beast That Learns", "the Open Jaw");
            case "shadow_step" -> List.of("the Shadow's Step", "the Space Between", "Stalker of Backs", "the Sudden Dark", "the Closed Distance", "the Night's Errand");
            case "eternal_oath" -> List.of("the Eternal Oath", "Friend of the Fallen", "the Bond Beyond Death", "the Sworn Return", "Keeper of Names", "the Promise in Iron");
            case "death_sentence" -> List.of("the Second Blow", "the Sealed Verdict", "the Name on the Blade", "the Mark of Ending", "the Last Answer", "the Closed Book");
            case "glacial_prison" -> List.of("the Frozen Cage", "Keeper of Winter", "the Still Heart", "the Silent Frost", "the Icebound Hour", "the Breath Unheard");
            case "storm_vortex" -> List.of("the Whirling Sky", "Eye of the Tempest", "the Lifted World", "the Spiral of Storms", "the Skybound Sentence", "the Howling Circle");
            case "inferno_eruption" -> List.of("Heart of the Inferno", "the Burning Crown", "the Erupting Flame", "the Red Horizon", "the Fire Unchained", "the Ember's Fury");
            case "thunder_chain" -> List.of("the Thunder's Thread", "Weaver of Arcs", "the Splintered Sky", "the Lightning Oath", "the Crackling Blade", "the Thunder Trail");
            case "void_rift" -> List.of("the Hollow Star", "the Hungry Rift", "the Unseen Abyss", "the Falling Sky", "the Gravity's Will", "the Broken Horizon");
            case "seismic_pulse" -> List.of("the Quake's Heart", "the Riven Earth", "the Stone's Verdict", "the Trembling Ground", "the Shattered Step", "the Mountain's Roar");
            case "tidal_cage" -> List.of("the Ocean's Grasp", "the Drowned Gate", "Keeper of Tides", "the Heavy Current", "the Silent Depth", "the Bound Wave");
            case "echo_strike" -> List.of("the Returning Blow", "the Double Word", "Echo of Steel", "the Blade's Answer", "the Second Thunder", "the Resonant Edge");
            case "adaptive_aegis" -> List.of("the Living Aegis", "the Unyielding Shield", "the Guard Unbroken", "the Quiet Citadel", "the Iron Refusal", "the Shelter of Steel");
            case "death_ward" -> List.of("the Refused Ending", "Keeper of Last Breath", "the Dawn Before Death", "the Grave's Denial", "the Unspent Life", "the Last Retreat");
            case "sovereign_rally" -> List.of("the Sovereign's Host", "the Rally of Names", "the Crown of Companions", "the Oath of Strength", "the Unbroken Company", "the Banner of Hope");
            case "magicule_feedback" -> List.of("the Returning Stream", "the Borrowed Flame", "the Stolen Current", "the Unspent Spark", "the Circling Power", "the Magicule Thread");
            case "world_eaters_echo" -> List.of("the World's Echo", "the Shaking Throne", "the Ruin Repeated", "the Fallen Titan's Cry", "the Eater's Voice", "the Hungry Horizon");
            case "spirit_bane" -> List.of("the Spirit's Bane", "the Astral Edge", "the Soul-Cutter", "the Phantom's End", "the Veil Unmade", "the Unseen Blade");
            case "aegis_shatter" -> List.of("the Splintered Guard", "the Shattered Aegis", "the Broken Barrier", "the Gate's Last Day", "the Shield's Ruin", "the Uncovered Heart");
            case "rulers_command" -> List.of("the Ruler's Word", "the Command to Fall", "the Crown's Voice", "the Order Unspoken", "the Fear of Kings", "the Sovereign's Decree");
            default -> switch (alignment == null ? WeaponAlignment.NEUTRAL : alignment) {
                case VALOR -> List.of("Oathkeeper", "Shield of the Weak", "Light of the Village", "the Promise Kept", "the Honest Hand", "Hope's Edge");
                case MALICE -> List.of("Calamity's Fang", "the Merciless", "Terror of Villages", "the Grave's Favorite", "the Cruel Smile", "the Curse Carried");
                case NEUTRAL -> List.of("the Fabled Relic", "Bearer of Many Scars", "the Wanderer's Tale", "the Quiet Witness", "the Patient One", "the Old Companion");
            };
        };
    }

    private static String pick(List<String> from, UUID legend, int salt) { return from.get(Math.floorMod(mix(legend, salt), from.size())); }

    /** Spreads out ids that look alike. */
    private static int mix(UUID legend, int salt) {
        long h = legend == null ? 0 : legend.getMostSignificantBits() * 31 + legend.getLeastSignificantBits();
        h = (h ^ salt) * 0x9E3779B97F4A7C15L;
        h = (h ^ h >>> 29) * 0xBF58476D1CE4E5B9L;
        return (int) (h ^ h >>> 32);
    }

    private static String possessive(String name) { return name + (name.endsWith("s") ? "'" : "'s"); }

    private static String capital(String s) { return Character.toUpperCase(s.charAt(0)) + s.substring(1); }
}
