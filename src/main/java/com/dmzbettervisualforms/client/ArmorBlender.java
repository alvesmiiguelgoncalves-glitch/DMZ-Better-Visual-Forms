package com.dmzbettervisualforms.client;

import com.dmzbettervisualforms.DmzBetterVisualForms;
import com.dmzbettervisualforms.SsjArmorConfig;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Escolhe a textura da armadura para o jogador.
 *
 * <p>A roupa padrao fica neste addon em {@code dmz_ssj4_armors:textures/armor/<mesmo nome>.png}; outros
 * conjuntos ("perfis") ficam em {@code dmz_ssj4_armors:textures/armor/<perfil>/<mesmo nome>.png}, no
 * addon ou em qualquer resource pack.
 * Para a transicao, em vez de desenhar duas camadas, geramos texturas intermediarias (mistura
 * das duas, em {@link #STEPS} passos) e devolvemos a do passo atual. Assim o DMZ continua
 * desenhando a armadura do jeito dele e a transicao funciona em todos os caminhos de render
 * (corpo, camada customizada, mao em primeira pessoa, capa).</p>
 */
public final class ArmorBlender {

    public static final int STEPS = 12;
    private static final int MAX_BLENDS = 2048;
    private static final String DMZ_NAMESPACE = "dragonminez";
    private static final String ARMOR_DIR = "textures/armor/";

    private static final Map<ResourceLocation, Boolean> VARIANT_EXISTS = new HashMap<>();
    private static final Map<String, ResourceLocation> BLENDS = new java.util.LinkedHashMap<>(256, 0.75f, true);
    private static boolean loggedFallback;
    private static final Set<ResourceLocation> DYNAMIC_TEXTURES = new HashSet<>();
    private static final Set<String> FAILED = new HashSet<>();
    private static final Map<ResourceLocation, ResourceLocation> ARMLESS = new HashMap<>();
    private static final Map<ResourceLocation, ResourceLocation> BLANKS = new HashMap<>();

    /** Retangulos dos bracos num layout de skin 64x64: x, y, largura, altura (braco direito/esquerdo, camada de fora). */
    private static final int[][] ARM_RECTS = {{40, 16, 16, 16}, {32, 48, 16, 16}, {40, 32, 16, 16}, {48, 48, 16, 16}};

    private ArmorBlender() {
    }

    /**
     * @param original textura que o DMZ escolheu (ja considera roupa danificada etc.)
     * @return a mesma textura, a roupa do perfil da forma, ou uma mistura de duas
     */
    public static ResourceLocation apply(AbstractClientPlayer player, ResourceLocation original, net.minecraft.world.entity.EquipmentSlot slot) {
        if (!SsjArmorConfig.ENABLED.get()) return original;
        // Roupa rasgada do addon DMZ: Damaged Clothes (textura dinamica nas cores da roupa normal). Trabalhamos com a
        // textura inteira do DMZ de que ela saiu e, no fim, convertemos cada ponta da troca para a versao rasgada.
        ResourceLocation damaged = null;
        if (DamagedBridge.isDamaged(original)) {
            damaged = original;
            original = DamagedBridge.baseOf(damaged);
            if (original == null) return damaged;
        } else if (!DMZ_NAMESPACE.equals(original.getNamespace())) {
            return original;
        }

        String path = original.getPath();
        if (!path.startsWith(ARMOR_DIR)) return damaged != null ? damaged : original;

        FadeTracker.Frame frame = FadeTracker.frame(player);
        ResourceLocation from = withDamage(resolve(original, path, frame.from), original, damaged);
        ResourceLocation to = withDamage(resolve(original, path, frame.to), original, damaged);
        if (from.equals(to)) return from;

        float progress = frame.progress;
        // A dissolucao sempre vai da roupa "cheia" (com camisa) para a "vazia" (sem camisa), de cima para baixo, seja a
        // transformacao lenta ou a instantanea (nesta o DMZ entrega o par ao contrario). Na volta, o mesmo caminho ao contrario.
        if (density(to) > density(from)) {
            ResourceLocation swap = from;
            from = to;
            to = swap;
            progress = 1.0f - progress;
        }

        int step = Math.round(progress * STEPS);
        // particulas so nas formas SSJ4 GT e Daima (as outras trocas de roupa se desfazem sem particulas)
        boolean whole = FormMatcher.NAKED.equals(frame.from) || FormMatcher.NAKED.equals(frame.to);
        if (whole ? !keepsClothes(path) : (isSsj4(frame.from) || isSsj4(frame.to))) DissolveParticles.note(player, from, to, progress, whole, slot);
        if (step <= 0) return from;
        if (step >= STEPS) return to;
        return blended(from, to, step);
    }

    private static boolean isSsj4(@Nullable String profile) {
        return FormMatcher.SSJ4_GT.equals(profile) || FormMatcher.SSJ4_DAIMA.equals(profile);
    }

    /**
     * Com roupa rasgada: a textura da forma ({@code tex}) vira a versao rasgada dela. Sem rasgo ({@code damaged == null}) ou
     * quando a forma usa a roupa normal ({@code tex == original}), nada muda ou vale a propria roupa rasgada.
     */
    private static ResourceLocation withDamage(ResourceLocation tex, ResourceLocation original, @Nullable ResourceLocation damaged) {
        if (damaged == null) return tex;
        if (tex.equals(original)) return damaged;
        boolean variant = DmzBetterVisualForms.TEXTURE_NAMESPACE.equals(tex.getNamespace()) && !tex.getPath().startsWith("dynamic/");
        return DamagedBridge.convert(damaged, tex, variant);
    }

    /** Registra uma textura gerada (liberada em {@link #clear()} ou {@link #releaseDynamic}). */
    static ResourceLocation registerDynamic(String name, NativeImage image) {
        ResourceLocation location = new ResourceLocation(DmzBetterVisualForms.TEXTURE_NAMESPACE, "dynamic/" + name);
        Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(image));
        DYNAMIC_TEXTURES.add(location);
        return location;
    }

    static void releaseDynamic(ResourceLocation location) {
        if (DYNAMIC_TEXTURES.remove(location)) Minecraft.getInstance().getTextureManager().release(location);
    }

    /** Textura do perfil para esta peca; se o perfil nao tem a peca, vale a original do DMZ. */
    private static ResourceLocation resolve(ResourceLocation original, String path, @Nullable String profile) {
        if (profile == null) return original;
        if (FormMatcher.NO_ARMS.equals(profile)) return armless(original);
        if (FormMatcher.NAKED.equals(profile)) return keepsClothes(path) ? original : blank(original);
        String rest = path.substring(ARMOR_DIR.length());
        String variantPath = profile.isEmpty() ? path : ARMOR_DIR + profile + "/" + rest;
        ResourceLocation variant = new ResourceLocation(DmzBetterVisualForms.TEXTURE_NAMESPACE, variantPath);
        if (variantExists(variant)) return variant;
        return original;
    }

    private static final Map<ResourceLocation, Integer> DENSITY = new HashMap<>();

    /** Quantos pixels opacos a textura tem (a mais "cheia" e a que tem a camisa). */
    private static int density(ResourceLocation location) {
        Integer cached = DENSITY.get(location);
        if (cached != null) return cached;
        if (!RenderSystem.isOnRenderThread()) return 0;
        int count = 0;
        try (NativeImage image = read(location)) {
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    if (((image.getPixelRGBA(x, y) >>> 24) & 0xFF) != 0) count++;
                }
            }
        } catch (Exception e) {
            // nao conseguiu ler: conta como 0 e nao tenta de novo
        }
        DENSITY.put(location, count);
        return count;
    }

    /** Chamado quando os resource packs recarregam: descarta caches e texturas geradas. */
    public static void clear() {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        for (ResourceLocation location : DYNAMIC_TEXTURES) {
            textures.release(location);
        }
        DYNAMIC_TEXTURES.clear();
        BLENDS.clear();
        ARMLESS.clear();
        BLANKS.clear();
        DENSITY.clear();
        VARIANT_EXISTS.clear();
        FAILED.clear();
        FadeTracker.clear();
        DissolveParticles.clear();
        DamagedBridge.clear();
        ArmorContext.reset();
    }

    /** A textura original com os bracos apagados (gerada uma vez); fora da thread de render devolve a original. */
    private static ResourceLocation armless(ResourceLocation original) {
        ResourceLocation cached = ARMLESS.get(original);
        if (cached != null) return cached;
        if (!RenderSystem.isOnRenderThread()) return original;

        NativeImage output = null;
        try (NativeImage source = read(original)) {
            int width = source.getWidth();
            int height = source.getHeight();
            output = new NativeImage(NativeImage.Format.RGBA, width, height, false);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    output.setPixelRGBA(x, y, insideArm(x * 64 / width, y * 64 / height) ? 0 : source.getPixelRGBA(x, y));
                }
            }
            ResourceLocation location = new ResourceLocation(DmzBetterVisualForms.TEXTURE_NAMESPACE,
                    "dynamic/armless_" + sanitize(original.toString()) + "_" + Integer.toHexString(original.hashCode()));
            Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(output));
            output = null;
            DYNAMIC_TEXTURES.add(location);
            ARMLESS.put(original, location);
            return location;
        } catch (Exception e) {
            ARMLESS.put(original, original); // nao tenta de novo ate recarregar
            DmzBetterVisualForms.LOGGER.warn("[dmz_better_visual_forms] nao foi possivel gerar a roupa sem manga de {}.", original, e);
            return original;
        } finally {
            if (output != null) output.close();
        }
    }

    /** Armaduras saiyajins (lista da config) nao se rasgam no Oozaru. */
    private static boolean keepsClothes(String path) {
        String name = path.substring(ARMOR_DIR.length()).toLowerCase(Locale.ROOT);
        for (String entry : SsjArmorConfig.OOZARU_KEEP_CLOTHES.get()) {
            if (!entry.isBlank() && name.contains(entry.trim().toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    /** Textura toda transparente do tamanho da original (roupa rasgada por inteiro); fora da thread de render devolve a original. */
    private static ResourceLocation blank(ResourceLocation original) {
        ResourceLocation cached = BLANKS.get(original);
        if (cached != null) return cached;
        if (!RenderSystem.isOnRenderThread()) return original;
        try (NativeImage source = read(original)) {
            NativeImage output = new NativeImage(NativeImage.Format.RGBA, source.getWidth(), source.getHeight(), true);
            ResourceLocation location = new ResourceLocation(DmzBetterVisualForms.TEXTURE_NAMESPACE,
                    "dynamic/blank_" + sanitize(original.toString()) + "_" + Integer.toHexString(original.hashCode()));
            Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(output));
            DYNAMIC_TEXTURES.add(location);
            BLANKS.put(original, location);
            return location;
        } catch (Exception e) {
            BLANKS.put(original, original);
            DmzBetterVisualForms.LOGGER.warn("[dmz_better_visual_forms] nao foi possivel gerar a textura vazia de {}.", original, e);
            return original;
        }
    }

    private static boolean insideArm(int x, int y) {
        for (int[] r : ARM_RECTS) {
            if (x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]) return true;
        }
        return false;
    }

    private static boolean variantExists(ResourceLocation variant) {
        return VARIANT_EXISTS.computeIfAbsent(variant,
                location -> Minecraft.getInstance().getResourceManager().getResource(location).isPresent());
    }

    private static ResourceLocation blended(ResourceLocation original, ResourceLocation variant, int step) {
        String key = original + "|" + variant + "#" + step;
        ResourceLocation cached = BLENDS.get(key);
        if (cached != null) return cached;

        ResourceLocation result;
        if (BLENDS.size() >= MAX_BLENDS) evictOldBlends();
        if (FAILED.contains(key) || !RenderSystem.isOnRenderThread()) {
            if (!loggedFallback) {
                loggedFallback = true;
                DmzBetterVisualForms.LOGGER.warn("[dmz_better_visual_forms] troca direta de roupa ({}) para {}.",
                        FAILED.contains(key) ? "a geracao desta transicao falhou antes" : "fora da thread de render", key);
            }
            result = hardSwitch(original, variant, step);
            // Nao guarda: se foi so falta de thread/limite, tenta de novo depois.
            return result;
        }

        result = createBlend(original, variant, step, key);
        BLENDS.put(key, result);
        return result;
    }

    /** Cache cheio: libera as transicoes menos usadas em vez de trocar tudo "no seco" para sempre. */
    private static void evictOldBlends() {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        java.util.Iterator<Map.Entry<String, ResourceLocation>> it = BLENDS.entrySet().iterator();
        for (int i = 0; i < 128 && it.hasNext(); i++) {
            ResourceLocation location = it.next().getValue();
            it.remove();
            if (DYNAMIC_TEXTURES.remove(location)) textures.release(location);
        }
    }

    private static ResourceLocation hardSwitch(ResourceLocation original, ResourceLocation variant, int step) {
        return step * 2 >= STEPS ? variant : original;
    }

    private static ResourceLocation createBlend(ResourceLocation original, ResourceLocation variant, int step, String key) {
        float t = step / (float) STEPS;
        NativeImage output = null;
        try (NativeImage from = read(original); NativeImage to = read(variant)) {
            int width = to.getWidth();
            int height = to.getHeight();
            int fromWidth = from.getWidth();
            int fromHeight = from.getHeight();

            output = new NativeImage(NativeImage.Format.RGBA, width, height, false);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int a = from.getPixelRGBA(x * fromWidth / width, y * fromHeight / height);
                    int b = to.getPixelRGBA(x, y);
                    output.setPixelRGBA(x, y, mix(a, b, t, threshold(x, y * 64 / height)));
                }
            }

            ResourceLocation location = new ResourceLocation(DmzBetterVisualForms.TEXTURE_NAMESPACE,
                    "dynamic/" + sanitize(key) + "_" + Integer.toHexString(key.hashCode()));
            Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(output));
            output = null; // agora e responsabilidade do DynamicTexture
            DYNAMIC_TEXTURES.add(location);
            return location;
        } catch (Exception e) {
            if (FAILED.add(key)) {
                DmzBetterVisualForms.LOGGER.warn("Nao foi possivel gerar a transicao de {} (passo {}); usando troca direta.",
                        original, step, e);
            }
            return hardSwitch(original, variant, step);
        } finally {
            if (output != null) output.close();
        }
    }

    static NativeImage read(ResourceLocation location) throws IOException {
        if (location.getPath().startsWith("dynamic/")) {
            // texturas geradas (nossas ou do addon Damaged Clothes) nao estao nos resource packs
            NativeImage copy = DamagedBridge.copyOfDynamic(location);
            if (copy != null) return copy;
        }
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(location)) {
            return NativeImage.read(in);
        }
    }

    /**
     * Mistura dois pixels ABGR.
     *
     * <p>A armadura do DMZ e desenhada com um render type "cutout": o pixel ou aparece inteiro ou
     * some, nao existe meia transparencia. Por isso um pixel que so existe numa das roupas
     * (a camisa que some no SSJ4, a munhequeira que aparece...) nao pode simplesmente ficar mais
     * ou menos transparente: ele "dissolve", aparecendo/sumindo em pontos espalhados conforme o
     * progresso. O mesmo ponto usa sempre o mesmo limiar, entao ida e volta sao a mesma animacao
     * ao contrario. Pixels que existem nas duas roupas misturam a cor normalmente.</p>
     */
    private static int mix(int a, int b, float t, float threshold) {
        int alphaA = (a >>> 24) & 0xFF;
        int alphaB = (b >>> 24) & 0xFF;

        if (alphaA == 0 && alphaB == 0) return 0;
        if (alphaB == 0) return threshold >= t ? a : 0;   // so na roupa antiga: some quando t passa do limiar
        if (alphaA == 0) return threshold < t ? b : 0;    // so na roupa da forma: aparece quando t passa do limiar

        float weightA = alphaA * (1.0f - t);
        float weightB = alphaB * t;
        float total = weightA + weightB;
        int red = channel(a & 0xFF, b & 0xFF, weightA, weightB, total);
        int green = channel((a >>> 8) & 0xFF, (b >>> 8) & 0xFF, weightA, weightB, total);
        int blue = channel((a >>> 16) & 0xFF, (b >>> 16) & 0xFF, weightA, weightB, total);
        int alpha = Math.round(alphaA * (1.0f - t) + alphaB * t);
        return (alpha << 24) | (blue << 16) | (green << 8) | red;
    }

    /**
     * Limiar fixo (0..1) por pixel. Mistura a altura na peca (topo some primeiro, base por ultimo, nos layouts
     * de skin de 64 px onde cada peca tem linhas de 4 a 15 dentro do bloco de 16) com um pouco de ruido,
     * para nao ficar uma linha reta. Linhas fora das pecas (cabeca etc.) usam so o ruido.
     */
    static float threshold(int x, int y) {
        float noise = noise(x, y);
        if (y < 16) return noise;
        // munhequeira (4 linhas de baixo dos bracos): so o ruido, para nao ser sempre a ultima a sumir
        if ((y & 15) >= 12 && insideArm(x, y)) return noise;
        float s = Math.max(0.0f, Math.min(1.0f, ((y & 15) - 4) / 11.0f));
        return Math.min(1.0f, 0.78f * s + 0.22f * noise);
    }

    /** Ruido fixo (0..1) por pixel, espalhado de forma irregular. */
    private static float noise(int x, int y) {
        int h = x * 0x1F123BB5 + y * 0x5F356495;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        return (h >>> 8) / (float) (1 << 24);
    }

    private static int channel(int a, int b, float weightA, float weightB, float total) {
        int value = Math.round((a * weightA + b * weightB) / total);
        return Math.max(0, Math.min(255, value));
    }

    private static String sanitize(String key) {
        String name = key.toLowerCase(Locale.ROOT)
                .replace("textures/armor/", "")
                .replace(".png", "")
                .replace('#', '_');
        StringBuilder out = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.' || c == '/';
            out.append(ok ? c : '_');
        }
        return out.toString();
    }
}
