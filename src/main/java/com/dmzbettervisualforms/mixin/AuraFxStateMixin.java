package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.client.VisualEvents;
import com.dragonminez.client.render.effects.AuraFxState;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.client.render.HelmetFormLook;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Character;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Raios das transformacoes: Desativado / Reduzido / Sempre Ativo. Mexe so nos raios que vem da forma (os do surto e da reserva ficam). */
@Mixin(value = AuraFxState.class, remap = false)
public abstract class AuraFxStateMixin {

    @Inject(method = "formLightning", at = @At("RETURN"), cancellable = true, remap = false)
    private static void bvf$rays(StatsData stats, CallbackInfoReturnable<FormConfig.FormData> cir) {
        if (cir.getReturnValue() == null) return;
        if (!VisualEvents.raysAllowed(stats)) cir.setReturnValue(null);
    }

    /** Overcharge (surto) sem raios proprios na forma: os raios usam a cor da aura, nao o branco/azul complementar. */
    @Inject(method = "lightningColor", at = @At("RETURN"), cancellable = true, remap = false)
    private static void bvf$surgeColor(StatsData stats, CallbackInfoReturnable<String> cir) {
        if (stats == null || !AuraFxState.isSurging(stats) || AuraFxState.isReserveDischarging(stats)) return;
        Character c = stats.getCharacter();
        if (c == null) return;
        FormConfig.FormData stack = c.hasActiveStackForm() ? c.getActiveStackFormData() : null;
        FormConfig.FormData form = c.hasActiveForm() ? c.getActiveFormData() : null;
        boolean own = (stack != null && stack.getHasLightnings()) || (form != null && form.getHasLightnings());
        if (own) return;
        String aura = HelmetFormLook.activeAuraColor(stats);
        if (aura != null && !aura.isEmpty()) cir.setReturnValue(aura);
    }
}
