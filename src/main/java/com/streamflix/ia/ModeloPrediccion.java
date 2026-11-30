package com.streamflix.ia;

import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;

import java.util.Collection;
import java.util.List;

/** Cualquier modelo que, entrenado con interacciones, predice si a un usuario le gustará una película. */
public interface ModeloPrediccion {

    String getNombre();

    /** Aprende SOLO de las interacciones de entrenamiento. */
    void entrenar(Collection<Pelicula> peliculas, List<Interaccion> entrenamiento);

    /** true = predice que le gustará (4 o 5 estrellas). La interacción NO está en el entrenamiento. */
    boolean predecirLeGusto(Interaccion caso);
}
