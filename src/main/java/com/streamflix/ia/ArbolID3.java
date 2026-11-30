package com.streamflix.ia;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Árbol de decisión ID3 (Ross Quinlan) en Java puro, con los mismos pasos de la Guía Práctica:
 *
 *  PASO 1  calcularEntropia      H(S) = -p(Sí)·log2 p(Sí) - p(No)·log2 p(No)
 *  PASO 2  elegirMejorAtributo   Ganancia = Entropía inicial - Entropía después (ponderada)
 *  PASO 3  construir (recursivo) parar si la entropía es 0 o no quedan atributos
 *  PASO 4  predecir (recursivo)  bajar por las ramas hasta una hoja
 *
 * Diferencias con el código de la guía (correcciones):
 *  - Sirve para cualquier lista de atributos (la guía tenía las columnas "Edad"/"Descuento" fijas).
 *  - Crea una rama por CADA valor posible del atributo. Si un valor no tiene ejemplos, la rama es una
 *    hoja con la clase mayoritaria del nodo padre (regla original de Quinlan).
 *  - Si al predecir llega un valor desconocido, responde la clase mayoritaria del nodo
 *    (la guía lanzaba NullPointerException en ese caso).
 *  - Prepoda opcional (mínimo de ejemplos y ganancia mínima). Con minEjemplos = 1 y minGanancia = 0
 *    se comporta exactamente como el ID3 de la guía.
 */
public final class ArbolID3 {

    public static final String SI = "Sí";
    public static final String NO = "No";

    private final List<String> atributos;
    private final Map<String, List<String>> dominios;
    private final int minEjemplos;
    private final double minGanancia;
    private NodoID3 raiz;

    /** Nodo del árbol aprendido. Si atributo es null, es una hoja. */
    public static final class NodoID3 {
        private String atributo;          // pregunta del nodo (null en las hojas)
        private String prediccion;        // clase mayoritaria (respuesta final si es hoja)
        private int cantSi;
        private int cantNo;
        private double entropia;
        private double ganancia;          // ganancia del atributo elegido (0 en hojas)
        private double probabilidadSi;    // P(Sí) con Laplace (en una rama vacía, la del padre)
        private boolean vacia;            // rama sin ejemplos de entrenamiento
        private final Map<String, NodoID3> ramas = new LinkedHashMap<>();

        public boolean esHoja() { return atributo == null; }
        public String getAtributo() { return atributo; }
        public String getPrediccion() { return prediccion; }
        public int getCantSi() { return cantSi; }
        public int getCantNo() { return cantNo; }
        public double getEntropia() { return entropia; }
        public double getGanancia() { return ganancia; }
        public double getProbabilidadSi() { return probabilidadSi; }
        public boolean isVacia() { return vacia; }
        public Map<String, NodoID3> getRamas() { return ramas; }
    }

    /** ID3 puro, igual que la guía (sin prepoda). */
    public ArbolID3(List<String> atributos, Map<String, List<String>> dominios) {
        this(atributos, dominios, 1, 0.0);
    }

    public ArbolID3(List<String> atributos, Map<String, List<String>> dominios, int minEjemplos, double minGanancia) {
        this.atributos = List.copyOf(atributos);
        this.dominios = Map.copyOf(dominios);
        this.minEjemplos = Math.max(1, minEjemplos);
        this.minGanancia = Math.max(0.0, minGanancia);
    }

    // ##################################################################################
    // ##  (1) CÓDIGO DE ENTROPÍA  — PASO 1 del ID3                                    ##
    // ##  H(S) = -p(Sí)·log2 p(Sí) - p(No)·log2 p(No)                                 ##
    // ##  0 = grupo puro (todos Sí o todos No) · 1 = mitad y mitad (máximo desorden)  ##
    // ##################################################################################
    /** Entropía de Shannon de un conjunto de ejemplos (en bits). */
    public static double calcularEntropia(List<Ejemplo> datos) {
        int si = contarSi(datos);
        return entropia(si, datos.size() - si);
    }

