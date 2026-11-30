package com.streamflix.modelo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Datos de acceso del usuario y su historial de interacciones. Pertenece a un solo Usuario. */
public final class Cuenta {

    private final String correo;
    private final String contrasenaHash;
    private final String estadoCuenta;
    private final List<Interaccion> historial = new ArrayList<>();

    public Cuenta(String correo, String contrasenaHash, String estadoCuenta) {
        this.correo = correo;
        this.contrasenaHash = contrasenaHash;
        this.estadoCuenta = estadoCuenta;
    }

    public List<Interaccion> consultarHistorial() {
        return Collections.unmodifiableList(historial);
    }

    void agregarAlHistorial(Interaccion i) {
        historial.add(i);
    }

    /** Cambia una interacción del historial por otra (por ejemplo, la terminó de ver y ahora la califica). */
    void reemplazarEnHistorial(Interaccion anterior, Interaccion nueva) {
        int k = historial.indexOf(anterior);
        if (k < 0) {
            throw new IllegalArgumentException("La interacción no está en el historial");
        }
        historial.set(k, nueva);
    }

    boolean mismosDatos(Cuenta o) {
        return correo.equals(o.correo) && contrasenaHash.equals(o.contrasenaHash)
                && estadoCuenta.equals(o.estadoCuenta);
    }

    public String getCorreo() { return correo; }
    public String getContrasenaHash() { return contrasenaHash; }
    public String getEstadoCuenta() { return estadoCuenta; }
}
