package dev.yucktheslime.tensurahearthwright.modules.goblin;

import java.util.Locale;

/**
 * Clean-room v0.6.2 Tensura Goblin Society hierarchy roles.
 */
public enum GoblinRole {
    COMMON("common_goblin", "Common Goblin", 18.0, 0.30, 3.0, 0.0, 0.68f, 1),
    HOBGOBLIN("hobgoblin", "Hobgoblin", 36.0, 0.28, 6.0, 4.0, 0.98f, 2),
    LEADER("goblin_leader", "Goblin Leader", 30.0, 0.31, 5.0, 2.0, 0.85f, 3),
    KING("goblin_king", "Goblin King", 80.0, 0.27, 9.0, 6.0, 1.12f, 4);

    private final String id;
    private final String displayName;
    private final double baseHealth;
    private final double baseSpeed;
    private final double baseAttack;
    private final double baseArmor;
    private final float renderScale;
    private final int hierarchyRank;

    GoblinRole(String id, String displayName, double baseHealth, double baseSpeed,
               double baseAttack, double baseArmor, float renderScale, int hierarchyRank) {
        this.id = id;
        this.displayName = displayName;
        this.baseHealth = baseHealth;
        this.baseSpeed = baseSpeed;
        this.baseAttack = baseAttack;
        this.baseArmor = baseArmor;
        this.renderScale = renderScale;
        this.hierarchyRank = hierarchyRank;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
    public double baseHealth() { return baseHealth; }
    public double baseSpeed() { return baseSpeed; }
    public double baseAttack() { return baseAttack; }
    public double baseArmor() { return baseArmor; }
    public float renderScale() { return renderScale; }
    public int hierarchyRank() { return hierarchyRank; }

    public static GoblinRole byId(String raw) {
        if (raw == null) return COMMON;
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        for (GoblinRole role : values()) {
            if (role.id.equals(norm) || role.name().toLowerCase(Locale.ROOT).equals(norm)) {
                return role;
            }
        }
        return COMMON;
    }
}
