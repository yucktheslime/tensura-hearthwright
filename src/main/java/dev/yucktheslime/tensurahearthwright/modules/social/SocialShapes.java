package dev.yucktheslime.tensurahearthwright.modules.social;

import java.util.Set;

/** Who can take part like a person once it has a name and a master. Everyone may, except plain animals. No Minecraft in here. */
public final class SocialShapes {
    /** Animals keep their bond with their master, but they don't bow, chat or learn from scrolls. */
    private static final Set<String> ANIMALS = Set.of("wolf", "direwolf", "dog", "spider", "tarantula", "snake", "serpent", "boar", "pig", "bear", "bat",
        "bird", "eagle", "fish", "shark", "megalodon", "charybdis", "bee", "ant", "centipede", "beetle", "moth", "butterfly", "scorpion", "horse", "unicorn",
        "pegasus", "cow", "sheep", "goat", "rabbit", "hare", "lizard", "salamander", "toad", "frog", "worm", "caterpillar", "larva", "drake", "wyvern", "cat",
        "tiger", "lion", "fox", "turtle", "tortoise", "crab", "squid", "mosquito", "locust", "peacock", "hound");
    /** Words that say "shaped like a person" even when an animal word is in the name too. */
    private static final Set<String> PEOPLE = Set.of("man", "men", "woman", "folk", "kin", "human", "humanoid", "girl", "queen", "king", "lord", "saint", "goblin", "hobgoblin", "orc", "ogre", "kijin",
        "oni", "slime", "lizardman", "lizardmen", "dragonewt", "harpy", "daemon", "demon", "vampire", "dryad", "giant", "beastfolk", "merfolk");

    private SocialShapes() {}

    /** Takes a race or entity id such as "tensura:high_orc". */
    public static boolean joinsIn(String id) {
        if (id == null || id.isBlank()) return false;
        var addon=dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.get(id);
        if(addon!=null)return addon.body()!=dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.Body.NATIVE_BEAST;
        String[] words = id.substring(id.indexOf(':') + 1).split("[_/]");
        if (ANIMALS.contains(words[words.length - 1])) return false; // a giant ant is an ant
        boolean animal = false;
        for (String w : words) {
            if (PEOPLE.contains(w)) return true;
            if (ANIMALS.contains(w)) animal = true;
        }
        return !animal;
    }
}
