package com.streamflix.web;

import com.streamflix.datos.DatasetManager;
import com.streamflix.modelo.Pelicula;
import com.streamflix.modelo.Usuario;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * FRONTEND INTERACTIVO DE STREAMFLIX (ejecutar con Run File en NetBeans o con ejecutar_web.bat).
 *
 * Levanta un servidor web pequeño con el HttpServer que ya trae el JDK (no necesita Tomcat
 * ni librerías nuevas) y abre el navegador en http://localhost:8080/.
 *
 *  - /            → la página (src/main/resources/web: index.html, estilos.css, app.js)
 *  - /api/...     → el código de predicción (J48 de Weka, ID3 y árbol de reglas) en JSON
 *
 * Para detenerlo: botón Stop (cuadro rojo) en NetBeans, o cerrar la ventana de la consola.
 */
public final class ServidorWeb {

    public static final int PUERTO = 8080;
    private static final Logger LOG_NETLIB = Logger.getLogger("com.github.fommil");

    private final ServicioPrediccion servicio;

    private ServidorWeb(ServicioPrediccion servicio) {
        this.servicio = servicio;
    }

    public static void main(String[] args) throws IOException {
        LOG_NETLIB.setLevel(Level.OFF);
        System.out.println("Cargando streamflix.csv y entrenando el árbol J48 (Weka)...");
        ServicioPrediccion servicio = new ServicioPrediccion(DatasetManager.getInstancia());
        ServidorWeb web = new ServidorWeb(servicio);

        HttpServer server = null;
        String envPort = System.getenv("PORT");
        boolean enNube = envPort != null && !envPort.isBlank();
        int puerto = enNube ? Integer.parseInt(envPort.trim()) : PUERTO;
        boolean abrir = !enNube;
        for (String arg : args) {
            if ("--sin-navegador".equals(arg)) {
                abrir = false;
            } else {
                puerto = Integer.parseInt(arg);
            }
        }
        String host = enNube ? "0.0.0.0" : "localhost";
        for (int intento = 0; intento < 10 && server == null; intento++) {
            try {
                server = HttpServer.create(new InetSocketAddress(host, puerto), 0);
            } catch (BindException e) {
                if (enNube) {
                    throw e;
                }
                System.out.println("El puerto " + puerto + " está ocupado, probando el " + (puerto + 1) + "...");
                puerto++;
            }
        }
        if (server == null) {
            throw new IOException("No se encontró un puerto libre");
        }
        server.createContext("/api/", web::api);
        server.createContext("/", web::archivo);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();

        String url = "http://localhost:" + puerto + "/";
        System.out.println();
        System.out.println("=".repeat(70));
        System.out.println("  StreamFlix web lista en  " + url);
        System.out.println("  (si el navegador no se abre solo, copia esa dirección)");
        System.out.println("  Para detener el servidor: Stop en NetBeans o cerrar esta ventana.");
        System.out.println("=".repeat(70));
        if (abrir) {
            abrirNavegador(url);
        }
    }

