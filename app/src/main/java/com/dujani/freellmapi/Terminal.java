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
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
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
 * Terminal real en el sandbox de la app (ProcessBuilder sobre /system/bin/sh),
 * organizada según las referencias OMEGA 300:
 * 32 Terminal (instalador: 1 Distribución, 2 Nivel, 3 Paquetes, 4 Comandos,
 *    5 Modo de asistencia, progreso 0-100 e INICIAR INSTALACIÓN),
 * 33 IA + Terminal (flujo de decisión, terminal en vivo, conclusión/evidencia,
 *    confirmación de acciones sensibles Permitir/Denegar, Supervisar/Detener),
 * 34 IA + Manual (1 Tú escribes, 2 IA completa/corrige, 3 Tú decides,
 *    4 Resultado),
 * 35 Manual + Terminal (chips conectado/0 tokens/IA en espera, comandos
 *    manuales en rejilla, IA en espera, Llamar IA / IA Pregunta).
 * Fusión 32b Terminal Termux + 32 original: cabecera «Terminal Termux» con
 * chip ACTIVO, 1 DISTRIBUCIÓN (Termux/Kali/Parrot/Debian…), 2 COMPLEMENTOS
 * API/Styling/Boot/Tasker/Float/Widget, nivel, paquetes, comandos
 * personalizados, 3 MODO, progreso 0-100 sincronizado, consola con teclas
 * extra, Nueva sesión/Paquetes/Detener e INICIAR INSTALACIÓN.
 * Termux es real dentro de la app (TermuxInterno: bootstrap oficial +
 * proot); el resto de distros y lo que no tiene función real lleva
 * PRÓXIMAMENTE rojo DEBAJO del nombre y nunca se finge.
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
        TextView salida;
        TextView salidaPreview;
        ScrollView scrollSalida;
        EditText entrada;
        Button btnPrincipal;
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
        LinearLayout zonaPaquetesChips;
        TextView textoPaquetesCuenta;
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
        e.distroSel = Prefs.get("terminal_distro", "termux");
        e.nivelSel = Prefs.get("terminal_nivel", "normal");
        e.supervisar = Prefs.getBool("terminal_supervisar", true);
        cargarSelecciones(e);

        File base = new File(e.ctx.getFilesDir(), "terminal");
        //noinspection ResultOfMethodCallIgnored
        base.mkdirs();
        e.cwd = TermuxInterno.usarInterno(e.ctx) ? TermuxInterno.home(e.ctx) : base;
        String guardado = Prefs.get("terminal_cwd", "");
        if (guardado != null && !guardado.isEmpty()) {
            File f = new File(guardado);
            if (f.isDirectory() && dentroDe(base, f)) e.cwd = f;
        }

        LinearLayout raiz = Ui.col(e.ctx);
        raiz.setPadding(Ui.dp(e.ctx, 12), Ui.dp(e.ctx, 12), Ui.dp(e.ctx, 12), Ui.dp(e.ctx, 24));

        raiz.addView(cabecera(e));
        View cabeceraTermux = TermuxInterno.crearCabecera(e.ctx);
        TextView aviso = Ui.tv(e.ctx, "⚠ " + accesoResumen(e), 12, C_AVISO, false);
        View tarjetaAviso = Ui.tarjeta(e.ctx, aviso);

        // ---------- Una sola Terminal (fusión 32 + 32.5) ----------
        // Orden: 1 Distribución, 2 Complementos, 3 Modo, consola única con
        // teclas extra y Nueva sesión/Paquetes/Detener; después subapartados
        // ordenados: asistencia del modo (33/34/35), nivel, paquetes y
        // comandos, progreso e INICIAR INSTALACIÓN, estado de paquetes y
        // Termux interno (apt/pkg, repositorios, Estilo completo, API,
        // Boot/Tasker/Float/Widget y diagnóstico). Sin consolas duplicadas:
        // IA+Terminal, IA+Manual y Manual+Terminal son modos de esta misma
        // consola, no terminales separadas.
        // Orden imagen 001: ventana de consola primero; después sesiones/
        // teclas/complementos/modos dentro de la consola compartida, y
        // debajo distribución y modo de asistencia (sin perder funciones).
        e.zonaConsola = Ui.col(e.ctx);
        e.zonaConsola.addView(seccionTerminalCompartida(e));
        raiz.addView(e.zonaConsola);
        raiz.addView(cabeceraTermux);
        raiz.addView(tarjetaAviso);
        raiz.addView(seccionDistribucion(e));
        raiz.addView(TermuxInterno.crearComplementos(e.ctx,
                () -> scrollA(e, e.zonaTermuxInterno)));
        raiz.addView(seccionModoAsistencia(e));

        // ---------- 33 / 34 / 35: asistencia según modo ----------
        e.panelModo = Ui.col(e.ctx);
        raiz.addView(e.panelModo);

        // ---------- Instalación (32): nivel, paquetes, progreso ----------
        e.vistaInstalador = Ui.col(e.ctx);
        e.vistaInstalador.addView(seccionNivel(e));
        e.vistaInstalador.addView(seccionPaquetesComandos(e));
        e.vistaInstalador.addView(seccionProgreso(e));
        e.vistaInstalador.addView(seccionPreviewIniciar(e));
        e.vistaInstalador.addView(seccionPaquetesEstado(e));
        raiz.addView(e.vistaInstalador);

        // ---------- Termux interno: apt, Estilo, API, módulos ----------
        e.zonaTermuxInterno = Ui.col(e.ctx);
        raiz.addView(e.zonaTermuxInterno);
        refrescarTermuxInterno(e);

        aplicarModo(e);
        imprimir(e, TermuxInterno.usarInterno(e.ctx)
                ? "FreeLLMAPI Terminal — Termux interno (bash del bootstrap)\n"
                        + "$ pkg update · $ pkg install git curl python · "
                        + "$ termux-battery-status\n"
                : "FreeLLMAPI Terminal — /system/bin/sh\n");
        imprimir(e, accesoResumen(e) + "\n");
        imprimir(e, "Escribe «ayuda» para ver los comandos manuales.\n");
        imprimirPrompt(e);
        actualizarProgresoSegunDistro(e);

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
        TextView chip = Omega.chipEstado(e.ctx, "v1.3.6 Alfa", true);
        LinearLayout.LayoutParams lpChip = Ui.lp(-2, -2);
        lpChip.setMargins(Ui.dp(e.ctx, 8), 0, 0, 0);
        chip.setLayoutParams(lpChip);
        filaMarca.addView(chip);
        textos.addView(filaMarca);
        textos.addView(Ui.tv(e.ctx,
                TermuxInterno.instalado(e.ctx)
                        ? "Termux completo dentro de FreeLLMAPI · Sin aplicaciones extras"
                        : "Entorno Linux en tu Android · sandbox real /system/bin/sh, sin root requerido",
                12, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout colCab = Ui.col(e.ctx);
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
        chips.addView(Omega.chipEstado(e.ctx, "v1.3.6 Alfa", true));
        colCab.addView(chips);
        return colCab;
    }

    /** Accesos directos a las 4 organizaciones (32, 33, 34 y 35). */
    private static View navegacion(Estado e) {
        LinearLayout fila = Ui.row(e.ctx);
        fila.addView(botonNav(e, "Instalación", v -> scrollA(e, e.vistaInstalador)));
        fila.addView(botonNav(e, "IA+Terminal", v -> {
            e.modo = MODO_IA_TERMINAL;
            aplicarModo(e);
            scrollA(e, e.panelModo);
        }));
        fila.addView(botonNav(e, "IA+Manual", v -> {
            e.modo = MODO_IA_MANUAL;
            aplicarModo(e);
            scrollA(e, e.panelModo);
        }));
        fila.addView(botonNav(e, "Manual", v -> {
            e.modo = MODO_MANUAL;
            aplicarModo(e);
            scrollA(e, e.panelModo);
        }));
        return fila;
    }

    private static Button botonNav(Estado e, String texto, View.OnClickListener l) {
        Button b = Ui.btn(e.ctx, texto, false, l);
        b.setTextSize(12);
        b.setPadding(Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 6), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 6));
        b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        return b;
    }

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

    private static TextView centrado(Estado e, String texto, float sp, int color, boolean negrita) {
        TextView t = Ui.tv(e.ctx, texto, sp, color, negrita);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    // ------------------------------------------------------------------ 32: instalador

    private static View seccionDistribucion(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.seccion(e.ctx, "1. DISTRIBUCIÓN", "Elige tu sistema", null));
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

    private static View seccionNivel(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.seccion(e.ctx, "NIVEL DE INSTALACIÓN", "Tamaño vs funciones", null));
        LinearLayout tarjeta = tarjetaCol(e);
        e.zonaNivel = Ui.row(e.ctx);
        tarjeta.addView(e.zonaNivel);
        tarjeta.addView(Ui.tv(e.ctx,
                "El nivel elegido se guarda y marca el tamaño orientativo. En Termux, "
                        + "los paquetes se instalan de verdad con apt/pkg (abajo).",
                12, Tema.tenue, false));
        col.addView(tarjeta);
        refrescarNivel(e);
        return col;
    }

    private static void refrescarNivel(Estado e) {
        if (e.zonaNivel == null) return;
        e.zonaNivel.removeAllViews();
        Distro d = distroSeleccionada(e);
        String[][] niveles = {
                {"minimo", "🪶 Mínimo", d.min},
                {"normal", "≣ Normal", d.normal},
                {"completo", "▦ Completo", d.completo},
        };
        for (String[] n : niveles) {
            boolean activo = n[0].equals(e.nivelSel);
            Button b = Ui.btn(e.ctx, n[1] + "\n" + n[2], activo, v -> {
                e.nivelSel = n[0];
                Prefs.put("terminal_nivel", e.nivelSel);
                refrescarNivel(e);
                refrescarDistros(e);
                refrescarIniciar(e);
            });
            b.setTextSize(13);
            if (!activo) b.setTextColor(Tema.tenue);
            b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            e.zonaNivel.addView(b);
        }
    }

    private static View seccionPaquetesComandos(Estado e) {
        LinearLayout fila = Ui.row(e.ctx);
        fila.setGravity(Gravity.TOP);

        // 3. PAQUETES
        LinearLayout colP = Ui.col(e.ctx);
        colP.addView(Omega.seccion(e.ctx, "PAQUETES", null, null));
        LinearLayout tarjetaP = tarjetaCol(e);
        LinearLayout filaCuenta = Ui.row(e.ctx);
        e.textoPaquetesCuenta = Ui.tv(e.ctx, "", 13, C_ACENTO, true);
        filaCuenta.addView(e.textoPaquetesCuenta,
                new LinearLayout.LayoutParams(0, -2, 1f));
        Button btnTodos = Ui.btn(e.ctx, "Todos", false, v -> {
            if (e.paquetesSel.size() >= PAQUETES.length) e.paquetesSel.clear();
            else for (String[] p : PAQUETES) e.paquetesSel.add(p[0]);
            guardarSelecciones(e);
            refrescarPaquetesChips(e);
        });
        btnTodos.setTextSize(12);
        filaCuenta.addView(btnTodos);
        tarjetaP.addView(filaCuenta);
        tarjetaP.addView(Omega.proximamente(e.ctx));
        tarjetaP.addView(Ui.tv(e.ctx,
                "Selección guardada. En Termux interno se instalan con apt/pkg reales "
                        + "(sección Paquetes); el estado se comprueba abajo con «command -v».",
                11, Tema.tenue, false));
        e.zonaPaquetesChips = Ui.col(e.ctx);
        tarjetaP.addView(e.zonaPaquetesChips);
        colP.addView(tarjetaP);
        fila.addView(colP, new LinearLayout.LayoutParams(0, -2, 1f));

        // 4. COMANDOS
        LinearLayout colC = Ui.col(e.ctx);
        colC.addView(Omega.seccion(e.ctx, "COMANDOS", "Personalizados", null));
        LinearLayout tarjetaC = tarjetaCol(e);
        tarjetaC.addView(Ui.tv(e.ctx,
                "Toca un comando para insertarlo en la entrada de la terminal; «+» lo "
                        + "marca para la instalación (selección guardada).",
                11, Tema.tenue, false));
        e.zonaComandos = Ui.col(e.ctx);
        tarjetaC.addView(e.zonaComandos);
        EditText nuevo = Ui.input(e.ctx, "Comando personalizado…", false);
        nuevo.setTypeface(Typeface.MONOSPACE);
        nuevo.setTextSize(12);
        tarjetaC.addView(nuevo);
        Button btnAnadir = Ui.btn(e.ctx, "+ Añadir comando", false, v -> {
            String cmd = nuevo.getText() == null ? "" : nuevo.getText().toString().trim();
            if (cmd.isEmpty()) {
                Ui.toast(e.ctx, "Escribe el comando primero");
                return;
            }
            if (!e.comandosCustom.contains(cmd)) e.comandosCustom.add(cmd);
            e.comandosSel.add(cmd);
            nuevo.setText("");
            guardarSelecciones(e);
            refrescarComandos(e);
        });
        btnAnadir.setTextSize(12);
        tarjetaC.addView(btnAnadir);
        colC.addView(tarjetaC);
        fila.addView(colC, new LinearLayout.LayoutParams(0, -2, 1f));

        refrescarPaquetesChips(e);
        refrescarComandos(e);
        return fila;
    }

    private static void refrescarPaquetesChips(Estado e) {
        if (e.zonaPaquetesChips == null) return;
        e.zonaPaquetesChips.removeAllViews();
        if (e.textoPaquetesCuenta != null) {
            e.textoPaquetesCuenta.setText(e.paquetesSel.size() + " / " + PAQUETES.length);
        }
        LinearLayout fila = null;
        for (int i = 0; i < PAQUETES.length; i++) {
            if (i % 2 == 0) {
                fila = Ui.row(e.ctx);
                e.zonaPaquetesChips.addView(fila);
            }
            String nombre = PAQUETES[i][0];
            boolean activo = e.paquetesSel.contains(nombre);
            TextView chip = Ui.tv(e.ctx, nombre + (activo ? "  ✓" : "  ○"), 12,
                    activo ? Tema.sobreAcento : Tema.tenue, activo);
            chip.setBackground(Tema.chip(activo));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(e.ctx, 6), Ui.dp(e.ctx, 6), Ui.dp(e.ctx, 6), Ui.dp(e.ctx, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(Ui.dp(e.ctx, 2), Ui.dp(e.ctx, 2), Ui.dp(e.ctx, 2), Ui.dp(e.ctx, 2));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                if (activo) e.paquetesSel.remove(nombre);
                else e.paquetesSel.add(nombre);
                guardarSelecciones(e);
                refrescarPaquetesChips(e);
            });
            fila.addView(chip);
        }
    }

    private static final String[] COMANDOS_PREDEFINIDOS = {
            "apt update && apt upgrade",
            "pkg install -y git curl",
            "proot-distro login",
            "neofetch",
    };

    private static void refrescarComandos(Estado e) {
        if (e.zonaComandos == null) return;
        e.zonaComandos.removeAllViews();
        List<String> todos = new ArrayList<>();
        for (String c : COMANDOS_PREDEFINIDOS) todos.add(c);
        todos.addAll(e.comandosCustom);
        for (String cmd : todos) {
            boolean custom = e.comandosCustom.contains(cmd);
            boolean marcado = e.comandosSel.contains(cmd);
            LinearLayout col = Ui.col(e.ctx);
            LinearLayout fila = Ui.row(e.ctx);
            TextView texto = Ui.tv(e.ctx, "</> " + cmd, 11, Tema.texto, false);
            texto.setTypeface(Typeface.MONOSPACE);
            texto.setPadding(Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 6), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 6));
            texto.setOnClickListener(v -> {
                e.entrada.setText(cmd);
                e.entrada.setSelection(cmd.length());
                scrollA(e, e.entrada);
                Ui.toast(e.ctx, "Comando insertado en la entrada; revísalo y ejecútalo tú");
            });
            fila.addView(texto, new LinearLayout.LayoutParams(0, -2, 1f));
            Button btnMas = Ui.btn(e.ctx, marcado ? "✓" : "+", marcado, v -> {
                if (marcado) e.comandosSel.remove(cmd);
                else e.comandosSel.add(cmd);
                guardarSelecciones(e);
                refrescarComandos(e);
            });
            btnMas.setTextSize(13);
            btnMas.setPadding(Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 4));
            fila.addView(btnMas);
            if (custom) {
                Button btnBorrar = Ui.btn(e.ctx, "✕", false, v -> {
                    e.comandosCustom.remove(cmd);
                    e.comandosSel.remove(cmd);
                    guardarSelecciones(e);
                    refrescarComandos(e);
                });
                btnBorrar.setTextSize(13);
                btnBorrar.setPadding(Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 4));
                fila.addView(btnBorrar);
            }
            col.addView(fila);
            if (cmd.startsWith("proot")) {
                // Sin proot integrado este comando no tiene función real.
                TextView prox = Omega.proximamente(e.ctx);
                prox.setGravity(Gravity.START);
                col.addView(prox);
            }
            e.zonaComandos.addView(col);
        }
    }

    private static View seccionModoAsistencia(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.seccion(e.ctx, "3. MODO", "Elige asistente", null));
        LinearLayout tarjeta = tarjetaCol(e);
        LinearLayout filaModos = Ui.row(e.ctx);
        filaModos.addView(botonModo(e, MODO_IA_TERMINAL, "🧠 IA+Terminal\nIA ejecuta comandos"));
        filaModos.addView(botonModo(e, MODO_IA_MANUAL, "✦ IA+Manual\nIA sugiere, tú confirmas"));
        filaModos.addView(botonModo(e, MODO_MANUAL, "⌨ Manual+Terminal\nControl total"));
        tarjeta.addView(filaModos);
        e.descModo = Ui.tv(e.ctx, "", 12, Tema.tenue, false);
        tarjeta.addView(e.descModo);
        col.addView(tarjeta);
        return col;
    }

    private static View seccionProgreso(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        LinearLayout tarjeta = tarjetaCol(e);
        LinearLayout filaTitulo = Ui.row(e.ctx);
        filaTitulo.addView(Ui.tv(e.ctx, "◉ PROGRESO", 16, Tema.texto, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        e.textoProgresoPct = Ui.tv(e.ctx, "0%", 26, C_ACENTO, true);
        filaTitulo.addView(e.textoProgresoPct);
        tarjeta.addView(filaTitulo);
        tarjeta.addView(Ui.tv(e.ctx, "0 a 100 · sincronizado con la descarga real del rootfs",
                11, Tema.tenue, false));
        e.zonaBarraProgreso = Ui.col(e.ctx);
        tarjeta.addView(e.zonaBarraProgreso);
        LinearLayout escala = Ui.row(e.ctx);
        for (String s : new String[]{"0", "25%", "50%", "75%", "100"}) {
            TextView t = centrado(e, s, 10, Tema.tenue, false);
            escala.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        tarjeta.addView(escala);
        LinearLayout filaDatos = Ui.row(e.ctx);
        e.textoProgresoDescarga = Ui.tv(e.ctx, "⬇ Descargando\n0 MB / 0 MB", 11, Tema.texto, false);
        e.textoProgresoVelocidad = Ui.tv(e.ctx, "◔ Velocidad\n0 KB/s", 11, Tema.texto, false);
        e.textoProgresoTiempo = Ui.tv(e.ctx, "◷ Tiempo est.\n--:--", 11, Tema.texto, false);
        filaDatos.addView(e.textoProgresoDescarga, new LinearLayout.LayoutParams(0, -2, 1f));
        filaDatos.addView(e.textoProgresoVelocidad, new LinearLayout.LayoutParams(0, -2, 1f));
        filaDatos.addView(e.textoProgresoTiempo, new LinearLayout.LayoutParams(0, -2, 1f));
        tarjeta.addView(filaDatos);
        e.btnCancelarDescarga = Ui.btn(e.ctx, "Cancelar descarga", false, v -> {
            e.cancelarDescarga = true;
            HttpURLConnection c = e.conexionDescarga;
            if (c != null) c.disconnect();
        });
        e.btnCancelarDescarga.setEnabled(false);
        tarjeta.addView(e.btnCancelarDescarga);
        col.addView(tarjeta);
        actualizarProgreso(e, 0, "0 MB / 0 MB", "0 KB/s", "--:--");
        return col;
    }

    /** Progreso 0-100 real: barra Omega + % + bytes/velocidad/tiempo medidos. */
    private static void actualizarProgreso(Estado e, int pct, String descarga,
                                           String velocidad, String tiempo) {
        int p = Math.max(0, Math.min(100, pct));
        if (e.textoProgresoPct != null) e.textoProgresoPct.setText(p + "%");
        if (e.zonaBarraProgreso != null) {
            e.zonaBarraProgreso.removeAllViews();
            Omega.Barra barra = new Omega.Barra(e.ctx, p);
            barra.setLayoutParams(Ui.lp(-1, Ui.dp(e.ctx, 8)));
            e.zonaBarraProgreso.addView(barra);
        }
        if (e.textoProgresoDescarga != null) {
            e.textoProgresoDescarga.setText("⬇ Descargando\n" + descarga);
        }
        if (e.textoProgresoVelocidad != null) {
            e.textoProgresoVelocidad.setText("◔ Velocidad\n" + velocidad);
        }
        if (e.textoProgresoTiempo != null) {
            e.textoProgresoTiempo.setText("◷ Tiempo est.\n" + tiempo);
        }
        if (e.btnCancelarDescarga != null) {
            e.btnCancelarDescarga.setEnabled(e.descargandoId != null);
        }
    }

    private static void actualizarProgresoSegunDistro(Estado e) {
        if (e.descargandoId != null) return;
        Distro d = distroSeleccionada(e);
        File archivo = archivoDistro(e, d);
        if (archivo.isFile() && archivo.length() > 0) {
            actualizarProgreso(e, 100,
                    formatoBytes(archivo.length()) + " / " + formatoBytes(archivo.length()),
                    "0 KB/s", "--:--");
        } else {
            actualizarProgreso(e, 0, "0 MB / 0 MB", "0 KB/s", "--:--");
        }
    }

    private static View seccionPreviewIniciar(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        LinearLayout tarjeta = tarjetaCol(e);
        // Sin consola de vista previa duplicada: la salida vive en la
        // consola única de arriba.
        e.salidaPreview = Ui.tv(e.ctx,
                "> Listo para instalar.\n◆ Selecciona una distribución y pulsa iniciar. "
                        + "La salida se ve en la consola única de arriba.",
                12, C_TEXTO, false);
        e.salidaPreview.setTypeface(Typeface.MONOSPACE);
        e.salidaPreview.setPadding(Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 8));
        e.salidaPreview.setBackgroundColor(C_FONDO_TERM);
        tarjeta.addView(e.salidaPreview);
        col.addView(tarjeta);
        e.zonaIniciar = Ui.col(e.ctx);
        col.addView(e.zonaIniciar);
        col.addView(centrado(e, "🛡 FreeLLMAPI · Motor local y modelos vía API · Sin root requerido",
                11, Tema.tenue, false));
        refrescarIniciar(e);
        return col;
    }

    private static void refrescarIniciar(Estado e) {
        if (e.zonaIniciar == null) return;
        e.zonaIniciar.removeAllViews();
        Distro d = distroSeleccionada(e);
        File archivo = archivoDistro(e, d);
        boolean descargada = archivo.isFile() && archivo.length() > 0;
        String resumen = d.nombre + " · nivel " + nombreNivel(e.nivelSel)
                + " (" + tamanoNivel(e, d) + " orientativo) · "
                + e.paquetesSel.size() + " paquetes y " + e.comandosSel.size()
                + " comandos marcados";
        if ("termux".equals(d.id)) {
            Button btn = Ui.btn(e.ctx, TermuxInterno.instalado(e.ctx)
                    ? "▶  ABRIR TERMUX INTERNO  »" : "▶  INICIAR INSTALACIÓN  »",
                    true, v -> iniciarInstalacion(e));
            btn.setTextSize(17);
            btn.setLayoutParams(Ui.lp(-1, -2));
            e.zonaIniciar.addView(btn);
            e.zonaIniciar.addView(Ui.tv(e.ctx,
                    resumen + (TermuxInterno.instalado(e.ctx)
                            ? ". Termux ACTIVO: sesiones, apt/pkg y complementos abajo."
                            : ". Acción real: descargar el bootstrap oficial aarch64 "
                                    + "verificado SHA-256 y extraerlo a files/termux/usr "
                                    + "con progreso 0-100 sincronizado."),
                    11, Tema.tenue, false));
        } else if (d.url != null && !descargada) {
            Button btn = Ui.btn(e.ctx, "▶  INICIAR INSTALACIÓN  »", true, v -> iniciarInstalacion(e));
            btn.setTextSize(17);
            btn.setLayoutParams(Ui.lp(-1, -2));
            e.zonaIniciar.addView(btn);
            e.zonaIniciar.addView(Ui.tv(e.ctx,
                    resumen + ". Acción real: descargar el rootfs ARM64 oficial de " + d.nombre
                            + " con progreso 0-100. Ejecutarlo requiere proot (PRÓXIMAMENTE).",
                    11, Tema.tenue, false));
        } else {
            View btn = Ui.btnProximamente(e.ctx, "▶  INICIAR INSTALACIÓN  »", true,
                    v -> iniciarInstalacion(e));
            e.zonaIniciar.addView(btn);
            e.zonaIniciar.addView(Ui.tv(e.ctx,
                    resumen + (descargada
                            ? ". Rootfs ya descargado; ejecutarlo requiere proot, aún no integrado."
                            : ". Sin URL rootfs ARM64 oficial verificada para esta distro en "
                                    + "esta versión: no se ofrece una instalación fingida."),
                    11, Tema.tenue, false));
        }
    }

    private static void iniciarInstalacion(Estado e) {
        Distro d = distroSeleccionada(e);
        if ("termux".equals(d.id)) {
            if (TermuxInterno.instalado(e.ctx)) {
                scrollA(e, e.zonaTermuxInterno);
                return;
            }
            imprimir(e, "\n> INICIAR INSTALACIÓN: Termux interno (bootstrap oficial)\n");
            long inicio = System.currentTimeMillis();
            new Thread(() -> {
                try {
                    TermuxInterno.instalar(e.ctx, (pct, hechos, total, fase) -> {
                        double seg = Math.max(0.1,
                                (System.currentTimeMillis() - inicio) / 1000.0);
                        long velocidad = hechos > 0 ? (long) (hechos / seg) : 0;
                        String tiempo = total > hechos && velocidad > 0
                                ? formatoTiempo((total - hechos) / velocidad) : "--:--";
                        MAIN.post(() -> actualizarProgreso(e, pct,
                                formatoBytes(hechos) + " / "
                                        + (total > 0 ? formatoBytes(total) : "?")
                                        + "\n" + fase,
                                formatoVelocidad(velocidad), tiempo));
                    });
                    MAIN.post(() -> {
                        actualizarProgreso(e, 100,
                                formatoBytes(TermuxInterno.BOOTSTRAP_BYTES) + " / "
                                        + formatoBytes(TermuxInterno.BOOTSTRAP_BYTES),
                                "0 KB/s", "--:--");
                        imprimir(e, "Termux interno instalado. Abre una sesión abajo.\n");
                        imprimirPrompt(e);
                        refrescarDistros(e);
                        refrescarIniciar(e);
                        refrescarTermuxInterno(e);
                    });
                } catch (Exception ex) {
                    MAIN.post(() -> {
                        imprimir(e, "[instalación fallida: " + ex.getMessage() + "]\n");
                        imprimirPrompt(e);
                    });
                }
            }, "termux-instalar-iniciar").start();
            return;
        }
        File archivo = archivoDistro(e, d);
        boolean descargada = archivo.isFile() && archivo.length() > 0;
        if (d.url != null && !descargada) {
            if (e.barraDescargaDetalle != null) {
                descargarDistro(e, d, e.barraDescargaDetalle,
                        e.progresoDescargaDetalle, e.estadoDescargaDetalle);
            } else {
                refrescarDistros(e);
                Ui.toast(e.ctx, "Pulsa de nuevo para iniciar la descarga");
            }
            imprimir(e, "\n> Iniciando instalación: descarga de " + d.nombre
                    + " (nivel " + nombreNivel(e.nivelSel) + ")\n");
            imprimirPrompt(e);
        } else if (descargada) {
            explicarEjecucionDistro(e, d, archivo);
        } else {
            new AlertDialog.Builder(e.ctx, R.style.DialogoFuturista)
                    .setTitle("INICIAR INSTALACIÓN — " + d.nombre)
                    .setMessage("PRÓXIMAMENTE\n\nNo hay una fuente rootfs ARM64 oficial y "
                            + "estable verificada para " + d.nombre + " en esta versión, y "
                            + "ejecutar una distro requiere proot, que aún no está integrado. "
                            + "Tu selección (distribución, nivel, paquetes y comandos) queda "
                            + "guardada; no se finge la instalación.")
                    .setPositiveButton("Entendido", null)
                    .show();
        }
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
            JSONArray p = Prefs.getArr("terminal_paquetes_sel");
            if (p == null) {
                for (String[] paq : PAQUETES) e.paquetesSel.add(paq[0]);
            } else {
                for (int i = 0; i < p.length(); i++) e.paquetesSel.add(p.optString(i));
            }
            JSONArray c = Prefs.getArr("terminal_comandos_sel");
            if (c != null) for (int i = 0; i < c.length(); i++) e.comandosSel.add(c.optString(i));
            JSONArray custom = Prefs.getArr("terminal_comandos_custom");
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
        Prefs.putArr("terminal_paquetes_sel", p);
        JSONArray c = new JSONArray();
        for (String s : e.comandosSel) c.put(s);
        Prefs.putArr("terminal_comandos_sel", c);
        JSONArray custom = new JSONArray();
        for (String s : e.comandosCustom) custom.put(s);
        Prefs.putArr("terminal_comandos_custom", custom);
    }

    // ------------------------------------------------------------------ 33: IA + Terminal

    private static void refrescarPanelModo(Estado e) {
        if (e.panelModo == null) return;
        e.panelModo.removeAllViews();
        e.zonaConfirmacion = null;
        switch (e.modo) {
            case MODO_IA_TERMINAL:
                e.panelModo.addView(panelIaTerminal(e));
                break;
            case MODO_IA_MANUAL:
                e.panelModo.addView(panelIaManual(e));
                break;
            default:
                e.panelModo.addView(panelManual(e));
        }
    }

    private static boolean motorConectado() {
        return "ACTIVO".equals(MotorService.estado);
    }

    private static String modeloTexto(Estado e) {
        String m = modelo(e);
        return m == null || m.trim().isEmpty() ? "auto (vía motor)" : m;
    }

    private static View panelIaTerminal(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        LinearLayout cab = Ui.row(e.ctx);
        cab.addView(Omega.icono(e.ctx, "AI", Omega.VIOLETA, 52));
        LinearLayout textos = Ui.col(e.ctx);
        textos.setPadding(Ui.dp(e.ctx, 10), 0, 0, 0);
        textos.addView(Omega.textoDegradado(e.ctx, "IA + TERMINAL", 22));
        textos.addView(Ui.tv(e.ctx, "∞ FreeLLMAPI · Control asistido por IA", 12, Tema.tenue, false));
        cab.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(cab);

        LinearLayout chips = Ui.row(e.ctx);
        TextView chipConexion = Omega.chipEstado(e.ctx,
                motorConectado() ? "Conectado · motor local" : "Motor: " + MotorService.estado,
                motorConectado());
        chipConexion.setOnClickListener(v -> refrescarPanelModo(e));
        chips.addView(chipConexion, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView chipModelo = Omega.chipEstado(e.ctx, "⚙ " + modeloTexto(e), motorConectado());
        chipModelo.setOnClickListener(v -> refrescarPanelModo(e));
        chips.addView(chipModelo, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(chips);
        col.addView(Ui.tv(e.ctx,
                "Estado y modelo reales (motor local y preferencia guardada); toca un chip para refrescar.",
                11, Tema.tenue, false));

        // Flujo de decisión
        LinearLayout filaFlujoTitulo = Ui.row(e.ctx);
        filaFlujoTitulo.addView(Ui.tv(e.ctx, "🧠 FLUJO DE DECISIÓN", 15, C_ACENTO, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        filaFlujoTitulo.addView(Omega.chipEstado(e.ctx,
                e.pasoFlujo > 0 && e.pasoFlujo < 4 ? "Ciclo activo" : "En espera",
                e.pasoFlujo > 0 && e.pasoFlujo < 4));
        col.addView(filaFlujoTitulo);
        LinearLayout flujo = Ui.row(e.ctx);
        flujo.setGravity(Gravity.TOP);
        String[][] pasos = {
                {"🧠", "IA decide", "Analiza objetivo"},
                {">_", "Comando", "Genera acción"},
                {"▤", "Salida", "Resultado del sistema"},
                {"✓", "Conclusión", "Evalúa y aprende"},
        };
        for (int i = 0; i < pasos.length; i++) {
            boolean activo = e.pasoFlujo == i + 1;
            LinearLayout paso = Ui.col(e.ctx);
            paso.setGravity(Gravity.CENTER_HORIZONTAL);
            paso.setBackground(Tema.boton(activo));
            paso.setPadding(Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 8));
            paso.addView(Omega.icono(e.ctx, pasos[i][0],
                    activo ? Omega.CIAN : Omega.VIOLETA, 40));
            paso.addView(centrado(e, (i + 1) + ". " + pasos[i][1], 12,
                    activo ? Tema.sobreAcento : Tema.texto, true));
            paso.addView(centrado(e, pasos[i][2], 10,
                    activo ? Tema.sobreAcento : Tema.tenue, false));
            flujo.addView(paso, new LinearLayout.LayoutParams(0, -2, 1f));
            if (i < pasos.length - 1) {
                flujo.addView(Ui.tv(e.ctx, "›", 18, C_ACENTO, true));
            }
        }
        col.addView(flujo);
        col.addView(Ui.tv(e.ctx,
                "La terminal en vivo está justo debajo (salida, entrada y botones reales).",
                11, Tema.tenue, false));
        col.addView(Ui.tv(e.ctx, "◷ " + e.metricasTexto, 12, Tema.texto, false));

        // Conclusión / Evidencia
        LinearLayout filaCE = Ui.row(e.ctx);
        filaCE.setGravity(Gravity.TOP);
        LinearLayout tarjetaConclusion = tarjetaCol(e);
        tarjetaConclusion.addView(Ui.tv(e.ctx, "✦ CONCLUSIÓN", 14, Omega.MAGENTA, true));
        tarjetaConclusion.addView(Ui.tv(e.ctx, e.conclusionTexto, 12, Tema.texto, false));
        filaCE.addView(tarjetaConclusion, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout tarjetaEvidencia = tarjetaCol(e);
        tarjetaEvidencia.addView(Ui.tv(e.ctx, "🛡 EVIDENCIA", 14, C_ACENTO, true));
        TextView evidencia = Ui.tv(e.ctx, e.evidenciaTexto, 12, Tema.texto, false);
        evidencia.setTypeface(Typeface.MONOSPACE);
        tarjetaEvidencia.addView(evidencia);
        filaCE.addView(tarjetaEvidencia, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(filaCE);

        // Confirmación de acciones sensibles (se rellena solo si hace falta)
        e.zonaConfirmacion = Ui.col(e.ctx);
        col.addView(e.zonaConfirmacion);

        // Supervisar / Detener
        LinearLayout filaSD = Ui.row(e.ctx);
        Button btnSupervisar = Ui.btn(e.ctx,
                "👁 Supervisar: " + (e.supervisar ? "SÍ" : "NO")
                        + "\n" + (e.supervisar
                                ? "Modo observación activa: confirmas cada comando de la IA"
                                : "La IA ejecuta sin confirmar (salvo acciones sensibles)"),
                e.supervisar, v -> {
                    e.supervisar = !e.supervisar;
                    Prefs.putBool("terminal_supervisar", e.supervisar);
                    Ui.toast(e.ctx, e.supervisar
                            ? "Supervisión activada: confirmarás cada comando propuesto"
                            : "Supervisión desactivada: la IA ejecutará comandos no sensibles "
                                    + "sin confirmar; los sensibles siempre piden Permitir/Denegar");
                    refrescarPanelModo(e);
                });
        btnSupervisar.setTextSize(12);
        btnSupervisar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaSD.addView(btnSupervisar);
        Button btnDetenerIa = Ui.btn(e.ctx, "⬣ Detener\nDetener IA y terminal", false,
                v -> detenerTodo(e));
        btnDetenerIa.setTextSize(12);
        btnDetenerIa.setTextColor(C_PELIGRO);
        btnDetenerIa.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaSD.addView(btnDetenerIa);
        col.addView(filaSD);
        return col;
    }

    // ------------------------------------------------------------------ 34: IA + Manual

    private static View panelIaManual(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        LinearLayout cab = Ui.row(e.ctx);
        cab.addView(Omega.icono(e.ctx, "F", Omega.CIAN, 52));
        LinearLayout textos = Ui.col(e.ctx);
        textos.setPadding(Ui.dp(e.ctx, 10), 0, 0, 0);
        textos.addView(Omega.textoDegradado(e.ctx, "FreeLLMAPI", 22));
        textos.addView(Omega.chipEstado(e.ctx, "📖 IA + MANUAL", true));
        cab.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(cab);

        LinearLayout segmento = Ui.row(e.ctx);
        Button btnIa = Ui.btn(e.ctx, "🧠 IA", true, v -> { /* ya estás en IA+Manual */ });
        btnIa.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        segmento.addView(btnIa);
        Button btnManual = Ui.btn(e.ctx, "📖 MANUAL", false, v -> {
            e.modo = MODO_MANUAL;
            aplicarModo(e);
            scrollA(e, e.panelModo);
        });
        btnManual.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        segmento.addView(btnManual);
        col.addView(segmento);
        LinearLayout filaConexion = Ui.row(e.ctx);
        filaConexion.addView(Ui.tv(e.ctx,
                (motorConectado() ? "● Conectado" : "○ Motor: " + MotorService.estado)
                        + " · " + modeloTexto(e),
                12, motorConectado() ? C_EXITO : C_AVISO, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        filaConexion.addView(Omega.chipEstado(e.ctx, "vía motor local", motorConectado()));
        col.addView(filaConexion);

        // 1. Tú escribes
        col.addView(pasoIaManual(e, "1", "TÚ ESCRIBES",
                e.tuTexto.isEmpty()
                        ? "Escribe tu comando en la entrada de la terminal (debajo) y pulsa "
                                + "«Completar / corregir con IA». Si está incompleto, la IA lo completa."
                        : "Tú: " + e.tuTexto));
        // 2. IA completa / corrige
        LinearLayout contenido2 = Ui.col(e.ctx);
        contenido2.addView(Ui.tv(e.ctx, "FreeLLMAPI · IA · " + modeloTexto(e), 12, C_ACENTO, true));
        contenido2.addView(subcampoIa(e, "✓ Comando completado",
                e.comandoCompletado.isEmpty() ? "— (aún sin propuesta)" : "> " + e.comandoCompletado, true));
        contenido2.addView(subcampoIa(e, "💡 Explicación",
                e.explicacionIa.isEmpty() ? "—" : e.explicacionIa, false));
        contenido2.addView(subcampoIa(e, "👁 Interpretación",
                e.interpretacionIa.isEmpty() ? "—" : e.interpretacionIa, false));
        contenido2.addView(subcampoIa(e, "➜ Siguiente paso propuesto",
                e.siguientePasoIa.isEmpty() ? "—" : e.siguientePasoIa, false));
        if (!e.comandoPropuesto.isEmpty() && esPeligroso(e.comandoPropuesto)) {
            contenido2.addView(Ui.tv(e.ctx,
                    "⚠ Este comando parece peligroso: al ejecutar pedirá Permitir/Denegar.",
                    12, C_PELIGRO, true));
        }
        col.addView(pasoIaManual(e, "2", "IA COMPLETA,\n✦ CORRIGE", contenido2));
        // 3. Tú decides
        LinearLayout contenido3 = Ui.col(e.ctx);
        LinearLayout filaDecide = Ui.row(e.ctx);
        boolean hayPropuesta = !e.comandoPropuesto.isEmpty();
        Button btnEjecutar = Ui.btn(e.ctx, "▶ Ejecutar", true, v -> {
            if (e.comandoPropuesto.isEmpty()) {
                Ui.toast(e.ctx, "Todavía no hay comando propuesto por la IA");
                return;
            }
            String cmd = e.comandoPropuesto;
            e.comandoPropuesto = "";
            refrescarPanelModo(e);
            ejecutarConChequeo(e, cmd, true);
        });
        btnEjecutar.setEnabled(hayPropuesta);
        btnEjecutar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaDecide.addView(btnEjecutar);
        Button btnEditar = Ui.btn(e.ctx, "✎ Editar", false, v -> {
            if (e.comandoPropuesto.isEmpty()) {
                Ui.toast(e.ctx, "Todavía no hay comando propuesto por la IA");
                return;
            }
            e.entrada.setText(e.comandoPropuesto);
            e.entrada.setSelection(e.comandoPropuesto.length());
            e.entrada.requestFocus();
            scrollA(e, e.entrada);
        });
        btnEditar.setEnabled(hayPropuesta);
        btnEditar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaDecide.addView(btnEditar);
        Button btnCancelar = Ui.btn(e.ctx, "✕ Cancelar", false, v -> {
            e.comandoPropuesto = "";
            e.comandoCompletado = "";
            e.resultadoTexto = "Propuesta cancelada por ti; no se ejecutó nada.";
            refrescarPanelModo(e);
        });
        btnCancelar.setTextColor(C_PELIGRO);
        btnCancelar.setEnabled(hayPropuesta);
        btnCancelar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaDecide.addView(btnCancelar);
        contenido3.addView(filaDecide);
        contenido3.addView(Ui.tv(e.ctx, "🛡 Solo se ejecutará si tú lo apruebas",
                11, Tema.tenue, false));
        col.addView(pasoIaManual(e, "3", "👆 TÚ DECIDES", contenido3));
        // 4. Resultado
        col.addView(pasoIaManual(e, "4", "✓ RESULTADO", e.resultadoTexto));
        return col;
    }

    private static View subcampoIa(Estado e, String titulo, String texto, boolean mono) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Ui.tv(e.ctx, titulo, 12, C_ACENTO, true));
        TextView t = Ui.tv(e.ctx, texto, 12, Tema.texto, false);
        if (mono) t.setTypeface(Typeface.MONOSPACE);
        col.addView(t);
        col.addView(Ui.espacio(e.ctx, 4));
        return col;
    }

    private static View pasoIaManual(Estado e, String numero, String etiqueta, String texto) {
        LinearLayout contenido = Ui.col(e.ctx);
        contenido.addView(Ui.tv(e.ctx, texto, 12, Tema.texto, false));
        return pasoIaManual(e, numero, etiqueta, contenido);
    }

    private static View pasoIaManual(Estado e, String numero, String etiqueta, View contenido) {
        LinearLayout fila = Ui.row(e.ctx);
        fila.setGravity(Gravity.TOP);
        LinearLayout lateral = Ui.col(e.ctx);
        lateral.setGravity(Gravity.CENTER_HORIZONTAL);
        lateral.addView(Omega.icono(e.ctx, numero, Omega.CIAN, 34));
        TextView et = centrado(e, etiqueta, 10, C_ACENTO, true);
        lateral.addView(et);
        LinearLayout.LayoutParams lpLateral = Ui.lp(Ui.dp(e.ctx, 74), -2);
        lateral.setLayoutParams(lpLateral);
        fila.addView(lateral);
        LinearLayout tarjeta = tarjetaCol(e);
        tarjeta.addView(contenido);
        fila.addView(tarjeta, new LinearLayout.LayoutParams(0, -2, 1f));
        return fila;
    }

    // ------------------------------------------------------------------ 35: Manual + Terminal

    private static final String[][] COMANDOS_MANUALES = {
            {"help", "Muestra la ayuda", ">_"},
            {"commands", "Lista de comandos", "☰"},
            {"status", "Estado del sistema", "ⓘ"},
            {"clear", "Limpia la terminal", "⚙"},
            {"files", "Ver archivos locales", "🗂"},
            {"ping", "Probar conexión", "📶"},
            {"about", "Acerca de FreeLLMAPI", "▤"},
            {"exit", "Salir del terminal", "🗑"},
    };

    private static View panelManual(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        LinearLayout cab = Ui.row(e.ctx);
        cab.addView(Omega.icono(e.ctx, ">_", Omega.CIAN, 52));
        LinearLayout textos = Ui.col(e.ctx);
        textos.setPadding(Ui.dp(e.ctx, 10), 0, 0, 0);
        textos.addView(Omega.textoDegradado(e.ctx, "MANUAL + TERMINAL", 20));
        textos.addView(Ui.tv(e.ctx, "FreeLLMAPI · v1.3.6 Alfa · MODO LOCAL",
                12, Omega.VIOLETA, true));
        cab.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(cab);

        LinearLayout chips = Ui.row(e.ctx);
        TextView chipConexion = Omega.chipEstado(e.ctx,
                motorConectado() ? "CONECTADO\nFreeLLMAPI" : "MOTOR: " + MotorService.estado
                        + "\nFreeLLMAPI",
                motorConectado());
        chipConexion.setOnClickListener(v -> refrescarPanelModo(e));
        chips.addView(chipConexion, new LinearLayout.LayoutParams(0, -2, 1f));
        chips.addView(Omega.chipEstado(e.ctx, "0 TOKENS\nsin gasto", true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        chips.addView(Omega.chipEstado(e.ctx, "IA EN ESPERA\nstandby", false),
                new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(chips);
        col.addView(Ui.tv(e.ctx,
                "Terminal manual justo debajo: manual@freellmapi:~$ · 0 tokens usados · "
                        + "100% local. Un comando peligroso se bloquea y se avisa, no se "
                        + "ejecuta en silencio.",
                11, Tema.tenue, false));

        // Comandos manuales en rejilla
        LinearLayout filaTitulo = Ui.row(e.ctx);
        filaTitulo.addView(Ui.tv(e.ctx, "☰ COMANDOS MANUALES", 15, Tema.texto, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        filaTitulo.addView(Omega.chipEstado(e.ctx, "⚡ SIN GASTO DE TOKENS", true));
        col.addView(filaTitulo);
        col.addView(Ui.tv(e.ctx,
                "Ejecución local · No llama a la IA · No consume tokens. "
                        + "Toque: ejecuta de verdad en el sandbox. Pulsación larga: inserta.",
                11, Tema.tenue, false));
        LinearLayout rejilla = Ui.col(e.ctx);
        for (int i = 0; i < COMANDOS_MANUALES.length; i += 2) {
            LinearLayout fila = Ui.row(e.ctx);
            fila.setGravity(Gravity.TOP);
            fila.addView(celdaComandoManual(e, COMANDOS_MANUALES[i]),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            if (i + 1 < COMANDOS_MANUALES.length) {
                fila.addView(celdaComandoManual(e, COMANDOS_MANUALES[i + 1]),
                        new LinearLayout.LayoutParams(0, -2, 1f));
            }
            rejilla.addView(fila);
        }
        col.addView(rejilla);

        // IA en espera
        LinearLayout tarjetaEspera = tarjetaCol(e);
        LinearLayout filaEspera = Ui.row(e.ctx);
        filaEspera.addView(Omega.icono(e.ctx, "🧠", Omega.VIOLETA, 48));
        LinearLayout textosEspera = Ui.col(e.ctx);
        textosEspera.setPadding(Ui.dp(e.ctx, 10), 0, 0, 0);
        textosEspera.addView(Ui.tv(e.ctx, "IA EN ESPERA ●", 15, Omega.MAGENTA, true));
        textosEspera.addView(Ui.tv(e.ctx,
                "La IA no está activa. Usa los comandos manuales sin gastar tokens.",
                12, Tema.tenue, false));
        filaEspera.addView(textosEspera, new LinearLayout.LayoutParams(0, -2, 1f));
        filaEspera.addView(Omega.chipEstado(e.ctx, "··· STANDBY", false));
        tarjetaEspera.addView(filaEspera);
        col.addView(tarjetaEspera);

        // IA Pregunta
        LinearLayout tarjetaPregunta = tarjetaCol(e);
        LinearLayout filaPreguntaTitulo = Ui.row(e.ctx);
        filaPreguntaTitulo.addView(Ui.tv(e.ctx, "✦ IA PREGUNTA", 14, Tema.texto, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        filaPreguntaTitulo.addView(Ui.tv(e.ctx, "Opcional · consume tokens vía motor",
                11, Tema.tenue, false));
        tarjetaPregunta.addView(filaPreguntaTitulo);
        EditText pregunta = Ui.input(e.ctx, "Escribe tu pregunta para la IA…", false);
        pregunta.setSingleLine(false);
        pregunta.setMaxLines(3);
        tarjetaPregunta.addView(pregunta);
        TextView contador = Ui.tv(e.ctx, "0/500", 11, Tema.tenue, false);
        contador.setGravity(Gravity.END);
        tarjetaPregunta.addView(contador);
        pregunta.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                contador.setText((s == null ? 0 : s.length()) + "/500");
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        LinearLayout filaBotonesIa = Ui.row(e.ctx);
        Button btnLlamar = Ui.btn(e.ctx, "⚡ Llamar IA\nConsume tokens", true, v -> {
            String texto = pregunta.getText() == null ? "" : pregunta.getText().toString().trim();
            if (texto.isEmpty()) texto = textoEntrada(e);
            if (texto.isEmpty()) {
                Ui.toast(e.ctx, "Escribe tu pregunta o una tarea para la IA");
                return;
            }
            e.modo = MODO_IA_TERMINAL;
            aplicarModo(e);
            scrollA(e, e.panelModo);
            pedirComandoIa(e, texto);
        });
        btnLlamar.setTextSize(13);
        btnLlamar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaBotonesIa.addView(btnLlamar);
        Button btnPregunta = Ui.btn(e.ctx, "💬 IA Pregunta\nEnviar consulta", false, v -> {
            String texto = pregunta.getText() == null ? "" : pregunta.getText().toString().trim();
            if (texto.isEmpty()) texto = textoEntrada(e);
            if (texto.isEmpty()) {
                Ui.toast(e.ctx, "Escribe tu pregunta para la IA");
                return;
            }
            if (texto.length() > 500) texto = texto.substring(0, 500);
            preguntarIa(e, texto);
            scrollA(e, e.panelModo);
        });
        btnPregunta.setTextSize(13);
        btnPregunta.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaBotonesIa.addView(btnPregunta);
        tarjetaPregunta.addView(filaBotonesIa);
        col.addView(tarjetaPregunta);
        col.addView(centrado(e, "MANUAL + TERMINAL · FreeLLMAPI", 11, Tema.tenue, true));
        return col;
    }

    private static View celdaComandoManual(Estado e, String[] comando) {
        LinearLayout celda = Ui.col(e.ctx);
        celda.setBackground(Tema.tarjeta());
        celda.setPadding(Ui.dp(e.ctx, 10), Ui.dp(e.ctx, 10), Ui.dp(e.ctx, 10), Ui.dp(e.ctx, 10));
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2);
        lp.setMargins(Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3));
        celda.setLayoutParams(lp);
        LinearLayout fila = Ui.row(e.ctx);
        fila.addView(Omega.icono(e.ctx, comando[2], Omega.CIAN, 36));
        LinearLayout textos = Ui.col(e.ctx);
        textos.setPadding(Ui.dp(e.ctx, 8), 0, 0, 0);
        TextView nombre = Ui.tv(e.ctx, comando[0], 15, C_ACENTO, true);
        nombre.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        textos.addView(nombre);
        textos.addView(Ui.tv(e.ctx, comando[1], 11, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        fila.addView(Ui.tv(e.ctx, "⧉", 14, Tema.tenue, false));
        celda.addView(fila);
        celda.setOnClickListener(v -> {
            ejecutarConChequeo(e, comando[0], false);
            scrollA(e, e.salida);
        });
        celda.setOnLongClickListener(v -> {
            e.entrada.setText(comando[0]);
            e.entrada.setSelection(comando[0].length());
            Ui.toast(e.ctx, "«" + comando[0] + "» insertado en la entrada");
            return true;
        });
        return celda;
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
        Button btnCopiarConsola = Ui.btn(e.ctx, "⧉", false, v -> {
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

        e.salida = Ui.tv(e.ctx, "", 13, C_TEXTO, false);
        e.salida.setTypeface(Typeface.MONOSPACE);
        e.salida.setTextIsSelectable(true);
        e.salida.setPadding(Ui.dp(e.ctx, 10), Ui.dp(e.ctx, 10), Ui.dp(e.ctx, 10), Ui.dp(e.ctx, 10));
        e.salida.setBackgroundColor(C_FONDO_TERM);
        e.salida.setAutoLinkMask(android.text.util.Linkify.WEB_URLS);
        e.salida.setLinksClickable(true);
        TermuxEstilo.aplicar(e.salida);
        e.scrollSalida = Ui.scroll(e.ctx, e.salida);
        e.scrollSalida.setNestedScrollingEnabled(false);
        e.scrollSalida.setLayoutParams(Ui.lp(-1, Ui.dp(e.ctx, 320)));
        tarjeta.addView(e.scrollSalida);
        if (TermuxEstilo.teclasExtra()) {
            tarjeta.addView(teclasExtraConsola(e));
        }
        tarjeta.addView(Ui.espacio(e.ctx, 8));

        e.entrada = Ui.input(e.ctx, "Escribe un comando…", false);
        e.entrada.setTypeface(Typeface.MONOSPACE);
        e.entrada.setSingleLine(false);
        e.entrada.setMinLines(1);
        e.entrada.setMaxLines(4);
        tarjeta.addView(e.entrada);

        LinearLayout fila1 = Ui.row(e.ctx);
        e.btnPrincipal = Ui.btn(e.ctx, "Ejecutar", v -> accionPrincipal(e));
        e.btnPrincipal.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila1.addView(e.btnPrincipal);
        tarjeta.addView(fila1);

        LinearLayout fila2 = Ui.row(e.ctx);
        Button btnDirecto = Ui.btn(e.ctx, "Ejecutar directo", false, v -> {
            String cmd = textoEntrada(e);
            if (!cmd.isEmpty()) ejecutarConChequeo(e, cmd, false);
        });
        btnDirecto.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila2.addView(btnDirecto);
        Button btnIa = Ui.btn(e.ctx, "Llamar IA", false, v -> llamarIa(e));
        btnIa.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila2.addView(btnIa);
        Button btnLimpiar = Ui.btn(e.ctx, "Limpiar", false, v -> {
            e.salida.setText("");
            if (e.salidaPreview != null) e.salidaPreview.setText("");
            imprimirPrompt(e);
        });
        btnLimpiar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila2.addView(btnLimpiar);
        tarjeta.addView(fila2);

        LinearLayout filaHist = Ui.row(e.ctx);
        Button btnHistArriba = Ui.btn(e.ctx, "▲ Historial", false, v -> moverHistorial(e, -1));
        btnHistArriba.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaHist.addView(btnHistArriba);
        Button btnHistAbajo = Ui.btn(e.ctx, "▼ Historial", false, v -> moverHistorial(e, 1));
        btnHistAbajo.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaHist.addView(btnHistAbajo);
        tarjeta.addView(filaHist);

        // Única fila Nueva sesión / Paquetes / Detener de la Terminal.
        LinearLayout fila32b = Ui.row(e.ctx);
        Button btnNuevaSesion = Ui.btn(e.ctx, "⊕ Nueva sesión", true, v -> {
            detener(e);
            e.salida.setText("");
            imprimir(e, "FreeLLMAPI Terminal — nueva sesión en la consola única\n");
            imprimirPrompt(e);
            Ui.toast(e.ctx, "Nueva sesión en la consola única");
        });
        btnNuevaSesion.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila32b.addView(btnNuevaSesion);
        Button btnPaquetes32b = Ui.btn(e.ctx, "▦ Paquetes", false,
                v -> scrollA(e, e.zonaTermuxInterno));
        btnPaquetes32b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila32b.addView(btnPaquetes32b);
        e.btnDetener = Ui.btn(e.ctx, "■ Detener", false, v -> detener(e));
        e.btnDetener.setTextColor(C_PELIGRO);
        e.btnDetener.setEnabled(false);
        e.btnDetener.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila32b.addView(e.btnDetener);
        tarjeta.addView(fila32b);
        col.addView(tarjeta);
        col.addView(seccionSesionesFuturista(e));
        col.addView(seccionRejillaFuturista(e));

        e.zonaPropuesta = Ui.col(e.ctx);
        col.addView(e.zonaPropuesta);
        e.zonaHistorial = Ui.col(e.ctx);
        col.addView(e.zonaHistorial);
        refrescarHistorial(e);
        return col;
    }



    /** Sesiones de la imagen Terminal futurista: principal activa en la
     *  consola única; ia-agent/dev abren su modo; Nueva = sesión nueva. */
    private static View seccionSesionesFuturista(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.seccion(e.ctx, "Sesiones", "＋ Nueva", v -> {
            detener(e); e.salida.setText("");
            imprimir(e, "FreeLLMAPI Terminal — nueva sesión\n"); imprimirPrompt(e);
        }));
        String[][] sesiones = {
                {">_", "principal", "bash · activa"},
                {"🤖", "ia-agent", "IA + Terminal"},
                {"⌨", "dev", "Manual + Terminal"},
                {"＋", "Nueva", "sesión nueva"}};
        LinearLayout fila = Ui.row(e.ctx);
        fila.setGravity(Gravity.TOP);
        fila.setPadding(Ui.dp(e.ctx, 6), 0, Ui.dp(e.ctx, 6), 0);
        for (int i = 0; i < sesiones.length; i++) {
            String[] s = sesiones[i];
            LinearLayout c2 = Ui.col(e.ctx);
            c2.setGravity(Gravity.CENTER_HORIZONTAL);
            c2.addView(Omega.icono(e.ctx, s[0], i == 0 ? Omega.CIAN : Omega.VIOLETA, 44));
            TextView n = Ui.tv(e.ctx, s[1], 13, Tema.texto, true);
            n.setGravity(Gravity.CENTER); c2.addView(n);
            TextView d = Ui.tv(e.ctx, s[2], 11, Tema.tenue, false);
            d.setGravity(Gravity.CENTER); c2.addView(d);
            View tarjeta = Ui.tarjeta(e.ctx, c2);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4));
            tarjeta.setLayoutParams(lp);
            final int idx = i;
            tarjeta.setOnClickListener(v -> {
                if (idx == 1) { e.modo = MODO_IA_TERMINAL; aplicarModo(e); }
                else if (idx == 2) { e.modo = MODO_MANUAL; aplicarModo(e); }
                else if (idx == 3) { detener(e); e.salida.setText("");
                    imprimir(e, "FreeLLMAPI Terminal — nueva sesión\n"); imprimirPrompt(e); }
                else Ui.toast(e.ctx, "Sesión principal activa en la consola única");
            });
            fila.addView(tarjeta);
        }
        col.addView(fila);
        return col;
    }

    /** Rejilla 3 columnas de la imagen: Paquetes/Repositorios/Estilo y
     *  API/Boot/Tasker, cada una a su apartado real de Termux interno. */
    private static View seccionRejillaFuturista(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.seccion(e.ctx, "Teclas extra y módulos", "Termux", null));
        String[][] modulos = {
                {"▦", "Paquetes", "pkg · apt"}, {"🗄", "Repositorios", "sources.list"},
                {"🎨", "Estilo", "tema · fuente"}, {"</>", "API", "keys · endpoints"},
                {"⏻", "Boot", "inicio auto"}, {"⚙", "Tasker", "automatiza"}};
        LinearLayout fila = null;
        for (int i = 0; i < modulos.length; i++) {
            if (i % 3 == 0) { fila = Ui.row(e.ctx); fila.setGravity(Gravity.TOP);
                fila.setPadding(Ui.dp(e.ctx, 6), 0, Ui.dp(e.ctx, 6), 0); col.addView(fila); }
            String[] m = modulos[i];
            LinearLayout c2 = Ui.col(e.ctx);
            c2.setGravity(Gravity.CENTER_HORIZONTAL);
            c2.addView(Omega.icono(e.ctx, m[0], i % 2 == 0 ? Omega.CIAN : Omega.VIOLETA, 52));
            TextView n = Ui.tv(e.ctx, m[1], 15, Tema.texto, true);
            n.setGravity(Gravity.CENTER); c2.addView(n);
            TextView d = Ui.tv(e.ctx, m[2], 11, Tema.tenue, false);
            d.setGravity(Gravity.CENTER); c2.addView(d);
            View tarjeta = Ui.tarjeta(e.ctx, c2);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 4));
            tarjeta.setLayoutParams(lp);
            tarjeta.setOnClickListener(v -> scrollA(e, e.zonaTermuxInterno));
            fila.addView(tarjeta);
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
        item.accept("Estilo", () -> scrollA(e, e.zonaTermuxInterno));
        item.accept("Elegir color", () ->
                TermuxEstilo.mostrarSelector(e.ctx, true, () -> refrescarTermuxInterno(e)));
        item.accept("Elegir fuente", () ->
                TermuxEstilo.mostrarSelector(e.ctx, false, () -> refrescarTermuxInterno(e)));
        boolean pantalla = Prefs.getBool("terminal_pantalla_encendida", false);
        item.accept("Mantener pantalla encendida: " + (pantalla ? "sí ✓" : "no"), () -> {
            boolean nuevo = !pantalla;
            Prefs.putBool("terminal_pantalla_encendida", nuevo);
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
                        + "• IA + Terminal: la IA propone y tú confirmas.\n"
                        + "• IA + Manual: escribes tú y la IA completa/corrige.\n"
                        + "• Manual + Terminal: solo comandos manuales, 0 tokens.\n\n"
                        + "Paquetes reales con apt/pkg si la sonda proot verifica "
                        + "apt (ver Diagnóstico en Termux interno). Estilo: "
                        + "Elegir color / Elegir fuente con el catálogo completo "
                        + "de termux-styling."));
        item.accept("Ajustes", () -> e.act.irA("ajustes"));
        item.accept("Reportar problema", () -> compartirTexto(e,
                "Reporte de problema — FreeLLMAPI Terminal",
                "Versión: v1.3.6 Alfa\nModo: " + e.modo + "\n\n"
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

    private static Button botonModo(Estado e, String modo, String etiqueta) {
        Button b = Ui.btn(e.ctx, etiqueta, false, v -> {
            e.modo = modo;
            aplicarModo(e);
            scrollA(e, e.zonaConsola);
        });
        b.setTextSize(12);
        b.setPadding(Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 8), Ui.dp(e.ctx, 4), Ui.dp(e.ctx, 8));
        b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        b.setTag(modo);
        e.botonesModo.add(b);
        return b;
    }

    private static void aplicarModo(Estado e) {
        for (Button b : e.botonesModo) {
            boolean activo = e.modo.equals(b.getTag());
            b.setBackground(Tema.boton(activo));
            b.setTextColor(activo ? Tema.sobreAcento : Tema.tenue);
            b.setTypeface(null, activo ? Typeface.BOLD : Typeface.NORMAL);
        }
        switch (e.modo) {
            case MODO_IA_TERMINAL:
                e.btnPrincipal.setText("Pedir comando a la IA");
                e.entrada.setHint("Describe qué quieres hacer (ej.: lista los archivos grandes)…");
                if (e.descModo != null) e.descModo.setText(
                        "Terminal IA: describes la tarea, la IA decide y propone un comando; "
                                + "con Supervisar lo confirmas antes de ejecutar y después la IA "
                                + "interpreta la salida (conclusión/evidencia).");
                break;
            case MODO_IA_MANUAL:
                e.btnPrincipal.setText("Completar / corregir con IA");
                e.entrada.setHint("Escribe tu comando; la IA lo completa o corrige…");
                if (e.descModo != null) e.descModo.setText(
                        "IA Manual: 1 tú escribes, 2 la IA completa/corrige y explica, "
                                + "3 tú decides Ejecutar/Editar/Cancelar, 4 resultado. "
                                + "«Ejecutar directo» salta la IA.");
                break;
            default:
                e.btnPrincipal.setText("Ejecutar");
                e.entrada.setHint("Escribe un comando… ej: help (prefijo «ia: » para pedir ayuda)");
                if (e.descModo != null) e.descModo.setText(
                        "Manual Terminal: solo manual, 0 tokens. Si un comando es peligroso o "
                                + "falla, se avisa y se ofrece Llamar IA.");
        }
        actualizarCabeceraTerminal(e);
        refrescarPanelModo(e);
    }

    private static void actualizarCabeceraTerminal(Estado e) {
        if (e.textoTerminalCabecera != null) {
            String prompt = MODO_MANUAL.equals(e.modo)
                    ? "manual@freellmapi:~$ " : "";
            e.textoTerminalCabecera.setText(prompt + e.cwd.getAbsolutePath());
        }
        if (e.chipEnVivo != null) {
            e.chipEnVivo.setText("● " + (e.ejecutando ? "EN VIVO" : "EN ESPERA"));
        }
    }

    // ------------------------------------------------------------------ acceso

    private static String acceso(Estado e) {
        String v = Prefs.get("accesoSistema", "ninguno");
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
            CharSequence actual = e.salida.getText();
            String nuevo = actual + texto;
            if (nuevo.length() > 200_000) nuevo = nuevo.substring(nuevo.length() - 200_000);
            e.salida.setText(nuevo);
            e.scrollSalida.post(() -> e.scrollSalida.scrollTo(0, e.salida.getHeight()));
            if (e.salidaPreview != null) {
                String preview = nuevo.length() > 4000
                        ? nuevo.substring(nuevo.length() - 4000) : nuevo;
                e.salidaPreview.setText(preview);
            }
        });
    }

    private static void imprimirPrompt(Estado e) {
        imprimir(e, "\n" + e.cwd.getAbsolutePath() + " $ ");
    }

    private static String textoEntrada(Estado e) {
        return e.entrada.getText() == null ? "" : e.entrada.getText().toString().trim();
    }

    // ------------------------------------------------------------------ acciones

    private static void accionPrincipal(Estado e) {
        String texto = textoEntrada(e);
        if (texto.isEmpty()) {
            Ui.toast(e.ctx, "Escribe algo primero");
            return;
        }
        if (texto.toLowerCase(Locale.ROOT).startsWith("ia:")) {
            pedirComandoIa(e, texto.substring(3).trim());
            return;
        }
        switch (e.modo) {
            case MODO_IA_TERMINAL:
                pedirComandoIa(e, texto);
                break;
            case MODO_IA_MANUAL:
                corregirConIa(e, texto);
                break;
            default:
                ejecutarConChequeo(e, texto, false);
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
        e.entrada.setText("");
        e.indiceHistorial = -1;
        imprimir(e, cmd + "\n");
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
                e.salida.setText("");
                if (e.salidaPreview != null) e.salidaPreview.setText("");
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
            imprimir(e, "FreeLLMAPI Android 1.2.1-omega300\n"
                    + (TermuxInterno.instalado(e.ctx)
                            ? "Termux completo dentro de FreeLLMAPI (bootstrap oficial + proot), sin apps extras.\n"
                            : "Terminal real en el sandbox de la app (/system/bin/sh), sin root requerido.\n")
                    + "Modos: IA+Terminal, IA+Manual y Manual+Terminal (0 tokens en manual).\n"
                    + "Otras distros (Kali/Debian…) vía proot-distro: PRÓXIMAMENTE.\n");
            finalizarInterno(e, cmd, 0, desdeIa);
            return;
        }
        if (primero.equals("exit")) {
            File base = new File(e.ctx.getFilesDir(), "terminal");
            e.cwd = base;
            Prefs.put("terminal_cwd", base.getAbsolutePath());
            MAIN.post(() -> {
                e.salida.setText("");
                if (e.salidaPreview != null) e.salidaPreview.setText("");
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
            e.btnDetener.setEnabled(true);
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
                    e.btnDetener.setEnabled(false);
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
                + "Prefijo «ia: » o botón «Llamar IA» para pedir ayuda a la IA.\n";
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
        Prefs.put("terminal_cwd", nuevo.getAbsolutePath());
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
            JSONArray arr = Prefs.getArr("terminal_historial");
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
        Prefs.putArr("terminal_historial", arr);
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
        if (e.indiceHistorial >= lista.size()) {
            e.entrada.setText("");
        } else {
            e.entrada.setText(lista.get(e.indiceHistorial));
            e.entrada.setSelection(e.entrada.getText().length());
        }
    }

    private static void refrescarHistorial(Estado e) {
        if (e.zonaHistorial == null) return;
        e.zonaHistorial.removeAllViews();
        List<String> lista = historial(e);
        if (lista.isEmpty()) return;
        e.zonaHistorial.addView(Ui.tv(e.ctx, "Historial reciente (toca para reutilizar)",
                14, Tema.texto, true));
        int desde = Math.max(0, lista.size() - 10);
        for (int i = lista.size() - 1; i >= desde; i--) {
            String cmd = lista.get(i);
            TextView tv = Ui.tv(e.ctx, "• " + cmd, 13, Tema.tenue, false);
            tv.setTypeface(Typeface.MONOSPACE);
            tv.setPadding(0, Ui.dp(e.ctx, 4), 0, Ui.dp(e.ctx, 4));
            tv.setOnClickListener(v -> {
                e.entrada.setText(cmd);
                e.entrada.setSelection(cmd.length());
            });
            e.zonaHistorial.addView(tv);
        }
        e.zonaHistorial.addView(Ui.btn(e.ctx, "Borrar historial", false, v -> {
            Prefs.putArr("terminal_historial", new JSONArray());
            refrescarHistorial(e);
        }));
    }

    // ------------------------------------------------------------------ IA

    private static String modelo(Estado e) {
        String m = Prefs.get("modelo", "");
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
        for (int i = 0; i < DISTROS.length; i += 4) {
            LinearLayout fila = Ui.row(e.ctx);
            fila.setGravity(Gravity.TOP);
            for (int j = i; j < Math.min(i + 4, DISTROS.length); j++) {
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
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2);
        lp.setMargins(Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3), Ui.dp(e.ctx, 3));
        celda.setLayoutParams(lp);
        celda.addView(Omega.icono(e.ctx, d.icono, d.color, 38));
        celda.addView(centrado(e, (seleccionada ? "✓ " : "") + d.corto, 12,
                seleccionada ? Tema.sobreAcento : Tema.texto, true));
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
        celda.addView(centrado(e, d.corta, 11,
                seleccionada ? Tema.sobreAcento : Tema.tenue, false));
        celda.addView(centrado(e,
                ("termux".equals(d.id)
                        ? (TermuxInterno.instalado(e.ctx) ? "bootstrap ✓" : tamanoNivel(e, d))
                        : descargada ? "⬇ descargada" : tamanoNivel(e, d)), 10,
                descargada ? C_EXITO : (seleccionada ? Tema.sobreAcento : Tema.tenue), false));
        celda.setOnClickListener(v -> {
            e.distroSel = d.id;
            Prefs.put("terminal_distro", e.distroSel);
            refrescarDistros(e);
            refrescarNivel(e);
            refrescarIniciar(e);
            actualizarProgresoSegunDistro(e);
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
            Button btnTermux = Ui.btn(e.ctx,
                    TermuxInterno.instalado(e.ctx)
                            ? "Abrir sesiones / paquetes"
                            : "▶ Instalar Termux interno", true, v -> {
                        if (TermuxInterno.instalado(e.ctx)) {
                            scrollA(e, e.zonaTermuxInterno);
                        } else {
                            iniciarInstalacion(e);
                        }
                    });
            btnTermux.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            fila.addView(btnTermux);
            col.addView(fila);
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
            Button btnCancelar = Ui.btn(e.ctx, "Cancelar descarga", false, v -> {
                e.cancelarDescarga = true;
                HttpURLConnection c = e.conexionDescarga;
                if (c != null) c.disconnect();
            });
            fila.addView(btnCancelar);
            col.addView(fila);
            col.addView(Ui.tv(e.ctx, "Fuente oficial: " + d.url, 10, Tema.tenue, false));
        } else {
            fila.addView(Ui.btnProximamente(e.ctx, "Ejecutar", true,
                    v -> explicarEjecucionDistro(e, d, archivo)));
            fila.addView(Ui.btn(e.ctx, "Eliminar", false, v -> {
                if (archivo.delete()) {
                    Prefs.put("distro_" + d.id, "");
                    Ui.toast(e.ctx, d.nombre + " eliminada");
                } else {
                    Ui.toast(e.ctx, "No se pudo eliminar el archivo");
                }
                refrescarDistros(e);
                refrescarIniciar(e);
                actualizarProgresoSegunDistro(e);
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
                : "PRÓXIMAMENTE\n\nEsta versión no incluye proot, y sin proot (o root con "
                        + "chroot) un rootfs no se puede ejecutar en Android. No se finge la "
                        + "ejecución.\n\nEl rootfs de " + d.nombre + " está descargado y "
                        + "registrado en:\n" + archivo.getAbsolutePath()
                        + "\n\nCuando se integre proot ARM64, podrá lanzarse desde aquí.";
        new AlertDialog.Builder(e.ctx, R.style.DialogoFuturista)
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
        actualizarProgreso(e, 0, "0 MB / 0 MB", "0 KB/s", "--:--");
        refrescarIniciar(e);

        File destino = archivoDistro(e, d);
        File parcial = new File(destino.getParentFile(), destino.getName() + ".part");
        long inicioDescarga = System.currentTimeMillis();

        new Thread(() -> {
            String error = null;
            long total = -1;
            long leidos = 0;
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(d.url).openConnection();
                e.conexionDescarga = conn;
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setRequestProperty("User-Agent", "FreeLLMAPI-Android");
                int codigo = conn.getResponseCode();
                if (codigo != 200) throw new Exception("HTTP " + codigo + " al descargar " + d.nombre);
                total = conn.getContentLengthLong();
                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(parcial)) {
                    byte[] buf = new byte[16384];
                    int n;
                    long ultimoAviso = 0;
                    while ((n = in.read(buf)) != -1) {
                        if (e.cancelarDescarga) throw new Exception("descarga cancelada por el usuario");
                        out.write(buf, 0, n);
                        leidos += n;
                        long ahora = System.currentTimeMillis();
                        if (ahora - ultimoAviso >= 150 || leidos == total) {
                            ultimoAviso = ahora;
                            long l = leidos, t = total;
                            int pct = t > 0 ? (int) Math.min(100, l * 100 / t) : 0;
                            double segundos = Math.max(0.1, (ahora - inicioDescarga) / 1000.0);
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
                                actualizarProgreso(e, pct,
                                        formatoBytes(l) + " / "
                                                + (t > 0 ? formatoBytes(t) : "?"),
                                        formatoVelocidad(velocidad), tiempo);
                            });
                        }
                    }
                }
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
                    actualizarProgreso(e, 100,
                            formatoBytes(tam) + " / " + formatoBytes(tam), "0 KB/s", "--:--");
                });
                Prefs.put("distro_" + d.id,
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
                        actualizarProgreso(e, pct,
                                formatoBytes(leidosFinal) + " / "
                                        + (totalFinal > 0 ? formatoBytes(totalFinal) : "?"),
                                "0 KB/s", "--:--");
                    } else {
                        Ui.toast(e.ctx, d.nombre + " descargada");
                    }
                    refrescarDistros(e);
                    refrescarIniciar(e);
                    if (errFinal == null) actualizarProgresoSegunDistro(e);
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

    private static View seccionPaquetesEstado(Estado e) {
        LinearLayout col = Ui.col(e.ctx);
        col.addView(Omega.seccion(e.ctx, "Estado real de paquetes", "command -v", null));
        LinearLayout tarjeta = tarjetaCol(e);
        tarjeta.addView(Ui.tv(e.ctx,
                "Presencia real comprobada en el sandbox. La nota de instalación depende "
                        + "del acceso configurado en Ajustes.",
                12, Tema.tenue, false));
        EditText buscador = Ui.input(e.ctx, "Buscar herramienta…", false);
        tarjeta.addView(buscador);
        LinearLayout lista = Ui.col(e.ctx);
        tarjeta.addView(lista);

        Runnable pintar = () -> {
            String filtro = buscador.getText() == null ? ""
                    : buscador.getText().toString().trim().toLowerCase(Locale.ROOT);
            lista.removeAllViews();
            boolean alguno = false;
            for (String[] p : PAQUETES) {
                if (!filtro.isEmpty() && !p[0].contains(filtro)
                        && !p[1].toLowerCase(Locale.ROOT).contains(filtro)) continue;
                alguno = true;
                lista.addView(filaPaquete(e, p[0], p[1]));
                lista.addView(Ui.espacio(e.ctx, 6));
            }
            if (!alguno) {
                lista.addView(Ui.tv(e.ctx, "Sin resultados para «" + filtro + "».",
                        13, Tema.tenue, false));
            }
        };
        buscador.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { pintar.run(); }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        pintar.run();
        col.addView(tarjeta);
        return col;
    }

    private static View filaPaquete(Estado e, String nombre, String desc) {
        LinearLayout col = Ui.col(e.ctx);
        LinearLayout fila = Ui.row(e.ctx);
        TextView titulo = Ui.tv(e.ctx, nombre, 15, Tema.texto, true);
        titulo.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        fila.addView(titulo, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView estado = Ui.tv(e.ctx, "comprobando…", 12, Tema.tenue, false);
        fila.addView(estado);
        col.addView(fila);
        col.addView(Ui.tv(e.ctx, desc, 12, Tema.tenue, false));
        col.addView(Ui.tv(e.ctx, notaInstalacion(e, nombre), 11, C_AVISO, false));

        String binario = nombre.equals("python") ? "python3"
                : nombre.equals("openssh") ? "ssh" : nombre;
        new Thread(() -> {
            String ruta = which(e, binario);
            MAIN.post(() -> {
                if (ruta != null) {
                    estado.setText("✓ presente: " + ruta);
                    estado.setTextColor(C_EXITO);
                } else {
                    estado.setText("✗ no instalado");
                    estado.setTextColor(C_PELIGRO);
                }
            });
        }, "which-" + nombre).start();

        LinearLayout tarjeta = tarjetaCol(e);
        tarjeta.addView(col);
        return tarjeta;
    }

    private static String notaInstalacion(Estado e, String nombre) {
        switch (acceso(e)) {
            case "root":
                return "Instalación (root): dentro de una distro con su gestor (apt/apk/pacman) "
                        + "o binario ARM64 en una ruta del PATH; /system es de solo lectura en la "
                        + "mayoría de dispositivos aunque haya root.";
            case "shizuku":
                return "Instalación (Shizuku): el shell uid 2000 no instala paquetes del sistema; "
                        + "usa Termux (pkg install " + nombre + ") o una distro con proot.";
            default:
                return TermuxInterno.instalado(e.ctx)
                        ? "Instalación real: apt install " + nombre
                                + " en el Termux interno (sección Paquetes)."
                        : "Instalación: instala el Termux interno y luego apt install "
                                + nombre + " (sin apps extras ni root).";
        }
    }

    /** Equivalente a `which`: busca el binario en el PATH del sandbox. */
    private static String which(Estado e, String binario) {
        // Termux interno: presencia real en files/termux/usr/bin.
        File enPrefijo = new File(TermuxInterno.prefix(e.ctx), "bin/" + binario);
        if (enPrefijo.exists()) return enPrefijo.getAbsolutePath();
        try {
            Process p = new ProcessBuilder("/system/bin/sh", "-c", "command -v " + binario)
                    .redirectErrorStream(true).start();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String linea = br.readLine();
                p.waitFor();
                if (linea != null && !linea.trim().isEmpty()) return linea.trim();
            }
        } catch (Exception ignored) {
            // si sh falla, se considera no presente
        }
        for (String dir : new String[]{"/system/bin", "/system/xbin", "/vendor/bin"}) {
            File f = new File(dir, binario);
            if (f.exists()) return f.getAbsolutePath();
        }
        return null;
    }
}
