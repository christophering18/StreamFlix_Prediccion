package com.streamflix.reglas;

import java.util.List;

/** Una de las 4 etapas del árbol de reglas (filtros, visualización, calificación, popularidad). */
public final class EtapaArbol {

    private final String nombre;
    private final String descripcion;
    private final int maximo;
    private final Nodo raiz;

    public EtapaArbol(String nombre, String descripcion, int maximo, Nodo raiz) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.maximo = maximo;
        this.raiz = raiz;
    }

    /** Recorre la etapa desde su raíz hasta una hoja, anotando cada paso del camino. */
    public NodoHoja recorrer(Caso caso, List<Paso> camino) {
        return recorrer(raiz, caso, camino);
    }

    /** Recorrido RECURSIVO: si es hoja termina; si es pregunta, responde y baja por la rama Sí o No. */
    private NodoHoja recorrer(Nodo nodo, Caso caso, List<Paso> camino) {
        if (nodo.esHoja()) {
            camino.add(new Paso(nombre, nodo.getTexto(), "", true));
            return (NodoHoja) nodo;
        }
        NodoPregunta pregunta = (NodoPregunta) nodo;
        boolean respuesta = pregunta.responder(caso);
        camino.add(new Paso(nombre, pregunta.getTexto(), respuesta ? "Sí" : "No", false));
        return recorrer(respuesta ? pregunta.getSi() : pregunta.getNo(), caso, camino);
    }

    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public int getMaximo() { return maximo; }
    public Nodo getRaiz() { return raiz; }
}
