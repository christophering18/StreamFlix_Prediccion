package com.streamflix.ia;

import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;

import java.util.Collection;
import java.util.List;

/** Adaptador: entrena nuestro ArbolID3 con los ejemplos que arma el ConstructorEjemplos. */
public final class ModeloID3 implements ModeloPrediccion {

    private final String nombre;
    private final int minEjemplos;
    private final double minGanancia;
    private ConstructorEjemplos constructor;
    private ArbolID3 arbol;

    public ModeloID3(String nombre, int minEjemplos, double minGanancia) {
        this.nombre = nombre;
        this.minEjemplos = minEjemplos;
        this.minGanancia = minGanancia;
    }

    @Override
    public String getNombre() {
        return nombre;
    }

    @Override
    public void entrenar(Collection<Pelicula> peliculas, List<Interaccion> entrenamiento) {
        constructor = new ConstructorEjemplos(peliculas, entrenamiento);
        List<Ejemplo> ejemplos = entrenamiento.stream().map(constructor::ejemplo).toList();
        arbol = new ArbolID3(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS, minEjemplos, minGanancia);
        arbol.entrenar(ejemplos);
        if (minEjemplos > 1) {
            arbol.simplificar(); // no cambia las predicciones, solo junta ramas iguales
        }
    }

    @Override
    public boolean predecirLeGusto(Interaccion caso) {
        return ArbolID3.SI.equals(arbol.predecir(constructor.ejemplo(caso).valores()));
    }

    public ArbolID3 getArbol() { return arbol; }
    public ConstructorEjemplos getConstructor() { return constructor; }
}
