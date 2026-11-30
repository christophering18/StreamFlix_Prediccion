package com.streamflix.modelo;

import java.time.LocalDate;

/**
 * Una fila del dataset: el usuario vio (parte de) una película.
 * Se identifica por el par usuario-película (no hay columna de ID).
 * estrellas es null cuando no calificó; solo puede calificar si la vio completa (100 %).
 */
public final class Interaccion {

    /** Una película "le gustó" cuando la calificó con 4 o 5 estrellas. */
    public static final int ESTRELLAS_LE_GUSTO = 4;

    private final Usuario usuario;
    private final Pelicula pelicula;
    private final int porcentajeVisto;
    private final Integer estrellas;
    private final LocalDate fecha;

    public Interaccion(Usuario usuario, Pelicula pelicula, int porcentajeVisto, Integer estrellas, LocalDate fecha) {
        this.usuario = usuario;
        this.pelicula = pelicula;
        this.porcentajeVisto = porcentajeVisto;
        this.estrellas = estrellas;
        this.fecha = fecha;
    }

    /** Etiqueta le_gusto: 1 si hay 4 o 5 estrellas; 0 en los demás registros (incluye los no calificados). */
    public boolean leGusto() {
        return estrellas != null && estrellas >= ESTRELLAS_LE_GUSTO;
    }

    public boolean isCalificada() {
        return estrellas != null;
    }

    public Usuario getUsuario() { return usuario; }
    public Pelicula getPelicula() { return pelicula; }
    public int getPorcentajeVisto() { return porcentajeVisto; }
    public Integer getEstrellas() { return estrellas; }
    public LocalDate getFecha() { return fecha; }

    @Override
    public String toString() {
        return usuario.getNombreUsuario() + " -> " + pelicula.getTitulo() + " (" + porcentajeVisto + " %, "
                + (estrellas == null ? "sin calificar" : estrellas + " estrellas") + ")";
    }
}
