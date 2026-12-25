package dev.yucktheslime.tensurahearthwright.modules.boss;

/**
 * The 3 difficult pact paths for True Dragons.
 * Simple feed-to-tame shortcuts are explicitly rejected by DragonPactService.
 */
public enum PactPath {
    NONE("none", "Unbound"),
    BATTLE_DEFEAT("battle_defeat", "Trial of Combat"),
    RAISED_FROM_HATCHLING("raised_from_hatchling", "Bond of the Hatchling"),
    MAJOR_FAVOR("major_favor", "Oath of Major Favor");

    private final String id;
    private final String displayName;

    PactPath(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }

    public static PactPath fromId(String id) {
        if (id == null) return NONE;
        for (PactPath p : values()) {
            if (p.id.equalsIgnoreCase(id) || p.name().equalsIgnoreCase(id)) return p;
        }
        return NONE;
    }
}
