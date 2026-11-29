package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.SsjArmorConfig;
import com.dragonminez.client.render.HelmetFormLook;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.util.lists.SaiyanForms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A Tiara das Joias de Controle deixa de dar a aparencia do Restrained ao Ikari (agora ela vai para o SSJ e o SSJ Mastered). */
@Mixin(value = HelmetFormLook.class, remap = false)
public abstract class IkariTiaraMixin {

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(method = "brolyZ", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bvf$noIkari(FormConfig.FormData form, CallbackInfoReturnable cir) {
        if (form != null && SsjArmorConfig.TIARA_ENABLED.get() && SaiyanForms.IKARI.equalsIgnoreCase(form.getName())) {
            cir.setReturnValue(null);
        }
    }
}
