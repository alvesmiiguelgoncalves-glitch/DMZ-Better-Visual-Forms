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
        long fadeInStart;
        long seen;
    }

    private static final Map<UUID, Track> TRACKS = new HashMap<>();

    private OutlineBlend() {
    }

    private static final long FADE_OUT_MILLIS = 800L;
    private static final long FADE_IN_MILLIS = 1000L;

    /** Opacidade (0..1) do contorno do jogador local; multiplica as forcas de brilho do shader (nao mexe no raio nem no fogo). */
    private static volatile float alpha = 1.0f;
    private static volatile long alphaTime;

    private static final class Ghost {
        FormConfig.FormData form;
        long lastReal;
    }

    private static final Map<UUID, Ghost> GHOSTS = new HashMap<>();

    public static float alpha() {
        return System.currentTimeMillis() - alphaTime > 400L ? 1.0f : alpha;
    }

    /** A forma ativa tem contorno: guarda para poder desvanecer quando voltar a base. */
    public static void remember(UUID id, FormConfig.FormData form) {
        Ghost g = GHOSTS.computeIfAbsent(id, k -> new Ghost());
        g.form = form;
        g.lastReal = System.currentTimeMillis();
    }

    /** A ultima forma com contorno, enquanto ainda esta desvanecendo (senao null). */
    public static FormConfig.FormData ghost(UUID id) {
        Ghost g = GHOSTS.get(id);
        if (g == null || g.form == null) return null;
        return System.currentTimeMillis() - g.lastReal < FADE_OUT_MILLIS ? g.form : null;
    }

    /**
     * O raio e a intensidade do fogo entram direto nas coordenadas do ruido das chamas no shader do DMZ: qualquer
     * mudanca continua deles faz o fogo "nadar" pela tela (era o tremor). Por isso aqui so as cores e o brilho do corpo
     * mudam aos poucos; raio, fogo e modo trocam de uma vez. O aparecer/sumir e feito pela opacidade (ver {@link #alpha()}).
     */
    public static FormConfig.FormData.OutlineShaderConfig blend(FormConfig.FormData.OutlineShaderConfig cfg, @Nullable Entity entity) {
        try {
            if (entity == null) return cfg;
            StatsData stats = StatsProvider.get(StatsCapability.INSTANCE, entity).orElse(null);
            if (stats == null) return cfg;
            long now = System.currentTimeMillis();
            boolean local = net.minecraft.client.Minecraft.getInstance().player == entity;
            var character = stats.getCharacter();
            Values current = Values.of(cfg);

            FormConfig.FormData next = null;
            if (stats.getStatus().isActionCharging()) {
                ActionMode action = stats.getStatus().getSelectedAction();
                if (action == ActionMode.STACK) next = TransformationsHelper.presentNextStackForm(stats);
                else if (action == ActionMode.FORM && !character.hasActiveStackForm()) next = TransformationsHelper.presentNextForm(stats);
            }
            var activeNow = character.getActiveFormData();
            boolean hadOutline = activeNow != null && activeNow.getOutlineShader().isEnabled();
            var stackNow = character.getActiveStackFormData();
            boolean stackOutline = stackNow != null && stackNow.getOutlineShader().isEnabled();
            boolean nextOutline = next != null && next.getOutlineShader().isEnabled();

            float outAlpha = 1.0f;
            Values wanted = current;
            if (nextOutline && FormVisualTransition.chargeFactor(stats) > 0.0f) {
                float factor = FormVisualTransition.chargeFactor(stats);
                if (hadOutline) {
                    // forma com contorno -> outra: so as cores vao para as da proxima; raio/fogo trocam ao terminar
                    Values n = Values.of(next.getOutlineShader());
                    wanted = Values.lerp(current, current, 0.0f);
                    wanted.primary = mix(current.primary, n.primary, factor);
                    wanted.secondary = mix(current.secondary, n.secondary, factor);
                    wanted.glow = current.glow + (n.glow - current.glow) * factor;
                } else {
                    // saindo de sem contorno: o da proxima forma aparece com o progresso da carga
                    outAlpha = smooth(factor);
                }
            } else if (!hadOutline && !stackOutline && next == null) {
                // voltou para a base: o contorno da forma anterior (fantasma) desvanece
                Ghost g = GHOSTS.get(entity.getUUID());
                long elapsed = g == null ? FADE_OUT_MILLIS : now - g.lastReal;
                outAlpha = 1.0f - smooth(Math.min(1.0f, elapsed / (float) FADE_OUT_MILLIS));
            }

            Track track = TRACKS.computeIfAbsent(entity.getUUID(), id -> new Track());
            boolean fresh = track.shown == null || now - track.seen > STALE_MILLIS;
            if (fresh) {
                // contorno que acabou de aparecer numa transformacao instantanea: aparece aos poucos
                boolean appearing = next == null && hadOutline
                        && VisualEvents.ticksSinceTransform(entity instanceof Player p ? p : null) < 20L;
                track.fadeInStart = appearing ? now : 0L;
                track.from = null;
                track.target = wanted;
                track.shown = wanted;
            } else if (!wanted.same(track.target)) {
                // troca "de verdade" (nao a carga, que muda a cada tick): cores e brilho mudam em MILLIS ms
                boolean charging = nextOutline;
                track.from = charging ? null : track.shown;
                track.target = wanted;
                track.start = now;
            }
            track.seen = now;
            if (track.fadeInStart != 0L) {
                float t = (now - track.fadeInStart) / (float) FADE_IN_MILLIS;
                if (t >= 1.0f) track.fadeInStart = 0L;
                else outAlpha = Math.min(outAlpha, smooth(t));
            }
            if (local) {
                alpha = outAlpha;
                alphaTime = now;
            }

            Values out = wanted;
            if (track.from != null) {
                float t = Math.min(1.0f, (now - track.start) / (float) MILLIS);
                out = Values.lerp(track.from, wanted, smooth(t));
                // raio, fogo e modo: ja os do alvo (nao interpolar)
                out.thickness = wanted.thickness;
                out.fire = wanted.fire;
                out.mode = wanted.mode;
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

    private static float smooth(float t) {
        t = Math.max(0.0f, Math.min(1.0f, t));
        return t * t * (3.0f - 2.0f * t);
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
