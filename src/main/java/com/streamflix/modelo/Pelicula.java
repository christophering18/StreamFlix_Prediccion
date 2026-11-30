package com.streamflix.modelo;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Una película del catálogo. El dataset no tiene columnas de ID: la película se identifica
 * por su título (único en el catálogo) y se crea una sola instancia por título.
 */
public final class Pelicula {

    private final String titulo;
    private final List<String> generos;
    private final int califEdad;
    private final int duracionMin;
    private final int anio;
    private final LocalDate fechaAgregada;
    private final String sinopsis;

    public Pelicula(String titulo, List<String> generos, int califEdad,
                    int duracionMin, int anio, LocalDate fechaAgregada, String sinopsis) {
        this.titulo = titulo;
        this.generos = List.copyOf(generos);
        this.califEdad = califEdad;
        this.duracionMin = duracionMin;
        this.anio = anio;
        this.fechaAgregada = fechaAgregada;
        this.sinopsis = sinopsis;
    }

    public boolean tieneGenero(String genero) {
        return generos.contains(genero);
    }

    /** true si las dos instancias describen exactamente la misma película (sirve para validar filas repetidas). */
    public boolean mismosDatos(Pelicula o) {
        return titulo.equals(o.titulo) && generos.equals(o.generos)
                && califEdad == o.califEdad && duracionMin == o.duracionMin && anio == o.anio
                && fechaAgregada.equals(o.fechaAgregada) && sinopsis.equals(o.sinopsis);
    }

    public String getTitulo() { return titulo; }
    public List<String> getGeneros() { return generos; }
    public int getCalifEdad() { return califEdad; }
    public int getDuracionMin() { return duracionMin; }
    public int getAnio() { return anio; }
    public LocalDate getFechaAgregada() { return fechaAgregada; }
    public String getSinopsis() { return sinopsis; }

    @Override public boolean equals(Object o) { return o instanceof Pelicula p && p.titulo.equals(titulo); }
    @Override public int hashCode() { return Objects.hash(titulo); }
    @Override public String toString() { return titulo + " (" + anio + ")"; }
}
