package com.streamflix.guia;

import java.util.*;

/**
 * Código de la "Guía Práctica: Árboles de Decisión (Algoritmo ID3)", con los 10 clientes de la Sesión 02.
 * Se respeta el código original; las líneas marcadas con CORRECCIÓN o AGREGADO son los cambios.
 *
 * Resultado esperado (verificado a mano y en las pruebas):
 *   Entropía inicial 1.00 bits | Ganancia Descuento 0.61 | Ganancia Edad 0.03 (la diapositiva 37 dice 0.00)
 *   Árbol: Descuento = Sí → Sí ; Descuento = No → Edad (Joven → No, Adulto → No)
 *   Predicción (Adulto, Sin Descuento): No
 */
public class GuiaID3Puro {

    // Estructura de cada nodo del árbol
    static class Nodo {
        String atributo;   // Pregunta ("Edad" o "Descuento")
        String prediccion; // Respuesta final si es hoja ("Sí" o "No")
        String mayoritaria; // AGREGADO: clase mayoritaria del nodo (para valores no vistos)
        Map<String, Nodo> ramas = new TreeMap<>(); // CORRECCIÓN: TreeMap para imprimir siempre en el mismo orden
    }

    // PASO 1: Calcular Entropía de Shannon H(S)
    public static double calcularEntropia(List<String[]> datos) {
        int total = datos.size();
        if (total == 0) return 0;
        long cantSi = datos.stream().filter(f -> f[2].equals("Sí")).count();
        long cantNo = total - cantSi;
        double pSi = (double) cantSi / total;
        double pNo = (double) cantNo / total;
        double entropia = 0.0;
        if (pSi > 0) entropia -= pSi * (Math.log(pSi) / Math.log(2));
        if (pNo > 0) entropia -= pNo * (Math.log(pNo) / Math.log(2));
        return entropia;
    }

    // AGREGADO: ganancia de un atributo (la guía la calculaba dentro de elegirMejorAtributo)
    public static double calcularGanancia(List<String[]> datos, String attr) {
        int col = attr.equals("Edad") ? 0 : 1;
        Set<String> valores = new HashSet<>();
        for (String[] fila : datos) valores.add(fila[col]);
        double entropiaDespues = 0.0;
        for (String val : valores) {
            List<String[]> subgrupo = filtrarDatos(datos, col, val);
            double peso = (double) subgrupo.size() / datos.size();
            entropiaDespues += peso * calcularEntropia(subgrupo);
        }
        return calcularEntropia(datos) - entropiaDespues;
    }

    // PASO 2: Elegir el atributo con mayor Ganancia de Información
    public static String elegirMejorAtributo(List<String[]> datos, List<String> atributos) {
        double mejorGanancia = -1.0;
        String mejorAtributo = atributos.get(0);
        for (String attr : atributos) {
            double ganancia = calcularGanancia(datos, attr);
            if (ganancia > mejorGanancia) {
                mejorGanancia = ganancia;
                mejorAtributo = attr;
            }
        }
        return mejorAtributo;
    }

    // PASO 3: Algoritmo ID3 Recursivo
    public static Nodo construirArbolID3(List<String[]> datos, List<String> atributos) {
        Nodo nodo = new Nodo();
        nodo.mayoritaria = obtenerClaseMayoritaria(datos);
        // Condición de parada: Entropía = 0 o sin atributos
        if (calcularEntropia(datos) == 0.0 || atributos.isEmpty()) {
            nodo.prediccion = nodo.mayoritaria;
            return nodo;
        }
        String mejorAttr = elegirMejorAtributo(datos, atributos);
        nodo.atributo = mejorAttr;
        int col = mejorAttr.equals("Edad") ? 0 : 1;
        Set<String> valores = new HashSet<>();
        for (String[] fila : datos) valores.add(fila[col]);
        for (String val : valores) {
            List<String[]> subgrupo = filtrarDatos(datos, col, val);
            List<String> restantes = new ArrayList<>(atributos);
            restantes.remove(mejorAttr);
            // Llamada recursiva para construir la sub-rama
            nodo.ramas.put(val, construirArbolID3(subgrupo, restantes));
        }
        return nodo;
    }

    // PASO 4: Predecir un caso nuevo recorriendo el árbol
    public static String predecir(Nodo nodo, String edad, String descuento) {
        if (nodo.prediccion != null) return nodo.prediccion;
        String valor = nodo.atributo.equals("Edad") ? edad : descuento;
        Nodo siguiente = nodo.ramas.get(valor);
        // CORRECCIÓN: en la guía, un valor que no estaba en los datos (p. ej. "Mayor") daba NullPointerException
        if (siguiente == null) return nodo.mayoritaria;
        return predecir(siguiente, edad, descuento);
    }

    // AGREGADO: dibujar el árbol en texto (recursivo)
    public static void imprimir(Nodo nodo, String sangria) {
        for (Map.Entry<String, Nodo> rama : nodo.ramas.entrySet()) {
            Nodo hijo = rama.getValue();
            if (hijo.prediccion != null) {
                System.out.println(sangria + nodo.atributo + " = " + rama.getKey() + "  →  " + hijo.prediccion);
            } else {
                System.out.println(sangria + nodo.atributo + " = " + rama.getKey());
                imprimir(hijo, sangria + "    ");
            }
        }
    }

    // --- Métodos auxiliares ---
    private static List<String[]> filtrarDatos(List<String[]> datos, int col, String valor) {
        List<String[]> resultado = new ArrayList<>();
        for (String[] fila : datos) {
            if (fila[col].equals(valor)) resultado.add(fila);
        }
        return resultado;
    }

    private static String obtenerClaseMayoritaria(List<String[]> datos) {
        long cantSi = datos.stream().filter(f -> f[2].equals("Sí")).count();
        return cantSi >= (datos.size() - cantSi) ? "Sí" : "No";
    }

    /** Los 10 clientes de la Sesión 02 / Guía Práctica: {Edad, Tiene Descuento, ¿Compra?}. */
    public static List<String[]> clientes() {
        return Arrays.asList(
                new String[]{"Joven", "Sí", "Sí"}, new String[]{"Joven", "Sí", "Sí"},
                new String[]{"Adulto", "Sí", "Sí"}, new String[]{"Adulto", "Sí", "Sí"},
                new String[]{"Joven", "No", "Sí"}, new String[]{"Joven", "No", "No"},
                new String[]{"Adulto", "No", "No"}, new String[]{"Adulto", "No", "No"},
                new String[]{"Adulto", "No", "No"}, new String[]{"Joven", "No", "No"});
    }

    // PASO 5: Ejecución principal
    public static void main(String[] args) {
        List<String[]> clientes = clientes();
        System.out.printf("Entropía Inicial: %.2f bits%n", calcularEntropia(clientes));
        System.out.printf("Ganancia de Descuento: %.2f bits%n", calcularGanancia(clientes, "Descuento"));
        System.out.printf("Ganancia de Edad: %.2f bits%n", calcularGanancia(clientes, "Edad"));
        List<String> attrs = Arrays.asList("Edad", "Descuento");
        Nodo arbol = construirArbolID3(clientes, attrs);
        System.out.println("Árbol aprendido:");
        imprimir(arbol, "  ");
        String res = predecir(arbol, "Adulto", "No");
        System.out.println("Predicción (Adulto, Sin Descuento): " + res);
        System.out.println("Predicción (Joven, Con Descuento): " + predecir(arbol, "Joven", "Sí"));
    }
}
