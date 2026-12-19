/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Sesiones/pestañas de la terminal interna: un bash persistente por sesión
 * (stdin/stdout por tuberías), con su cwd, historial de salida, teclas extra
 * ESC TAB CTRL ALT ← ↑ ↓ → HOME END, copiar/pegar y enlaces clicables.
 *
 * Límite honesto: sin PTY (no hay JNI de pseudo-terminal en esta versión),
 * los programas interactivos de pantalla completa (vim, htop, top) no se
 * comportan como en Termux; los comandos normales, apt/pkg, scripts y
 * tuberías sí. CTRL+C envía SIGINT al proceso de la sesión cuando el pid es
 * accesible; si no, Detener lo termina.
 */
public final class TermuxSesiones {

    private TermuxSesiones() {}

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<Sesion> SESIONES = new ArrayList<>();
    private static int activa = 0;
    private static int contador = 0;

    private static final class Sesion {
        int id;
        String nombre;
        String cwdGuest = TermuxInterno.GUEST_HOME;
        Process proceso;
        OutputStream stdin;
        StringBuilder salida = new StringBuilder();
        boolean ctrlPendiente = false;
        boolean altPendiente = false;
    }

    private static final class Ui {
        Context ctx;
        LinearLayout pestanas;
        TextView salida;
        ScrollView scroll;
        EditText entrada;
        TextView estado;
    }

    public static View crear(Context ctx) {
        Ui ui = new Ui();
        ui.ctx = ctx;
        LinearLayout col = com.dujani.freellmapi.Ui.col(ctx);
        col.setTag("termux-sesiones");
        col.addView(Omega.seccion(ctx, "SESIONES", "bash persistente", null));
        LinearLayout tarjeta = com.dujani.freellmapi.Ui.col(ctx);
        tarjeta.setBackground(Tema.tarjeta());
        int pad = com.dujani.freellmapi.Ui.dp(ctx, 12);
        tarjeta.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = com.dujani.freellmapi.Ui.lp(-1, -2);
        lp.setMargins(0, com.dujani.freellmapi.Ui.dp(ctx, 4),
                0, com.dujani.freellmapi.Ui.dp(ctx, 8));
        tarjeta.setLayoutParams(lp);

        ui.pestanas = com.dujani.freellmapi.Ui.row(ctx);
        tarjeta.addView(ui.pestanas);
        ui.estado = com.dujani.freellmapi.Ui.tv(ctx, "", 11, Tema.tenue, false);
        tarjeta.addView(ui.estado);

        LinearLayout filaConsola = com.dujani.freellmapi.Ui.row(ctx);
        filaConsola.addView(com.dujani.freellmapi.Ui.tv(ctx,
                "🔴 🟡 🟢  Terminal — FreeLLMAPI", 12, Tema.texto, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        Button btnCopiar = com.dujani.freellmapi.Ui.btn(ctx, "⧉ Copiar", false, v -> {
            ClipboardManager cm = (ClipboardManager)
                    ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("terminal",
                        ui.salida.getText().toString()));
                com.dujani.freellmapi.Ui.toast(ctx, "Salida copiada");
            }
        });
        btnCopiar.setTextSize(11);
        filaConsola.addView(btnCopiar);
        Button btnExpandir = com.dujani.freellmapi.Ui.btn(ctx, "⛶", false, v -> {
            int alto = ui.scroll.getLayoutParams().height;
            int grande = com.dujani.freellmapi.Ui.dp(ctx, 520);
            int normal = com.dujani.freellmapi.Ui.dp(ctx, 260);
            ui.scroll.setLayoutParams(com.dujani.freellmapi.Ui.lp(-1,
                    alto >= grande ? normal : grande));
        });
        btnExpandir.setTextSize(11);
        filaConsola.addView(btnExpandir);
        tarjeta.addView(filaConsola);

        ui.salida = com.dujani.freellmapi.Ui.tv(ctx, "", 13, TermuxEstilo.texto(), false);
        ui.salida.setTextIsSelectable(true);
        ui.salida.setAutoLinkMask(Linkify.WEB_URLS);
        ui.salida.setLinksClickable(true);
        ui.salida.setPadding(com.dujani.freellmapi.Ui.dp(ctx, 10),
                com.dujani.freellmapi.Ui.dp(ctx, 10),
                com.dujani.freellmapi.Ui.dp(ctx, 10),
                com.dujani.freellmapi.Ui.dp(ctx, 10));
        TermuxEstilo.aplicar(ui.salida);
        ui.scroll = com.dujani.freellmapi.Ui.scroll(ctx, ui.salida);
        ui.scroll.setNestedScrollingEnabled(false);
        ui.scroll.setLayoutParams(com.dujani.freellmapi.Ui.lp(-1,
                com.dujani.freellmapi.Ui.dp(ctx, 260)));
        tarjeta.addView(ui.scroll);

        if (TermuxEstilo.teclasExtra()) {
            tarjeta.addView(teclasExtra(ui));
        }

        ui.entrada = com.dujani.freellmapi.Ui.input(ctx,
                "Comando… (ej.: pkg update)", false);
        ui.entrada.setTypeface(android.graphics.Typeface.MONOSPACE);
        tarjeta.addView(ui.entrada);

        LinearLayout fila = com.dujani.freellmapi.Ui.row(ctx);
        Button btnNueva = com.dujani.freellmapi.Ui.btn(ctx, "⊕ Nueva sesión", true,
                v -> nuevaSesion(ui));
        btnNueva.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila.addView(btnNueva);
        Button btnEjecutar = com.dujani.freellmapi.Ui.btn(ctx, "Ejecutar", true,
                v -> ejecutar(ui));
        btnEjecutar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila.addView(btnEjecutar);
        Button btnDetener = com.dujani.freellmapi.Ui.btn(ctx, "■ Detener", false,
                v -> detener(ui));
        btnDetener.setTextColor(0xFFF85149);
        btnDetener.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila.addView(btnDetener);
        tarjeta.addView(fila);

        LinearLayout fila2 = com.dujani.freellmapi.Ui.row(ctx);
        Button btnPegar = com.dujani.freellmapi.Ui.btn(ctx, "Pegar", false, v -> {
            ClipboardManager cm = (ClipboardManager)
                    ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()
                    && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(ctx);
                if (cs != null) ui.entrada.setText(cs.toString());
            }
        });
        btnPegar.setTextSize(12);
        btnPegar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila2.addView(btnPegar);
        Button btnCerrar = com.dujani.freellmapi.Ui.btn(ctx, "Cerrar sesión", false,
                v -> cerrarSesion(ui));
        btnCerrar.setTextSize(12);
        btnCerrar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila2.addView(btnCerrar);
        tarjeta.addView(fila2);

