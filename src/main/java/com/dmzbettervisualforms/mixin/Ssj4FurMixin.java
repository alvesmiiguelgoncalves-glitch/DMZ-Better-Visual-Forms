package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.client.PlayerVisuals;
import com.dmzbettervisualforms.util.FurFx;
import com.dragonminez.client.render.layer.DMZSkinLayer;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Pelagem do SSJ4 (GT) (so do jogador local, escolhida na Customizacao): opcao "usar a cor do cabelo" e tint (0.2) de uma cor.
 * So a chave "ssj4gt": o SSJ4 Daima e o final nao mudam.
 */
@Mixin(value = DMZSkinLayer.class, remap = false)
public abstract class Ssj4FurMixin {

    @Inject(method = "resolveSsj4Overlay", at = @At("RETURN"), cancellable = true, remap = false)
    private static void bvf$fur(AbstractClientPlayer player, StatsData stats, CallbackInfoReturnable<DMZSkinLayer.Ssj4Overlay> cir) {
        DMZSkinLayer.Ssj4Overlay overlay = cir.getReturnValue();
        if (overlay == null || !overlay.key().startsWith("ssj4gt") || !PlayerVisuals.isLocal(stats) || !FurFx.customized()) return;
        cir.setReturnValue(new DMZSkinLayer.Ssj4Overlay(overlay.key(), FurFx.fur(stats, overlay.color()), overlay.target()));
    }
}
