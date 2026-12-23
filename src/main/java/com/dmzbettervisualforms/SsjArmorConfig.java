package com.dmzbettervisualforms;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/**
 * Configuracao do cliente: config/dmz_better_visual_forms-client.toml.
 * As formas que trocam de roupa ficam em dmz_better_visual_forms-forms.json.
 * As opcoes de Estado de Aura e Raios tambem aparecem no menu Visuais do DragonMine Z.
 */
public final class SsjArmorConfig {

    /** Estado de Aura ao Transformar. */
    /** Quanto tempo a aura fica ligada pela tecla da aura. */
    public enum AuraKeyDuration {
        SECONDS_2(2), SECONDS_5(5), SECONDS_10(10), ALWAYS(0);

        public final int seconds;

        AuraKeyDuration(int seconds) {
            this.seconds = seconds;
        }
    }

    public enum AuraStateMode {
        DISABLED, TEMPORARY, ALWAYS;

        public AuraStateMode next(int delta) {
            AuraStateMode[] all = values();
            return all[Math.floorMod(ordinal() + delta, all.length)];
        }
    }

    /** Raios das transformacoes. */
    public enum RayMode {
        OFF, REDUCED, ALWAYS;

        public RayMode next(int delta) {
            RayMode[] all = values();
            return all[Math.floorMod(ordinal() + delta, all.length)];
        }
    }

    /** Contornos de Transformacao (alem de ligado/desligado do DMZ): REDUCED = so ao transformar e com aura de ki. */
    public enum OutlineMode {
        REDUCED, ALWAYS
    }

    /** Olhos Descontrolados. */
    public enum EyeMode {
        DISABLED, TEMPORARY, ALWAYS
    }

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.EnumValue<OutlineMode> OUTLINE_MODE;
    public static final ForgeConfigSpec.IntValue OUTLINE_TEMP_SECONDS;
    public static final ForgeConfigSpec.EnumValue<EyeMode> UNCONTROLLED_EYES;
    public static final ForgeConfigSpec.IntValue UNCONTROLLED_EYES_SECONDS;
    public static final ForgeConfigSpec.BooleanValue EYE_FLICKER;
    public static final ForgeConfigSpec.BooleanValue FLOATING_ROCKS;
    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.BooleanValue DISSOLVE_PARTICLES;
    public static final ForgeConfigSpec.IntValue DISSOLVE_PARTICLE_COUNT;
    public static final ForgeConfigSpec.EnumValue<AuraStateMode> AURA_STATE;
    public static final ForgeConfigSpec.IntValue AURA_TEMP_SECONDS;
    public static final ForgeConfigSpec.EnumValue<AuraKeyDuration> AURA_KEY_DURATION;
    public static final ForgeConfigSpec.BooleanValue AURA_ON_CHARGE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AURA_CHARGE_COLORED;
    public static final ForgeConfigSpec.BooleanValue KEY_HINTS;
    public static final ForgeConfigSpec.EnumValue<RayMode> RAYS;
    public static final ForgeConfigSpec.IntValue RAYS_TEMP_SECONDS;
    public static final ForgeConfigSpec.BooleanValue OOZARU_TEAR_CLOTHES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> OOZARU_KEEP_CLOTHES;
    public static final ForgeConfigSpec.BooleanValue FALSE_FORM_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> FALSE_FORM_PAIRS;
    public static final ForgeConfigSpec.DoubleValue FALSE_FORM_MAX_CHANCE;
    public static final ForgeConfigSpec.DoubleValue FALSE_FORM_ZERO_AT_MASTERY;
    public static final ForgeConfigSpec.DoubleValue FALSE_FORM_COMMON_BELOW;
    public static final ForgeConfigSpec.BooleanValue TIARA_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> TIARA_PAIRS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> HIDDEN_FORMS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("general");

        ENABLED = builder
                .comment("Liga/desliga a troca de textura das roupas por forma.")
                .define("enabled", true);

        DISSOLVE_PARTICLES = builder
                .comment("Solta particulas de 1 a 3 pixels (cor exata, caem como folhas) da roupa enquanto ela se desfaz na transformacao.")
                .define("dissolveParticles", true);

