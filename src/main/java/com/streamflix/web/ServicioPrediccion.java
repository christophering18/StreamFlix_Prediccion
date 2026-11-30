package com.streamflix.web;

import com.streamflix.app.PrediccionStreamFlix;
import com.streamflix.datos.DatasetManager;
import com.streamflix.ia.ArbolID3;
import com.streamflix.ia.ConstructorEjemplos;
import com.streamflix.ia.Ejemplo;
import com.streamflix.ia.MatrizConfusion;
import com.streamflix.ia.ModeloID3;
import com.streamflix.ia.ModeloMayoritario;
import com.streamflix.ia.ModeloPrediccion;
import com.streamflix.ia.ModeloReglas;
import com.streamflix.ia.ValidacionCruzada;
import com.streamflix.modelo.Cuenta;
import com.streamflix.modelo.EstadisticaPelicula;
import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;
import com.streamflix.modelo.Usuario;
import com.streamflix.reglas.ArbolDecision;
import com.streamflix.reglas.Caso;
import com.streamflix.reglas.Evaluacion;
import com.streamflix.reglas.GustosEfectivos;
import com.streamflix.reglas.Paso;
import com.streamflix.weka.ArbolJ48;
import com.streamflix.weka.ModeloWekaJ48;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Lógica que usa el frontend web. Reutiliza EXACTAMENTE las mismas clases que la consola
 * (DatasetManager, ConstructorEjemplos, ArbolJ48, ArbolID3, ArbolDecision, ValidacionCruzada)
 * y devuelve los resultados como Map/List para convertirlos a JSON.
 *
 * Guarda el estado del sistema: historial de interacciones, árbol J48 entrenado y los
 * usuarios / películas nuevos que se crean desde la página. Todos los métodos son synchronized
 * porque el servidor atiende varias peticiones a la vez.
 */
public final class ServicioPrediccion {

    private final DatasetManager dm;
    private final ArbolDecision arbolReglas = new ArbolDecision();
    private final Map<String, Usuario> usuariosWeb = new LinkedHashMap<>();
    private final Map<String, Pelicula> peliculasWeb = new LinkedHashMap<>();
    private final List<Map<String, Object>> calificacionesWeb = new ArrayList<>();

    private List<Interaccion> historial;
    private ConstructorEjemplos constructor;
    private List<Ejemplo> ejemplos;
    private ArbolJ48 j48;
    private ArbolID3 id3;
    private int reentrenamientos;
    private List<Map<String, Object>> validacion;

    public ServicioPrediccion(DatasetManager dm) {
        this.dm = dm;
        reiniciar();
    }

    // ================================================================== estado

    /** Vuelve al dataset original: recarga el CSV y entrena de nuevo. */
    public synchronized void reiniciar() {
        dm.cargarTodo();
        usuariosWeb.clear();
        peliculasWeb.clear();
        calificacionesWeb.clear();
        historial = new ArrayList<>(dm.getInteracciones());
        reentrenamientos = 0;
        validacion = null;
        entrenar();
    }

    /** Arma la tabla de ejemplos y entrena el J48 (modelo principal) y el ID3 (comparación). */
    private void entrenar() {
        constructor = new ConstructorEjemplos(dm.getPeliculas(), historial);
        ejemplos = historial.stream().map(constructor::ejemplo).toList();
        ArbolJ48 nuevo = PrediccionStreamFlix.nuevoJ48();
        nuevo.entrenar(ejemplos);
        j48 = nuevo;
        ArbolID3 nuevoId3 = new ArbolID3(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS,
                PrediccionStreamFlix.MIN_EJEMPLOS, PrediccionStreamFlix.MIN_GANANCIA);
        nuevoId3.entrenar(ejemplos);
        nuevoId3.simplificar();
        id3 = nuevoId3;
    }

    // ================================================================== resumen / panel

