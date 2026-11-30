package com.streamflix.ia;

import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Validación cruzada estratificada de k pliegues: cada pliegue se usa una vez como examen
 * y los demás como entrenamiento. Todos los modelos usan los MISMOS pliegues (comparación justa).
 */
public final class ValidacionCruzada {

    private ValidacionCruzada() { }

    /** Reparte las interacciones en k pliegues manteniendo la proporción de Sí/No en cada uno. */
    public static List<List<Interaccion>> particionar(List<Interaccion> datos, int k, long semilla) {
        if (k < 2 || k > datos.size()) {
            throw new IllegalArgumentException("k debe estar entre 2 y el número de datos");
        }
        List<Interaccion> positivos = new ArrayList<>();
        List<Interaccion> negativos = new ArrayList<>();
        for (Interaccion i : datos) {
            (i.leGusto() ? positivos : negativos).add(i);
        }
        Random azar = new Random(semilla);
        Collections.shuffle(positivos, azar);
        Collections.shuffle(negativos, azar);
        List<List<Interaccion>> pliegues = new ArrayList<>();
        for (int f = 0; f < k; f++) {
            pliegues.add(new ArrayList<>());
        }
        int n = 0;
        for (Interaccion i : positivos) {
            pliegues.get(n++ % k).add(i);
        }
        for (Interaccion i : negativos) {
            pliegues.get(n++ % k).add(i);
        }
        return pliegues;
    }

    /** Resultado de un modelo: matriz total y exactitud de cada pliegue. */
    public record Resultado(String modelo, MatrizConfusion matriz, List<Double> exactitudPorPliegue) {
        public double desviacion() {
            double media = exactitudPorPliegue.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            double suma = 0;
            for (double e : exactitudPorPliegue) {
                suma += (e - media) * (e - media);
            }
            return Math.sqrt(suma / exactitudPorPliegue.size());
        }
    }

    public static Resultado evaluar(ModeloPrediccion modelo, Collection<Pelicula> peliculas,
                                    List<List<Interaccion>> pliegues) {
        MatrizConfusion total = new MatrizConfusion();
        List<Double> porPliegue = new ArrayList<>();
        for (int f = 0; f < pliegues.size(); f++) {
            List<Interaccion> entrenamiento = new ArrayList<>();
            for (int g = 0; g < pliegues.size(); g++) {
                if (g != f) {
                    entrenamiento.addAll(pliegues.get(g));
                }
            }
            modelo.entrenar(peliculas, entrenamiento);
            MatrizConfusion m = new MatrizConfusion();
            for (Interaccion examen : pliegues.get(f)) {
                m.registrar(examen.leGusto(), modelo.predecirLeGusto(examen));
            }
            porPliegue.add(m.exactitud());
            total.sumar(m);
        }
        return new Resultado(modelo.getNombre(), total, porPliegue);
    }
}
