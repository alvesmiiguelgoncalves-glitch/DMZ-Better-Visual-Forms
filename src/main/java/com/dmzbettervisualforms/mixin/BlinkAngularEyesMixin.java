package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.util.FormOptionsAccess;
import com.dragonminez.client.systems.FormVisualTransition;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import com.dragonminez.common.stats.character.Character;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;

/**
 * Integration with the "DMZ Blink" (DMZ Face Animations) mod, only when it is installed.
 *
 * <p>While charging ki or transforming (any form) the eyes are angular. Per-form option {@code "eyeShape"}: {@code "auto"} (default, Blink's own rule by hair type), {@code "angular"} (always),
 * {@code "power50"} (angular when the power release is at least 50%, e.g. SSJ2), {@code "power80"} (at least 80%, e.g. SSJ
 * Dominado / God) and {@code "normal"} (never). With a stack form, the stack form's setting wins over the base form's.</p>
 */
@Pseudo
@Mixin(targets = "com.gustavo.dmzblink.BlinkFrames", remap = false)
public abstract class BlinkAngularEyesMixin {

    private static Field statsField;
    private static boolean statsFieldTried;

    @Inject(method = "isSuperSaiyan", at = @At("HEAD"), cancellable = true, require = 0)
    private static void bvf$angularEyes(Character character, CallbackInfoReturnable<Boolean> cir) {
        if (character == null) return;
        try {
            StatsData owner = stats(character);
            if (owner != null && (owner.getStatus().isChargingKi() || FormVisualTransition.charge(owner) != null)) {
                cir.setReturnValue(true); // carregando ki ou se transformando: olhos angulares (nao no voo etc.)
                return;
            }
            String mode = "auto";
            if (character.hasActiveStackForm()) mode = option(character.getActiveStackFormData());
            if (mode.equals("auto") && character.hasActiveForm()) mode = option(character.getActiveFormData());
            switch (mode) {
                case "angular" -> cir.setReturnValue(true);
                case "normal" -> cir.setReturnValue(false);
                case "power50" -> cir.setReturnValue(release(character) >= 50);
                case "power80" -> cir.setReturnValue(release(character) >= 80);
                default -> {
                }
            }
        } catch (RuntimeException ignored) {
            // on any doubt, Blink keeps its own rule
        }
    }

    private static String option(FormConfig.FormData data) {
        return data == null ? "auto" : ((FormOptionsAccess) (Object) data).dmzfo$eyeShape();
    }

    /** Power release (%) of the owner of this character; 100 if it cannot be read. */
    private static int release(Character character) {
        StatsData stats = stats(character);
        return stats == null ? 100 : stats.getResources().getPowerRelease();
    }

    private static StatsData stats(Character character) {
        StatsData stats = null;
        try {
            if (!statsFieldTried) {
                statsFieldTried = true;
                statsField = Character.class.getDeclaredField("statsData");
                statsField.setAccessible(true);
            }
            if (statsField != null) stats = (StatsData) statsField.get(character);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // fallback below
        }
        if (stats == null) {
            var player = Minecraft.getInstance().player;
            if (player != null) stats = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
        }
        return stats;
    }
}
