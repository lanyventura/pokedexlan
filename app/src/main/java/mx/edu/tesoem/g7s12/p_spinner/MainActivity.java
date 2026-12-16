package mx.edu.tesoem.g7s12.p_spinner;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Pantalla principal de la Pokédex Mejorada (Tema Sylveon + Material You).
 *
 * Mejoras implementadas:
 * 1. Interfaz temática Sylveon (rosa pastel y blanco) con alternancia a Material You
 *    y Chips coloreados según el tipo elemental del Pokémon.
 * 2. Filtrado multinivel (Generación + Tipo Elemental) que llena dinámicamente
 *    el Spinner principal y actualiza el buscador.
 * 3. Caché persistente en disco (WikiDexCache) con TTL y soporte sin conexión.
 */
public class MainActivity extends AppCompatActivity
        implements AdapterView.OnItemSelectedListener {

    private static final String TAG = "PokedexSylveon";

    private static final String[] GENERACIONES = {
            "Todas las generaciones (1.ª - 9.ª)",
            "1.ª Generación · Kanto (#0001 - #0151)",
            "2.ª Generación · Johto (#0152 - #0251)",
            "3.ª Generación · Hoenn (#0252 - #0386)",
            "4.ª Generación · Sinnoh (#0387 - #0493)",
            "5.ª Generación · Teselia (#0494 - #0649)",
            "6.ª Generación · Kalos (#0650 - #0721)",
            "7.ª Generación · Alola (#0722 - #0809)",
            "8.ª Generación · Galar (#0810 - #0905)",
            "9.ª Generación · Paldea (#0906 - #1025)"
    };

    private static final String[] TIPOS_POKEMON = {
            "Todos", "Hada", "Normal", "Fuego", "Agua", "Planta", "Eléctrico",
            "Hielo", "Lucha", "Veneno", "Tierra", "Volador", "Psíquico",
            "Bicho", "Roca", "Fantasma", "Dragón", "Siniestro", "Acero"
    };

    // Vistas
    private View raiz;
    private MaterialToolbar barraSuperior;
    private TextInputLayout campoBusqueda;
    private TextInputEditText textoBusqueda;
    private Button botonBuscar;
    private Spinner spinnerGeneracion;
    private ChipGroup cgTiposFiltro;
    private Spinner spinnerPokemon;
    private Button botonVerFicha;
    private LinearProgressIndicator indicadorCarga;
    private TextView textoEstado;
    private Button botonReintentar;

    // Datos maestros y filtrados
    private final List<Pokemon> pokedexCompleta = new ArrayList<>();
    private final List<Pokemon> pokedexFiltrada = new ArrayList<>();
    private PokemonSpinnerAdapter adaptador;

    private WikiDexCliente wikidex;
    private WikiDexCache cache;

    // Estado de filtros activos
    private int generacionSeleccionada = 0; // 0 = Todas
    private String tipoSeleccionado = "Todos";

    // Ficha flotante
    private PopupWindow fichaFlotante;
    private int solicitudActual = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        wikidex = new WikiDexCliente();
        cache = new WikiDexCache(this);
        enlazarVistas();

        int separacionLista =
                getResources().getDimensionPixelSize(R.dimen.separacion_lista_spinner);
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, insets) -> {
            int tipos = WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime();
            Insets barras = insets.getInsets(tipos);
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom);

            int barraNavegacion =
                    insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            spinnerPokemon.setDropDownVerticalOffset(separacionLista + barraNavegacion);
            spinnerGeneracion.setDropDownVerticalOffset(separacionLista);
            return insets;
        });

        configurarBarraSuperior();
        configurarBuscador();
        configurarFiltros();
        configurarSpinner();
        configurarCarga();
        cargarPokedex(false);
    }

    @Override
    protected void onDestroy() {
        cerrarFicha();
        wikidex.cerrar();
        super.onDestroy();
    }

    private void enlazarVistas() {
        raiz = findViewById(R.id.main);
        barraSuperior = findViewById(R.id.barraSuperior);
        campoBusqueda = findViewById(R.id.campoBusqueda);
        textoBusqueda = findViewById(R.id.textoBusqueda);
        botonBuscar = findViewById(R.id.botonBuscar);
        spinnerGeneracion = findViewById(R.id.spinnerGeneracion);
        cgTiposFiltro = findViewById(R.id.cgTiposFiltro);
        spinnerPokemon = findViewById(R.id.spinnerPokemon);
        botonVerFicha = findViewById(R.id.botonVerFicha);
        indicadorCarga = findViewById(R.id.indicadorCarga);
        textoEstado = findViewById(R.id.textoEstado);
        botonReintentar = findViewById(R.id.botonReintentar);
    }

    // ------------------------------------------------------------------ 1. Barra superior
    private void configurarBarraSuperior() {
        barraSuperior.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.accion_recargar) {
                cargarPokedex(true); // Fuerza descarga fresca desde WikiDex
                return true;
            } else if (id == R.id.accion_material_you) {
                alternarTemaMaterialYou();
                return true;
            }
            return false;
        });
    }

    private void alternarTemaMaterialYou() {
        SharedPreferences prefs = getSharedPreferences(PokedexApp.PREFS_TEMA, MODE_PRIVATE);
        boolean actual = prefs.getBoolean(PokedexApp.KEY_MATERIAL_YOU, false);
        prefs.edit().putBoolean(PokedexApp.KEY_MATERIAL_YOU, !actual).apply();
        recreate(); // Reinicia la Activity para aplicar el nuevo esquema de color
    }

    // ------------------------------------------------------------------ 2. Buscador
    private void configurarBuscador() {
        botonBuscar.setOnClickListener(v -> buscarPokemon());

        textoBusqueda.setOnEditorActionListener((v, accion, evento) -> {
            if (accion == EditorInfo.IME_ACTION_SEARCH) {
                buscarPokemon();
                return true;
            }
            return false;
        });

        textoBusqueda.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int i, int c, int d) {}

            @Override
            public void onTextChanged(CharSequence s, int i, int a, int c) {
                campoBusqueda.setError(null);
                campoBusqueda.setHelperText(getString(R.string.ayuda_busqueda));
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void buscarPokemon() {
        Editable editable = textoBusqueda.getText();
        String escrito = editable != null ? editable.toString().trim() : "";
        String consulta = normalizar(escrito);
        if (consulta.isEmpty()) {
            campoBusqueda.setError(getString(R.string.error_busqueda_vacia));
            return;
        }

        // Busca dentro de la lista actualmente filtrada en el Spinner
        List<Integer> coincidencias = new ArrayList<>();
        for (int i = 1; i < pokedexFiltrada.size(); i++) {
            if (coincide(pokedexFiltrada.get(i), consulta)) {
                coincidencias.add(i);
            }
        }
        if (coincidencias.isEmpty()) {
            campoBusqueda.setError(getString(R.string.error_sin_coincidencias, escrito));
            return;
        }

        int actual = spinnerPokemon.getSelectedItemPosition();
        int indice = 0;
        for (int k = 0; k < coincidencias.size(); k++) {
            if (coincidencias.get(k) > actual) {
                indice = k;
                break;
            }
        }

        campoBusqueda.setError(null);
        campoBusqueda.setHelperText(getString(R.string.ayuda_coincidencia,
                indice + 1, coincidencias.size()));
        ocultarTeclado();
        seleccionarYMostrar(coincidencias.get(indice));
    }

    private static boolean coincide(Pokemon pokemon, String consulta) {
        if (consulta.matches("\\d+")) {
            String sinCeros = consulta.replaceFirst("^0+(?!$)", "");
            return String.valueOf(pokemon.getNumero()).equals(sinCeros);
        }
        return normalizar(pokemon.getNombre()).contains(consulta);
    }

    // ------------------------------------------------------------------ 3. Filtros y Spinner
    private void configurarFiltros() {
        // Spinner de Generación
        ArrayAdapter<String> adaptadorGen = new ArrayAdapter<>(
                this, R.layout.item_spinner_seleccion, GENERACIONES);
        adaptadorGen.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGeneracion.setAdapter(adaptadorGen);
        spinnerGeneracion.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                generacionSeleccionada = position;
                aplicarFiltrosYActualizarSpinner();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        // Chips de Tipo Elemental (selección única)
        for (int i = 0; i < TIPOS_POKEMON.length; i++) {
            String tipo = TIPOS_POKEMON[i];
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setText(tipo);
            chip.setCheckable(true);
            chip.setCheckedIconVisible(true);
            if (i == 0) {
                chip.setChecked(true);
            } else {
                aplicarColorTipoChip(chip, tipo);
            }
            cgTiposFiltro.addView(chip);
        }

        cgTiposFiltro.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                tipoSeleccionado = "Todos";
            } else {
                Chip seleccionado = group.findViewById(checkedIds.get(0));
                tipoSeleccionado = seleccionado != null ? seleccionado.getText().toString() : "Todos";
            }
            aplicarFiltrosYActualizarSpinner();
        });
    }

    private void configurarSpinner() {
        pokedexFiltrada.add(Pokemon.marcador(getString(R.string.spinner_marcador, 0)));
        adaptador = new PokemonSpinnerAdapter(this, pokedexFiltrada);
        spinnerPokemon.setAdapter(adaptador);
        spinnerPokemon.setOnItemSelectedListener(this);

        botonVerFicha.setOnClickListener(v -> {
            Pokemon elegido = (Pokemon) spinnerPokemon.getSelectedItem();
            if (elegido != null && !elegido.esMarcador()) {
                mostrarFicha(elegido);
            }
        });
    }

    /** Filtra la lista maestra por Generación y Tipo y reconstruye el Spinner principal. */
    private void aplicarFiltrosYActualizarSpinner() {
        if (pokedexCompleta.isEmpty()) return;

        List<Pokemon> resultado = new ArrayList<>();
        for (Pokemon p : pokedexCompleta) {
            boolean cumpleGen = (generacionSeleccionada == 0)
                    || (p.getGeneracion() == generacionSeleccionada);
            boolean cumpleTipo = tipoSeleccionado.equals("Todos")
                    || p.getTipos().contains(tipoSeleccionado);

            if (cumpleGen && cumpleTipo) {
                resultado.add(p);
            }
        }

        pokedexFiltrada.clear();
        pokedexFiltrada.add(Pokemon.marcador(getString(R.string.spinner_marcador, resultado.size())));
        pokedexFiltrada.addAll(resultado);
        adaptador.notifyDataSetChanged();
        spinnerPokemon.setSelection(0);
        botonVerFicha.setEnabled(false);

        barraSuperior.setSubtitle(getResources().getQuantityString(
                R.plurals.subtitulo_total, resultado.size(), resultado.size()));
    }

    @Override
    public void onItemSelected(AdapterView<?> padre, View vista, int posicion, long id) {
        Pokemon pokemon = adaptador.getItem(posicion);
        boolean esPokemon = pokemon != null && !pokemon.esMarcador();
        botonVerFicha.setEnabled(esPokemon);
        if (esPokemon) {
            mostrarFicha(pokemon);
        }
    }

    @Override
    public void onNothingSelected(AdapterView<?> padre) {
        botonVerFicha.setEnabled(false);
    }

    private void seleccionarYMostrar(int posicion) {
        if (spinnerPokemon.getSelectedItemPosition() == posicion) {
            mostrarFicha(pokedexFiltrada.get(posicion));
        } else {
            spinnerPokemon.setSelection(posicion);
        }
    }

    // ------------------------------------------------------------------ 4. Carga y Caché
    private void configurarCarga() {
        botonReintentar.setOnClickListener(v -> cargarPokedex(true));
    }

    /**
     * Estrategia Cache-First:
     * 1. Si no se fuerza recarga y hay caché vigente (<24h), carga al instante sin red.
     * 2. Si no hay red pero existe caché antigua, la muestra en modo sin conexión.
     * 3. Si hay red y la caché expiró o se pidió recargar, descarga de WikiDex y guarda.
     */
    private void cargarPokedex(boolean forzarServidor) {
        cerrarFicha();
        WikiDexCache.ResultadoCache datosCache = cache.leerPokedex();

        if (!forzarServidor && datosCache != null && !datosCache.expirado) {
            poblarListaMaestra(datosCache.lista);
            indicadorCarga.hide();
            botonReintentar.setVisibility(View.GONE);
            textoEstado.setText(getString(R.string.estado_cache,
                    datosCache.lista.size(), datosCache.getFechaFormateada()));
            return;
        }

        if (!hayConexion()) {
            if (datosCache != null) {
                poblarListaMaestra(datosCache.lista);
                indicadorCarga.hide();
                botonReintentar.setVisibility(View.VISIBLE);
                textoEstado.setText(getString(R.string.estado_cache_offline,
                        datosCache.lista.size(), datosCache.getFechaFormateada()));
            } else {
                mostrarError(getString(R.string.error_sin_conexion));
            }
            return;
        }

        indicadorCarga.show();
        textoEstado.setText(R.string.estado_cargando);
        botonReintentar.setVisibility(View.GONE);
        spinnerPokemon.setEnabled(false);
        botonBuscar.setEnabled(false);

        wikidex.obtenerPokedex(new WikiDexCliente.Respuesta<List<Pokemon>>() {
            @Override
            public void exito(List<Pokemon> lista) {
                cache.guardarPokedex(lista);
                poblarListaMaestra(lista);

                indicadorCarga.hide();
                String ahora = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
                textoEstado.setText(getString(R.string.estado_listo, lista.size(), ahora));
            }

            @Override
            public void error(Exception causa) {
                if (datosCache != null) {
                    poblarListaMaestra(datosCache.lista);
                    indicadorCarga.hide();
                    textoEstado.setText(getString(R.string.estado_cache_offline,
                            datosCache.lista.size(), datosCache.getFechaFormateada()));
                } else {
                    mostrarError(getString(R.string.error_carga, causa.getMessage()));
                }
            }
        });
    }

    private void poblarListaMaestra(List<Pokemon> lista) {
        pokedexCompleta.clear();
        pokedexCompleta.addAll(lista);
        spinnerPokemon.setEnabled(true);
        botonBuscar.setEnabled(true);
        aplicarFiltrosYActualizarSpinner();
    }

    private void mostrarError(String mensaje) {
        indicadorCarga.hide();
        textoEstado.setText(mensaje);
        botonReintentar.setVisibility(View.VISIBLE);
    }

    // ------------------------------------------------------------------ 5. Ficha flotante
    private void mostrarFicha(Pokemon pokemon) {
        cerrarFicha();

        View contenido = getLayoutInflater().inflate(R.layout.popup_pokemon, null);
        TextView textoNumero = contenido.findViewById(R.id.textoNumero);
        TextView textoNombre = contenido.findViewById(R.id.textoNombre);
        textoNumero.setText(pokemon.getNumeroFormateado());
        textoNombre.setText(pokemon.getNombre());

        // Chips coloreados según el tipo elemental del Pokémon
        ChipGroup grupoTipos = contenido.findViewById(R.id.grupoTipos);
        for (String tipo : pokemon.getTipos()) {
            Chip chip = new Chip(this);
            chip.setText(tipo);
            chip.setClickable(false);
            aplicarColorTipoChip(chip, tipo);
            grupoTipos.addView(chip);
        }

        int margen = getResources().getDimensionPixelSize(R.dimen.margen_ficha);
        int ancho = Math.min(
                getResources().getDisplayMetrics().widthPixels - 2 * margen,
                getResources().getDimensionPixelSize(R.dimen.ancho_maximo_ficha));

        PopupWindow ficha = new PopupWindow(contenido, ancho,
                ViewGroup.LayoutParams.WRAP_CONTENT, true);
        ficha.setOutsideTouchable(true);
        ficha.setBackgroundDrawable(
                AppCompatResources.getDrawable(this, R.drawable.bg_ficha_flotante));
        ficha.setElevation(getResources().getDimension(R.dimen.elevacion_ficha));
        ficha.setAnimationStyle(android.R.style.Animation_Dialog);
        ficha.setOnDismissListener(() -> {
            if (fichaFlotante == ficha) {
                fichaFlotante = null;
                solicitudActual++;
            }
        });
        fichaFlotante = ficha;
        ficha.showAtLocation(raiz, Gravity.CENTER, 0, 0);

        cargarDescripcion(pokemon, contenido);
    }

    private void cargarDescripcion(Pokemon pokemon, View contenido) {
        final int solicitud = ++solicitudActual;
        LinearProgressIndicator progreso = contenido.findViewById(R.id.progresoDetalle);
        TextView descripcion = contenido.findViewById(R.id.textoDescripcion);
        ImageView imagen = contenido.findViewById(R.id.imagenPokemon);
        Button botonWikidex = contenido.findViewById(R.id.botonAbrirWikidex);

        // Primero revisa si el detalle ya está en caché local
        DetallePokemon detalleCache = cache.leerDetalle(pokemon.getNombre());
        if (detalleCache != null) {
            progreso.setVisibility(View.GONE);
            descripcion.setText(detalleCache.getDescripcion().isEmpty()
                    ? getString(R.string.ficha_sin_descripcion)
                    : detalleCache.getDescripcion());
            configurarAcciones(botonWikidex, detalleCache.getUrlPagina());
            if (detalleCache.getUrlImagen() != null) {
                cargarImagen(pokemon, detalleCache.getUrlImagen(), imagen, solicitud);
            }
            return;
        }

        wikidex.obtenerDetalle(pokemon.getNombre(),
                new WikiDexCliente.Respuesta<DetallePokemon>() {
            @Override
            public void exito(DetallePokemon detalle) {
                if (solicitud != solicitudActual) return;
                cache.guardarDetalle(pokemon.getNombre(), detalle);
                progreso.setVisibility(View.GONE);
                descripcion.setText(detalle.getDescripcion().isEmpty()
                        ? getString(R.string.ficha_sin_descripcion)
                        : detalle.getDescripcion());
                configurarAcciones(botonWikidex, detalle.getUrlPagina());
                if (detalle.getUrlImagen() != null) {
                    cargarImagen(pokemon, detalle.getUrlImagen(), imagen, solicitud);
                }
            }

            @Override
            public void error(Exception causa) {
                if (solicitud == solicitudActual) {
                    progreso.setVisibility(View.GONE);
                    descripcion.setText(getString(R.string.ficha_error, causa.getMessage()));
                }
            }
        });
    }

    private void cargarImagen(Pokemon pokemon, String url, ImageView imagen, int solicitud) {
        Bitmap imgCache = cache.leerImagen(url);
        if (imgCache != null) {
            imagen.setPadding(0, 0, 0, 0);
            imagen.setImageBitmap(imgCache);
            return;
        }

        wikidex.descargarImagen(url, new WikiDexCliente.Respuesta<Bitmap>() {
            @Override
            public void exito(Bitmap bitmap) {
                cache.guardarImagen(url, bitmap);
                if (solicitud == solicitudActual) {
                    imagen.setPadding(0, 0, 0, 0);
                    imagen.setImageBitmap(bitmap);
                }
            }

            @Override
            public void error(Exception causa) {
                Log.w(TAG, "Sin imagen para " + pokemon.getNombre(), causa);
            }
        });
    }

    /** Aplica colores pastel armonizados con Material 3 según el tipo de Pokémon. */
    private void aplicarColorTipoChip(Chip chip, String tipo) {
        int colorFondo;
        switch (tipo) {
            case "Hada":      colorFondo = Color.parseColor("#F8BBD0"); break; // Rosa Sylveon
            case "Fuego":     colorFondo = Color.parseColor("#FFCCBC"); break;
            case "Agua":      colorFondo = Color.parseColor("#BBDEFB"); break;
            case "Planta":    colorFondo = Color.parseColor("#C8E6C9"); break;
            case "Eléctrico": colorFondo = Color.parseColor("#FFF9C4"); break;
            case "Psíquico":  colorFondo = Color.parseColor("#F3E5F5"); break;
            case "Hielo":     colorFondo = Color.parseColor("#B2EBF2"); break;
            case "Dragón":    colorFondo = Color.parseColor("#D1C4E9"); break;
            case "Siniestro": colorFondo = Color.parseColor("#D7CCC8"); break;
            case "Fantasma":  colorFondo = Color.parseColor("#E1BEE7"); break;
            case "Veneno":    colorFondo = Color.parseColor("#E1BEE7"); break;
            case "Lucha":     colorFondo = Color.parseColor("#FFCDD2"); break;
            case "Tierra":    colorFondo = Color.parseColor("#FFE0B2"); break;
            case "Roca":      colorFondo = Color.parseColor("#E6EE9C"); break;
            case "Bicho":     colorFondo = Color.parseColor("#DCEDC8"); break;
            case "Acero":     colorFondo = Color.parseColor("#CFD8DC"); break;
            case "Volador":   colorFondo = Color.parseColor("#DCE775"); break;
            default:          colorFondo = Color.parseColor("#F5F5F5"); break; // Normal
        }
        chip.setChipBackgroundColor(ColorStateList.valueOf(colorFondo));
        chip.setTextColor(Color.parseColor("#22191C"));
    }

    private void configurarAcciones(Button botonWikidex, String urlPagina) {
        botonWikidex.setEnabled(true);
        botonWikidex.setOnClickListener(v -> {
            cerrarFicha();
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(urlPagina)));
            } catch (ActivityNotFoundException sinNavegador) {
                Snackbar.make(raiz, R.string.error_sin_navegador, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void cerrarFicha() {
        if (fichaFlotante != null) {
            fichaFlotante.dismiss();
        }
    }

    private static String normalizar(String texto) {
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinAcentos.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private boolean hayConexion() {
        ConnectivityManager red = getSystemService(ConnectivityManager.class);
        NetworkCapabilities capacidades =
                red.getNetworkCapabilities(red.getActiveNetwork());
        return capacidades != null && capacidades.hasCapability(
                NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void ocultarTeclado() {
        WindowCompat.getInsetsController(getWindow(), textoBusqueda)
                .hide(WindowInsetsCompat.Type.ime());
        textoBusqueda.clearFocus();
    }
}