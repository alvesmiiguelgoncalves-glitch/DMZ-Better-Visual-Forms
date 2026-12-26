package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.util.FormOptions;
import com.dragonminez.client.render.DMZRenderHand;
import com.dragonminez.client.render.layer.DMZSkinLayer;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.StatsData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A mao em primeira pessoa usa o mesmo tint com transicao do corpo (3a pessoa), em vez do tint final de uma vez. */
@Mixin(value = DMZRenderHand.class, remap = false)
public abstract class HandTintMixin {

    @Redirect(method = "renderHand", remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/dragonminez/client/render/layer/DMZSkinLayer;resolveTintForm(Lcom/dragonminez/common/stats/StatsData;)Lcom/dragonminez/common/config/FormConfig$FormData;"))
    private FormConfig.FormData bvf$handTint(StatsData stats) {
        try {
            return FormOptions.tints(stats).body();
        } catch (RuntimeException e) {
            return DMZSkinLayer.resolveTintForm(stats);
        }
    }
}
