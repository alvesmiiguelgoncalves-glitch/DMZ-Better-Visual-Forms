package com.dmzbettervisualforms.client;

import com.dmzbettervisualforms.DmzBetterVisualForms;
import com.dmzbettervisualforms.SsjArmorConfig;
import com.dmzbettervisualforms.util.StatusAccess;
import com.dragonminez.common.config.ConfigManager;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import com.dragonminez.common.stats.character.Character;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Acompanha, no cliente, quando cada jogador acabou de se transformar e liga o Estado de Aura visual
 * (ver {@code StatusMixin}). Tambem responde se os raios da forma devem aparecer.
 */
@Mod.EventBusSubscriber(modid = DmzBetterVisualForms.MOD_ID, value = Dist.CLIENT)
public final class VisualEvents {

    private static final class PlayerState {
        String key;
        String formGroup = "";
        String form = "";
        String stackGroup = "";
        String stack = "";
        long transformTick = Long.MIN_VALUE;
        long seen;
        /** Peso dos Olhos Descontrolados (0 = olho comum, 1 = descontrolado); sobe na hora e desce devagar. */
        float eyeWeight;
        long eyeChargeTick = Long.MIN_VALUE;
    }

    private static final Map<Integer, PlayerState> STATES = new HashMap<>();

    /** Aura ligada pela tecla (so o jogador local) ate este tick do mundo (Long.MAX_VALUE = ate apertar de novo). */
    private static long manualAuraUntil;
    /** A tecla ligou a aura permanente da roda de utilidades (e por isso precisa desligar a mesma ao apertar de novo). */
    private static boolean keySetPermanent;
    /** Aura desligada pela tecla enquanto a forma/stack continuar esta (a proxima transformacao mostra a aura de novo). */
    private static String suppressedKey;

