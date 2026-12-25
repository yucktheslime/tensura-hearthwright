package dev.yucktheslime.tensurahearthwright.compat.learned;

import java.util.UUID;

/** Pure server authorization primitives; external naming/cast evidence is supplied by the bridge. */
final class SpellLessonPolicy {
    private SpellLessonPolicy() {}
    static boolean matchesCommittedName(String promisedName, UUID promisedNamer, String nativeName, UUID nativeOwner) {
        return promisedName != null && !promisedName.isBlank() && promisedName.length() <= 256
            && promisedNamer != null && !promisedNamer.equals(new UUID(0L,0L))
            && promisedName.equals(nativeName) && promisedNamer.equals(nativeOwner);
    }
    static boolean acceptedPlayerSource(String source) {
        return "SPELLBOOK".equals(source) || "SCROLL".equals(source) || "SWORD".equals(source);
    }
    record CastAttempt(String spellId,String source,Object world,long startedAt) {
        boolean matches(String id,String kind,Object currentWorld,long now) {
            return spellId != null && spellId.equals(id) && acceptedPlayerSource(source) && source.equals(kind)
                && world == currentWorld && now >= startedAt && now - startedAt <= 2400L;
        }
    }
}
