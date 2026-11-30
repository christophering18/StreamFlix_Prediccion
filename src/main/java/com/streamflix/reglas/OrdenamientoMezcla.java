package com.streamflix.reglas;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Merge sort recursivo (divide la lista en mitades, ordena cada mitad y las mezcla). Es estable. */
public final class OrdenamientoMezcla {

    private OrdenamientoMezcla() { }

    public static <T> List<T> ordenar(List<T> lista, Comparator<? super T> criterio) {
        if (lista.size() <= 1) {
            return new ArrayList<>(lista);                       // caso base
        }
        int mitad = lista.size() / 2;
        List<T> izquierda = ordenar(lista.subList(0, mitad), criterio);          // llamada recursiva
        List<T> derecha = ordenar(lista.subList(mitad, lista.size()), criterio); // llamada recursiva
        return mezclar(izquierda, derecha, criterio);
    }

    private static <T> List<T> mezclar(List<T> a, List<T> b, Comparator<? super T> criterio) {
        List<T> resultado = new ArrayList<>(a.size() + b.size());
        int i = 0;
        int j = 0;
        while (i < a.size() && j < b.size()) {
            if (criterio.compare(a.get(i), b.get(j)) <= 0) {   // <= mantiene el orden original en empates
                resultado.add(a.get(i++));
            } else {
                resultado.add(b.get(j++));
            }
        }
        while (i < a.size()) {
            resultado.add(a.get(i++));
        }
        while (j < b.size()) {
            resultado.add(b.get(j++));
        }
        return resultado;
    }
}
