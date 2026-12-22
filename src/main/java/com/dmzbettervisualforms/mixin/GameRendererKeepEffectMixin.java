package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.util.OutlineState;
import com.dragonminez.Reference;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O F5 (trocar de camera) chama checkEntityPostEffect, que descarrega o efeito de pos-processamento atual.
 * Para o shader de contorno isso significava descarregar e carregar de novo (travada) e, de quebra, reativar o
 * efeito que o F4 tinha desligado. Se o efeito atual e o nosso, a troca de camera deixa ele como esta.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererKeepEffectMixin {

    @Shadow
    private PostChain postEffect;

    @Inject(method = "checkEntityPostEffect", at = @At("HEAD"), cancellable = true)
    private void bvf$keepOutline(Entity entity, CallbackInfo ci) {
        if (postEffect == null) return;
        if (entity != null && !(entity instanceof Player)) return; // creeper/aranha/enderman trocam o efeito de verdade
        ResourceLocation ours = ResourceLocation.fromNamespaceAndPath(Reference.MOD_ID, "shaders/post/transformation_outline.json");
        if (ours.toString().equals(postEffect.getName())) ci.cancel();
    }

    /** Enquanto o contorno dorme, o F4 nao pode liga-lo (desenharia o ultimo conteudo da mascara como uma mancha). */
    @Inject(method = "togglePostEffect", at = @At("HEAD"), cancellable = true)
    private void bvf$noToggleWhileSleeping(CallbackInfo ci) {
        if (OutlineState.sleeping && postEffect != null) ci.cancel();
    }
}
