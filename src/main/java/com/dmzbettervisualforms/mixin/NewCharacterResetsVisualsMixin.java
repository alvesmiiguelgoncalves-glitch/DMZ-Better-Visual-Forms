package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.client.PlayerVisuals;
import com.dragonminez.client.gui.character.RaceSelectionScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ao criar um personagem novo (tela de escolha de raca), as escolhas visuais do SSJ4 (GT) deste jogador voltam ao padrao. */
@Mixin(value = RaceSelectionScreen.class, remap = false)
public abstract class NewCharacterResetsVisualsMixin {

    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void bvf$resetVisuals(CallbackInfo ci) {
        PlayerVisuals.clearAll();
    }
}
