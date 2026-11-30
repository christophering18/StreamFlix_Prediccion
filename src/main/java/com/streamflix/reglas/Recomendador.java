package com.streamflix.reglas;

import com.streamflix.datos.DatasetManager;
import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;
import com.streamflix.modelo.Usuario;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Aplica el árbol de reglas a las películas que el usuario aún no vio. */
public final class Recomendador {

    private final DatasetManager dm;
    private final ArbolDecision arbol;

    public Recomendador(DatasetManager dm, ArbolDecision arbol) {
        this.dm = dm;
        this.arbol = arbol;
    }

    /** Evalúa todas las películas no vistas (recomendadas y no recomendadas). */
    public List<Evaluacion> evaluarNoVistas(Usuario usuario) {
        Set<String> vistas = usuario.getCuenta().consultarHistorial().stream()
                .map(i -> i.getPelicula().getTitulo()).collect(Collectors.toSet());
        Set<String> gustos = GustosEfectivos.de(usuario, usuario.getCuenta().consultarHistorial(), null);
        List<Evaluacion> resultado = new ArrayList<>();
        for (Pelicula p : dm.getPeliculas()) {
            if (!vistas.contains(p.getTitulo())) {
                resultado.add(arbol.evaluar(Caso.noVista(usuario, p, gustos, dm.getEstadistica(p.getTitulo()))));
            }
        }
        return resultado;
    }

    /** Solo las recomendadas, ordenadas con merge sort: más puntos primero; si empatan, mejor puesto. */
    public List<Evaluacion> peliculasRecomendadas(Usuario usuario) {
        List<Evaluacion> recomendadas = evaluarNoVistas(usuario).stream().filter(Evaluacion::isRecomendada).toList();
        return OrdenamientoMezcla.ordenar(recomendadas,
                Comparator.comparingInt((Evaluacion e) -> -e.getTotal())
                        .thenComparingInt(e -> e.getCaso().getPuesto()));
    }

    /** Evalúa una película ya vista con la interacción propia del usuario. */
    public Evaluacion evaluarVista(Interaccion propia) {
        Usuario u = propia.getUsuario();
        Set<String> gustos = GustosEfectivos.de(u, u.getCuenta().consultarHistorial(), propia);
        return arbol.evaluar(Caso.vista(u, propia.getPelicula(), gustos, propia,
                dm.getEstadistica(propia.getPelicula().getTitulo())));
    }
}
