package com.streamflix.modelo;

/** Resumen del comportamiento de los usuarios con una película (se calcula, no se lee del CSV). */
public final class EstadisticaPelicula {

    private final Pelicula pelicula;
    private final int vistas;
    private final double promedioVisto;      // 0 si nadie la vio
    private final double promedioEstrellas;  // 0 si nadie la calificó
    private final int calificaciones;
    private final int puesto;                // 1 = la más vista

    public EstadisticaPelicula(Pelicula pelicula, int vistas, double promedioVisto,
                               double promedioEstrellas, int calificaciones, int puesto) {
        this.pelicula = pelicula;
        this.vistas = vistas;
        this.promedioVisto = promedioVisto;
        this.promedioEstrellas = promedioEstrellas;
        this.calificaciones = calificaciones;
        this.puesto = puesto;
    }

    public Pelicula getPelicula() { return pelicula; }
    public int getVistas() { return vistas; }
    public double getPromedioVisto() { return promedioVisto; }
    public double getPromedioEstrellas() { return promedioEstrellas; }
    public int getCalificaciones() { return calificaciones; }
    public int getPuesto() { return puesto; }
}
