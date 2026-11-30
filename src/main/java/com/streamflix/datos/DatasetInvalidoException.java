package com.streamflix.datos;

/** Se lanza cuando el archivo streamflix.csv no cumple las reglas de integridad. */
public class DatasetInvalidoException extends RuntimeException {

    private final int linea;

    public DatasetInvalidoException(int linea, String mensaje) {
        super((linea > 0 ? "Línea " + linea + ": " : "") + mensaje);
        this.linea = linea;
    }

    /** Número de línea del CSV donde está el problema (1 = encabezado; 0 si no aplica). */
    public int getLinea() {
        return linea;
    }
}
