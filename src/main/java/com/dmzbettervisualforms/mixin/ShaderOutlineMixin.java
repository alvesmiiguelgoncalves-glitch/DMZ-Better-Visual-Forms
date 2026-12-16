package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.client.VisualEvents;
import com.dmzbettervisualforms.util.OutlineBlend;
import com.dmzbettervisualforms.util.OutlineMerge;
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
}