    public synchronized Map<String, Object> resumen() {
        Map<String, Object> r = new LinkedHashMap<>();
        long positivos = historial.stream().filter(Interaccion::leGusto).count();
        long sinCalificar = historial.stream().filter(i -> !i.isCalificada()).count();

        Map<String, Object> dataset = new LinkedHashMap<>();
        dataset.put("usuarios", dm.getUsuarios().size());
        dataset.put("peliculas", dm.getPeliculas().size());
        dataset.put("interacciones", historial.size());
        dataset.put("interaccionesOriginales", dm.getInteracciones().size());
        dataset.put("columnas", DatasetManager.COLUMNAS.size());
        dataset.put("positivos", positivos);
        dataset.put("negativos", historial.size() - positivos);
        dataset.put("sinCalificar", sinCalificar);
        dataset.put("calificacionesWeb", calificacionesWeb.size());
        dataset.put("reentrenamientos", reentrenamientos);
        r.put("dataset", dataset);

        List<Map<String, Object>> atributos = new ArrayList<>();
        for (String a : ConstructorEjemplos.ATRIBUTOS) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("nombre", a);
            m.put("descripcion", ConstructorEjemplos.DESCRIPCIONES.get(a));
            m.put("valores", ConstructorEjemplos.DOMINIOS.get(a));
            atributos.add(m);
        }
        r.put("atributos", atributos);

        // Entropía, ganancia (ID3) y razón de ganancia (J48) en la raíz
        double hInicial = ArbolID3.calcularEntropia(ejemplos);
        Map<String, double[]> tabla = new ArbolID3(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS)
                .tablaGanancias(ejemplos);
        double promedio = tabla.values().stream().mapToDouble(g -> g[1]).average().orElse(0);
        List<Map<String, Object>> ganancias = new ArrayList<>();
        for (int k = 0; k < ConstructorEjemplos.ATRIBUTOS.size(); k++) {
            String a = ConstructorEjemplos.ATRIBUTOS.get(k);
            double info = ArbolID3.informacionDivision(ejemplos, k);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("atributo", a);
            m.put("entropiaDespues", tabla.get(a)[0]);
            m.put("ganancia", tabla.get(a)[1]);
            m.put("razon", info > 0 ? tabla.get(a)[1] / info : 0.0);
            m.put("sobrePromedio", tabla.get(a)[1] >= promedio);
            ganancias.add(m);
        }
        ganancias.sort(Comparator.comparingDouble((Map<String, Object> m) -> -(double) m.get("razon")));
        r.put("entropiaInicial", hInicial);
        r.put("gananciaPromedio", promedio);
        r.put("ganancias", ganancias);

