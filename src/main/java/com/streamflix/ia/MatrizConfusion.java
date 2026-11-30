package com.streamflix.ia;

/** Matriz de confusión para la clase positiva "le gustó" (Sí). */
public final class MatrizConfusion {

    private int verdaderosPositivos;
    private int falsosPositivos;
    private int verdaderosNegativos;
    private int falsosNegativos;

    public void registrar(boolean real, boolean predicho) {
        if (real && predicho) {
            verdaderosPositivos++;
        } else if (!real && predicho) {
            falsosPositivos++;
        } else if (!real) {
            verdaderosNegativos++;
        } else {
            falsosNegativos++;
        }
    }

    public void sumar(MatrizConfusion otra) {
        verdaderosPositivos += otra.verdaderosPositivos;
        falsosPositivos += otra.falsosPositivos;
        verdaderosNegativos += otra.verdaderosNegativos;
        falsosNegativos += otra.falsosNegativos;
    }

    public int total() {
        return verdaderosPositivos + falsosPositivos + verdaderosNegativos + falsosNegativos;
    }

    /** Aciertos / total. */
    public double exactitud() {
        return dividir(verdaderosPositivos + verdaderosNegativos, total());
    }

    /** De lo que predijo "Sí", cuánto era realmente "Sí". */
    public double precision() {
        return dividir(verdaderosPositivos, verdaderosPositivos + falsosPositivos);
    }

    /** De lo que realmente era "Sí", cuánto encontró (recall). */
    public double sensibilidad() {
        return dividir(verdaderosPositivos, verdaderosPositivos + falsosNegativos);
    }

    /** Media armónica de precisión y sensibilidad. */
    public double f1() {
        double p = precision();
        double s = sensibilidad();
        return p + s == 0 ? 0 : 2 * p * s / (p + s);
    }

    private static double dividir(int a, int b) {
        return b == 0 ? 0.0 : (double) a / b;
    }

    public int getVerdaderosPositivos() { return verdaderosPositivos; }
    public int getFalsosPositivos() { return falsosPositivos; }
    public int getVerdaderosNegativos() { return verdaderosNegativos; }
    public int getFalsosNegativos() { return falsosNegativos; }

    @Override
    public String toString() {
        return String.format("                 Predijo Sí   Predijo No%n"
                        + "  Real Sí     %10d   %10d%n"
                        + "  Real No     %10d   %10d",
                verdaderosPositivos, falsosNegativos, falsosPositivos, verdaderosNegativos);
    }
}
