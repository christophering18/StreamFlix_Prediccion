package com.streamflix.ia;

import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;
import com.streamflix.modelo.Usuario;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Convierte cada interacción del CSV en un Ejemplo para el ID3: 7 atributos categóricos + la clase le_gusto.
 *
 * Todos los atributos se pueden conocer ANTES de que el usuario vea la película. Por eso no se usan
 * su porcentaje visto ni sus estrellas (de ahí sale la etiqueta: usarlos sería hacer trampa).
 * Lo que depende de otros usuarios (popularidad, valoración, finalización) se calcula:
 *  - solo con las interacciones "base" (en validación cruzada: solo las de entrenamiento), y
 *  - sin la propia fila que se está convirtiendo (deja-uno-fuera).
 */
public final class ConstructorEjemplos {

    public static final String COINCIDENCIA = "coincidencia_genero";
    public static final String GRUPO_EDAD = "grupo_edad";
    public static final String POPULARIDAD = "popularidad";
    public static final String VALORACION = "valoracion_otros";
    public static final String FINALIZACION = "finalizacion_otros";
    public static final String DURACION = "duracion";
    public static final String ANTIGUEDAD = "antiguedad";

    public static final List<String> ATRIBUTOS = List.of(
            COINCIDENCIA, GRUPO_EDAD, POPULARIDAD, VALORACION, FINALIZACION, DURACION, ANTIGUEDAD);

    /** Valores posibles de cada atributo (en este orden se crean las ramas). */
    public static final Map<String, List<String>> DOMINIOS;

    static {
        Map<String, List<String>> d = new LinkedHashMap<>();
        d.put(COINCIDENCIA, List.of("Ninguna", "Una", "Varias"));
        d.put(GRUPO_EDAD, List.of("Menor", "Joven", "Adulto"));
        d.put(POPULARIDAD, List.of("Alta", "Media", "Baja"));
        d.put(VALORACION, List.of("Alta", "Media", "Baja", "SinDatos"));
        d.put(FINALIZACION, List.of("Alta", "Media", "Baja", "SinDatos"));
        d.put(DURACION, List.of("Corta", "Media", "Larga"));
        d.put(ANTIGUEDAD, List.of("Reciente", "Antigua"));
        DOMINIOS = Collections.unmodifiableMap(d);
    }

    /** Explicación de cada atributo (se imprime en la consola y se usa en el informe). */
    public static final Map<String, String> DESCRIPCIONES = Map.of(
            COINCIDENCIA, "géneros de la película que están en sus géneros preferidos: 0 Ninguna, 1 Una, 2+ Varias",
            GRUPO_EDAD, "edad del usuario: <18 Menor, 18-30 Joven, 31+ Adulto",
            POPULARIDAD, "puesto por vistas de otros usuarios: 1-10 Alta, 11-30 Media, 31+ Baja",
            VALORACION, "estrellas promedio de otros: >=3.5 Alta, >=2.5 Media, <2.5 Baja, sin calificaciones SinDatos",
            FINALIZACION, "% visto promedio de otros: >=75 Alta, >=50 Media, <50 Baja, nadie la vio SinDatos",
            DURACION, "duración: <100 min Corta, 100-130 Media, >130 Larga",
            ANTIGUEDAD, "año de estreno: 2016 o después Reciente, antes Antigua");

    private final List<Pelicula> peliculas;
    private final Map<String, int[]> acumulado = new HashMap<>(); // [vistas, sumaVisto, calificaciones, sumaEstrellas]
    private final Set<Interaccion> base = Collections.newSetFromMap(new IdentityHashMap<>());

    public ConstructorEjemplos(Collection<Pelicula> peliculas, Collection<Interaccion> interaccionesBase) {
        this.peliculas = List.copyOf(peliculas);
        for (Pelicula p : peliculas) {
            acumulado.put(p.getTitulo(), new int[4]);
        }
        for (Interaccion i : interaccionesBase) {
            int[] a = acumulado.computeIfAbsent(i.getPelicula().getTitulo(), t -> new int[4]); // película nueva
            a[0]++;
            a[1] += i.getPorcentajeVisto();
            if (i.isCalificada()) {
                a[2]++;
                a[3] += i.getEstrellas();
            }
            base.add(i);
        }
    }

    /** Ejemplo de entrenamiento/prueba a partir de una interacción (clase = le_gusto). */
    public Ejemplo ejemplo(Interaccion i) {
        String[] valores = valores(i.getUsuario(), i.getPelicula(), base.contains(i) ? i : null);
        return new Ejemplo(valores, i.leGusto() ? ArbolID3.SI : ArbolID3.NO);
    }

    /**
     * Atributos de una película que el usuario aún no vio (para recomendar).
     * Sirve también para DATOS NUEVOS: un usuario o una película que no están en el dataset
     * (una película de estreno no tiene vistas ni calificaciones: queda como SinDatos y popularidad Baja).
     */
    public String[] valores(Usuario u, Pelicula p) {
        return valores(u, p, null);
    }

    private String[] valores(Usuario u, Pelicula p, Interaccion excluir) {
        int[] guardado = acumulado.get(p.getTitulo());
        int[] a = guardado == null ? new int[4] : guardado.clone(); // película nueva: 0 vistas
        if (excluir != null) { // deja-uno-fuera: no contar la propia fila
            a[0]--;
            a[1] -= excluir.getPorcentajeVisto();
            if (excluir.isCalificada()) {
                a[2]--;
                a[3] -= excluir.getEstrellas();
            }
        }
        String[] v = new String[ATRIBUTOS.size()];
        v[0] = coincidencia(u, p);
        v[1] = grupoEdad(u.getEdad());
        v[2] = popularidad(puesto(p, a[0]));
        v[3] = a[2] == 0 ? "SinDatos" : nivelEstrellas((double) a[3] / a[2]);
        v[4] = a[0] == 0 ? "SinDatos" : nivelFinalizacion((double) a[1] / a[0]);
        v[5] = duracion(p.getDuracionMin());
        v[6] = p.getAnio() >= 2016 ? "Reciente" : "Antigua";
        return v;
    }

    /** Puesto de la película si tuviera "vistas" vistas (más vistas primero; empate: título en orden alfabético). */
    private int puesto(Pelicula p, int vistas) {
        int puesto = 1;
        for (Pelicula otra : peliculas) {
            if (otra.getTitulo().equals(p.getTitulo())) {
                continue;
            }
            int vOtra = acumulado.get(otra.getTitulo())[0];
            if (vOtra > vistas || (vOtra == vistas && otra.getTitulo().compareTo(p.getTitulo()) < 0)) {
                puesto++;
            }
        }
        return puesto;
    }

    static String coincidencia(Usuario u, Pelicula p) {
        long n = p.getGeneros().stream().filter(u.getGenerosPreferidos()::contains).count();
        return n == 0 ? "Ninguna" : n == 1 ? "Una" : "Varias";
    }

    static String grupoEdad(int edad) {
        return edad < 18 ? "Menor" : edad <= 30 ? "Joven" : "Adulto";
    }

    static String popularidad(int puesto) {
        return puesto <= 10 ? "Alta" : puesto <= 30 ? "Media" : "Baja";
    }

    static String nivelEstrellas(double promedio) {
        return promedio >= 3.5 ? "Alta" : promedio >= 2.5 ? "Media" : "Baja";
    }

    static String nivelFinalizacion(double promedio) {
        return promedio >= 75 ? "Alta" : promedio >= 50 ? "Media" : "Baja";
    }

    static String duracion(int minutos) {
        return minutos < 100 ? "Corta" : minutos <= 130 ? "Media" : "Larga";
    }
}