        r.put("j48", infoJ48());
        r.put("id3", infoId3());
        r.put("generos", generos());
        return r;
    }

    private Map<String, Object> infoJ48() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("configuracion", j48.configuracion());
        m.put("podar", j48.isPodar());
        m.put("minNumObj", j48.getMinNumObj());
        m.put("confianza", (double) j48.getConfianza());
        m.put("nodos", j48.contarNodos());
        m.put("hojas", j48.contarHojas());
        m.put("profundidad", j48.profundidad());
        m.put("raiz", j48.raiz());
        m.put("exactitudEntrenamiento", j48.evaluarEnEntrenamiento().pctCorrect());
        m.put("texto", j48.imprimir());
        List<Map<String, Object>> lineas = new ArrayList<>();
        for (ArbolJ48.Linea l : j48.lineas()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("nivel", l.getNivel());
            x.put("atributo", l.getAtributo());
            x.put("valor", l.getValor());
            x.put("hoja", l.getHoja());
            x.put("detalle", l.getDetalle());
            lineas.add(x);
        }
        m.put("lineas", lineas);
        return m;
    }

    private Map<String, Object> infoId3() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nodos", id3.contarNodos());
        m.put("hojas", id3.contarHojas());
        m.put("profundidad", id3.profundidad());
        m.put("minEjemplos", PrediccionStreamFlix.MIN_EJEMPLOS);
        m.put("minGanancia", PrediccionStreamFlix.MIN_GANANCIA);
        m.put("arbol", nodoId3(id3.raiz()));
        return m;
    }

    private Map<String, Object> nodoId3(ArbolID3.NodoID3 n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("atributo", n.getAtributo());
        m.put("prediccion", n.getPrediccion());
        m.put("si", n.getCantSi());
        m.put("no", n.getCantNo());
        m.put("entropia", n.getEntropia());
        m.put("ganancia", n.getGanancia());
        m.put("probabilidadSi", n.getProbabilidadSi());
        List<Map<String, Object>> ramas = new ArrayList<>();
        if (!n.esHoja()) {
            for (Map.Entry<String, ArbolID3.NodoID3> e : n.getRamas().entrySet()) {
                Map<String, Object> rama = new LinkedHashMap<>();
                rama.put("valor", e.getKey());
                rama.put("nodo", nodoId3(e.getValue()));
                ramas.add(rama);
            }
        }
        m.put("ramas", ramas);
        return m;
    }

    public synchronized List<String> generos() {
        TreeSet<String> g = new TreeSet<>();
        dm.getPeliculas().forEach(p -> g.addAll(p.getGeneros()));
        return new ArrayList<>(g);
    }

    // ================================================================== catálogo

    public synchronized List<Map<String, Object>> usuarios() {
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Usuario u : dm.getUsuarios()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("nombreUsuario", u.getNombreUsuario());
            m.put("nombre", u.getNombre());
            m.put("edad", u.getEdad());
            m.put("generos", u.getGenerosPreferidos());
            m.put("vistas", u.getCuenta().consultarHistorial().size());
            lista.add(m);
        }
        lista.sort(Comparator.comparing(m -> (String) m.get("nombre")));
        return lista;
    }

    public synchronized List<Map<String, Object>> peliculas() {
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Pelicula p : dm.getPeliculas()) {
            lista.add(pelicula(p));
        }
        for (Pelicula p : peliculasWeb.values()) {
            lista.add(pelicula(p));
        }
        lista.sort(Comparator.comparing(m -> (String) m.get("titulo")));
        return lista;
    }

    private Map<String, Object> pelicula(Pelicula p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("titulo", p.getTitulo());
        m.put("generos", p.getGeneros());
        m.put("califEdad", p.getCalifEdad());
        m.put("duracion", p.getDuracionMin());
        m.put("anio", p.getAnio());
        m.put("sinopsis", p.getSinopsis());
        m.put("nueva", peliculasWeb.containsKey(p.getTitulo()));
        EstadisticaPelicula est = dm.getEstadistica(p.getTitulo());
        m.put("vistas", est == null ? 0 : est.getVistas());
        m.put("promedioVisto", est == null ? 0.0 : est.getPromedioVisto());
        m.put("promedioEstrellas", est == null ? 0.0 : est.getPromedioEstrellas());
        m.put("calificaciones", est == null ? 0 : est.getCalificaciones());
        m.put("puesto", est == null ? null : est.getPuesto());
        return m;
    }

    // ================================================================== usuarios y películas de la petición

    /**
     * Usuario del dataset (parámetro "usuario" = nombre_usuario) o un perfil nuevo
     * (parámetros "edad" y "generos" separados por coma). El perfil nuevo se guarda para
     * que sus calificaciones queden en su historial.
     */
    public synchronized Usuario resolverUsuario(Map<String, String> p) {
        String alias = p.getOrDefault("usuario", "").trim();
        if (!alias.isEmpty()) {
            Usuario u = dm.buscarUsuario(alias);
            if (u == null) {
                u = usuariosWeb.get(alias);
            }
            if (u == null) {
                throw new IllegalArgumentException("No existe el usuario '" + alias + "'");
            }
            return u;
        }
        int edad = entero(p, "edad", 5, 99);
        List<String> gustos = listaGeneros(p.get("generos"));
        if (gustos.isEmpty()) {
            throw new IllegalArgumentException("Elige al menos un género que le guste al usuario");
        }
        String clave = "perfil.web." + edad + "." + gustos.stream().sorted().collect(Collectors.joining("-"))
                .toLowerCase().replaceAll("[^a-z0-9.-]", "");
        return usuariosWeb.computeIfAbsent(clave, k -> new Usuario("Perfil nuevo (" + edad + " años)", k, edad, gustos,
                new Cuenta(k + "@streamflix.test", "0".repeat(64), "ACTIVA")));
    }

    /**
     * Película del catálogo (parámetro "titulo") o una película nueva inventada
     * (nuevoTitulo, nuevoGeneros, nuevoCalif, nuevoDuracion, nuevoAnio).
     */
    public synchronized Pelicula resolverPelicula(Map<String, String> p) {
        String titulo = p.getOrDefault("titulo", "").trim();
        if (!titulo.isEmpty()) {
            Pelicula peli = Optional.ofNullable(dm.buscarPelicula(titulo)).orElse(peliculasWeb.get(titulo));
            if (peli == null) {
                throw new IllegalArgumentException("La película '" + titulo + "' no está en el catálogo");
            }
            return peli;
        }
        String nuevo = p.getOrDefault("nuevoTitulo", "").trim();
        if (nuevo.isEmpty()) {
            throw new IllegalArgumentException("Elige una película del catálogo o escribe una nueva");
        }
        List<String> generos = listaGeneros(p.get("nuevoGeneros"));
        if (generos.isEmpty()) {
            throw new IllegalArgumentException("La película nueva necesita al menos un género");
        }
        int calif = entero(p, "nuevoCalif", 0, 18);
        if (!List.of(0, 7, 13, 16, 18).contains(calif)) {
            throw new IllegalArgumentException("La calificación de edad debe ser 0, 7, 13, 16 o 18");
        }
        int duracion = entero(p, "nuevoDuracion", 60, 240);
        int anio = entero(p, "nuevoAnio", 1950, 2030);
        String tituloFinal = nuevo + " (nueva)";
        Pelicula peli = new Pelicula(tituloFinal, generos, calif, duracion, anio, LocalDate.now(),
                "Película creada desde la página web.");
        peliculasWeb.put(tituloFinal, peli);
        return peli;
    }

    private List<String> listaGeneros(String texto) {
        List<String> disponibles = generos();
        List<String> elegidos = new ArrayList<>();
        if (texto == null) {
            return elegidos;
        }
        for (String parte : texto.split(",")) {
            String g = parte.trim();
            if (g.isEmpty()) {
                continue;
            }
            if (!disponibles.contains(g)) {
                throw new IllegalArgumentException("Género desconocido: " + g);
            }
            if (!elegidos.contains(g)) {
                elegidos.add(g);
            }
        }
        return elegidos;
    }

    private static int entero(Map<String, String> p, String nombre, int min, int max) {
        try {
            int n = Integer.parseInt(p.getOrDefault(nombre, "").trim());
            if (n < min || n > max) {
                throw new IllegalArgumentException(nombre + " debe estar entre " + min + " y " + max);
            }
            return n;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Falta un número válido en '" + nombre + "'");
        }
    }

    // ================================================================== recomendar

    /** Pasa por el J48 todas las películas aptas que el usuario no vio y las ordena por probabilidad. */
    public synchronized Map<String, Object> recomendar(Usuario u, int cuantas) {
        Usuario efectivo = conGustosEfectivos(u);
        Set<String> vistas = vistas(u);
        List<Map<String, Object>> opciones = new ArrayList<>();
        int noAptas = 0;
        List<Pelicula> todas = new ArrayList<>(dm.getPeliculas());
        todas.addAll(peliculasWeb.values());
        for (Pelicula p : todas) {
            if (vistas.contains(p.getTitulo())) {
                continue;
            }
            if (!u.puedeVer(p)) {
                noAptas++;
                continue;
            }
            String[] v = constructor.valores(efectivo, p);
            double prob = j48.probabilidadSi(v);
            Evaluacion ev = evaluarReglas(efectivo, p);
            Map<String, Object> m = pelicula(p);
            m.put("probabilidad", prob);
            m.put("prediccion", prob >= 0.5 ? "Sí" : "No");
            m.put("reglas", ev.getClasificacion());
            m.put("puntosReglas", ev.getTotal());
            m.put("coincidencia", v[0]);
            opciones.add(m);
        }
        opciones.sort(Comparator.comparingDouble((Map<String, Object> m) -> -(double) m.get("probabilidad"))
                .thenComparing(m -> (String) m.get("titulo")));
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("usuario", usuario(u));
        r.put("evaluadas", opciones.size());
        r.put("noAptas", noAptas);
        r.put("vistas", vistas.size());
        r.put("recomendadas", opciones.stream().filter(m -> (double) m.get("probabilidad") >= 0.5).count());
        r.put("lista", opciones.subList(0, Math.min(cuantas, opciones.size())));
        return r;
    }

    /**
     * Construye la vista del usuario con sus GustosEfectivos (géneros declarados + géneros
     * aprendidos de películas calificadas con 4 o 5 estrellas). Así, si un usuario empieza
     * a disfrutar un género nuevo, el J48 lo incorpora en coincidencia_genero al instante.
     */
    private Usuario conGustosEfectivos(Usuario u) {
        Set<String> efectivos = GustosEfectivos.de(u, historial, null);
        if (efectivos.size() == u.getGenerosPreferidos().size() && efectivos.containsAll(u.getGenerosPreferidos())) {
            return u;
        }
        return new Usuario(u.getNombre(), u.getNombreUsuario(), u.getEdad(), List.copyOf(efectivos), u.getCuenta());
    }

    private Map<String, Object> usuario(Usuario u) {
        Set<String> efectivos = GustosEfectivos.de(u, historial, null);
        List<String> aprendidos = efectivos.stream()
                .filter(g -> !u.getGenerosPreferidos().contains(g))
                .toList();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nombreUsuario", u.getNombreUsuario());
        m.put("nombre", u.getNombre());
        m.put("edad", u.getEdad());
        m.put("generos", u.getGenerosPreferidos());
        m.put("generosAprendidos", aprendidos);
        m.put("generosEfectivos", List.copyOf(efectivos));
        m.put("nuevo", usuariosWeb.containsKey(u.getNombreUsuario()));
        return m;
    }

    private static Set<String> vistas(Usuario u) {
        return u.getCuenta().consultarHistorial().stream().map(i -> i.getPelicula().getTitulo())
                .collect(Collectors.toSet());
    }

    private Evaluacion evaluarReglas(Usuario u, Pelicula p) {
        EstadisticaPelicula est = dm.getEstadistica(p.getTitulo());
        if (est == null) { // película nueva: nadie la vio todavía
            est = new EstadisticaPelicula(p, 0, 0, 0, 0, dm.getPeliculas().size() + 1);
        }
        return arbolReglas.evaluar(Caso.noVista(u, p, Set.copyOf(u.getGenerosPreferidos()), est));
    }

    // ================================================================== predecir

    /** Predicción completa de un par usuario-película: J48 (principal), ID3 y árbol de reglas. */
    public synchronized Map<String, Object> predecir(Usuario u, Pelicula p) {
        Usuario efectivo = conGustosEfectivos(u);
        String[] v = constructor.valores(efectivo, p);
        double prob = j48.probabilidadSi(v);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("usuario", usuario(u));
        r.put("pelicula", pelicula(p));
        r.put("apta", u.puedeVer(p));

        Map<String, Object> atributos = new LinkedHashMap<>();
        for (int k = 0; k < v.length; k++) {
            atributos.put(ConstructorEjemplos.ATRIBUTOS.get(k), v[k]);
        }
        r.put("atributos", atributos);

        Map<String, Object> rj48 = new LinkedHashMap<>();
        rj48.put("probabilidad", prob);
        rj48.put("prediccion", j48.predecir(v));
        rj48.put("camino", j48.camino(v));
        rj48.put("indices", j48.indicesDelCamino(v));
        r.put("j48", rj48);

        Map<String, Object> rid3 = new LinkedHashMap<>();
        rid3.put("probabilidad", id3.probabilidadSi(v));
        rid3.put("prediccion", id3.predecir(v));
        rid3.put("camino", id3.camino(v));
        r.put("id3", rid3);

        Evaluacion ev = evaluarReglas(efectivo, p);
        Map<String, Object> reglas = new LinkedHashMap<>();
        reglas.put("clasificacion", ev.getClasificacion());
        reglas.put("recomendada", ev.isRecomendada());
        reglas.put("descartada", ev.isDescartada());
        reglas.put("total", ev.getTotal());
        reglas.put("umbral", Evaluacion.UMBRAL);
        reglas.put("puntosVisualizacion", ev.getPuntosVisualizacion());
        reglas.put("puntosCalificacion", ev.getPuntosCalificacion());
        reglas.put("puntosPopularidad", ev.getPuntosPopularidad());
        List<Map<String, Object>> pasos = new ArrayList<>();
        for (Paso paso : ev.getPasos()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("etapa", paso.etapa());
            x.put("texto", paso.texto());
            x.put("respuesta", paso.respuesta());
            x.put("hoja", paso.hoja());
            pasos.add(x);
        }
        reglas.put("pasos", pasos);
        r.put("reglas", reglas);

        Optional<Interaccion> propia = u.getCuenta().consultarHistorial().stream()
                .filter(i -> i.getPelicula().getTitulo().equals(p.getTitulo())).findFirst();
        r.put("yaVista", propia.isPresent());
        propia.ifPresent(i -> {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("porcentaje", i.getPorcentajeVisto());
            x.put("estrellas", i.getEstrellas());
            x.put("leGusto", i.leGusto());
            r.put("interaccion", x);
        });
        return r;
    }

    // ================================================================== calificar (el árbol aprende)

    /** Guarda la calificación, reentrena el J48 con el registro nuevo y compara antes / después. */
    public synchronized Map<String, Object> calificar(Usuario u, Pelicula p, int porcentaje, Integer estrellas) {
        if (!List.of(25, 50, 75, 100).contains(porcentaje)) {
            throw new IllegalArgumentException("El porcentaje visto debe ser 25, 50, 75 o 100");
        }
        if (porcentaje < 100) {
            estrellas = null; // solo se califica con estrellas si la vio completa
        } else if (estrellas == null || estrellas < 1 || estrellas > 5) {
            throw new IllegalArgumentException("Si la viste completa, dale de 1 a 5 estrellas");
        }
        if (!u.puedeVer(p)) {
            throw new IllegalArgumentException("La película no es apta para la edad del usuario");
        }
        double antes = j48.probabilidadSi(constructor.valores(conGustosEfectivos(u), p));
        int nodosAntes = j48.contarNodos();
        boolean predijoSi = antes >= 0.5;

        Interaccion nueva = new Interaccion(u, p, porcentaje, estrellas, LocalDate.now());
        Optional<Interaccion> anterior = historial.stream()
                .filter(i -> i.getUsuario().getNombreUsuario().equals(u.getNombreUsuario())
                        && i.getPelicula().getTitulo().equals(p.getTitulo()))
                .findFirst();
        if (anterior.isPresent()) { // la clave es el par (usuario, película): se reemplaza
            historial.remove(anterior.get());
            u.reemplazar(anterior.get(), nueva);
        } else {
            u.registrar(nueva);
        }
        historial.add(nueva);
        int registrosAntes = historial.size() - (anterior.isPresent() ? 0 : 1);
        entrenar(); // REENTRENAR
        reentrenamientos++;
        validacion = null;
        double despues = j48.probabilidadSi(constructor.valores(conGustosEfectivos(u), p));

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("pelicula", p.getTitulo());
        r.put("porcentaje", porcentaje);
        r.put("estrellas", estrellas);
        r.put("leGusto", nueva.leGusto());
        r.put("predijoSi", predijoSi);
        r.put("acerto", predijoSi == nueva.leGusto());
        r.put("reemplazo", anterior.isPresent());
        r.put("probabilidadAntes", antes);
        r.put("probabilidadDespues", despues);
        r.put("registrosAntes", registrosAntes);
        r.put("registros", historial.size());
        r.put("nodosAntes", nodosAntes);
        r.put("nodos", j48.contarNodos());
        r.put("hojas", j48.contarHojas());
        calificacionesWeb.add(0, new LinkedHashMap<>(r));
        return r;
    }

    public synchronized List<Map<String, Object>> historialWeb() {
        return new ArrayList<>(calificacionesWeb);
    }

    /** Películas que ya vio el usuario activo, ordenadas de la más reciente a la más antigua. */
    public synchronized List<Map<String, Object>> miHistorial(Usuario u) {
        List<Interaccion> lista = new ArrayList<>(u.getCuenta().consultarHistorial());
        lista.sort(Comparator.comparing(Interaccion::getFecha).reversed()
                .thenComparing(i -> i.getPelicula().getTitulo()));
        List<Map<String, Object>> salida = new ArrayList<>();
        for (Interaccion i : lista) {
            Map<String, Object> m = pelicula(i.getPelicula());
            m.put("porcentajeVisto", i.getPorcentajeVisto());
            m.put("estrellas", i.getEstrellas());
            m.put("leGusto", i.leGusto());
            m.put("fecha", i.getFecha().toString());
            salida.add(m);
        }
        return salida;
    }

    // ================================================================== validación cruzada

    /** Validación cruzada estratificada de 5 pliegues, los mismos para todos los modelos (como la sección 5). */
    public synchronized Map<String, Object> validacion() {
        if (validacion == null) {
            List<Interaccion> datos = dm.getInteracciones();
            List<List<Interaccion>> pliegues = ValidacionCruzada.particionar(datos,
                    PrediccionStreamFlix.PLIEGUES, PrediccionStreamFlix.SEMILLA);
            List<ModeloPrediccion> modelos = List.of(
                    new ModeloMayoritario(),
                    new ModeloReglas(),
                    new ModeloID3("ID3 Java puro (sin poda)", 1, 0.0),
                    new ModeloID3("ID3 Java puro (con prepoda)", PrediccionStreamFlix.MIN_EJEMPLOS,
                            PrediccionStreamFlix.MIN_GANANCIA),
                    new ModeloWekaJ48("J48 principal (" + j48.configuracion() + ")", PrediccionStreamFlix.J48_PODAR,
                            PrediccionStreamFlix.J48_MIN_OBJ, PrediccionStreamFlix.J48_CONFIANZA),
                    new ModeloWekaJ48("J48 config. guía (-C 0.25 -M 1)", true, 1, 0.25f),
                    new ModeloWekaJ48("J48 poda intensa (-C 0.10 -M 2)", true, 2, 0.10f),
                    new ModeloWekaJ48("J48 sin poda (-U -M 2)", false, 2, 0.25f));
            List<Map<String, Object>> filas = new ArrayList<>();
            for (ModeloPrediccion m : modelos) {
                ValidacionCruzada.Resultado res = ValidacionCruzada.evaluar(m, dm.getPeliculas(), pliegues);
                MatrizConfusion mc = res.matriz();
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("modelo", res.modelo());
                f.put("principal", res.modelo().startsWith("J48 principal"));
                f.put("exactitud", mc.exactitud());
                f.put("desviacion", res.desviacion());
                f.put("precision", mc.precision());
                f.put("sensibilidad", mc.sensibilidad());
                f.put("f1", mc.f1());
                f.put("vp", mc.getVerdaderosPositivos());
                f.put("fp", mc.getFalsosPositivos());
                f.put("vn", mc.getVerdaderosNegativos());
                f.put("fn", mc.getFalsosNegativos());
                f.put("porPliegue", res.exactitudPorPliegue());
                filas.add(f);
            }
            validacion = filas;
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("pliegues", PrediccionStreamFlix.PLIEGUES);
        r.put("semilla", PrediccionStreamFlix.SEMILLA);
        r.put("registros", dm.getInteracciones().size());
        r.put("modelos", validacion);
        return r;
    }
}
