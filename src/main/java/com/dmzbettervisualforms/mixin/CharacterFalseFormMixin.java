package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.client.FalseForm;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Character;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** SSJ Falso: so no cliente (jogador de nivel cliente), o personagem devolve a forma com a aparencia falsa. Ver {@link FalseForm}. */
@Mixin(value = Character.class, remap = false)
public abstract class CharacterFalseFormMixin implements com.dmzbettervisualforms.util.CharacterAccess {

    @Shadow
    private transient StatsData statsData;

    @Override
    public StatsData bvf$stats() {
        return statsData;
    }

    @Inject(method = "getActiveFormData", at = @At("RETURN"), cancellable = true, remap = false)
    private void bvf$falseForm(CallbackInfoReturnable<FormConfig.FormData> cir) {
        FormConfig.FormData original = cir.getReturnValue();
        FormConfig.FormData shown = FalseForm.apply((Character) (Object) this, statsData, original);
        if (shown != original) cir.setReturnValue(shown);
    }
}
