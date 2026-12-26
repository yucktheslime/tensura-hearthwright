package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * True Dragons know what Tensura's own bosses know: they resist blows, magic and curses, cannot be hurt by their own element, heal by themselves
 * and sometimes simply are not where the blow lands. Dragons from before this learn it too. Nothing here touches how much energy they have.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class DragonSkills {
    private static final String LEARNED = "hearthwright_tensura_skills";
    private static final int VERSION = 1;
    private static final List<String> ALL = List.of("ultra_instinct", "magic_sense", "self_regeneration", "physical_attack_resistance", "magic_resistance",
        "spiritual_attack_resistance", "abnormal_condition_resistance", "pain_resistance", "paralysis_nullification");

    private DragonSkills() {}

    static List<String> of(String species) {
        List<String> skills = new ArrayList<>(ALL);
        skills.addAll(switch (species) {
            case "storm" -> List.of("electricity_nullification", "wind_attack_resistance");
            case "frost" -> List.of("cold_nullification", "water_attack_resistance");
            case "scorch" -> List.of("flame_attack_nullification", "heat_nullification");
            case "chaos" -> List.of("darkness_attack_nullification", "gravity_attack_nullification", "spatial_attack_resistance");
            case "elemental_wind", "elemental_sky" -> List.of("wind_attack_nullification");
            case "elemental_earth" -> List.of("earth_attack_nullification");
            case "elemental_water" -> List.of("water_attack_nullification");
            default -> List.of("flame_attack_resistance", "water_attack_resistance", "wind_attack_resistance", "earth_attack_resistance");
        });
        return skills;
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof TrueDragonEntity d) || d.level().isClientSide || d.tickCount % 40 != 5 || !d.isAlive()) return;
        if (!SuperPatchConfig.DRAGON_TENSURA_SKILLS.get() || !ModCompat.isTensuraLoaded() || d.getPersistentData().getInt(LEARNED) >= VERSION) return;
        d.getPersistentData().putInt(LEARNED, VERSION);
        for (String skill : of(d.getSpecies())) TensuraBridge.teach(d, skill);
        double dodge = SuperPatchConfig.DRAGON_DODGE.get() * (d.getSpecies().equals("chaos") ? 2 : 1);
        for (String kind : List.of("melee_dodge_chance", "projectile_dodge_chance"))
            BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("tensura", kind)).map(d::getAttribute).ifPresent(a -> a.setBaseValue(Math.max(a.getBaseValue(), dodge)));
    }
}
