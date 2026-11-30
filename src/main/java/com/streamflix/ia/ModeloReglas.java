package com.streamflix.ia;

import com.streamflix.datos.CalculadoraEstadisticas;
import com.streamflix.modelo.EstadisticaPelicula;
import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;
import com.streamflix.reglas.ArbolDecision;
import com.streamflix.reglas.Caso;
import com.streamflix.reglas.GustosEfectivos;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Mide el árbol de REGLAS del equipo con la misma vara que el ID3: "Recomendar" cuenta como
 * predecir que le gustará. No aprende nada; solo usa estadísticas y gustos del entrenamiento.
 */
public final class ModeloReglas implements ModeloPrediccion {

    private final ArbolDecision arbol = new ArbolDecision();
    private Map<String, EstadisticaPelicula> estadisticas;
    private List<Interaccion> entrenamiento;

    @Override
    public String getNombre() {
        return "Árbol de reglas del equipo";
    }

    @Override
    public void entrenar(Collection<Pelicula> peliculas, List<Interaccion> entrenamiento) {
        this.entrenamiento = entrenamiento;
        this.estadisticas = CalculadoraEstadisticas.calcular(peliculas, entrenamiento);
    }

    @Override
    public boolean predecirLeGusto(Interaccion caso) {
        var gustos = GustosEfectivos.de(caso.getUsuario(), entrenamiento, caso);
        Caso c = Caso.noVista(caso.getUsuario(), caso.getPelicula(), gustos,
                estadisticas.get(caso.getPelicula().getTitulo()));
        return arbol.evaluar(c).isRecomendada();
    }
}
