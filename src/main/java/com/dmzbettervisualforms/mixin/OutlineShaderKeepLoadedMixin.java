package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.DmzBetterVisualForms;
import com.dmzbettervisualforms.util.OutlineState;
import com.dragonminez.Reference;
import com.dragonminez.client.render.shader.TransformationPostShaderManager;
import com.dragonminez.client.render.util.ModRenderTypes;
import com.dragonminez.common.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Menos travadas no outlineShader. O DMZ carrega o shader (compila 7 passes e cria os framebuffers) toda vez que alguem
 * se transforma e descarrega quando ninguem tem contorno; carregar e o que trava. Aqui o shader fica carregado enquanto
 * "Contornos de Transformacao" estiver ligado (so "dorme": e o mesmo que o F4 faz, sem custo de desenho), carrega
 * uma vez ao entrar no mundo e nao e descarregado pelo F5.
 */
@Mixin(value = TransformationPostShaderManager.class, remap = false)
public abstract class OutlineShaderKeepLoadedMixin {

    private static final ResourceLocation BVF_EFFECT = ResourceLocation.fromNamespaceAndPath(Reference.MOD_ID, "shaders/post/transformation_outline.json");

    @Shadow
    private static void ensureShaderLoaded(Minecraft mc) {
    }

    @Shadow
    private static boolean loadFailed;

    @Shadow
    private static boolean loadedByManager;

    private static boolean bvf$internal;

    /** Sem ninguem com contorno: dorme em vez de descarregar (ordinal 1 = o caso "ninguem ativo"; ordinal 0 e o do Iris). */
    @Redirect(method = "tick", remap = false,
            at = @At(value = "INVOKE", remap = false, ordinal = 1,
                    target = "Lcom/dragonminez/client/render/shader/TransformationPostShaderManager;shutdownManagedShader(Lnet/minecraft/client/Minecraft;)V"))
    private static void bvf$sleepInsteadOfShutdown(Minecraft mc) {
        try {
            GameRendererAccessor renderer = (GameRendererAccessor) mc.gameRenderer;
            boolean keep = ConfigManager.getUserConfig().getTransformationOutlines()
                    && ModRenderTypes.hasTransformationMaskShader() && !loadFailed;
            if (!keep) {
                OutlineState.sleeping = false;
                if (isOurs(mc)) mc.gameRenderer.shutdownEffect();
                loadedByManager = false;
                return;
            }
            if (!isOurs(mc)) { // primeira vez (ou outro efeito tomou o lugar): carrega agora e ja dorme
                bvf$internal = true;
                try {
                    ensureShaderLoaded(mc);
                } finally {
                    bvf$internal = false;
                }
                if (!isOurs(mc)) return;
                OutlineState.sleeping = false;
            }
            // dormindo = nao desenha; reforcado todo tick (o F4 ligava o efeito e aparecia uma mancha de lixo na tela)
            if (renderer.bvf$effectActive()) renderer.bvf$setEffectActive(false);
            OutlineState.sleeping = true;
        } catch (RuntimeException | LinkageError e) {
            DmzBetterVisualForms.LOGGER.warn("[dmz_better_visual_forms] nao foi possivel manter o shader de contorno carregado; usando o comportamento do DMZ.", e);
            if (isOurs(mc)) mc.gameRenderer.shutdownEffect();
            loadedByManager = false;
        }
    }

    /** Alguem precisa do contorno: acorda o shader (se estava dormindo). */
    @Inject(method = "ensureShaderLoaded", at = @At("HEAD"), remap = false)
    private static void bvf$wake(Minecraft mc, CallbackInfo ci) {
        if (bvf$internal || !OutlineState.sleeping || mc.gameRenderer == null) return;
        if (isOurs(mc)) ((GameRendererAccessor) mc.gameRenderer).bvf$setEffectActive(true);
        OutlineState.sleeping = false;
    }

    private static boolean isOurs(Minecraft mc) {
        if (mc.gameRenderer == null) return false;
        PostChain current = mc.gameRenderer.currentEffect();
        return current != null && BVF_EFFECT.toString().equals(current.getName());
    }
}
