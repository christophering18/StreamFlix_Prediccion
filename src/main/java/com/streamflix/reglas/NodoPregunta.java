package com.streamflix.reglas;

import java.util.Objects;
import java.util.function.Predicate;

/** Nodo interno: hace una pregunta de Sí/No sobre el caso y continúa por la rama que corresponda. */
public final class NodoPregunta extends Nodo {

    private final Predicate<Caso> condicion;
    private final Nodo si;
    private final Nodo no;

    public NodoPregunta(String texto, Predicate<Caso> condicion, Nodo si, Nodo no) {
        super(texto);
        this.condicion = Objects.requireNonNull(condicion);
        this.si = Objects.requireNonNull(si);
        this.no = Objects.requireNonNull(no);
    }

    public boolean responder(Caso caso) {
        return condicion.test(caso);
    }

    public Nodo getSi() { return si; }
    public Nodo getNo() { return no; }

    @Override public boolean esHoja() { return false; }
    @Override public int contarNodos() { return 1 + si.contarNodos() + no.contarNodos(); }
    @Override public int contarPreguntas() { return 1 + si.contarPreguntas() + no.contarPreguntas(); }
}
