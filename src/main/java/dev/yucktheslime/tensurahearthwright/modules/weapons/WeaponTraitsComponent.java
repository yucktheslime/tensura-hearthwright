package dev.yucktheslime.tensurahearthwright.modules.weapons;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Map;
import java.util.TreeMap;

/**
 * What a legendary sword carries besides its enchantments: Hearthwright traits with a level from 1 to 5, and the magicules stored in it. This is
 * only the record that is saved and shown. What a trait does belongs to the trait system, which writes it. Apotheosis affixes are never touched.
 */
public record WeaponTraitsComponent(Map<String, Integer> traits, double magicules, double capacity) {
    public static final int MAX_LEVEL = 5, MAX_TRAITS = 6;
    public static final double MAX_CAPACITY = 100_000.0;
    public static final WeaponTraitsComponent EMPTY = new WeaponTraitsComponent(Map.of(), 0, 0);

    public WeaponTraitsComponent {
        Map<String, Integer> clean = new TreeMap<>();
        if (traits != null) traits.entrySet().stream().filter(e -> e.getKey()!=null)
            .sorted(Map.Entry.comparingByKey()).forEach(e -> {
            String id=e.getKey(); Integer level=e.getValue();
            if (id != null && id.matches("[a-z_]{1,40}") && level != null && level > 0 && clean.size() < MAX_TRAITS) clean.put(id, Math.min(MAX_LEVEL, level));
        });
        traits = Map.copyOf(clean);
        capacity = Double.isFinite(capacity) ? Math.max(0, Math.min(MAX_CAPACITY,capacity)) : 0;
        magicules = Double.isFinite(magicules) ? Math.max(0, Math.min(capacity, magicules)) : 0;
    }

    public int level(String id) { return traits.getOrDefault(id,0); }
    public WeaponTraitsComponent store(double amount) { return new WeaponTraitsComponent(traits,amount,capacity); }
    public boolean isEmpty() { return traits.isEmpty() && capacity <= 0; }

    public static final Codec<WeaponTraitsComponent> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("traits", Map.of()).forGetter(WeaponTraitsComponent::traits),
        Codec.DOUBLE.optionalFieldOf("magicules", 0.0).forGetter(WeaponTraitsComponent::magicules),
        Codec.DOUBLE.optionalFieldOf("capacity", 0.0).forGetter(WeaponTraitsComponent::capacity)
    ).apply(i, WeaponTraitsComponent::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, WeaponTraitsComponent> STREAM_CODEC = StreamCodec.of(
        (b, c) -> {
            b.writeVarInt(c.traits.size());
            c.traits.forEach((id, level) -> { ByteBufCodecs.STRING_UTF8.encode(b, id); b.writeVarInt(level); });
            b.writeDouble(c.magicules);
            b.writeDouble(c.capacity);
        },
        b -> {
            int n = b.readVarInt();
            if (n < 0 || n > MAX_TRAITS) throw new io.netty.handler.codec.DecoderException("Bad trait count " + n);
            Map<String, Integer> traits = new TreeMap<>();
            for (int k = 0; k < n; k++) traits.put(ByteBufCodecs.STRING_UTF8.decode(b), b.readVarInt());
            return new WeaponTraitsComponent(traits, b.readDouble(), b.readDouble());
        });
}
