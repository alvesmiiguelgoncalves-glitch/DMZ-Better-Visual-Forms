package com.dmzbettervisualforms.util;

import com.mojang.blaze3d.shaders.Uniform;
import net.minecraft.client.renderer.EffectInstance;

import java.util.Map;
import java.util.WeakHashMap;

/** OutlineBloomStrength vem do JSON do shader (o DMZ nao o define em codigo): guarda o valor original e aplica a opacidade. */
public final class OutlineBloomAlpha {

    private static final Map<EffectInstance, Float> BASE = new WeakHashMap<>();

    private OutlineBloomAlpha() {
    }

    public static void apply(EffectInstance effect, float alpha) {
        try {
            Uniform uniform = effect.getUniform("OutlineBloomStrength");
            if (uniform == null) return;
            Float base = BASE.get(effect);
            if (base == null) {
                base = uniform.getFloatBuffer().get(0);
                BASE.put(effect, base);
            }
            uniform.set(base * alpha);
        } catch (RuntimeException | LinkageError ignored) {
        }
    }
}
