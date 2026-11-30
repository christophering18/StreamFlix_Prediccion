package com.streamflix.modelo;

import java.util.List;
import java.util.Objects;

/**
 * Un usuario de la plataforma. El dataset no tiene columnas de ID: el usuario se identifica
 * por su nombre de usuario (único) y se crea una sola instancia por nombre de usuario.
 */
public final class Usuario {

    private final String nombre;
    private final String nombreUsuario;
    private final int edad;
    private final List<String> generosPreferidos;
    private final Cuenta cuenta;

    public Usuario(String nombre, String nombreUsuario, int edad, List<String> generosPreferidos, Cuenta cuenta) {
        this.nombre = nombre;
        this.nombreUsuario = nombreUsuario;
        this.edad = edad;
        this.generosPreferidos = List.copyOf(generosPreferidos);
        this.cuenta = cuenta;
    }

    /** Aptitud por edad: edad del usuario >= calificación de edad de la película. */
    public boolean puedeVer(Pelicula pelicula) {
        return edad >= pelicula.getCalifEdad();
    }

    /** Agrega la interacción al historial de su cuenta (lo usa el DatasetManager al reconstruir). */
    public void registrar(Interaccion i) {
        if (i.getUsuario() != this) {
            throw new IllegalArgumentException("La interacción pertenece a otro usuario");
        }
        cuenta.agregarAlHistorial(i);
    }

    /** Reemplaza en su historial una interacción por otra de la misma película (la usa la web). */
    public void reemplazar(Interaccion anterior, Interaccion nueva) {
        if (nueva.getUsuario() != this || !anterior.getPelicula().equals(nueva.getPelicula())) {
            throw new IllegalArgumentException("Solo se puede reemplazar por una interacción propia de la misma película");
        }
        cuenta.reemplazarEnHistorial(anterior, nueva);
    }

    /** true si las dos instancias tienen exactamente los mismos datos (sirve para validar filas repetidas). */
    public boolean mismosDatos(Usuario o) {
        return nombre.equals(o.nombre) && nombreUsuario.equals(o.nombreUsuario)
                && edad == o.edad && generosPreferidos.equals(o.generosPreferidos)
                && cuenta.mismosDatos(o.cuenta);
    }

    public String getNombre() { return nombre; }
    public String getNombreUsuario() { return nombreUsuario; }
    public int getEdad() { return edad; }
    public List<String> getGenerosPreferidos() { return generosPreferidos; }
    public Cuenta getCuenta() { return cuenta; }

    @Override public boolean equals(Object o) { return o instanceof Usuario u && u.nombreUsuario.equals(nombreUsuario); }
    @Override public int hashCode() { return Objects.hash(nombreUsuario); }
    @Override public String toString() { return nombre + " (" + edad + " años)"; }
}
