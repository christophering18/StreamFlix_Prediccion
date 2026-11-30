package com.streamflix.datos;

import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Usuario;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Carga del CSV real y rechazo de archivos que rompen las reglas de integridad. */
class DatasetManagerTest {

    private static List<String> lineas;

    @BeforeAll
    static void leerCsvOriginal() throws Exception {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                Objects.requireNonNull(DatasetManagerTest.class.getResourceAsStream(DatasetManager.RECURSO)),
                StandardCharsets.UTF_8))) {
            lineas = br.lines().toList();
        }
    }

    private static DatasetManager cargar(List<String> filas) {
        String texto = String.join("\n", filas);
        return DatasetManager.desde(() -> new StringReader(texto));
    }

    /** Copia del CSV cambiando un campo de la fila indicada (1 = primera fila de datos). */
    private static List<String> conCambio(int fila, String columna, UnaryOperator<String> cambio) {
        List<String> copia = new ArrayList<>(lineas);
        List<String> campos = new ArrayList<>(DatasetManager.dividir(copia.get(fila), fila + 1));
        int k = DatasetManager.COLUMNAS.indexOf(columna);
        campos.set(k, cambio.apply(campos.get(k)));
        copia.set(fila, String.join(";", campos));
        return copia;
    }

    private static int filaCon(java.util.function.Predicate<List<String>> condicion) {
        for (int n = 1; n < lineas.size(); n++) {
            if (condicion.test(DatasetManager.dividir(lineas.get(n), n + 1))) {
                return n;
            }
        }
        throw new IllegalStateException("No hay una fila así en el CSV");
    }

    private static String campo(List<String> c, String columna) {
        return c.get(DatasetManager.COLUMNAS.indexOf(columna));
    }

    @Test
    void cargaElDatasetReal() {
        DatasetManager dm = cargar(lineas);
        assertEquals(60, dm.getUsuarios().size());
        assertEquals(1569, dm.getInteracciones().size());
        assertEquals(376, dm.getInteracciones().stream().filter(com.streamflix.modelo.Interaccion::leGusto).count());
        assertEquals(120, dm.getPeliculas().size());
        assertEquals(lineas.size() - 1, dm.getInteracciones().size());
        assertEquals(18, DatasetManager.COLUMNAS.size());
        assertTrue(DatasetManager.COLUMNAS.stream().noneMatch(c -> c.startsWith("id")), "no debe haber columnas de ID");
        assertEquals(1, dm.getVersion());
    }

    @Test
    void unaSolaInstanciaPorUsuarioYHistorialesCompletos() {
        DatasetManager dm = cargar(lineas);
        int total = 0;
        for (Usuario u : dm.getUsuarios()) {
            for (Interaccion i : u.getCuenta().consultarHistorial()) {
                assertSame(u, i.getUsuario());
                assertSame(dm.buscarPelicula(i.getPelicula().getTitulo()), i.getPelicula());
            }
            total += u.getCuenta().consultarHistorial().size();
        }
        assertEquals(dm.getInteracciones().size(), total);
    }

    @Test
    void recargarNoDuplicaHistorialesYSubeLaVersion() {
        DatasetManager dm = cargar(lineas);
        dm.cargarTodo();
        dm.cargarTodo();
        assertEquals(3, dm.getVersion());
        int total = dm.getUsuarios().stream().mapToInt(u -> u.getCuenta().consultarHistorial().size()).sum();
        assertEquals(dm.getInteracciones().size(), total);
    }

    @Test
    void elRankingEmpiezaEn1YNoRepitePuestos() {
        DatasetManager dm = cargar(lineas);
        Set<Integer> puestos = new HashSet<>();
        dm.getEstadisticas().values().forEach(e -> puestos.add(e.getPuesto()));
        assertEquals(120, puestos.size());
        assertTrue(puestos.contains(1) && puestos.contains(120));
    }

    @Test
    void rechazaEncabezadoIncorrecto() {
        List<String> copia = new ArrayList<>(lineas);
        copia.set(0, copia.get(0).replace("le_gusto", "legusto"));
        assertEquals(1, assertThrows(DatasetInvalidoException.class, () -> cargar(copia)).getLinea());
    }

    @Test
    void rechazaParUsuarioPeliculaRepetido() {
        List<String> copia = new ArrayList<>(lineas);
        copia.add(copia.get(1)); // la misma fila otra vez: mismo usuario y misma película
        assertThrows(DatasetInvalidoException.class, () -> cargar(copia));
    }

    @Test
    void rechazaPorcentajeInvalido() {
        assertThrows(DatasetInvalidoException.class, () -> cargar(conCambio(1, "porcentaje_visto", v -> "60")));
    }

    @Test
    void rechazaEstrellasEnVistaIncompleta() {
        int n = filaCon(c -> !campo(c, "porcentaje_visto").equals("100"));
        assertThrows(DatasetInvalidoException.class, () -> cargar(conCambio(n, "estrellas", v -> "5")));
    }

    @Test
    void rechazaEstrellasFueraDeRango() {
        int n = filaCon(c -> !campo(c, "estrellas").isEmpty());
        assertThrows(DatasetInvalidoException.class, () -> cargar(conCambio(n, "estrellas", v -> "6")));
    }

    @Test
    void rechazaEtiquetaIncoherente() {
        assertThrows(DatasetInvalidoException.class,
                () -> cargar(conCambio(1, "le_gusto", v -> v.equals("1") ? "0" : "1")));
    }

    @Test
    void rechazaDatosContradictoriosDeUnUsuario() {
        List<String> primera = DatasetManager.dividir(lineas.get(1), 2);
        String usuario = campo(primera, "nombre_usuario");
        int otra = filaCon(c -> campo(c, "nombre_usuario").equals(usuario)
                && !campo(c, "titulo").equals(campo(primera, "titulo")));
        assertThrows(DatasetInvalidoException.class, () -> cargar(conCambio(otra, "edad", v -> "99")));
    }

    @Test
    void rechazaUsuarioSinEdadParaLaPelicula() {
        int n = filaCon(c -> Integer.parseInt(campo(c, "calif_edad")) >= 16
                && Integer.parseInt(campo(c, "edad")) >= 16);
        // cambia la edad en TODAS las filas de ese usuario para que no sea un error de "datos contradictorios"
        String usuario = campo(DatasetManager.dividir(lineas.get(n), n + 1), "nombre_usuario");
        List<String> copia = new ArrayList<>(lineas);
        for (int k = 1; k < copia.size(); k++) {
            List<String> c = new ArrayList<>(DatasetManager.dividir(copia.get(k), k + 1));
            if (campo(c, "nombre_usuario").equals(usuario)) {
                c.set(DatasetManager.COLUMNAS.indexOf("edad"), "10");
                copia.set(k, String.join(";", c));
            }
        }
        DatasetInvalidoException e = assertThrows(DatasetInvalidoException.class, () -> cargar(copia));
        assertTrue(e.getMessage().contains("edad"));
    }

    @Test
    void unaCargaFallidaNoCambiaLosDatos() {
        DatasetManager dm = cargar(lineas);
        int antes = dm.getInteracciones().size();
        assertEquals(1, dm.getVersion());
        // un gestor con origen inválido no llega a existir; el válido sigue igual
        assertThrows(DatasetInvalidoException.class, () -> cargar(conCambio(1, "porcentaje_visto", v -> "10")));
        assertEquals(antes, dm.getInteracciones().size());
    }

    @Test
    void aceptaFechasComoLasGuardaExcel() {
        // Excel guarda 2025-01-02 como 2/01/2025: el archivo debe seguir cargando igual
        DatasetManager iso = cargar(conCambio(1, "fecha", v -> "2026-01-02"));
        DatasetManager excel = cargar(conCambio(1, "fecha", v -> "2/01/2026"));
        assertEquals(iso.getInteracciones().get(0).getFecha(), excel.getInteracciones().get(0).getFecha());
    }

    @Test
    void lasColumnasUsanTildeYEnie() {
        assertTrue(DatasetManager.COLUMNAS.contains("año"));
        assertTrue(DatasetManager.COLUMNAS.contains("contraseña_sha256"));
    }

    @Test
    void dividirRespetaComillas() {
        assertEquals(List.of("a", "b;c", "d\"e"), DatasetManager.dividir("a;\"b;c\";\"d\"\"e\"", 1));
    }
}
