package com.streamflix.ia;

import java.util.Arrays;

/**
 * Una fila de la tabla de entrenamiento del ID3: los valores de los atributos y la clase ("Sí"/"No").
 * Es el equivalente a cada String[] {"Joven", "Sí", "Sí"} de la Guía Práctica.
 */
public record Ejemplo(String[] valores, String clase) {

    public Ejemplo {
        valores = valores.clone();
    }

    public String valor(int columna) {
        return valores[columna];
    }

    @Override
    public String toString() {
        return Arrays.toString(valores) + " → " + clase;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Ejemplo e && Arrays.equals(valores, e.valores) && clase.equals(e.clase);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(valores) + clase.hashCode();
    }
}
