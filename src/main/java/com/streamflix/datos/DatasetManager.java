package com.streamflix.datos;

import com.streamflix.modelo.Cuenta;
import com.streamflix.modelo.EstadisticaPelicula;
import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;
import com.streamflix.modelo.Usuario;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Carga el ÚNICO archivo de datos (streamflix.csv), valida cada fila y reconstruye los objetos.
 *
 * El archivo NO tiene columnas de ID (indicación del profesor). Las claves naturales son:
 *  - usuario  → nombre_usuario (único)
 *  - película → titulo (único)
 *  - interacción → el par (nombre_usuario, titulo), que no se puede repetir.
 * Se crea una sola instancia de Usuario por nombre_usuario y de Pelicula por título; cada
 * Interaccion apunta a esos objetos y se agrega al historial de la Cuenta de su usuario.
 *
 * Formato: UTF-8, separador ';', listas de géneros separadas por '|', 18 columnas.
 */
public final class DatasetManager {

    public static final String RECURSO = "/data/streamflix.csv";

    /** Formato de fecha con el que Excel guarda el CSV en español: 2/01/2025. */
    private static final DateTimeFormatter FECHA_EXCEL = DateTimeFormatter.ofPattern("d/M/uuuu");

    /** Las 18 columnas, en el orden exacto del archivo. */
    public static final List<String> COLUMNAS = List.of(
            "porcentaje_visto", "estrellas", "fecha", "le_gusto",
            "nombre", "nombre_usuario", "edad", "generos_preferidos", "correo",
            "contraseña_sha256", "estado_cuenta",
            "titulo", "generos", "calif_edad", "duracion_min", "año", "fecha_agregada", "sinopsis");

    private static final Set<Integer> PORCENTAJES_VALIDOS = Set.of(25, 50, 75, 100);
    private static final Set<String> ESTADOS_VALIDOS = Set.of("ACTIVA", "SUSPENDIDA", "INACTIVA");
    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern CORREO = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private static DatasetManager instancia;

    private final Supplier<Reader> origen;
    private Map<String, Usuario> usuarios = Map.of();
    private Map<String, Pelicula> peliculas = Map.of();
    private List<Interaccion> interacciones = List.of();
    private Map<String, EstadisticaPelicula> estadisticas = Map.of();
    private int version;

    private DatasetManager(Supplier<Reader> origen) {
        this.origen = origen;
    }

    /** Instancia única que lee src/main/resources/data/streamflix.csv. */
    public static synchronized DatasetManager getInstancia() {
        if (instancia == null) {
            DatasetManager dm = new DatasetManager(DatasetManager::abrirRecurso);
            dm.cargarTodo();
            instancia = dm;
        }
        return instancia;
    }

    /** Crea un gestor independiente que lee desde otro origen (se usa en las pruebas). */
    public static DatasetManager desde(Supplier<Reader> origen) {
        DatasetManager dm = new DatasetManager(origen);
        dm.cargarTodo();
        return dm;
    }

    private static Reader abrirRecurso() {
        InputStream in = DatasetManager.class.getResourceAsStream(RECURSO);
        if (in == null) {
            throw new DatasetInvalidoException(0, "No se encontró " + RECURSO + " en el classpath");
        }
        return new InputStreamReader(in, StandardCharsets.UTF_8);
    }

