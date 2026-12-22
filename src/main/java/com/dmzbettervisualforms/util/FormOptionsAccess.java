package com.dmzbettervisualforms.util;

import com.dragonminez.common.config.FormConfig;

import javax.annotation.Nullable;

/** Implemented on {@code FormConfig.FormData} by {@code FormDataMixin}. All getters are null-safe. */
public interface FormOptionsAccess {

    /** Hair/eyebrow/tail tint color of this form. Empty = the form's own tintColor. */
    String dmzfo$hairTintColor();

    /** Hair/eyebrow/tail tint intensity of this form. Negative = the form's own tintIntensity. */
    double dmzfo$hairTintIntensity();

    boolean dmzfo$forceTiedTail();

    boolean dmzfo$forceLooseTail();

    /** Default true (vanilla behavior). */
    boolean dmzfo$stackTintAffectsHairAndTail();

    /** Negative = use the stack form's own intensity. */
    double dmzfo$stackTintHairAndTailIntensity();

    /** Skin tint color while a stack form is active (set on the BASE form). Empty = the stack form's own tintColor. */
    String dmzfo$stackTintColor();

    /** Skin tint intensity while a stack form is active (set on the BASE form). Negative = the stack form's own. */
    double dmzfo$stackTintIntensity();

    /** Outline primary color while a stack form is active (set on the BASE form). Empty or "#" = the stack form's own. */
    String dmzfo$stackOutlinePrimaryColor();

    /** Multiplies the STACK form's own outline thickness while it is active (set on the BASE form). 1.0 = unchanged. */
    double dmzfo$stackOutlineThicknessMultiplicator();

    /** "pulse" or "gradient" for the stack form's outline (set on the BASE form). Empty = the stack form's own. */
    String dmzfo$stackOutlineColorMode();

    /** RGB 0..1, or null when empty/invalid (= game default). */
    @Nullable
    float[] dmzfo$scleraRgb();

    boolean dmzfo$noEyebrows();

    boolean dmzfo$eyeliner();

    @Nullable
    float[] dmzfo$eyelinerRgb();

    /** Default true. */
    boolean dmzfo$chargeKiAnimation();

    /** "default", "none" (idle) or "overcharge" (base.ki_overcharge). */
    String dmzfo$chargeKiMode();

    /** Olhos Descontrolados: a forma usa uncontrolledEye1Color/uncontrolledEye2Color quando o modo global permite. */
    /** 0 = false (olho comum), 1 = true (olho descontrolado conforme o modo global; calmo = comum), 2 = "always" (sempre descontrolado). */
    int dmzfo$uncontrolledMode();

    /** uncontrolledEyesOnTransform: so pisca com a cor descontrolada na hora de se transformar. */
    boolean dmzfo$uncontrolledOnTransform();

    @Nullable
    float[] dmzfo$uncontrolledEye1Rgb();

    @Nullable
    float[] dmzfo$uncontrolledEye2Rgb();

    /** DMZ Blink eyes: "auto", "angular" (always), "power50" (angular at >=50% power release), "power80" (>=80%) or "normal" (never). */
    String dmzfo$eyeShape();

    /**
     * A cached copy of this form with another tint: {@code color} null/empty keeps the form's own tintColor,
     * {@code intensity} negative keeps the form's own tintIntensity. Null if the copy failed.
     */
    @Nullable
    FormConfig.FormData dmzfo$tintVariant(@Nullable String color, double intensity);
}
