package mx.edu.tesoem.g7s12.p_spinner;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Gestiona la caché persistente en disco (getCacheDir) para la lista Pokédex,
 * los extractos de WikiDex y las miniaturas PNG.
 */
public class WikiDexCache {

    private static final String ARCHIVO_POKEDEX = "pokedex_wikidex_cache.json";
    private static final long TTL_MS = 24L * 60 * 60 * 1000; // 24 horas de vigencia
    private final File directorioCache;

    public static class ResultadoCache {
        public final List<Pokemon> lista;
        public final long fechaGuardadoMs;
        public final boolean expirado;

        public ResultadoCache(List<Pokemon> lista, long fechaGuardadoMs, boolean expirado) {
            this.lista = lista;
            this.fechaGuardadoMs = fechaGuardadoMs;
            this.expirado = expirado;
        }

        public String getFechaFormateada() {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
            return sdf.format(new Date(fechaGuardadoMs));
        }
    }

    public WikiDexCache(Context context) {
        this.directorioCache = context.getCacheDir();
    }

    // ------------------------------------------------------------------ Lista Pokédex
    public void guardarPokedex(List<Pokemon> lista) {
        try {
            JSONObject raiz = new JSONObject();
            raiz.put("timestamp", System.currentTimeMillis());
            JSONArray arreglo = new JSONArray();
            for (Pokemon p : lista) {
                if (p.esMarcador()) continue;
                JSONObject obj = new JSONObject();
                obj.put("numero", p.getNumero());
                obj.put("nombre", p.getNombre());
                obj.put("tipos", new JSONArray(p.getTipos()));
                arreglo.put(obj);
            }
            raiz.put("pokemon", arreglo);
            escribirTexto(new File(directorioCache, ARCHIVO_POKEDEX), raiz.toString());
        } catch (Exception ignored) {
        }
    }

    public ResultadoCache leerPokedex() {
        File archivo = new File(directorioCache, ARCHIVO_POKEDEX);
        if (!archivo.exists()) return null;
        try {
            JSONObject raiz = new JSONObject(leerTexto(archivo));
            long timestamp = raiz.optLong("timestamp", 0);
            JSONArray arreglo = raiz.getJSONArray("pokemon");
            List<Pokemon> lista = new ArrayList<>(arreglo.length());
            for (int i = 0; i < arreglo.length(); i++) {
                JSONObject obj = arreglo.getJSONObject(i);
                JSONArray arrTipos = obj.getJSONArray("tipos");
                List<String> tipos = new ArrayList<>(arrTipos.length());
                for (int j = 0; j < arrTipos.length(); j++) {
                    tipos.add(arrTipos.getString(j));
                }
                lista.add(new Pokemon(obj.getInt("numero"), obj.getString("nombre"), tipos));
            }
            if (lista.isEmpty()) return null;
            boolean expirado = (System.currentTimeMillis() - timestamp) > TTL_MS;
            return new ResultadoCache(lista, timestamp, expirado);
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ Detalles e Imágenes
    public void guardarDetalle(String nombrePokemon, DetallePokemon detalle) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("titulo", detalle.getTitulo());
            obj.put("descripcion", detalle.getDescripcion());
            obj.put("urlImagen", detalle.getUrlImagen() != null ? detalle.getUrlImagen() : "");
            obj.put("urlPagina", detalle.getUrlPagina());
            File archivo = new File(directorioCache, "detalle_" + nombrePokemon.hashCode() + ".json");
            escribirTexto(archivo, obj.toString());
        } catch (Exception ignored) {
        }
    }

    public DetallePokemon leerDetalle(String nombrePokemon) {
        File archivo = new File(directorioCache, "detalle_" + nombrePokemon.hashCode() + ".json");
        if (!archivo.exists()) return null;
        try {
            JSONObject obj = new JSONObject(leerTexto(archivo));
            String urlImg = obj.optString("urlImagen", "");
            return new DetallePokemon(
                    obj.getString("titulo"),
                    obj.getString("descripcion"),
                    urlImg.isEmpty() ? null : urlImg,
                    obj.getString("urlPagina")
            );
        } catch (Exception e) {
            return null;
        }
    }

    public void guardarImagen(String url, Bitmap bitmap) {
        File archivo = new File(directorioCache, "img_" + url.hashCode() + ".png");
        try (FileOutputStream fos = new FileOutputStream(archivo)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
        } catch (Exception ignored) {
        }
    }

    public Bitmap leerImagen(String url) {
        File archivo = new File(directorioCache, "img_" + url.hashCode() + ".png");
        if (!archivo.exists()) return null;
        return BitmapFactory.decodeFile(archivo.getAbsolutePath());
    }

    // ------------------------------------------------------------------ Utilidades E/S
    private void escribirTexto(File archivo, String contenido) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(archivo)) {
            fos.write(contenido.getBytes(StandardCharsets.UTF_8));
        }
    }

    private String leerTexto(File archivo) throws Exception {
        try (FileInputStream fis = new FileInputStream(archivo)) {
            byte[] datos = new byte[(int) archivo.length()];
            int leidos = fis.read(datos);
            return new String(datos, 0, Math.max(0, leidos), StandardCharsets.UTF_8);
        }
    }
}