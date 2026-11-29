package com.dmzbettervisualforms.client;

import com.dmzbettervisualforms.SsjArmorConfig;
import com.dragonminez.client.render.layer.DMZSkinLayer;
import com.dragonminez.common.config.ConfigManager;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Character;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SSJ Falso (so visual). Quando um jogador entra numa forma configurada em {@code falseForm.pairs}, sorteia (no cliente, de forma
 * deterministica pelo UUID e pelo tempo do mundo, para todos verem o mesmo) se ela aparece com a aparencia da forma falsa.
 * O {@code FormData} devolvido e uma copia da forma original em que so os campos visuais vem da forma falsa; nome, multiplicadores,
 * custos, maestria etc. ficam os da original.
 */
public final class FalseForm {

    private enum Phase {PENDING, ACTIVE, LEFT}

    /** PENDING = sorteado durante a carga, antes da forma ficar ativa; LEFT = acabou de sair (a volta ainda mostra a aparencia). */
    private record Decision(String formKey, boolean fake, Phase phase, long stamp) {
    }

    private record Merged(FormConfig.FormData fake, FormConfig.FormData merged) {
    }

    /** Campos que NAO vem da forma falsa (jogabilidade e identidade). */
    private static final Set<String> KEEP = new HashSet<>(Set.of(
            "name", "unlockOnSkillLevel", "formCombo",
            "strMultiplier", "skpMultiplier", "stmMultiplier", "defMultiplier", "vitMultiplier", "pwrMultiplier", "eneMultiplier",
            "speedMultiplier", "staminaDrainMultiplier", "energyDrain", "staminaDrain", "healthDrain",
            "otherworldTimeDrain", "otherworldTimeDrainMastered", "attackSpeed", "maxMastery", "masteryPerHitDealt",
            "masteryPerHitReceived", "passiveMasteryEveryFiveSeconds", "maxCostMultiplier", "maxStatsMultiplier",
            "formRequisite", "formRequisiteType", "levelRequisite", "sagaRequisite", "unlockOnMastery", "stackOnMastery",
            "instantTransformOnMastery", "allowFreeTransformOnMastery", "formStackable", "stackDrainMultiplier",
            "incompatibleWith", "shareMasteryWith", "shareMasteryMultiplier", "triggerItemCosts", "durationItemCosts", "mobEffects"));

    private static final Map<UUID, Decision> DECISIONS = new ConcurrentHashMap<>();
    private static final Map<FormConfig.FormData, Merged> CACHE = new IdentityHashMap<>();
    private static final Gson GSON = new Gson();

    private FalseForm() {
    }

    /** A forma visivel de {@code original} para este personagem (a propria, ou a copia com a aparencia falsa). */
    public static FormConfig.FormData apply(Character character, @Nullable StatsData stats, @Nullable FormConfig.FormData original) {
        if (stats == null) return original;
        Player player = stats.getPlayer();
        if (player != null && original == null && !DECISIONS.isEmpty() && player.level().isClientSide() && stats.getCharacter() == character) {
            // saiu da forma: a volta (destransformacao) ainda mostra a aparencia; o proximo sorteio e novo
            DECISIONS.computeIfPresent(player.getUUID(), (id, d) -> d.phase() == Phase.ACTIVE
                    ? new Decision(d.formKey(), d.fake(), Phase.LEFT, player.level().getGameTime()) : d);
        }
        if (original == null) return null;
        String fakeKey = fakeKey(character, stats, original,
                nz(character.getActiveFormGroup()).toLowerCase(Locale.ROOT), nz(character.getActiveForm()).toLowerCase(Locale.ROOT));
        if (fakeKey == null) return original;
        FormConfig.FormData fake = lookup(character, fakeKey);
        return fake == null ? original : merge(original, fake);
    }

    /**
     * Se a forma {@code group:form} deste personagem aparece agora com a aparencia de outra, devolve "grupo:forma" dessa outra; senao null.
     * Nunca vale no servidor, nas previas dos menus (criacao de personagem, V, X) nem com fusao.
     */
    @Nullable
    public static String fakeKey(Character character, @Nullable StatsData stats, @Nullable FormConfig.FormData original, String group, String form) {
        if (stats == null || DMZSkinLayer.PREVIEW_MODE) return null;
        Player player = stats.getPlayer();
        if (player == null || !player.level().isClientSide()) return null;
        if (!SsjArmorConfig.FALSE_FORM_ENABLED.get() || character.isFused()) return null;
        String formKey = group + ":" + form;
        String fakeKey = pairFor(formKey);
        if (fakeKey == null) return null;
        boolean active = formKey.equals(nz(character.getActiveFormGroup()).toLowerCase(Locale.ROOT) + ":" + nz(character.getActiveForm()).toLowerCase(Locale.ROOT));
        long now = player.level().getGameTime();

        Decision decision = DECISIONS.get(player.getUUID());
        boolean matches = decision != null && decision.formKey().equals(formKey);
        boolean usable;
        if (active) {
            usable = matches && (decision.phase() == Phase.ACTIVE
                    || (decision.phase() == Phase.PENDING && now - decision.stamp() <= 600)
                    || (decision.phase() == Phase.LEFT && now - decision.stamp() <= 40)); // queda de 1 tick (ex.: ao ativar o Kaioken) nao sorteia de novo
            if (usable && decision.phase() != Phase.ACTIVE) {
                decision = new Decision(formKey, decision.fake(), Phase.ACTIVE, now);
                DECISIONS.put(player.getUUID(), decision);
            }
        } else {
            // carga (antes de ativar) ou volta (depois de sair) da transformacao
            usable = matches && ((decision.phase() == Phase.LEFT && now - decision.stamp() <= 40)
                    || (decision.phase() == Phase.PENDING && now - decision.stamp() <= 600)
                    || decision.phase() == Phase.ACTIVE);
        }
        if (!usable) {
            if (original == null) original = lookup(character, formKey);
            if (original == null) return null;
            decision = new Decision(formKey, roll(player, character, original, group, form), active ? Phase.ACTIVE : Phase.PENDING, now);
            DECISIONS.put(player.getUUID(), decision);
        }
        return decision.fake() ? fakeKey : null;
    }

