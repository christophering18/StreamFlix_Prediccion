package com.streamflix.app;

import com.streamflix.datos.DatasetManager;
import com.streamflix.modelo.Cuenta;
import com.streamflix.modelo.Pelicula;
import com.streamflix.modelo.Usuario;

import java.nio.charset.Charset;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Permite que la persona que ejecuta el programa escriba SUS PROPIOS DATOS NUEVOS
 * (un usuario y una película) y vea la predicción del árbol J48 (Weka).
 *
 * En NetBeans se escribe en la ventana Output (abajo) y se presiona Enter.
 * Las tildes son opcionales: "accion" vale igual que "Acción".
 */
final class EntradaDatosNuevos {

    private final DatasetManager dm;
    private final Scanner teclado;
    private final List<String> generosDisponibles;

    EntradaDatosNuevos(DatasetManager dm) {
        this.dm = dm;
        String cs = System.getProperty("stdin.encoding");
        Charset charset = cs != null && Charset.isSupported(cs) ? Charset.forName(cs) : Charset.defaultCharset();
        this.teclado = new Scanner(System.in, charset);
        TreeSet<String> generos = new TreeSet<>();
        dm.getPeliculas().forEach(p -> generos.addAll(p.getGeneros()));
        this.generosDisponibles = new ArrayList<>(generos);
    }

    /**
     * Pide un usuario nuevo (edad y géneros), muestra al instante su Top 5 de recomendaciones y
     * luego deja probar películas puntuales. Se repite con otro usuario hasta responder "n".
     * @param recomendar recibe el usuario escrito y muestra sus películas recomendadas
     * @param predecir   recibe el usuario y una película escrita y muestra la predicción
     */
    /** Recibe la calificación que la persona da a una película (como la clase Interaccion). */
    interface Calificador {
        void calificar(Usuario u, Pelicula p, int porcentajeVisto, Integer estrellas);
    }

    void ejecutar(Consumer<Usuario> recomendar, BiConsumer<Usuario, Pelicula> predecir, Calificador calificador) {
        if (!preguntarSiNo("¿Quieres probar tus propios datos nuevos? (s/n): ")) {
            System.out.println("Fin del programa.");
            return;
        }
        int numero = 1;
        do {
            System.out.println("\n--- Usuario nuevo " + numero + " ---");
            Usuario u = pedirUsuario(numero);
            if (u == null) {
                return;
            }
            recomendar.accept(u); // recomendación rápida: Top 5 apenas se conocen sus gustos
            while (preguntarSiNo("\n¿Quieres probar una película en particular? (s/n): ")) {
                Pelicula p = pedirPelicula();
                if (p == null) {
                    return;
                }
                predecir.accept(u, p);
                pedirCalificacion(u, p, calificador);
            }
            numero++;
        } while (preguntarSiNo("\n¿Probar con otro usuario? (s/n): "));
        System.out.println("Fin del programa.");
    }

    // ------------------------------------------------------------------ calificación (aprende de lo nuevo)

    /** Pregunta cuánto vio la película y sus estrellas; con eso el árbol vuelve a aprender. */
    private void pedirCalificacion(Usuario u, Pelicula p, Calificador calificador) {
        if (!u.puedeVer(p) || !preguntarSiNo("\n¿La viste y quieres calificarla? (s/n): ")) {
            return;
        }
        Integer porcentaje = pedirOpcion("¿Cuánto la viste? (25, 50, 75 o 100): ", List.of(25, 50, 75, 100));
        if (porcentaje == null) {
            return;
        }
        Integer estrellas = null;
        if (porcentaje == 100) {
            estrellas = pedirEntero("¿Cuántas estrellas le das? (1 a 5): ", 1, 5);
            if (estrellas == null) {
                return;
            }
        } else {
            System.out.println("  (Solo se califica con estrellas si la viste completa.)");
        }
        calificador.calificar(u, p, porcentaje, estrellas);
    }

    // ------------------------------------------------------------------ usuario

    private Usuario pedirUsuario(int numero) {
        Integer edad = pedirEntero("Edad del usuario (5 a 99): ", 5, 99);
        if (edad == null) {
            return null;
        }
        System.out.println("Géneros disponibles: " + String.join(", ", generosDisponibles));
        List<String> gustos = pedirGeneros("Géneros que le gustan (separados por coma): ");
        if (gustos == null) {
            return null;
        }
        String alias = "usuario.teclado" + numero;
        return new Usuario("Tu usuario " + numero, alias, edad, gustos,
                new Cuenta(alias + "@streamflix.test", "0".repeat(64), "ACTIVA"));
    }

    // ------------------------------------------------------------------ película