        tarjeta.addView(com.dujani.freellmapi.Ui.tv(ctx,
                "Sin PTY en esta versión: comandos, apt/pkg y scripts reales; "
                        + "vim/htop/top interactivos quedan limitados.",
                11, Tema.tenue, false));
        col.addView(tarjeta);

        if (SESIONES.isEmpty()) {
            ui.estado.setText(TermuxInterno.instalado(ctx)
                    ? "Pulsa «Nueva sesión» para abrir un bash del bootstrap."
                    : "Instala el Termux interno para abrir sesiones bash.");
            ui.salida.setText("$ pkg update\n$ pkg install git curl python\n"
                    + "$ termux-battery-status\n"
                    + "(ejemplos de la referencia; se ejecutan de verdad al "
                    + "instalar el bootstrap)\n");
        } else {
            refrescar(ui);
        }
        return col;
    }

    private static View teclasExtra(Ui ui) {
        String[] teclas = {"ESC", "TAB", "CTRL", "ALT", "←", "↑", "↓", "→", "HOME", "END"};
        LinearLayout fila = com.dujani.freellmapi.Ui.row(ui.ctx);
        for (String tecla : teclas) {
            Button b = com.dujani.freellmapi.Ui.btn(ui.ctx, tecla, false,
                    v -> teclaExtra(ui, tecla));
            b.setTextSize(10);
            b.setPadding(com.dujani.freellmapi.Ui.dp(ui.ctx, 2),
                    com.dujani.freellmapi.Ui.dp(ui.ctx, 6),
                    com.dujani.freellmapi.Ui.dp(ui.ctx, 2),
                    com.dujani.freellmapi.Ui.dp(ui.ctx, 6));
            b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            fila.addView(b);
        }
        return fila;
    }

    private static Sesion sesionActiva() {
        if (SESIONES.isEmpty()) return null;
        if (activa < 0 || activa >= SESIONES.size()) activa = 0;
        return SESIONES.get(activa);
    }

    private static void teclaExtra(Ui ui, String tecla) {
        Sesion s = sesionActiva();
        switch (tecla) {
            case "ESC":
                insertar(ui, "\u001b");
                break;
            case "TAB":
                insertar(ui, "\t");
                break;
            case "CTRL":
                if (s != null) s.ctrlPendiente = !s.ctrlPendiente;
                com.dujani.freellmapi.Ui.toast(ui.ctx,
                        "CTRL " + (s != null && s.ctrlPendiente
                                ? "activo: pulsa C para SIGINT" : "desactivado"));
                break;
            case "ALT":
                if (s != null) s.altPendiente = !s.altPendiente;
                com.dujani.freellmapi.Ui.toast(ui.ctx, "ALT "
                        + (s != null && s.altPendiente ? "activo" : "desactivado"));
                break;
            case "←":
                moverCursor(ui, -1);
                break;
            case "→":
                moverCursor(ui, 1);
                break;
            case "↑":
                historial(ui, -1);
                break;
            case "↓":
                historial(ui, 1);
                break;
            case "HOME":
                ui.entrada.setSelection(0);
                break;
            case "END":
                ui.entrada.setSelection(ui.entrada.getText().length());
                break;
            default:
        }
    }

    private static void insertar(Ui ui, String texto) {
        int pos = Math.max(0, ui.entrada.getSelectionStart());
        ui.entrada.getText().insert(pos, texto);
    }

    private static void moverCursor(Ui ui, int delta) {
        int pos = ui.entrada.getSelectionStart() + delta;
        pos = Math.max(0, Math.min(ui.entrada.getText().length(), pos));
        ui.entrada.setSelection(pos);
    }

    private static final List<String> HISTORIAL = new ArrayList<>();
    private static int indiceHistorial = -1;

    private static void historial(Ui ui, int delta) {
        if (HISTORIAL.isEmpty()) return;
        indiceHistorial += delta;
        indiceHistorial = Math.max(0, Math.min(HISTORIAL.size() - 1, indiceHistorial));
        ui.entrada.setText(HISTORIAL.get(indiceHistorial));
        ui.entrada.setSelection(ui.entrada.getText().length());
    }

    private static void nuevaSesion(Ui ui) {
        if (!TermuxInterno.instalado(ui.ctx)) {
            com.dujani.freellmapi.Ui.toast(ui.ctx,
                    "Instala primero el Termux interno");
            return;
        }
        Sesion s = new Sesion();
        s.id = ++contador;
        s.nombre = "Sesión " + s.id;
        SESIONES.add(s);
        activa = SESIONES.size() - 1;
        ui.estado.setText("Abriendo " + s.nombre + "…");
        new Thread(() -> {
            try {
                s.proceso = TermuxInterno.crearSesion(ui.ctx, s.cwdGuest);
                s.stdin = s.proceso.getOutputStream();
                imprimir(ui, s, "FreeLLMAPI · " + s.nombre
                        + " · bash del bootstrap Termux interno\n");
                enviar(ui, s, "echo \"bash=$BASH_VERSION · $PREFIX\"; pwd");
                leer(ui, s);
            } catch (Exception e) {
                imprimir(ui, s, "[no se pudo abrir la sesión: " + e.getMessage()
                        + "]\nRevisa el diagnóstico de estrategias.\n");
            }
            MAIN.post(() -> refrescar(ui));
        }, "termux-sesion-" + s.id).start();
        refrescar(ui);
    }

    private static void leer(Ui ui, Sesion s) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                s.proceso.getInputStream(), StandardCharsets.UTF_8))) {
            char[] buf = new char[4096];
            int n;
            while ((n = br.read(buf)) != -1) {
                String trozo = new String(buf, 0, n);
                // Marcador de fin de comando con exit y cwd reales.
                for (String linea : trozo.split("\n", -1)) {
                    if (linea.startsWith("__FLAPI__")) {
                        String[] partes = linea.split("__");
                        if (partes.length >= 4) {
                            s.cwdGuest = partes[3].trim();
                        }
                        imprimir(ui, s, "");
                    } else if (!linea.isEmpty()) {
                        imprimir(ui, s, linea + "\n");
                    }
                }
            }
        } catch (Exception ignored) {
            // Proceso cerrado: se refleja en el estado.
        }
        imprimir(ui, s, "[sesión terminada]\n");
    }

    private static void imprimir(Ui ui, Sesion s, String texto) {
        synchronized (s.salida) {
            s.salida.append(texto);
            if (s.salida.length() > 200_000) {
                s.salida.delete(0, s.salida.length() - 200_000);
            }
        }
        MAIN.post(() -> {
            if (sesionActiva() == s) {
                synchronized (s.salida) {
                    ui.salida.setText(s.salida.toString());
                }
                ui.scroll.post(() -> ui.scroll.scrollTo(0, ui.salida.getHeight()));
                ui.estado.setText(s.nombre + " · " + s.cwdGuest
                        + (s.proceso != null && s.proceso.isAlive() ? " · en vivo" : " · cerrada"));
            }
        });
    }

    private static void enviar(Ui ui, Sesion s, String comando) {
        if (s.stdin == null) return;
        try {
            String linea = comando + "\n"
                    + "echo \"__FLAPI__$?__$(pwd)__\"\n";
            s.stdin.write(linea.getBytes(StandardCharsets.UTF_8));
            s.stdin.flush();
        } catch (Exception e) {
            imprimir(ui, s, "[error al enviar: " + e.getMessage() + "]\n");
        }
    }

    private static void ejecutar(Ui ui) {
        Sesion s = sesionActiva();
        String comando = ui.entrada.getText() == null ? ""
                : ui.entrada.getText().toString().trim();
        if (comando.isEmpty()) return;
        if (s != null && s.ctrlPendiente && comando.equalsIgnoreCase("c")) {
            s.ctrlPendiente = false;
            ui.entrada.setText("");
            detener(ui);
            return;
        }
        if (s == null || s.proceso == null || !s.proceso.isAlive()) {
            com.dujani.freellmapi.Ui.toast(ui.ctx,
                    "Abre primero una sesión con «Nueva sesión»");
            return;
        }
        HISTORIAL.add(comando);
        indiceHistorial = HISTORIAL.size();
        ui.entrada.setText("");
        imprimir(ui, s, "$ " + comando + "\n");
        new Thread(() -> enviar(ui, s, comando), "termux-enviar").start();
    }

    private static void detener(Ui ui) {
        Sesion s = sesionActiva();
        if (s == null || s.proceso == null) return;
        // SIGINT real si el pid es accesible (API 26+ Process.pid()).
        boolean enviado = false;
        try {
            long pid = -1;
            try {
                Object r = s.proceso.getClass().getMethod("pid").invoke(s.proceso);
                if (r instanceof Number) pid = ((Number) r).longValue();
            } catch (Exception ignored2) {}
            if (pid > 0) {
                new ProcessBuilder("/system/bin/kill", "-INT", String.valueOf(pid))
                        .start().waitFor();
                enviado = true;
            }
        } catch (Exception ignored) {}
        imprimir(ui, s, enviado ? "^C\n" : "[deteniendo proceso de la sesión]\n");
        if (!enviado) s.proceso.destroy();
    }

    private static void cerrarSesion(Ui ui) {
        Sesion s = sesionActiva();
        if (s == null) return;
        if (s.proceso != null) s.proceso.destroyForcibly();
        SESIONES.remove(s);
        activa = Math.max(0, SESIONES.size() - 1);
        refrescar(ui);
    }

    private static void refrescar(Ui ui) {
        ui.pestanas.removeAllViews();
        for (int i = 0; i < SESIONES.size(); i++) {
            final int idx = i;
            Sesion s = SESIONES.get(i);
            Button b = com.dujani.freellmapi.Ui.btn(ui.ctx,
                    (idx == activa ? "● " : "") + s.nombre, idx == activa, v -> {
                        activa = idx;
                        refrescar(ui);
                    });
            b.setTextSize(11);
            b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            ui.pestanas.addView(b);
        }
        Sesion s = sesionActiva();
        if (s != null) {
            synchronized (s.salida) {
                ui.salida.setText(s.salida.toString());
            }
            ui.estado.setText(s.nombre + " · " + s.cwdGuest);
            TermuxEstilo.aplicar(ui.salida);
        } else {
            ui.estado.setText("Sin sesiones abiertas.");
        }
    }

    /** Para Float/Widget/Tasker: ejecuta y devuelve salida capturada. */
    public static TermuxInterno.Resultado ejecutarCapturando(Context ctx, String comando)
            throws Exception {
        return TermuxInterno.ejecutarCapturando(ctx, comando,
                TermuxInterno.GUEST_HOME, 120000);
    }
}
