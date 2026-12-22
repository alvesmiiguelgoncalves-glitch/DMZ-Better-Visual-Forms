package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.client.VisualEvents;
import com.dmzbettervisualforms.util.OutlineBlend;
import com.dmzbettervisualforms.util.OutlineMerge;
import com.dmzbettervisualforms.util.OutlineSmooth;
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

    /** Valores numericos suavizados por quadro (acaba o "tremor" ao trocar de forma). */
    @Redirect(method = "applyRuntimeUniforms", remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/dragonminez/client/render/shader/TransformationPostShaderManager;applyUniform(Lnet/minecraft/client/renderer/EffectInstance;Ljava/lang/String;F)V"))
    private static void dmzfo$smoothUniform(EffectInstance effect, String name, float value) {
        applyUniform(effect, name, OutlineSmooth.smoothed(name) ? OutlineSmooth.filter(effect, name, value) : value);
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
            if (real != null && real.getOutlineShader().isEnabled()) return real;
            Player player = OutlineMerge.current() instanceof Player p ? p : null;
            if (player == null) return real;
            StatsData stats = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
            if (stats == null || !stats.getStatus().isActionCharging()) return real;
            if (stats.getStatus().getSelectedAction() != ActionMode.FORM || character.hasActiveStackForm()) return real;
            FormConfig.FormData next = TransformationsHelper.presentNextForm(stats);
            if (next != null && next.getOutlineShader().isEnabled() && FormVisualTransition.chargeFactor(stats) > 0.0f) return next;
        } catch (RuntimeException | LinkageError ignored) {
        }
        return real;
    }
}
