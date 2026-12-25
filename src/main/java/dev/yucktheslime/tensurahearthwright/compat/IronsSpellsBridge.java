package dev.yucktheslime.tensurahearthwright.compat;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Zero-static-link soft bridge into Iron's Spells 'n Spellbooks (irons_spellbooks)
 * and its optional add-on stack.
 * Uses strictly ModList.isLoaded(...) + lazy reflection so dedicated servers
 * and clients without Iron's Spells never attempt to load io.redspace.ironsspellbooks.* classes.
 *
 * Binds the 1.21.1 5-arg AbstractSpell#onCast(Level, int, LivingEntity, CastSource, MagicData) first
 * (falling back to 4-arg only if absent) and always calls MagicData#resetCastingState() in a finally block
 * so stale ICastData never leaks between casts.
 *
 * v0.2.0-rc3: supports the 11 Iron's Spells add-ons (cached once at common setup), "namespace:*"
 * wildcards in allowedSpells/deniedSpells, automatic add-on spell pool expansion from
 * SpellRegistry#getEnabledSpells(), and a deniedSpells blocklist.
 */
public final class IronsSpellsBridge {
    private static boolean initialized = false;
    private static boolean available = false;

    private static Method getSpellMethod;
    private static Method getSpellIdMethod;
    private static Method getSpellResourceMethod;
    private static Method getEnabledSpellsMethod;
    private static boolean enabledSpellsLookupFailed = false;
    private static Method spellOnCast5Method;
    private static Method spellOnCast4Method;
    private static Constructor<?> magicDataMobCtor;
    private static Method magicDataResetCastingStateMethod;
    private static Object castSourceMob;
    private static final Set<String> WARNED_UNRECOGNIZED_SPELLS = ConcurrentHashMap.newKeySet();

    /**
     * The 11 supported Iron's Spells add-ons: canonical mod id -> alias mod ids that some releases declare.
     * Reliquified Iron's Spells 'n Spellbooks 0.2.8 declares modId "reliquified_irons_spells_and_spellbooks".
     */
    public static final Map<String, List<String>> IRONS_ADDONS;
    static {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("cataclysm_spellbooks", List.of());
        m.put("grandsigil", List.of());
        m.put("monsters_and_spellbooks", List.of());
        m.put("fivecelestialpillars", List.of());
        m.put("somakespells", List.of());
        m.put("aether_spellbooks", List.of());
        m.put("alshanex_familiars", List.of());
        m.put("gtbcs_geomancy_plus", List.of("gtbcs_geomancy_plus_reimagined"));
        m.put("irons_apothic", List.of());
        m.put("reliquified_irons_spellbooks", List.of("reliquified_irons_spells_and_spellbooks"));
        m.put("kubejs_irons_spells", List.of());
        IRONS_ADDONS = Collections.unmodifiableMap(m);
    }

    private static volatile boolean addonsDetected = false;
    private static boolean ironsLoadedCached = false;
    private static final Map<String, Boolean> ADDON_LOADED = new LinkedHashMap<>();
    private static List<String> detectedAddons = List.of();
    /** Spell namespaces belonging to detected add-ons (mod ids + aliases, plus "kubejs" for KubeJS-defined spells). */
    private static Set<String> detectedAddonNamespaces = Set.of();

    /** Cached snapshot of enabled spells as (id, spell) — refreshed at most every ENABLED_SPELLS_TTL_MS. */
    private static List<Map.Entry<String, Object>> enabledSpellsCache = null;
    private static long enabledSpellsCacheTime = 0L;
    private static final long ENABLED_SPELLS_TTL_MS = 30_000L;

    private IronsSpellsBridge() {}

    /**
     * Caches Iron's Spells + all 11 add-on ModList flags once during FMLCommonSetupEvent and logs the stack.
     */
    public static synchronized void initAddonDetection() {
        if (addonsDetected) return;
        ModList modList = ModList.get();
        ironsLoadedCached = modList.isLoaded("irons_spellbooks");
        List<String> detected = new ArrayList<>();
        Set<String> namespaces = new LinkedHashSet<>();
        for (Map.Entry<String, List<String>> e : IRONS_ADDONS.entrySet()) {
            boolean loaded = modList.isLoaded(e.getKey());
            for (String alias : e.getValue()) {
                if (modList.isLoaded(alias)) {
                    loaded = true;
                    namespaces.add(alias);
                }
            }
            ADDON_LOADED.put(e.getKey(), loaded);
            if (loaded) {
                detected.add(e.getKey());
                namespaces.add(e.getKey());
                if ("kubejs_irons_spells".equals(e.getKey())) {
                    // KubeJS Iron's Spells registers user-defined spells, commonly under the kubejs namespace.
                    namespaces.add("kubejs");
                }
            }
        }
        detectedAddons = Collections.unmodifiableList(detected);
        detectedAddonNamespaces = Collections.unmodifiableSet(namespaces);
        addonsDetected = true;
    }