    /**
     * Lee todas las filas, valida su coherencia, relaciona objetos y recalcula estadísticas.
     * Si algo falla no cambia los datos actuales. Cada recarga correcta aumenta la versión.
     */
    public synchronized void cargarTodo() {
        Map<String, Usuario> nuevosUsuarios = new LinkedHashMap<>();
        Map<String, Pelicula> nuevasPeliculas = new LinkedHashMap<>();
        List<Interaccion> nuevasInteracciones = new ArrayList<>();
        Set<String> pares = new HashSet<>();
        Map<String, String> usuarioPorCorreo = new HashMap<>();

        try (BufferedReader br = new BufferedReader(origen.get())) {
            String encabezado = br.readLine();
            if (encabezado == null) {
                throw new DatasetInvalidoException(1, "el archivo está vacío");
            }
            if (encabezado.startsWith("﻿")) {
                encabezado = encabezado.substring(1); // BOM de UTF-8
            }
            List<String> columnas = dividir(encabezado, 1);
            if (!columnas.equals(COLUMNAS)) {
                throw new DatasetInvalidoException(1, "el encabezado no tiene las 18 columnas esperadas: " + columnas);
            }
            String linea;
            int numero = 1;
            while ((linea = br.readLine()) != null) {
                numero++;
                if (linea.isBlank()) {
                    continue;
                }
                List<String> c = dividir(linea, numero);
                if (c.size() != COLUMNAS.size()) {
                    throw new DatasetInvalidoException(numero, "tiene " + c.size() + " columnas y deben ser 18");
                }
                Fila f = new Fila(c, numero);

                // Usuario: una sola instancia por nombre_usuario, con los mismos datos en todas sus filas
                Usuario u = leerUsuario(f);
                Usuario existente = nuevosUsuarios.putIfAbsent(u.getNombreUsuario(), u);
                if (existente != null) {
                    if (!existente.mismosDatos(u)) {
                        throw new DatasetInvalidoException(numero, "los datos del usuario '" + u.getNombreUsuario()
                                + "' no coinciden con su primera fila");
                    }
                    u = existente;
                }
                String otro = usuarioPorCorreo.putIfAbsent(u.getCuenta().getCorreo(), u.getNombreUsuario());
                if (otro != null && !otro.equals(u.getNombreUsuario())) {
                    throw new DatasetInvalidoException(numero, "el correo pertenece a dos usuarios distintos");
                }

                // Película: una sola instancia por título, con los mismos datos en todas sus filas
                Pelicula p = leerPelicula(f);
                Pelicula existenteP = nuevasPeliculas.putIfAbsent(p.getTitulo(), p);
                if (existenteP != null) {
                    if (!existenteP.mismosDatos(p)) {
                        throw new DatasetInvalidoException(numero, "los datos de la película '" + p.getTitulo()
                                + "' no coinciden con su primera fila");
                    }
                    p = existenteP;
                }

                // Interacción: el par usuario-película no se puede repetir
                if (!pares.add(u.getNombreUsuario() + "\u0000" + p.getTitulo())) {
                    throw new DatasetInvalidoException(numero, "el usuario '" + u.getNombreUsuario()
                            + "' ya tiene una fila para '" + p.getTitulo() + "'");
                }
                int porcentaje = f.entero("porcentaje_visto", 0, 100);
                if (!PORCENTAJES_VALIDOS.contains(porcentaje)) {
                    throw new DatasetInvalidoException(numero, "porcentaje_visto debe ser 25, 50, 75 o 100");
                }
                Integer estrellas = f.texto("estrellas").isEmpty() ? null : f.entero("estrellas", 0, 5);
                if (estrellas != null && porcentaje != 100) {
                    throw new DatasetInvalidoException(numero, "hay estrellas en una vista incompleta");
                }
                LocalDate fecha = f.fecha("fecha");
                if (fecha.isBefore(p.getFechaAgregada())) {
                    throw new DatasetInvalidoException(numero, "la fecha es anterior a la fecha en que se agregó la película");
                }
                if (!u.puedeVer(p)) {
                    throw new DatasetInvalidoException(numero, "el usuario no tiene edad para esta película");
                }
                Interaccion i = new Interaccion(u, p, porcentaje, estrellas, fecha);
                int leGusto = f.entero("le_gusto", 0, 1);
                if ((leGusto == 1) != i.leGusto()) {
                    throw new DatasetInvalidoException(numero, "le_gusto incoherente: debe ser 1 solo con 4 o 5 estrellas");
                }
                nuevasInteracciones.add(i);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el dataset", e);
        }
        if (nuevasInteracciones.isEmpty()) {
            throw new DatasetInvalidoException(0, "el archivo no tiene interacciones");
        }
        // Todo es válido: se reconstruyen los historiales y se reemplazan los datos de una sola vez
        for (Interaccion i : nuevasInteracciones) {
            i.getUsuario().registrar(i);
        }
        this.usuarios = Collections.unmodifiableMap(nuevosUsuarios);
        this.peliculas = Collections.unmodifiableMap(nuevasPeliculas);
        this.interacciones = Collections.unmodifiableList(nuevasInteracciones);
        this.estadisticas = Collections.unmodifiableMap(
                CalculadoraEstadisticas.calcular(nuevasPeliculas.values(), nuevasInteracciones));
        this.version++;
    }

    private static Usuario leerUsuario(Fila f) {
        String nombre = f.obligatorio("nombre");
        String nombreUsuario = f.obligatorio("nombre_usuario");
        int edad = f.entero("edad", 1, 120);
        List<String> preferidos = f.lista("generos_preferidos");
        String correo = f.obligatorio("correo");
        if (!CORREO.matcher(correo).matches()) {
            throw new DatasetInvalidoException(f.numero, "correo inválido");
        }
        String hash = f.obligatorio("contraseña_sha256");
        if (!SHA256.matcher(hash).matches()) {
            throw new DatasetInvalidoException(f.numero, "contrasena_sha256 debe tener 64 caracteres hexadecimales");
        }
        String estado = f.obligatorio("estado_cuenta");
        if (!ESTADOS_VALIDOS.contains(estado)) {
            throw new DatasetInvalidoException(f.numero, "estado_cuenta debe ser " + ESTADOS_VALIDOS);
        }
        return new Usuario(nombre, nombreUsuario, edad, preferidos, new Cuenta(correo, hash, estado));
    }

    private static Pelicula leerPelicula(Fila f) {
        return new Pelicula(f.obligatorio("titulo"), f.lista("generos"),
                f.entero("calif_edad", 0, 18), f.entero("duracion_min", 1, 600),
                f.entero("año", 1900, 2100), f.fecha("fecha_agregada"), f.obligatorio("sinopsis"));
    }

    /** Divide una línea por ';' respetando comillas dobles ("a;b" y "" dentro de comillas). */
    static List<String> dividir(String linea, int numero) {
        List<String> campos = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean entreComillas = false;
        for (int k = 0; k < linea.length(); k++) {
            char ch = linea.charAt(k);
            if (entreComillas) {
                if (ch == '"') {
                    if (k + 1 < linea.length() && linea.charAt(k + 1) == '"') {
                        actual.append('"');
                        k++;
                    } else {
                        entreComillas = false;
                    }
                } else {
                    actual.append(ch);
                }
            } else if (ch == '"') {
                entreComillas = true;
            } else if (ch == ';') {
                campos.add(actual.toString());
                actual.setLength(0);
            } else {
                actual.append(ch);
            }
        }
        if (entreComillas) {
            throw new DatasetInvalidoException(numero, "comillas sin cerrar");
        }
        campos.add(actual.toString());
        return campos;
    }

    /** Acceso a los campos de una fila por nombre de columna, con validación de tipo y rango. */
    private static final class Fila {
        private final List<String> campos;
        private final int numero;

        Fila(List<String> campos, int numero) {
            this.campos = campos;
            this.numero = numero;
        }

        String texto(String columna) {
            return campos.get(COLUMNAS.indexOf(columna)).trim();
        }

        String obligatorio(String columna) {
            String v = texto(columna);
            if (v.isEmpty()) {
                throw new DatasetInvalidoException(numero, columna + " está vacío");
            }
            return v;
        }

        int entero(String columna, int min, int max) {
            String v = obligatorio(columna);
            try {
                int n = Integer.parseInt(v);
                if (n < min || n > max) {
                    throw new DatasetInvalidoException(numero, columna + " fuera de rango (" + min + " a " + max + "): " + v);
                }
                return n;
            } catch (NumberFormatException e) {
                throw new DatasetInvalidoException(numero, columna + " no es un número entero: " + v);
            }
        }

        /**
         * Acepta AAAA-MM-DD (formato del archivo) y también D/MM/AAAA, que es como Excel
         * guarda las fechas si alguien abre el CSV y lo vuelve a guardar.
         */
        LocalDate fecha(String columna) {
            String v = obligatorio(columna);
            try {
                return LocalDate.parse(v);
            } catch (DateTimeParseException e) {
                try {
                    return LocalDate.parse(v, FECHA_EXCEL);
                } catch (DateTimeParseException e2) {
                    throw new DatasetInvalidoException(numero, columna + " no tiene formato AAAA-MM-DD ni D/MM/AAAA: " + v);
                }
            }
        }

        List<String> lista(String columna) {
            List<String> valores = Arrays.stream(obligatorio(columna).split("\\|")).map(String::trim).toList();
            if (valores.stream().anyMatch(String::isEmpty) || new HashSet<>(valores).size() != valores.size()) {
                throw new DatasetInvalidoException(numero, columna + " tiene géneros vacíos o repetidos");
            }
            return valores;
        }
    }

    // ------------------------------------------------------------------ consultas

    public Usuario buscarUsuario(String nombreUsuario) { return usuarios.get(nombreUsuario); }
    public Pelicula buscarPelicula(String titulo) { return peliculas.get(titulo); }
    public Collection<Usuario> getUsuarios() { return usuarios.values(); }
    public Collection<Pelicula> getPeliculas() { return peliculas.values(); }
    public List<Interaccion> getInteracciones() { return interacciones; }
    public EstadisticaPelicula getEstadistica(String titulo) { return estadisticas.get(titulo); }
    public Map<String, EstadisticaPelicula> getEstadisticas() { return estadisticas; }
    public int getVersion() { return version; }
}
