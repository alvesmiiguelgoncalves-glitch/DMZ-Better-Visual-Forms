package com.dmzbettervisualforms.util;

import com.dmzbettervisualforms.SsjArmorConfig;
import com.dmzbettervisualforms.client.VisualEvents;
import com.dragonminez.client.systems.FormVisualTransition;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.FormTransition;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.util.function.Function;

/**
 * Olhos Descontrolados. A cor do olho vem de {@code FormVisualTransition.color(...)}; aqui ela e calculada duas vezes:
 * com o olho comum (eye1Color/eye2Color) e com o descontrolado (formas com uncontrolledEyes=true usam
 * uncontrolledEye1Color/2). O peso do modo (sempre / temporario com volta devagar / desativado) mistura os dois.
 * Na transformacao lenta para uma forma descontrolada a cor pisca entre a atual e a nova.
 */
public final class EyeFx {

    private static final long FLICKER_AFTER_TICKS = 14L;

    private EyeFx() {
    }

    public static float[] color(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> normal, int which) {
        float[] common = FormVisualTransition.color(stats, base, normal);
        try {
            if (SsjArmorConfig.UNCONTROLLED_EYES.get() == SsjArmorConfig.EyeMode.DISABLED) return common;
            Player player = stats.getPlayer();
            float weight = VisualEvents.eyeWeight(player);

            Function<FormConfig.FormData, float[]> mixed = f -> {
                FormOptionsAccess options = FormOptions.of(f);
                if (options != null && options.dmzfo$uncontrolledEyes()) {
                    float[] unc = which == 1 ? options.dmzfo$uncontrolledEye1Rgb() : options.dmzfo$uncontrolledEye2Rgb();
                    if (unc != null) return unc;
                }
                return normal.apply(f);
            };

            float[] result = common;
            if (weight > 0.0f) {
                float[] unc = FormVisualTransition.color(stats, base, mixed);
                result = weight >= 1.0f ? unc : FormTransition.lerp(common, unc, weight);
            }

            if (SsjArmorConfig.EYE_FLICKER.get() && weight > 0.0f) {
                float[] flick = flicker(stats, base, normal, mixed, player);
                if (flick != null) result = flick;
            }
            return result;
        } catch (RuntimeException | LinkageError e) {
            return common;
        }
    }

    /** Pisca entre a cor atual e a da forma nova (carga) ou entre o olho comum e o descontrolado (logo depois de transformar). */
    private static float[] flicker(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> normal,
                                   Function<FormConfig.FormData, float[]> mixed, Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || player == null) return null;
        long time = mc.level.getGameTime();
        FormTransition.Charge charge = FormVisualTransition.charge(stats);
        if (charge != null && !charge.stack() && charge.factor() > 0.0f && targetUncontrolled(charge.target())) {
            float[] now = FormTransition.Look.current(stats.getCharacter()).overlay(base, mixed);
            float[] target = charge.look().overlay(base, mixed);
            float p = Math.min(1.0f, charge.factor() * 1.2f);
            return pick(player, time, p) ? target : now;
        }
        long since = VisualEvents.ticksSinceTransform(player);
        if (since < FLICKER_AFTER_TICKS && stats.getCharacter().hasActiveForm() && targetUncontrolled(stats.getCharacter().getActiveFormData())) {
            float[] unc = FormTransition.Look.current(stats.getCharacter()).overlay(base, mixed);
            float[] common = FormTransition.Look.current(stats.getCharacter()).overlay(base, normal);
            return pick(player, time, 1.0f - since / (float) FLICKER_AFTER_TICKS * 0.5f) ? unc : common;
        }
        return null;
    }

    private static boolean targetUncontrolled(FormConfig.FormData form) {
        FormOptionsAccess options = FormOptions.of(form);
        return options != null && options.dmzfo$uncontrolledEyes();
    }

    /** Alterna a cada ~2 ticks de forma irregular; p = chance de mostrar a cor nova. */
    private static boolean pick(Player player, long time, float p) {
        long slot = time / 2;
        long h = slot * 0x9E3779B97F4A7C15L + player.getId() * 0xC2B2AE3D27D4EB4FL;
        h ^= (h >>> 31);
        h *= 0x94D049BB133111EBL;
        h ^= (h >>> 29);
        float r = ((h >>> 11) & 0xFFFFF) / (float) 0x100000;
        return r < p;
    }
}
