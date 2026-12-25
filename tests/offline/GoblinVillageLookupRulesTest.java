import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinVillageLookupRules;

public final class GoblinVillageLookupRulesTest {
    private static int checks;
    private static void check(boolean v) { checks++; if (!v) throw new AssertionError("check " + checks); }
    public static void main(String[] args) {
        for (String variant : new String[]{"acacia","birch","jungle","oak","palm","spruce","custom_variant"}) {
            check(GoblinVillageLookupRules.isGoblinVillage("tensura", "villages/goblin_village/" + variant));
            check(!GoblinVillageLookupRules.isGoblinVillage("minecraft", "villages/goblin_village/" + variant));
        }
        for (String wrong : new String[]{"villages/goblin_village", "villages/goblin_village/", "villages/goblin_village_fake/oak", "other/goblin_village/oak", "goblin_village/oak", "villages/orc_village/oak", ""}) {
            check(!GoblinVillageLookupRules.isGoblinVillage("tensura", wrong));
        }
        check(!GoblinVillageLookupRules.isGoblinVillage("tensura", null));
        check(!GoblinVillageLookupRules.isGoblinVillage(null, "villages/goblin_village/oak"));
        check(GoblinVillageLookupRules.distanceSquared(0, 0, -3,-3,3,3) == 0);
        check(GoblinVillageLookupRules.distanceSquared(3, 3, -3,-3,3,3) == 0);
        check(GoblinVillageLookupRules.distanceSquared(-3,-3,-3,-3,3,3) == 0);
        check(GoblinVillageLookupRules.distanceSquared(-4, 5,-3,-3,3,3) == 5);
        check(GoblinVillageLookupRules.distanceSquared(13,3,-3,-3,3,3) == 100);
        for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) {
            long expected = (long)Math.pow(Math.max(0,Math.abs(x)-3), 2) + (long)Math.pow(Math.max(0,Math.abs(z)-3), 2);
            check(GoblinVillageLookupRules.distanceSquared(x,z,-3,-3,3,3)==expected);
        }
        String existing = GoblinVillageLookupRules.villageKey("tensura", "villages/goblin_village/oak", -7, 15);
        check(existing.equals("tensura:villages/goblin_village/oak@-7,15"));
        check(!existing.equals(GoblinVillageLookupRules.villageKey("tensura", "villages/goblin_village/oak", -8, 15)));
        check(!existing.equals(GoblinVillageLookupRules.villageKey("tensura", "villages/goblin_village/palm", -7, 15)));
        System.out.println("GoblinVillageLookupRulesTest passed " + checks + " assertions");
    }
}
