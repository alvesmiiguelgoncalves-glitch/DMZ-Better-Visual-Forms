package com.dmzbettervisualforms.util;

/** Estado compartilhado entre os mixins do shader de contorno (campos estaticos de um mixin nao sao acessiveis de outro). */
public final class OutlineState {
    /** true = o shader de contorno esta carregado mas dormindo (sem ninguem com contorno): nao deve desenhar nada. */
    public static volatile boolean sleeping;

    private OutlineState() {
    }
}