        DISSOLVE_PARTICLE_COUNT = builder
                .comment("Quantas particulas saem, no maximo, em cada dissolucao completa da roupa.")
                .defineInRange("dissolveParticleCount", 40, 1, 1000);

        AURA_STATE = builder
                .comment("Estado de Aura ao Transformar.",
                        "DISABLED = usa o do proprio jogo; TEMPORARY = aura por alguns segundos depois de transformar;",
                        "ALWAYS = Estado de Aura do jogo ligado enquanto estiver transformado.")
                .defineEnum("auraState", AuraStateMode.DISABLED);

        AURA_TEMP_SECONDS = builder
                .comment("Quanto tempo (segundos) a aura fica no modo TEMPORARY.")
                .defineInRange("auraStateSeconds", 10, 1, 120);

        AURA_KEY_DURATION = builder
                .comment("Estado de Aura Ativa: quanto tempo a aura fica ligada ao apertar a tecla da aura (Controles).",
                        "SECONDS_2, SECONDS_5, SECONDS_10 ou ALWAYS (ate apertar de novo; liga a aura permanente da roda de utilidades).",
                        "Apertar de novo com a aura ligada a desliga.")
                .defineEnum("auraKeyDuration", AuraKeyDuration.SECONDS_5);

        AURA_ON_CHARGE = builder
                .comment("Aura ao Carregar Ataques: a aura liga sozinha enquanto voce segura um ataque de Ki e para quando ele e lancado.")
                .define("auraOnChargeAttacks", false);

        AURA_CHARGE_COLORED = builder
                .comment("Ataques (id da tecnica) cuja cor substitui a cor da aura principal enquanto carregam, com auraOnChargeAttacks ligado.",
                        "A aura secundaria do Kaioken nao muda.")
                .defineListAllowEmpty("auraOnChargeColored", List.of("galick_gun"), o -> o instanceof String);

        KEY_HINTS = builder
                .comment("Legendas em Atalhos: mostra uma mensagem na tela quando voce usa os atalhos deste mod.")
                .define("keyHints", true);

        RAYS = builder
                .comment("Raios das transformacoes.",
                        "OFF = nenhum raio de transformacao; REDUCED = so ao transformar (alguns segundos), ao usar a aura de ki ou com o Estado de Aura ligado;",
                        "ALWAYS = igual ao DMZ original.")
                .defineEnum("rays", RayMode.ALWAYS);

        RAYS_TEMP_SECONDS = builder
                .comment("Quanto tempo (segundos) os raios aparecem depois de transformar no modo REDUCED.")
                .defineInRange("raysSeconds", 5, 1, 120);

        OUTLINE_MODE = builder
                .comment("Contornos de Transformacao (o liga/desliga continua sendo o do DMZ e o atalho F7).",
                        "ALWAYS = igual ao DMZ; REDUCED = so ao transformar (alguns segundos) e ao usar a aura de ki.")
                .defineEnum("outlines", OutlineMode.ALWAYS);

        OUTLINE_TEMP_SECONDS = builder
                .comment("Quanto tempo (segundos) o contorno aparece depois de transformar no modo REDUCED.")
                .defineInRange("outlinesSeconds", 5, 1, 120);

        UNCONTROLLED_EYES = builder
                .comment("Olhos Descontrolados (formas com uncontrolledEyes=true): usam uncontrolledEye1Color/uncontrolledEye2Color.",
                        "ALWAYS = sempre; TEMPORARY = so ao transformar e com a aura de ki (volta devagar ao olho comum); DISABLED = olho comum (eye1Color/eye2Color).")
                .defineEnum("uncontrolledEyes", EyeMode.ALWAYS);

        UNCONTROLLED_EYES_SECONDS = builder
                .comment("Quanto tempo (segundos) os olhos ficam descontrolados depois de transformar no modo TEMPORARY.")
                .defineInRange("uncontrolledEyesSeconds", 10, 1, 120);

        EYE_FLICKER = builder
                .comment("Cor do olho piscando entre a cor antiga e a nova ao se transformar numa forma de Olhos Descontrolados.")
                .define("uncontrolledEyesFlicker", true);

