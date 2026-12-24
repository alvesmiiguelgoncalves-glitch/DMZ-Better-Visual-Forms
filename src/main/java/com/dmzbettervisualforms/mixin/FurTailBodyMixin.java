package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.util.FurFx;
import com.dragonminez.client.util.SkinGathererProvider;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiConsumer;

/** A cauda desenhada junto do corpo acompanha a cor da pelagem do SSJ4 (GT). */
@Mixin(value = SkinGathererProvider.class, remap = false)
public abstract class FurTailBodyMixin {

    private static final ThreadLocal<StatsData> bvf$stats = new ThreadLocal<>();

    @Inject(method = "gatherBodyLayers", at = @At("HEAD"), remap = false)
    private void bvf$captureStats(AbstractClientPlayer player, StatsData stats, float partialTick, BiConsumer<ResourceLocation, float[]> consumer, CallbackInfo ci) {
        bvf$stats.set(stats);
    }

    @ModifyArg(method = "gatherBodyLayers",
            at = @At(value = "INVOKE", target = "Lcom/dragonminez/client/util/SkinGathererProvider$BodyLayerSink;saiyanTail([F)V"),
            index = 0, remap = false)
    private float[] bvf$furTail(float[] color) {
        float[] fur = FurFx.tail(bvf$stats.get(), color);
        return fur != null ? fur : color;
    }
}
