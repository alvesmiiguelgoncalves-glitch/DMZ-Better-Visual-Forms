package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.client.PlayerVisuals;
import com.dragonminez.client.render.HelmetFormLook;
import com.dragonminez.client.render.layer.DMZSkinLayer;
import com.dragonminez.client.systems.FormVisualTransition;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Pelagem do SSJ4 (so do jogador local, escolhida na Customizacao): o jogo usa o vermelho da forma (bodyColor2); o jogador so pode
 * escolher entre esse vermelho e a cor do cabelo, e deixar mais clara ou mais escura (sem cor livre). A sombra da pelagem acompanha.
 */
@Mixin(value = DMZSkinLayer.class, remap = false)
public abstract class Ssj4FurMixin {

    @Inject(method = "resolveSsj4Overlay", at = @At("RETURN"), cancellable = true, remap = false)
    private static void bvf$fur(AbstractClientPlayer player, StatsData stats, CallbackInfoReturnable<DMZSkinLayer.Ssj4Overlay> cir) {
        DMZSkinLayer.Ssj4Overlay overlay = cir.getReturnValue();
        if (overlay == null || !PlayerVisuals.isLocal(stats)) return;
        boolean hair = PlayerVisuals.furFromHair();
        int level = PlayerVisuals.furLevel();
        if (!hair && level == 0) return;
        float[] color = overlay.color();
        if (hair && stats.getCharacter() != null) {
            color = FormVisualTransition.color(stats, stats.getCharacter().getRgbHairColor(), HelmetFormLook.hair(stats));
        }
        cir.setReturnValue(new DMZSkinLayer.Ssj4Overlay(overlay.key(), PlayerVisuals.shade(color, level), overlay.target()));
    }
}
