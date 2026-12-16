package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.util.EyeFx;
import com.dragonminez.client.render.layer.DMZSkinLayer;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.StatsData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Function;

/** Olhos Descontrolados: troca o calculo da cor do olho (eye1 = ordinal 0, eye2 = ordinal 1 em cada metodo). */
@Mixin(value = DMZSkinLayer.class, remap = false)
public abstract class EyeColorMixin {

    private static final String COLOR = "Lcom/dragonminez/client/systems/FormVisualTransition;color(Lcom/dragonminez/common/stats/StatsData;[FLjava/util/function/Function;)[F";

    @Redirect(method = "dispatchFaceRender", remap = false, at = @At(value = "INVOKE", remap = false, ordinal = 0, target = COLOR))
    private float[] bvf$face1(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> rgb) {
        return EyeFx.color(stats, base, rgb, 1);
    }

    @Redirect(method = "dispatchFaceRender", remap = false, at = @At(value = "INVOKE", remap = false, ordinal = 1, target = COLOR))
    private float[] bvf$face2(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> rgb) {
        return EyeFx.color(stats, base, rgb, 2);
    }

    @Redirect(method = "renderSkinPixelEyes", remap = false, at = @At(value = "INVOKE", remap = false, ordinal = 0, target = COLOR))
    private float[] bvf$pixel1(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> rgb) {
        return EyeFx.color(stats, base, rgb, 1);
    }

    @Redirect(method = "renderSkinPixelEyes", remap = false, at = @At(value = "INVOKE", remap = false, ordinal = 1, target = COLOR))
    private float[] bvf$pixel2(StatsData stats, float[] base, Function<FormConfig.FormData, float[]> rgb) {
        return EyeFx.color(stats, base, rgb, 2);
    }
}
