package com.streamflix.web;

import com.streamflix.datos.DatasetManager;
import com.streamflix.modelo.Pelicula;
import com.streamflix.modelo.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ServicioPrediccionTest {

    private ServicioPrediccion servicio;

    @BeforeEach
    void preparar() {
        servicio = new ServicioPrediccion(DatasetManager.getInstancia());
    }

    @Test
    void resumenIncluyeDatasetGananciasYArboles() {
        Map<String, Object> r = servicio.resumen();
        @SuppressWarnings("unchecked")
        Map<String, Object> dataset = (Map<String, Object>) r.get("dataset");
        assertEquals(60, dataset.get("usuarios"));
        assertEquals(120, dataset.get("peliculas"));
        assertEquals(1569, dataset.get("interacciones"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> ganancias = (List<Map<String, Object>>) r.get("ganancias");
        assertEquals(7, ganancias.size());

        @SuppressWarnings("unchecked")
        Map<String, Object> j48 = (Map<String, Object>) r.get("j48");
        assertTrue((int) j48.get("nodos") > 1);
        assertTrue((int) j48.get("hojas") > 1);

        String json = Json.escribir(r);
        assertTrue(json.startsWith("{") && json.endsWith("}"));
        assertTrue(json.contains("\"coincidencia_genero\""));
    }

    @Test
    void recomendarYPredecirConPerfilNuevoYPeliculaNueva() {
        Usuario u = servicio.resolverUsuario(Map.of("edad", "22", "generos", "Acción,Ciencia ficción"));
        assertEquals(22, u.getEdad());

        Map<String, Object> rec = servicio.recomendar(u, 5);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> lista = (List<Map<String, Object>>) rec.get("lista");
        assertEquals(5, lista.size());

        Pelicula nueva = servicio.resolverPelicula(Map.of(
                "nuevoTitulo", "Estreno Prueba",
                "nuevoGeneros", "Acción,Suspenso",
                "nuevoCalif", "13",
                "nuevoDuracion", "115",
                "nuevoAnio", "2026"
        ));
        Map<String, Object> pred = servicio.predecir(u, nueva);
        assertEquals(true, pred.get("apta"));
        assertNotNull(pred.get("j48"));
        assertNotNull(pred.get("id3"));
        assertNotNull(pred.get("reglas"));
    }

    @Test
    void calificarReentrenaElModeloYReiniciarRestaura() {
        Usuario u = servicio.resolverUsuario(Map.of("edad", "25", "generos", "Acción"));
        Pelicula p = servicio.resolverPelicula(Map.of("titulo", "Galaxia rebelde"));

        Map<String, Object> cal = servicio.calificar(u, p, 100, 5);
        assertEquals(true, cal.get("leGusto"));
        assertEquals(1570, cal.get("registros"));

        servicio.reiniciar();
        @SuppressWarnings("unchecked")
        Map<String, Object> dataset = (Map<String, Object>) servicio.resumen().get("dataset");
        assertEquals(1569, dataset.get("interacciones"));
        assertEquals(0, dataset.get("reentrenamientos"));
    }

    @Test
    void aprendeGeneroNuevoAlCalificarConCuatroOCincoEstrellas() {
        Usuario u = servicio.resolverUsuario(Map.of("edad", "25", "generos", "Comedia,Animación,Familiar"));
        List<Pelicula> terror = DatasetManager.getInstancia().getPeliculas().stream()
                .filter(p -> p.tieneGenero("Terror") && !p.tieneGenero("Comedia")
                        && !p.tieneGenero("Animación") && !p.tieneGenero("Familiar") && u.puedeVer(p))
                .toList();
        assertTrue(terror.size() >= 2, "Debe haber al menos 2 películas de Terror en el catálogo");

        Pelicula primera = terror.get(0);
        Pelicula segunda = terror.get(1);

        @SuppressWarnings("unchecked")
        Map<String, Object> atribAntes = (Map<String, Object>) servicio.predecir(u, segunda).get("atributos");
        assertEquals("Ninguna", atribAntes.get("coincidencia_genero"));

        // El usuario ve una película de Terror y le da 5 estrellas
        servicio.calificar(u, primera, 100, 5);

        Map<String, Object> predDespues = servicio.predecir(u, segunda);
        @SuppressWarnings("unchecked")
        Map<String, Object> atribDespues = (Map<String, Object>) predDespues.get("atributos");
        assertNotEquals("Ninguna", atribDespues.get("coincidencia_genero"),
                "Tras gustarle una película de Terror, el sistema debe aprender el género Terror");

        @SuppressWarnings("unchecked")
        Map<String, Object> infoUsuario = (Map<String, Object>) predDespues.get("usuario");
        @SuppressWarnings("unchecked")
        List<String> aprendidos = (List<String>) infoUsuario.get("generosAprendidos");
        assertTrue(aprendidos.contains("Terror"));
    }
}
