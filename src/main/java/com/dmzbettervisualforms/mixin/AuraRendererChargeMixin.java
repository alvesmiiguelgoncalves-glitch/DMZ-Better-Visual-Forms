package com.dmzbettervisualforms.mixin;

import com.dmzbettervisualforms.SsjArmorConfig;
import com.dmzbettervisualforms.client.VisualEvents;
import com.dragonminez.client.render.HelmetFormLook;
import com.dragonminez.client.render.effects.AuraRenderer;
import com.dragonminez.client.render.effects.AuraStyle;
import com.dragonminez.common.config.ConfigManager;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.techniques.KiAttackData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.dragonminez.client.systems.FormVisualTransition;
import com.dragonminez.common.stats.extras.ActionMode;
import com.dragonminez.common.util.TransformationsHelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Aura ao Carregar Ataques: o desenho da aura do DMZ pega a cor em getAuraLayers (nao em activeAuraColor),
 * entao a cor do ataque (ex.: Galick Ho roxo) e trocada aqui, so na camada PRINCIPAL. A camada do Kaioken nao muda.
 */
@Mixin(value = AuraRenderer.class, remap = false)
public abstract class AuraRendererChargeMixin {

    @Inject(method = "getAuraLayers", at = @At("RETURN"), cancellable = true, remap = false)
    private static void bvf$chargeColor(Player player, StatsData stats, float partialTick, boolean use3D,
                                        CallbackInfoReturnable<List<AuraRenderer.AuraLayer>> cir) {
        try {
            if (stats == null || !SsjArmorConfig.AURA_ON_CHARGE.get()) return;
            KiAttackData attack = VisualEvents.chargingKiAttack(stats);
            if (attack == null || attack.getId() == null) return;
            String id = attack.getId().toLowerCase(Locale.ROOT);
            boolean colored = false;
            for (String c : SsjArmorConfig.AURA_CHARGE_COLORED.get()) {
                if (c.trim().toLowerCase(Locale.ROOT).equals(id)) {
                    colored = true;
                    break;
                }
            }
            if (!colored) return;

            var character = stats.getCharacter();
            var form = character.hasActiveForm() ? character.getActiveFormData() : null;
            int primaryId = form != null && form.getAuraLayer() != null ? form.getAuraLayer() : 0;
            int rgb = attack.getColorExterior();
            float[] color = {((rgb >> 16) & 0xFF) / 255.0f, ((rgb >> 8) & 0xFF) / 255.0f, (rgb & 0xFF) / 255.0f};

            FormConfig.Aura3DStyle styleConfig = null;
            if (form != null) {
                styleConfig = HelmetFormLook.aura3DStyle(player, form);
            } else {
                var race = ConfigManager.getRaceCharacter(character.getRace());
                if (race != null) styleConfig = race.getAura3DStyle();
            }

            for (AuraRenderer.AuraLayer layer : cir.getReturnValue()) {
                if (layer.layerId != primaryId) continue;
                layer.color = color;
                if (layer.style != null) layer.style = AuraStyle.resolve(styleConfig, color);
                break;
            }
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * Segunda camada de aura (extraAura*) aparece aos poucos durante a transformacao lenta. O DMZ so faz isso para a
     * aura principal e para o stack (Kaioken); ao ir de uma forma SEM segunda camada para uma COM (ex.: SSJ -> Blue)
     * a camada extra aparecia de uma vez no fim. Aqui ela entra com a opacidade do progresso da carga.
     */
    @Inject(method = "getAuraLayers", at = @At("RETURN"), cancellable = true, remap = false)
    private static void bvf$extraAuraFade(Player player, StatsData stats, float partialTick, boolean use3D,
                                          CallbackInfoReturnable<List<AuraRenderer.AuraLayer>> cir) {
        try {
            if (stats == null || !stats.getStatus().isActionCharging()) return;
            if (stats.getStatus().getSelectedAction() != ActionMode.FORM) return;
            var character = stats.getCharacter();
            if (character.hasActiveStackForm()) return;
            if (character.hasActiveForm() && character.getActiveFormData() != null && character.getActiveFormData().hasExtraAura()) return;
            FormConfig.FormData next = TransformationsHelper.presentNextForm(stats);
            if (next == null || !next.hasExtraAura()) return;
            float progress = FormVisualTransition.chargeFactor(stats);
            if (progress <= 0.0f) return;

            String type = use3D ? next.getExtraAuraType3D() : next.getExtraAuraType();
            float[] color = next.getRgbExtraAuraColor();
            AuraRenderer.AuraLayer layer = new AuraRenderer.AuraLayer(type, 0, color, progress);
            if (use3D) {
                layer.style = AuraStyle.resolve(next.getExtraAura3DStyle(), color);
                // o DMZ resolve o tipo pela aura escolhida pelo jogador no fim de getAuraLayers; a nossa camada entra depois
                layer.type = FormConfig.resolveAura3DType(layer.type, com.dragonminez.client.render.effects.AuraModeState.style(player));
            }

            List<AuraRenderer.AuraLayer> layers = new ArrayList<>(cir.getReturnValue());
            int id = Math.max(0, Math.min(6, next.getExtraAuraLayer()));
            while (id < 6 && hasLayer(layers, id)) id++;
            layer.layerId = id;
            layers.add(layer);
            layers.sort(Comparator.comparingInt(l -> l.layerId));
            cir.setReturnValue(layers);
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * A forma Mistica (stack "ultimate") vem com a aura 3D Suave fixa no config e ignorava a aura escolhida pelo jogador.
     * Aqui o tipo dessa camada passa a ser o da aura 3D escolhida.
     */
    @Inject(method = "getAuraLayers", at = @At("RETURN"), cancellable = true, remap = false)
    private static void bvf$mysticUsesChosenAura(Player player, StatsData stats, float partialTick, boolean use3D,
                                                 CallbackInfoReturnable<List<AuraRenderer.AuraLayer>> cir) {
        try {
            if (stats == null || !use3D) return;
            var character = stats.getCharacter();
            FormConfig.FormData mystic = null;
            if (character.hasActiveStackForm() && isMystic(character.getActiveStackFormData())) {
                mystic = character.getActiveStackFormData();
            } else if (stats.getStatus().isActionCharging() && stats.getStatus().getSelectedAction() == ActionMode.STACK) {
                FormConfig.FormData next = TransformationsHelper.presentNextStackForm(stats);
                if (isMystic(next)) mystic = next;
            }
            if (mystic == null) return;
            int id = mystic.getAuraLayer() != null ? mystic.getAuraLayer() : 1;
            String chosen = FormConfig.resolveAura3DType(FormConfig.AURA_3D_USER_PREFERENCE,
                    com.dragonminez.client.render.effects.AuraModeState.style(player));
            for (AuraRenderer.AuraLayer layer : cir.getReturnValue()) {
                if (layer.layerId == id) layer.type = chosen;
            }
        } catch (RuntimeException ignored) {
        }
    }

    private static boolean isMystic(FormConfig.FormData form) {
        return form != null && "ultimate".equalsIgnoreCase(form.getName());
    }

    private static boolean hasLayer(List<AuraRenderer.AuraLayer> layers, int id) {
        for (AuraRenderer.AuraLayer l : layers) if (l.layerId == id) return true;
        return false;
    }
}
