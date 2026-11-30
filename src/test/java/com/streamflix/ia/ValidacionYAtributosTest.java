package com.streamflix.ia;

import com.streamflix.datos.DatasetManager;
import com.streamflix.modelo.Interaccion;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pliegues correctos y atributos sin "trampa" (sin usar la etiqueta ni el examen). */
class ValidacionYAtributosTest {

    private final DatasetManager dm = DatasetManager.getInstancia();

    @Test
    void losPlieguesNoSeRepitenYCubrenTodo() {
        List<List<Interaccion>> pliegues = ValidacionCruzada.particionar(dm.getInteracciones(), 5, 42);
        Set<Interaccion> vistas = Collections.newSetFromMap(new IdentityHashMap<>());
        int total = 0;
        for (List<Interaccion> p : pliegues) {
            for (Interaccion i : p) {
                assertTrue(vistas.add(i), "una interacción aparece en dos pliegues");
            }
            total += p.size();
        }
        assertEquals(dm.getInteracciones().size(), total);
    }

    @Test
    void losPlieguesMantienenLaProporcionDeSi() {
        double global = dm.getInteracciones().stream().filter(Interaccion::leGusto).count()
                / (double) dm.getInteracciones().size();
        for (List<Interaccion> p : ValidacionCruzada.particionar(dm.getInteracciones(), 5, 42)) {
            double local = p.stream().filter(Interaccion::leGusto).count() / (double) p.size();
            assertEquals(global, local, 0.02);
        }
    }

    @Test
    void cadaAtributoUsaSoloValoresDeSuDominio() {
        ConstructorEjemplos c = new ConstructorEjemplos(dm.getPeliculas(), dm.getInteracciones());
        for (Interaccion i : dm.getInteracciones()) {
            Ejemplo e = c.ejemplo(i);
            for (int k = 0; k < ConstructorEjemplos.ATRIBUTOS.size(); k++) {
                assertTrue(ConstructorEjemplos.DOMINIOS.get(ConstructorEjemplos.ATRIBUTOS.get(k)).contains(e.valor(k)));
            }
            assertEquals(i.leGusto() ? ArbolID3.SI : ArbolID3.NO, e.clase());
        }
    }

    @Test
    void laValoracionDeOtrosNoIncluyeLaPropiaFila() {
        // Si la propia calificación contara, cambiarla cambiaría el atributo; con deja-uno-fuera no cambia.
        Interaccion i = dm.getInteracciones().stream().filter(Interaccion::isCalificada).findFirst().orElseThrow();
        ConstructorEjemplos conFila = new ConstructorEjemplos(dm.getPeliculas(), dm.getInteracciones());
        List<Interaccion> sinFila = new ArrayList<>(dm.getInteracciones());
        sinFila.remove(i);
        ConstructorEjemplos sinLaFila = new ConstructorEjemplos(dm.getPeliculas(), sinFila);
        String[] a = conFila.ejemplo(i).valores();
        String[] b = sinLaFila.ejemplo(i).valores();
        assertEquals(List.of(a), List.of(b));
    }

    @Test
    void elId3SuperaALaLineaBase() {
        List<List<Interaccion>> pliegues = ValidacionCruzada.particionar(dm.getInteracciones(), 5, 42);
        double base = ValidacionCruzada.evaluar(new ModeloMayoritario(), dm.getPeliculas(), pliegues).matriz().exactitud();
        double id3 = ValidacionCruzada.evaluar(new ModeloID3("ID3", 60, 0.01), dm.getPeliculas(), pliegues).matriz().exactitud();
        assertTrue(id3 > base, "ID3 " + id3 + " no supera la línea base " + base);
    }

    @Test
    void simplificarNoCambiaNingunaPrediccion() {
        ConstructorEjemplos c = new ConstructorEjemplos(dm.getPeliculas(), dm.getInteracciones());
        List<Ejemplo> ejemplos = dm.getInteracciones().stream().map(c::ejemplo).toList();
        ArbolID3 original = new ArbolID3(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS, 60, 0.01);
        original.entrenar(ejemplos);
        ArbolID3 simple = new ArbolID3(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS, 60, 0.01);
        simple.entrenar(ejemplos);
        assertTrue(simple.simplificar() > 0);
        assertTrue(simple.contarNodos() < original.contarNodos());
        for (Ejemplo e : ejemplos) {
            assertEquals(original.predecir(e.valores()), simple.predecir(e.valores()));
        }
    }

    @Test
    void laplaceEvitaProbabilidadesDeCienPorCiento() {
        assertEquals(5.0 / 6.0, ArbolID3.laplace(4, 4), 1e-9);
        assertEquals(0.5, ArbolID3.laplace(0, 0), 1e-9);
    }

    @Test
    void prediceDatosNuevosQueNoEstanEnElDataset() {
        var u = new com.streamflix.modelo.Usuario("Nuevo", "nuevo.test", 22, List.of("Acción"),
                new com.streamflix.modelo.Cuenta("n@x.test", "0".repeat(64), "ACTIVA"));
        var estreno = new com.streamflix.modelo.Pelicula("Estreno de prueba", List.of("Acción"), 13, 118, 2026,
                java.time.LocalDate.of(2026, 11, 20), "s");
        ConstructorEjemplos c = new ConstructorEjemplos(dm.getPeliculas(), dm.getInteracciones());
        String[] v = c.valores(u, estreno); // antes fallaba con NullPointerException
        assertEquals("Una", v[0]);
        assertEquals("Baja", v[2]);       // nadie la vio: popularidad baja
        assertEquals("SinDatos", v[3]);   // sin calificaciones
        assertEquals("SinDatos", v[4]);   // sin vistas
        ArbolID3 id3 = new ArbolID3(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS, 60, 0.01);
        id3.entrenar(dm.getInteracciones().stream().map(c::ejemplo).toList());
        assertTrue(List.of(ArbolID3.SI, ArbolID3.NO).contains(id3.predecir(v)));
    }

    @Test
    void laMatrizDeConfusionCalculaBien() {
        MatrizConfusion m = new MatrizConfusion();
        m.registrar(true, true);   // VP
        m.registrar(true, false);  // FN
        m.registrar(false, true);  // FP
        m.registrar(false, false); // VN
        m.registrar(false, false); // VN
        assertEquals(0.6, m.exactitud(), 1e-9);
        assertEquals(0.5, m.precision(), 1e-9);
        assertEquals(0.5, m.sensibilidad(), 1e-9);
        assertEquals(0.5, m.f1(), 1e-9);
        assertNotEquals(0, m.total());
    }
}
