package com.dmzbettervisualforms.client;

import com.dmzbettervisualforms.SsjArmorConfig;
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

    private record Decision(String formKey, boolean fake) {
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
        if (player == null || !player.level().isClientSide()) return original; // so o cliente; o servidor nunca muda
        if (original == null) {
            if (!DECISIONS.isEmpty()) DECISIONS.remove(player.getUUID()); // saiu da forma: o proximo sorteio e novo
            return original;
        }
        if (!SsjArmorConfig.FALSE_FORM_ENABLED.get() || character.isFused()) return original;

        String group = nz(character.getActiveFormGroup()).toLowerCase(Locale.ROOT);
        String form = nz(character.getActiveForm()).toLowerCase(Locale.ROOT);
        String fakeKey = pairFor(group + ":" + form);
        if (fakeKey == null) return original;

        String formKey = group + ":" + form;
        Decision decision = DECISIONS.get(player.getUUID());
        if (decision == null || !decision.formKey().equals(formKey)) {
            decision = new Decision(formKey, roll(player, character, original, group, form));
            DECISIONS.put(player.getUUID(), decision);
        }
        if (!decision.fake()) return original;

        int colon = fakeKey.indexOf(':');
        if (colon <= 0) return original;
        FormConfig.FormData fake;
        try {
            fake = ConfigManager.getForm(character.getRaceName(), fakeKey.substring(0, colon), fakeKey.substring(colon + 1));
        } catch (RuntimeException e) {
            return original;
        }
        return fake == null ? original : merge(original, fake);
    }

    private static boolean roll(Player player, Character character, FormConfig.FormData original, String group, String form) {
        try {
            // o primeiro despertar (sem maestria registrada ainda) e sempre a forma comum
            if (!character.getFormMasteries().entries().containsKey(group + ":" + form)) return false;
            double max = original.getMaxMastery() == null || original.getMaxMastery() <= 0 ? 100.0 : original.getMaxMastery();
            double percent = character.getFormMasteries().getMastery(group, form) / max * 100.0;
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
}
