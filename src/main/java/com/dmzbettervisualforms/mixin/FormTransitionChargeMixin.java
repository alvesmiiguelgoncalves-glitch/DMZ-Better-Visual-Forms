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

    /** Kaio-ken: no anime a mudanca e instantanea, entao a aparencia entra de uma vez (sem a transicao gradual das outras formas). */
    @Inject(method = "charge", at = @At("RETURN"), cancellable = true, remap = false)
    private void bvf$kaiokenInstant(Character character, double time, CallbackInfoReturnable<FormTransition.Charge> cir) {
        FormTransition.Charge charge = cir.getReturnValue();
        if (charge == null || !charge.stack() || charge.factor() >= 1.0f || charge.group() == null) return;
        if (!"kaioken".equalsIgnoreCase(charge.group())) return;
        cir.setReturnValue(new FormTransition.Charge(charge.target(), true, charge.group(), charge.look(), 1.0f));
    }
}
