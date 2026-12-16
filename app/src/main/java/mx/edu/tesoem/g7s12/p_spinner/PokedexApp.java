package mx.edu.tesoem.g7s12.p_spinner;

import android.app.Application;
import android.content.SharedPreferences;

import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.DynamicColorsOptions;

/**
 * Clase Application: permite alternar entre la paleta personalizada Sylveon
 * (rosa pastel y blanco) y Material You (colores dinámicos del sistema).
 */
public class PokedexApp extends Application {

    public static final String PREFS_TEMA = "prefs_tema_pokedex";
    public static final String KEY_MATERIAL_YOU = "usar_material_you";

    @Override
    public void onCreate() {
        super.onCreate();
        DynamicColorsOptions opciones = new DynamicColorsOptions.Builder()
                .setPrecondition((activity, theme) -> {
                    SharedPreferences prefs = activity.getSharedPreferences(PREFS_TEMA, MODE_PRIVATE);
                    return prefs.getBoolean(KEY_MATERIAL_YOU, false);
                })
                .build();
        DynamicColors.applyToActivitiesIfAvailable(this, opciones);
    }
}