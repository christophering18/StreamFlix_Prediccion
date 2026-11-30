package com.streamflix.weka;

import com.streamflix.datos.DatasetManager;
import com.streamflix.ia.ArbolID3;
import com.streamflix.ia.ConstructorEjemplos;
import com.streamflix.ia.Ejemplo;
import com.streamflix.ia.ModeloMayoritario;
import com.streamflix.ia.ValidacionCruzada;
import com.streamflix.modelo.Interaccion;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El J48 (Weka) que ahora es el modelo principal. */
class ArbolJ48Test {

    // ---------------------------------------------------------------- datos de la Guía Práctica (Semana 16)

    private static final List<String> ATRIBUTOS_GUIA = List.of("Edad", "TieneDescuento", "NivelIngreso", "CanalVisita");
    private static final Map<String, List<String>> DOMINIOS_GUIA = new LinkedHashMap<>();

    static {
        DOMINIOS_GUIA.put("Edad", List.of("Joven", "Adulto"));
        DOMINIOS_GUIA.put("TieneDescuento", List.of("Sí", "No"));
        DOMINIOS_GUIA.put("NivelIngreso", List.of("Bajo", "Medio", "Alto"));
        DOMINIOS_GUIA.put("CanalVisita", List.of("Web", "Tienda"));
    }

    private static final String[][] MATRIZ_DATOS = {
        {"Joven",  "Sí", "Medio", "Web",    "Sí"},
        {"Joven",  "Sí", "Bajo",  "Web",    "Sí"},
        {"Adulto", "Sí", "Alto",  "Tienda", "Sí"},
        {"Adulto", "Sí", "Medio", "Web",    "Sí"},
        {"Joven",  "No", "Alto",  "Web",    "Sí"},
        {"Joven",  "No", "Bajo",  "Tienda", "No"},
        {"Adulto", "No", "Bajo",  "Tienda", "No"},
        {"Adulto", "No", "Medio", "Tienda", "No"},
        {"Adulto", "No", "Bajo",  "Web",    "No"},
        {"Joven",  "No", "Medio", "Tienda", "No"}
    };

    private static List<Ejemplo> clientesGuia() {
        List<Ejemplo> lista = new ArrayList<>();
        for (String[] f : MATRIZ_DATOS) {
            lista.add(new Ejemplo(new String[] {f[0], f[1], f[2], f[3]}, f[4]));
        }
        return lista;
    }

    /** ModeloJ48 de la guía: setUnpruned(false), setMinNumObj(1), setConfidenceFactor(0.25f). */
    private static ArbolJ48 j48Guia() {
        ArbolJ48 j48 = new ArbolJ48(ATRIBUTOS_GUIA, DOMINIOS_GUIA, true, 1, 0.25f);
        j48.entrenar(clientesGuia());
        return j48;
    }

    @Test
    void conLosDatosDeLaGuiaLaRaizEsTieneDescuento() {
        // Razón de ganancia: TieneDescuento 0.61/0.97 = 0.63 y es el único sobre la ganancia promedio
        assertEquals("TieneDescuento", j48Guia().raiz());
    }

    @Test
    void todosLosClientesConDescuentoCompran() {
        ArbolJ48 j48 = j48Guia();
        String[] cliente = {"Adulto", "Sí", "Bajo", "Tienda"};
        assertEquals("Sí", j48.predecir(cliente));
        assertEquals(List.of("TieneDescuento = Sí"), j48.camino(cliente));
        assertEquals(1.0, j48.probabilidadSi(cliente), 1e-9);
    }

    @Test
    void elClienteNuevoDeLaGuiaRecibeUnaPrediccion() {
        ArbolJ48 j48 = j48Guia();
        String[] nuevoCliente = {"Joven", "No", "Alto", "Web"};
        assertTrue(List.of("Sí", "No").contains(j48.predecir(nuevoCliente)));
        assertEquals("TieneDescuento = No", j48.camino(nuevoCliente).get(0));
        assertTrue(j48.contarHojas() >= 2);
        assertTrue(j48.contarNodos() > j48.contarHojas());
    }

    @Test
    void laConfiguracionSeMuestraComoEnWeka() {
        assertEquals("-C 0.25 -M 1", new ArbolJ48(ATRIBUTOS_GUIA, DOMINIOS_GUIA, true, 1, 0.25f).configuracion());
        assertEquals("-U -M 2", new ArbolJ48(ATRIBUTOS_GUIA, DOMINIOS_GUIA, false, 2, 0.25f).configuracion());
    }

    // ---------------------------------------------------------------- dataset de StreamFlix

    private final DatasetManager dm = DatasetManager.getInstancia();

    private List<Ejemplo> ejemplosStreamFlix() {
        ConstructorEjemplos c = new ConstructorEjemplos(dm.getPeliculas(), dm.getInteracciones());
        return dm.getInteracciones().stream().map(c::ejemplo).toList();
    }

    @Test
    void elCaminoLeidoDelArbolLlegaALaMismaClaseQueWeka() {
        List<Ejemplo> ejemplos = ejemplosStreamFlix();
        ArbolJ48 j48 = new ArbolJ48(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS);
        j48.entrenar(ejemplos);
        assertFalse(j48.raiz().startsWith("("), "J48 debería dividir al menos una vez");
        for (Ejemplo e : ejemplos) {
            String[] v = e.valores();
            List<String> camino = j48.camino(v);
            assertFalse(camino.isEmpty());
            assertTrue(camino.get(0).startsWith(j48.raiz() + " = "));
            assertTrue(camino.size() <= j48.profundidad());
            assertEquals(j48.predecir(v), j48.etiquetaHoja(v), "camino " + camino);
            double p = j48.probabilidadSi(v);
            assertTrue(p >= 0 && p <= 1);
            assertEquals(p >= 0.5, ArbolID3.SI.equals(j48.predecir(v)), "probabilidad " + p);
        }
    }

    @Test
    void elJ48SuperaALaLineaBase() {
        List<List<Interaccion>> pliegues = ValidacionCruzada.particionar(dm.getInteracciones(), 5, 42);
        double base = ValidacionCruzada.evaluar(new ModeloMayoritario(), dm.getPeliculas(), pliegues).matriz().exactitud();
        double j48 = ValidacionCruzada.evaluar(new ModeloWekaJ48(true), dm.getPeliculas(), pliegues).matriz().exactitud();
        assertTrue(j48 > base, "J48 " + j48 + " no supera la línea base " + base);
    }
}
