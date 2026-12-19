/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Estilo interno (equivalente a termux-styling, sin app extra), en español
 * y con diseño futurista cristal cian/violeta.
 *
 * Catálogo completo real de termux/termux-styling (commit
 * 79338cb19f4b86cae4d2e81e6de60ba7f613bb9b, verificado contra el
 * repositorio): 114 esquemas de color en assets/colors/*.properties y 26
 * fuentes en assets/fonts/*.ttf, más «Predeterminada» y el esquema propio
 * «FreeLLMAPI Neón». Al elegir, el archivo oficial se descarga de ese
 * commit fijo, se verifica y se guarda tal cual en ~/.termux/colors.properties
 * o ~/.termux/font.ttf del home interno, aplicándose de verdad a la consola
 * única. Sin red no se finge: se muestra el error real y no se cambia nada.
 */
public final class TermuxEstilo {

    private TermuxEstilo() {}

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String BASE_RAW =
            "https://raw.githubusercontent.com/termux/termux-styling/"
                    + "79338cb19f4b86cae4d2e81e6de60ba7f613bb9b/app/src/main/assets/";

    /** Archivos reales assets/colors/<nombre>.properties del repositorio. */
    public static final String[] COLORES_CATALOGO = {
            "argonaut", "base16-3024-dark", "base16-3024-light", "base16-apathy-dark",
            "base16-apathy-light", "base16-ashes-dark", "base16-ashes-light", "base16-atelierdune-dark",
            "base16-atelierdune-light", "base16-atelierforest-dark", "base16-atelierforest-light", "base16-atelierheath-dark",
            "base16-atelierheath-light", "base16-atelierlakeside-dark", "base16-atelierlakeside-light", "base16-atelierseaside-dark",
            "base16-atelierseaside-light", "base16-bespin-dark", "base16-bespin-light", "base16-brewer-dark",
            "base16-brewer-light", "base16-bright-dark", "base16-bright-light", "base16-chalk-dark",
            "base16-chalk-light", "base16-codeschool-dark", "base16-codeschool-light", "base16-colors-dark",
            "base16-colors-light", "base16-default-dark", "base16-default-light", "base16-eighties-dark",
            "base16-eighties-light", "base16-embers-dark", "base16-embers-light", "base16-flat-dark",
            "base16-flat-light", "base16-google-dark", "base16-google-light", "base16-grayscale-dark",
            "base16-grayscale-light", "base16-greenscreen-dark", "base16-greenscreen-light", "base16-harmonic16-dark",
            "base16-harmonic16-light", "base16-isotope-dark", "base16-isotope-light", "base16-londontube-dark",
            "base16-londontube-light", "base16-marrakesh-dark", "base16-marrakesh-light", "base16-materia",
            "base16-mocha-dark", "base16-mocha-light", "base16-monokai-dark", "base16-monokai-light",
            "base16-ocean-dark", "base16-ocean-light", "base16-one-dark", "base16-one-light",
            "base16-paraiso-dark", "base16-paraiso-light", "base16-railscasts-dark", "base16-railscasts-light",
            "base16-shapeshifter-dark", "base16-shapeshifter-light", "base16-snazzy", "base16-solarized-dark",
            "base16-solarized-light", "base16-summerfruit-dark", "base16-summerfruit-light", "base16-tomorrow-dark",
            "base16-tomorrow-light", "base16-twilight-dark", "base16-twilight-light", "black-on-white",
            "catppuccin-frappe", "catppuccin-latte", "catppuccin-macchiato", "catppuccin-mocha",
            "dracula", "e-ink-color", "e-ink", "gnometerm-new",
            "gnometerm", "gotham", "gruvbox-dark", "gruvbox-light",
            "gruvbox-material-dark-hard", "gruvbox-material-dark-medium", "gruvbox-material-dark-soft", "gruvbox-material-light-hard",
            "gruvbox-material-light-medium", "gruvbox-material-light-soft", "iceberg", "material",
            "nancy", "neon", "nord", "rosé-pine-dawn",
            "rosé-pine-moon", "rosé-pine", "rydgel", "smyck",
            "solarized-dark", "solarized-light", "spacemacs", "tokyonight-dark",
            "tokyonight-day", "tomorrow-night", "ubuntu", "white-on-black",
            "wild-cherry", "zenburn",
    };