    public static double entropia(int cantSi, int cantNo) {
        int total = cantSi + cantNo;
        if (total == 0) {
            return 0.0;
        }
        double pSi = (double) cantSi / total;
        double pNo = (double) cantNo / total;
        double h = 0.0;
        if (pSi > 0) {
            h -= pSi * (Math.log(pSi) / Math.log(2));
        }
        if (pNo > 0) {
            h -= pNo * (Math.log(pNo) / Math.log(2));
        }
        return h;
    }

    /**
     * Información de la división (split info) de una columna: -Σ p(v)·log2 p(v) sobre sus valores.
     * Es el denominador de la razón de ganancia que usa J48 (C4.5): razón = ganancia / split info.
     */
    public static double informacionDivision(List<Ejemplo> datos, int columna) {
        Map<String, Integer> conteo = new LinkedHashMap<>();
        for (Ejemplo e : datos) {
            conteo.merge(e.valor(columna), 1, Integer::sum);
        }
        double info = 0.0;
        for (int n : conteo.values()) {
            double p = (double) n / datos.size();
            info -= p * (Math.log(p) / Math.log(2));
        }
        return info;
    }

    // ##################################################################################
    // ##  (2) CÓDIGO DE GANANCIA DE INFORMACIÓN  — PASO 2 del ID3                     ##
    // ##  Ganancia = Entropía inicial - Entropía después de dividir (ponderada)       ##
    // ##  Mientras más alta, más desorden elimina esa pregunta                        ##
    // ##################################################################################
    /** Entropía después de dividir por el atributo: promedio ponderado por el tamaño de cada subgrupo. */
    public double entropiaDespues(List<Ejemplo> datos, String atributo) {
        int col = columna(atributo);
        double despues = 0.0;
        for (String valor : dominio(atributo)) {
            List<Ejemplo> subgrupo = filtrar(datos, col, valor);
            if (!subgrupo.isEmpty()) {
                double peso = (double) subgrupo.size() / datos.size();
                despues += peso * calcularEntropia(subgrupo);
            }
        }
        return despues;
    }

    /** Ganancia de información = Entropía inicial - Entropía después de dividir. */
    public double ganancia(List<Ejemplo> datos, String atributo) {
        return calcularEntropia(datos) - entropiaDespues(datos, atributo);
    }

    // ##################################################################################
    // ##  (3) CÓDIGO DE ELECCIÓN DEL MEJOR ATRIBUTO                                   ##
    // ##  Calcula la ganancia de cada atributo y se queda con la mayor:               ##
    // ##  ese atributo es la pregunta del nodo (en la raíz gana coincidencia_genero)  ##
    // ##################################################################################
    /** Atributo con mayor ganancia. En un empate gana el que aparece primero en la lista. */
    public String elegirMejorAtributo(List<Ejemplo> datos, List<String> candidatos) {
        String mejor = candidatos.get(0);
        double mejorGanancia = -1.0;
        for (String attr : candidatos) {
            double g = ganancia(datos, attr);
            if (g > mejorGanancia + 1e-12) {
                mejorGanancia = g;
                mejor = attr;
            }
        }
        return mejor;
    }

    /** Tabla de ganancias de todos los atributos para un conjunto (sirve para explicar la raíz). */
    public Map<String, double[]> tablaGanancias(List<Ejemplo> datos) {
        Map<String, double[]> tabla = new LinkedHashMap<>();
        for (String attr : atributos) {
            double despues = entropiaDespues(datos, attr);
            tabla.put(attr, new double[]{despues, calcularEntropia(datos) - despues});
        }
        return tabla;
    }

    // ------------------------------------------------------------------ PASO 3
    public void entrenar(List<Ejemplo> datos) {
        if (datos.isEmpty()) {
            throw new IllegalArgumentException("No hay ejemplos para entrenar");
        }
        raiz = construir(datos, atributos, claseMayoritaria(datos), laplace(contarSi(datos), datos.size()));
    }

    /**
     * Probabilidad de "Sí" con suavizado de Laplace: (Sí + 1) / (total + 2).
     * Evita decir "100 %" con una hoja de 4 ejemplos (daría 5/6 = 83 %). La predicción no cambia.
     */
    static double laplace(int cantSi, int total) {
        return (cantSi + 1.0) / (total + 2.0);
    }

