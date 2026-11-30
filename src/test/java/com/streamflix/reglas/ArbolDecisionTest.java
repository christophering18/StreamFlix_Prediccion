package com.streamflix.reglas;

import com.streamflix.modelo.Cuenta;
import com.streamflix.modelo.Pelicula;
import com.streamflix.modelo.Usuario;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Casos del Canva (diapositiva 11) y del diagrama del árbol de reglas. */
class ArbolDecisionTest {

    private final ArbolDecision arbol = new ArbolDecision();
    private final Usuario adulto = usuario(30);
    private final Pelicula drama = new Pelicula("X", List.of("Drama"), 13, 100, 2020, LocalDate.of(2025, 1, 1), "s");
    private final Pelicula terror = new Pelicula("Y", List.of("Terror"), 18, 100, 2020, LocalDate.of(2025, 1, 1), "s");

    private static Usuario usuario(int edad) {
        return new Usuario("Ana", "ana", edad, List.of("Drama"), new Cuenta("a@b.test", "0".repeat(64), "ACTIVA"));
    }

    @Test
    void tamanoDelArbol26Nodos11Preguntas15Hojas() {
        assertEquals(26, arbol.contarNodos());
        assertEquals(11, arbol.contarPreguntas());
        assertEquals(15, arbol.contarHojas());
        assertEquals(4, arbol.getEtapas().size());
    }

    @Test
    void ejemploDelCanva90Por35EstrellasFueraDelTop10Da7() {
        Evaluacion e = arbol.evaluar(Caso.manual(adulto, drama, Set.of("Drama"), 90, 3.5, 4, 25));
        assertEquals(4, e.getPuntosVisualizacion()); // round(90/25 = 3.6) = 4
        assertEquals(3, e.getPuntosCalificacion());  // round(3.5) = 4 → 4 o 5
        assertEquals(0, e.getPuntosPopularidad());
        assertEquals(7, e.getTotal());
        assertEquals("Recomendar", e.getClasificacion());
    }

    @Test
    void limiteDelUmbral5NoRecomienda6Recomienda() {
        // 50 % → 2 puntos; 3 estrellas → 2 puntos; puesto 8 → 2 puntos: total 6 → Recomendar
        Evaluacion seis = arbol.evaluar(Caso.manual(adulto, drama, Set.of("Drama"), 50, 3, 1, 8));
        assertEquals(6, seis.getTotal());
        assertEquals("Recomendar", seis.getClasificacion());
        // 25 % → 1 punto; 1 estrella → 1 punto; puesto 2 → 3 puntos: total 5 → No recomendar
        Evaluacion cinco = arbol.evaluar(Caso.manual(adulto, drama, Set.of("Drama"), 25, 1, 1, 2));
        assertEquals(5, cinco.getTotal());
        assertEquals("No recomendar", cinco.getClasificacion());
    }

    @Test
    void filtrosDescartan() {
        Evaluacion sinGenero = arbol.evaluar(Caso.manual(adulto, drama, Set.of("Comedia"), 100, 5, 3, 1));
        assertTrue(sinGenero.isDescartada());
        assertFalse(sinGenero.isRecomendada());
        Evaluacion menor = arbol.evaluar(Caso.manual(usuario(12), terror, Set.of("Terror"), 100, 5, 3, 1));
        assertTrue(menor.isDescartada());
        assertEquals("No recomendar", menor.getClasificacion());
    }

    @Test
    void sinCalificacionesDaCeroEnCalificacion() {
        Evaluacion e = arbol.evaluar(Caso.manual(adulto, drama, Set.of("Drama"), 100, 0, 0, 1));
        assertEquals(0, e.getPuntosCalificacion());
        assertEquals(7, e.getTotal());
    }

    @Test
    void elCaminoTerminaEnHojasDeLasCuatroEtapas() {
        Evaluacion e = arbol.evaluar(Caso.manual(adulto, drama, Set.of("Drama"), 90, 3.5, 4, 25));
        long hojas = e.getPasos().stream().filter(Paso::hoja).count();
        assertEquals(4, hojas);
    }
}