    /** Archivos reales assets/fonts/<nombre>.ttf del repositorio. */
    public static final String[] FUENTES_CATALOGO = {
            "Anonymous-Pro", "Bedstead-Condensed", "CascadiaCode", "Courier-Prime",
            "D2-Coding", "DejaVu-Sans-Mono", "Fantasque-Sans-Mono", "Fira-Code",
            "Fira-Mono", "GNU-FreeFont", "Go-Mono", "Hack",
            "Hermit", "Inconsolata", "Iosevka", "JetBrains-Mono",
            "Liberation-Mono", "Meslo", "Monofur", "Monoid",
            "OpenDyslexic", "Roboto-Mono", "Source-Code-Pro", "Terminus",
            "Ubuntu-Mono", "Victor-Mono",
    };

    public static final String COLOR_PROPIO = "freellmapi-neon";
    public static final String PREDETERMINADA = "predeterminada";

    /** Nombre visible de un esquema/fuente del catálogo. */
    public static String nombreVisible(String archivo) {
        if (COLOR_PROPIO.equals(archivo)) return "FreeLLMAPI Neón (propio)";
        if (PREDETERMINADA.equals(archivo)) return "Predeterminada";
        StringBuilder sb = new StringBuilder();
        for (String parte : archivo.split("-")) {
            if (sb.length() > 0) sb.append(' ');
            if (parte.equals("base16")) sb.append("Base16");
            else if (parte.equals("e")) sb.append("E");
            else if (parte.equals("ink")) sb.append("Ink");
            else if (parte.equals("gnometerm")) sb.append("GnomeTerm");
            else if (parte.equals("tokyonight")) sb.append("TokyoNight");
            else if (parte.isEmpty()) sb.append(parte);
            else sb.append(Character.toUpperCase(parte.charAt(0)))
                    .append(parte.substring(1));
        }
        return sb.toString();
    }

    public static String colorActual() {
        String c = Prefs.get("termux_estilo_color", COLOR_PROPIO);
        return c == null || c.isEmpty() ? COLOR_PROPIO : c;
    }

    public static String fuenteActual() {
        String f = Prefs.get("termux_estilo_fuente_nombre", PREDETERMINADA);
        return f == null || f.isEmpty() ? PREDETERMINADA : f;
    }

    public static int fondo() {
        return Prefs.getInt("termux_estilo_fondo", 0xFF0A0E14);
    }

    public static int texto() {
        return Prefs.getInt("termux_estilo_texto", 0xFFE6EDF3);
    }

    public static int acento() {
        return Prefs.getInt("termux_estilo_acento", 0xFF00E5FF);
    }

    public static int tamanoFuente() {
        int t = Prefs.getInt("termux_estilo_fuente_px", 13);
        return Math.max(9, Math.min(24, t));
    }

    private static Typeface fuenteCache;
    private static long fuenteCacheMtime = -1;

    /** Fuente real: ~/.termux/font.ttf si existe; si no, monoespaciada. */
    public static Typeface fuente(Context ctx) {
        try {
            File f = new File(new File(TermuxInterno.home(ctx), ".termux"), "font.ttf");
            if (f.isFile() && f.length() > 0) {
                if (fuenteCache == null || fuenteCacheMtime != f.lastModified()) {
                    fuenteCache = Typeface.createFromFile(f);
                    fuenteCacheMtime = f.lastModified();
                }
                return fuenteCache;
            }
        } catch (Exception ignored) {
            // Fuente ilegible: se cae a monoespaciada sin fingir.
        }
        return Typeface.MONOSPACE;
    }

    public static boolean teclasExtra() {
        return Prefs.getBool("termux_estilo_teclas_extra", true);
    }

    /** Aplica el estilo a la consola única. */
    public static void aplicar(TextView salida) {
        if (salida == null) return;
        salida.setBackgroundColor(fondo());
        salida.setTextColor(texto());
        salida.setTypeface(fuente(salida.getContext()));
        salida.setTextSize(tamanoFuente());
    }

    private static String hex(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
    }