    @Nullable
    public static FormConfig.FormData lookup(Character character, String key) {
        int colon = key.indexOf(':');
        if (colon <= 0) return null;
        try {
            return ConfigManager.getForm(character.getRaceName(), key.substring(0, colon), key.substring(colon + 1));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static boolean roll(Player player, Character character, FormConfig.FormData original, String group, String form) {
        try {
            double max = original.getMaxMastery() == null || original.getMaxMastery() <= 0 ? 100.0 : original.getMaxMastery();
            double percent = character.getFormMasteries().getMastery(group, form) / max * 100.0;
            // o comeco da maestria (e o primeiro despertar) e sempre a forma comum
            if (percent < SsjArmorConfig.FALSE_FORM_COMMON_BELOW.get()) return false;
            double zero = SsjArmorConfig.FALSE_FORM_ZERO_AT_MASTERY.get();
            double chance = percent >= zero ? 0.0 : SsjArmorConfig.FALSE_FORM_MAX_CHANCE.get() * (1.0 - percent / zero);
            long bucket = player.level().getGameTime() / 100L; // 5 s: clientes com pequeno atraso chegam ao mesmo valor
            UUID id = player.getUUID();
            long seed = id.getMostSignificantBits() * 31L + id.getLeastSignificantBits() + bucket * 0x9E3779B97F4A7C15L;
            return new Random(seed).nextDouble() * 100.0 < chance;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Nullable
    private static String pairFor(String formKey) {
        for (String entry : SsjArmorConfig.FALSE_FORM_PAIRS.get()) {
            int eq = entry.indexOf('=');
            if (eq <= 0) continue;
            if (entry.substring(0, eq).trim().toLowerCase(Locale.ROOT).equals(formKey)) {
                return entry.substring(eq + 1).trim().toLowerCase(Locale.ROOT);
            }
        }
        return null;
    }

    private static synchronized FormConfig.FormData merge(FormConfig.FormData original, FormConfig.FormData fake) {
        Merged cached = CACHE.get(original);
        if (cached != null && cached.fake() == fake) return cached.merged();
        try {
            JsonObject base = GSON.toJsonTree(original).getAsJsonObject();
            JsonObject look = GSON.toJsonTree(fake).getAsJsonObject();
            Set<String> keys = new HashSet<>(base.keySet());
            keys.addAll(look.keySet());
            for (String key : keys) {
                if (KEEP.contains(key)) continue;
                JsonElement value = look.get(key);
                if (value != null) base.add(key, value);
                else base.remove(key);
            }
            FormConfig.FormData merged = GSON.fromJson(base, FormConfig.FormData.class);
            if (CACHE.size() > 64) CACHE.clear();
            CACHE.put(original, new Merged(fake, merged));
            return merged;
        } catch (RuntimeException e) {
            return original;
        }
    }

    private static String nz(@Nullable String s) {
        return s == null ? "" : s;
    }

    private static String autoProfile;
    private static boolean autoProfileDone;

    /** Primeira pasta de texturas em {@code textures/armor/} com "false" no nome (resource packs inclusos), ou null. */
    @Nullable
    public static synchronized String autoProfile() {
        if (autoProfileDone) return autoProfile;
        autoProfileDone = true;
        try {
            java.util.TreeSet<String> found = new java.util.TreeSet<>();
            var resources = net.minecraft.client.Minecraft.getInstance().getResourceManager()
                    .listResources("textures/armor", rl -> rl.getPath().endsWith(".png"));
            for (var rl : resources.keySet()) {
                String[] parts = rl.getPath().split("/");
                if (parts.length >= 4 && parts[2].toLowerCase(Locale.ROOT).contains("false")) found.add(parts[2]);
            }
            autoProfile = found.isEmpty() ? null : found.first();
        } catch (RuntimeException e) {
            autoProfile = null;
        }
        return autoProfile;
    }

    /** Chamado quando os resource packs recarregam. */
    public static synchronized void resetAuto() {
        autoProfileDone = false;
        autoProfile = null;
    }
}
