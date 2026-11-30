package com.streamflix.app;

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
import com.streamflix.reglas.Paso;
import com.streamflix.reglas.Recomendador;
import com.streamflix.weka.ArbolJ48;
import com.streamflix.weka.ModeloWekaJ48;
import weka.classifiers.Evaluation;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * CÓDIGO DE PREDICCIÓN DE STREAMFLIX (ejecutar con Run / Run File en NetBeans).
 *
 * El modelo que predice es el árbol J48 de Weka (C4.5), como en la Guía Práctica de la Semana 16.
 * El ID3 en Java puro se mantiene solo para comparar los dos árboles.
 *
 *  1. Carga y valida el único dataset (streamflix.csv).
 *  2. Arma la tabla de ejemplos con 7 atributos y la clase le_gusto.
 *  3. Calcula la entropía inicial, la ganancia (ID3) y la razón de ganancia (J48) de cada atributo.
 *  4. Entrena el árbol J48 con Weka, lo muestra y lo compara con el árbol ID3.
 *  5. Mide los modelos con validación cruzada de 5 pliegues (mismos pliegues para todos):
 *     línea base, árbol de reglas del equipo, ID3 Java puro y varias configuraciones de J48.
 *  6. Predice para un usuario: probabilidad del J48 y decisión del árbol de reglas.
 *  7. Predice DATOS NUEVOS: un usuario y una película que no están en el dataset.
 *  8. Deja que la persona escriba sus propios datos nuevos por teclado y predice.
 */
public class PrediccionStreamFlix {

    public static final int PLIEGUES = 5;
    public static final long SEMILLA = 42;

    /**
     * Configuración del J48 principal (Bloque IV de la guía): con poda, factor de confianza 0.25 y
     * mínimo 2 ejemplos por hoja (los valores por defecto de Weka, -C 0.25 -M 2).
     * La guía usa setMinNumObj(1) porque solo tiene 10 registros; con 1 569 registros eso deja hojas de
     * un solo ejemplo. La sección 5 compara esa y otras configuraciones con validación cruzada.
     */
    public static final boolean J48_PODAR = true;
    public static final int J48_MIN_OBJ = ArbolJ48.MIN_OBJ_DEFECTO;
    public static final float J48_CONFIANZA = ArbolJ48.CONFIANZA_DEFECTO;

    /** Prepoda del ID3 de comparación: no dividir nodos con menos de 60 ejemplos ni con ganancia < 0.01 bits. */
    public static final int MIN_EJEMPLOS = 60;
    public static final double MIN_GANANCIA = 0.01;

    /** Weka carga una librería nativa de álgebra (netlib) y escribe avisos; aquí se silencian. */
    private static final Logger LOG_NETLIB = Logger.getLogger("com.github.fommil");