    /**
     * Colapsa los subárboles cuyas hojas responden todas lo mismo (por ejemplo, una pregunta cuyas
     * 3 ramas dicen "No"). Las predicciones no cambian; el árbol queda más fácil de leer y dibujar.
     * @return cuántos nodos se quitaron
     */
    public int simplificar() {
        int antes = contarNodos();
        simplificar(raiz());
        return antes - contarNodos();
    }

    private static void simplificar(NodoID3 nodo) {
        if (nodo.esHoja()) {
            return;
        }
        for (NodoID3 hijo : nodo.ramas.values()) {
            simplificar(hijo); // primero de abajo hacia arriba (recursivo)
        }
        boolean todasHojas = nodo.ramas.values().stream().allMatch(NodoID3::esHoja);
        boolean mismaRespuesta = nodo.ramas.values().stream().map(NodoID3::getPrediccion).distinct().count() == 1;
        if (todasHojas && mismaRespuesta
                && nodo.prediccion.equals(nodo.ramas.values().iterator().next().getPrediccion())) {
            nodo.atributo = null;
            nodo.ganancia = 0.0;
            nodo.ramas.clear();
        }
    }

    /** Algoritmo ID3 recursivo. */
    private NodoID3 construir(List<Ejemplo> datos, List<String> disponibles,
                              String mayoritariaPadre, double probabilidadPadre) {
        NodoID3 nodo = new NodoID3();
        nodo.cantSi = contarSi(datos);
        nodo.cantNo = datos.size() - nodo.cantSi;
        nodo.entropia = entropia(nodo.cantSi, nodo.cantNo);

        // Rama vacía: hoja con la clase mayoritaria del padre (Quinlan)
        if (datos.isEmpty()) {
            nodo.vacia = true;
            nodo.prediccion = mayoritariaPadre;
            nodo.probabilidadSi = probabilidadPadre;
            return nodo;
        }
        nodo.prediccion = claseMayoritaria(datos);
        nodo.probabilidadSi = laplace(nodo.cantSi, datos.size());

        // Condiciones de parada: entropía = 0, sin atributos o (prepoda) pocos ejemplos
        if (nodo.entropia == 0.0 || disponibles.isEmpty() || datos.size() < minEjemplos) {
            return nodo;
        }
        String mejor = elegirMejorAtributo(datos, disponibles);
        double g = ganancia(datos, mejor);
        if (minGanancia > 0 && g < minGanancia) {
            return nodo; // prepoda: dividir casi no reduce el desorden
        }
        nodo.atributo = mejor;
        nodo.ganancia = g;
        List<String> restantes = new ArrayList<>(disponibles);
        restantes.remove(mejor);
        int col = columna(mejor);
        for (String valor : dominio(mejor)) {
            List<Ejemplo> subgrupo = filtrar(datos, col, valor);
            // Llamada recursiva para construir la sub-rama
            nodo.ramas.put(valor, construir(subgrupo, restantes, nodo.prediccion, nodo.probabilidadSi));
        }
        return nodo;
    }

    // ------------------------------------------------------------------ PASO 4
    /** Predice "Sí" o "No" para un caso nuevo recorriendo el árbol. */
    public String predecir(String[] valores) {
        return hojaPara(raiz(), valores).prediccion;
    }

    /** Probabilidad estimada de "Sí" en la hoja a la que llega el caso (con suavizado de Laplace). */
    public double probabilidadSi(String[] valores) {
        return hojaPara(raiz(), valores).probabilidadSi;
    }

    /** Recorrido recursivo hasta la hoja. Un valor no visto se resuelve con la mayoría del nodo. */
    private NodoID3 hojaPara(NodoID3 nodo, String[] valores) {
        if (nodo.esHoja()) {
            return nodo;
        }
        NodoID3 hijo = nodo.ramas.get(valores[columna(nodo.atributo)]);
        if (hijo == null) {
            return nodo; // valor desconocido: responde la clase mayoritaria de este nodo
        }
        return hojaPara(hijo, valores);
    }

