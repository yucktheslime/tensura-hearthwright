package dev.yucktheslime.tensurahearthwright.api;

/** What MCA Social Expansion knows about somebody a player writes to, so that an add-on can let him answer like himself. Personality is that mod's own word for it. */
public record TextContact(String name, String personality, int friendship, int romance, int trust, boolean minor, boolean family, boolean spouse) {}