        FLOATING_ROCKS = builder
                .comment("Pedras que sobem ao carregar ki (particulas do DMZ). false = remove.")
                .define("floatingRocks", true);

        OOZARU_TEAR_CLOTHES = builder
                .comment("Ao virar Oozaru a roupa inteira se rasga (dissolve + particulas), menos as armaduras saiyajins.")
                .define("oozaruTearClothes", true);

        OOZARU_KEEP_CLOTHES = builder
                .comment("Roupas que NAO se rasgam no Oozaru (armaduras saiyajins). Basta o nome aparecer no nome da roupa,",
                        "ex.: \"bardock\" vale para bardock_armor e bardockdbs_armor.")
                .defineListAllowEmpty("oozaruKeepClothes", List.of("bardock", "broly", "gine", "king_vegeta", "raditz", "turles",
                        "vegeta_saiyan", "vegetaz_armor", "vegetanamek", "vegetasuper"), o -> o instanceof String);

        builder.pop();

        builder.push("falseForm");

        FALSE_FORM_ENABLED = builder
                .comment("SSJ Falso (so visual): ao se transformar, as formas de falseFormPairs podem aparecer com a aparencia de outra forma.",
                        "Nome, poder, ki e maestria continuam os da forma original. O primeiro despertar nunca e falso.")
                .define("enabled", true);

        FALSE_FORM_PAIRS = builder
                .comment("Pares \"forma que sorteia=forma usada como aparencia\", no formato grupo:forma=grupo:forma.",
                        "A aparencia (aura, outline, olhos, tint, modelo, cabelo, animacao) e lida da forma falsa do proprio DMZ.")
                .defineListAllowEmpty("pairs", List.of("ssgrades:supersaiyan=falseform:falsesupersaiyan"), o -> o instanceof String);

        FALSE_FORM_MAX_CHANCE = builder
                .comment("Chance (%) da aparencia falsa no inicio (logo depois de alwaysCommonBelowMastery). A chance cai linearmente ate 0% em zeroAtMastery.",
                        "Baixa de proposito: o SSJ Falso e uma referencia rara, nao a regra.")
                .defineInRange("maxChancePercent", 8.0, 0.0, 100.0);

        FALSE_FORM_ZERO_AT_MASTERY = builder
                .comment("Maestria (%) a partir da qual a aparencia falsa nunca mais aparece.",
                        "chance = maxChance * (1 - maestria / zeroAtMastery)")
                .defineInRange("zeroAtMastery", 40.0, 1.0, 100.0);

        FALSE_FORM_COMMON_BELOW = builder
                .comment("Abaixo desta maestria (%) a forma e SEMPRE a comum (o comeco da maestria nunca e falso).")
                .defineInRange("alwaysCommonBelowMastery", 5.0, 0.0, 100.0);

        builder.pop();

        builder.push("tiara");

        TIARA_ENABLED = builder
                .comment("Tiara das Joias de Controle: as formas de pairs ganham a aparencia (menos o tamanho) da forma indicada, e o Ikari deixa de ganhar a do DMZ.")
                .define("enabled", true);

        TIARA_PAIRS = builder
                .comment("Pares \"forma que muda=forma usada como aparencia\". A aparencia pode ser \"grupo:forma\" ou so o nome da forma (procura em todos os grupos).")
                .defineListAllowEmpty("pairs", List.of("ssgrades:supersaiyan=restrainedsupersaiyan", "supersaiyan:supersaiyanmastered=restrainedsupersaiyan"),
                        o -> o instanceof String);

        builder.pop();

        HIDDEN_FORMS = builder
                .comment("Formas que NAO aparecem na arvore de formas do menu de habilidades (servem so de molde visual).",
                        "Cada item e \"grupo:forma\" ou so o nome da forma.")
                .defineListAllowEmpty("hiddenFromSkillsMenu", List.of("restrainedsupersaiyan"), o -> o instanceof String);

        SPEC = builder.build();
    }

    private SsjArmorConfig() {
    }

    /** Salva no disco depois de mudar um valor pelo menu. */
    public static void save() {
        try {
            SPEC.save();
        } catch (RuntimeException ignored) {
            // config ainda nao carregada: o valor fica so em memoria
        }
    }
}
