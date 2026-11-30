package com.streamflix.reglas;

import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Usuario;

import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;

/**
 * Gustos efectivos = géneros preferidos declarados + géneros aprendidos del historial
 * (los de las películas que le gustaron: 4 o 5 estrellas).
 */
public final class GustosEfectivos {

    private GustosEfectivos() { }

    /**
     * @param interacciones interacciones disponibles (todas, o solo las de entrenamiento)
     * @param excluir       interacción que NO se debe usar (la que se está evaluando); puede ser null
     */
    public static Set<String> de(Usuario usuario, Collection<Interaccion> interacciones, Interaccion excluir) {
        Set<String> gustos = new TreeSet<>(usuario.getGenerosPreferidos());
        for (Interaccion i : interacciones) {
            if (i != excluir && i.getUsuario().equals(usuario) && i.leGusto()) {
                gustos.addAll(i.getPelicula().getGeneros());
            }
        }
        return gustos;
    }
}