    // ##################################################################################
    // ##  (4) VER EL RESULTADO: presionar F6 (Run) y revisar la ventana Output        ##
    // ##  Sección 3: ganancias · Sección 4: árbol J48 vs ID3 · Sección 5: exactitud   ##
    // ##################################################################################
    public static void main(String[] args) throws Exception {
        LOG_NETLIB.setLevel(Level.OFF);
        DatasetManager dm = DatasetManager.getInstancia();
        List<Interaccion> todas = dm.getInteracciones();

        titulo("1. DATASET ÚNICO: streamflix.csv");
        long positivos = todas.stream().filter(Interaccion::leGusto).count();
        long sinCalificar = todas.stream().filter(i -> !i.isCalificada()).count();
        System.out.printf("Usuarios: %d | Películas: %d | Interacciones: %d | Columnas: %d (sin columnas de ID) | Versión: %d%n",
                dm.getUsuarios().size(), dm.getPeliculas().size(), todas.size(),
                DatasetManager.COLUMNAS.size(), dm.getVersion());
        System.out.println("Claves: usuario = nombre_usuario, película = titulo, interacción = par (nombre_usuario, titulo)");
        System.out.printf("le_gusto = 1 (4-5 estrellas): %d | le_gusto = 0: %d (de ellos %d sin calificar)%n",
                positivos, todas.size() - positivos, sinCalificar);

        titulo("2. TABLA DE EJEMPLOS (atributos conocidos antes de ver la película)");
        ConstructorEjemplos constructor = new ConstructorEjemplos(dm.getPeliculas(), todas);
        List<Ejemplo> ejemplos = todas.stream().map(constructor::ejemplo).toList();
        for (String a : ConstructorEjemplos.ATRIBUTOS) {
            System.out.printf("  %-20s %s%n", a, ConstructorEjemplos.DESCRIPCIONES.get(a));
        }
        System.out.println("  Clase: le_gusto (Sí / No)");
        System.out.println("  En Weka: 7 atributos nominales + la clase, como DatosCompra.obtenerDatasetWeka() de la guía.");
        System.out.println("\n  Primeras 5 filas:");
        System.out.printf("  %-4s %-9s %-7s %-6s %-9s %-9s %-6s %-9s %s%n", "Fila", "Coincid.", "Edad",
                "Popul.", "Valorac.", "Finaliz.", "Durac.", "Antig.", "¿Le gustó?");
        for (int k = 0; k < 5; k++) {
            String[] v = ejemplos.get(k).valores();
            System.out.printf("  %-4d %-9s %-7s %-6s %-9s %-9s %-6s %-9s %s%n", k + 1,
                    v[0], v[1], v[2], v[3], v[4], v[5], v[6], ejemplos.get(k).clase());
        }

        titulo("3. ENTROPÍA, GANANCIA (ID3) Y RAZÓN DE GANANCIA (J48) EN LA RAÍZ");
        double hInicial = ArbolID3.calcularEntropia(ejemplos);
        System.out.printf("Entropía inicial H(S) = %.4f bits  (Sí %d / No %d)%n", hInicial, positivos,
                todas.size() - positivos);
        System.out.println("ID3 elige el atributo con mayor ganancia. J48 (C4.5) elige el de mayor razón de ganancia");
        System.out.println("= ganancia / información de la división, entre los que tienen al menos la ganancia promedio.\n");
        Map<String, double[]> tabla = new ArbolID3(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS)
                .tablaGanancias(ejemplos);
        double gananciaPromedio = tabla.values().stream().mapToDouble(g -> g[1]).average().orElse(0);
        Map<String, Double> razon = new HashMap<>();
        for (int k = 0; k < ConstructorEjemplos.ATRIBUTOS.size(); k++) {
            String a = ConstructorEjemplos.ATRIBUTOS.get(k);
            double info = ArbolID3.informacionDivision(ejemplos, k);
            razon.put(a, info > 0 ? tabla.get(a)[1] / info : 0);
        }
        System.out.printf("  %-20s %12s %12s %16s%n", "Atributo", "H después", "Ganancia", "Razón ganancia");
        tabla.entrySet().stream()
                .sorted(Comparator.comparingDouble((Map.Entry<String, double[]> e) -> -razon.get(e.getKey())))
                .forEach(e -> System.out.printf("  %-20s %12.4f %12.4f %16.4f%s%n", e.getKey(), e.getValue()[0],
                        e.getValue()[1], razon.get(e.getKey()),
                        e.getValue()[1] >= gananciaPromedio ? "" : "  (ganancia bajo el promedio)"));
        System.out.printf("  Ganancia promedio: %.4f%n", gananciaPromedio);

        titulo("4. ÁRBOL J48 (Weka, C4.5) ENTRENADO CON TODOS LOS DATOS");
        // PASO 2 y 3 de la guía: crear y configurar J48 · PASO 4: buildClassifier
        ArbolJ48 j48 = nuevoJ48();
        j48.entrenar(ejemplos);
        System.out.printf("Configuración: setUnpruned(%s), setMinNumObj(%d), setConfidenceFactor(%.2f)  →  Weka %s%n",
                !J48_PODAR, J48_MIN_OBJ, J48_CONFIANZA, j48.configuracion());
        System.out.printf("J48: %d nodos, %d hojas, profundidad %d. Raíz: %s%n%n",
                j48.contarNodos(), j48.contarHojas(), j48.profundidad(), j48.raiz());
        System.out.println(j48.imprimir());
        // PASO 6 de la guía: exactitud sobre los mismos datos de entrenamiento
        Evaluation evaluacion = j48.evaluarEnEntrenamiento();
        System.out.printf("Exactitud sobre los datos de entrenamiento: %.2f %%%n", evaluacion.pctCorrect());
        System.out.println("(Solo mide el ajuste al entrenamiento; la exactitud esperada en datos nuevos está en la sección 5.)");

        System.out.println("\n--- Comparación: árbol ID3 en Java puro (entropía y ganancia de información) ---");
        ArbolID3 id3Puro = new ArbolID3(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS);
        id3Puro.entrenar(ejemplos);
        ArbolID3 id3 = new ArbolID3(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS,
                MIN_EJEMPLOS, MIN_GANANCIA);
        id3.entrenar(ejemplos);
        id3.simplificar();
        System.out.printf("ID3 sin poda: %d nodos, %d hojas, profundidad %d%n",
                id3Puro.contarNodos(), id3Puro.contarHojas(), id3Puro.profundidad());
        System.out.printf("ID3 con prepoda (mín. %d ejemplos, ganancia mín. %.2f): %d nodos, %d hojas, profundidad %d%n",
                MIN_EJEMPLOS, MIN_GANANCIA, id3.contarNodos(), id3.contarHojas(), id3.profundidad());
        System.out.print(id3.imprimir());
        String raizId3 = id3.raiz().getAtributo();
        System.out.printf("%n¿Mismo árbol? Raíz ID3: %s | Raíz J48: %s → %s%n", raizId3, j48.raiz(),
                j48.raiz().equals(raizId3) ? "empiezan con la misma pregunta"
                        : "empiezan con preguntas distintas (distinto criterio: ganancia vs razón de ganancia)");
        System.out.printf("Tamaño: ID3 %d nodos vs J48 %d nodos (J48 poda; ID3 solo tiene la prepoda que le pusimos).%n",
                id3.contarNodos(), j48.contarNodos());

        titulo("5. VALIDACIÓN CRUZADA ESTRATIFICADA (" + PLIEGUES + " pliegues, semilla " + SEMILLA + ")");
        List<List<Interaccion>> pliegues = ValidacionCruzada.particionar(todas, PLIEGUES, SEMILLA);
        System.out.println("Tamaño de los pliegues: " + pliegues.stream().map(p -> String.valueOf(p.size()))
                .collect(Collectors.joining(", ")) + "  (los mismos para todos los modelos)\n");
        ModeloPrediccion j48Principal = new ModeloWekaJ48("J48 principal (" + j48.configuracion() + ")",
                J48_PODAR, J48_MIN_OBJ, J48_CONFIANZA);
        List<ModeloPrediccion> modelos = List.of(
                new ModeloMayoritario(),
                new ModeloReglas(),
                new ModeloID3("ID3 Java puro (sin poda)", 1, 0.0),
                new ModeloID3("ID3 Java puro (con prepoda)", MIN_EJEMPLOS, MIN_GANANCIA),
                j48Principal,
                // Bloque V de la guía: cambiar los parámetros de J48 y comparar
                new ModeloWekaJ48("J48 config. guía (-C 0.25 -M 1)", true, 1, 0.25f),
                new ModeloWekaJ48("J48 poda intensa (-C 0.10 -M 2)", true, 2, 0.10f),
                new ModeloWekaJ48("J48 sin poda (-U -M 2)", false, 2, 0.25f));
        System.out.printf("  %-34s %10s %10s %12s %8s%n", "Modelo", "Exactitud", "Precisión", "Sensibilidad", "F1");
        ValidacionCruzada.Resultado resultadoJ48 = null;
        ValidacionCruzada.Resultado resultadoId3 = null;
        for (ModeloPrediccion m : modelos) {
            ValidacionCruzada.Resultado r = ValidacionCruzada.evaluar(m, dm.getPeliculas(), pliegues);
            if (m == j48Principal) {
                resultadoJ48 = r;
            } else if (m.getNombre().equals("ID3 Java puro (con prepoda)")) {
                resultadoId3 = r;
            }
            MatrizConfusion mc = r.matriz();
            System.out.printf("  %-34s %5.1f%% ±%3.1f %9.1f%% %11.1f%% %7.3f%n", r.modelo(), 100 * mc.exactitud(),
                    100 * r.desviacion(), 100 * mc.precision(), 100 * mc.sensibilidad(), mc.f1());
        }
        System.out.println("\nMatriz de confusión de \"" + resultadoJ48.modelo() + "\" (suma de los 5 exámenes):");
        System.out.println(resultadoJ48.matriz());
        System.out.printf("J48 principal %.1f %% vs ID3 con prepoda %.1f %% de exactitud en datos que no vieron.%n",
                100 * resultadoJ48.matriz().exactitud(), 100 * resultadoId3.matriz().exactitud());
        System.out.println("Un árbol más pequeño no es mejor por sí solo: lo que cuenta es el resultado en datos nuevos.");

        titulo("6. PREDICCIÓN PARA UN USUARIO (árbol J48)");
        Usuario usuario = dm.buscarUsuario("ana.quispe");
        Set<String> vistas = usuario.getCuenta().consultarHistorial().stream()
                .map(i -> i.getPelicula().getTitulo()).collect(Collectors.toSet());
        System.out.printf("%s | prefiere %s | vio %d películas%n%n", usuario, usuario.getGenerosPreferidos(), vistas.size());
        record Candidata(Pelicula p, double prob, String[] valores) { }
        List<Candidata> candidatas = new ArrayList<>();
        for (Pelicula p : dm.getPeliculas()) {
            if (!vistas.contains(p.getTitulo()) && usuario.puedeVer(p)) {
                String[] v = constructor.valores(usuario, p);
                candidatas.add(new Candidata(p, j48.probabilidadSi(v), v));
            }
        }
        candidatas.sort(Comparator.comparingDouble((Candidata c) -> -c.prob()).thenComparing(c -> c.p().getTitulo()));
        Recomendador recomendador = new Recomendador(dm, new ArbolDecision());
        Map<String, Evaluacion> reglas = recomendador.evaluarNoVistas(usuario).stream()
                .collect(Collectors.toMap(e -> e.getCaso().getPelicula().getTitulo(), e -> e));
        System.out.printf("  %-32s %-28s %9s %14s %s%n", "Película (no vista)", "Géneros", "J48 P(Sí)",
                "Predicción", "Reglas del equipo");
        for (Candidata c : candidatas.subList(0, Math.min(8, candidatas.size()))) {
            Evaluacion ev = reglas.get(c.p().getTitulo());
            String generos = String.join(", ", c.p().getGeneros());
            if (generos.length() > 28) {
                generos = generos.substring(0, 27) + "…";
            }
            System.out.printf("  %-32s %-28s %8.0f%% %14s %s (%d/10)%n", c.p().getTitulo(), generos, 100 * c.prob(),
                    c.prob() >= 0.5 ? "Le gustará" : "No le gustará", ev.getClasificacion(), ev.getTotal());
        }
        if (!candidatas.isEmpty()) {
            Candidata primera = candidatas.get(0);
            System.out.println("\nCamino en el J48 para \"" + primera.p().getTitulo() + "\": "
                    + camino(j48, primera.valores()));
            System.out.println("Camino en el ID3 (comparación)  : "
                    + String.join("  →  ", id3.camino(primera.valores())) + "  →  " + id3.predecir(primera.valores()));
            Evaluacion ev = reglas.get(primera.p().getTitulo());
            EstadisticaPelicula est = dm.getEstadistica(primera.p().getTitulo());
            System.out.printf("Camino en el árbol de reglas (otros usuarios: %.0f %% visto, %.2f estrellas, puesto %d):%n",
                    est.getPromedioVisto(), est.getPromedioEstrellas(), est.getPuesto());
            for (Paso paso : ev.getPasos()) {
                System.out.println("  " + paso);
            }
            System.out.println("  Total " + ev.getTotal() + "/10 → " + ev.getClasificacion());
        }

        titulo("7. PREDICCIÓN CON DATOS NUEVOS (no están en el dataset)");
        System.out.println("El árbol J48 ya entrenado recibe casos que nunca vio y predice si le gustará,");
        System.out.println("igual que arbolJ48.classifyInstance(nuevoCliente) en la Guía Práctica.\n");
        Usuario joven = new Usuario("Usuario Nuevo", "usuario.nuevo", 22, List.of("Acción", "Ciencia ficción"),
                new Cuenta("usuario.nuevo@streamflix.test", "0".repeat(64), "ACTIVA"));
        Usuario nino = new Usuario("Niña Nueva", "nina.nueva", 11, List.of("Animación", "Familiar"),
                new Cuenta("nina.nueva@streamflix.test", "0".repeat(64), "ACTIVA"));
        Pelicula estreno = new Pelicula("Código Cóndor (estreno)", List.of("Acción", "Suspenso"), 13, 118, 2026,
                LocalDate.of(2026, 11, 20), "Película nueva que todavía nadie ha visto.");
        System.out.printf("Usuario nuevo 1: %s, %d años, prefiere %s%n", joven.getNombre(), joven.getEdad(), joven.getGenerosPreferidos());
        System.out.printf("Usuario nuevo 2: %s, %d años, prefiere %s%n", nino.getNombre(), nino.getEdad(), nino.getGenerosPreferidos());
        System.out.printf("Película nueva : %s, %s, %d min, %d (0 vistas)%n", estreno.getTitulo(),
                estreno.getGeneros(), estreno.getDuracionMin(), estreno.getAnio());
        ArbolDecision arbolReglas = new ArbolDecision();
        predecirNuevo(dm, constructor, j48, arbolReglas, joven, dm.buscarPelicula("Galaxia rebelde"));
        predecirNuevo(dm, constructor, j48, arbolReglas, joven, dm.buscarPelicula("Raíces"));
        predecirNuevo(dm, constructor, j48, arbolReglas, joven, estreno);
        predecirNuevo(dm, constructor, j48, arbolReglas, nino, dm.buscarPelicula("Mascotas en apuros"));
        predecirNuevo(dm, constructor, j48, arbolReglas, nino, dm.buscarPelicula("La cripta"));

        titulo("8. PRUEBA TUS PROPIOS DATOS NUEVOS (escríbelos abajo en la ventana Output y presiona Enter)");
        // El árbol puede volver a aprender: cada calificación nueva se agrega al historial y se reentrena
        List<Interaccion> historial = new ArrayList<>(todas);
        ConstructorEjemplos[] ce = {constructor};
        ArbolJ48[] arbol = {j48};
        new EntradaDatosNuevos(dm).ejecutar(
                u -> recomendarTop(dm, ce[0], arbol[0], arbolReglas, u, 5),
                (u, p) -> predecirNuevo(dm, ce[0], arbol[0], arbolReglas, u, p),
                (u, p, porcentaje, estrellas) -> {
                    double antes = arbol[0].probabilidadSi(ce[0].valores(u, p));
                    boolean predijoSi = antes >= 0.5;
                    Interaccion nueva = new Interaccion(u, p, porcentaje, estrellas, LocalDate.now());
                    u.registrar(nueva);
                    historial.add(nueva);
                    // REENTRENAR: nueva tabla de ejemplos + nuevo árbol J48 con el registro agregado
                    ce[0] = new ConstructorEjemplos(dm.getPeliculas(), historial);
                    List<Ejemplo> nuevosEjemplos = historial.stream().map(ce[0]::ejemplo).toList();
                    ArbolJ48 reentrenado = nuevoJ48();
                    reentrenado.entrenar(nuevosEjemplos);
                    arbol[0] = reentrenado;
                    double despues = arbol[0].probabilidadSi(ce[0].valores(u, p));
                    System.out.printf("%n  ★ Calificación guardada: %s, vista %d %%, %s → le_gusto = %s%n",
                            p.getTitulo(), porcentaje,
                            estrellas == null ? "sin estrellas" : "★".repeat(estrellas) + " (" + estrellas + ")",
                            nueva.leGusto() ? "Sí" : "No");
                    System.out.printf("  La predicción había sido «%s»: %s%n", predijoSi ? "Sí" : "No",
                            predijoSi == nueva.leGusto() ? "✔ ACERTÓ" : "✘ FALLÓ (el árbol aprende de este error)");
                    System.out.printf("  Árbol J48 REENTRENADO con %d registros (antes %d): %d nodos, %d hojas.%n",
                            historial.size(), historial.size() - 1, arbol[0].contarNodos(), arbol[0].contarHojas());
                    System.out.printf("  Probabilidad de esa película: antes %.1f %% → ahora %.1f %%%n",
                            100 * antes, 100 * despues);
                });
    }

