package com.streamflix.datos;

import com.streamflix.modelo.EstadisticaPelicula;
import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Calcula vistas, promedios y el puesto en el ranking de cada película a partir
 * de una lista de interacciones. Recibe la lista como parámetro para poder usar
 * solo los datos de entrenamiento en la validación cruzada (sin "espiar" el examen).
 * El resultado se indexa por título (el dataset no tiene columnas de ID).
 */
public final class CalculadoraEstadisticas {

    /** Orden del ranking: más vistas primero; si empatan, por título en orden alfabético (reproducible). */
    public static final Comparator<String> ORDEN_TITULO = Comparator.naturalOrder();

    private CalculadoraEstadisticas() { }

    public static Map<String, EstadisticaPelicula> calcular(Collection<Pelicula> peliculas,
                                                            Collection<Interaccion> interacciones) {
        Map<String, int[]> acumulado = new HashMap<>(); // [vistas, sumaVisto, calificaciones, sumaEstrellas]
        for (Pelicula p : peliculas) {
            acumulado.put(p.getTitulo(), new int[4]);
        }
        for (Interaccion i : interacciones) {
            int[] a = acumulado.get(i.getPelicula().getTitulo());
            if (a == null) {
                continue; // película fuera del catálogo recibido
            }
            a[0]++;
            a[1] += i.getPorcentajeVisto();
            if (i.isCalificada()) {
                a[2]++;
                a[3] += i.getEstrellas();
            }
        }
        List<Pelicula> orden = new ArrayList<>(peliculas);
        orden.sort(Comparator.comparingInt((Pelicula p) -> -acumulado.get(p.getTitulo())[0])
                .thenComparing(Pelicula::getTitulo, ORDEN_TITULO));

        Map<String, EstadisticaPelicula> resultado = new LinkedHashMap<>();
        int puesto = 1;
        for (Pelicula p : orden) {
            int[] a = acumulado.get(p.getTitulo());
            double promedioVisto = a[0] == 0 ? 0 : (double) a[1] / a[0];
            double promedioEstrellas = a[2] == 0 ? 0 : (double) a[3] / a[2];
            resultado.put(p.getTitulo(),
                    new EstadisticaPelicula(p, a[0], promedioVisto, promedioEstrellas, a[2], puesto++));
        }
        return resultado;
    }
}
