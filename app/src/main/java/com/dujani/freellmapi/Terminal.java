/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Terminal real en el sandbox de la app (ProcessBuilder sobre /system/bin/sh)
 * con Termux interno real (TermuxInterno: bootstrap oficial + proot).
 *
 * Orden v1.4.9: sesiones y módulos al inicio, consola directa en el
 * centro (tocar, cursor, teclado, Enter ejecuta) y resto mínimo al
 * final (aviso, Distribución y módulos Termux). Sin modo de asistencia:
 * «usar ia/manual/automática» se escribe en la propia consola.
 *
 * Lo que no tiene función real (distros sin proot-distro verificado,
 * etc.) lleva PRÓXIMAMENTE rojo DEBAJO del nombre y nunca se finge.
 */
public final class Terminal {

    private Terminal() {}

    private static final int C_TEXTO = 0xFFE6EDF3;
    private static final int C_ACENTO = 0xFF00E5FF;
    private static final int C_EXITO = 0xFF3FB950;
    private static final int C_AVISO = 0xFFD29922;
    private static final int C_PELIGRO = 0xFFF85149;
    private static final int C_FONDO_TERM = 0xFF0A0E14;

    private static final String MODO_IA_TERMINAL = "ia_terminal";
    private static final String MODO_IA_MANUAL = "ia_manual";
    private static final String MODO_MANUAL = "manual";

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Estado mutable de una instancia de la vista (capturable por lambdas). */
    private static final class Estado {
        MainActivity act;
        Context ctx;
        String modo = MODO_MANUAL;
        // v1.4.9: sin botones de modo; se cambia escribiendo en la
        // consola «usar ia», «usar manual» o «usar automática».
        String modoTexto = "automatica";
        int inicioLinea = 0; // dónde empieza lo que escribe el usuario
        boolean imprimiendo; // salida del programa, no tecleo
        boolean lineaYaEscrita; // el comando ya se ve en la consola
        File cwd;
        Process proceso;
        volatile boolean ejecutando;
        StringBuilder salidaUltima = new StringBuilder();
        String comandoUltimo = "";
        int indiceHistorial = -1;
        volatile boolean cancelarDescarga;
        volatile HttpURLConnection conexionDescarga;
        String descargandoId = null;
        TextView progresoCeldaDistro;
        ProgressBar barraCeldaDistro;
        String distroProgresoId;

        // Selección del instalador (32), persistida en Prefs.
        String distroSel = "termux";
        String nivelSel = "normal"; // minimo | normal | completo
        final Set<String> paquetesSel = new HashSet<>();
        final Set<String> comandosSel = new HashSet<>();
        final List<String> comandosCustom = new ArrayList<>();

        // IA / flujo (33 y 34).
        boolean supervisar = true;
        int iaGeneracion = 0;
        int pasoFlujo = 0; // 0 en espera, 1 IA decide, 2 Comando, 3 Salida, 4 Conclusión
        String conclusionTexto = "Sin conclusión todavía: pide una tarea a la IA o ejecuta un comando.";
        String evidenciaTexto = "Sin evidencia todavía: aquí verás comando, código, bytes y hora reales.";
        String metricasTexto = "Duración: — · Código: — · Salida: —";
        String tuTexto = "";
        String comandoCompletado = "";
        String explicacionIa = "";
        String interpretacionIa = "";
        String siguientePasoIa = "";
        String comandoPropuesto = "";
        String resultadoTexto = "Sin ejecutar todavía.";
        int ultimoExit = Integer.MIN_VALUE;
        long ultimaDuracionMs = -1;

        // Confirmación de acciones sensibles (33).
        int confirmacionGen = 0;
        TextView textoCuentaAtras;

        // Vistas compartidas.
        ScrollView scrollRaiz;
        LinearLayout vistaInstalador;
        LinearLayout panelModo;
        TextView descModo;
        EditText salida;
        ScrollView scrollSalida;
        EditText entrada;
        Button btnPrincipal;
        Button btnDirecto;
        Button btnDetener;
        TextView textoTerminalCabecera;
        TextView chipEnVivo;
        LinearLayout zonaPropuesta;
        LinearLayout zonaConfirmacion;
        LinearLayout zonaHistorial;
        final List<Button> botonesModo = new ArrayList<>();

        // Vistas del instalador (32).
        LinearLayout zonaDistros;
        LinearLayout zonaDetalleDistro;
        LinearLayout zonaNivel;
        LinearLayout zonaComandos;
        LinearLayout zonaBarraProgreso;
        TextView textoProgresoPct;
        TextView textoProgresoDescarga;
        TextView textoProgresoVelocidad;
        TextView textoProgresoTiempo;
        Button btnCancelarDescarga;
        LinearLayout zonaIniciar;
        LinearLayout zonaTermuxInterno;
        LinearLayout zonaConsola;
        boolean consolaExpandida;
        ProgressBar barraDescargaDetalle;
        TextView progresoDescargaDetalle;
        TextView estadoDescargaDetalle;
    }

    // ------------------------------------------------------------------ vista

    public static View crear(MainActivity a, String modoInicial) {
        // 074-100: terminal:estilo|api|boot|tasker|float|widget|colores|
        // fuentes|termux|kali|parrot|debian|ubuntu|arch|fedora|alpine|
        // nethunter|blackarch|backbox|pentoo|opensuse|void|gentoo|
        // manjaro|artix|nixos|descargar (100 diálogo)
        // abren la pantalla clonada de cada módulo (entradas reales
        // también desde Módulos y desde Estilo para Colores).
        String modoClon = modoInicial == null ? ""
                : modoInicial.toLowerCase(Locale.ROOT).trim();
        if ("estilo".equals(modoClon)) return vistaEstiloClon(a);
        if ("api".equals(modoClon)) return vistaApiClon(a);
        if ("boot".equals(modoClon)) return vistaBootClon(a);
        if ("tasker".equals(modoClon)) return vistaTaskerClon(a);
        if ("float".equals(modoClon)) return vistaFloatClon(a);
        if ("widget".equals(modoClon)) return vistaWidgetClon(a);
        if ("colores".equals(modoClon)) return vistaColoresClon(a);
        if ("fuentes".equals(modoClon)) return vistaFuentesClon(a);
        if ("termux".equals(modoClon)) return vistaDistroClon(a, "termux");
        if ("kali".equals(modoClon)) return vistaDistroClon(a, "kali");
        if ("parrot".equals(modoClon)) return vistaDistroClon(a, "parrot");
        if ("debian".equals(modoClon)) return vistaDistroClon(a, "debian");
        if ("ubuntu".equals(modoClon)) return vistaDistroClon(a, "ubuntu");
        if ("arch".equals(modoClon)) return vistaDistroClon(a, "arch");
        if ("fedora".equals(modoClon)) return vistaDistroClon(a, "fedora");
        if ("alpine".equals(modoClon)) return vistaDistro089(a, "alpine");
        if ("nethunter".equals(modoClon)) return vistaDistro089(a, "nethunter");
        if ("blackarch".equals(modoClon)) return vistaDistro089(a, "blackarch");
        if ("backbox".equals(modoClon)) return vistaDistro089(a, "backbox");
        if ("pentoo".equals(modoClon)) return vistaDistro093(a, "pentoo");
        if ("opensuse".equals(modoClon)) return vistaDistro093(a, "opensuse");
        if ("void".equals(modoClon)) return vistaDistro093(a, "void");
        if ("gentoo".equals(modoClon)) return vistaDistro093(a, "gentoo");
        if ("manjaro".equals(modoClon)) return vistaDistro097(a, "manjaro");
        if ("artix".equals(modoClon)) return vistaDistro097(a, "artix");
        if ("nixos".equals(modoClon)) return vistaDistro097(a, "nixos");
        if ("descargar".equals(modoClon)) return vistaDialogo100(a);
        Estado e = new Estado();
        e.act = a;
        e.ctx = a.ctx();
        e.modo = normalizarModo(modoInicial);
        // Diseño editable por modo de Terminal sobre el global/ruta.
        Tema.cargar(e.ctx);
        Diseno.aplicarApartado("terminal");
        Diseno.aplicarApartado("terminal:" + e.modo);
        e.distroSel = Prefs.get(Prefs.K_TERMINAL_DISTRO, "termux");
        e.nivelSel = Prefs.get(Prefs.K_TERMINAL_NIVEL, "normal");
        e.supervisar = Prefs.getBool(Prefs.K_TERMINAL_SUPERVISAR, true);
        cargarSelecciones(e);

        File base = new File(e.ctx.getFilesDir(), "terminal");
        //noinspection ResultOfMethodCallIgnored
        base.mkdirs();
        e.cwd = TermuxInterno.usarInterno(e.ctx) ? TermuxInterno.home(e.ctx) : base;
        String guardado = Prefs.get(Prefs.K_TERMINAL_CWD, "");
        if (guardado != null && !guardado.isEmpty()) {
            File f = new File(guardado);
            if (f.isDirectory() && dentroDe(base, f)) e.cwd = f;
        }

        LinearLayout raiz = Ui.col(e.ctx);
        raiz.setPadding(Ui.dp(e.ctx, 12), Ui.dp(e.ctx, 12), Ui.dp(e.ctx, 12), Ui.dp(e.ctx, 24));

        raiz.addView(cabecera(e));

        // ---------- Orden v1.4.9: iconos, consola, resto mínimo ----------
        // 1) Sesiones y módulos Termux (iconos, 3 columnas, acción real).
        // 2) Consola directa en el centro: se toca, aparece cursor y
        //    teclado, se escribe en la propia terminal y Enter ejecuta.
        // 3) Resto al final: aviso de acceso, Distribución y los módulos
        //    de Termux interno (apt, repos, Estilo, API, Boot/Tasker/
        //    Float/Widget y diagnóstico) sin sus botones Abrir/Añadir/
        //    Activar. Fuera Modo de asistencia, Nivel, Comandos, Progreso,
        //    Iniciar instalación, Estado de paquetes, Comandos manuales,
        //    IA en espera/pregunta y el apartado Termux interno.
        // v1.5.0: fuera los botones de Sesiones. 018: cabecera
        // «Módulos» 3x2 con assets exactos sobre la consola.
        raiz.addView(seccionModulos(e));

        raiz.addView(Omega.seccion(e.ctx, "TERMINAL", "toca y escribe · Enter ejecuta", null));
        e.zonaConsola = Ui.col(e.ctx);
        e.zonaConsola.addView(seccionTerminalCompartida(e));
        raiz.addView(e.zonaConsola);

        TextView aviso = Ui.tv(e.ctx, "⚠ " + accesoResumen(e), 12, C_AVISO, false);
        raiz.addView(Ui.tarjeta(e.ctx, aviso));
        // v1.8.0: Distribución y Termux interno dentro del diseño nuevo
        // como subpantallas; la consola y los módulos quedan en 018.
        View bloqueDistribucion = seccionDistribucion(e);
        raiz.addView(a.filaSub("Distribución", "Elige tu sistema Linux",
                "Terminal  ›  Distribución", () -> bloqueDistribucion));
        e.zonaTermuxInterno = Ui.col(e.ctx);
        raiz.addView(a.filaSub("Termux interno", "apt, repos, Estilo, API y diagnóstico",
                "Terminal  ›  Termux interno", () -> e.zonaTermuxInterno));
        refrescarTermuxInterno(e);

        aplicarModo(e);
        imprimir(e, TermuxInterno.usarInterno(e.ctx)
                ? "FreeLLMAPI Terminal — Termux interno (bash del bootstrap)\n"
                        + "$ pkg update · $ pkg install git curl python · "
                        + "$ termux-battery-status\n"
                : "FreeLLMAPI Terminal — /system/bin/sh\n");
        imprimir(e, "Toca la consola y escribe directamente; Enter ejecuta. «ayuda» lista comandos; "
                + "«usar ia», «usar manual» o «usar automática» cambian cómo se interpreta.\n");
        imprimirPrompt(e);

        e.scrollRaiz = Ui.scroll(e.ctx, raiz);
        return e.scrollRaiz;
    }

