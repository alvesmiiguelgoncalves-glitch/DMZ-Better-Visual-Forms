package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.SsjArmorConfig;
import com.dragonminez.client.gui.character.SkillsMenuScreen;
import com.dragonminez.common.util.TransformationsHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Esconde da arvore de formas do menu de habilidades as formas que so servem de molde visual (ex.: SSJ Restrito). */
@Mixin(value = SkillsMenuScreen.class, remap = false)
public abstract class SkillsMenuHiddenFormsMixin {

    @Redirect(method = "buildFormsTree", remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/dragonminez/common/util/TransformationsHelper;getOrderedFormsForRace(Ljava/lang/String;Ljava/util/List;)Ljava/util/List;"))
    private List<TransformationsHelper.OrderedFormEntry> bvf$hideForms(String race, List<String> order) {
        List<TransformationsHelper.OrderedFormEntry> all = TransformationsHelper.getOrderedFormsForRace(race, order);
        List<? extends String> hidden = SsjArmorConfig.HIDDEN_FORMS.get();
        if (hidden.isEmpty()) return all;
        List<TransformationsHelper.OrderedFormEntry> kept = new ArrayList<>();
        for (TransformationsHelper.OrderedFormEntry entry : all) {
            String name = entry.getFormData() == null || entry.getFormData().getName() == null
                    ? "" : entry.getFormData().getName().toLowerCase(Locale.ROOT);
            String key = (entry.getGroupName() == null ? "" : entry.getGroupName().toLowerCase(Locale.ROOT)) + ":" + name;
            boolean hide = false;
            for (String h : hidden) {
                String v = h.trim().toLowerCase(Locale.ROOT);
                if (v.equals(name) || v.equals(key)) {
                    hide = true;
                    break;
                }
            }
            if (!hide) kept.add(entry);
        }
        return kept;
    }
}
