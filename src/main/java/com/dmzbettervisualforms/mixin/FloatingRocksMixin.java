package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.SsjArmorConfig;
import com.dragonminez.client.events.ClientStatsEvents;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Opcao visual: remove as pedras que sobem ao carregar ki. */
@Mixin(value = ClientStatsEvents.class, remap = false)
public abstract class FloatingRocksMixin {

    @Inject(method = "spawnFloatingRubble", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bvf$noRocks(Player player, float totalScale, CallbackInfo ci) {
        if (!SsjArmorConfig.FLOATING_ROCKS.get()) ci.cancel();
    }
}
