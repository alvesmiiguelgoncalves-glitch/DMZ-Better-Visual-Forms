package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.client.VisualEvents;
import com.dmzbettervisualforms.util.OutlineBlend;
import com.dmzbettervisualforms.util.OutlineMerge;
import com.dmzbettervisualforms.util.OutlineBloomAlpha;
import com.dragonminez.common.stats.character.Character;
import com.dragonminez.common.util.TransformationsHelper;
import com.dragonminez.common.stats.extras.ActionMode;
import com.dragonminez.client.systems.FormVisualTransition;
import net.minecraft.client.renderer.EffectInstance;
import org.spongepowered.asm.mixin.Shadow;
import com.dragonminez.client.render.shader.TransformationPostShaderManager;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import com.dragonminez.server.events.players.statuseffect.RelicItemsStatusHandler;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies {@link OutlineMerge} to the stack form's outline (see stackOutline* options on the base form),
 * the "Contornos de Transformacao" mode (always / reduced) and the transition between outlines ({@link OutlineBlend}).
 */
@Mixin(value = TransformationPostShaderManager.class, remap = false)
public abstract class ShaderOutlineMixin {

    @Inject(method = "resolveActiveShaderConfig", at = @At("HEAD"), cancellable = true, remap = false)
    private static void dmzfo$rememberPlayer(Player player, CallbackInfoReturnable<Object> cir) {
        OutlineMerge.setCurrent(player);
        try {
            StatsData stats = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
            if (stats == null || VisualEvents.outlineAllowed(stats)) return;
            // so o contorno de forma some; o do Olho do Demonio (reliquia) nao e nosso
            if (RelicItemsStatusHandler.isDemonEyeActive(stats) && !player.isSpectator() && !player.isInvisible()) return;
            cir.setReturnValue(null);
        } catch (RuntimeException | LinkageError ignored) {
        }
    }

    // ordinal 0 = the base form's getOutlineShader(), ordinal 1 = the stack form's
    @Redirect(method = "resolveActiveShaderConfig", remap = false,
            at = @At(value = "INVOKE", remap = false, ordinal = 1,
                    target = "Lcom/dragonminez/common/config/FormConfig$FormData;getOutlineShader()Lcom/dragonminez/common/config/FormConfig$FormData$OutlineShaderConfig;"))
    private static FormConfig.FormData.OutlineShaderConfig dmzfo$stackOutline(FormConfig.FormData stack) {
        return OutlineMerge.resolveStack(stack);
    }

    /** The config that becomes the shader uniforms: blended with the previous/next form's outline. */
    @ModifyArg(method = "resolveActiveShaderConfig", remap = false, index = 0,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/dragonminez/client/render/shader/TransformationPostShaderManager$ShaderUniformState;fromConfig(Lcom/dragonminez/common/config/FormConfig$FormData$OutlineShaderConfig;)Lcom/dragonminez/client/render/shader/TransformationPostShaderManager$ShaderUniformState;"))
    private static FormConfig.FormData.OutlineShaderConfig dmzfo$blend(FormConfig.FormData.OutlineShaderConfig config) {
        return OutlineBlend.blend(config, OutlineMerge.current());
    }

    @Shadow
    private static void applyUniform(EffectInstance effect, String uniformName, float value) {
    }

    /**
     * Opacidade do contorno (aparecer/sumir na transformacao): multiplica as forcas de brilho do shader. Raio e fogo
     * nao podem ser animados, pois o padrao das chamas depende deles (o fogo "nadava" na tela).
     */
    @Redirect(method = "applyRuntimeUniforms", remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/dragonminez/client/render/shader/TransformationPostShaderManager;applyUniform(Lnet/minecraft/client/renderer/EffectInstance;Ljava/lang/String;F)V"))
    private static void dmzfo$alphaUniform(EffectInstance effect, String name, float value) {
        float a = OutlineBlend.alpha();
        boolean scaled = "BloomStrength".equals(name) || "GlowStrength".equals(name) || "BodyGlow".equals(name);
        applyUniform(effect, name, scaled ? value * a : value);
        if ("BodyGlow".equals(name)) OutlineBloomAlpha.apply(effect, a); // so o passe de composicao chama BodyGlow
    }

    /**
     * Saindo de uma forma sem contorno (a base): durante a transformacao lenta o contorno da proxima forma ja
     * entra (crescendo, ver OutlineBlend) em vez de aparecer so no fim.
     */
    @Redirect(method = "resolveActiveShaderConfig", remap = false,
            at = @At(value = "INVOKE", remap = false, ordinal = 0,
                    target = "Lcom/dragonminez/common/stats/character/Character;getActiveFormData()Lcom/dragonminez/common/config/FormConfig$FormData;"))
    private static FormConfig.FormData dmzfo$growIn(Character character) {
        FormConfig.FormData real = character.getActiveFormData();
        try {
            Player player = OutlineMerge.current() instanceof Player p ? p : null;
            if (player == null) return real;
            if (real != null && real.getOutlineShader().isEnabled()) {
                OutlineBlend.remember(player.getUUID(), real);
                return real;
            }
            StatsData stats = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
            if (stats == null) return real;
            FormConfig.FormData next = null;
            if (stats.getStatus().isActionCharging() && stats.getStatus().getSelectedAction() == ActionMode.FORM && !character.hasActiveStackForm()) {
                next = TransformationsHelper.presentNextForm(stats);
            }
            if (next != null && next.getOutlineShader().isEnabled() && FormVisualTransition.chargeFactor(stats) > 0.0f) return next;
            if (next == null) {
                // voltou para a base: o contorno da forma anterior desvanece em vez de sumir de uma vez
                FormConfig.FormData ghost = OutlineBlend.ghost(player.getUUID());
                if (ghost != null) return ghost;
            }
        } catch (RuntimeException | LinkageError ignored) {
        }
        return real;
    }
}
