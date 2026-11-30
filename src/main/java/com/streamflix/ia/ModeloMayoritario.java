package com.streamflix.ia;

import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;

import java.util.Collection;
import java.util.List;

/**
 * Línea base: siempre responde la clase más frecuente del entrenamiento.
 * Un modelo sirve solo si supera a esta línea base.
 */
public final class ModeloMayoritario implements ModeloPrediccion {

    private boolean respuesta;

    @Override
    public String getNombre() {
        return "Clase mayoritaria (línea base)";
    }

    @Override
    public void entrenar(Collection<Pelicula> peliculas, List<Interaccion> entrenamiento) {
        long si = entrenamiento.stream().filter(Interaccion::leGusto).count();
        respuesta = si >= entrenamiento.size() - si;
    }

    @Override
    public boolean predecirLeGusto(Interaccion caso) {
        return respuesta;
    }
}
