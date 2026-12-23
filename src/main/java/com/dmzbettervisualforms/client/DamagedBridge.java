package com.dmzbettervisualforms.client;

import com.dmzbettervisualforms.DmzBetterVisualForms;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ponte com o addon DMZ: Damaged Clothes (opcional). Ele entrega a roupa rasgada como textura dinamica
 * {@code dmz_damaged_clothes:dynamic/<item>_l<layer>_<fase>_<passo>}, desenhada nas cores da roupa normal do DMZ.
 * Aqui ela e convertida para a forma atual:
 * <ul>
 *   <li><b>perfil com textura propria</b> (SSJ, God, Blue...): cada pixel rasgado ganha a cor do mesmo lugar na roupa da forma.
 *       A tabela de cores e montada comparando a fase 00 (roupa inteira) com a textura da forma; pixels mudados pelo rasgo
 *       usam a cor mais proxima da tabela, com o mesmo deslocamento;</li>
 *   <li><b>textura derivada</b> (SSJ4 sem camisa/mangas, sem manga, vazia): so mantem os pixels rasgados que a textura derivada ainda tem.</li>
 * </ul>
 * Sem o addon nada disto e usado.
 */
final class DamagedBridge {

    static final String NAMESPACE = "dmz_damaged_clothes";
    private static final Pattern NAME = Pattern.compile("^dynamic/(.+)_l([12])_(\\d+)_(\\d+)(?:_c\\d+)?$");
    private static final int MAX_RESULTS = 512;

    private record Palette(int[] intact, Map<Integer, Integer> colors, int[] keys) {
    }

    private static final Map<String, Palette> PALETTES = new HashMap<>();
    private static final Map<String, ResourceLocation> RESULTS = new LinkedHashMap<>(64, 0.75f, true);

    private DamagedBridge() {
    }

    static boolean isDamaged(ResourceLocation location) {
        return NAMESPACE.equals(location.getNamespace()) && NAME.matcher(location.getPath()).matches();
    }

    /** A textura inteira do DMZ da qual a danificada saiu ({@code dragonminez:textures/armor/<item>_layer<N>.png}). */
    @Nullable
    static ResourceLocation baseOf(ResourceLocation damaged) {
        Matcher m = NAME.matcher(damaged.getPath());
        if (!m.matches()) return null;
        return new ResourceLocation("dragonminez", "textures/armor/" + m.group(1) + "_layer" + m.group(2) + ".png");
    }

    @Nullable
    private static String itemOf(ResourceLocation damaged) {
        Matcher m = NAME.matcher(damaged.getPath());
        return m.matches() ? m.group(1) : null;
    }

    /** Copia de uma textura dinamica ja registrada (as geradas pelos addons nao estao nos resource packs); {@code null} se nao for uma. */
    @Nullable
    static NativeImage copyOfDynamic(ResourceLocation location) {
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(location, null);
        if (texture instanceof DynamicTexture dynamic && dynamic.getPixels() != null) {
            NativeImage source = dynamic.getPixels();
            NativeImage copy = new NativeImage(source.format(), source.getWidth(), source.getHeight(), false);
            copy.copyFrom(source);
            return copy;
        }
        return null;
    }

    static void clear() {
        PALETTES.clear();
        RESULTS.clear();
    }

