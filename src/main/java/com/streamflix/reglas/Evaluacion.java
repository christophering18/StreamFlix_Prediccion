package com.streamflix.reglas;

import java.util.List;

/**
 * Resultado del árbol de reglas para un caso.
 * Solo hay dos clases de salida: "Recomendar" o "No recomendar".
 * Los puntos son un cálculo auxiliar, no una tercera categoría.
 */
public final class Evaluacion {

    /** Umbral del árbol del equipo: con 6 puntos o más se recomienda. */
    public static final int UMBRAL = 6;

    private final Caso caso;
    private final boolean descartada;
    private final int puntosVisualizacion;
    private final int puntosCalificacion;
    private final int puntosPopularidad;
    private final List<Paso> pasos;

    Evaluacion(Caso caso, boolean descartada, int puntosVisualizacion, int puntosCalificacion,
               int puntosPopularidad, List<Paso> pasos) {
        this.caso = caso;
        this.descartada = descartada;
        this.puntosVisualizacion = puntosVisualizacion;
        this.puntosCalificacion = puntosCalificacion;
        this.puntosPopularidad = puntosPopularidad;
        this.pasos = List.copyOf(pasos);
    }

    public int getTotal() {
        return puntosVisualizacion + puntosCalificacion + puntosPopularidad;
    }

    public boolean isRecomendada() {
        return !descartada && getTotal() >= UMBRAL;
    }

    public String getClasificacion() {
        return isRecomendada() ? "Recomendar" : "No recomendar";
    }

    public Caso getCaso() { return caso; }
    public boolean isDescartada() { return descartada; }
    public int getPuntosVisualizacion() { return puntosVisualizacion; }
    public int getPuntosCalificacion() { return puntosCalificacion; }
    public int getPuntosPopularidad() { return puntosPopularidad; }
    public List<Paso> getPasos() { return pasos; }
}
