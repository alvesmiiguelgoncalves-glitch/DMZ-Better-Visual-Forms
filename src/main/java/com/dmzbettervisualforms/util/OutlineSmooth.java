package com.dmzbettervisualforms.util;

import net.minecraft.client.renderer.EffectInstance;

import java.util.HashMap;
import java.util.Map;

/**
 * Suaviza, a cada quadro, os valores numericos que o DMZ manda ao shader de contorno (raio, fogo, brilho).
 * O DMZ os atualiza por tick (20 Hz) e eles mudam de uma vez (inclusive o raio externo que vai de 0 ao raio quando
 * a forma muda de modo), o que fazia o contorno "tremer" ao trocar de transformacao.
 */
public final class OutlineSmooth {

    private static final double TAU_SECONDS = 0.14;
    private static final long RESET_NANOS = 500_000_000L;

    private static final Map<String, Float> VALUES = new HashMap<>();
    private static long last;

    private OutlineSmooth() {
    }

    public static boolean smoothed(String uniform) {
        return "BloomRadius".equals(uniform) || "OutlineRadius".equals(uniform)
                || "FireIntensity".equals(uniform) || "BodyGlow".equals(uniform);
    }

    /** Chamado uma vez por quadro, antes dos uniformes (reinicia o filtro se o shader ficou parado). */
    public static float filter(EffectInstance effect, String uniform, float target) {
        long now = System.nanoTime();
        if (now - last > RESET_NANOS) VALUES.clear();
        String key = effect.getName() + "#" + uniform;
        Float old = VALUES.get(key);
        float out;
        if (old == null) {
            out = target;
        } else {
            double dt = Math.min(0.1, Math.max(0.0, (now - lastFor(key, now)) / 1.0e9));
            double a = 1.0 - Math.exp(-dt / TAU_SECONDS);
            out = (float) (old + (target - old) * a);
        }
        VALUES.put(key, out);
        TIMES.put(key, now);
        last = now;
        return out;
    }

    private static final Map<String, Long> TIMES = new HashMap<>();

    private static long lastFor(String key, long now) {
        Long t = TIMES.get(key);
        return t == null ? now : t;
    }
}
