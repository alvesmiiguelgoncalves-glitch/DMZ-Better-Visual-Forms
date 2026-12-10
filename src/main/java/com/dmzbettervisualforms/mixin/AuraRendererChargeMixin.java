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
}