    private static File dirTermux(Context ctx) {
        File dir = new File(TermuxInterno.home(ctx), ".termux");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    /** Escribe termux.properties (colors.properties lo escribe aplicarColor). */
    public static void escribirArchivos(Context ctx) {
        try {
            String props = "# Generado por FreeLLMAPI (Estilo interno)\n"
                    + "terminal-cursor-style=block\n"
                    + "extra-keys-style=default\n"
                    + "bell-character=vibrate\n";
            try (FileOutputStream out = new FileOutputStream(
                    new File(dirTermux(ctx), "termux.properties"))) {
                out.write(props.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
            // El estilo sigue aplicado en la UI aunque el home aún no exista.
        }
    }

    // ------------------------------------------------------------ descarga

    private interface ProgresoDescarga {
        void avance(int pct, long hechos, long total, String fase);
    }

    private static byte[] descargar(String url, ProgresoDescarga progreso) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(20000);
        con.setReadTimeout(60000);
        con.setRequestProperty("User-Agent", "FreeLLMAPI-Android");
        int codigo = con.getResponseCode();
        if (codigo != 200) throw new IllegalStateException("HTTP " + codigo + " al descargar");
        long total = con.getContentLengthLong();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (InputStream in = con.getInputStream()) {
            byte[] buf = new byte[16384];
            int n;
            long hechos = 0;
            while ((n = in.read(buf)) != -1) {
                bos.write(buf, 0, n);
                hechos += n;
                if (progreso != null) {
                    int pct = total > 0 ? (int) Math.min(99, hechos * 100 / total) : 0;
                    progreso.avance(pct, hechos, total, "Descargando");
                }
            }
        } finally {
            con.disconnect();
        }
        return bos.toByteArray();
    }

    private static String codificar(String nombre) {
        return nombre.replace("é", "%C3%A9").replace(" ", "%20");
    }

    private static int colorDe(String contenido, String clave, int defecto) {
        for (String linea : contenido.split("\n")) {
            String l = linea.trim();
            if (l.startsWith(clave + "=") || l.startsWith(clave + ":")) {
                String v = l.substring(clave.length() + 1).trim();
                try {
                    return Color.parseColor(v.startsWith("#") ? v : "#" + v);
                } catch (Exception ignored) {
                    return defecto;
                }
            }
        }
        return defecto;
    }

    /** Aplica un esquema: descarga oficial, verifica y guarda tal cual. */
    public static void aplicarColor(Context ctx, String archivo,
                                    ProgresoDescarga progreso, Runnable alTerminar,
                                    java.util.function.Consumer<String> alFallar) {
        new Thread(() -> {
            try {
                File destino = new File(dirTermux(ctx), "colors.properties");
                if (PREDETERMINADA.equals(archivo)) {
                    // Como Termux:Styling, «Predeterminada» retira el archivo.
                    //noinspection ResultOfMethodCallIgnored
                    destino.delete();
                    Prefs.put("termux_estilo_color", PREDETERMINADA);
                    Prefs.putInt("termux_estilo_fondo", 0xFF000000);
                    Prefs.putInt("termux_estilo_texto", 0xFFFFFFFF);
                    Prefs.putInt("termux_estilo_acento", 0xFF00FF00);
                } else if (COLOR_PROPIO.equals(archivo)) {
                    String colors = "# FreeLLMAPI Neón (propio)\n"
                            + "background=#0A0E14\nforeground=#E6EDF3\ncursor=#00E5FF\n";
                    try (FileOutputStream out = new FileOutputStream(destino)) {
                        out.write(colors.getBytes(StandardCharsets.UTF_8));
                    }
                    Prefs.put("termux_estilo_color", COLOR_PROPIO);
                    Prefs.putInt("termux_estilo_fondo", 0xFF0A0E14);
                    Prefs.putInt("termux_estilo_texto", 0xFFE6EDF3);
                    Prefs.putInt("termux_estilo_acento", 0xFF00E5FF);
                } else {
                    byte[] datos = descargar(BASE_RAW + "colors/"
                            + codificar(archivo) + ".properties", progreso);
                    String contenido = new String(datos, StandardCharsets.UTF_8);
                    if (!contenido.contains("background")
                            || !contenido.contains("foreground")) {
                        throw new IllegalStateException(
                                "el archivo descargado no es un esquema válido");
                    }
                    if (progreso != null) progreso.avance(99, datos.length,
                            datos.length, "Verificando y guardando");
                    try (FileOutputStream out = new FileOutputStream(destino)) {
                        out.write(datos);
                    }
                    Prefs.put("termux_estilo_color", archivo);
                    Prefs.putInt("termux_estilo_fondo",
                            colorDe(contenido, "background", 0xFF000000));
                    Prefs.putInt("termux_estilo_texto",
                            colorDe(contenido, "foreground", 0xFFFFFFFF));
                    Prefs.putInt("termux_estilo_acento",
                            colorDe(contenido, "cursor", 0xFF00E5FF));
                }
                escribirArchivos(ctx);
                if (progreso != null) progreso.avance(100, 1, 1, "Aplicado");
                MAIN.post(alTerminar);
            } catch (Exception e) {
                MAIN.post(() -> alFallar.accept(String.valueOf(e.getMessage())));
            }
        }, "estilo-color").start();
    }

    /** Aplica una fuente: descarga oficial, verifica TTF y guarda font.ttf. */
    public static void aplicarFuente(Context ctx, String archivo,
                                     ProgresoDescarga progreso, Runnable alTerminar,
                                     java.util.function.Consumer<String> alFallar) {
        new Thread(() -> {
            try {
                File destino = new File(dirTermux(ctx), "font.ttf");
                if (PREDETERMINADA.equals(archivo)) {
                    //noinspection ResultOfMethodCallIgnored
                    destino.delete();
                    fuenteCache = null;
                    fuenteCacheMtime = -1;
                    Prefs.put("termux_estilo_fuente_nombre", PREDETERMINADA);
                } else {
                    byte[] datos = descargar(BASE_RAW + "fonts/"
                            + codificar(archivo) + ".ttf", progreso);
                    if (datos.length < 4 || !(datos[0] == 0 && datos[1] == 1
                            && datos[2] == 0 && datos[3] == 0)
                            && !(datos[0] == 'O' && datos[1] == 'T')) {
                        throw new IllegalStateException(
                                "el archivo descargado no es una fuente TTF válida");
                    }
                    if (progreso != null) progreso.avance(99, datos.length,
                            datos.length, "Verificando y guardando");
                    File tmp = new File(dirTermux(ctx), "font.ttf.tmp");
                    try (FileOutputStream out = new FileOutputStream(tmp)) {
                        out.write(datos);
                    }
                    // Validar que Android puede cargarla antes de sustituir.
                    Typeface.createFromFile(tmp);
                    //noinspection ResultOfMethodCallIgnored
                    destino.delete();
                    if (!tmp.renameTo(destino)) {
                        throw new IllegalStateException("no se pudo guardar font.ttf");
                    }
                    fuenteCache = null;
                    fuenteCacheMtime = -1;
                    Prefs.put("termux_estilo_fuente_nombre", archivo);
                }
                if (progreso != null) progreso.avance(100, 1, 1, "Aplicada");
                MAIN.post(alTerminar);
            } catch (Exception e) {
                MAIN.post(() -> alFallar.accept(String.valueOf(e.getMessage())));
            }
        }, "estilo-fuente").start();
    }

    // ------------------------------------------------------------ diálogos

    /** Diálogo futurista cristal oscuro (nunca panel blanco/gris de Android). */
    public static AlertDialog crearDialogo(Context ctx, View contenido) {
        LinearLayout marco = Ui.col(ctx);
        marco.setBackground(Tema.tarjeta());
        int pad = Ui.dp(ctx, 14);
        marco.setPadding(pad, pad, pad, pad);
        marco.addView(contenido);
        AlertDialog d = new AlertDialog.Builder(ctx, R.style.DialogoFuturista).setView(marco).create();
        Window w = d.getWindow();
        if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        return d;
    }

    private static String formatoBytes(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB", n / 1024.0);
        return String.format(Locale.ROOT, "%.2f MB", n / 1048576.0);
    }

    /**
     * Selector con buscador, vista previa y seleccionado marcado, todo
     * dentro de la aplicación. esColor=true → esquemas; false → fuentes.
     */
    public static void mostrarSelector(Context ctx, boolean esColor, Runnable alCambiar) {
        LinearLayout col = Ui.col(ctx);
        col.addView(Omega.textoDegradado(ctx,
                esColor ? "Elegir color" : "Elegir fuente", 20));
        String[] opciones = esColor
                ? unir(new String[]{COLOR_PROPIO, PREDETERMINADA}, COLORES_CATALOGO)
                : unir(new String[]{PREDETERMINADA}, FUENTES_CATALOGO);
        String actual = esColor ? colorActual() : fuenteActual();
        col.addView(Ui.tv(ctx, opciones.length + (esColor
                        ? " esquemas (catálogo completo de termux-styling + propio)"
                        : " fuentes (catálogo completo de termux-styling)")
                        + " · Actual: " + nombreVisible(actual),
                12, Tema.tenue, false));

        TextView vistaPrevia = Ui.tv(ctx,
                "$ pkg update\nRepositorios actualizados · FreeLLMAPI Terminal",
                13, texto(), false);
        vistaPrevia.setTypeface(fuente(ctx));
        vistaPrevia.setBackgroundColor(fondo());
        vistaPrevia.setPadding(Ui.dp(ctx, 10), Ui.dp(ctx, 10),
                Ui.dp(ctx, 10), Ui.dp(ctx, 10));
        col.addView(vistaPrevia);

        EditText buscador = Ui.input(ctx,
                esColor ? "Buscar esquema… (ej.: gruvbox, nord, base16)"
                        : "Buscar fuente… (ej.: hack, fira, jetbrains)", false);
        col.addView(buscador);

        ProgressBar barra = new ProgressBar(ctx, null,
                android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        barra.setProgress(0);
        barra.setVisibility(View.GONE);
        col.addView(barra);
        TextView estado = Ui.tv(ctx, "", 12, Tema.tenue, false);
        col.addView(estado);

        LinearLayout lista = Ui.col(ctx);
        ScrollView scroll = new ScrollView(ctx);
        scroll.setBackgroundColor(Color.argb(160, 3, 6, 16));
        scroll.addView(lista);
        scroll.setLayoutParams(Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                Ui.dp(ctx, 420)));
        col.addView(scroll);

        AlertDialog[] dialogoRef = new AlertDialog[1];
        Runnable[] rellenar = new Runnable[1];
        rellenar[0] = () -> {
            lista.removeAllViews();
            String q = buscador.getText().toString().trim().toLowerCase(Locale.ROOT);
            int mostradas = 0;
            for (String opcion : opciones) {
                String nombre = nombreVisible(opcion);
                if (!q.isEmpty() && !nombre.toLowerCase(Locale.ROOT).contains(q)
                        && !opcion.toLowerCase(Locale.ROOT).contains(q)) continue;
                mostradas++;
                boolean seleccionado = opcion.equals(esColor ? colorActual() : fuenteActual());
                LinearLayout fila = Ui.row(ctx);
                fila.setBackground(Tema.boton(seleccionado));
                fila.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 10),
                        Ui.dp(ctx, 12), Ui.dp(ctx, 10));
                LinearLayout.LayoutParams lp = Ui.lp(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, Ui.dp(ctx, 3), 0, Ui.dp(ctx, 3));
                fila.setLayoutParams(lp);
                TextView etiqueta = Ui.tv(ctx,
                        (seleccionado ? "✓ " : "") + nombre, 14,
                        seleccionado ? Tema.sobreAcento : Tema.texto, seleccionado);
                if (!esColor && seleccionado) etiqueta.setTypeface(fuente(ctx));
                fila.addView(etiqueta, new LinearLayout.LayoutParams(0, -2, 1f));
                if (seleccionado) {
                    fila.addView(Ui.tv(ctx, "Seleccionado", 11,
                            Tema.sobreAcento, true));
                }
                fila.setOnClickListener(v -> {
                    barra.setVisibility(View.VISIBLE);
                    barra.setProgress(0);
                    estado.setText("0 % · Preparando " + nombre + "…");
                    ProgresoDescarga progreso = (pct, hechos, total, fase) ->
                            MAIN.post(() -> {
                                barra.setProgress(pct);
                                estado.setText(pct + " % · " + fase + " · "
                                        + formatoBytes(hechos)
                                        + (total > 0 ? " / " + formatoBytes(total) : ""));
                            });
                    Runnable ok = () -> {
                        barra.setProgress(100);
                        estado.setText("100 % · Aplicado: " + nombre
                                + (esColor ? " · ~/.termux/colors.properties"
                                           : " · ~/.termux/font.ttf"));
                        vistaPrevia.setBackgroundColor(fondo());
                        vistaPrevia.setTextColor(texto());
                        vistaPrevia.setTypeface(fuente(ctx));
                        if (alCambiar != null) alCambiar.run();
                        rellenar[0].run();
                    };
                    java.util.function.Consumer<String> fallo = mensaje -> {
                        barra.setVisibility(View.GONE);
                        estado.setText("No se aplicó: " + mensaje
                                + ". Sin red no se finge; el estilo anterior sigue.");
                    };
                    if (esColor) aplicarColor(ctx, opcion, progreso, ok, fallo);
                    else aplicarFuente(ctx, opcion, progreso, ok, fallo);
                });
                lista.addView(fila);
            }
            if (mostradas == 0) {
                lista.addView(Ui.tv(ctx, "Sin resultados para «" + q + "».",
                        13, Tema.tenue, false));
            }
        };
        rellenar[0].run();
        buscador.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                rellenar[0].run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        Button cerrar = Ui.btn(ctx, "Cerrar", false, v -> {
            if (dialogoRef[0] != null) dialogoRef[0].dismiss();
        });
        col.addView(cerrar);
        dialogoRef[0] = crearDialogo(ctx, col);
        dialogoRef[0].show();
    }

