package com.dmzbettervisualforms.util;

import com.dmzbettervisualforms.client.PlayerVisuals;
import com.dragonminez.client.render.HelmetFormLook;
import com.dragonminez.client.render.layer.DMZSkinLayer;
import com.dragonminez.client.systems.FormVisualTransition;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.client.player.AbstractClientPlayer;

import javax.annotation.Nullable;

/** Pelagem do SSJ4 (GT) do jogador local: cor do cabelo (opcional) + tint 0.2; a cauda usa a mesma cor. */
public final class FurFx {

    private FurFx() {
    }

    /** O jogador personalizou a pelagem? */
    public static boolean customized() {
        return PlayerVisuals.furFromHair() || (!PlayerVisuals.tintsOff() && PlayerVisuals.customRgb(PlayerVisuals.KEY_FUR_TINT) != null);
    }

    /** Cor da pelagem personalizada a partir da cor original do jogo (so a chave ssj4gt). */
    public static float[] fur(StatsData stats, float[] original) {
        float[] color = original;
        if (PlayerVisuals.furFromHair() && stats.getCharacter() != null) {
            color = FormVisualTransition.color(stats, stats.getCharacter().getRgbHairColor(), HelmetFormLook.hair(stats));
        }
        float[] tint = PlayerVisuals.tintsOff() ? null : PlayerVisuals.customRgb(PlayerVisuals.KEY_FUR_TINT);
        if (tint != null && color != null) {
            float k = PlayerVisuals.FUR_TINT_INTENSITY;
            float[] out = color.clone();
            for (int i = 0; i < 3; i++) out[i] = Math.max(0.0f, Math.min(1.0f, color[i] * (1.0f - k) + tint[i] * k));
            color = out;
        }
        return color;
    }

    /** Cor da cauda do SSJ4 (GT) com a pelagem personalizada, ou null para manter a do jogo. */
    @Nullable
    public static float[] tail(StatsData stats, float[] original) {
        try {
            if (stats == null || original == null || !PlayerVisuals.isLocal(stats) || !customized()) return null;
            if (!(stats.getPlayer() instanceof AbstractClientPlayer player)) return null;
            DMZSkinLayer.Ssj4Overlay overlay = DMZSkinLayer.resolveSsj4Overlay(player, stats);
            if (overlay == null || !overlay.key().startsWith("ssj4gt") || overlay.target() <= 0.0f) return null;
            float t = Math.min(1.0f, overlay.target());
            float[] out = original.clone();
            for (int i = 0; i < 3; i++) out[i] = original[i] + (overlay.color()[i] - original[i]) * t;
            return out;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }
}