    private VisualEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            STATES.clear();
            return;
        }
        long now = mc.level.getGameTime();
        for (Player player : mc.level.players()) {
            StatsProvider.get(StatsCapability.INSTANCE, player).ifPresent(stats -> update(player, stats, now));
        }
        Iterator<PlayerState> it = STATES.values().iterator();
        while (it.hasNext()) {
            if (now - it.next().seen > 200) it.remove();
        }
    }

    private static void update(Player player, StatsData stats, long now) {
        Character character = stats.getCharacter();
        if (character == null) return;

        boolean transformed = character.hasActiveForm() || character.hasActiveStackForm();
        String fg = nz(character.getActiveFormGroup());
        String f = nz(character.getActiveForm());
        String sg = nz(character.getActiveStackFormGroup());
        String st = nz(character.getActiveStackForm());
        String key = fg + "|" + f + "|" + sg + "|" + st;
        String race = nz(character.getRaceName());

        PlayerState state = STATES.get(player.getId());
        if (state == null) {
            state = new PlayerState();
            state.key = key; // quem ja entra transformado nao dispara
            STATES.put(player.getId(), state);
        } else if (!key.equals(state.key)) {
            boolean descent = isDescent(race, state, fg, f, sg, st);
            state.key = key;
            if (descent || !transformed) {
                state.transformTick = Long.MIN_VALUE; // destransformar nao liga a aura/raios temporarios
            } else {
                state.transformTick = now;
            }
        }
        state.formGroup = fg;
        state.form = f;
        state.stackGroup = sg;
        state.stack = st;
        state.seen = now;

        boolean aura = switch (SsjArmorConfig.AURA_STATE.get()) {
            case ALWAYS -> transformed;
            case TEMPORARY -> transformed && state.transformTick != Long.MIN_VALUE
                    && now - state.transformTick <= SsjArmorConfig.AURA_TEMP_SECONDS.get() * 20L;
            default -> false;
        };
        if (player == Minecraft.getInstance().player) {
            if (suppressedKey != null && !suppressedKey.equals(key)) suppressedKey = null;
            if (suppressedKey != null) aura = false;
            else if (manualAuraUntil > now) aura = true;
        }
        if (SsjArmorConfig.AURA_ON_CHARGE.get() && chargingKiAttack(stats) != null) aura = true;
        updateEyeWeight(player, stats, state, aura);
        StatusAccess access = StatusAccess.of(stats.getStatus());
        if (access != null && access.bvf$auraOverride() != aura) access.bvf$setAuraOverride(aura);
    }

    /**
     * O ataque de Ki que este jogador esta carregando agora, ou null.
     * No cliente o DMZ so sincroniza "carregando" (nao o id nem se esta segurando), entao usa o ataque selecionado,
     * como o proprio HUD de carga faz. Ao lancar, "carregando" volta a falso e a aura para.
     */
    public static com.dragonminez.common.stats.techniques.KiAttackData chargingKiAttack(StatsData stats) {
        try {
            var techniques = stats.getTechniques();
            if (techniques == null || !techniques.isTechniqueCharging()) return null;
            Object data = null;
            String id = techniques.getChargingTechniqueId();
            if (id != null && !id.isEmpty()) data = techniques.getUnlockedTechniques().get(id);
            if (data == null) data = techniques.getSelectedTechnique();
            return data instanceof com.dragonminez.common.stats.techniques.KiAttackData ki ? ki : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Tecla da aura: um aperto liga (pelo tempo de auraKeyDuration, ou ate apertar de novo) e outro desliga.
     * Com aura aparecendo por qualquer motivo (tecla, aura permanente, Estado de Aura ao Transformar) o aperto a desliga.
     */
    public static void pressAuraKey(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        StatsData stats = StatsProvider.get(StatsCapability.INSTANCE, mc.player).orElse(null);
        if (stats == null || stats.getCharacter() == null) return;
        long now = mc.level.getGameTime();
        var status = stats.getStatus();
        StatusAccess access = StatusAccess.of(status);
        boolean override = access != null && access.bvf$auraOverride();
        boolean manual = manualAuraUntil > now;

        // O tick do cliente roda na thread de render: isPermanentAura() devolveria o "true" do nosso proprio override
        // visual. Por isso o valor REAL (do servidor) e lido com o override desligado.
        boolean realPermanent = realPermanentAura(status, access);
        if (manual || keySetPermanent || realPermanent || override) {
            if (realPermanent) sendToggleAura();
            keySetPermanent = false;
            manualAuraUntil = 0;
            PlayerState state = STATES.get(mc.player.getId());
            suppressedKey = state == null ? "" : state.key;
            BvfKeys.hint(mc, "message.dmz_better_visual_forms.aura_key_off");
            return;
        }
        if (status.isChargingKi()) return; // carregando ki: a aura e do proprio carregamento
        suppressedKey = null;
        SsjArmorConfig.AuraKeyDuration duration = SsjArmorConfig.AURA_KEY_DURATION.get();
        if (duration == SsjArmorConfig.AuraKeyDuration.ALWAYS) {
            if (stats.getSkills().hasSkill("kicontrol")) {
                if (!realPermanent) sendToggleAura();
                keySetPermanent = true;
            } else {
                manualAuraUntil = Long.MAX_VALUE; // sem a habilidade, a aura fica so no visual
            }
        } else {
            manualAuraUntil = now + duration.seconds * 20L;
        }
        BvfKeys.hint(mc, "message.dmz_better_visual_forms.aura_key_on");
    }

    private static boolean realPermanentAura(com.dragonminez.common.stats.character.Status status, StatusAccess access) {
        if (access == null) return status.isPermanentAura();
        boolean was = access.bvf$auraOverride();
        access.bvf$setAuraOverride(false);
        try {
            return status.isPermanentAura();
        } finally {
            access.bvf$setAuraOverride(was);
        }
    }

    private static void sendToggleAura() {
        com.dragonminez.common.network.NetworkHandler.sendToServer(
                new com.dragonminez.common.network.C2S.ExecuteActionC2S(com.dragonminez.common.network.C2S.ExecuteActionC2S.ActionType.TOGGLE_AURA));
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }

    /** Foi uma volta (forma ou stack perdida, ou para uma forma de posicao menor no mesmo grupo)? */
    private static boolean isDescent(String race, PlayerState old, String fg, String f, String sg, String st) {
        if (!old.form.isEmpty() && f.isEmpty()) return true;
        if (!old.stack.isEmpty() && st.isEmpty()) return true;
        if (!f.isEmpty() && fg.equals(old.formGroup) && !f.equals(old.form)
                && rank(race, fg, f, false) < rank(race, old.formGroup, old.form, false)) return true;
        return !st.isEmpty() && sg.equals(old.stackGroup) && !st.equals(old.stack)
                && rank(race, sg, st, true) < rank(race, old.stackGroup, old.stack, true);
    }

    private static int rank(String race, String group, String form, boolean stack) {
        try {
            FormConfig config = stack ? ConfigManager.getStackFormGroup(group) : ConfigManager.getFormGroup(race, group);
            if (config == null) return -1;
            int index = 0;
            for (FormConfig.FormData data : config.getForms().values()) {
                if (data.getName().equalsIgnoreCase(form)) return index;
                index++;
            }
        } catch (RuntimeException ignored) {
            // sem ordem conhecida
        }
        return -1;
    }

    /** Ticks desde a ultima transformacao deste jogador, ou {@link Long#MAX_VALUE}. */
    public static long ticksSinceTransform(Player player) {
        PlayerState state = player == null ? null : STATES.get(player.getId());
        Minecraft mc = Minecraft.getInstance();
        if (state == null || state.transformTick == Long.MIN_VALUE || mc.level == null) return Long.MAX_VALUE;
        return mc.level.getGameTime() - state.transformTick;
    }

    /** Aura em uso por qualquer motivo (aura de ki, carregando, forcada, permanente ou a do Estado de Aura / tecla). */
    private static boolean auraInUse(StatsData stats) {
        var status = stats.getStatus();
        if (status.isChargingKi() || status.isAuraActive() || status.isForcedAura() || status.isPermanentAura()) return true;
        StatusAccess access = StatusAccess.of(status);
        return access != null && access.bvf$auraOverride();
    }

    private static boolean eyeAuraInUse(StatsData stats) {
        var status = stats.getStatus();
        if (status.isChargingKi() || status.isForcedAura() || status.isPermanentAura()) return true;
        // voando (Voo de busca) o DMZ liga a aura de ki, mas isso nao deve deixar os olhos descontrolados
        boolean flying = stats.getSkills().isSkillActive("fly");
        if (status.isAuraActive() && !flying) return true;
        StatusAccess access = StatusAccess.of(status);
        return access != null && access.bvf$auraOverride();
    }

    /** O contorno da forma deve aparecer para este jogador agora? (modo REDUCED: ao transformar e com aura de ki) */
    public static boolean outlineAllowed(StatsData stats) {
        if (SsjArmorConfig.OUTLINE_MODE.get() == SsjArmorConfig.OutlineMode.ALWAYS || stats == null) return true;
        if (auraInUse(stats)) return true;
        return ticksSinceTransform(stats.getPlayer()) <= SsjArmorConfig.OUTLINE_TEMP_SECONDS.get() * 20L;
    }

    private static void updateEyeWeight(Player player, StatsData stats, PlayerState state, boolean visualAura) {
        float target;
        switch (SsjArmorConfig.UNCONTROLLED_EYES.get()) {
            case ALWAYS -> target = 1.0f;
            case DISABLED -> target = 0.0f;
            default -> {
                // voar (Voo de busca) liga a aura de ki, mas isso nao deve deixar os olhos descontrolados
                boolean hold = eyeAuraInUse(stats)
                        || (state.transformTick != Long.MIN_VALUE
                        && Minecraft.getInstance().level.getGameTime() - state.transformTick <= SsjArmorConfig.UNCONTROLLED_EYES_SECONDS.get() * 20L);
                target = hold ? 1.0f : 0.0f;
            }
        }
        // para o olho descontrolado: na hora; de volta ao comum: devagar (~1,5 s)
        state.eyeWeight = target >= state.eyeWeight ? target : Math.max(target, state.eyeWeight - 1.0f / 30.0f);
    }

    /** Marca que este jogador esta em transformacao lenta com olhos que piscam (para o fim gradual da onda). */
    public static void noteEyeCharge(Player player) {
        PlayerState state = player == null ? null : STATES.get(player.getId());
        if (state != null && player.level() != null) state.eyeChargeTick = player.level().getGameTime();
    }

    /** Ticks desde o fim da ultima transformacao lenta com olhos que piscam (muito grande se nao houve). */
    public static long ticksSinceEyeCharge(Player player) {
        PlayerState state = player == null ? null : STATES.get(player.getId());
        if (state == null || state.eyeChargeTick == Long.MIN_VALUE) return Long.MAX_VALUE;
        return Math.max(0L, player.level().getGameTime() - state.eyeChargeTick);
    }

    /** Peso (0..1) dos Olhos Descontrolados deste jogador. Menus/previas: so no modo ALWAYS. */
    public static float eyeWeight(Player player) {
        SsjArmorConfig.EyeMode mode = SsjArmorConfig.UNCONTROLLED_EYES.get();
        if (mode == SsjArmorConfig.EyeMode.DISABLED) return 0.0f;
        if (mode == SsjArmorConfig.EyeMode.ALWAYS || player == null) return mode == SsjArmorConfig.EyeMode.ALWAYS ? 1.0f : 0.0f;
        PlayerState state = STATES.get(player.getId());
        return state == null ? 0.0f : state.eyeWeight;
    }

    /** Os raios da forma devem aparecer para este jogador agora? */
    public static boolean raysAllowed(StatsData stats) {
        SsjArmorConfig.RayMode mode = SsjArmorConfig.RAYS.get();
        if (mode == SsjArmorConfig.RayMode.ALWAYS) return true;
        if (mode == SsjArmorConfig.RayMode.OFF) return false;
        if (stats == null) return true;

        var status = stats.getStatus();
        if (status.isChargingKi() || status.isAuraActive() || status.isForcedAura() || status.isPermanentAura()) return true;
        StatusAccess access = StatusAccess.of(status);
        if (access != null && access.bvf$auraOverride()) return true;
        return ticksSinceTransform(stats.getPlayer()) <= SsjArmorConfig.RAYS_TEMP_SECONDS.get() * 20L;
    }
}