    /**
     * @param damaged a roupa rasgada (dinamica, nas cores originais)
     * @param target  a textura inteira da forma (do perfil, ou derivada da original sem camisa/mangas)
     * @param variant true se {@code target} e um arquivo de perfil (recolore); false se e derivada da original (so recorta)
     * @return a roupa rasgada na forma, ou {@code target} se nao der para gerar
     */
    static ResourceLocation convert(ResourceLocation damaged, ResourceLocation target, boolean variant) {
        String key = damaged + "|" + target + (variant ? "|v" : "|m");
        ResourceLocation cached = RESULTS.get(key);
        if (cached != null) return cached;
        if (!RenderSystem.isOnRenderThread()) return damaged;

        try (NativeImage d = ArmorBlender.read(damaged); NativeImage t = ArmorBlender.read(target)) {
            Palette palette = variant ? palette(damaged, target, t) : null;
            NativeImage output = new NativeImage(NativeImage.Format.RGBA, 64, 64, false);
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    int dp = d.getPixelRGBA(x * d.getWidth() / 64, y * d.getHeight() / 64);
                    int tp = t.getPixelRGBA(x * t.getWidth() / 64, y * t.getHeight() / 64);
                    if (((dp >>> 24) & 0xFF) == 0 || ((tp >>> 24) & 0xFF) == 0) {
                        output.setPixelRGBA(x, y, 0);
                        continue;
                    }
                    output.setPixelRGBA(x, y, palette == null ? dp : recolor(palette, dp, tp, y * 64 + x));
                }
            }
            if (RESULTS.size() >= MAX_RESULTS) evict();
            ResourceLocation location = ArmorBlender.registerDynamic(
                    "damaged_" + (variant ? "v_" : "m_") + Integer.toHexString(key.hashCode()), output);
            RESULTS.put(key, location);
            return location;
        } catch (Exception e) {
            DmzBetterVisualForms.LOGGER.warn("[dmz_better_visual_forms] nao foi possivel converter a roupa danificada {} para {}.", damaged, target, e);
            RESULTS.put(key, target);
            return target;
        }
    }

    private static void evict() {
        java.util.Iterator<Map.Entry<String, ResourceLocation>> it = RESULTS.entrySet().iterator();
        for (int i = 0; i < 64 && it.hasNext(); i++) {
            ArmorBlender.releaseDynamic(it.next().getValue());
            it.remove();
        }
    }

    private static int recolor(Palette p, int dp, int tp, int index) {
        int alpha = dp & 0xFF000000;
        if (dp == p.intact[index]) return tp;               // pixel que o rasgo nao tocou: o da forma
        int rgb = dp & 0xFFFFFF;
        Integer exact = p.colors.get(rgb);
        if (exact != null) return alpha | exact;
        // cor nova do rasgo (borda, sujeira): cor mais proxima da tabela + mesmo deslocamento
        int best = p.keys.length == 0 ? rgb : p.keys[0];
        long bestDist = Long.MAX_VALUE;
        for (int k : p.keys) {
            long dist = distance(k, rgb);
            if (dist < bestDist) {
                bestDist = dist;
                best = k;
            }
        }
        int mapped = p.colors.getOrDefault(best, best);
        int r = clamp((rgb & 0xFF) + (mapped & 0xFF) - (best & 0xFF));
        int g = clamp(((rgb >> 8) & 0xFF) + ((mapped >> 8) & 0xFF) - ((best >> 8) & 0xFF));
        int b = clamp(((rgb >> 16) & 0xFF) + ((mapped >> 16) & 0xFF) - ((best >> 16) & 0xFF));
        return alpha | (b << 16) | (g << 8) | r;
    }

    private static long distance(int a, int b) {
        long dr = (a & 0xFF) - (b & 0xFF);
        long dg = ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF);
        long db = ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF);
        return dr * dr + dg * dg + db * db;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    /** Tabela cor da fase 00 -> cor da forma (a mais frequente), e os pixels da fase 00. */
    private static Palette palette(ResourceLocation damaged, ResourceLocation target, NativeImage t) throws Exception {
        String item = itemOf(damaged);
        String key = item + "|" + target;
        Palette cached = PALETTES.get(key);
        if (cached != null) return cached;

        ResourceLocation first = new ResourceLocation(NAMESPACE, "textures/damaged/" + item + "/00.png");
        int[] intact = new int[64 * 64];
        Map<Integer, Map<Integer, Integer>> counts = new HashMap<>();
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(first);
             NativeImage s = NativeImage.read(in)) {
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    int sp = s.getPixelRGBA(x * s.getWidth() / 64, y * s.getHeight() / 64);
                    int tp = t.getPixelRGBA(x * t.getWidth() / 64, y * t.getHeight() / 64);
                    intact[y * 64 + x] = sp;
                    if (((sp >>> 24) & 0xFF) == 0 || ((tp >>> 24) & 0xFF) == 0) continue;
                    counts.computeIfAbsent(sp & 0xFFFFFF, c -> new HashMap<>()).merge(tp & 0xFFFFFF, 1, Integer::sum);
                }
            }
        }
        Map<Integer, Integer> colors = new HashMap<>();
        for (Map.Entry<Integer, Map<Integer, Integer>> e : counts.entrySet()) {
            int best = 0;
            int bestCount = -1;
            for (Map.Entry<Integer, Integer> c : e.getValue().entrySet()) {
                if (c.getValue() > bestCount) {
                    bestCount = c.getValue();
                    best = c.getKey();
                }
            }
            colors.put(e.getKey(), best);
        }
        int[] keys = new int[colors.size()];
        int i = 0;
        for (int k : colors.keySet()) keys[i++] = k;
        Palette palette = new Palette(intact, colors, keys);
        PALETTES.put(key, palette);
        return palette;
    }
}
