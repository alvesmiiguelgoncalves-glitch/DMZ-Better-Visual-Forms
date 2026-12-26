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
 * Olhos Descontrolados (olho branco). Por forma:
 * - uncontrolledEyes "always": sempre branco (forma totalmente descontrolada);
 * - uncontrolledEyes true: branco conforme o modo global (sempre / temporario / desativado), calmo = olho comum;
 * - uncontrolledEyesOnTransform true: na hora de se transformar o olho pisca (branco) entre o olho comum e o branco.
 * Com o modo global Desativado tudo isso fica desligado.
 *
 * O branco NUNCA passa pela mistura gradual de cores do DMZ (so o olho da forma faz essa transicao): ele entra por um peso
 * proprio (ligado/desligado, pelo tempo de aura, ou pela piscada).
 */
public final class EyeFx {

    private static final float RELEASE_TICKS = 30.0f;
    private static final float[] WHITE = {1.0f, 1.0f, 1.0f};

    private EyeFx() {
    }

    public static float[] color(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> normal, int which) {
        float[] common = FormVisualTransition.color(stats, base, normal);
        try {
            if (SsjArmorConfig.UNCONTROLLED_EYES.get() == SsjArmorConfig.EyeMode.DISABLED) return common;
            Player player = stats.getPlayer();

            float w = 0.0f;
            int mode = currentMode(stats);
            if (mode == 2) w = 1.0f;
            else if (mode == 1) w = VisualEvents.eyeWeight(player);
            float[] result = w <= 0.0f ? common : w >= 1.0f ? WHITE : FormTransition.lerp(common, WHITE, w);

            if (SsjArmorConfig.EYE_FLICKER.get()) {
                float[] flick = flicker(stats, base, normal, result, player);
                if (flick != null) result = flick;
            }
            return result;
        } catch (RuntimeException | LinkageError e) {
            return common;
        }
    }

    /** Modo (0/1/2) da forma visivel agora: a de stack, se houver, senao a base. */
    private static int currentMode(StatsData stats) {
        FormTransition.Look look = FormTransition.Look.current(stats.getCharacter());
        FormConfig.FormData form = look.hasStack() && look.stackData() != null ? look.stackData() : look.hasForm() ? look.formData() : null;
        FormOptionsAccess options = FormOptions.of(form);
        return options == null ? 0 : options.dmzfo$uncontrolledMode();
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
     * Onda de piscadas entre o olho comum e o branco durante a transformacao lenta. Ao terminar, o branco some aos poucos
     * (RELEASE_TICKS). Transformacao instantanea nao pisca.
     */
    private static float[] flicker(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> normal,
                                   float[] calm, Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || player == null) return null;
        FormTransition.Charge charge = FormVisualTransition.charge(stats);
        if (charge != null && !charge.stack() && charge.factor() > 0.0f && flickers(charge.target())) {
            // entre duas formas totalmente descontroladas (ex.: SSJ Hibrido -> Full Power) o olho segue branco, sem piscar
            if (fully(charge.target()) && stats.getCharacter().hasActiveForm() && fully(stats.getCharacter().getActiveFormData())) return null;
            VisualEvents.noteEyeCharge(player);
            float f = charge.factor();
            float amp = 1.0f; // sem rampa: a rampa misturava o branco com a cor calma (cinza) na 1a piscada
            double phase = Math.PI * 2.0 * (f * 8.0 + f * f * 6.0);
            // perto do fim a onda se firma no branco (depois ele desvanece de forma gradual)
            float hold = smooth(0.86f, 0.96f, f);
            return mixWave(stats, base, normal, calm, phase, amp, hold);
        }
        long since = VisualEvents.ticksSinceEyeCharge(player);
        if (since < RELEASE_TICKS && stats.getCharacter().hasActiveForm() && flickers(stats.getCharacter().getActiveFormData())) {
            float t = (since + mc.getFrameTime()) / RELEASE_TICKS;
            float amp = 1.0f - smooth(0.0f, 1.0f, t);
            return FormTransition.lerp(calm, WHITE, amp);
        }
        return null;
    }

    private static float[] mixWave(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> normal,
                                   float[] calm, double phase, float amp, float hold) {
        if (amp <= 0.0f) return null;
        // piscada seca (branco / cor da forma): sem mistura gradual com o branco
        float w = Math.max(hold, Math.sin(phase) > 0.0 ? 1.0f : 0.0f);
        float[] flash = w >= 1.0f ? WHITE : FormVisualTransition.color(stats, base, normal);
        return amp >= 1.0f ? flash : FormTransition.lerp(calm, flash, amp);
    }

    private static float smooth(float edge0, float edge1, float x) {
        float t = Math.max(0.0f, Math.min(1.0f, (x - edge0) / (edge1 - edge0)));
        return t * t * (3.0f - 2.0f * t);
    }
}
