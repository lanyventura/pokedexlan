package mx.edu.tesoem.g7s12.p_spinner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Modelo de un Pokémon de la Pokédex Nacional con soporte de generación.
 */
public class Pokemon {

    private final int numero;
    private final String nombre;
    private final List<String> tipos;

    public Pokemon(int numero, String nombre, List<String> tipos) {
        this.numero = numero;
        this.nombre = nombre;
        this.tipos = Collections.unmodifiableList(new ArrayList<>(tipos));
    }

    public static Pokemon marcador(String texto) {
        return new Pokemon(0, texto, Collections.emptyList());
    }

    public boolean esMarcador() {
        return numero == 0;
    }

    public int getNumero() {
        return numero;
    }

    public String getNombre() {
        return nombre;
    }

    public List<String> getTipos() {
        return tipos;
    }

    /** Devuelve el número de generación (1 a 9) según la Pokédex Nacional. */
    public int getGeneracion() {
        if (numero <= 0) return 0;
        if (numero <= 151) return 1;   // Kanto
        if (numero <= 251) return 2;   // Johto
        if (numero <= 386) return 3;   // Hoenn
        if (numero <= 493) return 4;   // Sinnoh
        if (numero <= 649) return 5;   // Teselia
        if (numero <= 721) return 6;   // Kalos (donde debuta Sylveon #0700)
        if (numero <= 809) return 7;   // Alola
        if (numero <= 905) return 8;   // Galar / Hisui
        return 9;                        // Paldea
    }

    public String getNumeroFormateado() {
        return String.format(Locale.ROOT, "#%04d", numero);
    }

    @Override
    public String toString() {
        return nombre;
    }
}