    private static void abrirNavegador(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return;
            }
        } catch (Exception e) {
            // se intenta con el comando del sistema
        }
        try {
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
            }
        } catch (IOException e) {
            // el usuario abre la dirección a mano
        }
    }

    // ================================================================== API JSON

    private void api(HttpExchange ex) throws IOException {
        try {
            Map<String, String> p = parametros(ex);
            String ruta = ex.getRequestURI().getPath().substring("/api/".length());
            Object respuesta = switch (ruta) {
                case "resumen" -> servicio.resumen();
                case "usuarios" -> servicio.usuarios();
                case "peliculas" -> servicio.peliculas();
                case "generos" -> servicio.generos();
                case "recomendar" -> servicio.recomendar(servicio.resolverUsuario(p),
                        Integer.parseInt(p.getOrDefault("n", "10")));
                case "predecir" -> {
                    Usuario u = servicio.resolverUsuario(p);
                    Pelicula peli = servicio.resolverPelicula(p);
                    yield servicio.predecir(u, peli);
                }
                case "calificar" -> {
                    exigirPost(ex);
                    Usuario u = servicio.resolverUsuario(p);
                    Pelicula peli = servicio.resolverPelicula(p);
                    String est = p.getOrDefault("estrellas", "").trim();
                    yield servicio.calificar(u, peli, Integer.parseInt(p.getOrDefault("porcentaje", "0")),
                            est.isEmpty() ? null : Integer.valueOf(est));
                }
                case "historial" -> servicio.historialWeb();
                case "mi-historial" -> servicio.miHistorial(servicio.resolverUsuario(p));
                case "validacion" -> servicio.validacion();
                case "reiniciar" -> {
                    exigirPost(ex);
                    servicio.reiniciar();
                    yield Map.of("ok", true);
                }
                default -> throw new NoSuchFieldException(ruta);
            };
            enviar(ex, 200, "application/json; charset=utf-8", Json.escribir(respuesta).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchFieldException e) {
            error(ex, 404, "No existe /api/" + e.getMessage());
        } catch (IllegalArgumentException e) {
            error(ex, 400, e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            error(ex, 500, "Error interno: " + e.getMessage());
        }
    }

    private static void exigirPost(HttpExchange ex) {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            throw new IllegalArgumentException("Esta acción se envía con POST");
        }
    }

    private static void error(HttpExchange ex, int codigo, String mensaje) throws IOException {
        enviar(ex, codigo, "application/json; charset=utf-8",
                Json.escribir(Map.of("error", mensaje == null ? "Error" : mensaje)).getBytes(StandardCharsets.UTF_8));
    }

    /** Junta los parámetros de la URL (?a=1) y los del cuerpo de un formulario POST. */
    private static Map<String, String> parametros(HttpExchange ex) throws IOException {
        Map<String, String> p = new HashMap<>();
        leerParametros(ex.getRequestURI().getRawQuery(), p);
        if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
            try (InputStream in = ex.getRequestBody()) {
                leerParametros(new String(in.readAllBytes(), StandardCharsets.UTF_8), p);
            }
        }
        return p;
    }

    private static void leerParametros(String texto, Map<String, String> p) {
        if (texto == null || texto.isBlank()) {
            return;
        }
        for (String par : texto.split("&")) {
            int igual = par.indexOf('=');
            String clave = igual < 0 ? par : par.substring(0, igual);
            String valor = igual < 0 ? "" : par.substring(igual + 1);
            p.put(URLDecoder.decode(clave, StandardCharsets.UTF_8), URLDecoder.decode(valor, StandardCharsets.UTF_8));
        }
    }

    // ================================================================== archivos de la página

    private void archivo(HttpExchange ex) throws IOException {
        String ruta = ex.getRequestURI().getPath();
        if (ruta.equals("/")) {
            ruta = "/index.html";
        }
        if (ruta.contains("..")) {
            error(ex, 400, "Ruta inválida");
            return;
        }
        try (InputStream in = ServidorWeb.class.getResourceAsStream("/web" + ruta)) {
            if (in == null) {
                error(ex, 404, "No existe " + ruta);
                return;
            }
            enviar(ex, 200, tipo(ruta), in.readAllBytes());
        }
    }

    private static String tipo(String ruta) {
        if (ruta.endsWith(".html")) return "text/html; charset=utf-8";
        if (ruta.endsWith(".css")) return "text/css; charset=utf-8";
        if (ruta.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (ruta.endsWith(".svg")) return "image/svg+xml";
        if (ruta.endsWith(".png")) return "image/png";
        if (ruta.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }

    private static void enviar(HttpExchange ex, int codigo, String tipo, byte[] cuerpo) throws IOException {
        ex.getResponseHeaders().set("Content-Type", tipo);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(codigo, cuerpo.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(cuerpo);
        }
    }
}
