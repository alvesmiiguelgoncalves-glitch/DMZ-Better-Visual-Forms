package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.client.FalseForm;
import com.dmzbettervisualforms.util.CharacterAccess;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.FormTransition;
import com.dragonminez.common.stats.character.Character;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O DMZ monta a aparencia da carga da transformacao direto do config (nao pelo personagem), entao o SSJ Falso e a Tiara
 * nao chegavam la: aura, olhos, tint, cauda e sobrancelha ficavam os da forma comum durante a carga.
 */
@Mixin(value = FormTransition.class, remap = false)
public abstract class FormTransitionChargeMixin {

    @Inject(method = "chargeLook", at = @At("RETURN"), cancellable = true, remap = false)
    private void bvf$chargeLook(Character character, CallbackInfoReturnable<FormTransition.Look> cir) {
        FormTransition.Look look = cir.getReturnValue();
        if (look == null || !look.hasForm() || look.formData() == null || character == null) return;
        try {
            FormConfig.FormData shown = FalseForm.visualFor(character, ((CharacterAccess) (Object) character).bvf$stats(),
                    look.formGroup(), look.form(), look.formData());
            if (shown != look.formData()) {
                cir.setReturnValue(new FormTransition.Look(look.formGroup(), look.form(), shown, look.stackGroup(), look.stack(), look.stackData()));
            }
        } catch (RuntimeException ignored) {
            // fica a forma comum
        }
    }
}
