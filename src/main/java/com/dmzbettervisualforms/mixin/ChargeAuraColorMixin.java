package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.SsjArmorConfig;
import com.dmzbettervisualforms.client.VisualEvents;
import com.dragonminez.client.render.HelmetFormLook;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.techniques.KiAttackData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;

/**
 * Aura ao Carregar Ataques: enquanto o ataque (ex.: Galick Ho) esta sendo segurado, a aura PRINCIPAL usa a cor dele.
 * A aura secundaria (a do Kaioken) vem de outro lugar e nao muda.
 */
@Mixin(value = HelmetFormLook.class, remap = false)
public abstract class ChargeAuraColorMixin {

    @Inject(method = "activeAuraColor", at = @At("RETURN"), cancellable = true, remap = false)
    private static void bvf$chargeColor(StatsData stats, CallbackInfoReturnable<String> cir) {
        if (stats == null || !SsjArmorConfig.AURA_ON_CHARGE.get()) return;
        KiAttackData attack = VisualEvents.chargingKiAttack(stats);
        if (attack == null || attack.getId() == null) return;
        String id = attack.getId().toLowerCase(Locale.ROOT);
        for (String colored : SsjArmorConfig.AURA_CHARGE_COLORED.get()) {
            if (colored.trim().toLowerCase(Locale.ROOT).equals(id)) {
                cir.setReturnValue(String.format("#%06X", attack.getColorExterior() & 0xFFFFFF));
                return;
            }
        }
    }
}
