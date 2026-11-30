package com.streamflix.guia;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Comprueba los números de la Sesión 02 / Guía Práctica con el código de la guía. */
class GuiaID3PuroTest {

    @Test
    void entropiaInicialEsUnBit() {
        assertEquals(1.00, GuiaID3Puro.calcularEntropia(GuiaID3Puro.clientes()), 1e-9);
    }

    @Test
    void gananciaDeDescuentoEs061() {
        // 1 - (4/10·0 + 6/10·H(1/6)) = 1 - 0.6·0.650 = 0.610
        assertEquals(0.610, GuiaID3Puro.calcularGanancia(GuiaID3Puro.clientes(), "Descuento"), 0.001);
    }

    @Test
    void gananciaDeEdadEs003NoCero() {
        // Joven 3 Sí/2 No y Adulto 2 Sí/3 No → H después = 0.971 → ganancia 0.029 (la diapositiva 37 dice 0.00)
        assertEquals(0.029, GuiaID3Puro.calcularGanancia(GuiaID3Puro.clientes(), "Edad"), 0.001);
    }

    @Test
    void arbolYPrediccionesDeLaGuia() {
        GuiaID3Puro.Nodo arbol = GuiaID3Puro.construirArbolID3(GuiaID3Puro.clientes(), Arrays.asList("Edad", "Descuento"));
        assertEquals("Descuento", arbol.atributo);
        assertEquals("No", GuiaID3Puro.predecir(arbol, "Adulto", "No"));
        assertEquals("Sí", GuiaID3Puro.predecir(arbol, "Joven", "Sí"));
        assertEquals("No", GuiaID3Puro.predecir(arbol, "Joven", "No"));
    }

    @Test
    void valorDesconocidoYaNoLanzaNullPointerException() {
        GuiaID3Puro.Nodo arbol = GuiaID3Puro.construirArbolID3(GuiaID3Puro.clientes(), Arrays.asList("Edad", "Descuento"));
        // "Mayor" no existe en los datos: responde la mayoría del nodo Edad (Descuento = No: 1 Sí / 5 No)
        assertEquals("No", GuiaID3Puro.predecir(arbol, "Mayor", "No"));
    }
}
