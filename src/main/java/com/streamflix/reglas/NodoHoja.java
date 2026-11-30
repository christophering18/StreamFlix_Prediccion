package com.streamflix.reglas;

/** Hoja: entrega los puntos de la etapa o indica que la película se descarta (No recomendar). */
public final class NodoHoja extends Nodo {

    private final int puntos;
    private final boolean descarta;

    public NodoHoja(String texto, int puntos, boolean descarta) {
        super(texto);
        this.puntos = puntos;
        this.descarta = descarta;
    }

    public int getPuntos() { return puntos; }
    public boolean isDescarta() { return descarta; }

    @Override public boolean esHoja() { return true; }
    @Override public int contarNodos() { return 1; }
    @Override public int contarPreguntas() { return 0; }
}