    /** J48 con la configuración principal del proyecto. */
    public static ArbolJ48 nuevoJ48() {
        return new ArbolJ48(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS,
                J48_PODAR, J48_MIN_OBJ, J48_CONFIANZA);
    }

    /** "pregunta = valor  →  ...  →  Sí/No" */
    private static String camino(ArbolJ48 j48, String[] valores) {
        List<String> pasos = j48.camino(valores);
        String prediccion = j48.predecir(valores);
        return pasos.isEmpty() ? prediccion : String.join("  →  ", pasos) + "  →  " + prediccion;
    }

    /**
     * Recomendación rápida: pasa por el árbol J48 TODAS las películas aptas para el usuario,
     * las ordena por probabilidad de que le gusten y muestra las mejores.
     */
    private static void recomendarTop(DatasetManager dm, ConstructorEjemplos constructor, ArbolJ48 j48,
                                      ArbolDecision reglas, Usuario u, int cuantas) {
        record Opcion(Pelicula p, double prob) { }
        List<Opcion> opciones = new ArrayList<>();
        for (Pelicula p : dm.getPeliculas()) {
            if (u.puedeVer(p)) {
                opciones.add(new Opcion(p, j48.probabilidadSi(constructor.valores(u, p))));
            }
        }
        opciones.sort(Comparator.comparingDouble((Opcion o) -> -o.prob()).thenComparing(o -> o.p().getTitulo()));
        System.out.printf("%n  TOP %d RECOMENDADAS PARA TI (%d años, te gusta %s)%n", cuantas, u.getEdad(),
                u.getGenerosPreferidos());
        System.out.printf("  Se evaluaron %d películas aptas para tu edad con el árbol J48.%n%n", opciones.size());
        System.out.printf("     %-32s %-30s %9s   %s%n", "Película", "Géneros", "P(te guste)", "Reglas del equipo");
        int n = 1;
        for (Opcion o : opciones.subList(0, Math.min(cuantas, opciones.size()))) {
            EstadisticaPelicula est = dm.getEstadistica(o.p().getTitulo());
            Evaluacion ev = reglas.evaluar(Caso.noVista(u, o.p(), Set.copyOf(u.getGenerosPreferidos()), est));
            String generos = String.join(", ", o.p().getGeneros());
            if (generos.length() > 30) {
                generos = generos.substring(0, 29) + "…";
            }
            System.out.printf("  %d. %-32s %-30s %8.0f%%  %s   %s%n", n++, o.p().getTitulo(), generos, 100 * o.prob(),
                    o.prob() >= 0.5 ? "✔ se recomienda" : "✘ poco probable", ev.getClasificacion());
        }
        if (!opciones.isEmpty() && opciones.get(0).prob() < 0.5) {
            System.out.println("  (Ninguna supera el 50 %: con esos gustos el árbol no encuentra una buena recomendación.)");
        }
    }