    private static void ensureAddonsDetected() {
        if (!addonsDetected) initAddonDetection();
    }

    public static List<String> getDetectedIronsAddons() {
        ensureAddonsDetected();
        return detectedAddons;
    }

    public static boolean isIronsAddonLoaded(String canonicalId) {
        ensureAddonsDetected();
        return Boolean.TRUE.equals(ADDON_LOADED.get(canonicalId));
    }

    public static void logAddonStackSummary() {
        ensureAddonsDetected();
        if (!ironsLoadedCached) {
            TensuraHearthwrightMod.LOGGER.info("[IronsSpellsBridge] Iron's Spells 'n Spellbooks not installed; companion casting bridge and add-on stack idle.");
            return;
        }
        if (detectedAddons.isEmpty()) {
            TensuraHearthwrightMod.LOGGER.info("[IronsSpellsBridge] Iron's Spells 'n Spellbooks detected; Iron's Spells add-on stack: none of the 11 supported add-ons installed.");
        } else {
            TensuraHearthwrightMod.LOGGER.info("[IronsSpellsBridge] Iron's Spells 'n Spellbooks detected; Iron's Spells add-on stack ({}/11): {} (spell namespaces: {}).",
                detectedAddons.size(), String.join(", ", detectedAddons), String.join(", ", detectedAddonNamespaces));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void ensureInit() {
        if (initialized) return;
        initialized = true;
        if (!ModCompat.isIronsSpellbooksLoaded()) return;

        try {
            Class<?> spellRegistryCls = Class.forName("io.redspace.ironsspellbooks.api.registry.SpellRegistry");
            Class<?> abstractSpellCls = Class.forName("io.redspace.ironsspellbooks.api.spells.AbstractSpell");
            Class<?> magicDataCls = Class.forName("io.redspace.ironsspellbooks.api.magic.MagicData");

            getSpellMethod = spellRegistryCls.getMethod("getSpell", ResourceLocation.class);
            getSpellIdMethod = abstractSpellCls.getMethod("getSpellId");
            try {
                getSpellResourceMethod = abstractSpellCls.getMethod("getSpellResource");
            } catch (NoSuchMethodException ignored) {
                getSpellResourceMethod = null;
            }
            try {
                // Verified identical (static List<AbstractSpell> getEnabledSpells()) on 3.11.0, 3.13.0 and 3.16.5.
                getEnabledSpellsMethod = spellRegistryCls.getMethod("getEnabledSpells");
            } catch (Throwable missing) {
                getEnabledSpellsMethod = null;
            }
            magicDataMobCtor = magicDataCls.getConstructor(boolean.class);

            try {
                magicDataResetCastingStateMethod = magicDataCls.getMethod("resetCastingState");
            } catch (NoSuchMethodException ignored) {
                magicDataResetCastingStateMethod = null;
            }

            // Explicitly bind 5-arg onCast(Level, int, LivingEntity, CastSource, MagicData) first
            try {
                Class<?> castSourceCls = Class.forName("io.redspace.ironsspellbooks.api.spells.CastSource");
                spellOnCast5Method = abstractSpellCls.getMethod(
                    "onCast", Level.class, int.class, LivingEntity.class, castSourceCls, magicDataCls
                );
                castSourceMob = Enum.valueOf((Class<? extends Enum>) castSourceCls, "MOB");
            } catch (Throwable fiveArgMissing) {
                spellOnCast5Method = null;
                castSourceMob = null;
                // Fallback to 4-arg onCast(Level, int, LivingEntity, MagicData) only if 5-arg is absent
                spellOnCast4Method = abstractSpellCls.getMethod(
                    "onCast", Level.class, int.class, LivingEntity.class, magicDataCls
                );
            }

            available = (spellOnCast5Method != null || spellOnCast4Method != null);
            if (available) {
                TensuraHearthwrightMod.LOGGER.info("[IronsSpellsBridge] Bound Iron's Spells 'n Spellbooks companion casting hooks ({}-arg onCast, resetCastingState={}, getEnabledSpells={}).",
                    spellOnCast5Method != null ? 5 : 4,
                    magicDataResetCastingStateMethod != null,
                    getEnabledSpellsMethod != null);
            }
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.warn("[IronsSpellsBridge] Iron's Spells detected but reflection bind failed (skipping safely): {}", t.getMessage());
        }
    }

    public static boolean isAvailable() {
        ensureInit();
        return available;
    }

    /**
     * Attempts to cast one spell from the resolved pool (allowlist + wildcards + add-on expansion, minus blocklist),
     * picked at random, toward the target. Unrecognized spell IDs are skipped safely with a one-time warning.
     */
    public static boolean tryCastAllowedSpell(LivingEntity caster, LivingEntity target, List<? extends String> allowedSpellIds, int spellLevel) {
        ensureInit();
        if (!available || caster == null || target == null) {
            return false;
        }
        Level level = caster.level();
        if (level.isClientSide) return false;

        List<Object> pool = resolveSpellPool(allowedSpellIds);
        if (pool.isEmpty()) return false;

        // Rotate caster to face target eye position
        double dx = target.getX() - caster.getX();
        double dy = target.getEyeY() - caster.getEyeY();
        double dz = target.getZ() - caster.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yRot = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        float xRot = (float) (-(Math.atan2(dy, horiz) * (180.0 / Math.PI)));
        caster.setYRot(yRot);
        caster.setYHeadRot(yRot);
        caster.setXRot(xRot);

        List<Object> order = new ArrayList<>(pool);
        Collections.shuffle(order, new java.util.Random(caster.getRandom().nextLong()));
        for (Object spell : order) {
            Object magicData = null;
            try {
                magicData = magicDataMobCtor.newInstance(true);
                if (spellOnCast5Method != null) {
                    spellOnCast5Method.invoke(spell, level, Math.max(1, spellLevel), caster, castSourceMob, magicData);
                } else {
                    spellOnCast4Method.invoke(spell, level, Math.max(1, spellLevel), caster, magicData);
                }
                return true;
            } catch (Throwable t) {
                TensuraHearthwrightMod.LOGGER.debug("[IronsSpellsBridge] Skipped Iron's Spell {} for {}: {}", spellIdOf(spell), caster.getName().getString(), t.getMessage());
            } finally {
                if (magicData != null && magicDataResetCastingStateMethod != null) {
                    try {
                        magicDataResetCastingStateMethod.invoke(magicData);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        return false;
    }

    /**
     * Resolves the castable spell pool:
     * 1. explicit allowedSpells IDs (validated; unknown IDs warned once),
     * 2. "namespace:*" wildcards in allowedSpells (expanded from getEnabledSpells),
     * 3. if allowAddonSpells, every enabled spell from a detected add-on namespace,
     * minus anything matching deniedSpells (exact IDs or "namespace:*" wildcards).
     * If getEnabledSpells() is unavailable or fails, falls back to the explicit allowedSpells IDs only.
     */
    static List<Object> resolveSpellPool(List<? extends String> allowedSpellIds) {
        ensureAddonsDetected();
        LinkedHashMap<String, Object> pool = new LinkedHashMap<>();
        List<String> wildcards = new ArrayList<>();

        if (allowedSpellIds != null) {
            for (String rawId : allowedSpellIds) {
                if (rawId == null || rawId.isBlank()) continue;
                String id = rawId.trim().toLowerCase(Locale.ROOT);
                if (isWildcard(id)) {
                    wildcards.add(id);
                    continue;
                }
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (rl == null) {
                    warnUnknownSpellOnce(rawId);
                    continue;
                }
                Object spell = lookupSpell(rl);
                if (spell == null) {
                    warnUnknownSpellOnce(rawId);
                    continue;
                }
                pool.put(spellIdOf(spell), spell);
            }
        }

        boolean allowAddons = readBool(SuperPatchConfig.IRONS_SPELLS_ALLOW_ADDON_SPELLS, true);
        boolean needsRegistry = !wildcards.isEmpty() || (allowAddons && !detectedAddonNamespaces.isEmpty());
        List<Map.Entry<String, Object>> enabled = needsRegistry ? getEnabledSpellsSnapshot() : List.of();
        if (needsRegistry && enabled.isEmpty()) {
            // Registry enumeration unavailable: wildcards/auto-expansion are skipped, explicit IDs still work.
            for (String w : wildcards) warnWildcardUnavailableOnce(w);
        }
        for (Map.Entry<String, Object> e : enabled) {
            String id = e.getKey();
            boolean include = false;
            for (String w : wildcards) {
                if (matchesPattern(w, id)) { include = true; break; }
            }
            if (!include && allowAddons) {
                int colon = id.indexOf(':');
                String ns = colon > 0 ? id.substring(0, colon) : "minecraft";
                include = detectedAddonNamespaces.contains(ns);
            }
            if (include) pool.putIfAbsent(id, e.getValue());
        }

        List<? extends String> denied = readList(SuperPatchConfig.IRONS_SPELLS_DENIED_SPELLS);
        if (!denied.isEmpty()) {
            pool.entrySet().removeIf(en -> {
                for (String d : denied) {
                    if (d == null || d.isBlank()) continue;
                    if (matchesPattern(d.trim().toLowerCase(Locale.ROOT), en.getKey())) return true;
                }
                return false;
            });
        }
        return new ArrayList<>(pool.values());
    }


    /** A concrete registered, enabled ID. Never expands the configured add-on wildcard pool. */
    public static boolean isExactEnabled(String id) {
        ensureInit();
        if (!available || id == null || id.isBlank() || isWildcard(id) || !id.contains(":")) return false;
        var rl = ResourceLocation.tryParse(id);
        if (rl == null) return false;
        Object spell = lookupSpell(rl);
        if (spell == null || !id.equals(spellIdOf(spell))) return false;
        for (String denied : readList(SuperPatchConfig.IRONS_SPELLS_DENIED_SPELLS)) {
            if (denied != null && matchesPattern(denied.trim().toLowerCase(Locale.ROOT), id)) return false;
        }
        try { return Boolean.TRUE.equals(spell.getClass().getMethod("isEnabled").invoke(spell)); }
        catch (Throwable unavailable) { return false; }
    }

    private static List<String> exactIdCache = List.of();
    private static long exactIdCacheTime;
    public static synchronized List<String> enabledSpellIds() {
        ensureInit();
        if (!available) return List.of();
        long now=System.currentTimeMillis();
        if(now-exactIdCacheTime>=1000L||now<exactIdCacheTime){
            exactIdCache=getEnabledSpellsSnapshot().stream().map(Map.Entry::getKey)
                .filter(IronsSpellsBridge::isExactEnabled).distinct().toList();
            exactIdCacheTime=now;
        }
        return exactIdCache;
    }

    public static String spellSchool(String id) {
        if (!isExactEnabled(id)) return "";
        try {
            Object spell = lookupSpell(ResourceLocation.tryParse(id));
            Object school = spell.getClass().getMethod("getSchoolType").invoke(spell);
            return school.getClass().getMethod("getId").invoke(school).toString();
        } catch (Throwable missing) { return ""; }
    }

    /** Preserves real spell levels, conditions and the native MOB cast lifecycle. No fake player. */
    public static boolean tryCastExactSpell(LivingEntity caster, LivingEntity target, String id, int spellLevel) {
        if (caster == null || target == null || caster == target || !caster.isAlive() || !target.isAlive()
            || caster.level().isClientSide || caster.level() != target.level()
            || caster.isAlliedTo(target) || target.isAlliedTo(caster)
            || dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningEvents.isProtected(caster,target)
            || target instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())
            || !isExactEnabled(id)) return false;
        Object spell = lookupSpell(ResourceLocation.tryParse(id));
        Object data = null;
        Method finish = null;
        boolean began = false, committed = false;
        int actualLevel = 1;
        double dx = target.getX()-caster.getX(), dz = target.getZ()-caster.getZ();
        double dy = target.getEyeY()-caster.getEyeY();
        try {
            Class<?> spellClass = Class.forName("io.redspace.ironsspellbooks.api.spells.AbstractSpell");
            Class<?> dataClass = magicDataMobCtor.getDeclaringClass();
            Class<?> syncClass = Class.forName("io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData");
            Class<?> sourceClass = Class.forName("io.redspace.ironsspellbooks.api.spells.CastSource");
            String type = String.valueOf(spellClass.getMethod("getCastType").invoke(spell));
            // Continuous/recast-only spells require a persistent native casting controller.
            // Keep them in the learned ledger but never synthesize their missing tick lifecycle.
            if (!"INSTANT".equals(type) && !"LONG".equals(type)) return false;
            int min = ((Number)spellClass.getMethod("getMinLevel").invoke(spell)).intValue();
            int max = ((Number)spellClass.getMethod("getMaxLevel").invoke(spell)).intValue();
            if (min < 1 || max < min || max > 1000) return false;
            actualLevel = Math.max(min, Math.min(max, Math.max(1, Math.min(5, spellLevel))));
            int duration = Math.max(0, ((Number)spellClass.getMethod("getCastTime", int.class).invoke(spell, actualLevel)).intValue());
            float yaw = (float)(Math.atan2(dz, dx)*180/Math.PI)-90f;
            float pitch = (float)(-Math.atan2(dy, Math.hypot(dx,dz))*180/Math.PI);
            caster.setYRot(yaw); caster.setYHeadRot(yaw); caster.setXRot(pitch);
            data = magicDataMobCtor.newInstance(true);
            // 3.16.5 MagicData(true) does NOT create SyncedSpellData. Its lazy getter
            // otherwise builds the data from a null ServerPlayer. Native wizard constructor
            // explicitly binds SyncedSpellData(LivingEntity), so use the same sequence.
            dataClass.getMethod("setSyncedData", syncClass).invoke(data, syncClass.getConstructor(LivingEntity.class).newInstance(caster));
            Method precheck = spellClass.getMethod("checkPreCastConditions", Level.class,int.class,LivingEntity.class,dataClass);
            if (!Boolean.TRUE.equals(precheck.invoke(spell,caster.level(),actualLevel,caster,data))) return false;
            if (spellOnCast5Method == null || castSourceMob == null) return false;
            finish = spellClass.getMethod("onServerCastComplete", Level.class,int.class,LivingEntity.class,dataClass,boolean.class);
            if (!payNativeMagicules(caster,spellClass,spell,actualLevel)) return false;
            dataClass.getMethod("initiateCast",spellClass,int.class,int.class,sourceClass,String.class)
                .invoke(data,spell,actualLevel,duration,castSourceMob,"");
            began = true;
            spellClass.getMethod("onServerPreCast",Level.class,int.class,LivingEntity.class,dataClass)
                .invoke(spell,caster.level(),actualLevel,caster,data);
            // Entire discharge is one controller-owned action. Do not call the player pipeline,
            // which spends player mana and sends player-only packets; do not fire a second spell on exception.
            committed = true;
            spellOnCast5Method.invoke(spell,caster.level(),actualLevel,caster,castSourceMob,data);
            return true;
        } catch (Throwable err) {
            TensuraHearthwrightMod.LOGGER.debug("[IronsSpellsBridge] Exact MOB spell {} skipped: {}",id,err.toString());
            return committed;
        } finally {
            if (data != null) {
                if (began && finish != null) {
                    try { finish.invoke(spell,caster.level(),actualLevel,caster,data,!committed); }
                    catch (Throwable ignored) {}
                }
                try { if (magicDataResetCastingStateMethod != null) magicDataResetCastingStateMethod.invoke(data); }
                catch (Throwable ignored) {}
            }
        }
    }


    /** ManasMods Tensura Compat 2.0.0.0 applies only to PlayerEvent;
     * native MOB casts don't post it. Mirror the installed conversion setting once. */
    private static boolean payNativeMagicules(LivingEntity caster, Class<?> spellClass, Object spell, int level) {
        if (!ModList.get().isLoaded("tensura_iron_spells")) return true;
        try {
            Class<?> cfg = Class.forName("io.github.manasmods.tensura_iron.neoforge.IronConfig");
            Class<?> registry = Class.forName("io.github.manasmods.manascore.config.ConfigRegistry");
            Object value = registry.getMethod("getConfig",Class.class).invoke(null,cfg);
            if (value == null) return false;
            double multiplier = cfg.getField("manaConversionMultiplier").getFloat(value);
            int mana = ((Number)spellClass.getMethod("getManaCost",int.class).invoke(spell,level)).intValue();
            double cost = mana*multiplier;
            if (!Double.isFinite(cost)) return false;
            if (cost <= 0) return true;
            Class<?> helper = Class.forName("io.github.manasmods.tensura.util.EnergyHelper");
            return Boolean.FALSE.equals(helper.getMethod("isOutOfEnergy",LivingEntity.class,double.class,double.class)
                .invoke(null,caster,0d,cost));
        } catch (Throwable missing) {
            return false; // fail closed while installed; never silently bypass cost.
        }
    }

    private static boolean isWildcard(String pattern) {
        return pattern.equals("*") || pattern.equals("*:*") || pattern.endsWith(":*");
    }

    private static boolean matchesPattern(String pattern, String spellId) {
        if (pattern.equals("*") || pattern.equals("*:*")) return true;
        if (pattern.endsWith(":*")) {
            String ns = pattern.substring(0, pattern.length() - 2);
            return spellId.startsWith(ns + ":");
        }
        return pattern.equals(spellId);
    }

    private static Object lookupSpell(ResourceLocation rl) {
        try {
            Object spell = getSpellMethod.invoke(null, rl);
            if (spell == null) return null;
            String id = spellIdOf(spell);
            if (id == null || "irons_spellbooks:none".equals(id)) {
                return null;
            }
            return spell;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String spellIdOf(Object spell) {
        try {
            if (getSpellResourceMethod != null) {
                Object rl = getSpellResourceMethod.invoke(spell);
                if (rl != null) return rl.toString().toLowerCase(Locale.ROOT);
            }
            Object id = getSpellIdMethod.invoke(spell);
            return id == null ? null : id.toString().toLowerCase(Locale.ROOT);
        } catch (Throwable t) {
            return null;
        }
    }

    private static synchronized List<Map.Entry<String, Object>> getEnabledSpellsSnapshot() {
        long now = System.currentTimeMillis();
        if (enabledSpellsCache != null && now - enabledSpellsCacheTime < ENABLED_SPELLS_TTL_MS) {
            return enabledSpellsCache;
        }
        List<Map.Entry<String, Object>> out = new ArrayList<>();
        if (getEnabledSpellsMethod != null && !enabledSpellsLookupFailed) {
            try {
                Object result = getEnabledSpellsMethod.invoke(null);
                if (result instanceof Collection<?> c) {
                    for (Object spell : c) {
                        if (spell == null) continue;
                        String id = spellIdOf(spell);
                        if (id == null || id.equals("irons_spellbooks:none")) continue;
                        out.add(Map.entry(id, spell));
                    }
                } else if (result != null && result.getClass().isArray()) {
                    int len = java.lang.reflect.Array.getLength(result);
                    for (int i = 0; i < len; i++) {
                        Object spell = java.lang.reflect.Array.get(result, i);
                        if (spell == null) continue;
                        String id = spellIdOf(spell);
                        if (id == null || id.equals("irons_spellbooks:none")) continue;
                        out.add(Map.entry(id, spell));
                    }
                }
            } catch (Throwable t) {
                enabledSpellsLookupFailed = true;
                TensuraHearthwrightMod.LOGGER.warn("[IronsSpellsBridge] SpellRegistry#getEnabledSpells() unavailable on this Iron's Spells version ({}); falling back to explicit allowedSpells IDs.", t.toString());
            }
        }
        enabledSpellsCache = Collections.unmodifiableList(out);
        enabledSpellsCacheTime = now;
        return enabledSpellsCache;
    }

    private static boolean readBool(net.neoforged.neoforge.common.ModConfigSpec.BooleanValue v, boolean fallback) {
        try {
            return v.get();
        } catch (RuntimeException notLoaded) {
            return fallback;
        }
    }

    private static List<? extends String> readList(net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<List<? extends String>> v) {
        try {
            List<? extends String> l = v.get();
            return l == null ? List.of() : l;
        } catch (RuntimeException notLoaded) {
            return List.of();
        }
    }

    private static void warnUnknownSpellOnce(String spellId) {
        if (WARNED_UNRECOGNIZED_SPELLS.add(spellId)) {
            TensuraHearthwrightMod.LOGGER.warn("[IronsSpellsBridge] Unrecognized Iron's Spell ID '{}' in config — skipping safely.", spellId);
        }
    }

    private static void warnWildcardUnavailableOnce(String pattern) {
        if (WARNED_UNRECOGNIZED_SPELLS.add("wildcard-unavailable:" + pattern)) {
            TensuraHearthwrightMod.LOGGER.warn("[IronsSpellsBridge] Wildcard '{}' could not be expanded (no enabled spells enumerable) — using explicit allowedSpells IDs only.", pattern);
        }
    }
}
