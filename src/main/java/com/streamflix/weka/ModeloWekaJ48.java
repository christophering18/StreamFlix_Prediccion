package com.streamflix.weka;

import com.streamflix.ia.ArbolID3;
import com.streamflix.ia.ConstructorEjemplos;
import com.streamflix.ia.Ejemplo;
import com.streamflix.ia.ModeloPrediccion;
import com.streamflix.modelo.Interaccion;
import com.streamflix.modelo.Pelicula;

import java.util.Collection;
import java.util.List;

/**
 * Adaptador para la validación cruzada: entrena un ArbolJ48 (Weka J48 = C4.5) con los ejemplos
 * que arma el ConstructorEjemplos. Usa los mismos atributos y los mismos pliegues que el ID3.
 */
public final class ModeloWekaJ48 implements ModeloPrediccion {

    private final String nombre;
    private final boolean podar;
    private final int minNumObj;
    private final float confianza;
    private ConstructorEjemplos constructor;
    private ArbolJ48 arbol;

    public ModeloWekaJ48(String nombre, boolean podar, int minNumObj, float confianza) {
        this.nombre = nombre;
        this.podar = podar;
        this.minNumObj = minNumObj;
        this.confianza = confianza;
    }

    /** @param podar true = J48 por defecto (con poda, -C 0.25 -M 2); false = sin poda */
    public ModeloWekaJ48(boolean podar) {
        this(podar ? "Weka J48 (con poda)" : "Weka J48 (sin poda)", podar,
                ArbolJ48.MIN_OBJ_DEFECTO, ArbolJ48.CONFIANZA_DEFECTO);
    }

    @Override
    public String getNombre() {
        return nombre;
    }

    @Override
    public void entrenar(Collection<Pelicula> peliculas, List<Interaccion> entrenamiento) {
        constructor = new ConstructorEjemplos(peliculas, entrenamiento);
        List<Ejemplo> ejemplos = entrenamiento.stream().map(constructor::ejemplo).toList();
        arbol = new ArbolJ48(ConstructorEjemplos.ATRIBUTOS, ConstructorEjemplos.DOMINIOS, podar, minNumObj, confianza);
        arbol.entrenar(ejemplos);
    }

    @Override
    public boolean predecirLeGusto(Interaccion caso) {
        return ArbolID3.SI.equals(arbol.predecir(constructor.ejemplo(caso).valores()));
    }

    public ArbolJ48 getArbol() { return arbol; }
    public ConstructorEjemplos getConstructor() { return constructor; }
}
