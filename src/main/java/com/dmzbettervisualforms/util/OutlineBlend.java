package com.dmzbettervisualforms.util;

import com.dragonminez.client.systems.FormVisualTransition;
import com.dragonminez.client.util.ColorUtils;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import com.dragonminez.common.stats.extras.ActionMode;
import com.dragonminez.common.util.TransformationsHelper;
import com.dmzbettervisualforms.client.VisualEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Transicao entre contornos: durante a transformacao lenta o contorno vai do da forma atual para o da proxima
 * (mesmo fator que o DMZ usa na aura); em transformacoes instantaneas (ou ao terminar) ele muda aos poucos em
 * {@link #MILLIS} ms em vez de trocar de uma vez.
 */
public final class OutlineBlend {

    private static final long MILLIS = 600L;
    private static final long STALE_MILLIS = 400L;

    private static final class Values {
        float[] primary = new float[3];
        float[] secondary = new float[3];
        double thickness;
        double fire;
        double glow;
        String mode = "";

        static Values of(FormConfig.FormData.OutlineShaderConfig c) {
            Values v = new Values();
            v.primary = ColorUtils.hexToRgb(c.getPrimaryColor());
            v.secondary = ColorUtils.hexToRgb(c.getSecondaryColor());
            v.thickness = c.getOutlineThickness();
            v.fire = c.getFireIntensity();
            v.glow = c.getBodyGlow();
            v.mode = c.getColorMode();
            return v;
        }

        boolean same(Values o) {
            return java.util.Arrays.equals(primary, o.primary) && java.util.Arrays.equals(secondary, o.secondary)
                    && thickness == o.thickness && fire == o.fire && glow == o.glow && mode.equals(o.mode);
        }

        static Values lerp(Values a, Values b, float t) {
            Values v = new Values();
            v.primary = mix(a.primary, b.primary, t);
            v.secondary = mix(a.secondary, b.secondary, t);
            v.thickness = a.thickness + (b.thickness - a.thickness) * t;
            v.fire = a.fire + (b.fire - a.fire) * t;
            v.glow = a.glow + (b.glow - a.glow) * t;
            v.mode = t < 0.5f ? a.mode : b.mode;
            return v;
        }
    }

    private static final class Track {
        Values from;
        Values target;
        Values shown;
        long start;
        long duration = MILLIS;
        long seen;
    }

    private static final Map<UUID, Track> TRACKS = new HashMap<>();

    private OutlineBlend() {
    }

    public static FormConfig.FormData.OutlineShaderConfig blend(FormConfig.FormData.OutlineShaderConfig cfg, @Nullable Entity entity) {
        try {
            if (entity == null) return cfg;
            StatsData stats = StatsProvider.get(StatsCapability.INSTANCE, entity).orElse(null);
            if (stats == null) return cfg;
            long now = System.currentTimeMillis();
            Values current = Values.of(cfg);

            // transformacao lenta: do contorno atual para o da proxima forma
            Values wanted = current;
            FormConfig.FormData next = null;
            if (stats.getStatus().isActionCharging()) {
                ActionMode action = stats.getStatus().getSelectedAction();
                if (action == ActionMode.STACK) next = TransformationsHelper.presentNextStackForm(stats);
                else if (action == ActionMode.FORM && !stats.getCharacter().hasActiveStackForm()) next = TransformationsHelper.presentNextForm(stats);
            }
            var activeNow = stats.getCharacter().getActiveFormData();
            boolean hadOutline = activeNow != null && activeNow.getOutlineShader().isEnabled();
            if (next != null && next.getOutlineShader().isEnabled()) {
                float factor = FormVisualTransition.chargeFactor(stats);
                if (factor > 0.0f) {
                    // sem contorno antes (forma base): o da proxima forma cresce com o progresso da carga
                    wanted = hadOutline ? Values.lerp(current, Values.of(next.getOutlineShader()), factor) : scaled(current, factor);
                }
            }

            Track track = TRACKS.computeIfAbsent(entity.getUUID(), id -> new Track());
            boolean fresh = track.shown == null || now - track.seen > STALE_MILLIS;
            if (fresh) {
                // acabou de transformar (instantanea) saindo de sem contorno: cresce em vez de aparecer
                boolean growing = next == null && VisualEvents.ticksSinceTransform(entity instanceof Player p ? p : null) < 20L;
                track.from = growing ? scaled(wanted, 0.0f) : null;
                track.target = wanted;
                track.shown = track.from != null ? track.from : wanted;
                track.start = now;
                track.duration = growing ? MILLIS * 2 : MILLIS;
            } else if (!wanted.same(track.target)) {
                // durante a carga o alvo muda a cada tick de proposito: segue direto; so troca "de verdade" ganha tempo
                boolean charging = next != null;
                track.from = charging ? null : track.shown;
                track.target = wanted;
                track.start = now;
                track.duration = MILLIS;
            }
            track.seen = now;

            Values out;
            if (track.from == null) {
                out = wanted;
            } else {
                float t = Math.min(1.0f, (now - track.start) / (float) track.duration);
                t = t * t * (3.0f - 2.0f * t);
                out = Values.lerp(track.from, wanted, t);
                if (t >= 1.0f) track.from = null;
            }
            track.shown = out;
            if (out == current) return cfg;

            FormConfig.FormData.OutlineShaderConfig result = new FormConfig.FormData.OutlineShaderConfig();
            ((OutlineAccess) (Object) result).dmzfo$fill(hex(out.primary), hex(out.secondary), out.thickness, out.fire, out.mode, out.glow);
            return result;
        } catch (RuntimeException | LinkageError e) {
            return cfg;
        }
    }

    private static Values scaled(Values v, float f) {
        Values o = Values.lerp(v, v, 0.0f);
        o.thickness = v.thickness * f;
        o.fire = v.fire * f;
        o.glow = v.glow * f;
        return o;
    }

    public static void clear() {
        TRACKS.clear();
    }

    private static float[] mix(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    private static String hex(float[] c) {
        return ColorUtils.rgbToHex(Math.round(c[0] * 255.0f), Math.round(c[1] * 255.0f), Math.round(c[2] * 255.0f));
    }
}
