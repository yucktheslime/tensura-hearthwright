package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.boss.PactPath;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendComponent;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.neoforged.neoforge.common.util.FakePlayer;

@Mod("hearthwright_runtime_probe")
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class Probe {
    public Probe(){
        // Isolated test harness only: capture the call site of any runtime sided class-load rejection.
        var logger=(org.apache.logging.log4j.core.Logger)org.apache.logging.log4j.LogManager.getLogger("net.neoforged.fml.common.asm.RuntimeDistCleaner");
        var appender=new org.apache.logging.log4j.core.appender.AbstractAppender("ProbeDistTrace",null,null,false,org.apache.logging.log4j.core.config.Property.EMPTY_ARRAY){
            @Override public void append(org.apache.logging.log4j.core.LogEvent event){
                if(event.getMessage().getFormattedMessage().contains("invalid dist"))new Exception("Probe observed sided class load: "+event.getMessage().getFormattedMessage()).printStackTrace(System.out);
            }
        };appender.start();logger.addAppender(appender);
    }

    @GameTest(template = "floor", timeoutTicks = 120)
    public static void registeredDragonRoundTrip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TrueDragonEntity dragon = ModEntities.TRUE_DRAGON.get().create(level);
        helper.assertTrue(dragon != null, "TrueDragonEntity registry creation failed");
        dragon.configureSpecies("storm", false);
        BlockPos pos = helper.absolutePos(new BlockPos(6,1,6));
        dragon.setPos(pos.getX()+0.5, pos.getY(), pos.getZ()+0.5);
        dragon.setNoAi(true);
        helper.assertTrue(level.addFreshEntity(dragon), "True Dragon could not be added to the actual ServerLevel");
        helper.assertTrue(dragon.getSpecies().equals("storm"), "Incorrect spawned lineage");
        helper.assertTrue(dragon.isMultipartEntity() && dragon.getParts().length > 0, "Missing multipart dragon");
        helper.assertTrue(dragon.getMaxHealth() > 0 && dragon.getHealth() > 0, "Invalid dragon health");
        UUID owner = UUID.randomUUID();
        helper.assertTrue(dragon.bindPact(owner, PactPath.RAISED_FROM_HATCHLING), "Pact fixture could not bind");
        UUID id = dragon.getUUID();
        float dragonWidth = dragon.getBbWidth();
        dragon.setHumanoidForm(true); // Test geometry/persistence API only, NOT legitimate transformation eligibility.
        helper.assertTrue(id.equals(dragon.getUUID()), "UUID changed on visual form projection");
        helper.assertTrue(dragon.getBbWidth() < dragonWidth, "Human form has no smaller collision width");
        CompoundTag serialized = dragon.saveWithoutId(new CompoundTag());
        TrueDragonEntity restored = ModEntities.TRUE_DRAGON.get().create(level);
        helper.assertTrue(restored != null, "Cannot create round-trip entity fixture");
        restored.load(serialized);
        helper.assertTrue(restored.getUUID().equals(id), "Persisted identity not restored");
        helper.assertTrue(restored.isHumanoidForm(), "Persisted form not restored");
        helper.assertTrue(restored.getSpecies().equals("storm"), "Persisted lineage not restored");
        helper.assertTrue(restored.ensureIdentityAttachment().ownerUuidParsed().orElseThrow().equals(owner), "Persisted pact owner lost");
        System.out.println("[HEARTHWRIGHT_RUNTIME_TEST] dragon UUID/form/pact/registration round-trip: HP=" + dragon.getMaxHealth());
        dragon.discard();
        helper.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 120)
    public static void realDeathEventAwakensNamedWeapon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var attacker = helper.spawn(EntityType.ZOMBIE, new BlockPos(6,1,6));
        attacker.setNoAi(true);
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("RuntimeProbeBlade"));
        attacker.setItemSlot(EquipmentSlot.MAINHAND, sword);
        for (int i=0; i<50; i++) {
            var sheep = helper.spawn(EntityType.SHEEP, new BlockPos(3,1,3));
            sheep.setNoAi(true);
            // Real damage/death processing in the game world; this exercises the actual living-death listener.
            sheep.hurt(level.damageSources().mobAttack(attacker), 1000.0f);
            helper.assertTrue(!sheep.isAlive(), "Fixture victim did not die: " + i);
            sheep.discard();
        }
        var actual = attacker.getMainHandItem();
        WeaponLegendComponent legend = actual.get(ModDataComponents.WEAPON_LEGEND.get());
        helper.assertTrue(legend != null, "No legendary component after actual 50 death events");
        helper.assertTrue(legend.kills() == 50, "Kill count not 50: " + legend.kills());
        helper.assertTrue(legend.awakened(), "Named weapon did not awaken after 50 death events");
        helper.assertTrue(actual.has(DataComponents.UNBREAKABLE), "Awakened weapon not unbreakable");
        if (Boolean.getBoolean("hearthwright.probe.expectAwaken")) {
            helper.assertTrue(legend.legendTitle().toLowerCase(java.util.Locale.ROOT).contains("sheep"), "Final victim legacy title missing");
            helper.assertTrue(actual.get(ModDataComponents.WEAPON_TRAITS.get()) != null, "Automatic major weapon traits missing");
        }
        System.out.println("[HEARTHWRIGHT_RUNTIME_TEST] actual death-event awakening count: " + legend.kills() + " title=" + legend.legendTitle());
        attacker.discard();
        helper.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 120, batch = "command_probe")
    @SuppressWarnings("removal")
    public static void registeredLegendCommand(GameTestHelper helper) {
        var level = helper.getLevel();
        var commands = level.getServer().getCommands();
        var root = commands.getDispatcher().getRoot().getChild("hearthwright");
        helper.assertTrue(root != null, "Hearthwright command root did not register");
        var legend = root.getChild("legend");
        helper.assertTrue(legend != null && legend.getChild("list") != null && legend.getChild("resurface") != null,
            "Existing legend commands missing");
        if (!Boolean.getBoolean("hearthwright.probe.expectAwaken")) {
            helper.assertTrue(legend.getChild("awaken") == null, "Unexpected command in exact baseline");
            System.out.println("[HEARTHWRIGHT_RUNTIME_TEST] baseline legend list/resurface command registration confirmed");
            helper.succeed();
            return;
        }
        helper.assertTrue(legend.getChild("awaken") != null, "New command is not registered");
        // Uses NeoForge's official server-side FakePlayer fixture, with no connection/login or account.
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RuntimeProbe"));
        boolean queued = false;
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(6,1,6));
            player.setPos(pos.getX()+0.5, pos.getY(), pos.getZ()+0.5);
            var sword = new ItemStack(Items.NETHERITE_SWORD);
            sword.set(DataComponents.CUSTOM_NAME, Component.literal("RuntimeProbeCommand"));
            player.setItemSlot(EquipmentSlot.MAINHAND, sword);
            commands.performPrefixedCommand(player.createCommandSourceStack().withPermission(4).withSuppressedOutput(),
                "hearthwright legend awaken genocide");
            var actual = player.getMainHandItem();
            var data = actual.get(ModDataComponents.WEAPON_LEGEND.get());
            helper.assertTrue(data != null && data.awakened(), "OP command did not awaken actual equipped sword");
            helper.assertTrue(actual.has(DataComponents.UNBREAKABLE), "Command sword is not unbreakable");
            helper.assertTrue(data.kills() == 0, "OP command invented combat history");
            var traits = actual.get(ModDataComponents.WEAPON_TRAITS.get());
            helper.assertTrue(traits != null && traits.traits().containsKey("genocide"), "Explicit command trait absent");
            helper.assertTrue(dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendRegistry.get(level).getAll().stream()
                .anyMatch(r -> r.legendId().equals(data.legendId())), "Command legend not persisted");
            System.out.println("[HEARTHWRIGHT_RUNTIME_TEST] registered command executed through NeoForge FakePlayer");
            // Actual Player.attack generates the real NeoForge critical-hit event.
            // Match outside a normal melee sweep, while a different mob type stays untouched.
            var first = helper.spawn(EntityType.ZOMBIE, new BlockPos(7,1,6));
            var matching = helper.spawn(EntityType.ZOMBIE, new BlockPos(2,1,2));
            var different = helper.spawn(EntityType.HUSK, new BlockPos(2,1,8));
            first.setNoAi(true); matching.setNoAi(true); different.setNoAi(true);
            first.setHealth(0.5f);
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1024.0);
            player.setSprinting(false);
            player.setOnGround(false);
            player.fallDistance = 1.0f;
            helper.assertTrue(player.getAttackStrengthScale(0.5f) > 0.9f, "Fixture attack not fully charged");
            player.attack(first);
            helper.assertTrue(!first.isAlive(), "Critical attack did not kill selected zombie");
            // The queue resolves at ServerTickEvent.Post after the death is confirmed; leave the
            // actual player and sword alive until that normal tick has elapsed.
            helper.runAfterDelay(2, () -> {
                try {
                    helper.assertTrue(!matching.isAlive(), "Genocide did not kill same-type enemy outside sweep range");
                    helper.assertTrue(different.isAlive(), "Genocide killed a different registered entity type");
                    var after = actual.get(ModDataComponents.WEAPON_LEGEND.get());
                    helper.assertTrue(after != null && after.kills() == 1, "Chain kills inflated history");
                    different.discard();
                    System.out.println("[HEARTHWRIGHT_RUNTIME_TEST] actual Player.attack critical kill and exact-type cascade verified");
                    helper.succeed();
                } finally {
                    player.remove(Entity.RemovalReason.DISCARDED);
                }
            });
            queued = true;
        } finally {
            if (!queued) player.remove(Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "floor", timeoutTicks = 120, batch = "dragon_variant_probe")
    @SuppressWarnings("removal")
    public static void genocideDistinguishesDragonVariants(GameTestHelper helper) {
        if (!Boolean.getBoolean("hearthwright.probe.expectAwaken")) {
            System.out.println("[HEARTHWRIGHT_RUNTIME_TEST] candidate-only variant test skipped for baseline");
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RuntimeProbe"));
        boolean queued = false;
        try {
            var playerPos = helper.absolutePos(new BlockPos(6,1,6));
            player.setPos(playerPos.getX()+0.5, playerPos.getY(), playerPos.getZ()+0.5);
            ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
            sword.set(DataComponents.CUSTOM_NAME, Component.literal("RuntimeProbeDragonCascade"));
            player.setItemSlot(EquipmentSlot.MAINHAND, sword);
            level.getServer().getCommands().performPrefixedCommand(
                player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "hearthwright legend awaken genocide");
            var first = spawnDragon(helper, "storm", new BlockPos(7,1,6));
            var same = spawnDragon(helper, "storm", new BlockPos(2,1,2));
            var different = spawnDragon(helper, "frost", new BlockPos(2,1,12));
            first.tick(); // initialize actual multipart positions before selecting a hittable chest.
            var part = first.getParts()[2];
            helper.assertTrue(part.isPickable(), "Dragon chest part not pickable");
            player.setPos(part.getX()+1.0, part.getY(), part.getZ());
            first.setHealth(0.1f);
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1024.0);
            player.setSprinting(false);
            player.setOnGround(false);
            player.fallDistance = 1.0f;
            helper.assertTrue(player.getAttackStrengthScale(0.5f) > 0.9f, "Dragon fixture attack not fully charged");
            player.attack(part);
            helper.assertTrue(!first.isAlive(), "Critical multipart attack did not kill the low-HP Storm dragon");
            helper.runAfterDelay(2, () -> {
                try {
                    helper.assertTrue(!same.isAlive(), "Genocide did not slay matching Storm variant");
                    helper.assertTrue(different.isAlive(), "Genocide incorrectly slew Frost variant sharing the same entity ID");
                    helper.assertTrue(player.getMainHandItem().get(ModDataComponents.WEAPON_LEGEND.get()).kills() == 1, "Dragon chain inflated kill history");
                    System.out.println("[HEARTHWRIGHT_RUNTIME_TEST] real Storm multipart critical-kill cascade distinguished other variant");
                    helper.succeed();
                } finally {
                    first.discard(); same.discard(); different.discard();
                    player.remove(Entity.RemovalReason.DISCARDED);
                }
            });
            queued = true;
        } finally {
            if (!queued) player.remove(Entity.RemovalReason.DISCARDED);
        }
    }

    private static TrueDragonEntity spawnDragon(GameTestHelper helper, String species, BlockPos relative) {
        var level = helper.getLevel();
        var dragon = ModEntities.TRUE_DRAGON.get().create(level);
        helper.assertTrue(dragon != null, "Could not construct dragon fixture " + species);
        dragon.configureSpecies(species, false);
        BlockPos pos = helper.absolutePos(relative);
        dragon.setPos(pos.getX()+0.5, pos.getY(), pos.getZ()+0.5);
        dragon.setNoAi(true);
        dragon.setNoGravity(true);
        helper.assertTrue(level.addFreshEntity(dragon), "Could not add dragon fixture " + species);
        return dragon;
    }
}
