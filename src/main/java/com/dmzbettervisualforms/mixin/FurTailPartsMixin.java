package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.util.FurFx;
import com.dragonminez.client.render.layer.DMZRacePartsLayer;
import com.dragonminez.common.stats.StatsData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A cauda (partes da raca) acompanha a cor da pelagem do SSJ4 (GT). */
@Mixin(value = DMZRacePartsLayer.class, remap = false)
public abstract class FurTailPartsMixin {

    @Inject(method = "resolveTailColor", at = @At("RETURN"), cancellable = true, remap = false)
    private void bvf$furTail(StatsData stats, CallbackInfoReturnable<float[]> cir) {
        float[] color = FurFx.tail(stats, cir.getReturnValue());
        if (color != null) cir.setReturnValue(color);
    }
}