    /** Predice un caso nuevo con el J48 (y lo compara con el árbol de reglas), mostrando el camino. */
    private static void predecirNuevo(DatasetManager dm, ConstructorEjemplos constructor, ArbolJ48 j48,
                                      ArbolDecision reglas, Usuario u, Pelicula p) {
        String[] v = constructor.valores(u, p);
        double prob = j48.probabilidadSi(v);
        System.out.printf("%n  ▶ %s  +  «%s» (%s)%n", u.getNombre(), p.getTitulo(), String.join(", ", p.getGeneros()));
        StringBuilder atributos = new StringBuilder();
        for (int k = 0; k < v.length; k++) {
            atributos.append(k == 0 ? "" : ", ").append(ConstructorEjemplos.ATRIBUTOS.get(k)).append('=').append(v[k]);
        }
        System.out.println("    Atributos: " + atributos);
        System.out.println("    Camino J48: " + camino(j48, v));
        if (!u.puedeVer(p)) {
            System.out.printf("    Resultado: NO APTA para su edad (%d años, la película es +%d): no se le ofrece.%n",
                    u.getEdad(), p.getCalifEdad());
            return;
        }
        EstadisticaPelicula est = dm.getEstadistica(p.getTitulo());
        if (est == null) { // película de estreno: nadie la vio todavía
            est = new EstadisticaPelicula(p, 0, 0, 0, 0, dm.getPeliculas().size() + 1);
        }
        Evaluacion ev = reglas.evaluar(Caso.noVista(u, p, Set.copyOf(u.getGenerosPreferidos()), est));
        System.out.printf("    Resultado J48: %s (probabilidad %.0f %%)   |   Reglas del equipo: %s (%d/10)%n",
                prob >= 0.5 ? "LE GUSTARÁ → recomendar" : "NO le gustará", 100 * prob,
                ev.getClasificacion(), ev.getTotal());
    }

    private static void titulo(String texto) {
        System.out.println();
        System.out.println("=".repeat(100));
        System.out.println(texto);
        System.out.println("=".repeat(100));
    }
}
