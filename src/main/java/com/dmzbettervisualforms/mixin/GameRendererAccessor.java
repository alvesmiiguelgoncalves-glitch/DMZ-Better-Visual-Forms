package com.dmzbettervisualforms.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** {@code effectActive}: o que o F4 alterna. Com ele desligado o efeito de pos-processamento nao e desenhado, mas continua carregado. */
@Mixin(GameRenderer.class)
public interface GameRendererAccessor {

    @Accessor("effectActive")
    boolean bvf$effectActive();

    @Accessor("effectActive")
    void bvf$setEffectActive(boolean value);
}
