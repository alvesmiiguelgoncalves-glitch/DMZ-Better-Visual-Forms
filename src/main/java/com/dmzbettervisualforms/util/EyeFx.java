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
 * Olhos Descontrolados. Por forma:
 * - uncontrolledEyes "always": sempre branco (forma totalmente descontrolada);
 * - uncontrolledEyes true: olho descontrolado conforme o modo global (sempre / temporario / desativado), calmo = olho comum;
 * - uncontrolledEyesOnTransform true: na hora de se transformar a cor pisca (em onda) entre o olho comum e o descontrolado.
 * Com o modo global Desativado tudo isso fica desligado.
 */
public final class EyeFx {

    private static final float RELEASE_TICKS = 30.0f;
    /** Olho descontrolado = branco fixo. */
    private static final float[] WHITE = {1.0f, 1.0f, 1.0f};

    private EyeFx() {
    }

    public static float[] color(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> normal, int which) {
        float[] common = FormVisualTransition.color(stats, base, normal);
        try {
            if (SsjArmorConfig.UNCONTROLLED_EYES.get() == SsjArmorConfig.EyeMode.DISABLED) return common;
            Player player = stats.getPlayer();

            Function<FormConfig.FormData, float[]> always = f -> uncontrolled(f, which, 2, false, normal);
            Function<FormConfig.FormData, float[]> any = f -> uncontrolled(f, which, 1, false, normal);
            Function<FormConfig.FormData, float[]> wave = f -> uncontrolled(f, which, 1, true, normal);

            float[] result = FormVisualTransition.color(stats, base, always);
            float weight = VisualEvents.eyeWeight(player);
            if (weight > 0.0f) {
                float[] y = FormVisualTransition.color(stats, base, any);
                result = weight >= 1.0f ? y : FormTransition.lerp(result, y, weight);
            }

            if (SsjArmorConfig.EYE_FLICKER.get()) {
                float[] flick = flicker(stats, base, normal, wave, result, player);
                if (flick != null) result = flick;
            }
            return result;
        } catch (RuntimeException | LinkageError e) {
            return common;
        }
    }

    /**
     * Cor do olho desta forma. minMode: 2 = so formas "always"; 1 = formas true e always; withTransform = inclui as que
     * so pedem a cor descontrolada na hora de se transformar.
     */
    private static float[] uncontrolled(FormConfig.FormData form, int which, int minMode, boolean withTransform,
                                        Function<FormConfig.FormData, float[]> normal) {
        FormOptionsAccess options = FormOptions.of(form);
        if (options != null) {
            int mode = options.dmzfo$uncontrolledMode();
            boolean use = minMode == 2 ? mode == 2 : mode >= 1;
            if (!use && withTransform) use = options.dmzfo$uncontrolledOnTransform();
            if (use) {
                return WHITE;
            }
        }
        return normal.apply(form);
    }

    private static boolean fully(FormConfig.FormData form) {
        FormOptionsAccess options = FormOptions.of(form);
        return options != null && options.dmzfo$uncontrolledMode() == 2;
    }

    private static boolean flickers(FormConfig.FormData form) {
        FormOptionsAccess options = FormOptions.of(form);
        return options != null && (options.dmzfo$uncontrolledMode() >= 1 || options.dmzfo$uncontrolledOnTransform());
    }

    /**
     * Onda de piscadas entre o olho comum e o descontrolado durante a transformacao lenta. Ao terminar, o olho volta
     * ao comum aos poucos (RELEASE_TICKS), sem trocar so entre duas cores. Transformacao instantanea nao pisca.
     */
    private static float[] flicker(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> normal,
                                   Function<FormConfig.FormData, float[]> wave, float[] calm, Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || player == null) return null;
        FormTransition.Charge charge = FormVisualTransition.charge(stats);
        if (charge != null && !charge.stack() && charge.factor() > 0.0f && flickers(charge.target())) {
            // entre duas formas totalmente descontroladas (ex.: SSJ Hibrido -> Full Power) o olho segue branco, sem piscar
            if (fully(charge.target()) && stats.getCharacter().hasActiveForm() && fully(stats.getCharacter().getActiveFormData())) return null;
            VisualEvents.noteEyeCharge(player);
            float f = charge.factor();
            float amp = Math.min(1.0f, f * 4.0f);
            double phase = Math.PI * 2.0 * (f * 8.0 + f * f * 6.0);
            // perto do fim a onda se firma na cor descontrolada (depois ela desvanece de forma gradual)
            float hold = smooth(0.86f, 0.96f, f);
            return mixWave(stats, base, normal, wave, calm, phase, amp, hold);
        }
        long since = VisualEvents.ticksSinceEyeCharge(player);
        if (since < RELEASE_TICKS && stats.getCharacter().hasActiveForm() && flickers(stats.getCharacter().getActiveFormData())) {
            float t = (since + mc.getFrameTime()) / RELEASE_TICKS;
            float amp = 1.0f - smooth(0.0f, 1.0f, t);
            float[] u = FormVisualTransition.color(stats, base, wave);
            return FormTransition.lerp(calm, u, amp);
        }
        return null;
    }

    private static float[] mixWave(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> normal,
                                   Function<FormConfig.FormData, float[]> wave, float[] calm, double phase, float amp, float hold) {
        if (amp <= 0.0f) return null;
        float w = Math.max(hold, smooth(-0.2f, 0.2f, (float) Math.sin(phase)));
        float[] n = FormVisualTransition.color(stats, base, normal);
        float[] u = FormVisualTransition.color(stats, base, wave);
        float[] flash = FormTransition.lerp(n, u, w);
        return FormTransition.lerp(calm, flash, amp);
    }

    private static float smooth(float edge0, float edge1, float x) {
        float t = Math.max(0.0f, Math.min(1.0f, (x - edge0) / (edge1 - edge0)));
        return t * t * (3.0f - 2.0f * t);
    }
}
