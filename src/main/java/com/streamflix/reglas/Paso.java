package com.streamflix.reglas;

/** Un paso del camino recorrido en el árbol: una pregunta con su respuesta, o la hoja final. */
public record Paso(String etapa, String texto, String respuesta, boolean hoja) {

    @Override
    public String toString() {
        return hoja ? "    → " + texto : "[" + etapa + "] " + texto + " " + respuesta;
    }
}