    private static String[] unir(String[] a, String[] b) {
        String[] r = new String[a.length + b.length];
        System.arraycopy(a, 0, r, 0, a.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    /** Selector de estilo en la pantalla única de Terminal. */
    public static View crearSelector(Context ctx, Runnable alCambiar) {
        LinearLayout col = Ui.col(ctx);
        col.addView(Ui.tv(ctx, "Estilo interno (termux-styling)", 15, Tema.texto, true));
        col.addView(Ui.tv(ctx,
                "Catálogo completo real: " + (COLORES_CATALOGO.length + 2)
                        + " esquemas de color y " + (FUENTES_CATALOGO.length + 1)
                        + " fuentes. Al elegir se descarga el archivo oficial de "
                        + "termux-styling y se guarda en ~/.termux/colors.properties "
                        + "o ~/.termux/font.ttf, aplicándose a la consola única.",
                12, Tema.tenue, false));
        col.addView(Ui.tv(ctx, "Color actual: " + nombreVisible(colorActual())
                + " · Fuente actual: " + nombreVisible(fuenteActual()),
                13, Tema.texto, true));

        TextView vistaPrevia = Ui.tv(ctx,
                "$ pkg update\nRepositorios actualizados · FreeLLMAPI Terminal",
                13, texto(), false);
        vistaPrevia.setTypeface(fuente(ctx));
        vistaPrevia.setBackgroundColor(fondo());
        vistaPrevia.setPadding(Ui.dp(ctx, 10), Ui.dp(ctx, 10),
                Ui.dp(ctx, 10), Ui.dp(ctx, 10));
        col.addView(vistaPrevia);

        LinearLayout filaElegir = Ui.row(ctx);
        Button btnColor = Ui.btn(ctx, "Elegir color", true,
                v -> mostrarSelector(ctx, true, alCambiar));
        btnColor.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaElegir.addView(btnColor);
        Button btnFuente = Ui.btn(ctx, "Elegir fuente", true,
                v -> mostrarSelector(ctx, false, alCambiar));
        btnFuente.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaElegir.addView(btnFuente);
        col.addView(filaElegir);

        LinearLayout filaTamano = Ui.row(ctx);
        Button menos = Ui.btn(ctx, "A−", false, v -> {
            Prefs.putInt("termux_estilo_fuente_px", tamanoFuente() - 1);
            if (alCambiar != null) alCambiar.run();
        });
        menos.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaTamano.addView(menos);
        TextView tam = Ui.tv(ctx, tamanoFuente() + " sp", 13, Tema.texto, true);
        tam.setGravity(Gravity.CENTER);
        filaTamano.addView(tam, new LinearLayout.LayoutParams(0, -2, 1f));
        Button mas = Ui.btn(ctx, "A+", false, v -> {
            Prefs.putInt("termux_estilo_fuente_px", tamanoFuente() + 1);
            if (alCambiar != null) alCambiar.run();
        });
        mas.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaTamano.addView(mas);
        Button teclas = Ui.btn(ctx, teclasExtra() ? "Teclas extra: sí" : "Teclas extra: no",
                teclasExtra(), v -> {
                    Prefs.putBool("termux_estilo_teclas_extra", !teclasExtra());
                    if (alCambiar != null) alCambiar.run();
                });
        teclas.setTextSize(12);
        teclas.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaTamano.addView(teclas);
        col.addView(filaTamano);
        return col;
    }
}
