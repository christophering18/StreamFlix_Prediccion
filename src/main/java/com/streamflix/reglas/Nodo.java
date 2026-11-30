package com.streamflix.reglas;

/** Nodo del árbol de reglas: puede ser una pregunta (nodo interno) o una hoja (resultado). */
public abstract class Nodo {

    private final String texto;

    protected Nodo(String texto) {
        this.texto = texto;
    }

    public abstract boolean esHoja();

    public String getTexto() {
        return texto;
    }

    /** Cuenta los nodos de este subárbol (recursivo). */
    public abstract int contarNodos();

    /** Cuenta las preguntas de este subárbol (recursivo). */
    public abstract int contarPreguntas();
}
