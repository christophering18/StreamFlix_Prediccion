package com.streamflix.reglas;

import com.streamflix.modelo.EstadisticaPelicula;
import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;
import com.streamflix.modelo.Usuario;

import java.util.Set;

/**
 * Los datos de UNA pareja usuario-película que necesita el árbol de reglas para responder sus preguntas.
 *
 * - Si el usuario aún no vio la película se usan los promedios de los demás usuarios.
 * - Si ya la vio se usa su propia interacción (cuánto vio y sus estrellas).
 */
public final class Caso {

    private final Usuario usuario;
    private final Pelicula pelicula;
    private final int coincidencias;
    private final boolean apta;
    private final double porcentajeVisto;
    private final double estrellas;
    private final int calificaciones;
    private final int puesto;
    private final boolean datosPropios;

    private Caso(Usuario usuario, Pelicula pelicula, Set<String> gustos, double porcentajeVisto,
                 double estrellas, int calificaciones, int puesto, boolean datosPropios) {
        this.usuario = usuario;
        this.pelicula = pelicula;
        this.coincidencias = (int) pelicula.getGeneros().stream().filter(gustos::contains).count();
        this.apta = usuario.puedeVer(pelicula);
        this.porcentajeVisto = porcentajeVisto;
        this.estrellas = estrellas;
        this.calificaciones = calificaciones;
        this.puesto = puesto;
        this.datosPropios = datosPropios;
    }

    /** Película no vista: usa el comportamiento de los demás usuarios (estadística de la película). */
    public static Caso noVista(Usuario usuario, Pelicula pelicula, Set<String> gustos, EstadisticaPelicula est) {
        return new Caso(usuario, pelicula, gustos, est.getPromedioVisto(), est.getPromedioEstrellas(),
                est.getCalificaciones(), est.getPuesto(), false);
    }

    /** Película ya vista: usa la interacción propia del usuario. */
    public static Caso vista(Usuario usuario, Pelicula pelicula, Set<String> gustos,
                             Interaccion propia, EstadisticaPelicula est) {
        int estrellas = propia.isCalificada() ? propia.getEstrellas() : 0;
        return new Caso(usuario, pelicula, gustos, propia.getPorcentajeVisto(), estrellas,
                propia.isCalificada() ? 1 : 0, est.getPuesto(), true);
    }

    /** Creador directo para pruebas y ejemplos (por ejemplo, el caso 90 % y 3.5 estrellas). */
    public static Caso manual(Usuario usuario, Pelicula pelicula, Set<String> gustos, double porcentajeVisto,
                              double estrellas, int calificaciones, int puesto) {
        return new Caso(usuario, pelicula, gustos, porcentajeVisto, estrellas, calificaciones, puesto, false);
    }

    /** q = round(porcentaje / 25): cuántos cuartos de la película se vieron (0 a 4). */
    public int getCuartosRedondeados() {
        return (int) Math.round(porcentajeVisto / 25.0);
    }

    /** r = round(promedio de estrellas); 0 si no hay calificaciones. */
    public int getEstrellasRedondeadas() {
        return calificaciones == 0 ? 0 : (int) Math.round(estrellas);
    }

    public Usuario getUsuario() { return usuario; }
    public Pelicula getPelicula() { return pelicula; }
    public int getCoincidencias() { return coincidencias; }
    public boolean isApta() { return apta; }
    public double getPorcentajeVisto() { return porcentajeVisto; }
    public double getEstrellas() { return estrellas; }
    public int getCalificaciones() { return calificaciones; }
    public int getPuesto() { return puesto; }
    public boolean isDatosPropios() { return datosPropios; }
}
