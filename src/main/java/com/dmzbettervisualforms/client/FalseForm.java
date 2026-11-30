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
    private static final Map<FormConfig.FormData, Map<FormConfig.FormData, FormConfig.FormData>> CACHE = new IdentityHashMap<>();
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
        Pick pick = pick(character, stats, original,
                nz(character.getActiveFormGroup()).toLowerCase(Locale.ROOT), nz(character.getActiveForm()).toLowerCase(Locale.ROOT), false);
        if (pick == null) return original;
        FormConfig.FormData fake = lookup(character, pick.key());
        return fake == null ? original : merge(original, fake, pick.keepSize());
    }

    /** A aparencia de outra forma: {@code key} = "grupo:forma" (ou so "forma"); {@code keepSize} = nao muda o tamanho do modelo. */
    public record Pick(String key, boolean keepSize) {
    }

    /** Para o cabelo (e o que mais e buscado pelo nome da forma): vale o SSJ Falso sorteado e a Tiara das Joias. */
    @Nullable
    public static String fakeKey(Character character, @Nullable StatsData stats, @Nullable FormConfig.FormData original, String group, String form) {
        Pick pick = pick(character, stats, original, group, form, false);
        return pick == null ? null : pick.key();
    }

    /** Para a roupa: so vale o SSJ Falso sorteado (a Tiara nao troca a roupa). */
    @Nullable
    public static String clothesKey(Character character, @Nullable StatsData stats, @Nullable FormConfig.FormData original, String group, String form) {
        Pick pick = pick(character, stats, original, group, form, true);
        return pick == null ? null : pick.key();
    }

    @Nullable
    public static Pick pick(Character character, @Nullable StatsData stats, @Nullable FormConfig.FormData original, String group, String form, boolean clothes) {
        if (stats == null || DMZSkinLayer.PREVIEW_MODE) return null;
        Player player = stats.getPlayer();
        if (player == null || !player.level().isClientSide() || character.isFused()) return null;
        if (!clothes && SsjArmorConfig.TIARA_ENABLED.get() && wearsTiara(player)) {
            String tiara = pairIn(SsjArmorConfig.TIARA_PAIRS.get(), group + ":" + form);
            if (tiara != null) return new Pick(normalize(character, tiara), true);
        }
        String rolled = rolledKey(character, stats, original, group, form);
        return rolled == null ? null : new Pick(normalize(character, rolled), false);
    }

    /** Sempre "grupo:forma": uma chave so com o nome da forma e resolvida procurando em todos os grupos da raca. */
    private static String normalize(Character character, String key) {
        if (key.indexOf(':') > 0) return key;
        try {
            for (var entry : ConfigManager.getAllFormsForRace(character.getRaceName()).entrySet()) {
                for (FormConfig.FormData data : entry.getValue().getForms().values()) {
                    if (data.getName() != null && data.getName().equalsIgnoreCase(key)) {
                        return entry.getKey().toLowerCase(Locale.ROOT) + ":" + key;
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // fica como esta
        }
        return key;
    }

    /** A Tiara esta equipada e a forma {@code group:form} esta em {@code tiara.pairs}? Devolve "grupo:forma" da aparencia, ou null. */
    @Nullable
    public static String tiaraKey(Character character, @Nullable StatsData stats, String group, String form) {
        if (stats == null || DMZSkinLayer.PREVIEW_MODE || !SsjArmorConfig.TIARA_ENABLED.get()) return null;
        Player player = stats.getPlayer();
        if (player == null || !player.level().isClientSide() || character.isFused() || !wearsTiara(player)) return null;
        String tiara = pairIn(SsjArmorConfig.TIARA_PAIRS.get(), group + ":" + form);
        return tiara == null ? null : normalize(character, tiara);
    }

    private static java.util.List<String> armorFolders;

    /** Pasta de texturas em {@code textures/armor/} que combina com a forma: nome igual ao da forma, ou que contem a palavra-chave dela. */
    @Nullable
    public static synchronized String profileFor(String formName) {
        if (armorFolders == null) {
            java.util.TreeSet<String> found = new java.util.TreeSet<>();
            try {
                var resources = net.minecraft.client.Minecraft.getInstance().getResourceManager()
                        .listResources("textures/armor", rl -> rl.getPath().endsWith(".png"));
                for (var rl : resources.keySet()) {
                    String[] parts = rl.getPath().split("/");
                    if (parts.length >= 4) found.add(parts[2]);
                }
            } catch (RuntimeException ignored) {
                // sem pastas
            }
            armorFolders = new java.util.ArrayList<>(found);
        }
        String name = formName.toLowerCase(Locale.ROOT);
        for (String folder : armorFolders) if (folder.equalsIgnoreCase(name)) return folder;
        String keyword = name.replace("supersaiyan", "").replace("super", "").replace("saiyan", "").replace("ssj", "");
        if (keyword.length() < 3) return null;
        for (String folder : armorFolders) if (folder.toLowerCase(Locale.ROOT).contains(keyword)) return folder;
        return null;
    }

    /** Tiara das Joias de Controle (capacete do Broly Z), inclusive como cosmetico. */
    public static boolean wearsTiara(Player player) {
        net.minecraft.world.item.ItemStack head = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        if (com.dragonminez.client.render.compat.CosmeticArmorCompat.isLoaded()) {
            net.minecraft.world.item.ItemStack cosmetic = com.dragonminez.client.render.compat.CosmeticArmorCompat
                    .getCosmeticStack(player, net.minecraft.world.entity.EquipmentSlot.HEAD);
            if (cosmetic != null) head = cosmetic;
        }
        return !head.isEmpty() && head.is(com.dragonminez.common.init.MainItems.BROLY_Z_ARMOR
                .get(net.minecraft.world.item.ArmorItem.Type.HELMET).get());
    }

    /**
     * Se a forma {@code group:form} deste personagem aparece agora com a aparencia de outra, devolve "grupo:forma" dessa outra; senao null.
     * Nunca vale no servidor, nas previas dos menus (criacao de personagem, V, X) nem com fusao.
     */
    @Nullable
    private static String rolledKey(Character character, StatsData stats, @Nullable FormConfig.FormData original, String group, String form) {
        Player player = stats.getPlayer();
        if (!SsjArmorConfig.FALSE_FORM_ENABLED.get()) return null;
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
        try {
            int colon = key.indexOf(':');
            if (colon > 0) return ConfigManager.getForm(character.getRaceName(), key.substring(0, colon), key.substring(colon + 1));
            // so o nome da forma: procura em todos os grupos da raca
            for (FormConfig group : ConfigManager.getAllFormsForRace(character.getRaceName()).values()) {
                for (FormConfig.FormData data : group.getForms().values()) {
                    if (data.getName() != null && data.getName().equalsIgnoreCase(key)) return data;
                }
            }
        } catch (RuntimeException e) {
            // sem forma
        }
        return null;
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
        return pairIn(SsjArmorConfig.FALSE_FORM_PAIRS.get(), formKey);
    }

    @Nullable
    private static String pairIn(java.util.List<? extends String> pairs, String formKey) {
        for (String entry : pairs) {
            int eq = entry.indexOf('=');
            if (eq <= 0) continue;
            if (entry.substring(0, eq).trim().toLowerCase(Locale.ROOT).equals(formKey)) {
                return entry.substring(eq + 1).trim().toLowerCase(Locale.ROOT);
            }
        }
        return null;
    }

    private static synchronized FormConfig.FormData merge(FormConfig.FormData original, FormConfig.FormData fake, boolean keepSize) {
        Map<FormConfig.FormData, FormConfig.FormData> byFake = CACHE.computeIfAbsent(original, k -> new IdentityHashMap<>());
        FormConfig.FormData cached = byFake.get(keepSize ? KEEP_SIZE_MARK : fake);
        Merged hit = keepSize ? MERGED_KEEP.get(original) : null;
        if (!keepSize && cached != null) return cached;
        if (keepSize && hit != null && hit.fake() == fake) return hit.merged();
        try {
            JsonObject base = GSON.toJsonTree(original).getAsJsonObject();
            JsonObject look = GSON.toJsonTree(fake).getAsJsonObject();
            Set<String> keys = new HashSet<>(base.keySet());
            keys.addAll(look.keySet());
            for (String key : keys) {
                if (KEEP.contains(key) || (keepSize && key.equals("modelScaling"))) continue;
                JsonElement value = look.get(key);
                if (value != null) base.add(key, value);
                else base.remove(key);
            }
            FormConfig.FormData merged = GSON.fromJson(base, FormConfig.FormData.class);
            if (CACHE.size() > 64) CACHE.clear();
            if (MERGED_KEEP.size() > 64) MERGED_KEEP.clear();
            if (keepSize) MERGED_KEEP.put(original, new Merged(fake, merged));
            else CACHE.computeIfAbsent(original, k -> new IdentityHashMap<>()).put(fake, merged);
            return merged;
        } catch (RuntimeException e) {
            return original;
        }
    }

    /** Copias que mantem o tamanho do original (Tiara). */
    private static final Map<FormConfig.FormData, Merged> MERGED_KEEP = new IdentityHashMap<>();
    private static final FormConfig.FormData KEEP_SIZE_MARK = new FormConfig.FormData();

    /** Mesma troca para uma forma da carga da transformacao (que o DMZ monta direto do config, sem passar pelo personagem). */
    @Nullable
    public static FormConfig.FormData visualFor(Character character, @Nullable StatsData stats, String group, String form, @Nullable FormConfig.FormData original) {
        if (original == null) return null;
        Pick pick = pick(character, stats, original, nz(group).toLowerCase(Locale.ROOT), nz(form).toLowerCase(Locale.ROOT), false);
        if (pick == null) return original;
        FormConfig.FormData fake = lookup(character, pick.key());
        return fake == null ? original : merge(original, fake, pick.keepSize());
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
        armorFolders = null;
    }
}