    private Pelicula pedirPelicula() {
        while (true) {
            String texto = leer("Película: escribe un título del catálogo o la palabra NUEVA para inventar una: ");
            if (texto == null) {
                return null;
            }
            if (normalizar(texto).equals("nueva")) {
                return pedirPeliculaNueva();
            }
            List<Pelicula> parecidas = new ArrayList<>();
            for (Pelicula p : dm.getPeliculas()) {
                if (normalizar(p.getTitulo()).equals(normalizar(texto))) {
                    return p;
                }
                if (normalizar(p.getTitulo()).contains(normalizar(texto))) {
                    parecidas.add(p);
                }
            }
            if (parecidas.size() == 1) {
                System.out.println("  → se usará «" + parecidas.get(0).getTitulo() + "»");
                return parecidas.get(0);
            }
            if (parecidas.isEmpty()) {
                System.out.println("  No está en el catálogo. Ejemplos: Galaxia rebelde, Raíces, Mascotas en apuros, La cripta"
                        + " (o escribe NUEVA).");
            } else {
                System.out.println("  Hay varias, escribe el título completo:");
                parecidas.stream().limit(8).forEach(p -> System.out.println("    - " + p.getTitulo()));
            }
        }
    }

    private Pelicula pedirPeliculaNueva() {
        String titulo = leer("Título de la película nueva: ");
        if (titulo == null) {
            return null;
        }
        if (titulo.isBlank()) {
            titulo = "Película nueva";
        }
        System.out.println("Géneros disponibles: " + String.join(", ", generosDisponibles));
        List<String> generos = pedirGeneros("Géneros de la película (separados por coma): ");
        if (generos == null) {
            return null;
        }
        Integer calif = pedirOpcion("Calificación de edad (0, 7, 13, 16 o 18): ", List.of(0, 7, 13, 16, 18));
        if (calif == null) {
            return null;
        }
        Integer duracion = pedirEntero("Duración en minutos (60 a 240): ", 60, 240);
        if (duracion == null) {
            return null;
        }
        Integer anio = pedirEntero("Año de estreno (1950 a 2030): ", 1950, 2030);
        if (anio == null) {
            return null;
        }
        return new Pelicula(titulo.trim() + " (nueva)", generos, calif, duracion, anio, LocalDate.now(),
                "Película escrita por el usuario al ejecutar el programa.");
    }

    // ------------------------------------------------------------------ lectura con validación

    /** Lee una línea; devuelve null si no hay entrada (por ejemplo, si se ejecuta sin teclado). */
    private String leer(String pregunta) {
        System.out.print(pregunta);
        System.out.flush();
        if (!teclado.hasNextLine()) {
            System.out.println("\n(No hay entrada por teclado: se omite esta parte.)");
            return null;
        }
        return teclado.nextLine().trim();
    }

    private boolean preguntarSiNo(String pregunta) {
        while (true) {
            String r = leer(pregunta);
            if (r == null) {
                return false;
            }
            String n = normalizar(r);
            if (n.equals("s") || n.equals("si")) {
                return true;
            }
            if (n.equals("n") || n.equals("no")) {
                return false;
            }
            System.out.println("  Responde s o n.");
        }
    }

    private Integer pedirEntero(String pregunta, int min, int max) {
        while (true) {
            String r = leer(pregunta);
            if (r == null) {
                return null;
            }
            try {
                int n = Integer.parseInt(r);
                if (n >= min && n <= max) {
                    return n;
                }
            } catch (NumberFormatException e) {
                // se vuelve a preguntar
            }
            System.out.println("  Escribe un número entre " + min + " y " + max + ".");
        }
    }

    private Integer pedirOpcion(String pregunta, List<Integer> opciones) {
        while (true) {
            Integer n = pedirEntero(pregunta, 0, 100);
            if (n == null || opciones.contains(n)) {
                return n;
            }
            System.out.println("  Debe ser uno de: " + opciones);
        }
    }

    /** Pide una lista de géneros y la valida contra los géneros del catálogo (sin importar tildes). */
    private List<String> pedirGeneros(String pregunta) {
        while (true) {
            String r = leer(pregunta);
            if (r == null) {
                return null;
            }
            List<String> elegidos = new ArrayList<>();
            List<String> desconocidos = new ArrayList<>();
            for (String parte : r.split(",")) {
                if (parte.isBlank()) {
                    continue;
                }
                String g = buscarGenero(parte);
                if (g == null) {
                    desconocidos.add(parte.trim());
                } else if (!elegidos.contains(g)) {
                    elegidos.add(g);
                }
            }
            if (!elegidos.isEmpty() && desconocidos.isEmpty()) {
                System.out.println("  → " + elegidos);
                return elegidos;
            }
            System.out.println(desconocidos.isEmpty() ? "  Escribe al menos un género."
                    : "  No reconozco: " + desconocidos + ". Usa los de la lista.");
        }
    }

    private String buscarGenero(String texto) {
        for (String g : generosDisponibles) {
            if (normalizar(g).equals(normalizar(texto))) {
                return g;
            }
        }
        return null;
    }

    /** Minúsculas y sin tildes, para comparar lo que se escribe con el catálogo. */
    static String normalizar(String texto) {
        return Normalizer.normalize(texto.trim().toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
