/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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
        raiz.addView(Omega.seccion(e.ctx, "ICONOS Y OPCIONES", "3 columnas", null));
        raiz.addView(seccionSesiones(e));
        raiz.addView(seccionModulos(e));

        raiz.addView(Omega.seccion(e.ctx, "TERMINAL", "toca y escribe · Enter ejecuta", null));
        e.zonaConsola = Ui.col(e.ctx);
        e.zonaConsola.addView(seccionTerminalCompartida(e));
        raiz.addView(e.zonaConsola);

        TextView aviso = Ui.tv(e.ctx, "⚠ " + accesoResumen(e), 12, C_AVISO, false);
        raiz.addView(Ui.tarjeta(e.ctx, aviso));
        raiz.addView(seccionDistribucion(e));

        e.zonaTermuxInterno = Ui.col(e.ctx);
        raiz.addView(e.zonaTermuxInterno);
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
                "Termux es real dentro de FreeLLMAPI (bootstrap oficial + proot, "
                        + "sin apps extras). El resto: 17 distribuciones con tamaños "
                        + "orientativos (rootfs típico), no medidos; el estado "
                        + "descargada/no descargada sí es real, comprobado en disco.",
                12, Tema.tenue, false));
        tarjeta.addView(Ui.tv(e.ctx,
                "⚠ Kali/Parrot/Debian y demás rootfs aún no se ejecutan (proot-distro "
                        + "sin verificar): llevan PRÓXIMAMENTE debajo del nombre y no se "
                        + "finge su ejecución. Termux no lo lleva: funciona de verdad.",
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

    private static View seccionTerminalCompartida(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        LinearLayout tarjeta = tarjetaCol(e);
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
            e.scrollSalida.setLayoutParams(Ui.lp(-1,
                    Ui.dp(e.ctx, e.consolaExpandida ? 560 : 320)));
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
        e.scrollSalida.setLayoutParams(Ui.lp(-1, Ui.dp(e.ctx, 320)));
        tarjeta.addView(e.scrollSalida);
        if (TermuxEstilo.teclasExtra()) {
            tarjeta.addView(teclasExtraConsola(e));
        }
        col.addView(tarjeta);

        e.zonaPropuesta = Ui.col(e.ctx);
        col.addView(e.zonaPropuesta);
        return col;
    }



    /** Sesiones como opciones-icono al inicio: rejilla de 3 columnas,
     *  tarjetas del mismo tamaño y acción real en cada una (antes fila
     *  de 4 y principal/ia-agent/dev sin acción al tocarlas). */
    private static View seccionSesiones(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.seccion(e.ctx, "Sesiones", "4 sesiones", null));
        String[][] sesiones = {
                {">_", "principal", "bash · activa"},
                {"🤖", "ia-agent", "escribe y la IA actúa"},
                {"⌨", "dev", "automática"},
                {"＋", "Nueva", "sesión nueva"}};
        LinearLayout fila = null;
        for (int i = 0; i < sesiones.length; i++) {
            if (i % 3 == 0) { fila = Ui.row(e.ctx); fila.setGravity(Gravity.TOP);
                fila.setPadding(Ui.dp(e.ctx, 6), 0, Ui.dp(e.ctx, 6), 0); col.addView(fila); }
            String[] ses = sesiones[i];
            LinearLayout c2 = Ui.col(e.ctx);
            c2.setGravity(Gravity.CENTER_HORIZONTAL);
            c2.addView(Omega.icono(e.ctx, ses[0], i == 0 ? Omega.CIAN : Omega.VIOLETA, 50));
            TextView n = Ui.uniforme(Ui.tv(e.ctx, ses[1], 14, Tema.texto, true), 2);
            n.setGravity(Gravity.CENTER); c2.addView(n);
            TextView d = Ui.uniforme(Ui.tv(e.ctx, ses[2], 11, Tema.tenue, false), 2);
            d.setGravity(Gravity.CENTER); c2.addView(d);
            View tarjeta = Ui.tarjeta(e.ctx, c2);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4));
            tarjeta.setLayoutParams(lp);
            final int idx = i;
            tarjeta.setOnClickListener(v -> {
                // Cada sesión cambia cómo se interpreta lo escrito y
                // lleva a la consola lista para teclear.
                if (idx == 0) e.modoTexto = "manual";
                else if (idx == 1) e.modoTexto = "ia";
                else if (idx == 2) e.modoTexto = "automatica";
                else {
                    detener(e);
                    e.imprimiendo = true;
                    e.salida.setText("");
                    e.imprimiendo = false;
                    imprimir(e, "FreeLLMAPI Terminal — nueva sesión\n");
                    imprimirPrompt(e);
                }
                Ui.toast(e.ctx, "Sesión " + ses[1] + ": " + descripcionModoTexto(e));
                scrollA(e, e.zonaConsola);
                enfocarConsola(e);
            });
            fila.addView(tarjeta);
            if (i == sesiones.length - 1) completarFila(e, fila, sesiones.length);
        }
        return col;
    }

    /** Rejilla 3 columnas de la imagen: Paquetes/Repositorios/Estilo y
     *  API/Boot/Tasker, cada una a su apartado real de Termux interno. */
    private static View seccionModulos(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.seccion(e.ctx, "Módulos Termux", "Termux", null));
        String[][] modulos = {
                {"▦", "Paquetes", "pkg · apt"}, {"🗄", "Repositorios", "sources.list"},
                {"🎨", "Estilo", "tema · fuente"}, {"</>", "API", "keys · endpoints"},
                {"⏻", "Boot", "inicio auto"}, {"⚙", "Tasker", "automatiza"},
                {"▭", "Float", "ventana flotante"}, {"▦", "Widget", "acceso directo"}};
        LinearLayout fila = null;
        for (int i = 0; i < modulos.length; i++) {
            if (i % 3 == 0) { fila = Ui.row(e.ctx); fila.setGravity(Gravity.TOP);
                fila.setPadding(Ui.dp(e.ctx, 6), 0, Ui.dp(e.ctx, 6), 0); col.addView(fila); }
            String[] m = modulos[i];
            LinearLayout c2 = Ui.col(e.ctx);
            c2.setGravity(Gravity.CENTER_HORIZONTAL);
            c2.addView(Omega.icono(e.ctx, m[0], i % 2 == 0 ? Omega.CIAN : Omega.VIOLETA, 50));
            TextView n = Ui.uniforme(Ui.tv(e.ctx, m[1], 14, Tema.texto, true), 2);
            n.setGravity(Gravity.CENTER); c2.addView(n);
            TextView d = Ui.uniforme(Ui.tv(e.ctx, m[2], 11, Tema.tenue, false), 2);
            d.setGravity(Gravity.CENTER); c2.addView(d);
            View tarjeta = Ui.tarjeta(e.ctx, c2);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4));
            tarjeta.setLayoutParams(lp);
            final String nombreModulo = m[1];
            tarjeta.setOnClickListener(v -> {
                String tag = "Paquetes".equals(nombreModulo) ? "termux-paquetes"
                        : "Repositorios".equals(nombreModulo) ? "termux-repos"
                        : "Estilo".equals(nombreModulo) ? "termux-styling"
                        : "API".equals(nombreModulo) ? "termux-api" : "termux-modulos";
                View destino = e.zonaTermuxInterno == null ? null
                        : e.zonaTermuxInterno.findViewWithTag(tag);
                scrollA(e, destino != null ? destino : e.zonaTermuxInterno);
            });
            fila.addView(tarjeta);
            if (i == modulos.length - 1) completarFila(e, fila, modulos.length);
        }
        return col;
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
        Distro(String id, String nombre, String corto, String desc, String corta,
               String icono, int color, String min, String normal, String completo, String url) {
            this.id = id; this.nombre = nombre; this.corto = corto; this.desc = desc;
            this.corta = corta; this.icono = icono; this.color = color;
            this.min = min; this.normal = normal; this.completo = completo; this.url = url;
        }
    }

    // Tamaños ORIENTATIVOS (rootfs típico), no medidos: se marcan como tales en la UI.
    // Solo Alpine tiene URL rootfs ARM64 oficial y estable verificada en esta versión.
    private static final Distro[] DISTROS = {
            new Distro("termux", "Termux", "Termux", "Termux completo dentro de FreeLLMAPI: bootstrap oficial, bash, apt/pkg y complementos internos.", "Base Android", ">_", 0xFF00E5FF, "33 MB descarga", "≈99 MB instalado", "según paquetes", null),
            new Distro("kali", "Kali Linux", "Kali", "Pentesting (rootfs tipo Kali NetHunter/Kali ARM).", "Pentesting", "K", 0xFFF85149, "≈300 MB", "≈1,5 GB", "≈4 GB+", null),
            new Distro("parrot", "Parrot OS", "Parrot", "Seguridad y privacidad.", "Seguridad", "P", 0xFF3FB950, "≈350 MB", "≈1,4 GB", "≈3,5 GB+", null),
            new Distro("debian", "Debian", "Debian", "Estable, base de muchas distros.", "Estable", "D", 0xFFD946EF, "≈80 MB", "≈400 MB", "≈1,2 GB", null),
            new Distro("ubuntu", "Ubuntu", "Ubuntu", "La más popular para escritorio/servidor.", "Popular", "U", 0xFFF97316, "≈90 MB", "≈500 MB", "≈1,5 GB", null),
            new Distro("arch", "Arch Linux", "Arch", "Rolling release, mínima y actual.", "Rolling", "A", 0xFF4CC2FF, "≈150 MB", "≈600 MB", "≈1,8 GB", null),
            new Distro("fedora", "Fedora", "Fedora", "Puntera, base de RHEL.", "Innovador", "f", 0xFF8B5CF6, "≈180 MB", "≈700 MB", "≈2 GB", null),
            new Distro("alpine", "Alpine Linux", "Alpine", "Mínima (musl), ideal para contenedores.", "Ligero", "Al", 0xFF38BDF8, "≈4 MB", "≈60 MB", "≈300 MB",
                    "https://dl-cdn.alpinelinux.org/alpine/v3.20/releases/aarch64/alpine-minirootfs-3.20.3-aarch64.tar.gz"),
            new Distro("nethunter", "NetHunter Rootless", "NetHunter", "Kali NetHunter sin root (proot).", "Sin root", "N", 0xFFF85149, "≈300 MB", "≈1,2 GB", "≈3 GB+", null),
            new Distro("blackarch", "BlackArch", "BlackArch", "Arch con repositorio de seguridad.", "Seguridad", "B", 0xFF9AA7B4, "≈400 MB", "≈1,8 GB", "≈5 GB+", null),
            new Distro("backbox", "BackBox", "BackBox", "Ubuntu orientada a pentesting.", "Pentesting", "Bb", 0xFF3FB950, "≈350 MB", "≈1,3 GB", "≈3 GB+", null),
            new Distro("pentoo", "Pentoo", "Pentoo", "Gentoo orientada a pentesting.", "Pentesting", "Pe", 0xFFD29922, "≈400 MB", "≈1,6 GB", "≈4 GB+", null),
            new Distro("opensuse", "openSUSE", "openSUSE", "Tumbleweed/Leap, YaST.", "YaST", "oS", 0xFF3FB950, "≈200 MB", "≈800 MB", "≈2,2 GB", null),
            new Distro("void", "Void Linux", "Void", "Independiente, runit, musl/glibc.", "runit", "V", 0xFF4CC2FF, "≈90 MB", "≈400 MB", "≈1 GB", null),
            new Distro("gentoo", "Gentoo", "Gentoo", "Compila desde fuentes (stage3).", "Fuentes", "G", 0xFF8B5CF6, "≈250 MB", "≈1 GB", "≈3 GB+", null),
            new Distro("manjaro", "Manjaro", "Manjaro", "Arch amigable.", "Amigable", "M", 0xFF3FB950, "≈300 MB", "≈1,2 GB", "≈3 GB", null),
            new Distro("artix", "Artix Linux", "Artix", "Arch sin systemd.", "Sin systemd", "Ar", 0xFF38BDF8, "≈200 MB", "≈800 MB", "≈2 GB", null),
            new Distro("nixos", "NixOS", "NixOS", "Declarativa y reproducible.", "Declarativa", "Nx", 0xFF4CC2FF, "≈300 MB", "≈1,2 GB", "≈3 GB+", null),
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
        boolean seleccionada = d.id.equals(e.distroSel);
        File archivo = archivoDistro(e, d);
        boolean descargada = archivo.isFile() && archivo.length() > 0;
        LinearLayout celda = Ui.col(e.ctx);
        celda.setGravity(Gravity.CENTER_HORIZONTAL);
        celda.setBackground(Tema.boton(seleccionada));
        celda.setPadding(Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 8));
        celda.setMinimumHeight(Ui.dp(e.ctx, 160));
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2);
        lp.setMargins(Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3));
        celda.setLayoutParams(lp);
        celda.addView(Omega.icono(e.ctx, d.icono, d.color, 50));
        celda.addView(Ui.uniforme(centrado(e, (seleccionada ? "✓ " : "") + d.corto, 14,
                seleccionada ? Tema.sobreAcento : Tema.texto, true), 2));
        if ("termux".equals(d.id)) {
            // Termux interno es real: sin PRÓXIMAMENTE, estado verdadero.
            celda.addView(centrado(e,
                    TermuxInterno.instalado(e.ctx) ? "● ACTIVO" : "○ instalar",
                    10, TermuxInterno.instalado(e.ctx) ? C_EXITO : C_AVISO, true));
        } else {
            // Ejecutar la distro (proot-distro) no tiene función real verificada:
            // leyenda roja DEBAJO del nombre, también en Alpine.
            celda.addView(Omega.proximamente(e.ctx));
        }
        celda.addView(Ui.uniforme(centrado(e, d.corta, 11,
                seleccionada ? Tema.sobreAcento : Tema.tenue, false), 2));
        celda.addView(centrado(e,
                ("termux".equals(d.id)
                        ? (TermuxInterno.instalado(e.ctx) ? "bootstrap ✓" : tamanoNivel(e, d))
                        : descargada ? "⬇ descargada" : tamanoNivel(e, d)), 10,
                descargada ? C_EXITO : (seleccionada ? Tema.sobreAcento : Tema.tenue), false));
        celda.setOnClickListener(v -> {
            e.distroSel = d.id;
            Prefs.put(Prefs.K_TERMINAL_DISTRO, e.distroSel);
            refrescarDistros(e);
        });
        return celda;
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
                    int pct = t > 0 ? (int) Math.min(100, l * 100 / t) : 0;
                    double segundos = Math.max(0.1,
                            (System.currentTimeMillis() - inicioDescarga) / 1000.0);
                    long velocidad = (long) (l / segundos);
                    String tiempo = (t > 0 && velocidad > 0)
                            ? formatoTiempo((t - l) / velocidad) : "--:--";
                    MAIN.post(() -> {
                        if (barra != null) barra.setProgress(pct);
                        if (progreso != null) {
                            progreso.setText(pct + " % · " + formatoBytes(l)
                                    + (t > 0 ? " de " + formatoBytes(t)
                                            : " (tamaño total desconocido)"));
                        }
                    });
                };
                Red.Resultado res = Red.descargarAArchivo(d.url, parcial, op);
                leidos = res.hechos;
                total = res.total;
                if (e.cancelarDescarga) throw new Exception("descarga cancelada por el usuario");
                if (total > 0 && leidos != total) {
                    throw new Exception("descarga incompleta: " + leidos + " de " + total + " bytes");
                }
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
            } catch (Exception ex) {
                error = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                //noinspection ResultOfMethodCallIgnored
                parcial.delete();
            } finally {
                e.conexionDescarga = null;
                e.descargandoId = null;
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
