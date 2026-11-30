package com.streamflix.reglas;

import java.util.ArrayList;
import java.util.List;

/**
 * Árbol de reglas diseñado por el equipo (diagrama "Arbol de decision").
 *
 *  Etapa 1 - Filtros:      ¿algún género en común?  ¿apta para su edad?  (si falla: No recomendar)
 *  Etapa 2 - Visualización: cuartos redondeados = round(% visto / 25)  → 0 a 4 puntos
 *  Etapa 3 - Calificación:  estrellas redondeadas = round(promedio)    → 0 a 3 puntos
 *  Etapa 4 - Popularidad:   puesto en el ranking de vistas             → 0 a 3 puntos
 *  Decisión: total (0 a 10) >= 6 → Recomendar; si no → No recomendar.
 */
public final class ArbolDecision {

    private final EtapaArbol filtros;
    private final EtapaArbol visualizacion;
    private final EtapaArbol calificacion;
    private final EtapaArbol popularidad;

    public ArbolDecision() {
        filtros = new EtapaArbol("Filtros", "Descarta lo que no coincide con sus gustos o no es apto para su edad", 0,
                new NodoPregunta("¿Tiene al menos un género en común con sus gustos?", c -> c.getCoincidencias() >= 1,
                        new NodoPregunta("¿Es apta para su edad?", Caso::isApta,
                                new NodoHoja("Pasa filtros", 0, false),
                                new NodoHoja("No recomendar (no apta para su edad)", 0, true)),
                        new NodoHoja("No recomendar (sin géneros en común)", 0, true)));

        visualizacion = new EtapaArbol("Visualización", "Cuánto se ve la película (en cuartos)", 4,
                pregunta("¿Cuartos redondeados = 4?", c -> c.getCuartosRedondeados() == 4, 4,
                pregunta("¿Cuartos redondeados = 3?", c -> c.getCuartosRedondeados() == 3, 3,
                pregunta("¿Cuartos redondeados = 2?", c -> c.getCuartosRedondeados() == 2, 2,
                pregunta("¿Cuartos redondeados = 1?", c -> c.getCuartosRedondeados() == 1, 1,
                        hoja(0))))));

        calificacion = new EtapaArbol("Calificación", "Estrellas promedio redondeadas", 3,
                pregunta("¿Estrellas redondeadas son 4 o 5?", c -> c.getEstrellasRedondeadas() >= 4, 3,
                pregunta("¿Estrellas redondeadas son 2 o 3?", c -> c.getEstrellasRedondeadas() >= 2, 2,
                pregunta("¿Estrellas redondeadas son 1?", c -> c.getEstrellasRedondeadas() == 1, 1,
                        hoja(0)))));

        popularidad = new EtapaArbol("Popularidad", "Puesto en el ranking de películas más vistas", 3,
                pregunta("¿Está entre las 3 más vistas?", c -> c.getPuesto() <= 3, 3,
                pregunta("¿Está entre las 10 más vistas?", c -> c.getPuesto() <= 10, 2,
                        hoja(0))));
    }

    private static NodoPregunta pregunta(String texto, java.util.function.Predicate<Caso> condicion,
                                         int puntosSi, Nodo no) {
        return new NodoPregunta(texto, condicion, hoja(puntosSi), no);
    }

    private static NodoHoja hoja(int puntos) {
        return new NodoHoja("+" + puntos, puntos, false);
    }

    /** Evalúa un caso recorriendo las 4 etapas. */
    public Evaluacion evaluar(Caso caso) {
        List<Paso> camino = new ArrayList<>();
        NodoHoja resultadoFiltros = filtros.recorrer(caso, camino);
        if (resultadoFiltros.isDescarta()) {
            return new Evaluacion(caso, true, 0, 0, 0, camino);
        }
        int v = visualizacion.recorrer(caso, camino).getPuntos();
        int c = calificacion.recorrer(caso, camino).getPuntos();
        int p = popularidad.recorrer(caso, camino).getPuntos();
        return new Evaluacion(caso, false, v, c, p, camino);
    }

    public List<EtapaArbol> getEtapas() {
        return List.of(filtros, visualizacion, calificacion, popularidad);
    }

    public int contarNodos() {
        return getEtapas().stream().mapToInt(e -> e.getRaiz().contarNodos()).sum();
    }

    public int contarPreguntas() {
        return getEtapas().stream().mapToInt(e -> e.getRaiz().contarPreguntas()).sum();
    }

    public int contarHojas() {
        return contarNodos() - contarPreguntas();
    }
}