    /** Camino (preguntas y respuestas) que sigue un caso, para explicar la predicción. */
    public List<String> camino(String[] valores) {
        List<String> pasos = new ArrayList<>();
        NodoID3 nodo = raiz();
        while (!nodo.esHoja()) {
            String valor = valores[columna(nodo.atributo)];
            pasos.add(nodo.atributo + " = " + valor);
            NodoID3 hijo = nodo.ramas.get(valor);
            if (hijo == null) {
                break;
            }
            nodo = hijo;
        }
        return pasos;
    }

    // ------------------------------------------------------------------ utilidades
    public NodoID3 raiz() {
        if (raiz == null) {
            throw new IllegalStateException("Primero hay que entrenar el árbol");
        }
        return raiz;
    }

    public int contarNodos() { return contarNodos(raiz()); }
    public int contarHojas() { return contarHojas(raiz()); }
    public int profundidad() { return profundidad(raiz()); }

    private static int contarNodos(NodoID3 n) {
        int total = 1;
        for (NodoID3 h : n.ramas.values()) {
            total += contarNodos(h);
        }
        return total;
    }

    private static int contarHojas(NodoID3 n) {
        if (n.esHoja()) {
            return 1;
        }
        int total = 0;
        for (NodoID3 h : n.ramas.values()) {
            total += contarHojas(h);
        }
        return total;
    }

    private static int profundidad(NodoID3 n) {
        int max = 0;
        for (NodoID3 h : n.ramas.values()) {
            max = Math.max(max, 1 + profundidad(h));
        }
        return max;
    }

    /** Dibuja el árbol en texto (recursivo). */
    public String imprimir() {
        StringBuilder sb = new StringBuilder();
        imprimir(raiz(), "", sb);
        return sb.toString();
    }

    private void imprimir(NodoID3 nodo, String sangria, StringBuilder sb) {
        if (nodo.esHoja()) {
            return;
        }
        for (Map.Entry<String, NodoID3> rama : nodo.ramas.entrySet()) {
            NodoID3 hijo = rama.getValue();
            sb.append(sangria).append(nodo.atributo).append(" = ").append(rama.getKey());
            if (hijo.esHoja()) {
                sb.append("  →  ").append(hijo.prediccion);
                if (hijo.vacia) {
                    sb.append("  (sin ejemplos: mayoría del padre)");
                } else {
                    sb.append(String.format("  (Sí %d / No %d)", hijo.cantSi, hijo.cantNo));
                }
                sb.append('\n');
            } else {
                sb.append(String.format("  [Sí %d / No %d, H=%.3f, ganancia de «%s»=%.3f]%n",
                        hijo.cantSi, hijo.cantNo, hijo.entropia, hijo.atributo, hijo.ganancia));
                imprimir(hijo, sangria + "│   ", sb);
            }
        }
    }

    public List<String> getAtributos() { return atributos; }
    public List<String> dominio(String atributo) {
        List<String> d = dominios.get(atributo);
        if (d == null) {
            throw new IllegalArgumentException("Atributo sin dominio: " + atributo);
        }
        return d;
    }

    private int columna(String atributo) {
        int col = atributos.indexOf(atributo);
        if (col < 0) {
            throw new IllegalArgumentException("Atributo desconocido: " + atributo);
        }
        return col;
    }

    private static List<Ejemplo> filtrar(List<Ejemplo> datos, int col, String valor) {
        List<Ejemplo> resultado = new ArrayList<>();
        for (Ejemplo e : datos) {
            if (e.valor(col).equals(valor)) {
                resultado.add(e);
            }
        }
        return resultado;
    }

    private static int contarSi(List<Ejemplo> datos) {
        int si = 0;
        for (Ejemplo e : datos) {
            if (SI.equals(e.clase())) {
                si++;
            }
        }
        return si;
    }

    /** Clase mayoritaria; en un empate responde "Sí", igual que la guía. */
    public static String claseMayoritaria(List<Ejemplo> datos) {
        int si = contarSi(datos);
        return si >= datos.size() - si ? SI : NO;
    }
}