    private static View cabecera(Estado e) {
        LinearLayout fila = Ui.row(e.ctx);
        fila.addView(Omega.icono(e.ctx, ">_", Omega.CIAN, 58));
        LinearLayout textos = Ui.col(e.ctx);
        textos.setPadding(Ui.dp(e.ctx, 10), 0, 0, 0);
        textos.addView(Ui.tv(e.ctx, "TERMINAL", 26, Tema.texto, true));
        LinearLayout filaMarca = Ui.row(e.ctx);
        filaMarca.addView(Omega.textoDegradado(e.ctx, "FreeLLMAPI", 21));
        textos.addView(filaMarca);
        textos.addView(Ui.tv(e.ctx,
                TermuxInterno.instalado(e.ctx)
                        ? "Termux completo dentro de FreeLLMAPI · Sin aplicaciones extras"
                        : "Entorno Linux en tu Android · sandbox real /system/bin/sh, sin root requerido",
                12, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout colCab = Ui.col(e.ctx);
        colCab.addView(fila);
        // Chips de la imagen Terminal futurista, con estado real.
        LinearLayout chips = Ui.row(e.ctx);
        boolean enLinea = TermuxInterno.instalado(e.ctx);
        chips.addView(Omega.chipEstado(e.ctx,
                enLinea ? "● En línea" : "○ Sin bootstrap", enLinea));
        TextView chipTermux = Omega.chipEstado(e.ctx, "</> Termux interno", enLinea);
        LinearLayout.LayoutParams lpT = Ui.lp(-2, -2);
        lpT.setMargins(Ui.dp(e.ctx, 6), 0, 0, 0);
        chipTermux.setLayoutParams(lpT);
        chips.addView(chipTermux);
        View esp = new View(e.ctx);
        chips.addView(esp, new LinearLayout.LayoutParams(0, -2, 1f));
        chips.addView(Omega.chipEstado(e.ctx, Ui.version(e.ctx), true));
        colCab.addView(chips);
        return colCab;
    }

    /** Accesos directos a las 4 organizaciones (32, 33, 34 y 35). */


    private static void scrollA(Estado e, View destino) {
        if (e.scrollRaiz == null || destino == null) return;
        e.scrollRaiz.post(() -> {
            int y = 0;
            View v = destino;
            while (v != null && v != e.scrollRaiz.getChildAt(0)) {
                y += v.getTop();
                v = v.getParent() instanceof View ? (View) v.getParent() : null;
            }
            e.scrollRaiz.smoothScrollTo(0, Math.max(0, y - Ui.dp(e.ctx, 8)));
        });
    }

    private static LinearLayout tarjetaCol(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.setBackground(Tema.tarjeta());
        int pad = Ui.dp(e.ctx, 12);
        col.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2);
        lp.setMargins(0, Ui.dp(e.ctx, 4), 0, Ui.dp(e.ctx, 8));
        col.setLayoutParams(lp);
        return col;
    }

    /** Completa la última fila de una rejilla de 3 con huecos invisibles
     *  del mismo peso, para que ninguna tarjeta salga más ancha. */
    private static void completarFila(Estado e, LinearLayout fila, int elementos) {
        int resto = elementos % 3;
        if (resto == 0) return;
        for (int h = resto; h < 3; h++) fila.addView(Ui.hueco(e.ctx));
    }

    private static TextView centrado(Estado e, String texto, float sp, int color, boolean negrita) {
        TextView t = Ui.tv(e.ctx, texto, sp, color, negrita);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    // ------------------------------------------------------------------ 32: instalador

    private static View seccionDistribucion(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.seccion(e.ctx, "Distribución", "Elige tu sistema", null));
        LinearLayout tarjeta = tarjetaCol(e);
        tarjeta.addView(Ui.tv(e.ctx,
                "Toca una distribución: las que tienen rootfs ARM64 oficial "
                        + "verificado se descargan de verdad (peso real bajo el "
                        + "nombre, progreso 0-100 reanudable). ACTIVO solo si está "
                        + "descargada y seleccionada; Termux activo con su bootstrap.",
                12, Tema.tenue, false));
        tarjeta.addView(Ui.tv(e.ctx,
                "⚠ Ejecutar/login de rootfs sigue PRÓXIMAMENTE (lanzador proot "
                        + "sin verificar dentro de FreeLLMAPI) y las distros sin "
                        + "rootfs oficial verificable lo dicen con su motivo exacto.",
                12, C_AVISO, false));
        tarjeta.addView(Ui.espacio(e.ctx, 8));
        e.zonaDistros = Ui.col(e.ctx);
        tarjeta.addView(e.zonaDistros);
        e.zonaDetalleDistro = Ui.col(e.ctx);
        tarjeta.addView(e.zonaDetalleDistro);
        col.addView(tarjeta);
        refrescarDistros(e);
        return col;
    }

    private static String nombreNivel(String nivel) {
        if ("minimo".equals(nivel)) return "Mínimo";
        if ("completo".equals(nivel)) return "Completo";
        return "Normal";
    }

    private static String tamanoNivel(Estado e, Distro d) {
        if ("minimo".equals(e.nivelSel)) return d.min;
        if ("completo".equals(e.nivelSel)) return d.completo;
        return d.normal;
    }

    private static void cargarSelecciones(Estado e) {
        try {
            JSONArray p = Prefs.getArr(Prefs.K_TERMINAL_PAQUETES_SEL);
            if (p == null) {
                for (String[] paq : PAQUETES) e.paquetesSel.add(paq[0]);
            } else {
                for (int i = 0; i < p.length(); i++) e.paquetesSel.add(p.optString(i));
            }
            JSONArray c = Prefs.getArr(Prefs.K_TERMINAL_COMANDOS_SEL);
            if (c != null) for (int i = 0; i < c.length(); i++) e.comandosSel.add(c.optString(i));
            JSONArray custom = Prefs.getArr(Prefs.K_TERMINAL_COMANDOS_CUSTOM);
            if (custom != null) {
                for (int i = 0; i < custom.length(); i++) e.comandosCustom.add(custom.optString(i));
            }
        } catch (Exception ignored) {
            // selección corrupta: se empieza de cero
        }
    }

    private static void guardarSelecciones(Estado e) {
        JSONArray p = new JSONArray();
        for (String s : e.paquetesSel) p.put(s);
        Prefs.putArr(Prefs.K_TERMINAL_PAQUETES_SEL, p);
        JSONArray c = new JSONArray();
        for (String s : e.comandosSel) c.put(s);
        Prefs.putArr(Prefs.K_TERMINAL_COMANDOS_SEL, c);
        JSONArray custom = new JSONArray();
        for (String s : e.comandosCustom) custom.put(s);
        Prefs.putArr(Prefs.K_TERMINAL_COMANDOS_CUSTOM, custom);
    }

    // ------------------------------------------------------------------ 33: IA + Terminal

    /** Paneles de modo retirados en v1.4.9; la IA responde en la consola. */
    private static void refrescarPanelModo(Estado e) { }

    private static boolean motorConectado() {
        return "ACTIVO".equals(MotorService.estado);
    }

    private static String modeloTexto(Estado e) {
        String m = modelo(e);
        return m == null || m.trim().isEmpty() ? "auto (vía motor)" : m;
    }

    // ------------------------------------------------------------------ terminal compartida

    private static int alturaConsola(Estado e) {
        int alto = e.ctx.getResources().getDisplayMetrics().heightPixels;
        return Math.max(Ui.dp(e.ctx, 420), (int) (alto * 0.72));
    }

    private static View seccionTerminalCompartida(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        LinearLayout tarjeta = tarjetaCol(e);
        // Contorno futurista cian de la terminal a pantalla completa.
        android.graphics.drawable.GradientDrawable contorno =
                new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                        new int[]{0xE6050818, 0xE60A1226, 0xE6050818});
        contorno.setCornerRadius(Ui.dp(e.ctx, 16));
        contorno.setStroke(Ui.dp(e.ctx, 2), Omega.CIAN);
        tarjeta.setBackground(contorno);
        LinearLayout filaCab = Ui.row(e.ctx);
        TextView tituloConsola = Ui.tv(e.ctx, "🔴 🟡 🟢  ~/freellmapi — bash",
                13, Tema.texto, true);
        tituloConsola.setSingleLine(true);
        tituloConsola.setEllipsize(android.text.TextUtils.TruncateAt.END);
        filaCab.addView(tituloConsola, new LinearLayout.LayoutParams(0, -2, 1f));
        e.textoTerminalCabecera = Ui.tv(e.ctx, "", 11, C_ACENTO, false);
        e.textoTerminalCabecera.setTypeface(Typeface.MONOSPACE);
        e.textoTerminalCabecera.setSingleLine(true);
        e.textoTerminalCabecera.setEllipsize(android.text.TextUtils.TruncateAt.END);
        e.textoTerminalCabecera.setPadding(Ui.dp(e.ctx, 6), 0, Ui.dp(e.ctx, 6), 0);
        filaCab.addView(e.textoTerminalCabecera, new LinearLayout.LayoutParams(0, -2, 1f));
        e.chipEnVivo = Omega.chipEstado(e.ctx, "EN VIVO", false);
        filaCab.addView(e.chipEnVivo);
        Button btnMenu = Ui.btn(e.ctx, "Menú", false, v -> mostrarMenuTerminal(e));
        btnMenu.setTextSize(12);
        btnMenu.setPadding(Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 6), Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 6));
        filaCab.addView(btnMenu);
        Button btnCopiarConsola = Ui.btn(e.ctx, "Copiar salida", false, v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    e.ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText(
                        "terminal", e.salida.getText().toString()));
                Ui.toast(e.ctx, "Salida copiada");
            }
        });
        btnCopiarConsola.setTextSize(12);
        filaCab.addView(btnCopiarConsola);
        Button btnExpandirConsola = Ui.btn(e.ctx, "⛶", false, v -> {
            e.consolaExpandida = !e.consolaExpandida;
            e.scrollSalida.setLayoutParams(Ui.lp(-1, e.consolaExpandida
                    ? alturaConsola(e) : Ui.dp(e.ctx, 320)));
        });
        btnExpandirConsola.setTextSize(12);
        filaCab.addView(btnExpandirConsola);
        tarjeta.addView(filaCab);

        // Consola directa (v1.4.9): la salida es editable; al tocarla
        // aparece el cursor al final y el teclado, se escribe sobre la
        // propia terminal y Enter ejecuta la línea. Sin campo aparte ni
        // botones Ejecutar/Llamar IA/Limpiar/Detener: «clear» limpia,
        // CTRL de las teclas extra detiene y «ia: …» pide a la IA.
        EditText consola = new EditText(e.ctx);
        consola.setTextSize(13);
        consola.setTextColor(C_TEXTO);
        consola.setHintTextColor(C_TEXTO);
        consola.setTypeface(Typeface.MONOSPACE);
        consola.setPadding(Ui.dp(e.ctx, 10), Ui.dp(e.ctx, 10), Ui.dp(e.ctx, 10), Ui.dp(e.ctx, 10));
        consola.setBackgroundColor(C_FONDO_TERM);
        consola.setGravity(Gravity.TOP | Gravity.START);
        consola.setSingleLine(false);
        consola.setHorizontallyScrolling(false);
        consola.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        consola.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NONE);
        consola.setCursorVisible(true);
        e.salida = consola;
        e.entrada = consola;
        TermuxEstilo.aplicar(e.salida);
        consola.setOnClickListener(v -> enfocarConsola(e));
        consola.setOnFocusChangeListener((v, tiene) -> {
            if (tiene) consola.setSelection(consola.getText().length());
        });
        consola.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != android.view.KeyEvent.ACTION_DOWN) return false;
            if (keyCode == android.view.KeyEvent.KEYCODE_ENTER
                    || keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER) {
                enterConsola(e);
                return true;
            }
            // No borrar el prompt ni la salida anterior.
            if (keyCode == android.view.KeyEvent.KEYCODE_DEL
                    && consola.getSelectionStart() <= e.inicioLinea) return true;
            if (consola.getSelectionStart() < e.inicioLinea)
                consola.setSelection(consola.getText().length());
            return false;
        });
        // Teclados que insertan el salto como texto en vez de tecla Enter.
        consola.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence t, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable t) {
                if (e.imprimiendo || t.length() == 0) return;
                if (t.charAt(t.length() - 1) == '\n'
                        && consola.getSelectionStart() == t.length()) {
                    e.imprimiendo = true;
                    t.delete(t.length() - 1, t.length());
                    e.imprimiendo = false;
                    enterConsola(e);
                }
            }
        });
        e.scrollSalida = Ui.scroll(e.ctx, e.salida);
        e.scrollSalida.setNestedScrollingEnabled(false);
        // Pantalla completa: la consola ocupa casi todo el alto útil.
        e.consolaExpandida = true;
        e.scrollSalida.setLayoutParams(Ui.lp(-1, alturaConsola(e)));
        tarjeta.addView(e.scrollSalida);
        if (TermuxEstilo.teclasExtra()) {
            tarjeta.addView(teclasExtraConsola(e));
        }
        col.addView(tarjeta);

        e.zonaPropuesta = Ui.col(e.ctx);
        col.addView(e.zonaPropuesta);
        return col;
    }



    /**
     * Módulos Termux (v1.5.0): 6 iconos en 3 columnas que funcionan
     * por sí mismos al tocarlos, sin lanzar a otro apartado.
     * Paquetes y Repositorios ya no se muestran: eran tarjetas para
     * apt/pkg y sources.list, que se usan por la propia terminal.
     */
    private static View seccionModulos(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.seccion(e.ctx, "Módulos", "Terminal", null));
        boolean boot = Prefs.getBool(Prefs.K_TERMUX_BOOT_ACTIVO, true);
        boolean tasker = Prefs.getBool(Prefs.K_TERMUX_TASKER_ACTIVO, true);
        boolean api = Prefs.getBool(Prefs.K_TERMUX_API_ACTIVO, false)
                && TermuxApi.activo();
        // 018 Terminal: rejilla 3x2 exacta de la imagen (asset, nombre
        // y subtítulo tal cual); la acción es la directa ya existente
        // (accionModulo) y el estado real de API/Boot/Tasker se marca
        // con el tile seleccionado, sin duplicar función.
        String[][] modulos = {
                {"asset_ter_estilo", "Estilo", "tema · fuente"},
                {"asset_ter_api", "API", "keys · endpoints"},
                {"asset_ter_boot", "Boot", "inicio auto"},
                {"asset_ter_tasker", "Tasker", "automatiza"},
                {"asset_ter_float", "Float", "ventana flotante"},
                {"asset_ter_widget", "Widget", "acceso rápido"}};
        boolean[] activos = {false, api, boot, tasker, false, false};
        int[] acentosTer = {Omega.VIOLETA, Omega.CIAN, Omega.VIOLETA,
                Omega.CIAN, Omega.VIOLETA, Omega.CIAN};
        for (int f = 0; f < 2; f++) {
            LinearLayout fila = e.act.filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                final String nombreModulo = modulos[i][1];
                fila.addView(e.act.tileClon(modulos[i][0], modulos[i][1],
                        modulos[i][2], acentosTer[i], activos[i],
                        v -> accionModulo(e, nombreModulo), 146, 54, false));
            }
            col.addView(fila);
        }
        return col;
    }

    private static void accionModulo(Estado e, String nombre) {
        switch (nombre) {
            case "Estilo": {
                // 074 Estilo clonada; el selector real va debajo.
                e.act.mostrar(vistaEstiloClon(e.act), "Estilo");
                break;
            }
            case "API": {
                // 075 API clonada; servidor y API interna reales debajo.
                e.act.mostrar(vistaApiClon(e.act), "API");
                break;
            }
            case "Boot": {
                // 076 Boot clonada; inicio automático real dentro.
                e.act.mostrar(vistaBootClon(e.act), "Boot");
                break;
            }
            case "Tasker": {
                // 077 Tasker clonada; integración real dentro.
                e.act.mostrar(vistaTaskerClon(e.act), "Tasker");
                break;
            }
            case "Float": {
                // 078 Float clonada; ventana flotante real dentro.
                e.act.mostrar(vistaFloatClon(e.act), "Float");
                break;
            }
            case "Widget": {
                // 079 Widget clonada; fijar widget real dentro.
                e.act.mostrar(vistaWidgetClon(e.act), "Widget");
                break;
            }
            default:
                break;
        }
    }

    // ------------------------------------------------------------------
    // 074-076 clonadas: organización tal cual imagen sobre el módulo
    // real existente, conservado debajo. Datos reales; lo que no tiene
    // capacidad real lleva PRÓXIMAMENTE rojo bajo el nombre y motivo.
    // Atrás ventana por ventana a Terminal (pila de MainActivity).
    // ------------------------------------------------------------------

    private static View.OnClickListener proxTer(final Context c,
            final String motivo) {
        return new View.OnClickListener() {
            public void onClick(View v) {
                Ui.toast(c, "PRÓXIMAMENTE: " + motivo);
            }
        };
    }

    private static LinearLayout tituloClonTer(final MainActivity a,
            String titulo) {
        Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        Button atras = Ui.btn(c, "← Volver a Terminal",
                new View.OnClickListener() {
                    public void onClick(View v) { a.irA("terminal"); }
                });
        atras.setLayoutParams(Ui.lp(-2, -2));
        col.addView(atras);
        TextView migas = Ui.tv(c, "Más  ›  Terminal  ›  " + titulo, 13,
                Omega.CIAN, true);
        migas.setPadding(Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 4), Ui.dp(c, 2));
        col.addView(migas);
        TextView t = Ui.tv(c, titulo, 30, Tema.texto, true);
        t.setPadding(Ui.dp(c, 4), 0, Ui.dp(c, 4), Ui.dp(c, 6));
        col.addView(t);
        return col;
    }

    private static View filaClonTer(Context c, String asset, String nombre,
            String sub, boolean prox, String derecha,
            View.OnClickListener accion) {
        LinearLayout fila = Ui.row(c);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setBackground(Clon.cristal(c, Clon.CIAN, 18f, false));
        fila.setPadding(Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 12), Ui.dp(c, 8));
        if (Clon.hayAsset(c, asset)) fila.addView(Clon.asset(c, asset, 64));
        LinearLayout textos = Ui.col(c);
        textos.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 8), 0);
        textos.addView(Ui.tv(c, nombre, 17, Tema.texto, true));
        if (prox) {
            TextView p = Omega.proximamente(c);
            p.setGravity(Gravity.START);
            textos.addView(p);
        }
        if (sub != null) textos.addView(Ui.tv(c, sub, 12, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        fila.addView(Ui.tv(c, derecha != null ? derecha : "›", 15,
                derecha != null ? Tema.exito : Omega.CIAN, true));
        LinearLayout.LayoutParams lp = Ui.lp(-1, Ui.dp(c, prox ? 104 : 92));
        lp.setMargins(Ui.dp(c, 2), Ui.dp(c, 5), Ui.dp(c, 2), Ui.dp(c, 5));
        fila.setLayoutParams(lp);
        fila.setOnClickListener(accion);
        Clon.animarPresion(fila);
        return fila;
    }

    private static View botonGrandeTer(Context c, String texto,
            View.OnClickListener accion) {
        Button b = Ui.btn(c, texto, true, accion);
        b.setTextSize(17);
        b.setBackground(Clon.botonRelleno(c, Clon.CIAN, Clon.VIOLETA, 18f));
        LinearLayout.LayoutParams lp = Ui.lp(-1, Ui.dp(c, 64));
        lp.setMargins(Ui.dp(c, 2), Ui.dp(c, 10), Ui.dp(c, 2), Ui.dp(c, 10));
        b.setLayoutParams(lp);
        Clon.animarPresion(b);
        return b;
    }

    private static LinearLayout raizClonTer(final MainActivity a,
            String titulo) {
        Tema.cargar(a.ctx());
        Diseno.aplicarApartado("terminal");
        Diseno.aplicarApartado("terminal:"
                + titulo.toLowerCase(Locale.ROOT));
        LinearLayout raiz = Ui.col(a.ctx());
        int pad = Ui.dp(a.ctx(), 16);
        raiz.setPadding(pad, pad, pad, pad);
        raiz.addView(tituloClonTer(a, titulo));
        return raiz;
    }

    /** 074 Estilo clonada: vista previa real + 5 filas exactas sobre el
     *  selector real de TermuxEstilo conservado debajo. Sin «zsh /
     *  Neon Cyber» fijos de la imagen: shell, tema y fuente reales. */
    private static View vistaEstiloClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = raizClonTer(a, "Estilo");
        final Runnable refrescar = new Runnable() {
            public void run() { a.mostrar(vistaEstiloClon(a), "Estilo"); }
        };
        String abi = Build.SUPPORTED_ABIS != null
                && Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "no comprobable";
        LinearLayout previa = Ui.col(c);
        LinearLayout cabPrevia = Ui.row(c);
        cabPrevia.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, "asset_testilo_previa")) {
            cabPrevia.addView(Clon.asset(c, "asset_testilo_previa", 36));
        }
        TextView tituloPrevia = Ui.tv(c, "● ● ●   Vista previa — "
                + (TermuxInterno.instalado(c)
                        ? "bash (bootstrap interno)" : "/system/bin/sh"),
                13, Tema.tenue, true);
        tituloPrevia.setPadding(Ui.dp(c, 10), 0, 0, 0);
        cabPrevia.addView(tituloPrevia);
        previa.addView(cabPrevia);
        TextView consola = Ui.tv(c, "~ $ neofetch\n"
                + "OS: Android " + Build.VERSION.RELEASE + " " + abi + "\n"
                + "Shell: " + (TermuxInterno.instalado(c)
                        ? "bash del bootstrap interno" : "/system/bin/sh") + "\n"
                + "FreeLLMAPI " + Ui.version(c) + "\n"
                + "✓ Tema: "
                + TermuxEstilo.nombreVisible(TermuxEstilo.colorActual())
                + " · Fuente: "
                + TermuxEstilo.nombreVisible(TermuxEstilo.fuenteActual())
                + " " + TermuxEstilo.tamanoFuente() + " sp",
                TermuxEstilo.tamanoFuente(), TermuxEstilo.texto(), false);
        consola.setTypeface(TermuxEstilo.fuente(c));
        consola.setBackgroundColor(TermuxEstilo.fondo());
        consola.setPadding(Ui.dp(c, 12), Ui.dp(c, 12),
                Ui.dp(c, 12), Ui.dp(c, 12));
        previa.addView(consola);
        root.addView(Ui.tarjeta(c, previa));
        root.addView(filaClonTer(c, "asset_testilo_colores", "Colores",
                "Tema y paleta de la terminal · actual: "
                        + TermuxEstilo.nombreVisible(
                                TermuxEstilo.colorActual()),
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        // 080 Colores clonada; selector real dentro.
                        a.mostrar(vistaColoresClon(a), "Colores");
                    }
                }));
        root.addView(filaClonTer(c, "asset_testilo_fuentes", "Fuentes",
                "Tipo y tamaño de letra · actual: "
                        + TermuxEstilo.nombreVisible(
                                TermuxEstilo.fuenteActual()),
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        // 081 Fuentes clonada; selector real dentro.
                        a.mostrar(vistaFuentesClon(a), "Fuentes");
                    }
                }));
        root.addView(filaClonTer(c, "asset_testilo_fondo", "Fondo",
                "Imagen y transparencia · fondo sólido del esquema en Colores",
                true, null,
                proxTer(c, "imagen de fondo y transparencia de la consola no conectadas; el fondo sólido real lo fija el esquema de Colores")));
        root.addView(filaClonTer(c, "asset_testilo_cursor", "Cursor",
                "Forma y parpadeo del cursor · teclas extra: "
                        + (TermuxEstilo.teclasExtra() ? "sí" : "no"),
                true, null,
                proxTer(c, "forma y parpadeo del cursor no conectados; las teclas extra reales se cambian en el selector de abajo")));
        root.addView(filaClonTer(c, "asset_testilo_tamano",
                "Tamaño de texto",
                "Escala de la consola · tocar para subir (9-24 sp)",
                false, TermuxEstilo.tamanoFuente() + " sp",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        int t = TermuxEstilo.tamanoFuente() + 1;
                        if (t > 24) t = 9;
                        Prefs.putInt(Prefs.K_TERMUX_ESTILO_FUENTE_PX, t);
                        refrescar.run();
                    }
                }));
        // Módulo real conservado debajo íntegro.
        root.addView(Ui.tarjeta(c,
                TermuxEstilo.crearSelector(c, refrescar)));
        a.envolverViejo(root, 7, "Selector de estilo", "Colores y fuentes reales de Termux", "Más  ›  Terminal  ›  Estilo  ›  Selector");
        return Ui.scroll(c, root);
    }

    /** Alterna la API interna termux-* real (antes acción directa del
     *  tile API; ahora módulo conservado debajo de 075). */
    private static void alternarApiInterna(final MainActivity a) {
        Context c = a.ctx();
        boolean activar = !Prefs.getBool(Prefs.K_TERMUX_API_ACTIVO, false);
        Prefs.putBool(Prefs.K_TERMUX_API_ACTIVO, activar);
        if (activar) {
            TermuxApi.iniciar(c);
            TermuxApi.generarScripts(c);
            String[] permisos = {
                    android.Manifest.permission.POST_NOTIFICATIONS,
                    android.Manifest.permission.CAMERA,
                    android.Manifest.permission.RECORD_AUDIO,
                    android.Manifest.permission.ACCESS_FINE_LOCATION};
            List<String> faltan = new ArrayList<>();
            for (String p : permisos) {
                if (a.checkSelfPermission(p)
                        != android.content.pm.PackageManager
                                .PERMISSION_GRANTED) {
                    faltan.add(p);
                }
            }
            if (!faltan.isEmpty()) {
                a.requestPermissions(faltan.toArray(new String[0]), 51);
            }
            Ui.toast(c, "API interna activada: "
                    + String.join(", ", TermuxApi.COMANDOS));
        } else {
            Ui.toast(c, "API interna desactivada");
        }
        a.mostrar(vistaApiClon(a), "API");
    }

    /** 075 API clonada: 6 filas + Copiar endpoint exactos sobre el
     *  servidor real y la API interna conservados debajo. Sin
     *  «127.0.0.1:8080 / Activo / 128» fijos de la imagen: endpoint,
     *  puerto y estado son los reales del motor (3001). */
    private static View vistaApiClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = raizClonTer(a, "API");
        final boolean activo = "ACTIVO".equals(MotorService.estado);
        View.OnClickListener copiarEndpoint = new View.OnClickListener() {
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager)
                        c.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText(
                            "endpoint", Red.ENDPOINT_V1));
                    Ui.toast(c, "Endpoint copiado: " + Red.ENDPOINT_V1);
                }
            }
        };
        root.addView(filaClonTer(c, "asset_tapi_endpoint",
                "Endpoint local",
                "Dirección del servidor en el teléfono",
                false, Red.BASE_MOTOR, copiarEndpoint));
        root.addView(filaClonTer(c, "asset_tapi_puerto", "Puerto",
                "Puerto de escucha del servicio · fijo en el motor",
                true, String.valueOf(Red.PUERTO_MOTOR),
                proxTer(c, "cambiar el puerto del motor no está conectado; el real es "
                        + Red.PUERTO_MOTOR)));
        root.addView(filaClonTer(c, "asset_tapi_clave", "Clave API",
                "Claves de proveedores en Claves · sin token local mostrado",
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) { a.irA("claves"); }
                }));
        root.addView(filaClonTer(c, "asset_tapi_estado",
                "Estado del servidor",
                "Activo o detenido · fase: " + MotorService.fase
                        + " · API interna termux-*: "
                        + (TermuxApi.activo() ? "activa" : "inactiva"),
                false, "● " + MotorService.estado,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        a.mostrar(vistaApiClon(a), "API");
                    }
                }));
        root.addView(filaClonTer(c, "asset_tapi_iniciar",
                "Iniciar / Detener",
                "Control del servicio API (motor local)",
                false, activo ? "● Activado" : "○ Desactivado",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (activo) {
                            Intent i = new Intent(c, MotorService.class)
                                    .setAction(MotorService.ACTION_STOP)
                                    .putExtra(MotorService.EXTRA_ORIGEN,
                                            "botón Detener de Terminal/API");
                            c.startService(i);
                            Ui.toast(c, "Deteniendo servidor…");
                        } else if ("INICIANDO".equals(MotorService.estado)) {
                            Ui.toast(c, "Cargando servidor: "
                                    + MotorService.fase);
                            return;
                        } else {
                            Prefs.put(Prefs.K_MOTOR_INICIO_MS, String.valueOf(
                                    System.currentTimeMillis()));
                            Intent i = new Intent(c, MotorService.class)
                                    .setAction(MotorService.ACTION_START);
                            if (Build.VERSION.SDK_INT >= 26) {
                                c.startForegroundService(i);
                            } else {
                                c.startService(i);
                            }
                            Ui.toast(c, "Iniciando servidor…");
                        }
                        MAIN.postDelayed(new Runnable() {
                            public void run() {
                                a.mostrar(vistaApiClon(a), "API");
                            }
                        }, 1500);
                    }
                }));
        root.addView(filaClonTer(c, "asset_tapi_registros", "Registros",
                "Peticiones y errores recientes en Registros",
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) { a.irA("registros"); }
                }));
        root.addView(botonGrandeTer(c, "Copiar endpoint", copiarEndpoint));
        root.addView(Ui.tv(c, "• FreeLLMAPI • " + Ui.version(c),
                12, Tema.tenue, false));
        // Módulo real conservado debajo íntegro.
        LinearLayout modulo = Ui.col(c);
        modulo.addView(Ui.tv(c, "API interna termux-*", 15, Tema.texto, true));
        modulo.addView(Ui.tv(c, "Comandos reales: "
                + String.join(", ", TermuxApi.COMANDOS)
                + "\nEstado: " + (Prefs.getBool(Prefs.K_TERMUX_API_ACTIVO,
                        false) && TermuxApi.activo()
                        ? "activada" : "desactivada"),
                12, Tema.tenue, false));
        Button btnApi = Ui.btn(c,
                Prefs.getBool(Prefs.K_TERMUX_API_ACTIVO, false)
                        ? "Desactivar API interna" : "Activar API interna",
                true, new View.OnClickListener() {
                    public void onClick(View v) { alternarApiInterna(a); }
                });
        btnApi.setLayoutParams(Ui.lp(-1, -2));
        modulo.addView(btnApi);
        modulo.addView(Ui.tv(c, MotorService.diagnostico(),
                12, Tema.tenue, false));
        root.addView(Ui.tarjeta(c, modulo));
        a.envolverViejo(root, 9, "Módulo API", "Servidor y API interna reales", "Más  ›  Terminal  ›  API  ›  Módulo");
        return Ui.scroll(c, root);
    }

    /** 076 Boot clonada: 5 filas + Probar arranque exactos sobre el
     *  Boot real conservado debajo. Inicio automático y probar son
     *  reales (scripts de ~/.termux/boot); sesión, retraso y aviso de
     *  fin no están conectados. */
    private static View vistaBootClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = raizClonTer(a, "Boot");
        final boolean boot = Prefs.getBool(Prefs.K_TERMUX_BOOT_ACTIVO, true);
        final boolean api = Prefs.getBool(Prefs.K_TERMUX_API_ACTIVO, false);
        File dirBoot = new File(new File(TermuxInterno.home(c), ".termux"),
                "boot");
        File[] scripts = dirBoot.listFiles();
        int total = 0, ejecutables = 0;
        StringBuilder nombres = new StringBuilder();
        if (scripts != null) {
            for (File s : scripts) {
                if (!s.isFile()) continue;
                total++;
                if (s.canExecute()) ejecutables++;
                if (nombres.length() > 0) nombres.append(", ");
                nombres.append(s.getName());
            }
        }
        File logBoot = new File(new File(TermuxInterno.home(c), ".termux"),
                "boot.log");
        root.addView(filaClonTer(c, "asset_tboot_inicio",
                "Inicio automático",
                "Arrancar la terminal al encender · " + ejecutables
                        + " script(s) ejecutable(s) en ~/.termux/boot",
                false, boot ? "● Activado" : "○ Desactivado",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        Prefs.putBool(Prefs.K_TERMUX_BOOT_ACTIVO, !boot);
                        Ui.toast(c, !boot
                                ? "Boot activado: ~/.termux/boot/ al arrancar"
                                : "Boot desactivado");
                        a.mostrar(vistaBootClon(a), "Boot");
                    }
                }));
        root.addView(filaClonTer(c, "asset_tboot_sesion",
                "Sesión al inicio",
                "Restaurar la última sesión · carpeta e historial sí persisten",
                true, null,
                proxTer(c, "restaurar la última sesión de consola al arrancar no está conectado; carpeta e historial reales sí persisten")));
        root.addView(filaClonTer(c, "asset_tboot_servicios",
                "Servicios al inicio",
                "API interna termux-* con el servicio de sesión al arrancar",
                false, api ? "● Activado" : "○ Desactivado",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        Prefs.putBool(Prefs.K_TERMUX_API_ACTIVO, !api);
                        if (!api) {
                            TermuxApi.iniciar(c);
                            TermuxApi.generarScripts(c);
                        }
                        Ui.toast(c, !api
                                ? "API interna activada al inicio"
                                : "API interna desactivada al inicio");
                        a.mostrar(vistaBootClon(a), "Boot");
                    }
                }));
        root.addView(filaClonTer(c, "asset_tboot_retraso",
                "Retraso de arranque",
                "Espera antes de iniciar · sin retraso configurable",
                true, "Sin retraso",
                proxTer(c, "retraso de arranque configurable no conectado; los scripts se ejecutan al recibir BOOT_COMPLETED")));
        root.addView(filaClonTer(c, "asset_tboot_notificacion",
                "Notificación",
                "Avisar cuando el arranque termine · notificación persistente del servicio sí existe",
                true, null,
                proxTer(c, "aviso al terminar el arranque no conectado; la notificación persistente real del servicio de sesión sí se muestra al arrancar")));
        root.addView(botonGrandeTer(c, "Probar arranque",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!boot) {
                            Ui.toast(c, "Boot desactivado: actívalo arriba para probar");
                            return;
                        }
                        if (!TermuxInterno.instalado(c)) {
                            Ui.toast(c, "Termux interno no instalado: no hay scripts que ejecutar");
                            return;
                        }
                        Intent servicio = new Intent(c,
                                TermuxSesionService.class);
                        servicio.setAction(TermuxSesionService.ACCION_BOOT);
                        try {
                            if (Build.VERSION.SDK_INT >= 26) {
                                c.startForegroundService(servicio);
                            } else {
                                c.startService(servicio);
                            }
                            Ui.toast(c, "Probando arranque: ejecutando scripts de ~/.termux/boot");
                        } catch (Exception ex) {
                            Ui.toast(c, "No se pudo probar: "
                                    + ex.getMessage());
                        }
                    }
                }));
        // Módulo real conservado debajo íntegro.
        LinearLayout modulo = Ui.col(c);
        modulo.addView(Ui.tv(c, "Boot interno real", 15, Tema.texto, true));
        modulo.addView(Ui.tv(c, "Scripts en ~/.termux/boot: " + total
                + " (" + ejecutables + " ejecutable(s))"
                + (nombres.length() > 0 ? "\n" + nombres : "")
                + "\nboot.log: " + (logBoot.isFile()
                        ? logBoot.length() + " bytes" : "sin registro aún")
                + "\nTermux interno: " + (TermuxInterno.instalado(c)
                        ? "instalado" : "sin instalar"),
                12, Tema.tenue, false));
        root.addView(Ui.tarjeta(c, modulo));
        a.envolverViejo(root, 7, "Módulo Boot", "Inicio automático real", "Más  ›  Terminal  ›  Boot  ›  Módulo");
        return Ui.scroll(c, root);
    }

    // ------------------------------------------------------------------
    // 077-080 clonadas: organización tal cual imagen sobre el módulo
    // real existente, conservado debajo. Datos reales; lo que no tiene
    // capacidad real lleva PRÓXIMAMENTE rojo bajo el nombre y motivo.
    // Atrás ventana por ventana a Terminal (080 a Estilo).
    // ------------------------------------------------------------------

    private static LinearLayout raizClonTerMigas(final MainActivity a,
            String titulo, String migas, final String volverTitulo,
            final java.util.function.Supplier<View> volver) {
        Tema.cargar(a.ctx());
        Diseno.aplicarApartado("terminal");
        Diseno.aplicarApartado("terminal:"
                + titulo.toLowerCase(Locale.ROOT));
        LinearLayout raiz = Ui.col(a.ctx());
        int pad = Ui.dp(a.ctx(), 16);
        raiz.setPadding(pad, pad, pad, pad);
        Button atras = Ui.btn(a.ctx(), "← Volver a " + volverTitulo,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        a.mostrar(volver.get(), volverTitulo);
                    }
                });
        atras.setLayoutParams(Ui.lp(-2, -2));
        raiz.addView(atras);
        TextView m = Ui.tv(a.ctx(), migas, 13, Omega.CIAN, true);
        m.setPadding(Ui.dp(a.ctx(), 4), Ui.dp(a.ctx(), 8),
                Ui.dp(a.ctx(), 4), Ui.dp(a.ctx(), 2));
        raiz.addView(m);
        TextView t = Ui.tv(a.ctx(), titulo, 30, Tema.texto, true);
        t.setPadding(Ui.dp(a.ctx(), 4), 0, Ui.dp(a.ctx(), 4),
                Ui.dp(a.ctx(), 6));
        raiz.addView(t);
        return raiz;
    }

    private static void alternarMotorTer(final MainActivity a,
            final String pantalla,
            final java.util.function.Supplier<View> vista) {
        Context c = a.ctx();
        boolean activo = "ACTIVO".equals(MotorService.estado);
        if (activo) {
            Intent i = new Intent(c, MotorService.class)
                    .setAction(MotorService.ACTION_STOP)
                    .putExtra(MotorService.EXTRA_ORIGEN,
                            "botón Detener de Terminal/" + pantalla);
            c.startService(i);
            Ui.toast(c, "Deteniendo servidor…");
        } else if ("INICIANDO".equals(MotorService.estado)) {
            Ui.toast(c, "Cargando servidor: " + MotorService.fase);
            return;
        } else {
            Prefs.put(Prefs.K_MOTOR_INICIO_MS,
                    String.valueOf(System.currentTimeMillis()));
            Intent i = new Intent(c, MotorService.class)
                    .setAction(MotorService.ACTION_START);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
            Ui.toast(c, "Iniciando servidor…");
        }
        MAIN.postDelayed(new Runnable() {
            public void run() { a.mostrar(vista.get(), pantalla); }
        }, 1500);
    }

    /** 077 Tasker clonada: hero + 2x2 + Perfiles + Probar acción
     *  exactos sobre la integración real conservada debajo. Sin
     *  «localhost:8733 / v2.4.1 / 18 ms / 3 tareas» fijos: estado,
     *  puerto y versión reales; variables y perfiles sin conectar. */
    private static View vistaTaskerClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = raizClonTer(a, "Tasker");
        final boolean tasker = Prefs.getBool(
                Prefs.K_TERMUX_TASKER_ACTIVO, true);
        final boolean interno = TermuxInterno.instalado(c);
        root.addView(Ui.tv(c, (tasker ? "● Integración activa"
                        : "○ Integración desactivada")
                        + "   ·   " + Red.BASE_MOTOR
                        + "   ·   " + Ui.version(c),
                13, tasker ? Tema.exito : Tema.tenue, true));
        root.addView(filaClonTer(c, "asset_ttasker_hero",
                "Activar integración Tasker",
                "Permite comandos desde Tasker · estado: "
                        + (tasker ? "conectado" : "desactivado")
                        + " · Termux interno: "
                        + (interno ? "instalado" : "sin instalar"),
                false, tasker ? "● Activado" : "○ Desactivado",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        Prefs.putBool(Prefs.K_TERMUX_TASKER_ACTIVO, !tasker);
                        Ui.toast(c, !tasker
                                ? "Tasker activado (RUN_COMMAND y plugin Locale)"
                                : "Tasker desactivado: no ejecutará comandos");
                        a.mostrar(vistaTaskerClon(a), "Tasker");
                    }
                }));
        root.addView(filaClonTer(c, "asset_ttasker_ejecutar",
                "Ejecutar comando",
                "Envía acción a Termux · acción "
                        + TermuxTaskerReceiver.ACCION_RUN_COMMAND,
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) { a.irA("terminal"); }
                }));
        root.addView(filaClonTer(c, "asset_ttasker_iniciar",
                "Iniciar servidor",
                "Puerto " + Red.PUERTO_MOTOR + " · HTTP · estado: "
                        + MotorService.estado,
                false, "ACTIVO".equals(MotorService.estado)
                        ? "● Activado" : "○ Desactivado",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        alternarMotorTer(a, "Tasker",
                                () -> vistaTaskerClon(a));
                    }
                }));
        root.addView(filaClonTer(c, "asset_ttasker_detener",
                "Detener servidor",
                "Detiene el servicio local · fase: " + MotorService.fase,
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        alternarMotorTer(a, "Tasker",
                                () -> vistaTaskerClon(a));
                    }
                }));
        root.addView(filaClonTer(c, "asset_ttasker_variables",
                "Variables",
                "%FREELLMAPI_* · sin variables publicadas a Tasker",
                true, null,
                proxTer(c, "publicar variables %FREELLMAPI_* a Tasker no está conectado; la integración real es RUN_COMMAND y el plugin Locale")));
        root.addView(filaClonTer(c, "asset_ttasker_perfiles",
                "Perfiles y tareas",
                "Sincroniza acciones de Tasker · configuración Locale real en el módulo de abajo",
                true, null,
                proxTer(c, "sincronizar perfiles y tareas de Tasker no está conectado; sí existe el plugin Locale para configurar el comando desde Tasker")));
        root.addView(botonGrandeTer(c, "Probar acción",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!tasker) {
                            Ui.toast(c, "Tasker desactivado: actívalo arriba para probar");
                            return;
                        }
                        if (!interno) {
                            Ui.toast(c, "Termux interno no instalado: no hay comando que ejecutar");
                            return;
                        }
                        Intent servicio = new Intent(c,
                                TermuxSesionService.class);
                        servicio.setAction(
                                TermuxSesionService.ACCION_EJECUTAR);
                        servicio.putExtra(TermuxSesionService.EXTRA_COMANDO,
                                "echo FreeLLMAPI-Tasker-OK");
                        try {
                            if (Build.VERSION.SDK_INT >= 26) {
                                c.startForegroundService(servicio);
                            } else {
                                c.startService(servicio);
                            }
                            Ui.toast(c, "Probando acción: echo FreeLLMAPI-Tasker-OK en la sesión real");
                        } catch (Exception ex) {
                            Ui.toast(c, "No se pudo probar: "
                                    + ex.getMessage());
                        }
                    }
                }));
        // Módulo real conservado debajo íntegro.
        LinearLayout modulo = Ui.col(c);
        modulo.addView(Ui.tv(c, "Integración Tasker real", 15,
                Tema.texto, true));
        modulo.addView(Ui.tv(c, "Acción: "
                + TermuxTaskerReceiver.ACCION_RUN_COMMAND
                + " (permiso com.dujani.freellmapi.permission.RUN_COMMAND)"
                + "\nPlugin Locale: TermuxTaskerActivity (EDIT_SETTING)"
                + "\nExtras: comando/command, en_segundo_plano/background"
                + "\nEstado: " + (tasker ? "activada" : "desactivada")
                + " · Termux interno: "
                + (interno ? "instalado" : "sin instalar"),
                12, Tema.tenue, false));
        root.addView(Ui.tarjeta(c, modulo));
        a.envolverViejo(root, 9, "Módulo Tasker", "Integración real con Tasker", "Más  ›  Terminal  ›  Tasker  ›  Módulo");
        return Ui.scroll(c, root);
    }

    private static void mostrarFlotanteTer(final MainActivity a) {
        Context c = a.ctx();
        if (!android.provider.Settings.canDrawOverlays(c)) {
            Ui.toast(c, "Concede «mostrar sobre otras apps» para Float");
            try {
                c.startActivity(new Intent(
                        android.provider.Settings
                                .ACTION_MANAGE_OVERLAY_PERMISSION,
                        android.net.Uri.parse("package:"
                                + c.getPackageName())));
            } catch (Exception ex) {
                Ui.toast(c, "No se pudo abrir el permiso: "
                        + ex.getMessage());
            }
        } else {
            c.startService(new Intent(c, TermuxFloatService.class));
            Ui.toast(c, "Ventana flotante activada");
        }
    }

    /** 078 Float clonada: vista previa real + activar + tamaño /
     *  transparencia / posición / siempre visible / minimizar +
     *  Mostrar flotante exactos sobre el Float real conservado
     *  debajo. Sin «75% / 65% / v2.4.1» fijos: permiso, shell y
     *  versión reales; ajustes de ventana sin conectar. */
    private static View vistaFloatClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = raizClonTer(a, "Float");
        final boolean permiso = android.provider.Settings
                .canDrawOverlays(c);
        final boolean interno = TermuxInterno.instalado(c);
        LinearLayout previa = Ui.col(c);
        LinearLayout cabPrevia = Ui.row(c);
        cabPrevia.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, "asset_tfloat_hero")) {
            cabPrevia.addView(Clon.asset(c, "asset_tfloat_hero", 36));
        }
        TextView tituloPrevia = Ui.tv(c, "Vista previa"
                + (permiso ? "   ● Permiso concedido"
                        : "   ○ Sin permiso de superposición"),
                13, permiso ? Tema.exito : Tema.tenue, true);
        tituloPrevia.setPadding(Ui.dp(c, 10), 0, 0, 0);
        cabPrevia.addView(tituloPrevia);
        previa.addView(cabPrevia);
        TextView consola = Ui.tv(c, "~/freellmapi — "
                + (interno ? "bash (bootstrap interno)" : "/system/bin/sh")
                + "\n~ $ pkg update -y\n"
                + (interno ? "Termux interno listo."
                        : "Instala el Termux interno en la app primero.")
                + "\nFreeLLMAPI " + Ui.version(c),
                TermuxEstilo.tamanoFuente(), TermuxEstilo.texto(), false);
        consola.setTypeface(TermuxEstilo.fuente(c));
        consola.setBackgroundColor(TermuxEstilo.fondo());
        consola.setPadding(Ui.dp(c, 12), Ui.dp(c, 12),
                Ui.dp(c, 12), Ui.dp(c, 12));
        previa.addView(consola);
        root.addView(Ui.tarjeta(c, previa));
        root.addView(filaClonTer(c, "asset_tfloat_activar",
                "Activar ventana flotante",
                "Muestra el terminal sobre otras apps · permiso: "
                        + (permiso ? "concedido" : "sin conceder"),
                false, permiso ? "● Activado" : "○ Desactivado",
                new View.OnClickListener() {
                    public void onClick(View v) { mostrarFlotanteTer(a); }
                }));
        root.addView(filaClonTer(c, "asset_tfloat_tamano",
                "Tamaño de la ventana",
                "Ajusta el ancho y alto del flotante · tamaño fijo del servicio",
                true, null,
                proxTer(c, "ajustar el tamaño de la ventana flotante no está conectado; el servicio real usa su tamaño fijo arrastrable")));
        root.addView(filaClonTer(c, "asset_tfloat_transparencia",
                "Transparencia",
                "Nivel de transparencia del cristal · fondo sólido del servicio",
                true, null,
                proxTer(c, "transparencia de la ventana flotante no conectada; el fondo real es sólido")));
        root.addView(filaClonTer(c, "asset_tfloat_posicion",
                "Posición",
                "Esquina de anclaje · se arrastra con el dedo",
                true, null,
                proxTer(c, "esquina de anclaje configurable no conectada; la ventana real se arrastra libremente")));
        root.addView(filaClonTer(c, "asset_tfloat_visible",
                "Siempre visible",
                "Sobre todas las apps · depende del permiso de superposición",
                true, permiso ? "● Permiso" : "○ Sin permiso",
                proxTer(c, "«siempre visible» configurable no conectado; con el permiso concedido la ventana real ya va sobre otras apps")));
        root.addView(filaClonTer(c, "asset_tfloat_minimizar",
                "Minimizar",
                "Botón flotante para contraer · cerrar con ✕ sí existe",
                true, null,
                proxTer(c, "minimizar/contraer la ventana no está conectado; el cierre real es el botón ✕ de la ventana")));
        root.addView(botonGrandeTer(c, "Mostrar flotante",
                new View.OnClickListener() {
                    public void onClick(View v) { mostrarFlotanteTer(a); }
                }));
        // Módulo real conservado debajo íntegro.
        LinearLayout modulo = Ui.col(c);
        modulo.addView(Ui.tv(c, "Float interno real", 15,
                Tema.texto, true));
        modulo.addView(Ui.tv(c, "Permiso de superposición: "
                + (permiso ? "concedido" : "sin conceder")
                + "\nTermux interno: "
                + (interno ? "instalado" : "sin instalar")
                + "\nMini-terminal arrastrable con bash del bootstrap"
                + " y cierre ✕ (TermuxFloatService).",
                12, Tema.tenue, false));
        root.addView(Ui.tarjeta(c, modulo));
        a.envolverViejo(root, 9, "Módulo Float", "Ventana flotante real", "Más  ›  Terminal  ›  Float  ›  Módulo");
        return Ui.scroll(c, root);
    }

    /** 079 Widget clonada: vista previa real + Añadir widget + 2x2
     *  + Actualizar exactos sobre el widget real conservado debajo.
     *  Sin «v2.4.1 / CPU 12% / RAM 38% / 42ms» fijos: estado del
     *  bootstrap, RAM y widgets colocados reales. */
    private static View vistaWidgetClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = raizClonTer(a, "Widget");
        final boolean interno = TermuxInterno.instalado(c);
        int colocados = 0;
        boolean pinSoportado = false;
        try {
            android.appwidget.AppWidgetManager awm =
                    android.appwidget.AppWidgetManager.getInstance(c);
            colocados = awm.getAppWidgetIds(
                    new android.content.ComponentName(
                            c, TermuxWidgetProvider.class)).length;
            pinSoportado = awm.isRequestPinAppWidgetSupported();
        } catch (Exception ignored) {}
        final int totalColocados = colocados;
        final boolean puedeFijar = pinSoportado;
        String ramTexto = "RAM no comprobable";
        try {
            android.app.ActivityManager am =
                    (android.app.ActivityManager)
                            c.getSystemService(Context.ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo mi =
                    new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            long usada = mi.totalMem - mi.availMem;
            int pct = mi.totalMem > 0
                    ? (int) Math.round(100.0 * usada / mi.totalMem) : 0;
            ramTexto = "RAM " + pct + "% ("
                    + (usada / (1024 * 1024)) + " MB de "
                    + (mi.totalMem / (1024 * 1024)) + " MB)";
        } catch (Exception ignored) {}
        LinearLayout previa = Ui.col(c);
        LinearLayout cabPrevia = Ui.row(c);
        cabPrevia.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, "asset_twidget_previa")) {
            cabPrevia.addView(Clon.asset(c, "asset_twidget_previa", 48));
        }
        TextView tituloPrevia = Ui.tv(c, "FreeLLMAPI TERMINAL\n"
                + (interno ? "● En línea · Termux interno ACTIVO"
                        : "○ Termux interno no instalado")
                + " · " + Ui.version(c) + "\n" + ramTexto
                + " · widgets colocados: " + totalColocados,
                13, Tema.texto, true);
        tituloPrevia.setPadding(Ui.dp(c, 10), 0, 0, 0);
        cabPrevia.addView(tituloPrevia);
        previa.addView(cabPrevia);
        root.addView(Ui.tarjeta(c, previa));
        root.addView(filaClonTer(c, "asset_twidget_anadir",
                "Añadir widget",
                "Coloca el panel en tu pantalla de inicio"
                        + (puedeFijar ? "" : " · tu launcher no permite fijarlo desde la app"),
                false, totalColocados + " colocado(s)",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        try {
                            android.appwidget.AppWidgetManager awm =
                                    android.appwidget.AppWidgetManager
                                            .getInstance(c);
                            android.content.ComponentName cn =
                                    new android.content.ComponentName(
                                            c, TermuxWidgetProvider.class);
                            if (awm.isRequestPinAppWidgetSupported()) {
                                awm.requestPinAppWidget(cn, null, null);
                                Ui.toast(c, "Confirma añadir el widget a la pantalla principal");
                            } else {
                                Ui.toast(c, "Tu launcher no permite fijar widgets desde la app; añádelo desde Widgets → FreeLLMAPI");
                            }
                        } catch (Exception ex) {
                            Ui.toast(c, "Widget: " + ex.getMessage());
                        }
                    }
                }));
        root.addView(filaClonTer(c, "asset_twidget_tamano",
                "Tamaño del widget",
                "Pequeño · Mediano · Grande · tamaño fijo del proveedor",
                true, null,
                proxTer(c, "elegir tamaño S/M/L no está conectado; el widget real se redimensiona desde el launcher si lo permite")));
        root.addView(filaClonTer(c, "asset_twidget_estilo",
                "Estilo",
                "Tema · Opacidad · Cristal · layout fijo del widget",
                true, null,
                proxTer(c, "estilo/opacidad del widget no conectados; el layout real es el de termux_widget.xml")));
        root.addView(filaClonTer(c, "asset_twidget_estado",
                "Mostrar estado",
                "CPU · RAM · Latencia · Terminal · estado del bootstrap sí se muestra",
                true, interno ? "● Activo" : "○ Inactivo",
                proxTer(c, "mostrar CPU/RAM/latencia en el widget no está conectado; el estado real del Termux interno sí se muestra")));
        root.addView(filaClonTer(c, "asset_twidget_acciones",
                "Acciones rápidas",
                "Ejecutar · Actualizar · Nueva sesión · Terminal y nueva sesión sí existen en el widget",
                true, null,
                proxTer(c, "acciones rápidas configurables no conectadas; el widget real abre Terminal y nueva sesión")));
        root.addView(filaClonTer(c, "asset_twidget_actualizar",
                "Actualizar",
                "Intervalo automático · se refresca al abrir sesión y en onUpdate",
                true, null,
                proxTer(c, "intervalo de actualización configurable no conectado; el refresco real es onUpdate del proveedor")));
        // Módulo real conservado debajo íntegro.
        LinearLayout modulo = Ui.col(c);
        modulo.addView(Ui.tv(c, "Widget interno real", 15,
                Tema.texto, true));
        modulo.addView(Ui.tv(c, "Widgets colocados: " + totalColocados
                + "\nFijar desde la app: "
                + (puedeFijar ? "soportado por tu launcher"
                        : "no soportado por tu launcher")
                + "\nEstado mostrado: "
                + (interno ? "● Termux interno ACTIVO"
                        : "○ Termux interno no instalado")
                + "\nAcciones reales: abrir Terminal y nueva sesión.",
                12, Tema.tenue, false));
        root.addView(Ui.tarjeta(c, modulo));
        a.envolverViejo(root, 8, "Módulo Widget", "Fijar widget real", "Más  ›  Terminal  ›  Widget  ›  Módulo");
        return Ui.scroll(c, root);
    }

    private static String hexTer(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    /** 080 Colores clonada: vista previa real + paleta + fondo /
     *  texto / acento / tema + Restablecer + Aplicar colores
     *  exactos sobre el selector real conservado debajo. Sin
     *  «pkg update 100% / CPU 12%» fijos: esquema, fondo, texto y
     *  acento reales de TermuxEstilo. */
    private static View vistaColoresClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = raizClonTerMigas(a, "Colores",
                "Más  ›  Terminal  ›  Estilo  ›  Colores", "Estilo",
                () -> vistaEstiloClon(a));
        final Runnable refrescar = new Runnable() {
            public void run() { a.mostrar(vistaColoresClon(a), "Colores"); }
        };
        LinearLayout previa = Ui.col(c);
        LinearLayout cabPrevia = Ui.row(c);
        cabPrevia.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, "asset_tcolores_paleta")) {
            cabPrevia.addView(Clon.asset(c, "asset_tcolores_paleta", 36));
        }
        TextView tituloPrevia = Ui.tv(c, "Vista previa — Terminal en vivo",
                13, Tema.tenue, true);
        tituloPrevia.setPadding(Ui.dp(c, 10), 0, 0, 0);
        cabPrevia.addView(tituloPrevia);
        previa.addView(cabPrevia);
        TextView consola = Ui.tv(c, "~/freellmapi — "
                + (TermuxInterno.instalado(c)
                        ? "bash (bootstrap interno)" : "/system/bin/sh")
                + "\n~ $ echo FreeLLMAPI\n"
                + "# Esquema: " + TermuxEstilo.nombreVisible(
                        TermuxEstilo.colorActual())
                + "\n# Fondo " + hexTer(TermuxEstilo.fondo())
                + " · Texto " + hexTer(TermuxEstilo.texto())
                + " · Acento " + hexTer(TermuxEstilo.acento())
                + "\n# Estilo personalizado aplicado",
                TermuxEstilo.tamanoFuente(), TermuxEstilo.texto(), false);
        consola.setTypeface(TermuxEstilo.fuente(c));
        consola.setBackgroundColor(TermuxEstilo.fondo());
        consola.setPadding(Ui.dp(c, 12), Ui.dp(c, 12),
                Ui.dp(c, 12), Ui.dp(c, 12));
        previa.addView(consola);
        root.addView(Ui.tarjeta(c, previa));
        // Paleta de la imagen: tocar abre el selector real completo.
        LinearLayout paleta = Ui.row(c);
        paleta.setGravity(Gravity.CENTER_VERTICAL);
        String[] orbes = {"asset_tcolores_cian", "asset_tcolores_verde",
                "asset_tcolores_azul", "asset_tcolores_morado",
                "asset_tcolores_naranja", "asset_tcolores_rosa"};
        for (String orbe : orbes) {
            if (Clon.hayAsset(c, orbe)) {
                View v = Clon.asset(c, orbe, 52);
                v.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View vv) {
                        TermuxEstilo.mostrarSelector(c, true, refrescar);
                    }
                });
                paleta.addView(v, new LinearLayout.LayoutParams(0, -2, 1f));
            }
        }
        LinearLayout tarjetaPaleta = Ui.col(c);
        tarjetaPaleta.addView(Ui.tv(c, "Paleta de colores · toca para elegir ("
                + (TermuxEstilo.COLORES_CATALOGO.length + 2)
                + " esquemas reales)", 13, Tema.texto, true));
        tarjetaPaleta.addView(paleta);
        root.addView(Ui.tarjeta(c, tarjetaPaleta));
        View.OnClickListener abrirColores = new View.OnClickListener() {
            public void onClick(View v) {
                TermuxEstilo.mostrarSelector(c, true, refrescar);
            }
        };
        root.addView(filaClonTer(c, "asset_tcolores_fondo",
                "Color de fondo",
                "Oscuro · Neón · actual " + hexTer(TermuxEstilo.fondo()),
                false, hexTer(TermuxEstilo.fondo()), abrirColores));
        root.addView(filaClonTer(c, "asset_tcolores_texto",
                "Color del texto",
                "Claro · Legible · actual " + hexTer(TermuxEstilo.texto()),
                false, hexTer(TermuxEstilo.texto()), abrirColores));
        root.addView(filaClonTer(c, "asset_tcolores_acento",
                "Color de acento",
                "Cian · Neón · actual " + hexTer(TermuxEstilo.acento()),
                false, hexTer(TermuxEstilo.acento()), abrirColores));
        root.addView(filaClonTer(c, "asset_tcolores_tema", "Tema",
                "Neon Oscuro · actual: " + TermuxEstilo.nombreVisible(
                        TermuxEstilo.colorActual()),
                false, null, abrirColores));
        root.addView(filaClonTer(c, "asset_tcolores_restablecer",
                "Restablecer",
                "Valores por defecto · FreeLLMAPI Neón propio",
                false, "Restablecer",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        Prefs.put(Prefs.K_TERMUX_ESTILO_COLOR,
                                TermuxEstilo.COLOR_PROPIO);
                        Prefs.putInt(Prefs.K_TERMUX_ESTILO_FONDO, 0xFF0A0E14);
                        Prefs.putInt(Prefs.K_TERMUX_ESTILO_TEXTO, 0xFFE6EDF3);
                        Prefs.putInt(Prefs.K_TERMUX_ESTILO_ACENTO, 0xFF00E5FF);
                        Ui.toast(c, "Colores restablecidos: FreeLLMAPI Neón");
                        refrescar.run();
                    }
                }));
        root.addView(botonGrandeTer(c, "Aplicar colores",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        Ui.toast(c, "Colores aplicados: "
                                + TermuxEstilo.nombreVisible(
                                        TermuxEstilo.colorActual())
                                + " · fondo " + hexTer(TermuxEstilo.fondo()));
                        refrescar.run();
                    }
                }));
        // Módulo real conservado debajo íntegro.
        root.addView(Ui.tarjeta(c,
                TermuxEstilo.crearSelector(c, refrescar)));
        a.envolverViejo(root, 9, "Selector de colores", "Esquemas reales descargables y aplicables", "Más  ›  Terminal  ›  Colores  ›  Selector");
        return Ui.scroll(c, root);
    }

    // ------------------------------------------------------------------
    // 081-084 clonadas: organización tal cual imagen sobre el módulo
    // real existente, conservado debajo. Datos reales; lo que no tiene
    // capacidad real lleva PRÓXIMAMENTE rojo bajo el nombre y motivo.
    // Atrás ventana por ventana (081 a Estilo; 082-084 a Terminal).
    // ------------------------------------------------------------------

    /** 081 Fuentes clonada: vista previa real + tamaño 10-22 sp +
     *  5 familias exactas + Aplicar/Restablecer sobre el selector
     *  real conservado debajo. Sin «14 sp / 5 fuentes» fijos: tamaño,
     *  fuente seleccionada y total del catálogo reales; las 5 familias
     *  existen en el catálogo termux-styling y se descargan/aplican
     *  de verdad con progreso 0-100. */
    private static View vistaFuentesClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = raizClonTerMigas(a, "Fuentes",
                "Más  ›  Terminal  ›  Estilo  ›  Fuentes", "Estilo",
                () -> vistaEstiloClon(a));
        final Runnable refrescar = new Runnable() {
            public void run() { a.mostrar(vistaFuentesClon(a), "Fuentes"); }
        };
        // Vista previa de la imagen con fuente/tamaño reales aplicados.
        LinearLayout previa = Ui.col(c);
        LinearLayout cabPrevia = Ui.row(c);
        cabPrevia.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, "asset_tfuentes_hero")) {
            cabPrevia.addView(Clon.asset(c, "asset_tfuentes_hero", 36));
        }
        TextView tituloPrevia = Ui.tv(c, "● ● ●   ~/freellmapi — "
                + (TermuxInterno.instalado(c)
                        ? "bash (bootstrap interno)" : "/system/bin/sh"),
                13, Tema.tenue, true);
        tituloPrevia.setPadding(Ui.dp(c, 10), 0, 0, 0);
        cabPrevia.addView(tituloPrevia);
        previa.addView(cabPrevia);
        TextView consola = Ui.tv(c, "~ $ apt update\n"
                + "Leyendo listas de paquetes… (vista previa)\n"
                + "FreeLLMAPI Terminal\n"
                + "AaBb 0123 !@#$% &*()\n"
                + "Fuente: " + TermuxEstilo.nombreVisible(
                        TermuxEstilo.fuenteActual())
                + " · " + TermuxEstilo.tamanoFuente() + " sp",
                TermuxEstilo.tamanoFuente(), TermuxEstilo.texto(), false);
        consola.setTypeface(TermuxEstilo.fuente(c));
        consola.setBackgroundColor(TermuxEstilo.fondo());
        consola.setPadding(Ui.dp(c, 12), Ui.dp(c, 12),
                Ui.dp(c, 12), Ui.dp(c, 12));
        previa.addView(consola);
        root.addView(Ui.tarjeta(c, previa));
        // Tamaño de fuente: slider real 10-22 sp de la imagen.
        LinearLayout tarjetaTamano = Ui.col(c);
        LinearLayout filaTamano = Ui.row(c);
        filaTamano.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, "asset_tfuentes_tamano")) {
            filaTamano.addView(Clon.asset(c, "asset_tfuentes_tamano", 64));
        }
        LinearLayout textosTamano = Ui.col(c);
        textosTamano.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 8), 0);
        textosTamano.addView(Ui.tv(c, "Tamaño de fuente", 17,
                Tema.texto, true));
        textosTamano.addView(Ui.tv(c,
                "Ajusta el tamaño del texto en la terminal", 12,
                Tema.tenue, false));
        filaTamano.addView(textosTamano,
                new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView chipTamano = Ui.tv(c,
                TermuxEstilo.tamanoFuente() + " sp", 16, Omega.CIAN, true);
        filaTamano.addView(chipTamano);
        tarjetaTamano.addView(filaTamano);
        android.widget.SeekBar slider = new android.widget.SeekBar(c);
        slider.setMin(10);
        slider.setMax(22);
        slider.setProgress(Math.max(10,
                Math.min(22, TermuxEstilo.tamanoFuente())));
        slider.setOnSeekBarChangeListener(
                new android.widget.SeekBar.OnSeekBarChangeListener() {
                    public void onProgressChanged(
                            android.widget.SeekBar s, int p, boolean usuario) {
                        chipTamano.setText(p + " sp");
                    }
                    public void onStartTrackingTouch(
                            android.widget.SeekBar s) { }
                    public void onStopTrackingTouch(
                            android.widget.SeekBar s) {
                        Prefs.putInt(Prefs.K_TERMUX_ESTILO_FUENTE_PX,
                                s.getProgress());
                        Ui.toast(c, "Tamaño de fuente: "
                                + s.getProgress() + " sp");
                        refrescar.run();
                    }
                });
        tarjetaTamano.addView(slider);
        LinearLayout filaEscala = Ui.row(c);
        filaEscala.addView(Ui.tv(c, "10   A", 12, Tema.tenue, false),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView escalaCentro = Ui.tv(c, "A", 14, Tema.tenue, false);
        escalaCentro.setGravity(Gravity.CENTER);
        filaEscala.addView(escalaCentro,
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView escalaFin = Ui.tv(c, "22", 12, Tema.tenue, false);
        escalaFin.setGravity(Gravity.END);
        filaEscala.addView(escalaFin,
                new LinearLayout.LayoutParams(0, -2, 1f));
        tarjetaTamano.addView(filaEscala);
        root.addView(Ui.tarjeta(c, tarjetaTamano));
        // Familias tipográficas exactas de la imagen.
        LinearLayout filaFamilias = Ui.row(c);
        filaFamilias.setGravity(Gravity.CENTER_VERTICAL);
        filaFamilias.addView(Ui.tv(c, "Familias tipográficas", 17,
                Tema.texto, true), new LinearLayout.LayoutParams(0, -2, 1f));
        filaFamilias.addView(Ui.tv(c, "5 de "
                + (TermuxEstilo.FUENTES_CATALOGO.length + 1) + " fuentes",
                13, Omega.CIAN, true));
        root.addView(filaFamilias);
        final ProgressBar barraFuente = new ProgressBar(c, null,
                android.R.attr.progressBarStyleHorizontal);
        barraFuente.setMax(100);
        barraFuente.setProgress(0);
        barraFuente.setVisibility(View.GONE);
        root.addView(barraFuente);
        final TextView estadoFuente = Ui.tv(c, "", 12, Tema.tenue, false);
        root.addView(estadoFuente);
        String[][] familias = {
                {"asset_tfuentes_jetbrains", "JetBrains-Mono", "pkg update"},
                {"asset_tfuentes_fira", "Fira-Code", "git status"},
                {"asset_tfuentes_roboto", "Roboto-Mono", "ls -la"},
                {"asset_tfuentes_ubuntu", "Ubuntu-Mono", "apt install"},
                {"asset_tfuentes_hack", "Hack", "whoami"}};
        for (String[] familia : familias) {
            final String archivo = familia[1];
            boolean seleccionada = archivo.equals(
                    TermuxEstilo.fuenteActual());
            root.addView(filaClonTer(c, familia[0],
                    TermuxEstilo.nombreVisible(archivo),
                    "AaBb 0123 ~/ $ " + familia[2]
                            + (seleccionada ? "\n✓ Seleccionada" : ""),
                    false, seleccionada ? "Aa ✓" : "Aa ○",
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            aplicarFuenteClon(c, archivo, barraFuente,
                                    estadoFuente, refrescar);
                        }
                    }));
        }
        // Aplicar / Restablecer exactos de la imagen, reales.
        LinearLayout filaBotones = Ui.row(c);
        filaBotones.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, "asset_tfuentes_aplicar")) {
            filaBotones.addView(Clon.asset(c, "asset_tfuentes_aplicar", 40));
        }
        Button btnAplicar = Ui.btn(c, "Aplicar", true,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        aplicarFuenteClon(c, TermuxEstilo.fuenteActual(),
                                barraFuente, estadoFuente, refrescar);
                    }
                });
        btnAplicar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaBotones.addView(btnAplicar);
        if (Clon.hayAsset(c, "asset_tfuentes_restablecer")) {
            filaBotones.addView(
                    Clon.asset(c, "asset_tfuentes_restablecer", 40));
        }
        Button btnRestablecer = Ui.btn(c, "Restablecer", false,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        Prefs.putInt(Prefs.K_TERMUX_ESTILO_FUENTE_PX, 13);
                        aplicarFuenteClon(c, TermuxEstilo.PREDETERMINADA,
                                barraFuente, estadoFuente, refrescar);
                    }
                });
        btnRestablecer.setLayoutParams(
                new LinearLayout.LayoutParams(0, -2, 1f));
        filaBotones.addView(btnRestablecer);
        root.addView(filaBotones);
        // Módulo real conservado debajo íntegro.
        root.addView(Ui.tarjeta(c,
                TermuxEstilo.crearSelector(c, refrescar)));
        a.envolverViejo(root, root.getChildCount() - 1, "Selector de fuentes", "Fuentes reales descargables y aplicables", "Más  ›  Terminal  ›  Fuentes  ›  Selector");
        return Ui.scroll(c, root);
    }

    /** Descarga/aplica una fuente real con progreso 0-100 sincronizado. */
    private static void aplicarFuenteClon(final Context c,
            final String archivo, final ProgressBar barra,
            final TextView estado, final Runnable refrescar) {
        barra.setVisibility(View.VISIBLE);
        barra.setProgress(0);
        estado.setText("0 % · Preparando "
                + TermuxEstilo.nombreVisible(archivo) + "…");
        TermuxEstilo.aplicarFuente(c, archivo,
                (pct, hechos, total, fase) -> MAIN.post(new Runnable() {
                    public void run() {
                        barra.setProgress(pct);
                        estado.setText(pct + " % · " + fase + " · "
                                + formatoBytes(hechos)
                                + (total > 0
                                        ? " de " + formatoBytes(total) : ""));
                    }
                }),
                new Runnable() {
                    public void run() {
                        barra.setProgress(100);
                        estado.setText("100 % · Aplicada: "
                                + TermuxEstilo.nombreVisible(archivo)
                                + " · " + TermuxEstilo.tamanoFuente()
                                + " sp");
                        Ui.toast(c, "Fuente aplicada: "
                                + TermuxEstilo.nombreVisible(archivo));
                        refrescar.run();
                    }
                },
                mensaje -> {
                    barra.setVisibility(View.GONE);
                    estado.setText("No se aplicó: " + mensaje
                            + ". Sin red no se finge; la fuente anterior sigue.");
                });
    }

    private static Distro distroPorId(String id) {
        for (Distro d : DISTROS) if (d.id.equals(id)) return d;
        return DISTROS[0];
    }

    /** Tile de la fila de 3 de 082-084 (asset + nombre + dato real). */
    private static View tileDistroClon(final Context c, String asset,
            String nombre, String dato, final String info) {
        LinearLayout tile = Ui.col(c);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setBackground(Clon.cristal(c, Clon.CIAN, 18f, false));
        tile.setPadding(Ui.dp(c, 6), Ui.dp(c, 10),
                Ui.dp(c, 6), Ui.dp(c, 10));
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2);
        lp.setMargins(Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3));
        tile.setLayoutParams(lp);
        if (Clon.hayAsset(c, asset)) tile.addView(Clon.asset(c, asset, 64));
        TextView n = Ui.tv(c, nombre, 14, Tema.texto, true);
        n.setGravity(Gravity.CENTER);
        tile.addView(n);
        TextView d = Ui.tv(c, dato, 12, Omega.CIAN, false);
        d.setGravity(Gravity.CENTER);
        tile.addView(d);
        tile.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { Ui.toast(c, info); }
        });
        Clon.animarPresion(tile);
        return tile;
    }

    /** 100 Diálogo Descargar distribución clonado: orbe + título +
     *  Mínima/Normal/Completa con radio + Progreso %/MB + barra
     *  0-100 + Cancelar/Descargar, sobre el diálogo real de cada
     *  distribución (opción 2, honesto: no desde cero ni 1:1).
     *  Datos reales: con rootfs ARM64 verificado la Mínima se
     *  descarga de verdad con progreso sincronizado y reanudable;
     *  Normal/Completa PRÓXIMAMENTE rojo (paquetes tras el primer
     *  login, peso no fijable); sin rootfs oficial todo el diálogo
     *  dice PRÓXIMAMENTE rojo con el motivo exacto y el progreso
     *  queda a 0 sin fingir descarga. */
    private static View construirDialogo100(final Estado e,
            final Distro d, final Runnable alCerrar,
            final Runnable alCambiar) {
        final Context c = e.ctx;
        File archivo = archivoDistro(e, d);
        final boolean descargada = archivo.isFile()
                && archivo.length() > 0;
        final boolean conUrl = d.url != null;
        final String nivelSel = Prefs.get(Prefs.K_TERMINAL_NIVEL,
                "normal");
        LinearLayout col = Ui.col(c);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        if (Clon.hayAsset(c, "asset_tdialogo100_descargar")) {
            col.addView(Clon.asset(c, "asset_tdialogo100_descargar",
                    96));
        }
        TextView titulo = Ui.tv(c, "Descargar distribución", 24,
                Tema.texto, true);
        titulo.setGravity(Gravity.CENTER);
        col.addView(titulo);
        TextView sub = Ui.tv(c, d.nombre
                + " · Elige el tamaño de la descarga.\n"
                + "Podrás pausar y reanudar.", 13, Tema.tenue, false);
        sub.setGravity(Gravity.CENTER);
        col.addView(sub);
        if (!conUrl) {
            TextView p = Omega.proximamente(c);
            p.setGravity(Gravity.CENTER);
            col.addView(p);
            TextView motivo = Ui.tv(c, "Motivo exacto: " + d.motivo
                    + ". No se apunta a una URL no oficial ni se "
                    + "finge la descarga.", 12, C_AVISO, false);
            motivo.setGravity(Gravity.CENTER);
            col.addView(motivo);
        } else {
            TextView fuente = Ui.tv(c,
                    "Fuente oficial ARM64 verificada · Mínima "
                            + formatoBytes(d.bytesMin) + " ("
                            + d.bytesMin + " bytes)",
                    11, Tema.tenue, false);
            fuente.setGravity(Gravity.CENTER);
            col.addView(fuente);
        }
        String[][] niveles = {
                {"minima", "Mínima", "Descarga ligera",
                        conUrl ? formatoBytes(d.bytesMin) + " real"
                                : d.min + " orientativo"},
                {"normal", "Normal", "Recomendada",
                        d.normal + " orientativo"},
                {"completo", "Completa", "Todas las herramientas",
                        d.completo + " orientativo"}};
        for (String[] nivel : niveles) {
            final String nivelId = nivel[0];
            boolean elegido = nivelId.equals(nivelSel)
                    || ("minimo".equals(nivelSel)
                            && "minima".equals(nivelId));
            boolean proxNivel = !conUrl
                    || !"minima".equals(nivelId);
            col.addView(filaClonTer(c, "asset_tdialogo100_"
                            + ("completo".equals(nivelId)
                                    ? "completa" : nivelId),
                    nivel[1], nivel[2] + " · " + nivel[3], proxNivel,
                    elegido ? "●" : "○",
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Prefs.put(Prefs.K_TERMINAL_NIVEL,
                                    nivelId);
                            if (proxNivel) {
                                Ui.toast(c, "PRÓXIMAMENTE: "
                                        + (!conUrl ? d.motivo
                                                : nivel[1] + " se forma "
                                                        + "instalando "
                                                        + "paquetes tras "
                                                        + "el primer login; "
                                                        + "su peso no es "
                                                        + "fijable antes"));
                            }
                            if (alCambiar != null) alCambiar.run();
                        }
                    }));
        }
        LinearLayout filaProgreso = Ui.row(c);
        filaProgreso.setGravity(Gravity.CENTER_VERTICAL);
        TextView etiqueta = Ui.tv(c, "Progreso", 14, Tema.tenue,
                false);
        filaProgreso.addView(etiqueta,
                new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView progreso = Ui.tv(c, descargada
                ? "100%  " + formatoBytes(archivo.length())
                : "0%  0 MB", 15, Omega.CIAN, true);
        filaProgreso.addView(progreso);
        col.addView(filaProgreso);
        final ProgressBar barra = new ProgressBar(c, null,
                android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        barra.setProgress(descargada ? 100 : 0);
        col.addView(barra);
        final TextView estado = Ui.tv(c, descargada
                ? "100 % · Rootfs descargado · login PRÓXIMAMENTE "
                        + "(lanzador proot sin verificar)"
                : conUrl ? "0 % · Esperando inicio de descarga…"
                : "0 % · Sin descarga: " + d.motivo,
                12, descargada ? C_EXITO : Tema.tenue, false);
        col.addView(estado);
        LinearLayout filaBotones = Ui.row(c);
        Button cancelar = Ui.btn(c, "Cancelar", false,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (e.descargandoId != null) {
                            e.cancelarDescarga = true;
                            if (e.conexionDescarga != null) {
                                e.conexionDescarga.disconnect();
                            }
                            Ui.toast(c, "Descarga cancelada; "
                                    + "parcial conservado para "
                                    + "reanudar");
                        }
                        if (alCerrar != null) alCerrar.run();
                    }
                });
        cancelar.setLayoutParams(
                new LinearLayout.LayoutParams(0, Ui.dp(c, 56), 1f));
        filaBotones.addView(cancelar);
        Button descargar = Ui.btn(c, "⬇  Descargar", true,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!conUrl) {
                            Ui.toast(c, "PRÓXIMAMENTE: " + d.motivo
                                    + ". No se apunta a una URL no "
                                    + "oficial ni se finge la "
                                    + "descarga");
                            return;
                        }
                        if (!"minima".equals(nivelSel)
                                && !"minimo".equals(nivelSel)) {
                            Ui.toast(c, "PRÓXIMAMENTE: ese nivel "
                                    + "se forma con paquetes tras "
                                    + "el primer login; toca Mínima "
                                    + "para descargar el rootfs real "
                                    + "de " + formatoBytes(d.bytesMin));
                            return;
                        }
                        e.distroSel = d.id;
                        Prefs.put(Prefs.K_TERMINAL_DISTRO, d.id);
                        e.distroProgresoId = d.id;
                        descargarDistro(e, d, barra, progreso,
                                estado);
                    }
                });
        descargar.setLayoutParams(
                new LinearLayout.LayoutParams(0, Ui.dp(c, 56), 1f));
        filaBotones.addView(descargar);
        col.addView(filaBotones);
        if (descargada) {
            col.addView(Ui.filaBotones(c,
                    Ui.btnProximamente(c, "Ejecutar (login)", true,
                            v -> explicarEjecucionDistro(e, d,
                                    archivo)),
                    Ui.btn(c, "🗑 Eliminar", false, v -> {
                        archivo.delete();
                        Prefs.put(Prefs.K_DISTRO_PREFIJO + d.id,
                                "");
                        Ui.toast(c, d.nombre + " eliminada");
                        if (alCerrar != null) alCerrar.run();
                        refrescarDistros(e);
                    })));
        }
        return col;
    }

    /** 100 como pantalla (captura CI y entrada terminal:descargar):
     *  migas Diálogos › Descargar distribución + consola + el
     *  diálogo 100 real de la distribución seleccionada. */
    private static View vistaDialogo100(final MainActivity a) {
        final Context c = a.ctx();
        final Distro d = distroPorId(Prefs.get(
                Prefs.K_TERMINAL_DISTRO, "manjaro"));
        LinearLayout root = raizClonTerMigas(a,
                "Descargar distribución",
                "Diálogos  ›  Descargar distribución", "Terminal",
                () -> crear(a, null));
        LinearLayout consola = Ui.col(c);
        consola.addView(Ui.tv(c, "● ● ●   /freellmapi — "
                + (TermuxInterno.instalado(c) ? "bash" : "sh"),
                12, Tema.tenue, true));
        consola.addView(Ui.tv(c, "~ $ pkg update -y\n"
                + "Distribución seleccionada: " + d.nombre + " · "
                + (d.url != null
                        ? "Mínima real " + formatoBytes(d.bytesMin)
                        : "PRÓXIMAMENTE · " + d.motivo),
                13, Tema.texto, false));
        root.addView(Ui.tarjeta(c, consola));
        Estado e = new Estado();
        e.act = a;
        e.ctx = c;
        e.distroSel = d.id;
        e.nivelSel = Prefs.get(Prefs.K_TERMINAL_NIVEL, "normal");
        root.addView(Ui.tarjeta(c, construirDialogo100(e, d,
                new Runnable() {
                    public void run() {
                        a.mostrar(crear(a, null), "Terminal");
                    }
                }, new Runnable() {
                    public void run() {
                        a.mostrar(vistaDialogo100(a),
                                "Descargar distribución");
                    }
                })));
        root.addView(Ui.tv(c, "Módulo real conservado", 15,
                Tema.texto, true));
        root.addView(seccionDistribucion(e));
        a.envolverViejo(root, root.getChildCount() - 2, "Distribuciones", "Elegir y descargar distribución", "Más  ›  Terminal  ›  Descargar  ›  Distribuciones");
        return Ui.scroll(c, root);
    }

    /** 097 Manjaro / 098 Artix / 099 NixOS clonadas, organización
     *  tal cual cada imagen sobre el módulo real conservado debajo
     *  (opción 2, honesto: no desde cero ni 1:1). 097: hero +
     *  consola pacman + tarjeta Descargar Manjaro con niveles.
     *  098/099: hero con Descargar/Detalles + rejilla 2x2
     *  (Tamaño/Paquetes/Inicio/Compatibilidad) + consola con
     *  progreso + Instalar grande. Sin rootfs ARM64 oficial
     *  verificable en las tres: PRÓXIMAMENTE rojo con el motivo
     *  exacto, progreso a 0 sin fingir, tamaños orientativos
     *  marcados y ACTIVO solo descargada/instalada + seleccionada
     *  (no se afirma «listo para instalar» ni «~180 MB» fijos). */
    private static View vistaDistro097(final MainActivity a,
            final String id) {
        final Context c = a.ctx();
        final Distro d = distroPorId(id);
        final String titulo = d.corto;
        final String subtitulo = "manjaro".equals(id)
                ? "Distribución Linux · Terminal"
                : "artix".equals(id) ? "Basada en Arch · sin systemd"
                : "Declarativa · reproducible";
        LinearLayout root = raizClonTerMigas(a, titulo,
                "Más  ›  Terminal  ›  Distribución  ›  " + titulo,
                "Terminal", () -> crear(a, null));
        final Runnable refrescar = new Runnable() {
            public void run() {
                a.mostrar(vistaDistro097(a, id), titulo);
            }
        };
        File archivoRootfs = new File(new File(c.getFilesDir(),
                "distros"), id + "-rootfs.tar.gz");
        boolean descargada = archivoRootfs.isFile()
                && archivoRootfs.length() > 0;
        boolean instalada = new File(new File(c.getFilesDir(),
                "distros"), id + "/rootfs").isDirectory();
        boolean seleccionada = id.equals(
                Prefs.get(Prefs.K_TERMINAL_DISTRO, "termux"));
        boolean activa = (instalada || descargada) && seleccionada;
        String abi = Build.SUPPORTED_ABIS != null
                && Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "no comprobable";
        String prefijo = "asset_t" + id + "_";
        String estadoReal = activa ? "● ACTIVO"
                : instalada ? "● Instalada"
                : descargada ? "⬇ Descargada" : "○ No instalada";
        // Hero exacto: icono + nombre + subtítulo + estado.
        LinearLayout hero = Ui.row(c);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, prefijo + "hero")) {
            hero.addView(Clon.asset(c, prefijo + "hero", 96));
        }
        LinearLayout textosHero = Ui.col(c);
        textosHero.setPadding(Ui.dp(c, 14), 0, 0, 0);
        textosHero.addView(Ui.tv(c, d.nombre, 26, Tema.texto, true));
        TextView proxHero = Omega.proximamente(c);
        proxHero.setGravity(Gravity.START);
        textosHero.addView(proxHero);
        textosHero.addView(Ui.tv(c, subtitulo, 14, Tema.tenue,
                false));
        textosHero.addView(Ui.tv(c, estadoReal, 14,
                activa || instalada || descargada
                        ? C_EXITO : C_PELIGRO, true));
        textosHero.addView(Ui.tv(c, "Motivo: " + d.motivo, 11,
                Tema.tenue, false));
        hero.addView(textosHero,
                new LinearLayout.LayoutParams(0, -2, 1f));
        root.addView(Ui.tarjeta(c, hero));
        if ("manjaro".equals(id)) {
            // Consola exacta con estado real.
            LinearLayout consola = Ui.col(c);
            consola.addView(Ui.tv(c, "● ● ●   /manjaro — "
                    + (instalada || descargada ? "rootfs presente"
                            : "sin rootfs"), 12, Tema.tenue, true));
            consola.addView(Ui.tv(c, "~ $\npacman -Syu\n"
                    + "PRÓXIMAMENTE · " + d.motivo + "\n"
                    + "Tamaños orientativos: Mínima " + d.min
                    + " · Normal " + d.normal + " · Completa "
                    + d.completo, 13, Tema.texto, false));
            root.addView(Ui.tarjeta(c, consola));
            // Tarjeta Descargar Manjaro exacta con niveles.
            LinearLayout tarjeta = Ui.col(c);
            LinearLayout cab = Ui.row(c);
            cab.setGravity(Gravity.CENTER_VERTICAL);
            if (Clon.hayAsset(c, prefijo + "descargar")) {
                cab.addView(Clon.asset(c, prefijo + "descargar",
                        56));
            }
            LinearLayout textosCab = Ui.col(c);
            textosCab.setPadding(Ui.dp(c, 12), 0, 0, 0);
            textosCab.addView(Ui.tv(c, "Descargar Manjaro", 20,
                    Tema.texto, true));
            textosCab.addView(Ui.tv(c,
                    "Elige el tamaño de la instalación", 13,
                    Tema.tenue, false));
            cab.addView(textosCab,
                    new LinearLayout.LayoutParams(0, -2, 1f));
            tarjeta.addView(cab);
            final String nivelSel = Prefs.get(
                    Prefs.K_TERMINAL_NIVEL, "normal");
            String[][] niveles = {
                    {"minima", "Mínima",
                            "Solo lo esencial para empezar", d.min},
                    {"normal", "Normal", "Herramientas recomendadas",
                            d.normal},
                    {"completo", "Completa",
                            "Todo el entorno y utilidades",
                            d.completo}};
            for (String[] nivel : niveles) {
                final String nivelId = nivel[0];
                boolean elegido = nivelId.equals(nivelSel)
                        || ("minimo".equals(nivelSel)
                                && "minima".equals(nivelId));
                tarjeta.addView(filaClonTer(c, prefijo
                                + ("completo".equals(nivelId)
                                        ? "completa" : nivelId),
                        nivel[1], nivel[2] + " · " + nivel[3]
                                + " orientativo", true,
                        elegido ? "●" : "○",
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                Prefs.put(Prefs.K_TERMINAL_NIVEL,
                                        nivelId);
                                Ui.toast(c, "PRÓXIMAMENTE: "
                                        + d.motivo);
                                refrescar.run();
                            }
                        }));
            }
            TextView nota = Ui.tv(c, "↻  Descarga reanudable · "
                    + "Progreso de 0 a 100 % cuando haya rootfs "
                    + "oficial verificable", 12, Tema.tenue, false);
            nota.setGravity(Gravity.CENTER);
            tarjeta.addView(nota);
            final ProgressBar barra = new ProgressBar(c, null,
                    android.R.attr.progressBarStyleHorizontal);
            barra.setMax(100);
            barra.setProgress(descargada || instalada ? 100 : 0);
            tarjeta.addView(barra);
            tarjeta.addView(Ui.tv(c, descargada || instalada
                    ? "100 % · Rootfs presente · login "
                            + "PRÓXIMAMENTE (proot)"
                    : "0 % · Sin descargar: " + d.motivo,
                    12, Tema.tenue, false));
            LinearLayout filaBotones = Ui.row(c);
            Button cancelar = Ui.btn(c, "Cancelar", false,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            a.mostrar(crear(a, null), "Terminal");
                        }
                    });
            cancelar.setLayoutParams(new LinearLayout.LayoutParams(
                    0, Ui.dp(c, 56), 1f));
            filaBotones.addView(cancelar);
            Button descargar = Ui.btn(c, "⬇  Descargar", true,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "PRÓXIMAMENTE: " + d.motivo
                                    + ". No se apunta a una URL no "
                                    + "oficial ni se finge la "
                                    + "descarga");
                        }
                    });
            descargar.setLayoutParams(new LinearLayout.LayoutParams(
                    0, Ui.dp(c, 56), 1f));
            filaBotones.addView(descargar);
            tarjeta.addView(filaBotones);
            root.addView(Ui.tarjeta(c, tarjeta));
        } else {
            // Descargar / Detalles exactos del hero.
            LinearLayout filaHero = Ui.row(c);
            Button btnDescargar = Ui.btn(c, "⬇  Descargar", true,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "PRÓXIMAMENTE: " + d.motivo
                                    + ". No se apunta a una URL no "
                                    + "oficial ni se finge la "
                                    + "descarga");
                        }
                    });
            btnDescargar.setLayoutParams(
                    new LinearLayout.LayoutParams(0, Ui.dp(c, 56),
                            1.2f));
            filaHero.addView(btnDescargar);
            Button btnDetalles = Ui.btn(c, "ⓘ  Detalles", false,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.dialogo(c).setTitle(d.nombre)
                                    .setMessage(d.desc + "\n\nEstado: "
                                            + estadoReal
                                            + "\nABI real: " + abi
                                            + "\nTamaños orientativos: "
                                            + "Mínima " + d.min
                                            + " · Normal " + d.normal
                                            + " · Completa "
                                            + d.completo
                                            + "\n\nPRÓXIMAMENTE: "
                                            + d.motivo)
                                    .setPositiveButton("Entendido",
                                            null)
                                    .show();
                        }
                    });
            btnDetalles.setLayoutParams(
                    new LinearLayout.LayoutParams(0, Ui.dp(c, 56),
                            1f));
            filaHero.addView(btnDetalles);
            root.addView(filaHero);
            // Rejilla 2x2 exacta.
            String[][] tiles = "artix".equals(id)
                    ? new String[][]{
                            {"tamano", "Tamaño",
                                    "Mínima · Normal · Completa"},
                            {"paquetes", "Paquetes", "pacman"},
                            {"inicio", "Inicio", "proot · OpenRC"},
                            {"compatibilidad", "Compatibilidad",
                                    "ARM64"}}
                    : new String[][]{
                            {"tamano", "Tamaño",
                                    "Mínima · Normal · Completa"},
                            {"paquetes", "Paquetes", "nix · flakes"},
                            {"inicio", "Inicio", "proot · sin root"},
                            {"compatibilidad", "Compatibilidad",
                                    "ARM64"}};
            for (int i = 0; i < tiles.length; i += 2) {
                LinearLayout fila = Ui.row(c);
                for (int j = i; j < i + 2; j++) {
                    String info = "compatibilidad".equals(tiles[j][0])
                            ? "ABI real de este dispositivo: " + abi
                                    + "; " + d.motivo
                            : "tamano".equals(tiles[j][0])
                            ? "Tamaños orientativos: Mínima " + d.min
                                    + " · Normal " + d.normal
                                    + " · Completa " + d.completo
                            : "PRÓXIMAMENTE: " + tiles[j][1] + " de "
                                    + titulo + " exige el rootfs; "
                                    + d.motivo;
                    fila.addView(tileDistroClon(c,
                            prefijo + tiles[j][0], tiles[j][1],
                            tiles[j][2], info),
                            new LinearLayout.LayoutParams(0, -2, 1f));
                }
                root.addView(fila);
            }
            // Consola exacta con progreso real a 0.
            LinearLayout consola = Ui.col(c);
            consola.addView(Ui.tv(c, "● ● ●   " + id + " — "
                    + (instalada || descargada ? "rootfs presente"
                            : "sin rootfs"), 12, Tema.tenue, true));
            consola.addView(Ui.tv(c, "~ $ "
                    + ("artix".equals(id) ? "pacman -Syu"
                            : "nix profile install")
                    + "\n" + (descargada || instalada
                            ? "Rootfs presente · login PRÓXIMAMENTE "
                                    + "(proot)"
                            : "Esperando instalación… "
                                    + "PRÓXIMAMENTE · " + d.motivo),
                    13, Tema.texto, false));
            final ProgressBar barra = new ProgressBar(c, null,
                    android.R.attr.progressBarStyleHorizontal);
            barra.setMax(100);
            barra.setProgress(descargada || instalada ? 100 : 0);
            consola.addView(barra);
            consola.addView(Ui.tv(c, descargada || instalada
                    ? "100 % · Rootfs presente"
                    : "0 % · Sin descargar · proot-distro",
                    12, Tema.tenue, false));
            root.addView(Ui.tarjeta(c, consola));
            // Instalar <distro> grande exacto.
            root.addView(botonGrandeTer(c, "⬇  Instalar " + titulo,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "PRÓXIMAMENTE: " + d.motivo
                                    + ". No se apunta a una URL no "
                                    + "oficial ni se finge la "
                                    + "instalación");
                        }
                    }));
            if ("nixos".equals(id)) {
                TextView nota = Ui.tv(c, "Requiere conexión · "
                        + "tamaños orientativos Mínima " + d.min
                        + " · Normal " + d.normal, 12, Tema.tenue,
                        false);
                nota.setGravity(Gravity.CENTER);
                root.addView(nota);
            }
        }
        // Módulo real conservado debajo íntegro.
        root.addView(Ui.tv(c, "Módulo real conservado", 15,
                Tema.texto, true));
        Estado e = new Estado();
        e.act = a;
        e.ctx = c;
        e.distroSel = id;
        e.nivelSel = Prefs.get(Prefs.K_TERMINAL_NIVEL, "normal");
        root.addView(seccionDistribucion(e));
        a.envolverViejo(root, root.getChildCount() - 2, "Distribuciones", "Elegir y descargar distribución", "Más  ›  Terminal  ›  Distribución  ›  Lista");
        return Ui.scroll(c, root);
    }

    /** 093 Pentoo / 094 openSUSE / 095 Void / 096 Gentoo clonadas:
     *  hero + 3 tiles + Detalles (4 filas) + progreso +
     *  Descargar/Abrir terminal + consola, sobre el módulo real
     *  conservado debajo (opción 2, honesto: no desde cero ni 1:1).
     *  Sin «v1.5.0» fijo: estado, ABI y bytes reales. Void/Gentoo
     *  descargan su rootfs ARM64 verificado con progreso 0-100
     *  sincronizado y reanudable (tar.xz verificado, sin fingir
     *  instalado); Pentoo/openSUSE sin rootfs ARM64 oficial
     *  verificable: PRÓXIMAMENTE rojo con el motivo exacto. ACTIVO
     *  solo descargada/instalada + seleccionada. */
    private static View vistaDistro093(final MainActivity a,
            final String id) {
        final Context c = a.ctx();
        final Distro d = distroPorId(id);
        final boolean conUrl = d.url != null;
        final boolean prox = !conUrl;
        final String titulo = d.corto;
        final String subtitulo = "pentoo".equals(id)
                ? "Distribución de pentesting basada en Gentoo"
                : "opensuse".equals(id)
                        ? "Sistema estable y potente con YaST"
                : "void".equals(id) ? "Ligera y rápida, sin systemd"
                : "Compilada desde código fuente, a tu medida";
        final String insignia = "pentoo".equals(id) ? "Pentesting"
                : "opensuse".equals(id) ? "Estable"
                : "void".equals(id) ? "Ligera" : "Avanzada";
        LinearLayout root = raizClonTerMigas(a, titulo,
                "Más  ›  Terminal  ›  Distribución  ›  " + titulo,
                "Terminal", () -> crear(a, null));
        final Runnable refrescar = new Runnable() {
            public void run() { a.mostrar(vistaDistro093(a, id), titulo); }
        };
        File archivoRootfs = new File(new File(c.getFilesDir(), "distros"),
                id + "-rootfs.tar.gz");
        File parcial = new File(archivoRootfs.getParentFile(),
                archivoRootfs.getName() + ".part");
        boolean descargada = archivoRootfs.isFile()
                && archivoRootfs.length() > 0;
        boolean instalada = new File(new File(c.getFilesDir(), "distros"),
                id + "/rootfs").isDirectory();
        boolean seleccionada = id.equals(
                Prefs.get(Prefs.K_TERMINAL_DISTRO, "termux"));
        boolean activa = (instalada || descargada) && seleccionada;
        int pctReal = descargada || instalada ? 100
                : conUrl && parcial.isFile() && d.bytesMin > 0
                        ? (int) Math.min(99,
                                parcial.length() * 100 / d.bytesMin)
                        : 0;
        String abi = Build.SUPPORTED_ABIS != null
                && Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "no comprobable";
        String prefijo = "asset_t" + id + "_";
        String estadoReal = activa ? "● ACTIVO"
                : instalada ? "● Instalada"
                : descargada ? "⬇ Descargada" : "○ No instalada";
        // Hero exacto: icono + nombre + subtítulo + insignia + estado.
        LinearLayout hero = Ui.row(c);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, prefijo + "hero")) {
            hero.addView(Clon.asset(c, prefijo + "hero", 96));
        }
        LinearLayout textosHero = Ui.col(c);
        textosHero.setPadding(Ui.dp(c, 14), 0, 0, 0);
        textosHero.addView(Ui.tv(c, d.nombre, 26, Tema.texto, true));
        if (prox) {
            TextView proxHero = Omega.proximamente(c);
            proxHero.setGravity(Gravity.START);
            textosHero.addView(proxHero);
        }
        textosHero.addView(Ui.tv(c, subtitulo, 14, Tema.tenue, false));
        textosHero.addView(Ui.tv(c, insignia + "  ·  " + estadoReal,
                14, activa || instalada || descargada
                        ? C_EXITO : C_AVISO, true));
        textosHero.addView(Ui.tv(c, conUrl
                        ? "Rootfs ARM64 verificado · "
                                + formatoBytes(d.bytesMin) + " ("
                                + d.bytesMin + " bytes)"
                        : "Motivo: " + d.motivo,
                11, Tema.tenue, false));
        hero.addView(textosHero, new LinearLayout.LayoutParams(0, -2, 1f));
        root.addView(Ui.tarjeta(c, hero));
        // 3 tiles exactos de cada imagen.
        String[][] tiles = "pentoo".equals(id)
                ? new String[][]{{"base", "Base", "Gentoo"},
                        {"paquetes", "Paquetes", "Portage"},
                        {"arm64", "ARM64", "Compatible"}}
                : "opensuse".equals(id)
                ? new String[][]{{"edicion", "Edición", "Tumbleweed"},
                        {"paquetes", "Paquetes", "Zypper"},
                        {"arm64", "ARM64", "Compatible"}}
                : "void".equals(id)
                ? new String[][]{{"init", "Init", "runit"},
                        {"paquetes", "Paquetes", "XBPS"},
                        {"arm64", "ARM64", "Compatible"}}
                : new String[][]{{"sistema", "Sistema", "Portage"},
                        {"paquetes", "Paquetes", "emerge"},
                        {"arm64", "ARM64", "Compatible"}};
        LinearLayout filaTiles = Ui.row(c);
        for (String[] tile : tiles) {
            String info = "arm64".equals(tile[0])
                    ? "ABI real de este dispositivo: " + abi
                    : prox ? "PRÓXIMAMENTE: " + tile[1] + " de " + titulo
                            + " exige " + d.motivo
                    : "PRÓXIMAMENTE: " + tile[1] + " de " + titulo
                            + " exige login del rootfs (lanzador proot "
                            + "sin verificar)";
            filaTiles.addView(tileDistroClon(c, prefijo + tile[0],
                    tile[1], tile[2], info),
                    new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(filaTiles);
        // Detalles exactos: 4 filas con valores reales.
        root.addView(Ui.tv(c, "Detalles", 18, Tema.texto, true));
        String[][] detalles = "pentoo".equals(id)
                ? new String[][]{{"gestor", "Gestor de paquetes", "emerge"},
                        {"herramientas", "Herramientas",
                                "Auditoría y seguridad"},
                        {"estado", "Estado", estadoReal},
                        {"descargar", "Tamaño de descarga",
                                "Ver al descargar"}}
                : "opensuse".equals(id)
                ? new String[][]{{"gestor", "Gestor de paquetes",
                                "zypper · RPM"},
                        {"administracion", "Administración", "YaST"},
                        {"estado", "Estado", estadoReal},
                        {"descargar", "Tamaño de descarga",
                                "Ver al descargar"}}
                : "void".equals(id)
                ? new String[][]{{"gestor", "Gestor de paquetes",
                                "xbps-install"},
                        {"biblioteca", "Biblioteca C", "glibc · musl"},
                        {"estado", "Estado", estadoReal},
                        {"descargar", "Tamaño de descarga",
                                formatoBytes(d.bytesMin) + " ("
                                        + d.bytesMin + " bytes)"}}
                : new String[][]{{"gestor", "Gestor de paquetes",
                                "emerge · Portage"},
                        {"personalizacion", "Personalización", "USE flags"},
                        {"estado", "Estado", estadoReal},
                        {"descargar", "Tamaño de descarga",
                                formatoBytes(d.bytesMin) + " ("
                                        + d.bytesMin + " bytes)"}};
        LinearLayout tarjetaDetalles = Ui.col(c);
        for (String[] fila : detalles) {
            LinearLayout r = Ui.row(c);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
            if (Clon.hayAsset(c, prefijo + fila[0])) {
                r.addView(Clon.asset(c, prefijo + fila[0], 44));
            }
            TextView etiqueta = Ui.tv(c, fila[1], 15, Tema.texto, true);
            etiqueta.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 8), 0);
            r.addView(etiqueta, new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(Ui.tv(c, fila[2], 13,
                    "estado".equals(fila[0])
                            && !(activa || instalada || descargada)
                            ? C_AVISO : Tema.tenue, false));
            tarjetaDetalles.addView(r);
        }
        root.addView(Ui.tarjeta(c, tarjetaDetalles));
        // Progreso real 0-100 sincronizado.
        final ProgressBar barra = new ProgressBar(c, null,
                android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        barra.setProgress(pctReal);
        root.addView(barra);
        final TextView estadoDescarga = Ui.tv(c, descargada
                        ? "100 % · Rootfs descargado y verificado · "
                                + formatoBytes(archivoRootfs.length())
                                + " · login PRÓXIMAMENTE (proot)"
                        : instalada
                                ? "100 % · Rootfs instalado · login "
                                        + "PRÓXIMAMENTE (proot)"
                        : conUrl && parcial.isFile()
                                ? pctReal + " % · Parcial conservado: "
                                        + formatoBytes(parcial.length())
                                        + " de " + formatoBytes(d.bytesMin)
                                        + " · reanudable"
                        : conUrl ? "0 % · Sin descargar"
                        : "0 % · Sin descargar: " + d.motivo,
                12, descargada || instalada ? C_EXITO : Tema.tenue, false);
        root.addView(estadoDescarga);
        // Descargar + Abrir terminal exactos.
        LinearLayout filaBotones = Ui.row(c);
        Button btnDescargar = Ui.btn(c, "⬇  Descargar", true,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (prox) {
                            Ui.toast(c, "PRÓXIMAMENTE: " + d.motivo
                                    + ". No se apunta a una URL no "
                                    + "oficial ni se finge la descarga");
                            return;
                        }
                        if (descargada || instalada) {
                            Prefs.put(Prefs.K_TERMINAL_DISTRO, id);
                            Ui.toast(c, titulo + " ACTIVO · login "
                                    + "PRÓXIMAMENTE: lanzador proot sin "
                                    + "verificar dentro de FreeLLMAPI");
                            refrescar.run();
                            return;
                        }
                        Prefs.put(Prefs.K_TERMINAL_DISTRO, id);
                        Estado e = new Estado();
                        e.act = a;
                        e.ctx = c;
                        e.distroSel = id;
                        descargarDistro(e, d, barra, estadoDescarga,
                                estadoDescarga);
                    }
                });
        btnDescargar.setLayoutParams(
                new LinearLayout.LayoutParams(0, Ui.dp(c, 60), 1.4f));
        filaBotones.addView(btnDescargar);
        Button btnTerminal = Ui.btn(c, ">_  Abrir terminal", false,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        a.mostrar(crear(a, null), "Terminal");
                    }
                });
        btnTerminal.setLayoutParams(
                new LinearLayout.LayoutParams(0, Ui.dp(c, 60), 1f));
        filaBotones.addView(btnTerminal);
        root.addView(filaBotones);
        // Consola exacta con estado real, sin «Listo» fingido si no
        // hay rootfs verificable.
        LinearLayout consola = Ui.col(c);
        consola.addView(Ui.tv(c, "● ● ●   " + id + " — "
                + (instalada || descargada ? "rootfs presente"
                        : "sin rootfs"), 12, Tema.tenue, true));
        String comando = "pentoo".equals(id) || "gentoo".equals(id)
                ? "emerge --sync"
                : "opensuse".equals(id) ? "zypper refresh"
                : "xbps-install -Su";
        consola.addView(Ui.tv(c, "~ $ " + comando + "\n"
                + (activa ? "ACTIVO · login PRÓXIMAMENTE (proot)"
                        : instalada ? "Instalada · login PRÓXIMAMENTE (proot)"
                        : descargada
                                ? "Descargada y verificada · login "
                                        + "PRÓXIMAMENTE (proot)"
                        : prox ? "PRÓXIMAMENTE · " + d.motivo
                        : "No instalada · toca Descargar para bajar "
                                + formatoBytes(d.bytesMin) + " reales"),
                13, Tema.texto, false));
        root.addView(Ui.tarjeta(c, consola));
        // Módulo real conservado debajo íntegro.
        root.addView(Ui.tv(c, "Módulo real conservado", 15,
                Tema.texto, true));
        Estado e = new Estado();
        e.act = a;
        e.ctx = c;
        e.distroSel = id;
        e.nivelSel = Prefs.get(Prefs.K_TERMINAL_NIVEL, "normal");
        root.addView(seccionDistribucion(e));
        a.envolverViejo(root, root.getChildCount() - 2, "Distribuciones", "Elegir y descargar distribución", "Más  ›  Terminal  ›  Distribución  ›  Lista");
        return Ui.scroll(c, root);
    }

    /** 089 Alpine / 090 NetHunter / 091 BlackArch / 092 BackBox
     *  clonadas: hero con chips Mínima/Normal/Completa + tarjeta de
     *  descarga con Pausar/Cancelar + Iniciar + Abrir terminal +
     *  rejilla 3x2 exacta + consola, sobre el módulo real conservado
     *  debajo (opción 2, honesto: no desde cero ni 1:1). Sin
     *  «68/42/85/27 %», «v2.4.1» ni «OK» fijos: porcentaje, bytes y
     *  estado reales. Alpine descarga su minirootfs ARM64 verificado
     *  (3.947.906 bytes) con progreso 0-100 sincronizado, reanudable;
     *  NetHunter/BlackArch/BackBox sin rootfs ARM64 oficial:
     *  PRÓXIMAMENTE rojo con el motivo exacto. ACTIVO solo
     *  descargada/instalada + seleccionada. */
    private static View vistaDistro089(final MainActivity a,
            final String id) {
        final Context c = a.ctx();
        final Distro d = distroPorId(id);
        final boolean conUrl = d.url != null;
        final boolean prox = !conUrl;
        final String titulo = d.corto;
        final String nombreHero = "nethunter".equals(id)
                ? "Kali NetHunter" : d.nombre;
        final String subtitulo = "alpine".equals(id)
                ? "Ligera, segura y rápida"
                : "nethunter".equals(id) ? "Auditoría móvil completa"
                : "blackarch".equals(id)
                        ? "Arsenal de auditoría sobre Arch"
                        : "Pruebas de penetración listas";
        LinearLayout root = raizClonTerMigas(a, titulo,
                "Más  ›  Terminal  ›  Distribución  ›  " + titulo,
                "Terminal", () -> crear(a, null));
        final Runnable refrescar = new Runnable() {
            public void run() {
                a.mostrar(vistaDistro089(a, id), titulo);
            }
        };
        File archivoRootfs = new File(new File(c.getFilesDir(), "distros"),
                id + "-rootfs.tar.gz");
        File parcial = new File(archivoRootfs.getParentFile(),
                archivoRootfs.getName() + ".part");
        boolean descargada = archivoRootfs.isFile()
                && archivoRootfs.length() > 0;
        boolean instalada = new File(new File(c.getFilesDir(), "distros"),
                id + "/rootfs").isDirectory();
        boolean seleccionada = id.equals(
                Prefs.get(Prefs.K_TERMINAL_DISTRO, "termux"));
        boolean activa = (instalada || descargada) && seleccionada;
        int pctReal = descargada || instalada ? 100
                : conUrl && parcial.isFile() && d.bytesMin > 0
                        ? (int) Math.min(99,
                                parcial.length() * 100 / d.bytesMin)
                        : 0;
        String prefijo = "asset_t" + id + "_";
        final String nivelSel = Prefs.get(Prefs.K_TERMINAL_NIVEL, "normal");
        // Hero exacto: icono + nombre + subtítulo + chips de nivel.
        LinearLayout hero = Ui.row(c);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, prefijo + "hero")) {
            hero.addView(Clon.asset(c, prefijo + "hero", 96));
        }
        LinearLayout textosHero = Ui.col(c);
        textosHero.setPadding(Ui.dp(c, 14), 0, 0, 0);
        textosHero.addView(Ui.tv(c, nombreHero, 26, Tema.texto, true));
        if (prox) {
            TextView proxHero = Omega.proximamente(c);
            proxHero.setGravity(Gravity.START);
            textosHero.addView(proxHero);
        }
        textosHero.addView(Ui.tv(c, subtitulo, 14, Tema.tenue, false));
        textosHero.addView(Ui.tv(c, activa ? "● ACTIVO"
                        : instalada ? "● Instalada"
                        : descargada ? "⬇ Descargada"
                        : "○ No instalada",
                14, activa || instalada || descargada
                        ? C_EXITO : C_AVISO, true));
        textosHero.addView(Ui.tv(c, conUrl
                        ? "Rootfs ARM64 verificado · Mínima "
                                + formatoBytes(d.bytesMin) + " ("
                                + d.bytesMin + " bytes)"
                        : "Motivo: " + d.motivo,
                11, Tema.tenue, false));
        LinearLayout chips = Ui.row(c);
        String[][] niveles = {{"minima", "Mínima"},
                {"normal", "Normal"}, {"completo", "Completa"}};
        for (String[] nivel : niveles) {
            final String nivelId = nivel[0];
            boolean elegido = nivelId.equals(nivelSel)
                    || ("minimo".equals(nivelSel)
                            && "minima".equals(nivelId));
            boolean proxNivel = prox || !"minima".equals(nivelId);
            Button chip = Ui.btn(c, nivel[1], elegido,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Prefs.put(Prefs.K_TERMINAL_NIVEL, nivelId);
                            if (proxNivel) {
                                Ui.toast(c, "PRÓXIMAMENTE: "
                                        + (prox ? d.motivo
                                                : "este nivel se forma instalando paquetes tras el primer login; su peso no es fijable antes. La Mínima (rootfs verificado) sí se descarga de verdad"));
                            }
                            refrescar.run();
                        }
                    });
            chip.setTextSize(13);
            chip.setSingleLine(true);
            chip.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams lpChip =
                    new LinearLayout.LayoutParams(0, Ui.dp(c, 44), 1f);
            lpChip.setMargins(Ui.dp(c, 2), Ui.dp(c, 6),
                    Ui.dp(c, 2), Ui.dp(c, 2));
            chip.setLayoutParams(lpChip);
            chips.addView(chip);
        }
        textosHero.addView(chips);
        hero.addView(textosHero, new LinearLayout.LayoutParams(0, -2, 1f));
        root.addView(Ui.tarjeta(c, hero));
        // Tarjeta de descarga exacta con progreso real 0-100.
        LinearLayout tarjetaDescarga = Ui.col(c);
        LinearLayout cabDescarga = Ui.row(c);
        cabDescarga.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, prefijo + "descargar")) {
            cabDescarga.addView(Clon.asset(c, prefijo + "descargar", 48));
        }
        LinearLayout textosDescarga = Ui.col(c);
        textosDescarga.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 8), 0);
        textosDescarga.addView(Ui.tv(c, descargada || instalada
                        ? "Distribución descargada"
                        : prox ? "Descarga no disponible"
                        : "Descargar distribución",
                17, Tema.texto, true));
        textosDescarga.addView(Ui.tv(c, conUrl
                        ? "Mínima real: " + formatoBytes(d.bytesMin)
                                + " · Normal/Completa orientativos "
                                + d.normal + " / " + d.completo
                        : d.min + " / " + d.normal + " / " + d.completo
                                + " orientativos · " + d.motivo,
                12, Tema.tenue, false));
        cabDescarga.addView(textosDescarga,
                new LinearLayout.LayoutParams(0, -2, 1f));
        cabDescarga.addView(Ui.tv(c, pctReal + "%", 22,
                prox ? C_PELIGRO : Omega.CIAN, true));
        tarjetaDescarga.addView(cabDescarga);
        final ProgressBar barra = new ProgressBar(c, null,
                android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        barra.setProgress(pctReal);
        tarjetaDescarga.addView(barra);
        final TextView estadoDescarga = Ui.tv(c, descargada
                        ? "100 % · Rootfs descargado · "
                                + formatoBytes(archivoRootfs.length())
                                + " · login PRÓXIMAMENTE (proot)"
                        : instalada
                                ? "100 % · Rootfs instalado · login "
                                        + "PRÓXIMAMENTE (proot)"
                        : conUrl && parcial.isFile()
                                ? pctReal + " % · Parcial conservado: "
                                        + formatoBytes(parcial.length())
                                        + " de " + formatoBytes(d.bytesMin)
                                        + " · reanudable"
                        : conUrl
                                ? "0 % · Esperando inicio de descarga…"
                                : "0 % · Sin descarga: " + d.motivo,
                12, descargada || instalada ? C_EXITO : Tema.tenue, false);
        tarjetaDescarga.addView(estadoDescarga);
        final boolean[] descargando = {false};
        final Estado[] estadoRef = {null};
        LinearLayout filaPausar = Ui.row(c);
        Button btnPausar = Ui.btn(c, "❚❚ Pausar", false,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (descargando[0] && estadoRef[0] != null) {
                            estadoRef[0].cancelarDescarga = true;
                            if (estadoRef[0].conexionDescarga != null) {
                                estadoRef[0].conexionDescarga.disconnect();
                            }
                            descargando[0] = false;
                            Ui.toast(c, "Descarga pausada; parcial "
                                    + "conservado para reanudar");
                        } else {
                            Ui.toast(c, prox
                                    ? "PRÓXIMAMENTE: " + d.motivo
                                    : "Sin descarga en curso que pausar");
                        }
                    }
                });
        btnPausar.setLayoutParams(
                new LinearLayout.LayoutParams(0, Ui.dp(c, 52), 1f));
        filaPausar.addView(btnPausar);
        Button btnCancelar = Ui.btn(c, "✕ Cancelar", false,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (descargando[0] && estadoRef[0] != null) {
                            estadoRef[0].cancelarDescarga = true;
                            if (estadoRef[0].conexionDescarga != null) {
                                estadoRef[0].conexionDescarga.disconnect();
                            }
                            descargando[0] = false;
                            Ui.toast(c, "Descarga cancelada; parcial "
                                    + "conservado para reanudar");
                        } else if (parcial.isFile()) {
                            boolean borrado = parcial.delete();
                            Ui.toast(c, borrado
                                    ? "Parcial de descarga borrado"
                                    : "No se pudo borrar el parcial");
                            refrescar.run();
                        } else {
                            a.mostrar(crear(a, null), "Terminal");
                        }
                    }
                });
        btnCancelar.setLayoutParams(
                new LinearLayout.LayoutParams(0, Ui.dp(c, 52), 1f));
        filaPausar.addView(btnCancelar);
        tarjetaDescarga.addView(filaPausar);
        root.addView(Ui.tarjeta(c, tarjetaDescarga));
        // Iniciar <distro> exacto.
        root.addView(botonGrandeTer(c, "▶  Iniciar " + titulo,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (prox) {
                            Ui.toast(c, "PRÓXIMAMENTE: " + d.motivo
                                    + ". No se apunta a una URL no "
                                    + "oficial ni se finge la descarga");
                            return;
                        }
                        if (descargada || instalada) {
                            Prefs.put(Prefs.K_TERMINAL_DISTRO, id);
                            Ui.toast(c, titulo + " ACTIVO · login "
                                    + "PRÓXIMAMENTE: lanzador proot sin "
                                    + "verificar dentro de FreeLLMAPI");
                            refrescar.run();
                            return;
                        }
                        if (!"minima".equals(nivelSel)
                                && !"minimo".equals(nivelSel)) {
                            Ui.toast(c, "PRÓXIMAMENTE: ese nivel se "
                                    + "forma con paquetes tras el primer "
                                    + "login; toca Mínima para descargar "
                                    + "el rootfs real de "
                                    + formatoBytes(d.bytesMin));
                            return;
                        }
                        if (descargando[0]) {
                            Ui.toast(c, "Descarga ya en curso");
                            return;
                        }
                        Prefs.put(Prefs.K_TERMINAL_DISTRO, id);
                        descargando[0] = true;
                        Estado e = new Estado();
                        e.act = a;
                        e.ctx = c;
                        e.distroSel = id;
                        e.nivelSel = nivelSel;
                        estadoRef[0] = e;
                        descargarDistro(e, d, barra, estadoDescarga,
                                estadoDescarga);
                    }
                }));
        // Abrir terminal exacto: consola real de FreeLLMAPI.
        Button btnTerminal = Ui.btn(c, ">_  Abrir terminal", false,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        a.mostrar(crear(a, null), "Terminal");
                    }
                });
        LinearLayout.LayoutParams lpTerm = Ui.lp(-1, Ui.dp(c, 56));
        lpTerm.setMargins(Ui.dp(c, 2), Ui.dp(c, 2),
                Ui.dp(c, 2), Ui.dp(c, 10));
        btnTerminal.setLayoutParams(lpTerm);
        root.addView(btnTerminal);
        // Rejilla 3x2 exacta de cada imagen.
        String[][] tiles = "alpine".equals(id)
                ? new String[][]{
                        {"paquetes", "Paquetes", "apk add"},
                        {"repositorios", "Repositorios", "/etc/apk"},
                        {"actualizar", "Actualizar", "apk upgrade"},
                        {"archivos", "Archivos", "raíz Alpine"},
                        {"red", "Red", "DNS · proxy"},
                        {"ajustes", "Ajustes", "inicio y shell"}}
                : "nethunter".equals(id)
                ? new String[][]{
                        {"herramientas", "Herramientas", "Kali"},
                        {"wifi", "Wi-Fi", "monitor"},
                        {"hid", "HID", "teclado USB"},
                        {"red", "Red", "Nmap"},
                        {"paquetes", "Paquetes", "apt"},
                        {"ajustes", "Ajustes", "inicio y shell"}}
                : "blackarch".equals(id)
                ? new String[][]{
                        {"herramientas", "Herramientas", "catálogo"},
                        {"paquetes", "Paquetes", "pacman"},
                        {"repositorios", "Repositorios", "mirrorlist"},
                        {"actualizar", "Actualizar", "pacman -Syu"},
                        {"archivos", "Archivos", "raíz Arch"},
                        {"ajustes", "Ajustes", "inicio y shell"}}
                : new String[][]{
                        {"herramientas", "Herramientas", "pentesting"},
                        {"paquetes", "Paquetes", "apt"},
                        {"repositorios", "Repositorios", "sources.list"},
                        {"actualizar", "Actualizar", "apt upgrade"},
                        {"archivos", "Archivos", "raíz Ubuntu"},
                        {"ajustes", "Ajustes", "inicio y shell"}};
        for (int fila = 0; fila < 2; fila++) {
            LinearLayout filaTiles = Ui.row(c);
            for (int col = 0; col < 3; col++) {
                String[] tile = tiles[fila * 3 + col];
                final String nombreTile = tile[1];
                boolean esAjustes = "ajustes".equals(tile[0]);
                View vistaTile = tileDistroClon(c, prefijo + tile[0],
                        nombreTile, tile[2],
                        esAjustes ? "Ajustes reales de FreeLLMAPI"
                                : "PRÓXIMAMENTE: " + nombreTile + " de "
                                        + titulo + " exige "
                                        + (prox ? d.motivo
                                                : "login del rootfs (lanzador proot sin verificar)"));
                if (esAjustes) {
                    vistaTile.setOnClickListener(
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    a.irA("ajustes");
                                }
                            });
                }
                filaTiles.addView(vistaTile,
                        new LinearLayout.LayoutParams(0, -2, 1f));
            }
            root.addView(filaTiles);
        }
        // Consola exacta con estado real, sin «OK» fingido.
        LinearLayout consola = Ui.col(c);
        consola.addView(Ui.tv(c, "● ● ●   " + id + " — "
                + (instalada || descargada ? "rootfs presente"
                        : "sin rootfs"), 12, Tema.tenue, true));
        String comando = "alpine".equals(id) ? "apk update"
                : "nethunter".equals(id) ? "nethunter"
                : "blackarch".equals(id) ? "pacman -Syu" : "apt update";
        consola.addView(Ui.tv(c, "~ $ " + comando + "\n"
                + (activa ? "ACTIVO · login PRÓXIMAMENTE (proot)"
                        : instalada ? "Instalada · login PRÓXIMAMENTE (proot)"
                        : descargada ? "Descargada · login PRÓXIMAMENTE (proot)"
                        : prox ? "PRÓXIMAMENTE · " + d.motivo
                        : "No instalada · toca Iniciar " + titulo
                                + " con Mínima para descargar "
                                + formatoBytes(d.bytesMin)),
                13, Tema.texto, false));
        root.addView(Ui.tarjeta(c, consola));
        // Módulo real conservado debajo íntegro.
        root.addView(Ui.tv(c, "Módulo real conservado", 15,
                Tema.texto, true));
        Estado e = new Estado();
        e.act = a;
        e.ctx = c;
        e.distroSel = id;
        e.nivelSel = nivelSel;
        root.addView(seccionDistribucion(e));
        a.envolverViejo(root, root.getChildCount() - 2, "Distribuciones", "Elegir y descargar distribución", "Más  ›  Terminal  ›  Distribución  ›  Lista");
        return Ui.scroll(c, root);
    }

    /** 082 Termux / 083 Kali / 084 Parrot / 085 Debian / 086 Ubuntu /
     *  087 Arch / 088 Fedora clonadas: hero + 3 tiles +
     *  Descargar con Mínima/Normal/Completa + progreso + Descargar/
     *  Cancelar exactos sobre el módulo real conservado debajo.
     *  Sin «v0.118 / v2.4.1 / ~28-320 MB / ~220 MB-3,8 GB / ~1,2-6,5 GB»
     *  fijos: bootstrap, bytes, arquitectura y estado reales en 082;
     *  en 083/084 los tamaños son los orientativos ya existentes,
     *  marcados como tales, y la descarga lleva PRÓXIMAMENTE rojo con
     *  el motivo exacto (sin rootfs ARM64 oficial verificable).
     *  ACTIVO solo descargada/instalada + seleccionada. */
    private static View vistaDistroClon(final MainActivity a,
            final String id) {
        final Context c = a.ctx();
        final Distro d = distroPorId(id);
        final boolean esTermux = "termux".equals(id);
        final boolean conUrl = d.url != null;
        final boolean prox = !esTermux && !conUrl;
        final boolean nueva = "debian".equals(id) || "ubuntu".equals(id)
                || "arch".equals(id) || "fedora".equals(id);
        final String titulo = d.corto;
        LinearLayout root = raizClonTerMigas(a, titulo,
                "Más  ›  Terminal  ›  Distribución  ›  " + titulo,
                "Terminal", () -> crear(a, null));
        final Runnable refrescar = new Runnable() {
            public void run() {
                a.mostrar(vistaDistroClon(a, id), titulo);
            }
        };
        String abi = Build.SUPPORTED_ABIS != null
                && Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "no comprobable";
        File archivoRootfs = new File(new File(c.getFilesDir(), "distros"),
                id + "-rootfs.tar.gz");
        boolean descargada = archivoRootfs.isFile()
                && archivoRootfs.length() > 0;
        boolean rootfsInstalado = new File(new File(c.getFilesDir(),
                "distros"), id + "/rootfs").isDirectory();
        boolean instalada = esTermux ? TermuxInterno.instalado(c)
                : rootfsInstalado || descargada;
        boolean seleccionada = id.equals(
                Prefs.get(Prefs.K_TERMINAL_DISTRO, "termux"));
        boolean activa = instalada && seleccionada;
        String prefijo = "asset_t" + id + "_";
        // Hero exacto de la imagen con estado real.
        LinearLayout hero = Ui.row(c);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, prefijo + "hero")) {
            hero.addView(Clon.asset(c, prefijo + "hero", 96));
        }
        LinearLayout textosHero = Ui.col(c);
        textosHero.setPadding(Ui.dp(c, 14), 0, 0, 0);
        textosHero.addView(Ui.tv(c, d.nombre, 26, Tema.texto, true));
        if (prox) {
            TextView proxHero = Omega.proximamente(c);
            proxHero.setGravity(Gravity.START);
            textosHero.addView(proxHero);
        }
        textosHero.addView(Ui.tv(c, esTermux
                        ? "Entorno Linux nativo para Android"
                        : "kali".equals(id)
                                ? "Distribución de seguridad y auditoría"
                        : "parrot".equals(id)
                                ? "Seguridad, privacidad y desarrollo"
                        : "debian".equals(id)
                                ? "Estable, base de muchas distros · Terminal Linux"
                        : "ubuntu".equals(id)
                                ? "Terminal Linux · popular para escritorio/servidor"
                        : "arch".equals(id)
                                ? "Distribución base · Rolling release"
                                : "Distribución Linux para ARM64 · Workstation y Server",
                14, Tema.tenue, false));
        textosHero.addView(Ui.tv(c, activa ? "● ACTIVO"
                        : rootfsInstalado ? "● Instalada"
                        : descargada ? "⬇ Descargada"
                        : instalada ? "● Instalado" : "○ No instalada",
                14, activa || instalada ? C_EXITO : C_AVISO, true));
        textosHero.addView(Ui.tv(c, esTermux
                        ? TermuxInterno.BOOTSTRAP_VERSION + " · "
                                + formatoBytes(TermuxInterno.BOOTSTRAP_BYTES)
                        : conUrl
                                ? "Rootfs ARM64 verificado · Mínima "
                                        + formatoBytes(d.bytesMin) + " ("
                                        + d.bytesMin + " bytes)"
                                : "Motivo: " + d.motivo,
                11, Tema.tenue, false));
        hero.addView(textosHero, new LinearLayout.LayoutParams(0, -2, 1f));
        root.addView(Ui.tarjeta(c, hero));
        // Fila de 3 tiles exacta de cada imagen.
        LinearLayout filaTiles = Ui.row(c);
        if (nueva) {
            filaTiles.addView(tileDistroClon(c, prefijo + "estado",
                    "Estado", activa ? "ACTIVO"
                            : rootfsInstalado ? "Instalada"
                            : descargada ? "Descargada" : "No instalada",
                    "Estado real: " + (activa ? "ACTIVO (descargada y seleccionada)"
                            : rootfsInstalado ? "rootfs instalado"
                            : descargada ? "rootfs descargado, "
                                    + formatoBytes(archivoRootfs.length())
                            : "sin descargar todavía")),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            filaTiles.addView(tileDistroClon(c, prefijo + "compatibilidad",
                    "Compatibilidad", abi,
                    "Compatibilidad real del dispositivo: " + abi
                            + (conUrl ? "; rootfs ARM64 verificado"
                                    : "; " + d.motivo)),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            filaTiles.addView(tileDistroClon(c, prefijo + "terminal",
                    "Terminal Linux", "login PRÓX.",
                    "PRÓXIMAMENTE: ejecutar/login del rootfs (lanzador proot "
                            + "sin verificar dentro de FreeLLMAPI); la "
                            + "descarga Mínima sí es real donde hay rootfs "
                            + "verificado"),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            root.addView(filaTiles);
        } else {
        filaTiles.addView(tileDistroClon(c, prefijo + "arquitectura",
                "Arquitectura", abi,
                "Arquitectura real del dispositivo: " + abi),
                new LinearLayout.LayoutParams(0, -2, 1f));
        if (esTermux) {
            filaTiles.addView(tileDistroClon(c, prefijo + "paquetes",
                    "Paquetes", "apt / pkg",
                    instalada
                            ? "apt/pkg reales del bootstrap interno instalado"
                            : "apt/pkg tras instalar el bootstrap interno"),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            filaTiles.addView(tileDistroClon(c, prefijo + "shell",
                    "Shell", instalada ? "Bash" : "/system/bin/sh",
                    instalada
                            ? "Shell real: bash del bootstrap interno"
                            : "Shell actual: /system/bin/sh (sin bootstrap)"),
                    new LinearLayout.LayoutParams(0, -2, 1f));
        } else if ("kali".equals(id)) {
            filaTiles.addView(tileDistroClon(c, prefijo + "base",
                    "Base", "Debian",
                    "Kali se basa en Debian; sin rootfs oficial no se descarga"),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            filaTiles.addView(tileDistroClon(c, prefijo + "herramientas",
                    "Herramientas", "de auditoría",
                    "Herramientas de auditoría: PRÓXIMAMENTE, " + d.motivo),
                    new LinearLayout.LayoutParams(0, -2, 1f));
        } else {
            filaTiles.addView(tileDistroClon(c, prefijo + "base",
                    "Base", "Debian",
                    "Parrot OS se basa en Debian; sin rootfs oficial no se descarga"),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            filaTiles.addView(tileDistroClon(c, prefijo + "privacidad",
                    "Privacidad y auditoría", "Seguridad",
                    "Privacidad y auditoría: PRÓXIMAMENTE, " + d.motivo),
                    new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(filaTiles);
        }
        // Descargar <distro> exacto de la imagen.
        LinearLayout cabDescarga = Ui.row(c);
        cabDescarga.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, prefijo + "descargar")) {
            cabDescarga.addView(Clon.asset(c, prefijo + "descargar", 48));
        }
        LinearLayout textosDescarga = Ui.col(c);
        textosDescarga.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 8), 0);
        textosDescarga.addView(Ui.tv(c, "Descargar " + titulo, 20,
                Tema.texto, true));
        textosDescarga.addView(Ui.tv(c, nueva || esTermux
                        ? "Elige el tamaño de la instalación"
                        : "kali".equals(id)
                                ? "Elige el tipo de instalación"
                                : "Elige la versión para tu dispositivo",
                13, Tema.tenue, false));
        cabDescarga.addView(textosDescarga,
                new LinearLayout.LayoutParams(0, -2, 1f));
        cabDescarga.addView(Ui.tv(c, esTermux
                        ? formatoBytes(TermuxInterno.BOOTSTRAP_BYTES)
                        : conUrl ? formatoBytes(d.bytesMin)
                        : "PRÓXIMAMENTE",
                13, prox ? C_PELIGRO : Omega.CIAN, true));
        root.addView(cabDescarga);
        final String nivelSel = Prefs.get(Prefs.K_TERMINAL_NIVEL, "normal");
        String[][] niveles = esTermux
                ? new String[][]{
                        {"minima", "Mínima",
                                "Solo lo esencial para empezar",
                                formatoBytes(TermuxInterno.BOOTSTRAP_BYTES)},
                        {"normal", "Normal ★ Recomendada",
                                "Equilibrio ideal para uso diario",
                                "según paquetes"},
                        {"completo", "Completa",
                                "Herramientas extra para desarrollo",
                                "según paquetes"}}
                : nueva && conUrl
                ? new String[][]{
                        {"minima", "Mínima",
                                "Solo lo esencial",
                                formatoBytes(d.bytesMin) + " real"},
                        {"normal", "Normal ★ Recomendada",
                                "Recomendada para uso diario",
                                d.normal + " orientativo"},
                        {"completo", "Completa",
                                "Todas las herramientas",
                                d.completo + " orientativo"}}
                : nueva
                ? new String[][]{
                        {"minima", "Mínima",
                                "Solo lo esencial",
                                d.min + " orientativo"},
                        {"normal", "Normal ★ Recomendada",
                                "Recomendada para uso diario",
                                d.normal + " orientativo"},
                        {"completo", "Completa",
                                "Todas las herramientas",
                                d.completo + " orientativo"}}
                : "kali".equals(id)
                ? new String[][]{
                        {"minima", "Mínima",
                                "Solo base del sistema. Ligera y rápida.",
                                d.min + " orientativo"},
                        {"normal", "Normal ★ Recomendada",
                                "Incluye herramientas esenciales de auditoría.",
                                d.normal + " orientativo"},
                        {"completo", "Completa",
                                "Todas las herramientas de pentesting incluidas.",
                                d.completo + " orientativo"}}
                : new String[][]{
                        {"minima", "Mínima",
                                "Solo sistema base, ligera y rápida",
                                d.min + " orientativo"},
                        {"normal", "Normal ★ RECOMENDADA",
                                "Equilibrio ideal para uso diario y auditoría",
                                d.normal + " orientativo"},
                        {"completo", "Completa",
                                "Todas las herramientas de pentesting incluidas",
                                d.completo + " orientativo"}};
        for (String[] nivel : niveles) {
            final String nivelId = nivel[0];
            boolean elegido = nivelId.equals(nivelSel)
                    || ("minimo".equals(nivelSel)
                            && "minima".equals(nivelId));
            boolean proxNivel = prox || !"minima".equals(nivelId);
            root.addView(filaClonTer(c, prefijo
                            + ("completo".equals(nivelId) ? "completa" : nivelId), nivel[1],
                    nivel[2], proxNivel,
                    (elegido ? "● " : "○ ") + nivel[3],
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Prefs.put(Prefs.K_TERMINAL_NIVEL, nivelId);
                            if (proxNivel) {
                                Ui.toast(c, "PRÓXIMAMENTE: "
                                        + (prox ? d.motivo
                                                : esTermux
                                                ? "este nivel se forma instalando paquetes con apt/pkg tras el bootstrap; su peso no es fijable antes. La Mínima (bootstrap) sí se descarga de verdad"
                                                : "este nivel se forma instalando paquetes tras el primer login; su peso no es fijable antes. La Mínima (rootfs verificado) sí se descarga de verdad"));
                            }
                            refrescar.run();
                        }
                    }));
        }
        // Progreso 0-100 sincronizado con la descarga real (082);
        // en 083/084 queda a 0 con el motivo, sin fingir descarga.
        final ProgressBar barra = new ProgressBar(c, null,
                android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        barra.setProgress(instalada ? 100 : 0);
        root.addView(barra);
        final TextView estadoDescarga = Ui.tv(c, esTermux
                        ? instalada
                                ? "100 % · Bootstrap instalado · "
                                        + TermuxInterno.prefix(c)
                                                .getAbsolutePath()
                                : "0 % · Esperando inicio de descarga…"
                        : descargada
                                ? "100 % · Rootfs descargado · "
                                        + formatoBytes(archivoRootfs.length())
                                        + " · login PRÓXIMAMENTE (proot)"
                        : conUrl
                                ? "0 % · Esperando inicio de descarga…"
                                : "0 % · Sin descarga: " + d.motivo,
                12, instalada ? C_EXITO : Tema.tenue, false);
        root.addView(estadoDescarga);
        final boolean[] descargando = {false};
        final Estado[] estadoDescargaRef = {null};
        String textoDescargar = prox ? "Descargar"
                : conUrl && descargada && !seleccionada ? "Activar " + titulo
                : conUrl && descargada ? "Descargar de nuevo"
                : conUrl ? "Descargar"
                : instalada && !seleccionada ? "Activar Termux"
                : instalada ? "Reinstalar bootstrap" : "Descargar";
        root.addView(botonGrandeTer(c, textoDescargar,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (prox) {
                            Ui.toast(c, "PRÓXIMAMENTE: " + d.motivo
                                    + ". No se apunta a una URL no oficial ni se finge la descarga");
                            return;
                        }
                        if (conUrl) {
                            if (descargando[0]) {
                                Ui.toast(c, "Descarga ya en curso");
                                return;
                            }
                            Prefs.put(Prefs.K_TERMINAL_DISTRO, id);
                            if (descargada && !seleccionada) {
                                Ui.toast(c, titulo + " ACTIVO");
                                refrescar.run();
                                return;
                            }
                            if (!"minima".equals(nivelSel)
                                    && !"minimo".equals(nivelSel)) {
                                Ui.toast(c, "PRÓXIMAMENTE: ese nivel se "
                                        + "forma con paquetes tras el "
                                        + "primer login; toca Mínima para "
                                        + "descargar el rootfs real de "
                                        + formatoBytes(d.bytesMin));
                                return;
                            }
                            descargando[0] = true;
                            Estado e = new Estado();
                            e.act = a;
                            e.ctx = c;
                            e.distroSel = id;
                            e.nivelSel = nivelSel;
                            estadoDescargaRef[0] = e;
                            descargarDistro(e, d, barra, estadoDescarga,
                                    estadoDescarga);
                            return;
                        }
                        if (descargando[0]) {
                            Ui.toast(c, "Descarga ya en curso");
                            return;
                        }
                        Prefs.put(Prefs.K_TERMINAL_DISTRO, id);
                        if (instalada && !seleccionada) {
                            Ui.toast(c, "Termux ACTIVO");
                            refrescar.run();
                            return;
                        }
                        if (!instalada && !"minima".equals(nivelSel)
                                && !"minimo".equals(nivelSel)) {
                            Ui.toast(c, "PRÓXIMAMENTE: ese nivel se forma "
                                    + "con apt/pkg tras el bootstrap; "
                                    + "toca Mínima para descargar el "
                                    + "bootstrap real de "
                                    + formatoBytes(
                                            TermuxInterno.BOOTSTRAP_BYTES));
                            return;
                        }
                        descargando[0] = true;
                        barra.setProgress(0);
                        estadoDescarga.setText(
                                "0 % · Preparando bootstrap oficial…");
                        final long inicio = System.currentTimeMillis();
                        new Thread(new Runnable() {
                            public void run() {
                                try {
                                    TermuxInterno.instalar(c,
                                            (pct, hechos, total, fase) ->
                                                    MAIN.post(new Runnable() {
                                                        public void run() {
                                                            barra.setProgress(pct);
                                                            double seg = Math.max(0.1,
                                                                    (System.currentTimeMillis() - inicio) / 1000.0);
                                                            estadoDescarga.setText(pct
                                                                    + " % · " + fase
                                                                    + (total > 0
                                                                            ? " · " + formatoBytes(hechos)
                                                                                    + " de " + formatoBytes(total)
                                                                                    + " · " + formatoVelocidad((long) (hechos / seg))
                                                                            : ""));
                                                        }
                                                    }));
                                    MAIN.post(new Runnable() {
                                        public void run() {
                                            barra.setProgress(100);
                                            Ui.toast(c, "Termux ACTIVO");
                                            refrescar.run();
                                        }
                                    });
                                } catch (Exception ex) {
                                    final String mensaje = String.valueOf(
                                            ex.getMessage());
                                    MAIN.post(new Runnable() {
                                        public void run() {
                                            descargando[0] = false;
                                            estadoDescarga.setText(
                                                    "Descarga interrumpida: "
                                                            + mensaje
                                                            + ". No se finge éxito");
                                            estadoDescarga.setTextColor(
                                                    C_PELIGRO);
                                        }
                                    });
                                }
                            }
                        }, "termux-instalar-clon").start();
                    }
                }));
        root.addView(botonGrandeTer(c, "Cancelar",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (descargando[0] && estadoDescargaRef[0] != null) {
                            estadoDescargaRef[0].cancelarDescarga = true;
                            if (estadoDescargaRef[0].conexionDescarga != null) {
                                estadoDescargaRef[0].conexionDescarga
                                        .disconnect();
                            }
                            descargando[0] = false;
                            Ui.toast(c, "Descarga cancelada; parcial "
                                    + "conservado para reanudar");
                        } else if (descargando[0]) {
                            Ui.toast(c, "Descarga en curso: no cancelable "
                                    + "desde aquí; espera a que termine");
                        } else {
                            a.mostrar(crear(a, null), "Terminal");
                        }
                    }
                }));
        // Módulo real conservado debajo íntegro.
        root.addView(Ui.tv(c, "Módulo real conservado", 15,
                Tema.texto, true));
        if (esTermux) {
            root.addView(TermuxInterno.crearSeccion(a, refrescar));
        } else {
            Estado e = new Estado();
            e.act = a;
            e.ctx = c;
            e.distroSel = id;
            e.nivelSel = nivelSel;
            root.addView(seccionDistribucion(e));
        }
        a.envolverViejo(root, root.getChildCount() - 2, "Módulo distribución", "Termux interno o distribuciones", "Más  ›  Terminal  ›  Distribución  ›  Módulo");
        return Ui.scroll(c, root);
    }

    /**
     * Menú completo de la terminal en español, futurista cristal
     * cian/violeta (equivalente al menú de Termux, sin textos en inglés).
     */
    private static void mostrarMenuTerminal(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.textoDegradado(e.ctx, "Menú de la terminal", 20));
        AlertDialog[] dialogoRef = new AlertDialog[1];
        java.util.function.BiConsumer<String, Runnable> item = (nombre, accion) -> {
            Button b = Ui.btn(e.ctx, nombre, false, v -> {
                if (dialogoRef[0] != null) dialogoRef[0].dismiss();
                accion.run();
            });
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setLayoutParams(Ui.lp(-1, -2));
            col.addView(b);
        };
        item.accept("Seleccionar URL", () -> seleccionarUrl(e));
        item.accept("Compartir transcripción", () -> compartirTexto(e,
                "Transcripción de la terminal", e.salida.getText().toString()));
        // Autocompletar credenciales: sin almacén seguro conectado todavía.
        LinearLayout filaAuto = Ui.col(e.ctx);
        Button btnAuto = Ui.btn(e.ctx, "Autocompletar usuario/contraseña", false,
                v -> Ui.toast(e.ctx, "PRÓXIMAMENTE: falta conectar un almacén "
                        + "seguro de credenciales; no se guardan contraseñas "
                        + "en claro ni se finge el autocompletado."));
        btnAuto.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        btnAuto.setLayoutParams(Ui.lp(-1, -2));
        filaAuto.addView(btnAuto);
        TextView proxAuto = Omega.proximamente(e.ctx);
        proxAuto.setGravity(Gravity.START);
        filaAuto.addView(proxAuto);
        col.addView(filaAuto);
        item.accept("Reiniciar", () -> {
            detener(e);
            e.salida.setText("");
            imprimir(e, "FreeLLMAPI Terminal — reiniciada\n");
            imprimirPrompt(e);
        });
        item.accept("Matar proceso", () -> {
            detenerTodo(e);
            Ui.toast(e.ctx, "Proceso detenido");
        });
        boolean pantalla = Prefs.getBool(Prefs.K_TERMINAL_PANTALLA_ENCENDIDA, false);
        item.accept("Mantener pantalla encendida: " + (pantalla ? "sí ✓" : "no"), () -> {
            boolean nuevo = !pantalla;
            Prefs.putBool(Prefs.K_TERMINAL_PANTALLA_ENCENDIDA, nuevo);
            if (nuevo) {
                e.act.getWindow().addFlags(
                        android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                e.act.getWindow().clearFlags(
                        android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
            Ui.toast(e.ctx, nuevo ? "Pantalla encendida mientras uses la app"
                    : "Pantalla con apagado normal");
        });
        item.accept("Ayuda", () -> mostrarTextoFuturista(e, "Ayuda de la terminal",
                "Escribe «ayuda» o «help» en la consola única para ver los "
                        + "comandos manuales.\n\n"
                        + "Toca la consola, escribe y pulsa Enter.\n"
                        + "«usar ia», «usar manual» o «usar automática» cambian la interpretación.\n\n"
                        + "Paquetes reales con apt/pkg si la sonda proot verifica "
                        + "apt (ver Diagnóstico en Termux interno). Estilo: "
                        + "Elegir color / Elegir fuente con el catálogo completo "
                        + "de termux-styling."));
        item.accept("Ajustes", () -> e.act.irA("ajustes"));
        item.accept("Reportar problema", () -> compartirTexto(e,
                "Reporte de problema — FreeLLMAPI Terminal",
                "Versión: " + Ui.version(e.ctx) + "\nModo: " + e.modo + "\n\n"
                        + e.salida.getText().toString()));
        Button cerrar = Ui.btn(e.ctx, "Cerrar", false, v -> {
            if (dialogoRef[0] != null) dialogoRef[0].dismiss();
        });
        cerrar.setLayoutParams(Ui.lp(-1, -2));
        col.addView(cerrar);
        ScrollView scroll = new ScrollView(e.ctx);
        scroll.addView(col);
        dialogoRef[0] = TermuxEstilo.crearDialogo(e.ctx, scroll);
        dialogoRef[0].show();
    }

    private static void mostrarTextoFuturista(Estado e, String titulo, String texto) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.textoDegradado(e.ctx, titulo, 20));
        col.addView(Ui.tv(e.ctx, texto, 13, Tema.texto, false));
        AlertDialog[] dialogoRef = new AlertDialog[1];
        Button cerrar = Ui.btn(e.ctx, "Cerrar", true, v -> {
            if (dialogoRef[0] != null) dialogoRef[0].dismiss();
        });
        cerrar.setLayoutParams(Ui.lp(-1, -2));
        col.addView(cerrar);
        dialogoRef[0] = TermuxEstilo.crearDialogo(e.ctx, col);
        dialogoRef[0].show();
    }

    private static void seleccionarUrl(Estado e) {
        Matcher m = Pattern.compile("https?://[^\\s<>\"']+")
                .matcher(e.salida.getText().toString());
        List<String> urls = new ArrayList<>();
        while (m.find() && !urls.contains(m.group())) urls.add(m.group());
        if (urls.isEmpty()) {
            Ui.toast(e.ctx, "No hay URL en la salida de la consola");
            return;
        }
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.textoDegradado(e.ctx, "Seleccionar URL", 20));
        AlertDialog[] dialogoRef = new AlertDialog[1];
        for (String url : urls) {
            Button b = Ui.btn(e.ctx, url, false, v -> {
                if (dialogoRef[0] != null) dialogoRef[0].dismiss();
                try {
                    e.ctx.startActivity(new android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(url)));
                } catch (Exception ex) {
                    Ui.toast(e.ctx, "No se pudo abrir: " + ex.getMessage());
                }
            });
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setLayoutParams(Ui.lp(-1, -2));
            col.addView(b);
        }
        dialogoRef[0] = TermuxEstilo.crearDialogo(e.ctx, col);
        dialogoRef[0].show();
    }

    private static void compartirTexto(Estado e, String asunto, String texto) {
        try {
            android.content.Intent i = new android.content.Intent(
                    android.content.Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(android.content.Intent.EXTRA_SUBJECT, asunto);
            i.putExtra(android.content.Intent.EXTRA_TEXT, texto);
            e.ctx.startActivity(android.content.Intent.createChooser(i, asunto));
        } catch (Exception ex) {
            Ui.toast(e.ctx, "No se pudo compartir: " + ex.getMessage());
        }
    }

    /** Teclas extra 32b: ESC TAB CTRL ALT ← ↑ ↓ → HOME END. */
    private static View teclasExtraConsola(Estado e) {
        String[] teclas = {"ESC", "TAB", "CTRL", "ALT", "←", "↑", "↓", "→", "HOME", "END"};
        LinearLayout fila = Ui.row(e.ctx);
        for (String tecla : teclas) {
            Button b = Ui.btn(e.ctx, tecla, false, v -> {
                switch (tecla) {
                    case "ESC":
                        e.entrada.getText().insert(
                                Math.max(0, e.entrada.getSelectionStart()), "\u001b");
                        break;
                    case "TAB":
                        e.entrada.getText().insert(
                                Math.max(0, e.entrada.getSelectionStart()), "\t");
                        break;
                    case "CTRL":
                        detener(e);
                        Ui.toast(e.ctx, "CTRL+C: proceso detenido");
                        break;
                    case "ALT":
                        Ui.toast(e.ctx, "ALT: sin PTY no hay meta-tecla real");
                        break;
                    case "←":
                        e.entrada.setSelection(Math.max(0,
                                e.entrada.getSelectionStart() - 1));
                        break;
                    case "→":
                        e.entrada.setSelection(Math.min(
                                e.entrada.getText().length(),
                                e.entrada.getSelectionStart() + 1));
                        break;
                    case "↑":
                        moverHistorial(e, -1);
                        break;
                    case "↓":
                        moverHistorial(e, 1);
                        break;
                    case "HOME":
                        e.entrada.setSelection(0);
                        break;
                    case "END":
                        e.entrada.setSelection(e.entrada.getText().length());
                        break;
                    default:
                }
            });
            b.setTextSize(10);
            b.setPadding(Ui.dp(e.ctx, 2), Ui.dp(e.ctx, 6),
                    Ui.dp(e.ctx, 2), Ui.dp(e.ctx, 6));
            b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            fila.addView(b);
        }
        return fila;
    }

    private static void refrescarTermuxInterno(Estado e) {
        if (e.zonaTermuxInterno == null) return;
        e.zonaTermuxInterno.removeAllViews();
        e.zonaTermuxInterno.addView(TermuxInterno.crearSeccion(e.act,
                () -> refrescarTermuxInterno(e)));
    }

    private static String normalizarModo(String m) {
        if (m == null) return MODO_MANUAL;
        String s = m.toLowerCase(Locale.ROOT).replace(' ', '_').replace('+', '_');
        if (s.contains("ia") && s.contains("manual")) return MODO_IA_MANUAL;
        if (s.contains("manual")) return MODO_MANUAL;
        if (s.contains("ia")) return MODO_IA_TERMINAL;
        return MODO_MANUAL;
    }

    private static void aplicarModo(Estado e) { actualizarCabeceraTerminal(e); }

    private static String descripcionModoTexto(Estado e) {
        switch (e.modoTexto) {
            case "ia": return "lo escrito se pide a la IA";
            case "manual": return "comandos directos, sin IA";
            default: return "comando si lo es; si no, IA";
        }
    }

    /** Tocar la consola: cursor al final y teclado visible. */
    private static void enfocarConsola(Estado e) {
        if (e.entrada == null) return;
        e.entrada.requestFocus();
        e.entrada.setSelection(e.entrada.getText().length());
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager)
                        e.ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(e.entrada,
                android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
    }

    /** Enter en la consola: interpreta la línea escrita tras el prompt. */
    private static void enterConsola(Estado e) {
        String linea = textoEntrada(e);
        e.lineaYaEscrita = true;
        imprimir(e, "\n");
        if (linea.isEmpty()) { imprimirPrompt(e); return; }
        accionPrincipal(e, linea);
    }

    private static void actualizarCabeceraTerminal(Estado e) {
        if (e.textoTerminalCabecera != null) {
            String prompt = e.modoTexto + "@freellmapi:~$ ";
            e.textoTerminalCabecera.setText(prompt + e.cwd.getAbsolutePath());
        }
        if (e.chipEnVivo != null) {
            e.chipEnVivo.setText("● " + (e.ejecutando ? "EN VIVO" : "EN ESPERA"));
        }
    }

    // ------------------------------------------------------------------ acceso

    private static String acceso(Estado e) {
        String v = Prefs.get(Prefs.K_ACCESO_SISTEMA, "ninguno");
        if (v == null) return "ninguno";
        v = v.toLowerCase(Locale.ROOT).trim();
        if (v.equals("root") || v.equals("shizuku")) return v;
        return "ninguno";
    }

    private static String accesoResumen(Estado e) {
        switch (acceso(e)) {
            case "root":
                return "Acceso según Ajustes: root. Cada comando se intentará con «su -c»; "
                        + "si su no existe o deniega el permiso, se mostrará el motivo.";
            case "shizuku":
                return "Acceso según Ajustes: Shizuku. Shizuku no se puede invocar directamente "
                        + "desde el sandbox de esta app (haría falta su API/permiso), así que los "
                        + "comandos se ejecutan con la identidad de la app, sin fingir shell uid 2000.";
            default:
                return "Sin root: los comandos se ejecutan con la identidad de la app "
                        + "(sandbox), no como shell ni como root. Solo ves los archivos de la app "
                        + "y lo que Android permita a cualquier app.";
        }
    }

    // ------------------------------------------------------------------ salida

    private static void imprimir(Estado e, String texto) {
        MAIN.post(() -> {
            e.imprimiendo = true;
            CharSequence actual = e.salida.getText();
            if (actual.length() + texto.length() > 200_000) {
                String nuevo = (actual + texto);
                e.salida.setText(nuevo.substring(nuevo.length() - 200_000));
            } else {
                e.salida.append(texto);
            }
            e.inicioLinea = e.salida.getText().length();
            e.salida.setSelection(e.inicioLinea);
            e.imprimiendo = false;
            e.scrollSalida.post(() -> e.scrollSalida.scrollTo(0, e.salida.getHeight()));
        });
    }

    private static void imprimirPrompt(Estado e) {
        imprimir(e, "\n" + e.cwd.getAbsolutePath() + " $ ");
    }

    private static String textoEntrada(Estado e) {
        CharSequence t = e.entrada.getText();
        if (t == null || e.inicioLinea >= t.length()) return "";
        return t.subSequence(Math.min(e.inicioLinea, t.length()), t.length())
                .toString().trim();
    }

    /** Interpretación al Enter (v1.4.9): «usar ia/manual/automática»
     *  cambia el modo; «ia: …» siempre IA; en automática, un comando
     *  conocido se ejecuta y el texto libre se pide a la IA. */
    private static void accionPrincipal(Estado e, String texto) {
        String bajo = texto.toLowerCase(Locale.ROOT).trim();
        if (bajo.equals("usar ia") || bajo.equals("usar manual")
                || bajo.equals("usar automática") || bajo.equals("usar automatica")) {
            e.modoTexto = bajo.equals("usar ia") ? "ia"
                    : bajo.equals("usar manual") ? "manual" : "automatica";
            imprimir(e, "[modo " + e.modoTexto + ": " + descripcionModoTexto(e) + "]\n");
            imprimirPrompt(e);
            return;
        }
        if (bajo.startsWith("ia:")) {
            pedirComandoIa(e, texto.substring(3).trim());
            return;
        }
        if ("ia".equals(e.modoTexto)) {
            pedirComandoIa(e, texto);
        } else if ("manual".equals(e.modoTexto) || pareceComando(texto)) {
            ejecutarConChequeo(e, texto, false);
        } else {
            pedirComandoIa(e, texto);
        }
    }

    private static boolean pareceComando(String texto) {
        String primero = texto.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        if (primero.contains("/") || primero.contains("=")) return true;
        switch (primero) {
            case "help": case "commands": case "status": case "clear":
            case "files": case "ping": case "about": case "exit": case "cd":
            case "ls": case "cat": case "echo": case "pwd": case "mkdir":
            case "rm": case "cp": case "mv": case "touch": case "grep":
            case "find": case "ps": case "kill": case "apt": case "apt-get":
            case "pkg": case "dpkg": case "git": case "python": case "python3":
            case "curl": case "wget": case "ssh": case "nmap": case "nano":
            case "vim": case "vi": case "htop": case "top": case "df":
            case "du": case "free": case "uname": case "whoami": case "id":
            case "env": case "export": case "chmod": case "chown": case "tar":
            case "unzip": case "zip": case "adb": case "pm": case "getprop":
            case "dumpsys": case "logcat": case "su": case "sh": case "bash":
            case "proot": case "termux-info": case "termux-battery-status":
                return true;
            default:
                return primero.startsWith("termux-") || primero.startsWith("./");
        }
    }

    private static void llamarIa(Estado e) {
        String texto = textoEntrada(e);
        if (!texto.isEmpty() && !texto.toLowerCase(Locale.ROOT).startsWith("ia:")) {
            if (e.modo.equals(MODO_MANUAL)) {
                pedirComandoIa(e, texto);
            } else if (e.modo.equals(MODO_IA_TERMINAL)) {
                pedirComandoIa(e, texto);
            } else {
                corregirConIa(e, texto);
            }
        } else if (!e.comandoUltimo.isEmpty()) {
            interpretarSalida(e, e.comandoUltimo, e.salidaUltima.toString(), e.ultimoExit);
        } else {
            Ui.toast(e.ctx, "Escribe una petición o ejecuta un comando primero");
        }
    }

    // ------------------------------------------------------------------ peligro

    private static final Pattern PELIGRO = Pattern.compile(
            "(?i)(\\brm\\s+(-[a-z]*r[a-z]*f|-[a-z]*f[a-z]*r)\\b"
                    + "|\\bdd\\b[^|]*\\bof=/dev/"
                    + "|\\bmkfs(\\.|\\s)"
                    + "|>\\s*/dev/(block|sd|mmcblk)"
                    + "|\\bchmod\\s+-R\\s+777\\s+/"
                    + "|\\bchown\\s+-R\\b[^|]*\\s/\\s*$"
                    + "|:\\(\\)\\s*\\{\\s*:\\|:&\\s*\\};:"
                    + "|\\b(reboot|poweroff|halt)\\b"
                    + "|\\bwipe\\b|\\bfactory[_ ]?reset\\b)");

    private static boolean esPeligroso(String cmd) {
        return cmd != null && PELIGRO.matcher(cmd).find();
    }

    private static void ejecutarConChequeo(Estado e, String cmd, boolean desdeIa) {
        if (e.ejecutando) {
            Ui.toast(e.ctx, "Ya hay un proceso en ejecución; deténlo primero");
            return;
        }
        if (esPeligroso(cmd)) {
            mostrarConfirmacionSensible(e, cmd, desdeIa);
            return;
        }
        ejecutar(e, cmd, desdeIa);
    }

    /**
     * Confirmación de acciones sensibles (33): Permitir/Denegar con caducidad
     * real de 30 s. Si caduca o se deniega, el comando NO se ejecuta.
     */
    private static void mostrarConfirmacionSensible(Estado e, String cmd, boolean desdeIa) {
        cancelarConfirmacion(e);
        final int gen = ++e.confirmacionGen;
        LinearLayout contenedor = (MODO_IA_TERMINAL.equals(e.modo) && e.zonaConfirmacion != null)
                ? e.zonaConfirmacion : e.zonaPropuesta;
        contenedor.removeAllViews();
        LinearLayout tarjeta = tarjetaCol(e);
        LinearLayout filaTitulo = Ui.row(e.ctx);
        filaTitulo.addView(Ui.tv(e.ctx, "⚠ Confirmación acciones sensibles", 15, C_AVISO, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        e.textoCuentaAtras = Ui.tv(e.ctx, "00:30\nexpira", 13, C_PELIGRO, true);
        e.textoCuentaAtras.setGravity(Gravity.END);
        filaTitulo.addView(e.textoCuentaAtras);
        tarjeta.addView(filaTitulo);
        tarjeta.addView(Ui.tv(e.ctx,
                (desdeIa ? "La IA requiere tu aprobación antes de ejecutar:"
                        : "Este comando puede borrar o dañar datos y requiere tu aprobación:"),
                12, Tema.texto, false));
        TextView textoCmd = Ui.tv(e.ctx, "🗑 " + cmd, 13, C_PELIGRO, true);
        textoCmd.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tarjeta.addView(textoCmd);
        LinearLayout fila = Ui.row(e.ctx);
        Button btnPermitir = Ui.btn(e.ctx, "✓ Permitir\nEjecutar comando", true, v -> {
            cancelarConfirmacion(e);
            contenedor.removeAllViews();
            ejecutar(e, cmd, desdeIa);
        });
        btnPermitir.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila.addView(btnPermitir);
        Button btnDenegar = Ui.btn(e.ctx, "✕ Denegar\nCancelar acción", false, v -> {
            cancelarConfirmacion(e);
            contenedor.removeAllViews();
            imprimir(e, "\n[acción sensible denegada por ti; no se ejecutó: " + cmd + "]\n");
            imprimirPrompt(e);
            e.resultadoTexto = "Acción sensible denegada; no se ejecutó: " + cmd;
            if (MODO_IA_MANUAL.equals(e.modo)) refrescarPanelModo(e);
        });
        btnDenegar.setTextColor(C_PELIGRO);
        btnDenegar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila.addView(btnDenegar);
        tarjeta.addView(fila);
        tarjeta.addView(Ui.btn(e.ctx, "Llamar IA para revisarlo", false, v -> {
            cancelarConfirmacion(e);
            contenedor.removeAllViews();
            corregirConIa(e, cmd);
        }));
        contenedor.addView(tarjeta);
        scrollA(e, contenedor);

        final int[] quedan = {30};
        Runnable tic = new Runnable() {
            @Override public void run() {
                if (gen != e.confirmacionGen) return;
                quedan[0]--;
                if (quedan[0] <= 0) {
                    e.confirmacionGen++;
                    contenedor.removeAllViews();
                    imprimir(e, "\n[confirmación expirada a los 30 s; no se ejecutó: "
                            + cmd + "]\n");
                    imprimirPrompt(e);
                    return;
                }
                if (e.textoCuentaAtras != null) {
                    e.textoCuentaAtras.setText(String.format(Locale.ROOT, "00:%02d\nexpira",
                            quedan[0]));
                }
                MAIN.postDelayed(this, 1000);
            }
        };
        MAIN.postDelayed(tic, 1000);
    }

    private static void cancelarConfirmacion(Estado e) {
        e.confirmacionGen++;
    }

    // ------------------------------------------------------------------ ejecución

    private static void ejecutar(Estado e, String cmdOriginal, boolean desdeIa) {
        String cmd = cmdOriginal.trim();
        if (cmd.isEmpty()) return;
        guardarHistorial(e, cmd);
        e.indiceHistorial = -1;
        if (e.lineaYaEscrita) e.lineaYaEscrita = false;
        else imprimir(e, cmd + "\n");
        e.comandoUltimo = cmd;
        e.salidaUltima = new StringBuilder();

        // Comandos internos reales del sandbox (35).
        String primero = cmd.split("\\s+")[0].toLowerCase(Locale.ROOT);
        if (primero.equals("cd")) {
            cambiarDirectorio(e, cmd.substring(2).trim());
            finalizarInterno(e, cmd, 0, desdeIa);
            return;
        }
        if (primero.equals("clear")) {
            MAIN.post(() -> {
                e.imprimiendo = true;
                e.salida.setText("");
                e.imprimiendo = false;
            });
            finalizarInterno(e, cmd, 0, desdeIa);
            return;
        }
        if (primero.equals("help") || primero.equals("commands")) {
            imprimir(e, textoAyuda());
            finalizarInterno(e, cmd, 0, desdeIa);
            return;
        }
        if (primero.equals("status")) {
            imprimir(e, textoEstado(e));
            finalizarInterno(e, cmd, 0, desdeIa);
            return;
        }
        if (primero.equals("about")) {
            imprimir(e, "FreeLLMAPI Android " + Ui.version(e.ctx) + "\n"
                    + (TermuxInterno.instalado(e.ctx)
                            ? "Termux completo dentro de FreeLLMAPI (bootstrap oficial + proot), sin apps extras.\n"
                            : "Terminal real en el sandbox de la app (/system/bin/sh), sin root requerido.\n")
                    + "Escribe «usar ia», «usar manual» o «usar automática» para cambiar la interpretación.\n"
                    + "Otras distros (Kali/Debian…) vía proot-distro: PRÓXIMAMENTE.\n");
            finalizarInterno(e, cmd, 0, desdeIa);
            return;
        }
        if (primero.equals("exit")) {
            File base = new File(e.ctx.getFilesDir(), "terminal");
            e.cwd = base;
            Prefs.put(Prefs.K_TERMINAL_CWD, base.getAbsolutePath());
            MAIN.post(() -> {
                e.imprimiendo = true;
                e.salida.setText("");
                e.imprimiendo = false;
                actualizarCabeceraTerminal(e);
            });
            imprimir(e, "Sesión manual cerrada y reiniciada en " + base.getAbsolutePath()
                    + " (la app sigue abierta; no se finge salir de Android).\n");
            finalizarInterno(e, cmd, 0, desdeIa);
            return;
        }
        // Alias reales que se ejecutan en el shell del sandbox.
        String cmdShell = cmd;
        if (primero.equals("files")) cmdShell = "ls -la";
        if (primero.equals("ping") && cmd.equalsIgnoreCase("ping")) {
            cmdShell = "ping -c 1 127.0.0.1";
        }

        e.ejecutando = true;
        if (MODO_IA_TERMINAL.equals(e.modo)) e.pasoFlujo = 3;
        MAIN.post(() -> {
            actualizarCabeceraTerminal(e);
            if (MODO_IA_TERMINAL.equals(e.modo)) refrescarPanelModo(e);
        });

        String acceso = acceso(e);
        String cmdFinal = cmdShell;
        long inicio = System.currentTimeMillis();
        new Thread(() -> {
            int exit = -1;
            try {
                Process p;
                if (acceso.equals("ninguno") && TermuxInterno.usarInterno(e.ctx)) {
                    try {
                        p = TermuxInterno.crearProceso(e.ctx, cmdFinal, e.cwd);
                    } catch (Exception exTermux) {
                        imprimir(e, "[Termux interno no ejecutable: "
                                + exTermux.getMessage()
                                + "; se usa /system/bin/sh sin fingir bash]\n");
                        p = procesoSandbox(e, cmdFinal);
                    }
                } else if (acceso.equals("root")) {
                    ProcessBuilder pb = new ProcessBuilder("su", "-c", cmdFinal);
                    pb.directory(e.cwd);
                    pb.redirectErrorStream(true);
                    pb.environment().put("HOME", e.cwd.getAbsolutePath());
                    pb.environment().put("TERM", "xterm-256color");
                    pb.environment().put("PATH", "/system/bin:/system/xbin:/vendor/bin");
                    p = pb.start();
                } else {
                    p = procesoSandbox(e, cmdFinal);
                }
                e.proceso = p;
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    char[] buf = new char[2048];
                    int n;
                    while ((n = br.read(buf)) != -1) {
                        String trozo = new String(buf, 0, n);
                        synchronized (e.salidaUltima) {
                            e.salidaUltima.append(trozo);
                            if (e.salidaUltima.length() > 100_000) {
                                e.salidaUltima.delete(0, e.salidaUltima.length() - 100_000);
                            }
                        }
                        imprimir(e, trozo);
                    }
                }
                exit = p.waitFor();
            } catch (Exception ex) {
                String motivo = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                imprimir(e, "\n[error al lanzar el proceso: " + motivo + "]\n");
                if (acceso.equals("root")) {
                    imprimir(e, "[root: no se pudo ejecutar «su». Motivo probable: el dispositivo "
                            + "no está rooteado o la app de root denegó el permiso. "
                            + "Cambia el acceso en Ajustes a «ninguno» para usar el sandbox.]\n");
                }
            } finally {
                e.proceso = null;
                e.ejecutando = false;
                int exitFinal = exit;
                long duracion = System.currentTimeMillis() - inicio;
                MAIN.post(() -> {
                    actualizarCabeceraTerminal(e);
                });
                if (exitFinal != 0 && exitFinal != -1) {
                    imprimir(e, "\n[proceso terminado con código " + exitFinal + "]\n");
                    if (acceso.equals("root")) {
                        String s = e.salidaUltima.toString().toLowerCase(Locale.ROOT);
                        if (s.contains("permission denied") || s.contains("not found")
                                || s.contains("no such file")) {
                            imprimir(e, "[root: «su» falló o denegó el acceso; revisa tu app de "
                                    + "root (Magisk/KernelSU/APatch) o cambia el acceso en Ajustes.]\n");
                        }
                    }
                }
                registrarResultado(e, cmd, exitFinal, duracion);
                imprimirPrompt(e);
                if (desdeIa && e.modo.equals(MODO_IA_TERMINAL)) {
                    interpretarSalida(e, cmd, e.salidaUltima.toString(), exitFinal);
                } else if (exitFinal != 0 && e.modo.equals(MODO_MANUAL)) {
                    MAIN.post(() -> ofrecerIaTrasError(e, cmd, exitFinal));
                }
            }
        }, "terminal-cmd").start();
    }

    private static Process procesoSandbox(Estado e, String cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("/system/bin/sh", "-c", cmd);
        pb.directory(e.cwd);
        pb.redirectErrorStream(true);
        pb.environment().put("HOME", e.cwd.getAbsolutePath());
        pb.environment().put("TERM", "xterm-256color");
        pb.environment().put("PATH", "/system/bin:/system/xbin:/vendor/bin");
        return pb.start();
    }

    private static void finalizarInterno(Estado e, String cmd, int exit, boolean desdeIa) {
        registrarResultado(e, cmd, exit, 0);
        imprimirPrompt(e);
        if (desdeIa && e.modo.equals(MODO_IA_TERMINAL)) {
            interpretarSalida(e, cmd, e.salidaUltima.toString(), exit);
        }
    }

    /** Métricas, evidencia y resultado reales tras ejecutar (33 y 34). */
    private static void registrarResultado(Estado e, String cmd, int exit, long duracionMs) {
        e.ultimoExit = exit;
        e.ultimaDuracionMs = duracionMs;
        int bytes = e.salidaUltima.toString().getBytes(StandardCharsets.UTF_8).length;
        String hora = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
        e.metricasTexto = "Duración: " + String.format(Locale.ROOT, "%.2f s", duracionMs / 1000.0)
                + " · Código: exit " + exit
                + " · Salida: " + formatoBytes(bytes);
        e.evidenciaTexto = "Comando: " + cmd
                + "\nDirectorio: " + e.cwd.getAbsolutePath()
                + "\nCódigo: exit " + exit + " · " + formatoBytes(bytes) + " · " + hora;
        String salida = e.salidaUltima.toString().trim();
        if (salida.length() > 600) salida = "…" + salida.substring(salida.length() - 600);
        e.resultadoTexto = (exit == 0 ? "✓ Ejecutado correctamente" : "✗ Terminó con código " + exit)
                + " · " + String.format(Locale.ROOT, "%.2f s", duracionMs / 1000.0)
                + " · " + hora
                + (salida.isEmpty() ? "\n(sin salida)" : "\n" + salida);
        if (MODO_IA_TERMINAL.equals(e.modo) && e.pasoFlujo < 4) {
            e.conclusionTexto = exit == 0
                    ? "Comando ejecutado correctamente (exit 0). La IA interpretará la salida "
                            + "si el comando vino de ella; si no, pulsa «Llamar IA»."
                    : "El comando terminó con código " + exit
                            + ". Revisa la salida o pulsa «Llamar IA» para analizar el error.";
        }
        MAIN.post(() -> {
            if (MODO_IA_TERMINAL.equals(e.modo) || MODO_IA_MANUAL.equals(e.modo)) {
                refrescarPanelModo(e);
            }
        });
    }

    private static String textoAyuda() {
        return "Comandos manuales disponibles (0 tokens, ejecución local):\n"
                + "  help      Muestra esta ayuda\n"
                + "  commands  Lista de comandos\n"
                + "  status    Estado del sistema (motor, acceso, directorio, selección)\n"
                + "  clear     Limpia la terminal\n"
                + "  files     Ver archivos locales (ls -la real)\n"
                + "  ping      Probar conexión (ping -c 1 127.0.0.1 real)\n"
                + "  about     Acerca de FreeLLMAPI\n"
                + "  exit      Cerrar y reiniciar la sesión manual\n"
                + "  cd <dir>  Cambiar de directorio dentro del sandbox\n"
                + "Con Termux interno instalado: bash real, apt/pkg, termux-* y todo\n"
                + "el catálogo termux-packages. Sin él, comandos de /system/bin/sh.\n"
                + "Prefijo «ia: » para pedir ayuda a la IA; «usar ia/manual/automática» cambia el modo.\n";
    }

    private static String textoEstado(Estado e) {
        Distro d = distroSeleccionada(e);
        File archivo = archivoDistro(e, d);
        return "✓ Sistema listo | IA: " + (MODO_MANUAL.equals(e.modo) ? "en espera" : "activa")
                + "\nMotor FreeLLMAPI: " + MotorService.estado
                + " · Modelo: " + modeloTexto(e)
                + "\nAcceso: " + acceso(e) + " · Directorio: " + e.cwd.getAbsolutePath()
                + "\nModo: " + e.modo + " · Supervisar IA: " + (e.supervisar ? "sí" : "no")
                + "\nDistribución elegida: " + d.nombre + " · Nivel: " + nombreNivel(e.nivelSel)
                + " · Rootfs: " + (archivo.isFile() && archivo.length() > 0
                        ? "descargado (" + formatoBytes(archivo.length()) + ")"
                        : "no descargado")
                + "\nTermux interno: " + (TermuxInterno.instalado(e.ctx)
                        ? "ACTIVO (" + TermuxInterno.BOOTSTRAP_VERSION + ")"
                        : "no instalado")
                + "\nPaquetes marcados: " + e.paquetesSel.size() + "/" + PAQUETES.length
                + " · Comandos marcados: " + e.comandosSel.size()
                + " · Historial: " + historial(e).size() + " comandos\n";
    }

    private static void detener(Estado e) {
        Process p = e.proceso;
        if (p != null) {
            p.destroy();
            imprimir(e, "\n[proceso detenido por el usuario]\n");
        } else {
            Ui.toast(e.ctx, "No hay proceso en ejecución");
        }
    }

    /** Detener IA y terminal (33): proceso, respuestas IA pendientes y confirmación. */
    private static void detenerTodo(Estado e) {
        e.iaGeneracion++;
        cancelarConfirmacion(e);
        if (e.zonaConfirmacion != null) e.zonaConfirmacion.removeAllViews();
        if (e.zonaPropuesta != null) e.zonaPropuesta.removeAllViews();
        Process p = e.proceso;
        if (p != null) p.destroy();
        e.pasoFlujo = 0;
        e.conclusionTexto = "IA y terminal detenidos por ti. Sin conclusión nueva.";
        imprimir(e, "\n[IA y terminal detenidos por el usuario]\n");
        imprimirPrompt(e);
        refrescarPanelModo(e);
    }

    private static void cambiarDirectorio(Estado e, String destino) {
        File base = TermuxInterno.usarInterno(e.ctx)
                ? TermuxInterno.home(e.ctx)
                : new File(e.ctx.getFilesDir(), "terminal");
        File nuevo;
        if (destino.isEmpty() || destino.equals("~")) {
            nuevo = base;
        } else if (destino.equals(TermuxInterno.GUEST_HOME)
                || destino.startsWith(TermuxInterno.GUEST_HOME + "/")
                || destino.equals(TermuxInterno.GUEST_PREFIX)
                || destino.startsWith(TermuxInterno.GUEST_PREFIX + "/")) {
            nuevo = TermuxInterno.realDesdeGuest(e.ctx, destino);
        } else if (destino.equals("..")) {
            nuevo = e.cwd.getParentFile();
            if (nuevo == null) nuevo = base;
        } else if (destino.startsWith("/")) {
            nuevo = new File(destino);
        } else {
            nuevo = new File(e.cwd, destino);
        }
        try {
            nuevo = nuevo.getCanonicalFile();
        } catch (Exception ignored) {
            // se usa la ruta tal cual
        }
        if (!nuevo.isDirectory()) {
            imprimir(e, "cd: no existe el directorio: " + destino + "\n");
            return;
        }
        if (!dentroDe(base, nuevo)
                && !dentroDe(TermuxInterno.home(e.ctx), nuevo)
                && !dentroDe(TermuxInterno.prefix(e.ctx), nuevo)
                && !dentroDe(new File(e.ctx.getFilesDir(), "terminal"), nuevo)
                && !acceso(e).equals("root")) {
            imprimir(e, "cd: fuera del sandbox de la app no se puede entrar sin root: "
                    + nuevo.getAbsolutePath() + "\n");
            return;
        }
        e.cwd = nuevo;
        Prefs.put(Prefs.K_TERMINAL_CWD, nuevo.getAbsolutePath());
        MAIN.post(() -> actualizarCabeceraTerminal(e));
    }

    private static boolean dentroDe(File base, File f) {
        try {
            String b = base.getCanonicalPath();
            String p = f.getCanonicalPath();
            return p.equals(b) || p.startsWith(b + File.separator);
        } catch (Exception ex) {
            return false;
        }
    }

    private static void ofrecerIaTrasError(Estado e, String cmd, int exit) {
        e.zonaPropuesta.removeAllViews();
        LinearLayout tarjeta = tarjetaCol(e);
        tarjeta.addView(Ui.tv(e.ctx, "El comando falló (código " + exit + ")", 14, C_AVISO, true));
        TextView textoCmd = Ui.tv(e.ctx, cmd, 13, Tema.texto, false);
        textoCmd.setTypeface(Typeface.MONOSPACE);
        tarjeta.addView(textoCmd);
        tarjeta.addView(Ui.btn(e.ctx, "Llamar IA para analizar el error", true,
                v -> interpretarSalida(e, cmd, e.salidaUltima.toString(), exit)));
        tarjeta.addView(Ui.btn(e.ctx, "Descartar", false,
                v -> e.zonaPropuesta.removeAllViews()));
        e.zonaPropuesta.addView(tarjeta);
    }

    // ------------------------------------------------------------------ historial

    private static List<String> historial(Estado e) {
        List<String> lista = new ArrayList<>();
        try {
            JSONArray arr = Prefs.getArr(Prefs.K_TERMINAL_HISTORIAL);
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) lista.add(arr.optString(i));
            }
        } catch (Exception ignored) {
            // historial corrupto: se empieza de cero
        }
        return lista;
    }

    private static void guardarHistorial(Estado e, String cmd) {
        List<String> lista = historial(e);
        lista.remove(cmd);
        lista.add(cmd);
        while (lista.size() > 50) lista.remove(0);
        JSONArray arr = new JSONArray();
        for (String s : lista) arr.put(s);
        Prefs.putArr(Prefs.K_TERMINAL_HISTORIAL, arr);
        MAIN.post(() -> refrescarHistorial(e));
    }

    private static void moverHistorial(Estado e, int delta) {
        List<String> lista = historial(e);
        if (lista.isEmpty()) {
            Ui.toast(e.ctx, "Historial vacío");
            return;
        }
        if (e.indiceHistorial < 0) e.indiceHistorial = lista.size();
        e.indiceHistorial = Math.max(0, Math.min(lista.size(), e.indiceHistorial + delta));
        String texto = e.indiceHistorial >= lista.size() ? "" : lista.get(e.indiceHistorial);
        e.imprimiendo = true;
        android.text.Editable t = e.entrada.getText();
        t.replace(Math.min(e.inicioLinea, t.length()), t.length(), texto);
        e.entrada.setSelection(e.entrada.getText().length());
        e.imprimiendo = false;
    }

    /** Historial sin apartado visible: se recorre con ↑/↓. */
    private static void refrescarHistorial(Estado e) { }

    // ------------------------------------------------------------------ IA

    private static String modelo(Estado e) {
        String m = Prefs.get(Prefs.K_MODELO, "");
        return m == null ? "" : m;
    }

    private static JSONArray mensajes(String sistema, String usuario) {
        JSONArray arr = new JSONArray();
        try {
            arr.put(new JSONObject().put("role", "system").put("content", sistema));
            arr.put(new JSONObject().put("role", "user").put("content", usuario));
        } catch (Exception ignored) {
            // JSONObject con strings no debería fallar
        }
        return arr;
    }

    private static String extraerTexto(JSONObject r) {
        if (r == null) return "";
        try {
            JSONArray choices = r.optJSONArray("choices");
            if (choices != null && choices.length() > 0) {
                JSONObject msg = choices.optJSONObject(0) == null
                        ? null : choices.optJSONObject(0).optJSONObject("message");
                if (msg != null && msg.has("content")) return msg.optString("content");
                if (choices.optJSONObject(0) != null) return choices.optJSONObject(0).optString("text");
            }
        } catch (Exception ignored) {
            // se prueban otros formatos
        }
        for (String clave : new String[]{"content", "text", "respuesta", "message", "output"}) {
            String v = r.optString(clave, "");
            if (!v.isEmpty()) return v;
        }
        return r.toString();
    }

    private static final String SISTEMA_IA =
            "Eres el asistente de terminal de FreeLLMAPI en Android. El entorno es /system/bin/sh "
                    + "en el sandbox de una app Android (sin root salvo que se indique lo contrario; "
                    + "herramientas típicas: toybox/busybox básico, ls, cat, grep, find, ps, getprop, "
                    + "dumpsys puede estar limitado). Responde en español. Cuando propongas un comando, "
                    + "ponlo SOLO dentro de un bloque ```bash ... ``` (un único comando o tubería) y "
                    + "después explica en 2-3 frases qué hace y qué riesgos tiene. Nunca propongas "
                    + "comandos destructivos sin avisar del riesgo.";

    // Orígenes de respuesta IA: propuesta (33), correccion (34),
    // conclusion (33 tras ejecutar) y pregunta (35).
    private static void pedirComandoIa(Estado e, String peticion) {
        if (peticion.isEmpty()) {
            Ui.toast(e.ctx, "Describe qué quieres hacer");
            return;
        }
        e.tuTexto = peticion;
        if (MODO_IA_TERMINAL.equals(e.modo)) {
            e.pasoFlujo = 1;
            refrescarPanelModo(e);
        }
        mostrarPensando(e, "La IA está decidiendo un comando…");
        final int gen = e.iaGeneracion;
        String usuario = "Acceso actual: " + acceso(e) + ". Directorio: " + e.cwd.getAbsolutePath()
                + "\nPetición: " + peticion;
        Api.chat(mensajes(SISTEMA_IA, usuario), modelo(e), new Api.JCb() {
            @Override public void ok(JSONObject r) {
                MAIN.post(() -> {
                    if (gen == e.iaGeneracion) mostrarPropuesta(e, extraerTexto(r), "propuesta");
                });
            }
            @Override public void err(String msg) {
                MAIN.post(() -> {
                    if (gen == e.iaGeneracion) mostrarErrorIa(e, msg);
                });
            }
        });
    }

    private static void corregirConIa(Estado e, String cmd) {
        e.tuTexto = cmd;
        if (MODO_IA_MANUAL.equals(e.modo)) refrescarPanelModo(e);
        mostrarPensando(e, "La IA está completando/corrigiendo tu comando…");
        final int gen = e.iaGeneracion;
        String usuario = "Acceso actual: " + acceso(e) + ". Directorio: " + e.cwd.getAbsolutePath()
                + "\nCompleta o corrige este comando si hace falta. Responde EXACTAMENTE con "
                + "estas secciones:\n"
                + "Comando completado:\n```bash\n<un único comando>\n```\n"
                + "Explicación: <qué hace y qué cambiaste>\n"
                + "Interpretación: <qué quiere conseguir el usuario>\n"
                + "Siguiente paso: <qué recomiendas después>\n"
                + "Si el comando ya está bien, devuélvelo igual en el bloque bash.\n"
                + "Comando: " + cmd;
        Api.chat(mensajes(SISTEMA_IA, usuario), modelo(e), new Api.JCb() {
            @Override public void ok(JSONObject r) {
                MAIN.post(() -> {
                    if (gen == e.iaGeneracion) mostrarPropuesta(e, extraerTexto(r), "correccion");
                });
            }
            @Override public void err(String msg) {
                MAIN.post(() -> {
                    if (gen == e.iaGeneracion) mostrarErrorIa(e, msg);
                });
            }
        });
    }

    private static void interpretarSalida(Estado e, String cmd, String salida, int exit) {
        mostrarPensando(e, "La IA está interpretando la salida…");
        final int gen = e.iaGeneracion;
        String recorte = salida == null ? "" : salida;
        if (recorte.length() > 6000) recorte = recorte.substring(recorte.length() - 6000);
        String usuario = "Comando ejecutado: " + cmd + "\nCódigo de salida: "
                + (exit == Integer.MIN_VALUE || exit == -1 ? "desconocido" : exit)
                + "\nSalida:\n" + recorte
                + "\n\nInterpreta la salida en español: qué significa, si hubo error cuál es la causa "
                + "probable y qué comando siguiente recomiendas (si recomiendas uno, ponlo en un "
                + "bloque ```bash ... ```).";
        Api.chat(mensajes(SISTEMA_IA, usuario), modelo(e), new Api.JCb() {
            @Override public void ok(JSONObject r) {
                MAIN.post(() -> {
                    if (gen == e.iaGeneracion) mostrarPropuesta(e, extraerTexto(r), "conclusion");
                });
            }
            @Override public void err(String msg) {
                MAIN.post(() -> {
                    if (gen == e.iaGeneracion) mostrarErrorIa(e, msg);
                });
            }
        });
    }

    /** IA Pregunta (35): consulta libre a la IA vía motor, sin ejecutar nada. */
    private static void preguntarIa(Estado e, String pregunta) {
        mostrarPensando(e, "La IA está respondiendo tu pregunta…");
        final int gen = e.iaGeneracion;
        String usuario = "Pregunta del usuario desde la terminal manual (directorio "
                + e.cwd.getAbsolutePath() + ", acceso " + acceso(e) + "):\n" + pregunta
                + "\nResponde en español, breve y útil. Solo incluye un bloque ```bash``` si "
                + "un comando ayuda de verdad; no se ejecutará sin que el usuario lo confirme.";
        Api.chat(mensajes(SISTEMA_IA, usuario), modelo(e), new Api.JCb() {
            @Override public void ok(JSONObject r) {
                MAIN.post(() -> {
                    if (gen == e.iaGeneracion) mostrarPropuesta(e, extraerTexto(r), "pregunta");
                });
            }
            @Override public void err(String msg) {
                MAIN.post(() -> {
                    if (gen == e.iaGeneracion) mostrarErrorIa(e, msg);
                });
            }
        });
    }

    private static void mostrarPensando(Estado e, String texto) {
        MAIN.post(() -> {
            e.zonaPropuesta.removeAllViews();
            LinearLayout tarjeta = tarjetaCol(e);
            tarjeta.addView(Ui.tv(e.ctx, "🤖 " + texto, 14, C_ACENTO, false));
            e.zonaPropuesta.addView(tarjeta);
            scrollA(e, e.zonaPropuesta);
        });
    }

    private static void mostrarErrorIa(Estado e, String msg) {
        e.zonaPropuesta.removeAllViews();
        LinearLayout tarjeta = tarjetaCol(e);
        tarjeta.addView(Ui.tv(e.ctx, "La IA no respondió", 14, C_PELIGRO, true));
        tarjeta.addView(Ui.tv(e.ctx, msg == null ? "Error desconocido" : msg, 13, Tema.texto, false));
        tarjeta.addView(Ui.btn(e.ctx, "Cerrar", false, v -> e.zonaPropuesta.removeAllViews()));
        e.zonaPropuesta.addView(tarjeta);
        if (MODO_IA_TERMINAL.equals(e.modo)) {
            e.pasoFlujo = 0;
            e.conclusionTexto = "La IA no respondió: " + (msg == null ? "error desconocido" : msg);
            refrescarPanelModo(e);
        }
    }

    /**
     * Muestra la respuesta de la IA según el modo/organización:
     * 34 rellena los pasos 2 y 3; 33 actualiza flujo/conclusión/evidencia y,
     * si el comando es sensible, pide Permitir/Denegar; en manual/pregunta
     * usa la tarjeta genérica editable, siempre con confirmación.
     */
    private static void mostrarPropuesta(Estado e, String respuesta, String origen) {
        String comando = extraerComando(respuesta);
        String texto = respuesta == null ? "" : respuesta.trim();

        if ("correccion".equals(origen) && MODO_IA_MANUAL.equals(e.modo)) {
            e.zonaPropuesta.removeAllViews();
            e.comandoCompletado = comando == null ? "" : comando;
            e.comandoPropuesto = comando == null ? "" : comando;
            e.explicacionIa = seccionIa(texto, "Explicación", "Interpretación");
            e.interpretacionIa = seccionIa(texto, "Interpretación", "Siguiente paso");
            e.siguientePasoIa = seccionIa(texto, "Siguiente paso", null);
            if (e.explicacionIa.isEmpty()) {
                e.explicacionIa = texto.replaceAll("(?s)```.*?```", "").trim();
            }
            if (e.interpretacionIa.isEmpty()) e.interpretacionIa = "—";
            if (e.siguientePasoIa.isEmpty()) {
                e.siguientePasoIa = "Revisa el comando y decide en el paso 3.";
            }
            e.resultadoTexto = e.comandoPropuesto.isEmpty()
                    ? "La IA no propuso un comando ejecutable; revisa la explicación."
                    : "Esperando tu decisión en el paso 3 (Ejecutar / Editar / Cancelar).";
            refrescarPanelModo(e);
            scrollA(e, e.panelModo);
            return;
        }

        if (MODO_IA_TERMINAL.equals(e.modo) && "conclusion".equals(origen)) {
            e.pasoFlujo = 4;
            e.conclusionTexto = texto.isEmpty() ? "La IA no devolvió conclusión." : texto;
            refrescarPanelModo(e);
            if (comando == null || comando.isEmpty()) {
                e.zonaPropuesta.removeAllViews();
                return;
            }
            // Siguiente comando recomendado: tarjeta editable sin repetir la conclusión.
            mostrarTarjetaComando(e, "Siguiente comando recomendado por la IA", "", comando);
            return;
        }

        if (MODO_IA_TERMINAL.equals(e.modo) && "propuesta".equals(origen)) {
            e.pasoFlujo = 2;
            e.conclusionTexto = comando == null || comando.isEmpty()
                    ? texto
                    : "Comando propuesto por la IA"
                            + (e.supervisar
                                    ? ", esperando tu confirmación (Supervisar activado)."
                                    : " (Supervisar desactivado).")
                            + "\n" + texto.replaceAll("(?s)```.*?```", "").trim();
            if (comando != null && !comando.isEmpty()) {
                e.evidenciaTexto = "Comando propuesto: " + comando
                        + "\nDirectorio: " + e.cwd.getAbsolutePath()
                        + "\nAcceso: " + acceso(e)
                        + (esPeligroso(comando) ? "\n⚠ Acción sensible: requiere Permitir/Denegar" : "");
            }
            refrescarPanelModo(e);
            if (comando == null || comando.isEmpty()) {
                e.zonaPropuesta.removeAllViews();
                return;
            }
            if (esPeligroso(comando)) {
                e.zonaPropuesta.removeAllViews();
                mostrarConfirmacionSensible(e, comando, true);
                return;
            }
            if (!e.supervisar) {
                e.zonaPropuesta.removeAllViews();
                imprimir(e, "\n[Supervisar desactivado: la IA ejecuta el comando propuesto]\n");
                ejecutar(e, comando, true);
                return;
            }
            mostrarTarjetaComando(e, "🧠 Comando propuesto por la IA", "", comando);
            return;
        }

        // Manual (pregunta) y resto: tarjeta genérica con la respuesta completa.
        mostrarTarjetaComando(e, "🤖 Respuesta de la IA", texto, comando);
    }

    private static void mostrarTarjetaComando(Estado e, String titulo, String texto,
                                              String comando) {
        e.zonaPropuesta.removeAllViews();
        LinearLayout tarjeta = tarjetaCol(e);
        tarjeta.addView(Ui.tv(e.ctx, titulo, 15, C_ACENTO, true));
        if (texto != null && !texto.isEmpty()) {
            tarjeta.addView(Ui.tv(e.ctx, texto, 13, Tema.texto, false));
        }
        if (comando != null && !comando.isEmpty()) {
            tarjeta.addView(Ui.espacio(e.ctx, 6));
            tarjeta.addView(Ui.tv(e.ctx,
                    "Comando propuesto (puedes editarlo). No se ejecutará hasta que confirmes:",
                    12, Tema.tenue, false));
            EditText editable = Ui.input(e.ctx, "Comando", false);
            editable.setTypeface(Typeface.MONOSPACE);
            editable.setText(comando);
            editable.setSelection(comando.length());
            if (esPeligroso(comando)) {
                tarjeta.addView(Ui.tv(e.ctx,
                        "⚠ Este comando parece peligroso (borrado/escritura de disco).",
                        13, C_PELIGRO, true));
            }
            tarjeta.addView(editable);
            LinearLayout fila = Ui.row(e.ctx);
            Button ejecutarBtn = Ui.btn(e.ctx, "Confirmar y ejecutar", true, v -> {
                String cmd = editable.getText().toString().trim();
                e.zonaPropuesta.removeAllViews();
                ejecutarConChequeo(e, cmd, true);
            });
            ejecutarBtn.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            fila.addView(ejecutarBtn);
            fila.addView(Ui.btn(e.ctx, "Pasar a la entrada", false, v -> {
                e.entrada.setText(editable.getText().toString().trim());
                e.entrada.setSelection(e.entrada.getText().length());
                e.zonaPropuesta.removeAllViews();
            }));
            fila.addView(Ui.btn(e.ctx, "Cancelar", false, v -> e.zonaPropuesta.removeAllViews()));
            tarjeta.addView(fila);
        } else {
            tarjeta.addView(Ui.btn(e.ctx, "Cerrar", false, v -> e.zonaPropuesta.removeAllViews()));
        }
        e.zonaPropuesta.addView(tarjeta);
        scrollA(e, e.zonaPropuesta);
    }

    /** Extrae una sección «Título: …» de la respuesta estructurada de la IA (34). */
    private static String seccionIa(String texto, String titulo, String siguiente) {
        if (texto == null) return "";
        Pattern p = Pattern.compile("(?is)" + Pattern.quote(titulo) + "\\s*:\\s*(.*?)"
                + (siguiente == null ? "$" : "(?=" + Pattern.quote(siguiente) + "\\s*:|$)"));
        Matcher m = p.matcher(texto);
        if (!m.find()) return "";
        return m.group(1).replaceAll("(?s)```.*?```", "").trim();
    }

    private static String extraerComando(String respuesta) {
        if (respuesta == null) return null;
        Matcher m = Pattern.compile("```(?:bash|sh|shell)?\\s*\\n?([\\s\\S]*?)```").matcher(respuesta);
        if (m.find()) {
            String bloque = m.group(1).trim();
            String[] lineas = bloque.split("\n");
            List<String> utiles = new ArrayList<>();
            for (String l : lineas) {
                String t = l.trim();
                if (!t.isEmpty() && !t.startsWith("#")) utiles.add(t.startsWith("$ ") ? t.substring(2) : t);
            }
            if (utiles.isEmpty()) return null;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < utiles.size(); i++) {
                if (i > 0) sb.append(" && ");
                sb.append(utiles.get(i));
            }
            return sb.toString();
        }
        for (String linea : respuesta.split("\n")) {
            String t = linea.trim();
            if (t.startsWith("$ ")) return t.substring(2).trim();
        }
        return null;
    }

    // ------------------------------------------------------------------ distribuciones (32 · 1)

    private static final class Distro {
        final String id, nombre, corto, desc, corta, icono, min, normal, completo, url;
        final int color;
        // Peso real verificado por HEAD (2026-12-19) y motivo exacto
        // cuando no hay rootfs ARM64 oficial estable verificable.
        long bytesMin;
        String motivo;
        Distro(String id, String nombre, String corto, String desc, String corta,
               String icono, int color, String min, String normal, String completo, String url) {
            this.id = id; this.nombre = nombre; this.corto = corto; this.desc = desc;
            this.corta = corta; this.icono = icono; this.color = color;
            this.min = min; this.normal = normal; this.completo = completo; this.url = url;
        }
        Distro conPeso(long bytes) { this.bytesMin = bytes; return this; }
        Distro conMotivo(String m) { this.motivo = m; return this; }
    }

    // Tamaños ORIENTATIVOS (rootfs típico), no medidos: se marcan como tales en la UI.
    // Solo Alpine tiene URL rootfs ARM64 oficial y estable verificada en esta versión.
    private static final Distro[] DISTROS = {
            new Distro("termux", "Termux", "Termux", "Termux completo dentro de FreeLLMAPI: bootstrap oficial, bash, apt/pkg y complementos internos.", "Base Android", ">_", 0xFF00E5FF, "33 MB descarga", "≈99 MB instalado", "según paquetes", null),
            new Distro("kali", "Kali Linux", "Kali", "Pentesting (rootfs tipo Kali NetHunter/Kali ARM).", "Pentesting", "K", 0xFFF85149, "≈300 MB", "≈1,5 GB", "≈4 GB+", null).conMotivo("Kali no publica rootfs ARM64 genérico estable; NetHunter es para su app/kernel y no se verificó aquí"),
            new Distro("parrot", "Parrot OS", "Parrot", "Seguridad y privacidad.", "Seguridad", "P", 0xFF3FB950, "≈350 MB", "≈1,4 GB", "≈3,5 GB+", null).conMotivo("Parrot no publica rootfs ARM64 oficial estable verificable"),
            new Distro("debian", "Debian", "Debian", "Estable, base de muchas distros.", "Estable", "D", 0xFFD946EF, "≈80 MB", "≈400 MB", "≈1,2 GB", "https://images.linuxcontainers.org/images/debian/bookworm/arm64/default/20261218_05%3A24/rootfs.tar.xz").conPeso(94956700L),
            new Distro("ubuntu", "Ubuntu", "Ubuntu", "La más popular para escritorio/servidor.", "Popular", "U", 0xFFF97316, "≈90 MB", "≈500 MB", "≈1,5 GB", "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.3-base-arm64.tar.gz").conPeso(29865086L),
            new Distro("arch", "Arch Linux", "Arch", "Rolling release, mínima y actual.", "Rolling", "A", 0xFF4CC2FF, "≈150 MB", "≈600 MB", "≈1,8 GB", "http://os.archlinuxarm.org/os/ArchLinuxARM-aarch64-latest.tar.gz").conPeso(829367415L),
            new Distro("fedora", "Fedora", "Fedora", "Puntera, base de RHEL.", "Innovador", "f", 0xFF8B5CF6, "≈180 MB", "≈700 MB", "≈2 GB", null).conMotivo("Fedora Container Base ARM64 cambia de nombre por versión y no se verificó una URL estable"),
            new Distro("alpine", "Alpine Linux", "Alpine", "Mínima (musl), ideal para contenedores.", "Ligero", "Al", 0xFF38BDF8, "≈4 MB", "≈60 MB", "≈300 MB",
                    "https://dl-cdn.alpinelinux.org/alpine/v3.20/releases/aarch64/alpine-minirootfs-3.20.3-aarch64.tar.gz").conPeso(3947906L),
            new Distro("nethunter", "NetHunter Rootless", "NetHunter", "Kali NetHunter sin root (proot).", "Sin root", "N", 0xFFF85149, "≈300 MB", "≈1,2 GB", "≈3 GB+", null).conMotivo("NetHunter Rootless depende de su app y rootfs no verificado dentro de FreeLLMAPI"),
            new Distro("blackarch", "BlackArch", "BlackArch", "Arch con repositorio de seguridad.", "Seguridad", "B", 0xFF9AA7B4, "≈400 MB", "≈1,8 GB", "≈5 GB+", null).conMotivo("BlackArch no publica rootfs ARM64 oficial"),
            new Distro("backbox", "BackBox", "BackBox", "Ubuntu orientada a pentesting.", "Pentesting", "Bb", 0xFF3FB950, "≈350 MB", "≈1,3 GB", "≈3 GB+", null).conMotivo("BackBox no publica rootfs ARM64 oficial"),
            new Distro("pentoo", "Pentoo", "Pentoo", "Gentoo orientada a pentesting.", "Pentesting", "Pe", 0xFFD29922, "≈400 MB", "≈1,6 GB", "≈4 GB+", null).conMotivo("Pentoo no publica rootfs ARM64 oficial estable"),
            new Distro("opensuse", "openSUSE", "openSUSE", "Tumbleweed/Leap, YaST.", "YaST", "oS", 0xFF3FB950, "≈200 MB", "≈800 MB", "≈2,2 GB", null).conMotivo("openSUSE rootfs aarch64 no respondió con peso verificable en la comprobación"),
            new Distro("void", "Void Linux", "Void", "Independiente, runit, musl/glibc.", "runit", "V", 0xFF4CC2FF, "≈90 MB", "≈400 MB", "≈1 GB", "https://repo-default.voidlinux.org/live/current/void-aarch64-ROOTFS-20250202.tar.xz").conPeso(45789416L),
            new Distro("gentoo", "Gentoo", "Gentoo", "Compila desde fuentes (stage3).", "Fuentes", "G", 0xFF8B5CF6, "≈250 MB", "≈1 GB", "≈3 GB+", "https://distfiles.gentoo.org/releases/arm64/autobuilds/current-stage3-arm64-systemd/stage3-arm64-systemd-20261213T224835Z.tar.xz").conPeso(259234400L),
            new Distro("manjaro", "Manjaro", "Manjaro", "Arch amigable.", "Amigable", "M", 0xFF3FB950, "≈300 MB", "≈1,2 GB", "≈3 GB", null).conMotivo("Manjaro ARM no publica rootfs genérico estable verificable"),
            new Distro("artix", "Artix Linux", "Artix", "Arch sin systemd.", "Sin systemd", "Ar", 0xFF38BDF8, "≈200 MB", "≈800 MB", "≈2 GB", null).conMotivo("Artix no publica rootfs ARM64 oficial"),
            new Distro("nixos", "NixOS", "NixOS", "Declarativa y reproducible.", "Declarativa", "Nx", 0xFF4CC2FF, "≈300 MB", "≈1,2 GB", "≈3 GB+", null).conMotivo("NixOS no publica rootfs tar ARM64 genérico para proot"),
    };

    private static Distro distroSeleccionada(Estado e) {
        for (Distro d : DISTROS) if (d.id.equals(e.distroSel)) return d;
        return DISTROS[0];
    }

    private static File archivoDistro(Estado e, Distro d) {
        File dir = new File(e.ctx.getFilesDir(), "distros");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return new File(dir, d.id + "-rootfs.tar.gz");
    }

    /** Rejilla de distribuciones (icono + nombre + PRÓXIMAMENTE + descripción). */
    private static void refrescarDistros(Estado e) {
        if (e.zonaDistros == null) return;
        e.zonaDistros.removeAllViews();
        for (int i = 0; i < DISTROS.length; i += 3) {
            LinearLayout fila = Ui.row(e.ctx);
            fila.setGravity(Gravity.TOP);
            for (int j = i; j < Math.min(i + 3, DISTROS.length); j++) {
                fila.addView(celdaDistro(e, DISTROS[j]),
                        new LinearLayout.LayoutParams(0, -2, 1f));
            }
            e.zonaDistros.addView(fila);
        }
        refrescarDetalleDistro(e);
    }

    private static View celdaDistro(Estado e, Distro d) {
        File archivo = archivoDistro(e, d);
        boolean descargada = archivo.isFile() && archivo.length() > 0;
        boolean instalada = new File(new File(e.ctx.getFilesDir(), "distros"),
                d.id + "/rootfs").isDirectory();
        // ACTIVO/seleccionado SOLO si está descargada y seleccionada;
        // Termux activo si su bootstrap está instalado y seleccionado.
        boolean activa = "termux".equals(d.id)
                ? TermuxInterno.instalado(e.ctx) && d.id.equals(e.distroSel)
                : (descargada || instalada) && d.id.equals(e.distroSel);
        LinearLayout celda = Ui.col(e.ctx);
        celda.setGravity(Gravity.CENTER_HORIZONTAL);
        celda.setBackground(Tema.boton(activa));
        celda.setPadding(Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 8));
        celda.setMinimumHeight(Ui.dp(e.ctx, 160));
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2);
        lp.setMargins(Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3));
        celda.setLayoutParams(lp);
        celda.addView(Omega.icono(e.ctx, d.icono, d.color, 50));
        celda.addView(Ui.uniforme(centrado(e, (activa ? "✓ " : "") + d.corto, 14,
                activa ? Tema.sobreAcento : Tema.texto, true), 2));
        if (d.id.equals(e.distroProgresoId)) {
            // Progreso 0-100 bajo el nombre, sustituyendo PRÓXIMAMENTE.
            ProgressBar barra = new ProgressBar(e.ctx, null,
                    android.R.attr.progressBarStyleHorizontal);
            barra.setMax(100);
            barra.setLayoutParams(Ui.lp(-1, Ui.dp(e.ctx, 8)));
            celda.addView(barra);
            TextView prog = centrado(e, "0 %", 10, Omega.CIAN, true);
            celda.addView(prog);
            e.barraCeldaDistro = barra;
            e.progresoCeldaDistro = prog;
        } else if ("termux".equals(d.id)) {
            celda.addView(centrado(e,
                    TermuxInterno.instalado(e.ctx)
                            ? (activa ? "● ACTIVO" : "● instalado")
                            : "○ instalar",
                    10, TermuxInterno.instalado(e.ctx) ? C_EXITO : C_AVISO, true));
        } else if (instalada) {
            celda.addView(centrado(e, activa ? "● ACTIVO" : "● instalada",
                    10, C_EXITO, true));
        } else if (descargada) {
            celda.addView(centrado(e, activa ? "● ACTIVO" : "⬇ descargada",
                    10, C_EXITO, true));
        } else if (d.url != null) {
            celda.addView(centrado(e, "⬇ descargar · "
                            + formatoBytes(d.bytesMin), 10, Omega.CIAN, true));
        } else {
            celda.addView(Omega.proximamente(e.ctx));
        }
        celda.addView(Ui.uniforme(centrado(e, d.corta, 11,
                activa ? Tema.sobreAcento : Tema.tenue, false), 2));
        celda.addView(centrado(e,
                "termux".equals(d.id)
                        ? (TermuxInterno.instalado(e.ctx) ? "bootstrap ✓" : tamanoNivel(e, d))
                        : descargada ? formatoBytes(archivo.length())
                        : d.bytesMin > 0 ? "Mínima " + formatoBytes(d.bytesMin)
                        : tamanoNivel(e, d), 10,
                descargada ? C_EXITO : (activa ? Tema.sobreAcento : Tema.tenue), false));
        celda.setOnClickListener(v -> {
            // 082-099 clonadas; el diálogo real es el 100.
            if ("manjaro".equals(d.id) || "artix".equals(d.id)
                    || "nixos".equals(d.id)) {
                e.act.mostrar(vistaDistro097(e.act, d.id), d.corto);
            } else if ("pentoo".equals(d.id) || "opensuse".equals(d.id)
                    || "void".equals(d.id) || "gentoo".equals(d.id)) {
                e.act.mostrar(vistaDistro093(e.act, d.id), d.corto);
            } else if ("alpine".equals(d.id) || "nethunter".equals(d.id)
                    || "blackarch".equals(d.id) || "backbox".equals(d.id)) {
                e.act.mostrar(vistaDistro089(e.act, d.id), d.corto);
            } else if ("termux".equals(d.id) || "kali".equals(d.id)
                    || "parrot".equals(d.id) || "debian".equals(d.id)
                    || "ubuntu".equals(d.id) || "arch".equals(d.id)
                    || "fedora".equals(d.id)) {
                e.act.mostrar(vistaDistroClon(e.act, d.id), d.corto);
            } else {
                dialogoDistro(e, d);
            }
        });
        return celda;
    }

    /** Diálogo futurista de distribución: Descargar + niveles con
     *  pesos reales verificados; Normal/Completa PRÓXIMAMENTE con
     *  motivo (paquetes tras el primer login, peso no fijable). */
    private static void dialogoDistro(final Estado e,
            final Distro d) {
        if ("termux".equals(d.id)) {
            e.distroSel = d.id;
            Prefs.put(Prefs.K_TERMINAL_DISTRO, e.distroSel);
            refrescarDistros(e);
            Ui.toast(e.ctx, TermuxInterno.instalado(e.ctx)
                    ? "Termux ACTIVO"
                    : "Instala el bootstrap abajo en Terminal");
            return;
        }
        // 100: el diálogo real con la organización clonada.
        final AlertDialog[] ref = new AlertDialog[1];
        ScrollView scroll = new ScrollView(e.ctx);
        scroll.addView(construirDialogo100(e, d, new Runnable() {
            public void run() {
                if (ref[0] != null) ref[0].dismiss();
                refrescarDistros(e);
            }
        }, new Runnable() {
            public void run() {
                if (ref[0] != null) ref[0].dismiss();
                dialogoDistro(e, d);
            }
        }));
        ref[0] = TermuxEstilo.crearDialogo(e.ctx, scroll);
        ref[0].show();
    }

    private static void refrescarDetalleDistro(Estado e) {
        if (e.zonaDetalleDistro == null) return;
        e.zonaDetalleDistro.removeAllViews();
        Distro d = distroSeleccionada(e);
        File archivo = archivoDistro(e, d);
        boolean descargada = archivo.isFile() && archivo.length() > 0;

        LinearLayout col = Ui.col(e.ctx);
        col.addView(Ui.espacio(e.ctx, 8));
        LinearLayout filaNombre = Ui.row(e.ctx);
        filaNombre.addView(Omega.icono(e.ctx, d.icono, d.color, 36));
        LinearLayout textos = Ui.col(e.ctx);
        textos.setPadding(Ui.dp(e.ctx, 8), 0, 0, 0);
        textos.addView(Ui.tv(e.ctx, d.nombre, 16, Tema.texto, true));
        if ("termux".equals(d.id)) {
            textos.addView(Ui.tv(e.ctx,
                    TermuxInterno.instalado(e.ctx) ? "● ACTIVO" : "○ No instalado",
                    11, TermuxInterno.instalado(e.ctx) ? C_EXITO : C_AVISO, true));
        } else {
            TextView prox = Omega.proximamente(e.ctx);
            prox.setGravity(Gravity.START);
            textos.addView(prox);
        }
        filaNombre.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(filaNombre);
        col.addView(Ui.tv(e.ctx, d.desc, 12, Tema.tenue, false));
        col.addView(Ui.tv(e.ctx,
                "Tamaños orientativos — Mínimo: " + d.min + " · Normal: " + d.normal
                        + " · Completo: " + d.completo
                        + " (elegido: " + nombreNivel(e.nivelSel) + ")",
                11, Tema.tenue, false));
        e.estadoDescargaDetalle = Ui.tv(e.ctx,
                "termux".equals(d.id)
                        ? (TermuxInterno.instalado(e.ctx)
                                ? "Estado: ACTIVO · " + TermuxInterno.BOOTSTRAP_VERSION
                                        + " en " + TermuxInterno.prefix(e.ctx).getAbsolutePath()
                                : "Estado: no instalado · bootstrap oficial "
                                        + formatoBytes(TermuxInterno.BOOTSTRAP_BYTES)
                                        + " verificado SHA-256")
                        : descargada
                        ? "Estado: descargada (" + formatoBytes(archivo.length()) + ") en "
                                + archivo.getAbsolutePath()
                        : "Estado: no descargada",
                12, descargada ? C_EXITO : Tema.tenue, false);
        col.addView(e.estadoDescargaDetalle);

        e.barraDescargaDetalle = new ProgressBar(e.ctx, null,
                android.R.attr.progressBarStyleHorizontal);
        e.barraDescargaDetalle.setMax(100);
        e.barraDescargaDetalle.setProgress(descargada ? 100 : 0);
        e.barraDescargaDetalle.setVisibility(descargada ? View.VISIBLE : View.GONE);
        col.addView(e.barraDescargaDetalle);
        e.progresoDescargaDetalle = Ui.tv(e.ctx,
                descargada ? "100 % · " + formatoBytes(archivo.length()) : "", 11, Tema.tenue, false);
        e.progresoDescargaDetalle.setVisibility(descargada ? View.VISIBLE : View.GONE);
        col.addView(e.progresoDescargaDetalle);

        LinearLayout fila = Ui.row(e.ctx);
        if ("termux".equals(d.id)) {
            col.addView(Ui.tv(e.ctx,
                    "Bootstrap oficial aarch64 de termux-packages (GPLv3), "
                            + "descarga verificada o incluido en la APK; proot enlaza "
                            + "el prefijo a /data/data/com.termux para apt/pkg reales.",
                    11, Tema.tenue, false));
        } else if (d.url == null) {
            fila.addView(Ui.btnProximamente(e.ctx, "Descargar", false, v -> Ui.toast(e.ctx,
                    "PRÓXIMAMENTE: sin fuente rootfs ARM64 oficial verificada para " + d.nombre)));
            col.addView(fila);
            col.addView(Ui.tv(e.ctx,
                    "Sin fuente ARM64 verificada en esta versión: no se ofrece descarga para no "
                            + "apuntar a una URL inestable o no oficial.",
                    11, C_AVISO, false));
        } else if (!descargada) {
            Button btnDescargar = Ui.btn(e.ctx, "Descargar rootfs ARM64 (Mínimo)", true, v ->
                    descargarDistro(e, d, e.barraDescargaDetalle,
                            e.progresoDescargaDetalle, e.estadoDescargaDetalle));
            btnDescargar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            fila.addView(btnDescargar);
            col.addView(fila);
            col.addView(Ui.tv(e.ctx, "Fuente oficial: " + d.url, 10, Tema.tenue, false));
        } else {
            fila.addView(Ui.btnProximamente(e.ctx, "Ejecutar", true,
                    v -> explicarEjecucionDistro(e, d, archivo)));
            fila.addView(Ui.btn(e.ctx, "Eliminar", false, v -> {
                if (archivo.delete()) {
                    Prefs.put(Prefs.K_DISTRO_PREFIJO + d.id, "");
                    Ui.toast(e.ctx, d.nombre + " eliminada");
                } else {
                    Ui.toast(e.ctx, "No se pudo eliminar el archivo");
                }
                refrescarDistros(e);
            }));
            col.addView(fila);
        }
        e.zonaDetalleDistro.addView(col);
    }

    private static void explicarEjecucionDistro(Estado e, Distro d, File archivo) {
        boolean hayProot = new File("/system/bin/proot").exists()
                || new File(e.ctx.getFilesDir(), "bin/proot").exists();
        String msg = hayProot
                ? "PRÓXIMAMENTE\n\nSe detectó un binario proot, pero esta versión aún no integra "
                        + "el lanzador (extracción del rootfs, binds y fake-root). El rootfs "
                        + "queda registrado en:\n" + archivo.getAbsolutePath()
                : "PRÓXIMAMENTE\n\nproot va dentro de la APK (libproot.so) para Termux/apt, pero aún falta el lanzador de rootfs; sin ese lanzador (o root con "
                        + "chroot) un rootfs no se puede ejecutar en Android. No se finge la "
                        + "ejecución.\n\nEl rootfs de " + d.nombre + " está descargado y "
                        + "registrado en:\n" + archivo.getAbsolutePath()
                        + "\n\nCuando se integre el lanzador de rootfs, podrá lanzarse desde aquí.";
        Ui.dialogo(e.ctx)
                .setTitle("Ejecutar " + d.nombre)
                .setMessage(msg)
                .setPositiveButton("Entendido", null)
                .show();
    }

    private static void descargarDistro(Estado e, Distro d, ProgressBar barra,
                                        TextView progreso, TextView estado) {
        if (e.descargandoId != null) {
            Ui.toast(e.ctx, "Ya hay una descarga en curso: " + e.descargandoId);
            return;
        }
        e.descargandoId = d.id;
        e.cancelarDescarga = false;
        if (barra != null) {
            barra.setVisibility(View.VISIBLE);
            barra.setProgress(0);
        }
        if (progreso != null) {
            progreso.setVisibility(View.VISIBLE);
            progreso.setText("0 % · 0 B");
        }
        if (estado != null) {
            estado.setText("Estado: descargando…");
            estado.setTextColor(C_ACENTO);
        }

        File destino = archivoDistro(e, d);
        File parcial = new File(destino.getParentFile(), destino.getName() + ".part");
        long inicioDescarga = System.currentTimeMillis();

        new Thread(() -> {
            String error = null;
            long total = -1;
            long leidos = 0;
            try {
                Red.Opciones op = new Red.Opciones();
                op.timeoutConexionMs = 15000;
                op.timeoutLecturaMs = 30000;
                op.sufijoErrorHttp = " al descargar " + d.nombre;
                op.cancelacion = () -> e.cancelarDescarga;
                op.mensajeCancelacion = "descarga cancelada por el usuario";
                op.intervaloAvisoMs = 150;
                op.alAbrir = conn -> e.conexionDescarga = conn;
                op.progreso = (l, t) -> {
                    int pct = t > 0 ? (int) Math.min(99, l * 100 / t) : 0;
                    double segundos = Math.max(0.1,
                            (System.currentTimeMillis() - inicioDescarga) / 1000.0);
                    long velocidad = (long) (l / segundos);
                    String tiempo = (t > 0 && velocidad > 0)
                            ? formatoTiempo((t - l) / velocidad) : "--:--";
                    String textoProg = pct + " % · " + formatoBytes(l)
                            + (t > 0 ? " de " + formatoBytes(t) : "")
                            + " · " + l + " bytes · "
                            + formatoVelocidad(velocidad);
                    MAIN.post(() -> {
                        if (barra != null) barra.setProgress(pct);
                        if (progreso != null) progreso.setText(textoProg);
                        if (e.barraCeldaDistro != null) e.barraCeldaDistro.setProgress(pct);
                        if (e.progresoCeldaDistro != null) {
                            e.progresoCeldaDistro.setText(pct + " % · "
                                    + formatoVelocidad(velocidad));
                        }
                    });
                };
                Red.Resultado res = Red.descargarReanudable(d.url, parcial, op);
                leidos = res.hechos;
                total = res.total;
                if (e.cancelarDescarga) throw new Exception("descarga cancelada por el usuario");
                if (total > 0 && leidos != total) {
                    throw new Exception("descarga incompleta: " + leidos + " de " + total + " bytes");
                }
                verificarRootfs(parcial);
                if (destino.exists() && !destino.delete()) {
                    throw new Exception("no se pudo reemplazar el archivo anterior");
                }
                if (!parcial.renameTo(destino)) throw new Exception("no se pudo guardar el rootfs");
                long tam = destino.length();
                MAIN.post(() -> {
                    if (barra != null) barra.setProgress(100);
                    if (progreso != null) {
                        progreso.setText("100 % · " + formatoBytes(tam)
                                + " de " + formatoBytes(tam));
                    }
                });
                Prefs.put(Prefs.K_DISTRO_PREFIJO + d.id,
                        destino.getAbsolutePath() + "|" + tam + "|" + System.currentTimeMillis());
                // Instalar de verdad si es tar.gz (Alpine/Ubuntu/Arch):
                // extracción con enlaces y bits ejecutables. tar.xz
                // queda descargado y verificado; sin descompresor xz
                // en la APK no se finge instalado.
                if (d.url.endsWith(".tar.gz")) instalarRootfsGz(e, d, destino);
            } catch (Exception ex) {
                error = ex.getMessage() == null ? ex.toString() : ex.getMessage()
                        + " · parcial conservado para reanudar";
            } finally {
                e.conexionDescarga = null;
                e.descargandoId = null;
                e.distroProgresoId = null;
                String errFinal = error;
                long leidosFinal = leidos;
                long totalFinal = total;
                MAIN.post(() -> {
                    if (errFinal != null) {
                        if (estado != null) {
                            estado.setText("Estado: no descargada (falló: " + errFinal + ")");
                            estado.setTextColor(C_PELIGRO);
                        }
                        if (progreso != null) progreso.setText("Descarga interrumpida: " + errFinal);
                        int pct = totalFinal > 0
                                ? (int) Math.min(100, leidosFinal * 100 / totalFinal) : 0;
                    } else {
                        Ui.toast(e.ctx, d.nombre + " descargada");
                    }
                    refrescarDistros(e);
                });
            }
        }, "descarga-distro").start();
    }

    /** Verifica cabecera gzip o xz del rootfs descargado. */
    private static void verificarRootfs(File f) throws Exception {
        byte[] magia = new byte[6];
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            if (in.read(magia) < 6) throw new Exception("rootfs truncado");
        }
        boolean gz = (magia[0] & 0xFF) == 0x1F && (magia[1] & 0xFF) == 0x8B;
        boolean xz = (magia[0] & 0xFF) == 0xFD && magia[1] == '7'
                && magia[2] == 'z' && magia[3] == 'X' && magia[4] == 'Z';
        if (!gz && !xz) throw new Exception("el archivo no es un rootfs tar.gz/tar.xz válido");
    }

    /** Extrae un rootfs tar.gz a distros/<id>/rootfs (instalación real). */
    private static void instalarRootfsGz(Estado e, Distro d, File archivo)
            throws Exception {
        File destino = new File(new File(e.ctx.getFilesDir(), "distros"),
                d.id + "/rootfs");
        destino.mkdirs();
        String base = destino.getCanonicalPath();
        byte[] cabecera = new byte[512];
        try (java.util.zip.GZIPInputStream in = new java.util.zip.GZIPInputStream(
                new java.io.FileInputStream(archivo))) {
            while (true) {
                int leidos = leerExacto(in, cabecera);
                if (leidos < 512) break;
                String nombre = textoTar(cabecera, 0, 100);
                if (nombre.isEmpty()) break;
                String prefijo = textoTar(cabecera, 345, 155);
                if (!prefijo.isEmpty()) nombre = prefijo + "/" + nombre;
                long tam = octalTar(cabecera, 124, 12);
                int modo = (int) octalTar(cabecera, 100, 8);
                char tipo = (char) cabecera[156];
                String enlace = textoTar(cabecera, 157, 100);
                File salida = new File(destino, nombre);
                if (!salida.getCanonicalPath().startsWith(base)) {
                    saltarTar(in, tam);
                    continue;
                }
                if (tipo == '5') {
                    salida.mkdirs();
                } else if (tipo == '2') {
                    salida.getParentFile().mkdirs();
                    salida.delete();
                    try {
                        android.system.Os.symlink(enlace, salida.getAbsolutePath());
                    } catch (Exception ignored) {}
                } else if (tipo == '1') {
                    salida.getParentFile().mkdirs();
                    salida.delete();
                    try {
                        android.system.Os.link(
                                new File(destino, enlace).getAbsolutePath(),
                                salida.getAbsolutePath());
                    } catch (Exception ignored) {}
                } else if (tipo == '0' || tipo == 0) {
                    salida.getParentFile().mkdirs();
                    try (java.io.FileOutputStream out =
                                 new java.io.FileOutputStream(salida)) {
                        long quedan = tam;
                        byte[] buf = new byte[8192];
                        while (quedan > 0) {
                            int n = in.read(buf, 0,
                                    (int) Math.min(buf.length, quedan));
                            if (n < 0) break;
                            out.write(buf, 0, n);
                            quedan -= n;
                        }
                    }
                    try {
                        android.system.Os.chmod(salida.getAbsolutePath(),
                                (modo & 0100) != 0 ? 0700 : 0600);
                    } catch (Exception ignored) {}
                    saltarTar(in, (512 - (tam % 512)) % 512);
                    continue;
                }
                saltarTar(in, tam + ((512 - (tam % 512)) % 512));
            }
        }
    }

    private static int leerExacto(java.io.InputStream in, byte[] buf)
            throws Exception {
        int total = 0;
        while (total < buf.length) {
            int n = in.read(buf, total, buf.length - total);
            if (n < 0) break;
            total += n;
        }
        return total;
    }

    private static void saltarTar(java.io.InputStream in, long bytes)
            throws Exception {
        long quedan = bytes;
        byte[] buf = new byte[8192];
        while (quedan > 0) {
            int n = in.read(buf, 0, (int) Math.min(buf.length, quedan));
            if (n < 0) break;
            quedan -= n;
        }
    }

    private static String textoTar(byte[] b, int off, int len) {
        int fin = off;
        while (fin < off + len && b[fin] != 0) fin++;
        return new String(b, off, fin - off,
                java.nio.charset.StandardCharsets.UTF_8).trim();
    }

    private static long octalTar(byte[] b, int off, int len) {
        String t = textoTar(b, off, len).trim();
        if (t.isEmpty()) return 0;
        try { return Long.parseLong(t, 8); } catch (Exception e) { return 0; }
    }

    private static String formatoBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb);
        return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0);
    }

    private static String formatoVelocidad(long bytesPorSegundo) {
        if (bytesPorSegundo < 1024) return bytesPorSegundo + " B/s";
        double kb = bytesPorSegundo / 1024.0;
        if (kb < 1024) return String.format(Locale.ROOT, "%.0f KB/s", kb);
        return String.format(Locale.ROOT, "%.1f MB/s", kb / 1024.0);
    }

    private static String formatoTiempo(long segundos) {
        if (segundos < 0) return "--:--";
        return String.format(Locale.ROOT, "%02d:%02d", segundos / 60, segundos % 60);
    }

    // ------------------------------------------------------------------ paquetes (32 · 3, estado real)

    private static final String[][] PAQUETES = {
            {"curl", "Transferencia HTTP/FTP desde terminal."},
            {"git", "Control de versiones."},
            {"python", "Intérprete Python (python3)."},
            {"openssh", "Cliente SSH (ssh)."},
            {"nmap", "Escaneo de puertos y descubrimiento de red."},
            {"nano", "Editor de texto en terminal."},
            {"wget", "Descarga de archivos por HTTP/FTP."},
            {"htop", "Monitor interactivo de procesos."},
            {"jq", "Procesador JSON en línea de comandos."},
            {"openssl", "Criptografía y TLS."},
            {"dig", "Consultas DNS (bind-tools)."},
            {"traceroute", "Ruta de red hasta un host."},
    };

}
