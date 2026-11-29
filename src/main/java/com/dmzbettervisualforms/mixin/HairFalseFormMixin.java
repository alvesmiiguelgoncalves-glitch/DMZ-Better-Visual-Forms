package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.client.FalseForm;
import com.dmzbettervisualforms.util.CharacterAccess;
import com.dragonminez.client.render.hair.HairStyleResolver;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.character.Character;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;
import java.util.function.Function;

/** O cabelo e buscado pelo NOME da forma no config (nao pelo FormData ativo); no SSJ Falso busca o da forma falsa. */
@Mixin(value = HairStyleResolver.class, remap = false)
public abstract class HairFalseFormMixin {

    @Shadow
    private static HairStyleResolver.StyleChoice styleForForm(Player player, Character character, String group, String formName) {
        return null;
    }

    @Shadow
    private static float[] rgbForForm(Character character, String group, String formName, Function<FormConfig.FormData, float[]> hairRgb) {
        return null;
    }

    @Inject(method = "styleForForm", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bvf$style(Player player, Character character, String group, String formName,
                                  CallbackInfoReturnable<HairStyleResolver.StyleChoice> cir) {
        String key = fake(character, group, formName);
        if (key == null) return;
        int colon = key.indexOf(':');
        if (colon <= 0) return;
        cir.setReturnValue(styleForForm(player, character, key.substring(0, colon), key.substring(colon + 1)));
    }

    @Inject(method = "rgbForForm", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bvf$rgb(Character character, String group, String formName, Function<FormConfig.FormData, float[]> hairRgb,
                                CallbackInfoReturnable<float[]> cir) {
        String key = fake(character, group, formName);
        if (key == null) return;
        int colon = key.indexOf(':');
        if (colon <= 0) return;
        cir.setReturnValue(rgbForForm(character, key.substring(0, colon), key.substring(colon + 1), hairRgb));
    }

    private static String fake(Character character, String group, String formName) {
        if (character == null || group == null || formName == null) return null;
        try {
            return FalseForm.fakeKey(character, ((CharacterAccess) (Object) character).bvf$stats(), null,
                    group.toLowerCase(Locale.ROOT), formName.toLowerCase(Locale.ROOT));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
