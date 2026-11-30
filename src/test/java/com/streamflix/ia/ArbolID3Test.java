package com.streamflix.ia;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El ID3 general debe dar los mismos resultados que la guía con los 10 clientes. */
class ArbolID3Test {

    private static final List<String> ATRIBUTOS = List.of("Edad", "Descuento");
    private static final Map<String, List<String>> DOMINIOS = Map.of(
            "Edad", List.of("Joven", "Adulto"), "Descuento", List.of("Sí", "No"));

    static List<Ejemplo> clientes() {
        String[][] filas = {
                {"Joven", "Sí", "Sí"}, {"Joven", "Sí", "Sí"}, {"Adulto", "Sí", "Sí"}, {"Adulto", "Sí", "Sí"},
                {"Joven", "No", "Sí"}, {"Joven", "No", "No"}, {"Adulto", "No", "No"}, {"Adulto", "No", "No"},
                {"Adulto", "No", "No"}, {"Joven", "No", "No"}};
        List<Ejemplo> datos = new ArrayList<>();
        for (String[] f : filas) {
            datos.add(new Ejemplo(new String[]{f[0], f[1]}, f[2]));
        }
        return datos;
    }

    @Test
    void entropiaYGananciasComoLaSesion02() {
        ArbolID3 id3 = new ArbolID3(ATRIBUTOS, DOMINIOS);
        assertEquals(1.0, ArbolID3.calcularEntropia(clientes()), 1e-9);
        assertEquals(0.390, id3.entropiaDespues(clientes(), "Descuento"), 0.001);
        assertEquals(0.610, id3.ganancia(clientes(), "Descuento"), 0.001);
        assertEquals(0.971, id3.entropiaDespues(clientes(), "Edad"), 0.001);
        assertEquals(0.029, id3.ganancia(clientes(), "Edad"), 0.001);
        assertEquals("Descuento", id3.elegirMejorAtributo(clientes(), ATRIBUTOS));
    }

    @Test
    void entropiaDeCasosExtremos() {
        assertEquals(0.0, ArbolID3.entropia(0, 0), 1e-12);
        assertEquals(0.0, ArbolID3.entropia(5, 0), 1e-12);
        assertEquals(1.0, ArbolID3.entropia(3, 3), 1e-12);
        assertEquals(0.650, ArbolID3.entropia(1, 5), 0.001);
    }

    @Test
    void arbolYPrediccionIgualQueLaGuia() {
        ArbolID3 id3 = new ArbolID3(ATRIBUTOS, DOMINIOS);
        id3.entrenar(clientes());
        assertEquals("Descuento", id3.raiz().getAtributo());
        assertEquals("No", id3.predecir(new String[]{"Adulto", "No"}));
        assertEquals("Sí", id3.predecir(new String[]{"Joven", "Sí"}));
        assertEquals(5, id3.contarNodos());   // Descuento, Sí-hoja, Edad, Joven-hoja, Adulto-hoja
        assertEquals(3, id3.contarHojas());
        assertEquals(2, id3.profundidad());
    }

    @Test
    void valorDesconocidoUsaLaMayoriaDelNodo() {
        ArbolID3 id3 = new ArbolID3(ATRIBUTOS, DOMINIOS);
        id3.entrenar(clientes());
        assertEquals("No", id3.predecir(new String[]{"Mayor", "No"}));
    }

    @Test
    void ramaSinEjemplosEsHojaConLaMayoriaDelPadre() {
        // Solo hay jóvenes: al dividir por Edad, la rama Adulto queda sin ejemplos
        List<Ejemplo> datos = List.of(
                new Ejemplo(new String[]{"Joven", "Sí"}, "Sí"),
                new Ejemplo(new String[]{"Joven", "No"}, "No"),
                new Ejemplo(new String[]{"Joven", "No"}, "Sí"));
        ArbolID3 id3 = new ArbolID3(ATRIBUTOS, DOMINIOS);
        id3.entrenar(datos);
        assertEquals("Descuento", id3.raiz().getAtributo());          // ganancia 0.25 contra 0 de Edad
        ArbolID3.NodoID3 nodoNo = id3.raiz().getRamas().get("No");     // 1 Sí / 1 No → se divide por Edad
        assertEquals("Edad", nodoNo.getAtributo());
        ArbolID3.NodoID3 adulto = nodoNo.getRamas().get("Adulto");
        assertTrue(adulto.esHoja());
        assertTrue(adulto.isVacia());
        assertEquals(nodoNo.getPrediccion(), adulto.getPrediccion()); // mayoría del padre
        assertFalse(nodoNo.getRamas().get("Joven").isVacia());
    }

    @Test
    void prepodaDetieneLaDivision() {
        ArbolID3 id3 = new ArbolID3(ATRIBUTOS, DOMINIOS, 20, 0.0);
        id3.entrenar(clientes()); // 10 ejemplos < 20: la raíz ya es hoja
        assertTrue(id3.raiz().esHoja());
        assertEquals("Sí", id3.raiz().getPrediccion()); // empate 5-5: igual que la guía, responde "Sí"
    }
}
