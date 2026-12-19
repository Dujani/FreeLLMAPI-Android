/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.window.OnBackInvokedCallback;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    public interface ArchivoCb { void ok(Uri uri, String nombre); }

    private FrameLayout contenido;
    private LinearLayout raiz;
    private TextView tituloVista;
    private TextView chipMotor;
    private String seccionActual = "inicio";
    // Pila de navegación: Atrás/gesto retrocede paso a paso, nunca cierra la app.
    private final java.util.Deque<Object[]> pilaNav = new java.util.ArrayDeque<>();
    private View vistaActual;
    private String tituloActual = "";
    private String seccionVistaActual = "inicio";
    private boolean retrocediendo = false;
    private ArchivoCb archivoCb;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private JSONArray modelosCache = new JSONArray();
    private JSONArray clavesCache = new JSONArray();
    private final List<String[]> mensajesChat = new ArrayList<>();
    private String modeloChat = "auto";
    private volatile boolean descargandoLocal = false;
    private volatile boolean cancelarDescarga = false;
    private String modoChatManual = "";
    private String ultimoProveedorChat = "—";
    private long ultimaLatenciaChat = -1;
    private String ultimosTokensChat = "—";
    private volatile int pctDescargaLocal = 0;
    private volatile String detalleDescargaLocal = "";
    private String herramientaMulti = "Imagen";
    private String modeloMulti = "auto";
    private String tamanoImagen = "1024x1024";
    private String vozMulti = "alloy";
    private String pestanaHibrido = "Familia";

    public Context ctx() { return this; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.init(this);
        CveSyncService.programar(this);
        Api.init(this);
        TermuxApi.iniciar(this);
        Tema.cargar(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
        construirShell();
        aplicarPantallaCompleta();
        String seccionIntent = getIntent() == null ? null
                : getIntent().getStringExtra("seccion");
        // Enlace directo a cualquier apartado (capturas ADB en emulador CI y
        // accesos externos): "auditoria:<clave>", "terminal:<modo>" o sección.
        if (seccionIntent != null && seccionIntent.startsWith("auditoria:")) {
            irA("auditoria");
            Auditoria.abrirPublica(this, seccionIntent.substring("auditoria:".length()));
        } else if (seccionIntent != null && seccionIntent.startsWith("terminal:")) {
            seccionActual = "terminal";
            mostrar(Terminal.crear(this, seccionIntent.substring("terminal:".length())), "Terminal");
        } else {
            irA(seccionIntent == null || seccionIntent.isEmpty() ? "inicio" : seccionIntent);
        }
        registrarAtrasPredictivo();
        Actualizador.iniciar(this);
        handler.postDelayed(this::actualizarChip, 800);
    }

    private void construirShell() {
        FrameLayout marco = new FrameLayout(this);
        marco.addView(new Omega.Fondo(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        raiz = Ui.col(this);
        // Cabecera imagen 01: logo hexagonal + FreeLLMAPI degradado + sección
        // cian debajo + campana + perfil. Sin chip extra visible.
        LinearLayout cabecera = Ui.row(this);
        cabecera.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 2));
        cabecera.addView(Omega.icono(this, "F", Omega.CIAN, 46));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 10), 0, 0, 0);
        textos.addView(Omega.textoDegradado(this, "FreeLLMAPI", 23));
        tituloVista = Ui.tv(this, "INICIO", 12, Omega.CIAN, true);
        tituloVista.setLetterSpacing(0.32f);
        textos.addView(tituloVista);
        View subrayado = new View(this);
        subrayado.setBackgroundColor(Omega.CIAN);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(Ui.dp(this, 66), Ui.dp(this, 2));
        sp.setMargins(0, Ui.dp(this, 3), 0, 0);
        subrayado.setLayoutParams(sp);
        textos.addView(subrayado);
        cabecera.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        // Chip de motor: sigue existiendo para actualizarChip(), no se pinta
        // en la cabecera porque la imagen solo muestra campana y perfil.
        chipMotor = Ui.tv(this, "●", 12, Tema.tenue, true);
        TextView campana = botonCabecera("🔔", v -> irA("registros"));
        cabecera.addView(campana);
        TextView perfil = botonCabecera("👤", v -> irA("ajustes"));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        cp.setMargins(Ui.dp(this, 8), 0, 0, 0);
        perfil.setLayoutParams(cp);
        cabecera.addView(perfil);
        raiz.addView(cabecera);
        contenido = new FrameLayout(this);
        raiz.addView(contenido, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        raiz.addView(barraInferior());
        raiz.setOnApplyWindowInsetsListener((v, insets) -> {
            int arriba = 0;
            if (insets.getDisplayCutout() != null)
                arriba = Math.max(arriba, insets.getDisplayCutout().getSafeInsetTop());
            v.setPadding(insets.getSystemWindowInsetLeft(), arriba,
                    insets.getSystemWindowInsetRight(), 0);
            return insets;
        });
        marco.addView(raiz, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(marco);
    }

    private TextView botonCabecera(String glifo, View.OnClickListener accion) {
        TextView t = Ui.tv(this, glifo, 18, Tema.texto, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(fondoTarjetaSel(false));
        t.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        t.setOnClickListener(accion);
        return t;
    }

    private View barraInferior() {
        LinearLayout barra = Ui.row(this);
        barra.setBackground(Tema.barraInferior());
        barra.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMargins(Ui.dp(this, 10), Ui.dp(this, 2), Ui.dp(this, 10), Ui.dp(this, 8));
        barra.setLayoutParams(bp);
        String[][] items = {{"inicio", "⌂\nInicio"}, {"modelos", "⧉\nModelos"}, {"chat", "💬\nChat"},
                {"claves", "🔑\nClaves"}, {"mas", "•••\nMás"}};
        for (String[] it : items) {
            boolean activo = seccionActual.equals(it[0])
                    || ("mas".equals(it[0]) && !seccionActual.equals("inicio")
                    && !seccionActual.equals("modelos") && !seccionActual.equals("chat")
                    && !seccionActual.equals("claves"));
            Button b = Ui.btn(this, it[1], activo, v -> irA(it[0]));
            b.setTextSize(10.5f * Tema.escalaTexto);
            b.setLineSpacing(0, 1.05f);
            b.setMinHeight(Ui.dp(this, 48));
            b.setPadding(Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4));
            LinearLayout.LayoutParams par = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            par.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
            b.setLayoutParams(par);
            barra.addView(b);
        }
        return barra;
    }

    public void mostrar(View v, String titulo) {
        if (!retrocediendo && vistaActual != null && vistaActual != v
                && !titulo.equals(tituloActual)) {
            pilaNav.push(new Object[]{vistaActual, tituloActual, seccionVistaActual});
            while (pilaNav.size() > 60) pilaNav.removeLast();
        }
        vistaActual = v;
        tituloActual = titulo;
        seccionVistaActual = seccionActual;
        tituloVista.setText(titulo.toUpperCase(Locale.US));
        contenido.removeAllViews();
        contenido.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        actualizarChip();
        aplicarPantallaCompleta();
    }

    /** Atrás/gesto: diálogo/teclado primero, luego pantalla anterior; en raíz no sale. */
    public void retroceder() {
        View foco = getCurrentFocus();
        if (foco != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            WindowInsets insets = getWindow().getDecorView().getRootWindowInsets();
            if (imm != null && insets != null && insets.isVisible(WindowInsets.Type.ime())) {
                imm.hideSoftInputFromWindow(foco.getWindowToken(), 0);
                return;
            }
        }
        if (!pilaNav.isEmpty()) {
            Object[] anterior = pilaNav.pop();
            retrocediendo = true;
            seccionActual = (String) anterior[2];
            raiz.removeViewAt(raiz.getChildCount() - 1);
            raiz.addView(barraInferior());
            mostrar((View) anterior[0], (String) anterior[1]);
            seccionVistaActual = seccionActual;
            retrocediendo = false;
            return;
        }
        if (!"inicio".equals(seccionActual)) {
            retrocediendo = true;
            irA("inicio");
            retrocediendo = false;
        }
        // Ya en Inicio sin historial: quedarse dentro de la aplicación.
    }

    @Override public void onBackPressed() { retroceder(); }

    private void registrarAtrasPredictivo() {
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    (OnBackInvokedCallback) this::retroceder);
        }
    }

    /** Pantalla completa inmersiva pegajosa en toda la app. */
    public void aplicarPantallaCompleta() {
        Window w = getWindow();
        if (w == null || w.peekDecorView() == null) return;
        w.setDecorFitsSystemWindows(true);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
        WindowInsetsController ctl = w.getInsetsController();
        if (ctl != null) {
            ctl.setSystemBarsBehavior(
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            ctl.hide(WindowInsets.Type.statusBars());
        }
    }

    @Override public void onWindowFocusChanged(boolean tieneFoco) {
        super.onWindowFocusChanged(tieneFoco);
        if (tieneFoco) aplicarPantallaCompleta();
    }

    @Override protected void onResume() {
        super.onResume();
        aplicarPantallaCompleta();
        Actualizador.alVolverAPrimerPlano(this);
    }

    @Override protected void onDestroy() {
        Actualizador.detener();
        super.onDestroy();
    }

    public void refrescar() {
        Tema.cargar(this);
        pilaNav.clear(); vistaActual = null; tituloActual = "";
        construirShell(); irA(seccionActual);
    }

    public void irA(String seccion) {
        seccionActual = seccion;
        if (seccion.startsWith("pantalla:")) seccion = "inicio";
        if (seccion.startsWith("auditoria:")) seccion = "auditoria";
        if (seccion.startsWith("terminal:")) seccion = "terminal";
        // Reconstruir barra para marcar activo
        raiz.removeViewAt(raiz.getChildCount() - 1);
        raiz.addView(barraInferior());
        switch (seccion) {
            case "modelos": mostrar(vistaModelos(), "Modelos"); break;
            case "chat": mostrar(vistaChat(), "Chat"); break;
            case "claves": mostrar(vistaClaves(), "Claves y proveedores"); break;
            case "mas": mostrar(vistaMas(), "Más"); break;
            case "multimedia": mostrar(vistaMultimedia(), "Multimedia"); break;
            case "agentes": mostrar(vistaAgentes(), "Agentes"); break;
            case "analitica": mostrar(vistaAnalitica(), "Analítica"); break;
            case "registros": mostrar(vistaRegistros(), "Registros"); break;
            case "ajustes": mostrar(vistaAjustes(), "Ajustes"); break;
            case "acerca": mostrar(Licencias.crearAcerca(this), "Acerca de"); break;
            case "temas": mostrar(vistaTemasPantalla(), "Temas"); break;
            case "acceso-sistema": mostrar(vistaAccesoSistemaPantalla(), "Acceso del sistema"); break;
            case "hibrido": mostrar(vistaHibrido(), "Servidor híbrido"); break;
            case "acceso-rapido": mostrar(vistaAccesoRapidoPantalla(), "Acceso rápido"); break;
            case "ia-local": mostrar(vistaIaLocalPantalla(), "IA local"); break;
            case "auditoria": mostrar(Auditoria.crear(this), "Auditoría / Pentesting"); break;
            case "terminal": mostrar(Terminal.crear(this, "ia"), "Terminal"); break;
            default: mostrar(vistaInicio(), "Inicio"); break;
        }
    }


    private void actualizarChip() {
        boolean activo = "ACTIVO".equals(MotorService.estado);
        chipMotor.setText(activo ? "● ACTIVO" : "● " + MotorService.estado);
        chipMotor.setTextColor(activo ? Tema.exito : Tema.tenue);
        chipMotor.setBackground(Tema.chip(activo));
    }

    public void pedirArchivo(ArchivoCb cb) {
        archivoCb = cb;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, 42);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 42 && res == RESULT_OK && data != null && data.getData() != null && archivoCb != null) {
            Uri uri = data.getData();
            String nombre = uri.getLastPathSegment();
            archivoCb.ok(uri, nombre == null ? "archivo" : nombre);
        }
        archivoCb = null;
    }

    private void iniciarMotor() {
        if (motorActivo()) { Ui.toast(this, "El servidor ya está activo"); return; }
        if ("INICIANDO".equals(MotorService.estado)) {
            Ui.toast(this, "Cargando servidor: " + MotorService.fase); return;
        }
        Prefs.put("motorInicioMs", String.valueOf(System.currentTimeMillis()));
        Intent i = new Intent(this, MotorService.class).setAction(MotorService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        Ui.toast(this, "Iniciando servidor…");
        if (seccionActual.equals("inicio")) irA("inicio");
        final Runnable[] sondeo = new Runnable[1];
        sondeo[0] = () -> {
            actualizarChip();
            if ("INICIANDO".equals(MotorService.estado)) {
                handler.postDelayed(sondeo[0], 1200);
            } else if (seccionActual.equals("inicio")) {
                irA("inicio");
                if (motorActivo()) Ui.toast(this, "Servidor activo en 127.0.0.1:3001");
                else if (!MotorService.ultimoError.isEmpty())
                    Ui.toast(this, "No se pudo iniciar: " + MotorService.ultimoError);
            }
        };
        handler.postDelayed(sondeo[0], 1200);
    }

    private void confirmarDetenerMotor() {
        if (!motorActivo() && !"INICIANDO".equals(MotorService.estado)) {
            Ui.toast(this, "El servidor ya está detenido"); return;
        }
        new AlertDialog.Builder(this, R.style.DialogoFuturista)
                .setTitle("Detener servidor")
                .setMessage("Se detendrá el motor local. Las apps que usen "
                        + "http://127.0.0.1:3001/v1 dejarán de responder hasta iniciarlo de nuevo.")
                .setPositiveButton("Detener", (d, w) -> detenerMotor())
                .setNegativeButton("Cancelar", null).show();
    }

    private boolean hayConexion() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    getSystemService(CONNECTIVITY_SERVICE);
            android.net.Network n = cm == null ? null : cm.getActiveNetwork();
            android.net.NetworkCapabilities caps = n == null ? null : cm.getNetworkCapabilities(n);
            return caps != null && caps.hasCapability(
                    android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) { return false; }
    }

    private void compartirEndpoint() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Endpoint FreeLLMAPI");
        i.putExtra(Intent.EXTRA_TEXT, "FreeLLMAPI local\nEndpoint: http://127.0.0.1:3001/v1"
                + "\nEstado: " + MotorService.estado
                + "\nSolo responde dentro de este teléfono; la clave unificada no se comparte.");
        startActivity(Intent.createChooser(i, "Compartir endpoint"));
    }

    private void detenerMotor() {
        Prefs.remove("motorInicioMs");
        Intent i = new Intent(this, MotorService.class).setAction(MotorService.ACTION_STOP)
                .putExtra(MotorService.EXTRA_ORIGEN, "botón DETENER de Inicio");
        startService(i);
        handler.postDelayed(() -> { actualizarChip(); if (seccionActual.equals("inicio")) irA("inicio"); }, 1200);
    }

    private boolean motorActivo() { return "ACTIVO".equals(MotorService.estado); }

    private int clavesOnline() {
        int n = 0;
        for (int i = 0; i < clavesCache.length(); i++) {
            JSONObject k = clavesCache.optJSONObject(i);
            if (k != null && !k.optBoolean("keyless") && k.optBoolean("enabled", true)) n++;
        }
        return n;
    }

    private JSONArray modelosLocales() { return Prefs.getArr("modelosLocales"); }

    // ---------------- INICIO (imagen 01 «Panel de control») ----------------
    // Orden exacto de la referencia: Panel de control + chip versión,
    // subtítulo, hero Servidor local con CPU/RAM, Tipo de servidor (3),
    // Familia Endpoints (2), Acceso (5), Acceso rápido (2x2), botones
    // Iniciar/Detener. Debajo, sin eliminar nada, el detalle que no sale
    // en la imagen: 3 servidores, híbrido, familias y logs del motor.
    /** Tarjeta de estadística Inicio (imagen 003): icono, etiqueta, valor grande. */
    private View tarjetaStatInicio(String glifo, int color, String etiqueta, TextView valor) {
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.setBackground(fondoTarjetaSel(false));
        fila.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        fila.addView(Omega.icono(this, glifo, color, 38));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 10), 0, 0, 0);
        col.addView(Ui.tv(this, etiqueta, 12.5f, Tema.tenue, false));
        valor.setTextSize(24 * Tema.escalaTexto);
        valor.setTextColor(Tema.texto);
        valor.setTypeface(Typeface.DEFAULT_BOLD);
        if (valor.getText() == null || valor.getText().length() == 0) valor.setText("—");
        col.addView(valor);
        fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.setLayoutParams(pesoTarjeta());
        return fila;
    }

    private View vistaInicio() {
        LinearLayout c = Ui.col(this);
        boolean activo = motorActivo();
        String hibrido = Prefs.get("hibrido", "freellmapi");

        LinearLayout filaPanel = Ui.row(this);
        filaPanel.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), 0);
        View estadosInicioView = estadosInicio();


        // ---- Estadísticas (imagen Inicio futurista): datos reales ----
        c.addView(seccionInicio("📊", Omega.CIAN, "Estadísticas",
                accionSeccion("Hoy ⌄", v -> irA("analitica"))));
        final TextView estPeticiones = new TextView(this);
        final TextView estTokens = new TextView(this);
        final TextView estModelos = new TextView(this);
        estModelos.setText(activo && modelosCache.length() > 0 ? String.valueOf(modelosCache.length()) : "—");
        long inicioMs = 0;
        try { inicioMs = Long.parseLong(Prefs.get("motorInicioMs", "0")); } catch (Exception ignored) {}
        String tiempoActivo = "—";
        if (activo && inicioMs > 0) {
            long min = Math.max(0, (System.currentTimeMillis() - inicioMs) / 60000);
            tiempoActivo = (min / 60) + "h " + (min % 60) + "m";
        }
        final TextView estTiempo = new TextView(this);
        estTiempo.setText(tiempoActivo);
        LinearLayout filaEst1 = Ui.row(this);
        filaEst1.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        filaEst1.addView(tarjetaStatInicio("↗", Omega.CIAN, "Peticiones", estPeticiones), peso());
        filaEst1.addView(tarjetaStatInicio("⧉", Omega.VIOLETA, "Tokens", estTokens), peso());
        c.addView(filaEst1);
        LinearLayout filaEst2 = Ui.row(this);
        filaEst2.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        filaEst2.addView(tarjetaStatInicio("▦", Omega.MAGENTA, "Modelos activos", estModelos), peso());
        filaEst2.addView(tarjetaStatInicio("◷", Omega.CIAN, "Tiempo activo", estTiempo), peso());
        c.addView(filaEst2);
        // Núcleo 3D real (Filament + glTF dentro de la APK), relieve de la imagen.
        LinearLayout nucleo3d = Ui.col(this);
        nucleo3d.addView(Ui.tv(this, "Núcleo FreeLLMAPI · 3D", 13, Tema.texto, true));
        nucleo3d.addView(Motor3D.crear(this, 132));
        c.addView(Ui.tarjeta(this, nucleo3d));
        LinearLayout uso = Ui.col(this);
        uso.addView(Ui.tv(this, "Uso y límites", 15, Tema.texto, true));
        uso.addView(Ui.tv(this, "Sin límite diario conocido en el motor: no se inventa cuota. "
                + "Detalle real en Analítica.", 12, Tema.tenue, false));
        c.addView(Ui.tarjeta(this, uso));
        if (activo) {
            Api.analitica(new Api.JCb() {
                public void ok(JSONObject o) {
                    estPeticiones.setText(o.has("totalRequests") ? fmtNum(o.optLong("totalRequests")) : "—");
                    long tk = o.optLong("totalInputTokens") + o.optLong("totalOutputTokens");
                    estTokens.setText(tk > 0 ? fmtNum(tk) : "—");
                }
                public void err(String m) { }
            });
        }

        View heroInicio = heroServidor();

        // ---- Tipo de servidor: 3 tarjetas en fila, pulsables ----
        View seccionTipoInicio = seccionInicio("⧉", Omega.CIAN, "Tipo de servidor",
                accionSeccion("Cambiar", v -> dialogoHibrido()));
        LinearLayout filaTipo = Ui.row(this);
        filaTipo.setGravity(Gravity.TOP);
        filaTipo.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        int online = clavesOnline();
        final TextView descOnline = Ui.tv(this,
                clavesCache.length() > 0
                        ? (online > 0 ? online + " clave(s) conectada(s)" : "Sin claves conectadas")
                        : (activo ? "Claves: sin datos aún" : "Sin datos · motor detenido"),
                10, Tema.tenue, false);
        descOnline.setGravity(Gravity.CENTER);
        JSONArray locales = modelosLocales();
        TextView descAndroid = Ui.tv(this,
                locales.length() > 0 ? locales.length() + " modelo(s) local(es)" : "Sin IA local instalada",
                10, Tema.tenue, false);
        descAndroid.setGravity(Gravity.CENTER);
        TextView descHibrido = Ui.tv(this, nombreHibrido(hibrido), 10, Tema.tenue, false);
        descHibrido.setGravity(Gravity.CENTER);
        boolean selOnline = hibrido.equals("online");
        boolean selAndroid = hibrido.equals("android");
        boolean selHibrido = hibrido.contains("+") || hibrido.equals("los-tres");
        filaTipo.addView(tarjetaTipo("🖥", "Servidor local", "online", Omega.CIAN,
                descOnline, selOnline, false, v -> {
                    Prefs.put("hibrido", "online");
                    Ui.toast(this, "Tipo de servidor: Servidor local online");
                    irA("inicio");
                }));
        filaTipo.addView(tarjetaTipo("🤖", "Servidor local", "Android", Tema.exito,
                descAndroid, selAndroid, true, v -> {
                    Prefs.put("hibrido", "android");
                    Ui.toast(this, "Tipo de servidor: Servidor local Android");
                    irA("inicio");
                }));
        filaTipo.addView(tarjetaTipo("⬡", "Servidor híbrido", "Local + Nube", Omega.VIOLETA,
                descHibrido, selHibrido, false, v -> {
                    if (selHibrido) { irA("hibrido"); return; }
                    Prefs.put("hibrido", "freellmapi+online");
                    Ui.toast(this, "Tipo de servidor: Servidor híbrido Local + Nube");
                    irA("inicio");
                }));

        // ---- Familia Endpoints: Endpoints / Proveedores con datos reales ----
        final TextView tvActivos = estadoSeccion(
                activo && modelosCache.length() > 0 ? modelosCache.length() + " activos" : "— activos", activo);
        View seccionFamInicio = seccionInicio("🔗", Omega.VIOLETA, "Familia Endpoints", tvActivos);
        LinearLayout filaFam = Ui.row(this);
        filaFam.setGravity(Gravity.TOP);
        filaFam.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        final TextView numEndpoints = Ui.tv(this,
                activo && modelosCache.length() > 0 ? String.valueOf(modelosCache.length()) : "—",
                22, Tema.texto, true);
        final FrameLayout holderBarra = new FrameLayout(this);
        holderBarra.addView(new Omega.Barra(this,
                activo && modelosCache.length() > 0 ? 100 : 0),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 8)));
        LinearLayout colEnd = Ui.col(this);
        colEnd.setPadding(Ui.dp(this, 10), 0, 0, 0);
        colEnd.addView(Ui.tv(this, "Endpoints", 13, Tema.texto, true));
        colEnd.addView(numEndpoints);
        colEnd.addView(Ui.tv(this, "/v1/chat/models", 11, Tema.tenue, false));
        LinearLayout.LayoutParams barraLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 8));
        barraLp.setMargins(0, Ui.dp(this, 5), 0, 0);
        holderBarra.setLayoutParams(barraLp);
        colEnd.addView(holderBarra);
        LinearLayout tarjetaEnd = Ui.row(this);
        tarjetaEnd.setGravity(Gravity.TOP);
        tarjetaEnd.setBackground(fondoTarjetaSel(false));
        tarjetaEnd.setPadding(Ui.dp(this, 11), Ui.dp(this, 10), Ui.dp(this, 11), Ui.dp(this, 10));
        tarjetaEnd.addView(Ui.tv(this, "⬡", 26, Omega.CIAN, true));
        tarjetaEnd.addView(colEnd, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        tarjetaEnd.setLayoutParams(pesoTarjeta());
        tarjetaEnd.setOnClickListener(v -> { pestanaHibrido = "Endpoints"; irA("hibrido"); });
        filaFam.addView(tarjetaEnd);

        final TextView numProveedores = Ui.tv(this, "—", 22, Tema.texto, true);
        final TextView descProveedores = Ui.tv(this, "configurados", 11, Tema.tenue, false);
        final LinearLayout puntos = Ui.row(this);
        LinearLayout filaDescProv = Ui.row(this);
        filaDescProv.addView(descProveedores,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaDescProv.addView(puntos);
        LinearLayout colProv = Ui.col(this);
        colProv.setPadding(Ui.dp(this, 10), 0, 0, 0);
        colProv.addView(Ui.tv(this, "Proveedores", 13, Tema.texto, true));
        colProv.addView(numProveedores);
        colProv.addView(filaDescProv);
        LinearLayout tarjetaProv = Ui.row(this);
        tarjetaProv.setGravity(Gravity.TOP);
        tarjetaProv.setBackground(fondoTarjetaSel(false));
        tarjetaProv.setPadding(Ui.dp(this, 11), Ui.dp(this, 10), Ui.dp(this, 11), Ui.dp(this, 10));
        tarjetaProv.addView(Ui.tv(this, "👥", 24, Omega.VIOLETA, true));
        tarjetaProv.addView(colProv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        tarjetaProv.setLayoutParams(pesoTarjeta());
        tarjetaProv.setOnClickListener(v -> irA("claves"));
        filaFam.addView(tarjetaProv);
        if (activo && clavesCache.length() > 0) {
            java.util.Set<String> conf = proveedoresConfigurados();
            numProveedores.setText(String.valueOf(conf.size()));
            descProveedores.setText(conf.isEmpty() ? "sin configurar" : "configurados");
            pintarPuntos(puntos, conf);
        }

        View accesoInicio = vistaAcceso();
        View accesoRapidoInicio = vistaAccesoRapido();

        // ---- Botones grandes al final, como la imagen ----
        LinearLayout filaBotones = Ui.row(this);
        filaBotones.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 2));
        Button iniciar = Ui.btn(this, "▶  Iniciar servidor", true, v -> iniciarMotor());
        iniciar.setTextSize(15 * Tema.escalaTexto);
        iniciar.setMinHeight(Ui.dp(this, 54));
        iniciar.setLayoutParams(pesoTarjeta());
        filaBotones.addView(iniciar);
        Button detener = Ui.btn(this, "■  Detener servidor", false, v -> confirmarDetenerMotor());
        detener.setTextSize(15 * Tema.escalaTexto);
        detener.setMinHeight(Ui.dp(this, 54));
        detener.setTextColor(Tema.peligro);
        detener.setBackground(fondoRojo());
        detener.setLayoutParams(pesoTarjeta());
        filaBotones.addView(detener);
        c.addView(filaBotones);

        // ---- Detalle conservado (no sale en la imagen): 3 servidores,
        // híbrido, familias y logs, con el mismo estilo compacto ----
        c.addView(seccionInicio("⧉", Omega.VIOLETA, "Servidores",
                accionSeccion(nombreHibrido(hibrido) + " ›", v -> irA("hibrido"))));
        c.addView(tarjetaServidor("Servidor local FreeLLMAPI",
                activo ? "ACTIVO" : MotorService.estado,
                "Router del repositorio dentro de la app · " + MotorService.fase,
                activo ? "Detener" : "Iniciar", v -> { if (activo) confirmarDetenerMotor(); else iniciarMotor(); },
                hibrido.contains("freellmapi") || hibrido.equals("los-tres")));
        c.addView(tarjetaServidor("Servidor local online",
                activo && online > 0 ? "ACTIVO" : "INACTIVO",
                online > 0 ? online + " clave(s) de proveedor conectada(s)" : "Sin claves de proveedor; añade una en Claves",
                "Claves", v -> irA("claves"), hibrido.contains("online") || hibrido.equals("los-tres")));
        c.addView(tarjetaServidor("Servidor local Android",
                activo && locales.length() > 0 ? "ACTIVO" : (descargandoLocal ? "DESCARGANDO" : "INACTIVO"),
                locales.length() > 0 ? locales.length() + " modelo(s) local(es) instalado(s) desde Hugging Face"
                        : "Sin IA local instalada; descarga una en IA local",
                "IA local", v -> irA("ia-local"), hibrido.contains("android") || hibrido.equals("los-tres")));

        LinearLayout stats = Ui.row(this);
        stats.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        final TextView tFam = statBox("Familias", "—");
        final TextView tEnd = statBox("Endpoints", "—");
        final TextView tProv = statBox("Proveedores", "—");
        stats.addView(tFam, peso()); stats.addView(tEnd, peso()); stats.addView(tProv, peso());
        c.addView(stats);
        Button bHibrido = Ui.btn(this, "Servidor híbrido: " + nombreHibrido(hibrido), true, v -> irA("hibrido"));
        LinearLayout filaH = Ui.col(this);
        filaH.setPadding(Ui.dp(this, 12), Ui.dp(this, 2), Ui.dp(this, 12), 0);
        filaH.addView(bHibrido, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        c.addView(filaH);

        if (activo) {
            Api.modelos(new Api.ACb() {
                public void ok(JSONArray a) {
                    modelosCache = a;
                    java.util.Set<String> prov = new java.util.HashSet<>();
                    java.util.Set<String> fam = new java.util.HashSet<>();
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject m = a.optJSONObject(i);
                        if (m == null) continue;
                        prov.add(m.optString("platform"));
                        fam.add(m.optString("displayName", m.optString("modelId")));
                    }
                    tFam.setText("Familias\n" + fam.size());
                    tEnd.setText("Endpoints\n" + a.length());
                    tProv.setText("Proveedores\n" + prov.size());
                    numEndpoints.setText(String.valueOf(a.length()));
                    tvActivos.setText("● " + a.length() + " activos");
                    holderBarra.removeAllViews();
                    holderBarra.addView(new Omega.Barra(MainActivity.this, a.length() > 0 ? 100 : 0),
                            new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(MainActivity.this, 8)));
                }
                public void err(String m) {
                    tFam.setText("Familias\nsin datos");
                    tvActivos.setText("● sin datos");
                }
            });
            Api.claves(new Api.ACb() {
                public void ok(JSONArray a) {
                    clavesCache = a;
                    int n = clavesOnline();
                    descOnline.setText(n > 0 ? n + " clave(s) conectada(s)" : "Sin claves conectadas");
                    java.util.Set<String> conf = proveedoresConfigurados();
                    numProveedores.setText(String.valueOf(conf.size()));
                    descProveedores.setText(conf.isEmpty() ? "sin configurar" : "configurados");
                    pintarPuntos(puntos, conf);
                }
                public void err(String m) { descProveedores.setText("sin datos"); }
            });
        } else {
            tFam.setText("Familias\ninicia el motor");
            tEnd.setText("Endpoints\n—");
            tProv.setText("Proveedores\n—");
            descProveedores.setText("sin datos · motor detenido");
        }

        LinearLayout logs = Ui.col(this);
        logs.addView(Ui.tv(this, "Motor · estado y registros", 15, Tema.texto, true));
        logs.addView(Ui.tv(this, "Estado: " + MotorService.estado + " · " + MotorService.fase
                + (MotorService.ultimoError.isEmpty() ? "" : "\nÚltimo error: " + MotorService.ultimoError), 12.5f, Tema.tenue, false));
        logs.addView(Ui.filaBotones(this,
                Ui.btn(this, "Ver logs", false, v -> irA("registros")),
                Ui.btn(this, "Copiar logs", false, v -> copiar(MotorService.diagnostico())),
                Ui.btn(this, "Probar /api/ping", false, v -> probarPing()),
                Ui.btn(this, "Compartir endpoint", false, v -> compartirEndpoint())));
        c.addView(tarjetaCompacta(logs));
        c.addView(estadosInicioView);
        // Conservado debajo del orden de la imagen: acceso, acceso rápido,
        // hero, tipo de servidor y familia/endpoints (sin perder funciones).
        c.addView(accesoInicio);
        c.addView(accesoRapidoInicio);
        c.addView(heroInicio);
        c.addView(seccionTipoInicio);
        c.addView(filaTipo);
        c.addView(seccionFamInicio);
        c.addView(filaFam);
        return Ui.scroll(this, c);
    }

    /** Estados reales integrados en Inicio (sin pantallas numeradas):
     *  sin conexión, carga del servidor, primera configuración, puerto
     *  3001 ocupado y compartir endpoint. Solo aparecen si ocurren. */
    private View estadosInicio() {
        LinearLayout col = Ui.col(this);
        boolean puertoOcupado = "ERROR".equals(MotorService.estado)
                && (MotorService.ultimoError.contains("3001")
                || MotorService.fase.contains("3001"));
        if (!hayConexion()) {
            LinearLayout t = Ui.col(this);
            t.addView(Ui.tv(this, "⚠ Sin conexión", 15, Tema.peligro, true));
            t.addView(Ui.tv(this, "No hay red activa: los proveedores online no responderán. "
                    + "El servidor local sigue disponible en 127.0.0.1:3001.", 12.5f, Tema.tenue, false));
            t.addView(Ui.btn(this, "Reintentar", false, v -> irA("inicio")));
            col.addView(tarjetaCompacta(t));
        }
        if ("INICIANDO".equals(MotorService.estado)) {
            LinearLayout t = Ui.col(this);
            t.addView(Ui.tv(this, "⏳ Cargando servidor…", 15, Omega.CIAN, true));
            t.addView(Ui.tv(this, MotorService.fase, 12.5f, Tema.tenue, false));
            ProgressBar barra = new ProgressBar(this, null,
                    android.R.attr.progressBarStyleHorizontal);
            barra.setIndeterminate(true);
            t.addView(barra);
            col.addView(tarjetaCompacta(t));
        }
        if (puertoOcupado) {
            LinearLayout t = Ui.col(this);
            t.addView(Ui.tv(this, "⚠ Puerto 3001 ocupado", 15, Tema.peligro, true));
            t.addView(Ui.tv(this, MotorService.ultimoError.isEmpty()
                    ? MotorService.fase : MotorService.ultimoError, 12.5f, Tema.tenue, false));
            t.addView(Ui.tv(this, "Detén la otra app/servidor que usa 3001 o reinicia FreeLLMAPI.",
                    12.5f, Tema.tenue, false));
            t.addView(Ui.filaBotones(this,
                    Ui.btn(this, "Reintentar iniciar", true, v -> iniciarMotor()),
                    Ui.btn(this, "Ver logs", false, v -> irA("registros"))));
            col.addView(tarjetaCompacta(t));
        }
        if (!"1".equals(Prefs.get("primeraConfigHecha", ""))) {
            LinearLayout t = Ui.col(this);
            t.addView(Ui.tv(this, "🚀 Primera configuración", 15, Tema.texto, true));
            t.addView(Ui.tv(this, "1. Inicia el servidor.  2. Añade una clave en Claves "
                    + "(o usa un proveedor sin clave si responde).  3. Prueba en Chat. "
                    + "Endpoint local: http://127.0.0.1:3001/v1", 12.5f, Tema.tenue, false));
            t.addView(Ui.filaBotones(this,
                    Ui.btn(this, "Iniciar servidor", true, v -> iniciarMotor()),
                    Ui.btn(this, "Ir a Claves", false, v -> irA("claves")),
                    Ui.btn(this, "Entendido", false, v -> {
                        Prefs.put("primeraConfigHecha", "1"); irA("inicio");
                    })));
            col.addView(tarjetaCompacta(t));
        }
        return col;
    }

    private String versionApp() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            if (v != null && !v.isEmpty()) return "v" + v.split("-")[0];
        } catch (Exception ignored) { }
        return "v—";
    }

    /** Cabecera de sección imagen 01: icono + título + acción/estado a la derecha. */
    private View seccionInicio(String icono, int color, String titulo, View derecho) {
        LinearLayout fila = Ui.row(this);
        fila.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 6));
        TextView ic = Ui.tv(this, icono, 16, color, true);
        ic.setPadding(0, 0, Ui.dp(this, 8), 0);
        fila.addView(ic);
        fila.addView(Ui.tv(this, titulo, 17, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (derecho != null) fila.addView(derecho);
        return fila;
    }

    private TextView accionSeccion(String texto, View.OnClickListener accion) {
        TextView t = Ui.tv(this, texto, 13, Omega.CIAN, true);
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4));
        if (accion != null) t.setOnClickListener(accion);
        return t;
    }

    private TextView estadoSeccion(String texto, boolean activo) {
        return Ui.tv(this, "● " + texto, 12, activo ? Tema.exito : Tema.tenue, true);
    }

    private LinearLayout.LayoutParams pesoTarjeta() {
        LinearLayout.LayoutParams par = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        par.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        return par;
    }

    private LinearLayout tarjetaCompacta(View hijo) {
        LinearLayout l = Ui.col(this);
        l.setBackground(fondoTarjetaSel(false));
        int pad = Ui.dp(this, 12);
        l.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams par = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        par.setMargins(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 12), Ui.dp(this, 5));
        l.setLayoutParams(par);
        if (hijo != null) l.addView(hijo);
        return l;
    }

    /** Tarjeta cristal oscura; seleccionada = borde cian grueso como la imagen. */
    private GradientDrawable fondoTarjetaSel(boolean seleccionada) {
        boolean claro = Tema.luminancia(Tema.fondo) > 0.45f;
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                claro ? new int[]{Tema.superficie, Tema.superficie2}
                        : new int[]{0xE60A1226, 0xE60D0A24, 0xE6050818});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(Ui.dp(this, 14));
        g.setStroke(Ui.dp(this, seleccionada ? 2 : 1),
                seleccionada ? Omega.CIAN
                        : (claro ? Tema.borde : Color.argb(130, 0, 229, 255)));
        return g;
    }

    private GradientDrawable fondoRojo() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xE63B0A14, 0xE65C0F1D, 0xE63B0A14});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(Ui.dp(this, 14));
        g.setStroke(Ui.dp(this, 1), Tema.peligro);
        return g;
    }

    private View tarjetaTipo(String icono, String nombre1, String nombre2, int color2,
                             TextView desc, boolean seleccionada, boolean proximamente,
                             View.OnClickListener accion) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setBackground(fondoTarjetaSel(seleccionada));
        col.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 10));
        LinearLayout filaMarca = Ui.row(this);
        filaMarca.addView(new View(this),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView marca = Ui.tv(this, seleccionada ? "✓" : "○", 14,
                seleccionada ? Tema.exito : Tema.tenue, true);
        marca.setGravity(Gravity.CENTER);
        marca.setBackground(Tema.chip(seleccionada));
        marca.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
        filaMarca.addView(marca);
        filaMarca.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(filaMarca);
        TextView ic = Ui.tv(this, icono, 30, color2, true);
        ic.setGravity(Gravity.CENTER);
        col.addView(ic);
        TextView n1 = Ui.tv(this, nombre1, 12.5f, Tema.texto, true);
        n1.setGravity(Gravity.CENTER);
        col.addView(n1);
        TextView n2 = Ui.tv(this, nombre2, 12.5f, color2, true);
        n2.setGravity(Gravity.CENTER);
        col.addView(n2);
        if (proximamente) col.addView(Omega.proximamente(this));
        if (desc != null) col.addView(desc);
        col.setLayoutParams(pesoTarjeta());
        col.setOnClickListener(accion);
        return col;
    }

    private java.util.Set<String> proveedoresConfigurados() {
        java.util.Set<String> conf = new java.util.TreeSet<>();
        for (int i = 0; i < clavesCache.length(); i++) {
            JSONObject k = clavesCache.optJSONObject(i);
            if (k != null && !k.optBoolean("keyless") && k.optBoolean("enabled", true)
                    && !k.optString("platform").isEmpty()) conf.add(k.optString("platform"));
        }
        return conf;
    }

    private void pintarPuntos(LinearLayout destino, java.util.Set<String> proveedores) {
        destino.removeAllViews();
        int[] colores = {0xFFF59E0B, 0xFF38BDF8, 0xFF34D399, 0xFF8B5CF6,
                0xFFD946EF, 0xFF00E5FF, 0xFFF87171};
        int i = 0;
        for (String prov : proveedores) {
            if (i >= colores.length) break;
            TextView punto = Ui.tv(this, "●", 10, colores[i++], true);
            punto.setPadding(Ui.dp(this, 1), 0, Ui.dp(this, 1), 0);
            destino.addView(punto);
        }
        if (proveedores.isEmpty()) destino.addView(Ui.tv(this, "○", 11, Tema.tenue, true));
    }

    private LinearLayout.LayoutParams peso() {
        LinearLayout.LayoutParams par = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        par.setMargins(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
        return par;
    }

    private TextView statBox(String titulo, String valor) {
        TextView t = Ui.tv(this, titulo + "\n" + valor, 14, Tema.texto, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(fondoTarjetaSel(false));
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
        return t;
    }

    /** Hero imagen 01: servidor + ACTIVO + medidores CPU/RAM + online,
     *  endpoint, tiempo activo, peticiones, tamaño de datos y red. */
    private View heroServidor() {
        boolean activo = motorActivo();
        LinearLayout col = Ui.col(this);
        LinearLayout fila = Ui.row(this);
        fila.addView(Omega.icono(this, "▤", Omega.VIOLETA, 46));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 9), 0, Ui.dp(this, 4), 0);
        textos.addView(Ui.tv(this, "Servidor local", 12, Tema.tenue, false));
        textos.addView(Ui.tv(this, "FreeLLMAPI", 19, Tema.texto, true));
        LinearLayout filaChip = Ui.row(this);
        filaChip.addView(chipPequeno(activo ? "ACTIVO" : MotorService.estado, activo));
        textos.addView(filaChip);
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        final MedidorInicio medCpu = new MedidorInicio(this, -1, "CPU", "midiendo…");
        medCpu.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 80), Ui.dp(this, 80)));
        final TextView proxCpu = Ui.tv(this, "PRÓXIMAMENTE", 8, Omega.ROJO_PROXIMAMENTE, true);
        proxCpu.setGravity(Gravity.CENTER);
        proxCpu.setVisibility(View.INVISIBLE);
        LinearLayout colCpu = Ui.col(this);
        colCpu.setGravity(Gravity.CENTER_HORIZONTAL);
        colCpu.addView(medCpu);
        colCpu.addView(proxCpu);
        fila.addView(colCpu);

        int ramPct = ramPorcentaje();
        MedidorInicio medRam = new MedidorInicio(this, ramPct, "RAM", ramDetalle());
        medRam.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 80), Ui.dp(this, 80)));
        TextView huecoRam = Ui.tv(this, "PRÓXIMAMENTE", 8, Tema.tenue, true);
        huecoRam.setVisibility(View.INVISIBLE);
        LinearLayout colRam = Ui.col(this);
        colRam.setGravity(Gravity.CENTER_HORIZONTAL);
        colRam.addView(medRam);
        colRam.addView(huecoRam);
        fila.addView(colRam);
        col.addView(fila);
        medirCpu(medCpu, proxCpu);

        TextView online = Ui.tv(this, "🌐  Servidor local online", 12.5f, Tema.texto, false);
        online.setPadding(0, Ui.dp(this, 4), 0, 0);
        col.addView(online);
        TextView endpoint = Ui.tv(this, "http://127.0.0.1:3001/v1", 12.5f, Omega.CIAN, true);
        endpoint.setPadding(Ui.dp(this, 22), 0, 0, 0);
        endpoint.setOnClickListener(v -> copiar("http://127.0.0.1:3001/v1"));
        col.addView(endpoint);
        if (!activo || !MotorService.ultimoError.isEmpty()) {
            col.addView(Ui.tv(this, MotorService.fase
                    + (MotorService.ultimoError.isEmpty() ? "" : " · " + MotorService.ultimoError),
                    11, Tema.tenue, false));
        }

        LinearLayout filaDatos = Ui.row(this);
        filaDatos.setGravity(Gravity.TOP);
        filaDatos.setPadding(0, Ui.dp(this, 6), 0, 0);
        final String tiempo = tiempoActivoTexto();
        final TextView tvDatos = Ui.tv(this,
                "◷  Tiempo activo  " + tiempo + "\n⚡  — peticiones", 11.5f, Tema.tenue, false);
        filaDatos.addView(tvDatos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final TextView chipTamano = chipPequeno("▦ Datos —", false);
        final TextView chipRed = chipPequeno(activo ? "◎ Red —" : "◎ Red sin datos", false);
        LinearLayout colChips = Ui.col(this);
        colChips.setGravity(Gravity.END);
        colChips.addView(chipTamano);
        LinearLayout.LayoutParams redLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        redLp.setMargins(0, Ui.dp(this, 4), 0, 0);
        chipRed.setLayoutParams(redLp);
        colChips.addView(chipRed);
        filaDatos.addView(colChips);
        col.addView(filaDatos);

        // Tamaño real de los datos de la app, fuera del hilo principal.
        new Thread(() -> {
            String tam = tamanoAppTexto();
            handler.post(() -> chipTamano.setText("▦ Datos " + tam));
        }).start();
        if (activo) {
            Api.analitica(new Api.JCb() {
                public void ok(JSONObject o) {
                    tvDatos.setText("◷  Tiempo activo  " + tiempo + "\n⚡  "
                            + (o.has("totalRequests") ? fmtNum(o.optLong("totalRequests")) : "—")
                            + " peticiones");
                }
                public void err(String m) { }
            });
            new Thread(() -> {
                long inicio = System.currentTimeMillis();
                boolean ok = Api.motorActivo();
                long ms = System.currentTimeMillis() - inicio;
                handler.post(() -> chipRed.setText(ok ? "◎ Red " + ms + " ms" : "◎ Red sin respuesta"));
            }).start();
        }
        return tarjetaCompacta(col);
    }

    private TextView chipPequeno(String texto, boolean activo) {
        TextView t = Ui.tv(this, (activo ? "● " : "") + texto, 11,
                activo ? Tema.exito : Tema.tenue, true);
        t.setBackground(Tema.chip(activo));
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 9), Ui.dp(this, 4), Ui.dp(this, 9), Ui.dp(this, 4));
        return t;
    }

    private String tiempoActivoTexto() {
        if (!motorActivo()) return "—";
        long inicio = 0;
        try { inicio = Long.parseLong(Prefs.get("motorInicioMs", "0")); } catch (Exception ignored) { }
        if (inicio <= 0) return "—";
        long seg = Math.max(0, (System.currentTimeMillis() - inicio) / 1000);
        return String.format(Locale.US, "%02d:%02d:%02d", seg / 3600, (seg % 3600) / 60, seg % 60);
    }

    /** Medidor circular propio de Inicio: % real o «—» si no hay datos. */
    private class MedidorInicio extends View {
        private int pct;
        private final String etiqueta;
        private String detalle;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        MedidorInicio(android.content.Context ctx, int pct, String etiqueta, String detalle) {
            super(ctx);
            this.pct = pct;
            this.etiqueta = etiqueta;
            this.detalle = detalle == null ? "" : detalle;
        }

        void setDatos(int nuevoPct, String nuevoDetalle) {
            pct = nuevoPct;
            detalle = nuevoDetalle == null ? "" : nuevoDetalle;
            invalidate();
        }

        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float r = Math.min(w, h) / 2f - Ui.dp(getContext(), 7);
            RectF arco = new RectF(cx - r, cy - r, cx + r, cy + r);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Ui.dp(getContext(), 6));
            p.setColor(Color.argb(52, 120, 140, 200));
            cv.drawArc(arco, 135, 270, false, p);
            if (pct >= 0) {
                p.setShader(new SweepGradient(cx, cy,
                        new int[]{Omega.CIAN, Omega.VIOLETA, Omega.MAGENTA, Omega.CIAN}, null));
                cv.drawArc(arco, 135, 270f * Math.min(100, pct) / 100f, false, p);
                p.setShader(null);
                double ang = Math.toRadians(135 + 270.0 * Math.min(100, pct) / 100.0);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFFFFF);
                cv.drawCircle(cx + (float) (r * Math.cos(ang)), cy + (float) (r * Math.sin(ang)),
                        Ui.dp(getContext(), 3), p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setColor(Tema.texto);
            p.setTextSize(r * 0.50f);
            cv.drawText(pct >= 0 ? pct + "%" : "—", cx, cy + r * 0.08f, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setColor(Tema.tenue);
            p.setTextSize(r * 0.28f);
            cv.drawText(etiqueta, cx, cy + r * 0.46f, p);
            if (!detalle.isEmpty()) {
                p.setTextSize(r * 0.23f);
                cv.drawText(detalle, cx, cy + r * 0.76f, p);
            }
        }
    }

    /** CPU real del dispositivo desde /proc/stat (dos muestras). Si Android
     *  lo bloquea, «sin datos» + PRÓXIMAMENTE rojo bajo el medidor. */
    private void medirCpu(final MedidorInicio medidor, final TextView proximamente) {
        new Thread(() -> {
            long[] a = leerCpuStat();
            int pct = -1;
            if (a != null) {
                try { Thread.sleep(450); } catch (InterruptedException ignored) { }
                long[] b = leerCpuStat();
                if (b != null && b[0] > a[0]) {
                    double total = b[0] - a[0];
                    double inactivo = b[1] - a[1];
                    pct = (int) Math.round(100.0 * (1.0 - inactivo / total));
                    pct = Math.max(0, Math.min(100, pct));
                }
            }
            final int resultado = pct;
            handler.post(() -> {
                if (resultado >= 0) {
                    medidor.setDatos(resultado,
                            Runtime.getRuntime().availableProcessors() + " núcleos");
                } else {
                    medidor.setDatos(-1, "sin datos");
                    proximamente.setVisibility(View.VISIBLE);
                }
            });
        }).start();
    }

    private long[] leerCpuStat() {
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/stat"))) {
            String linea = br.readLine();
            if (linea == null || !linea.startsWith("cpu ")) return null;
            String[] partes = linea.trim().split("\\s+");
            if (partes.length < 6) return null;
            long total = 0;
            for (int i = 1; i < partes.length && i <= 8; i++) total += Long.parseLong(partes[i]);
            long inactivo = Long.parseLong(partes[4]) + Long.parseLong(partes[5]);
            return new long[]{total, inactivo};
        } catch (Exception e) {
            return null;
        }
    }

    private int ramPorcentaje() {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            if (mi.totalMem > 0) return (int) Math.round(100.0 * (mi.totalMem - mi.availMem) / mi.totalMem);
        } catch (Exception ignored) { }
        return -1;
    }

    private String ramDetalle() {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            if (mi.totalMem <= 0) return "sin datos";
            return String.format(Locale.US, "%.1f / %.1f GB",
                    (mi.totalMem - mi.availMem) / 1073741824.0, mi.totalMem / 1073741824.0);
        } catch (Exception e) { return "sin datos"; }
    }

    private View tarjetaServidor(String nombre, String estado, String detalle, String boton,
                                 View.OnClickListener accion, boolean enHibrido) {
        LinearLayout col = Ui.col(this);
        LinearLayout fila = Ui.row(this);
        fila.addView(Ui.tv(this, nombre, 15, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(chipPequeno(estado, "ACTIVO".equals(estado)));
        col.addView(fila);
        col.addView(Ui.tv(this, detalle, 12.5f, Tema.tenue, false));
        col.addView(Ui.tv(this, enHibrido ? "Participa en el modo actual" : "No participa en el modo actual", 11.5f, Tema.tenue, false));
        col.addView(Ui.filaBotones(this, Ui.btn(this, boton, true, accion)));
        return tarjetaCompacta(col);
    }

    private String nombreHibrido(String h) {
        switch (h) {
            case "freellmapi": return "Solo FreeLLMAPI";
            case "online": return "Solo Online";
            case "android": return "Solo Android";
            case "freellmapi+online": return "FreeLLMAPI + Online";
            case "freellmapi+android": return "FreeLLMAPI + Android";
            case "online+android": return "Online + Android";
            case "los-tres": return "Los tres";
            default: return h;
        }
    }

    private void dialogoHibrido() {
        String[] opciones = {"freellmapi", "online", "android", "freellmapi+online",
                "freellmapi+android", "online+android", "los-tres"};
        String[] nombres = new String[opciones.length];
        for (int i = 0; i < opciones.length; i++) nombres[i] = nombreHibrido(opciones[i]);
        new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Servidor híbrido")
                .setItems(nombres, (d, w) -> { Prefs.put("hibrido", opciones[w]); irA("inicio"); })
                .show();
    }

    private void probarPing() {
        new Thread(() -> {
            boolean ok = Api.motorActivo();
            handler.post(() -> Ui.toast(this, ok ? "/api/ping HTTP 200 · ACTIVO" : "/api/ping sin respuesta"));
        }).start();
    }

    private void copiar(String texto) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("FreeLLMAPI", texto));
        Ui.toast(this, "Copiado");
    }

    // Acceso imagen 01: Wi-Fi / LAN / Tailscale / Tor / VPN en fila de 5,
    // estado e IP reales, pulsables a su personalización.
    private View vistaAcceso() {
        LinearLayout col = Ui.col(this);
        String ipWifi = ipInterfaz("wlan");
        if (ipWifi == null) {
            String ip = ipLocal();
            if (ip != null && !esIpTailscale(ip)) ipWifi = ip;
        }
        String ipLan = ipInterfaz("eth", "en", "usb", "rndis");
        String ipTailscale = ipTailscale();
        boolean torInstalado = algunPaqueteInstalado("pkgsTor", "org.torproject.android");
        boolean tailscaleInstalado = algunPaqueteInstalado("pkgsTailscale", "com.tailscale.ipn");
        boolean vpn = vpnActiva();
        boolean hayRed = ipWifi != null || ipLan != null;
        col.addView(seccionInicio("📶", Omega.CIAN, "Acceso",
                estadoSeccion(hayRed ? "Red local" : "Sin red local", hayRed)));
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        final String wifiFinal = ipWifi;
        final String lanFinal = ipLan;
        fila.addView(tarjetaAcceso("📶", Omega.CIAN, "Wi-Fi",
                ipWifi != null ? ipWifi : "Sin IP", ipWifi != null,
                v -> dialogoRutaAcceso("Wi-Fi", wifiFinal != null
                        ? "IP local real: " + wifiFinal : "Sin IP Wi-Fi detectada en este dispositivo")));
        fila.addView(tarjetaAcceso("🌐", Omega.CIAN, "LAN",
                ipLan != null ? ipLan : "Sin Ethernet", ipLan != null,
                v -> dialogoRutaAcceso("LAN", lanFinal != null
                        ? "IP Ethernet real: " + lanFinal : "Sin interfaz Ethernet detectada en este dispositivo")));
        fila.addView(tarjetaAcceso("T", Omega.VIOLETA, "Tailscale",
                ipTailscale != null ? ipTailscale : (tailscaleInstalado ? "Instalada" : "No detectada"),
                ipTailscale != null,
                v -> dialogoPaquetes("Tailscale", "pkgsTailscale")));
        fila.addView(tarjetaAcceso("🧅", Omega.VIOLETA, "Tor",
                torInstalado ? "Instalado" : "No detectado", false,
                v -> dialogoPaquetes("Tor", "pkgsTor")));
        fila.addView(tarjetaAcceso("🛡", Omega.CIAN, "VPN",
                vpn ? "Activa" : "Sin VPN", vpn,
                v -> dialogoPaquetes("VPN", "pkgsVpn")));
        col.addView(fila);
        String ruta = Prefs.get("rutaAcceso", "Local");
        TextView nota = Ui.tv(this, "Ruta actual: " + ruta
                + " · El motor escucha solo en 127.0.0.1; LAN/Tailscale/Tor/VPN no lo exponen salvo que lo actives en Ajustes.",
                11, Tema.tenue, false);
        nota.setPadding(Ui.dp(this, 14), Ui.dp(this, 5), Ui.dp(this, 14), 0);
        col.addView(nota);
        return col;
    }

    private View tarjetaAcceso(String icono, int color, String nombre, String estado,
                               boolean seleccionada, View.OnClickListener accion) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setBackground(fondoTarjetaSel(seleccionada));
        col.setPadding(Ui.dp(this, 4), Ui.dp(this, 9), Ui.dp(this, 4), Ui.dp(this, 9));
        TextView ic = Ui.tv(this, icono, 20, color, true);
        ic.setGravity(Gravity.CENTER);
        col.addView(ic);
        TextView n = Ui.tv(this, nombre, 11, Tema.texto, true);
        n.setGravity(Gravity.CENTER);
        col.addView(n);
        TextView e = Ui.tv(this, estado, 9, seleccionada ? Tema.exito : Tema.tenue, false);
        e.setGravity(Gravity.CENTER);
        col.addView(e);
        col.setLayoutParams(pesoTarjeta());
        col.setOnClickListener(accion);
        return col;
    }

    private void dialogoRutaAcceso(String nombre, String detalle) {
        String[] rutas = {"Local", "Wi-Fi LAN", "Tailscale", "Tor", "VPN"};
        new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Personalizar " + nombre)
                .setMessage(detalle + "\nRuta guardada: " + Prefs.get("rutaAcceso", "Local")
                        + "\nEl motor escucha solo en 127.0.0.1; elegir ruta no lo expone por sí solo.")
                .setItems(rutas, (d, w) -> {
                    Prefs.put("rutaAcceso", rutas[w]);
                    Ui.toast(this, "Ruta de acceso: " + rutas[w]);
                    irA("inicio");
                })
                .setNegativeButton("Cerrar", null).show();
    }

    private View filaAcceso(String nombre, String estado, String clavePkgs) {
        LinearLayout fila = Ui.row(this);
        LinearLayout textos = Ui.col(this);
        textos.addView(Ui.tv(this, nombre, 15, Tema.texto, true));
        textos.addView(Ui.tv(this, estado, 12, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (clavePkgs != null) {
            fila.addView(Ui.btn(this, "Personalizar", false, v -> dialogoPaquetes(nombre, clavePkgs)));
        }
        return fila;
    }

    private String ipLocal() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (java.net.InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) return a.getHostAddress();
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    private String ipInterfaz(String... prefijos) {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                String nombre = ni.getName() == null ? "" : ni.getName().toLowerCase(Locale.US);
                boolean coincide = false;
                for (String pre : prefijos) if (nombre.startsWith(pre)) coincide = true;
                if (!coincide) continue;
                for (java.net.InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) return a.getHostAddress();
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    private boolean esIpTailscale(String ip) {
        try {
            String[] partes = ip.split("\\.");
            int segundo = Integer.parseInt(partes[1]);
            return partes[0].equals("100") && segundo >= 64 && segundo <= 127;
        } catch (Exception e) { return false; }
    }

    private String ipTailscale() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (java.net.InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && esIpTailscale(a.getHostAddress()))
                        return a.getHostAddress();
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    private boolean instalado(String pkg) {
        try { getPackageManager().getPackageInfo(pkg, 0); return true; }
        catch (Exception e) { return false; }
    }

    private boolean algunPaqueteInstalado(String clave, String defecto) {
        JSONArray arr = Prefs.getArr(clave);
        if (arr.length() == 0) return !defecto.isEmpty() && instalado(defecto);
        for (int i = 0; i < arr.length(); i++)
            if (instalado(arr.optString(i))) return true;
        return false;
    }

    private String nombreApp(String pkg) {
        try {
            return getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) { return null; }
    }

    private String estadoPaquetes(String clave, String defecto) {
        JSONArray arr = Prefs.getArr(clave);
        List<String> pkgs = new ArrayList<>();
        if (arr.length() == 0 && !defecto.isEmpty()) pkgs.add(defecto);
        for (int i = 0; i < arr.length(); i++) pkgs.add(arr.optString(i));
        StringBuilder sb = new StringBuilder();
        for (String p : pkgs) {
            if (sb.length() > 0) sb.append(" · ");
            String n = nombreApp(p);
            sb.append(n != null ? n + " instalada" : p + " no detectada");
        }
        return sb.length() == 0 ? "sin paquetes guardados" : sb.toString();
    }

    private boolean vpnActiva() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            android.net.Network n = cm.getActiveNetwork();
            android.net.NetworkCapabilities caps = n == null ? null : cm.getNetworkCapabilities(n);
            return caps != null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN);
        } catch (Exception e) { return false; }
    }

    private String estadoVpn() {
        return (vpnActiva() ? "VPN activa detectada" : "Sin VPN activa detectada")
                + " · " + estadoPaquetes("pkgsVpn", "");
    }

    private void dialogoPaquetes(String nombre, String clave) {
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        col.addView(Ui.tv(this, "Paquetes guardados. Al agregar solo el paquete, el nombre se detecta solo.", 13, Tema.tenue, false));
        JSONArray arr = Prefs.getArr(clave);
        for (int i = 0; i < arr.length(); i++) {
            String p = arr.optString(i);
            String n = nombreApp(p);
            col.addView(Ui.tv(this, "• " + p + (n != null ? " (" + n + ")" : " (nombre pendiente, no instalada)"), 13, Tema.texto, false));
        }
        android.widget.EditText entrada = Ui.input(this, "com.ejemplo.app", false);
        col.addView(entrada);
        new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Personalizar " + nombre).setView(col)
                .setPositiveButton("Agregar paquete", (d, w) -> {
                    String p = entrada.getText().toString().trim();
                    if (!p.isEmpty()) {
                        JSONArray a = Prefs.getArr(clave);
                        a.put(p);
                        Prefs.putArr(clave, a);
                        Ui.toast(this, nombreApp(p) != null ? "Detectada: " + nombreApp(p) : "Guardado; nombre pendiente, no se detecta instalada");
                        irA(seccionActual);
                    }
                })
                .setNegativeButton("Cerrar", null).show();
    }

    // Acceso rápido imagen 01: rejilla 2 columnas. Sin personalizar:
    // Nuevo chat / Modelos / Claves API / Estadísticas. Si el usuario lo
    // personalizó (accesoRapido guardado), se muestran los suyos.
    private static final String[][] ACCESOS = {
            {"auditoria", "Auditoría / Pentesting"}, {"terminal", "Terminal"},
            {"chat", "Chat"}, {"modelos", "Modelos"}, {"claves", "Claves"},
            {"multimedia", "Multimedia"}, {"agentes", "Agentes"}, {"analitica", "Analítica"},
            {"registros", "Registros"}, {"ajustes", "Ajustes"}, {"temas", "Temas"},
            {"hibrido", "Servidor híbrido"}, {"acceso-sistema", "Acceso del sistema"},
            {"ia-local", "IA local"}};

    private View vistaAccesoRapido() {
        LinearLayout col = Ui.col(this);
        TextView personalizable = Ui.tv(this, "✎  Personalizable", 12, Omega.CIAN, true);
        personalizable.setBackground(fondoTarjetaSel(false));
        personalizable.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        personalizable.setOnClickListener(v -> irA("acceso-rapido"));
        col.addView(seccionInicio("⚡", Tema.aviso, "Acceso rápido", personalizable));
        List<String> ids = new ArrayList<>();
        JSONArray guardado = Prefs.getArr("accesoRapido");
        if (guardado.length() > 0) {
            for (int i = 0; i < guardado.length() && ids.size() < 8; i++) ids.add(guardado.optString(i));
        } else {
            ids.add("chat"); ids.add("modelos"); ids.add("claves"); ids.add("analitica");
        }
        LinearLayout filaActual = null;
        for (int i = 0; i < ids.size(); i++) {
            if (i % 3 == 0) {
                filaActual = Ui.row(this);
                filaActual.setGravity(Gravity.TOP);
                filaActual.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
                col.addView(filaActual);
            }
            final String id = ids.get(i);
            String[] datos = datosRapido(id);
            filaActual.addView(tarjetaRapida(datos[0], datos[1], datos[2], v -> irA(id)));
            if (i == ids.size() - 1 && ids.size() % 2 == 1) {
                View hueco = new View(this);
                hueco.setLayoutParams(pesoTarjeta());
                filaActual.addView(hueco);
            }
        }
        return col;
    }

    private String[] datosRapido(String id) {
        switch (id) {
            case "chat": return new String[]{"💬", "Nuevo chat", "Iniciar conversación"};
            case "modelos": return new String[]{"▦", "Modelos", "Explorar catálogo"};
            case "claves": return new String[]{"🔑", "Claves API", "Gestionar tokens"};
            case "analitica": return new String[]{"📊", "Estadísticas", "Uso y límites"};
            default: return new String[]{glifoAcceso(id), nombreAcceso(id), descAcceso(id)};
        }
    }

    private View tarjetaRapida(String icono, String nombre, String desc,
                               View.OnClickListener accion) {
        LinearLayout fila = Ui.row(this);
        fila.setBackground(fondoTarjetaSel(false));
        fila.setPadding(Ui.dp(this, 11), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
        fila.addView(Ui.tv(this, icono, 22, Omega.CIAN, true));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 10), 0, 0, 0);
        textos.addView(Ui.tv(this, nombre, 13.5f, Tema.texto, true));
        textos.addView(Ui.tv(this, desc, 11, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(Ui.tv(this, "›", 18, Tema.tenue, true));
        fila.setLayoutParams(pesoTarjeta());
        fila.setOnClickListener(accion);
        return fila;
    }

    private String nombreAcceso(String id) {
        for (String[] a : ACCESOS) if (a[0].equals(id)) return a[1];
        return id;
    }

    private void dialogoAccesoRapido() {
        JSONArray sel = Prefs.getArr("accesoRapido");
        java.util.Set<String> marcados = new java.util.HashSet<>();
        for (int i = 0; i < sel.length(); i++) marcados.add(sel.optString(i));
        String[] nombres = new String[ACCESOS.length];
        boolean[] estado = new boolean[ACCESOS.length];
        for (int i = 0; i < ACCESOS.length; i++) {
            nombres[i] = ACCESOS[i][1];
            estado[i] = marcados.contains(ACCESOS[i][0]);
        }
        new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Acceso rápido (máximo 8)")
                .setMultiChoiceItems(nombres, estado, (d, w, c) -> estado[w] = c)
                .setPositiveButton("Guardar", (d, w) -> {
                    JSONArray a = new JSONArray();
                    for (int i = 0; i < ACCESOS.length && a.length() < 8; i++)
                        if (estado[i]) a.put(ACCESOS[i][0]);
                    Prefs.putArr("accesoRapido", a);
                    irA(seccionActual);
                })
                .setNegativeButton("Cancelar", null).show();
    }

    // ---------------- MODELOS (02) ----------------
    private View vistaModelos() {
        LinearLayout c = Ui.col(this);
        TextView chipDisp = Omega.chipEstado(this,
                motorActivo() ? modelosCache.length() + " disponibles" : MotorService.estado, motorActivo());
        LinearLayout filaGestiona = Ui.row(this);
        filaGestiona.addView(Omega.icono(this, "▦", Omega.CIAN, 56));
        LinearLayout textosGestiona = Ui.col(this);
        textosGestiona.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosGestiona.addView(Ui.tv(this, "Gestiona activa", 24, Tema.texto, true));
        textosGestiona.addView(Ui.tv(this, "enruta modelos IA", 14, Tema.tenue, false));
        textosGestiona.addView(Ui.tv(this, "● API local    ● Enrutado inteligente", 12, Omega.CIAN, false));
        filaGestiona.addView(textosGestiona,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaGestiona.addView(chipDisp);
        c.addView(Ui.tarjeta(this, filaGestiona));
        final String[] familiaSel = {"Todos"};
        final String[] proveedorSel = {"Todos"};
        final String[] ordenSel = {"Nombre"};
        android.widget.EditText buscar = Ui.input(this, "Buscar modelos", false);
        LinearLayout filaBuscar = Ui.row(this);
        filaBuscar.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        filaBuscar.addView(buscar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaBuscar.addView(Ui.btn(this, "⇅ Ordenar: " + ordenSel[0], false, v -> {
            String[] ops = {"Nombre", "Contexto", "Activados primero"};
            new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Ordenar modelos (sin latencia por modelo en el motor)")
                    .setItems(ops, (d, w) -> { ordenSel[0] = ops[w]; irA("modelos"); }).show();
        }));
        filaBuscar.addView(Ui.btnProximamente(this, "🎙", false,
                v -> Ui.toast(this, "PRÓXIMAMENTE: búsqueda por voz sin conectar")));
        c.addView(filaBuscar);
        c.addView(Omega.seccion(this, "Familias", null, null));
        LinearLayout lista = Ui.col(this);
        final Runnable[] pintarRef = new Runnable[1];
        String[] familias = {"Todos", "Chat", "Código", "Visión", "Razonamiento", "Audio", "Imágenes"};
        c.addView(filaChips(familias, 0, i -> { familiaSel[0] = familias[i]; pintarRef[0].run(); }));
        LinearLayout filaProvTitulo = Ui.row(this);
        filaProvTitulo.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), 0);
        filaProvTitulo.addView(Ui.tv(this, "Proveedores", 16, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView verTodos = Ui.tv(this, "Ver todos ›", 14, Omega.CIAN, true);
        verTodos.setOnClickListener(v -> { proveedorSel[0] = "Todos"; irA("modelos"); });
        filaProvTitulo.addView(verTodos);
        c.addView(filaProvTitulo);
        LinearLayout chipsProv = Ui.col(this);
        c.addView(chipsProv);
        Runnable pintarProveedores = () -> {
            chipsProv.removeAllViews();
            java.util.Set<String> provs = new java.util.TreeSet<>();
            for (int i = 0; i < modelosCache.length(); i++) {
                JSONObject m = modelosCache.optJSONObject(i);
                if (m != null && !m.optString("platform").isEmpty()) provs.add(m.optString("platform"));
            }
            List<String> etiquetas = new ArrayList<>();
            etiquetas.add("Todos");
            etiquetas.addAll(provs);
            int sel = Math.max(0, etiquetas.indexOf(proveedorSel[0]));
            chipsProv.addView(filaChips(etiquetas.toArray(new String[0]), sel,
                    i -> { proveedorSel[0] = etiquetas.get(i); pintarRef[0].run(); }));
        };
        c.addView(tarjetaEnrutamiento());
        TextView tituloLista = Ui.tv(this, "MODELOS", 18, Tema.texto, true);
        tituloLista.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 4));
        c.addView(tituloLista);
        c.addView(lista);
        Runnable pintar = () -> {
            lista.removeAllViews();
            String q = buscar.getText().toString().toLowerCase(Locale.US);
            List<JSONObject> filtrados = new ArrayList<>();
            for (int i = 0; i < modelosCache.length(); i++) {
                JSONObject m = modelosCache.optJSONObject(i);
                if (m == null) continue;
                String nombre = m.optString("displayName", m.optString("modelId"));
                if (!q.isEmpty() && !(nombre + " " + m.optString("platform") + " "
                        + m.optString("modelId")).toLowerCase(Locale.US).contains(q)) continue;
                if (!"Todos".equals(proveedorSel[0])
                        && !proveedorSel[0].equals(m.optString("platform"))) continue;
                if (!enFamilia(m, familiaSel[0])) continue;
                filtrados.add(m);
            }
            Collections.sort(filtrados, (a, b) -> {
                if ("Contexto".equals(ordenSel[0]))
                    return Integer.compare(b.optInt("contextWindow"), a.optInt("contextWindow"));
                if ("Activados primero".equals(ordenSel[0])) {
                    int d = Boolean.compare(b.optBoolean("enabled", true), a.optBoolean("enabled", true));
                    if (d != 0) return d;
                }
                return a.optString("displayName", a.optString("modelId"))
                        .compareToIgnoreCase(b.optString("displayName", b.optString("modelId")));
            });
            tituloLista.setText("MODELOS  ·  " + filtrados.size()
                    + (motorActivo() ? " de " + modelosCache.length() : ""));
            chipDisp.setText(motorActivo() ? "● " + modelosCache.length() + " disponibles"
                    : "● " + MotorService.estado);
            int mostrados = 0;
            for (JSONObject m : filtrados) {
                if (mostrados++ >= 120) break;
                lista.addView(tarjetaModelo(m, lista, pintarRef));
            }
            if (filtrados.isEmpty()) lista.addView(Ui.tarjeta(this,
                    Ui.tv(this, motorActivo() ? "Sin modelos para ese filtro"
                            : "Motor detenido: inicia el motor en Inicio para ver el catálogo real",
                            14, Tema.tenue, false)));
        };
        pintarRef[0] = pintar;
        buscar.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int cc) { }
            public void onTextChanged(CharSequence s, int a, int b, int cc) { pintar.run(); }
            public void afterTextChanged(android.text.Editable s) { }
        });
        pintarProveedores.run();
        pintar.run();
        if (motorActivo()) Api.modelos(new Api.ACb() {
            public void ok(JSONArray a) { modelosCache = a; pintarProveedores.run(); pintar.run(); }
            public void err(String m) { Ui.toast(MainActivity.this, m); }
        });
        return Ui.scroll(this, c);
    }

    private boolean enFamilia(JSONObject m, String familia) {
        String id = (m.optString("modelId") + " " + m.optString("displayName")).toLowerCase(Locale.US);
        switch (familia) {
            case "Visión": return m.optBoolean("supportsVision");
            case "Código": return m.optBoolean("supportsTools") || id.contains("code")
                    || id.contains("coder") || id.contains("devstral");
            case "Razonamiento": return id.contains("r1") || id.contains("reason")
                    || id.contains("thinking") || id.contains("qwq") || id.contains("deepseek");
            case "Audio": return id.contains("whisper") || id.contains("audio")
                    || id.contains("tts") || id.contains("speech");
            case "Imágenes": return id.contains("flux") || id.contains("image")
                    || id.contains("stable-diffusion") || id.contains("sdxl");
            case "Chat": return !id.contains("whisper") && !id.contains("flux")
                    && !id.contains("embedding");
            default: return true;
        }
    }

    private View tarjetaModelo(JSONObject m, LinearLayout lista, Runnable[] pintarRef) {
        boolean activo = m.optBoolean("enabled", true);
        String nombre = m.optString("displayName", m.optString("modelId"));
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.addView(Omega.icono(this, inicial(m.optString("platform")),
                activo ? Omega.CIAN : Omega.VIOLETA, 52));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 12), 0, 0, 0);
        LinearLayout filaNombre = Ui.row(this);
        filaNombre.addView(Ui.tv(this, nombre, 16, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaNombre.addView(Omega.chipEstado(this, activo ? "Activo" : "Inactivo", activo));
        col.addView(filaNombre);
        col.addView(Ui.tv(this, nombreProveedor(m.optString("platform")) + " · "
                + m.optString("modelId"), 13, Tema.tenue, false));
        StringBuilder chips = new StringBuilder();
        if (m.optInt("contextWindow") > 0)
            chips.append(fmtNum(m.optInt("contextWindow"))).append(" contexto");
        if (m.optBoolean("supportsVision")) chips.append(chips.length() > 0 ? " · " : "").append("Visión");
        if (m.optBoolean("supportsTools")) chips.append(chips.length() > 0 ? " · " : "").append("Herramientas");
        if (m.optInt("keyCount") > 0)
            chips.append(chips.length() > 0 ? " · " : "").append(m.optInt("keyCount")).append(" clave(s)");
        if (chips.length() > 0) col.addView(Ui.tv(this, chips.toString(), 12, Omega.CIAN, false));
        col.addView(Ui.tv(this, "Cuota: sin datos por modelo en el motor · Latencia: sin datos",
                12, Tema.tenue, false));
        final JSONObject modelo = m;
        col.addView(Ui.filaBotones(this,
                Ui.btn(this, "Usar en Chat", false,
                        v -> { modeloChat = modelo.optString("modelId"); irA("chat"); }),
                Ui.btn(this, activo ? "● Desactivar" : "○ Activar", activo, v -> {
                    JSONObject body = new JSONObject();
                    try { body.put("enabled", !modelo.optBoolean("enabled", true)); }
                    catch (Exception ignored) { }
                    Api.post("/api/models/" + modelo.optInt("id"), body, new Api.Cb() {
                        public void ok(String cuerpo, int s) {
                            Ui.toast(MainActivity.this, s < 300 ? "Actualizado" : "El motor respondió " + s);
                            cargarModelos(lista, pintarRef[0]);
                        }
                        public void err(String e) { Ui.toast(MainActivity.this, e); }
                    });
                })));
        fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return Ui.tarjeta(this, fila);
    }

    private View tarjetaEnrutamiento() {
        boolean auto = Prefs.getBool("enrutamientoAuto", true);
        LinearLayout col = Ui.col(this);
        LinearLayout fila = Ui.row(this);
        fila.addView(Omega.icono(this, "IA", Omega.VIOLETA, 48));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 10), 0, 0, 0);
        textos.addView(Ui.tv(this, "Enrutamiento inteligente", 18, Tema.texto, true));
        textos.addView(Ui.tv(this, "Selecciona automáticamente el mejor modelo según latencia, cuota y disponibilidad.",
                13, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(Ui.btn(this, auto ? "● ACTIVO" : "○ INACTIVO", auto, v -> {
            boolean nuevo = !Prefs.getBool("enrutamientoAuto", true);
            Prefs.putBool("enrutamientoAuto", nuevo);
            if (nuevo) modeloChat = "auto";
            Ui.toast(this, nuevo ? "Enrutamiento automático: modelo auto en Chat"
                    : "Enrutamiento automático desactivado");
            irA("modelos");
        }));
        col.addView(fila);
        LinearLayout stats = Ui.row(this);
        TextView tLat = statMini("Latencia media", "—");
        TextView tUso = statMini("Peticiones", "—");
        TextView tDisp = statMini("Disponibilidad (éxito)", "—");
        stats.addView(tLat, peso()); stats.addView(tUso, peso()); stats.addView(tDisp, peso());
        col.addView(stats);
        if (motorActivo()) Api.analitica(new Api.JCb() {
            public void ok(JSONObject o) {
                setStat(tLat, "Latencia media", o.has("avgLatencyMs") ? o.optInt("avgLatencyMs") + " ms" : "—");
                setStat(tUso, "Peticiones", o.has("totalRequests") ? fmtNum(o.optLong("totalRequests")) : "—");
                setStat(tDisp, "Disponibilidad (éxito)", o.has("successRate")
                        ? fmtPct(o.optDouble("successRate")) : "—");
            }
            public void err(String m) { }
        });
        col.addView(Ui.tv(this, "Cadena respaldo", 16, Tema.texto, true));
        TextView cadena = Ui.tv(this, cadenaRespaldo(), 13, Tema.texto, false);
        col.addView(cadena);
        LinearLayout filaEnd = Ui.row(this);
        LinearLayout textosEnd = Ui.col(this);
        textosEnd.addView(Ui.tv(this, "Endpoint", 12, Tema.tenue, false));
        textosEnd.addView(Ui.tv(this, "http://127.0.0.1:3001/v1", 14, Omega.CIAN, true));
        textosEnd.addView(Ui.tv(this, "Respaldo: automático del router si falla el principal",
                12, Tema.tenue, false));
        filaEnd.addView(textosEnd, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaEnd.addView(Omega.chipEstado(this, motorActivo() ? "Activo" : MotorService.estado, motorActivo()));
        filaEnd.addView(Ui.btn(this, "Copiar", false, v -> copiar("http://127.0.0.1:3001/v1")));
        col.addView(filaEnd);
        col.addView(Ui.filaBotones(this,
                Ui.btn(this, "Editar cadena", false, v -> dialogoModeloChat(cadena)),
                Ui.btn(this, "Ver en Chat", false, v -> irA("chat"))));
        return Ui.tarjeta(this, col);
    }

    private String cadenaRespaldo() {
        StringBuilder sb = new StringBuilder();
        int n = 0, total = 0;
        for (int i = 0; i < modelosCache.length(); i++) {
            JSONObject m = modelosCache.optJSONObject(i);
            if (m == null || !m.optBoolean("enabled", true)) continue;
            total++;
            if (n < 3) {
                if (sb.length() > 0) sb.append("  →  ");
                sb.append(m.optString("modelId"));
                n++;
            }
        }
        if (total == 0) return motorActivo() ? "Sin modelos activados todavía"
                : "Inicia el motor para ver la cadena real";
        if (total > 3) sb.append("  →  +").append(total - 3).append(" más");
        return sb.toString();
    }

    private void cargarModelos(LinearLayout lista, Runnable pintar) {
        Api.modelos(new Api.ACb() {
            public void ok(JSONArray a) { modelosCache = a; pintar.run(); }
            public void err(String m) { Ui.toast(MainActivity.this, m); }
        });
    }

    // ---------------- CHAT (03) ----------------
    private View vistaChat() {
        LinearLayout c = Ui.col(this);
        LinearLayout filaEstadoChat = Ui.row(this);
        filaEstadoChat.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 4));
        filaEstadoChat.addView(Ui.tv(this, motorActivo() ? "● ACTIVO" : "❚❚ " + MotorService.estado,
                18, motorActivo() ? Tema.exito : Tema.peligro, true));
        TextView motorEspera = Ui.tv(this, motorActivo() ? "Motor respondiendo" : "Motor en espera",
                14, Tema.tenue, false);
        motorEspera.setPadding(Ui.dp(this, 14), 0, 0, 0);
        filaEstadoChat.addView(motorEspera,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView verEstado = Ui.tv(this, "›  Ver estado", 14, Omega.CIAN, true);
        verEstado.setOnClickListener(v -> irA("inicio"));
        filaEstadoChat.addView(verEstado);
        c.addView(filaEstadoChat);
        LinearLayout filaConversacion = Ui.row(this);
        filaConversacion.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), 0);
        filaConversacion.addView(Ui.tv(this, "Conversación", 19, Tema.texto, true));
        TextView chipRouter = Omega.chipEstado(this, "router local", true);
        LinearLayout.LayoutParams lpRouter = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpRouter.setMargins(Ui.dp(this, 10), 0, 0, 0);
        chipRouter.setLayoutParams(lpRouter);
        filaConversacion.addView(chipRouter);
        c.addView(filaConversacion);
        // Modelo elegido + cadena de respaldo
        LinearLayout colModelo = Ui.col(this);
        LinearLayout filaModelo = Ui.row(this);
        filaModelo.addView(Omega.icono(this, "IA", Omega.VIOLETA, 52));
        LinearLayout textosModelo = Ui.col(this);
        textosModelo.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosModelo.addView(Ui.tv(this, "Modelo elegido", 13, Tema.tenue, false));
        textosModelo.addView(Ui.tv(this, modeloChat, 20, Tema.texto, true));
        textosModelo.addView(Ui.tv(this, detalleModeloChat(), 13, Tema.tenue, false));
        filaModelo.addView(textosModelo,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView deteccion = Ui.tv(this, "", 12, Tema.tenue, false);
        filaModelo.addView(Ui.btn(this, "Cambiar ▾", false, v -> dialogoModeloChat(deteccion)));
        colModelo.addView(filaModelo);
        colModelo.addView(Ui.tv(this, "Cadena de respaldo · automática si falla el principal",
                13, Tema.tenue, true));
        colModelo.addView(Ui.tv(this, cadenaRespaldo(), 13, Tema.texto, false));
        c.addView(Ui.tarjeta(this, colModelo));
        // Detección automática
        LinearLayout colDet = Ui.col(this);
        LinearLayout filaDet = Ui.row(this);
        filaDet.addView(Ui.tv(this, "Detección automática", 17, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaDet.addView(Omega.chipEstado(this, modoChatManual.isEmpty() ? "ACTIVA" : "MANUAL: " + modoChatManual,
                modoChatManual.isEmpty()));
        colDet.addView(filaDet);
        colDet.addView(Ui.tv(this, "Detecta Programar, Auditoría o Terminal en tu texto; toca un modo para fijarlo.",
                13, Tema.tenue, false));
        String[] modos = {"Automático", "Programar", "Auditoría", "Terminal"};
        int selModo = modoChatManual.isEmpty() ? 0
                : java.util.Arrays.asList(modos).indexOf(modoChatManual);
        colDet.addView(filaChipsEnvuelta(modos, Math.max(0, selModo), i -> {
            modoChatManual = i == 0 ? "" : modos[i];
            irA("chat");
        }));
        LinearLayout stats = Ui.row(this);
        stats.addView(statMini("Proveedor", ultimoProveedorChat), peso());
        stats.addView(statMini("Latencia", ultimaLatenciaChat >= 0 ? ultimaLatenciaChat + " ms" : "—"), peso());
        stats.addView(statMini("Tokens", ultimosTokensChat), peso());
        stats.addView(statMini("Estado", motorActivo() ? "Óptimo" : MotorService.estado), peso());
        colDet.addView(stats);
        deteccion.setText("Modo: " + (modoChatManual.isEmpty() ? "general (automático)" : modoChatManual)
                + " · modelo " + modeloChat + " · detección OK · " + horaActual());
        deteccion.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2), 0);
        colDet.addView(deteccion);
        c.addView(Ui.tarjeta(this, colDet));
        // Mensajes
        LinearLayout mensajes = Ui.col(this);
        for (String[] m : mensajesChat) mensajes.addView(burbuja(m[0], m[1], m.length > 2 ? m[2] : ""));
        if (mensajesChat.isEmpty()) mensajes.addView(Ui.tarjeta(this,
                Ui.tv(this, motorActivo()
                        ? "Hola, estoy listo. Puedo ayudarte a programar, auditar o ejecutar comandos en la Terminal. ¿En qué trabajamos hoy?"
                        : "Inicia el motor en Inicio para chatear con los modelos reales.", 14, Tema.tenue, false)));
        c.addView(mensajes);
        android.widget.EditText entrada = Ui.input(this, "Escribir mensaje…", false);
        entrada.setSingleLine(false);
        entrada.setMinLines(2);
        entrada.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int cc) { }
            public void onTextChanged(CharSequence s, int a, int b, int cc) {
                deteccion.setText("Modo detectado: " + (modoChatManual.isEmpty()
                        ? detectarModo(s.toString()) : modoChatManual + " (manual)")
                        + " · modelo " + modeloChat + " · " + horaActual());
            }
            public void afterTextChanged(android.text.Editable s) { }
        });
        // Controles Chat (orden de Dujani): Adjuntar|Ajustes|Micrófono y
        // Sugerir código|Enviar|Limpiar; debajo, campo a todo el ancho.
        LinearLayout filaCtl1 = Ui.row(this);
        filaCtl1.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), 0);
        filaCtl1.addView(Ui.btn(this, "📎 Adjuntar", false, v -> pedirArchivo((uri, nombre) -> {
            String texto = leerTexto(uri, 60000);
            entrada.setText(entrada.getText() + "\n[Archivo " + nombre + "]\n" + texto);
        })), peso());
        filaCtl1.addView(Ui.btn(this, "Ajustes", false, v -> irA("ajustes")), peso());
        filaCtl1.addView(Ui.btnProximamente(this, "🎙 Micrófono", false,
                v -> Ui.toast(this, "PRÓXIMAMENTE: dictado por voz sin conectar")), peso());
        c.addView(filaCtl1);
        LinearLayout filaCtl2 = Ui.row(this);
        filaCtl2.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        filaCtl2.addView(Ui.btn(this, "✨ Sugerir código", false, v -> {
            entrada.setText("Crea una función que detecte la latencia de una API y cambie al modelo de respaldo si supera los 800 ms.");
            entrada.setSelection(entrada.getText().length());
        }), peso());
        filaCtl2.addView(Ui.btn(this, "➤ Enviar", true,
                v -> enviarChat(entrada, mensajes, deteccion)), peso());
        filaCtl2.addView(Ui.btn(this, "Limpiar", false,
                v -> { mensajesChat.clear(); irA("chat"); }), peso());
        c.addView(filaCtl2);
        LinearLayout filaEntrada = Ui.row(this);
        filaEntrada.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 8));
        entrada.setMinLines(2);
        filaEntrada.addView(entrada, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        c.addView(filaEntrada);
        return Ui.scroll(this, c);
    }

    private String detalleModeloChat() {
        if ("auto".equals(modeloChat)) return "Router automático · elige según disponibilidad";
        if ("fusion".equals(modeloChat)) return "Fusión de varios modelos del router";
        for (int i = 0; i < modelosCache.length(); i++) {
            JSONObject m = modelosCache.optJSONObject(i);
            if (m != null && modeloChat.equals(m.optString("modelId"))) {
                String d = nombreProveedor(m.optString("platform"));
                if (m.optInt("contextWindow") > 0) d += " · " + fmtNum(m.optInt("contextWindow")) + " ctx";
                return d;
            }
        }
        return "Modelo del catálogo del motor";
    }

    /** Markdown básico a texto con formato: negrita, títulos, listas, separadores, código. */
    static CharSequence renderMarkdown(String texto) {
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        boolean enCodigo = false;
        for (String linea : texto.split("\n", -1)) {
            String l = linea.trim();
            if (l.startsWith("```")) { enCodigo = !enCodigo; continue; }
            if (!enCodigo && (l.equals("---") || l.equals("***") || l.equals("___"))) {
                sb.append("────────────\n");
                continue;
            }
            int nivelTitulo = 0;
            if (!enCodigo) {
                while (nivelTitulo < l.length() && l.charAt(nivelTitulo) == '#') nivelTitulo++;
                if (nivelTitulo > 0 && nivelTitulo < l.length() && l.charAt(nivelTitulo) == ' ')
                    l = l.substring(nivelTitulo + 1);
                else nivelTitulo = 0;
                if (l.startsWith("- ") || l.startsWith("* ")) l = "• " + l.substring(2);
            }
            int inicio = sb.length();
            appendInline(sb, l, enCodigo);
            if (nivelTitulo > 0) {
                sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                        inicio, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new android.text.style.RelativeSizeSpan(nivelTitulo <= 2 ? 1.25f : 1.12f),
                        inicio, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (enCodigo) sb.setSpan(new android.text.style.TypefaceSpan("monospace"),
                    inicio, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.append("\n");
        }
        while (sb.length() > 0 && sb.charAt(sb.length() - 1) == '\n')
            sb.delete(sb.length() - 1, sb.length());
        return sb;
    }

    private static void appendInline(android.text.SpannableStringBuilder sb, String l, boolean codigo) {
        int i = 0;
        while (i < l.length()) {
            if (!codigo && l.startsWith("**", i)) {
                int fin = l.indexOf("**", i + 2);
                if (fin > i) {
                    int ini = sb.length();
                    sb.append(l, i + 2, fin);
                    sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                            ini, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = fin + 2;
                    continue;
                }
            }
            if (!codigo && l.charAt(i) == '`') {
                int fin = l.indexOf('`', i + 1);
                if (fin > i) {
                    int ini = sb.length();
                    sb.append(l, i + 1, fin);
                    sb.setSpan(new android.text.style.TypefaceSpan("monospace"),
                            ini, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = fin + 1;
                    continue;
                }
            }
            sb.append(l.charAt(i));
            i++;
        }
    }

    private View burbuja(String rol, String texto, String hora) {
        LinearLayout col = Ui.col(this);
        LinearLayout fila = Ui.row(this);
        fila.addView(Omega.icono(this, rol.equals("user") ? "Tú" : "F",
                rol.equals("user") ? Omega.VIOLETA : Omega.CIAN, 36));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 10), 0, 0, 0);
        textos.addView(Ui.tv(this, rol.equals("user") ? "Tú" : "FreeLLMAPI", 13, Tema.acento, true));
        if (!rol.equals("user")) textos.addView(Ui.tv(this, modeloChat, 12, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (!hora.isEmpty()) fila.addView(Ui.tv(this, hora, 12, Tema.tenue, false));
        col.addView(fila);
        TextView t = Ui.tv(this, "", 15, Tema.texto, false);
        t.setText(renderMarkdown(texto));
        t.setTextIsSelectable(true);
        col.addView(t);
        if (!rol.equals("user")) {
            col.addView(Ui.filaBotones(this,
                    Ui.btn(this, "Copiar", false, v -> copiar(texto)),
                    Ui.btn(this, "👍", false, v -> {
                        Prefs.putInt("chatFeedbackPos", Prefs.getInt("chatFeedbackPos", 0) + 1);
                        Ui.toast(this, "Guardado en este teléfono");
                    }),
                    Ui.btn(this, "👎", false, v -> {
                        Prefs.putInt("chatFeedbackNeg", Prefs.getInt("chatFeedbackNeg", 0) + 1);
                        Ui.toast(this, "Guardado en este teléfono");
                    })));
        }
        return Ui.tarjeta(this, col);
    }

    private String detectarModo(String s) {
        String t = s.toLowerCase(Locale.US);
        if (t.contains("audita") || t.contains("vulnerabilidad") || t.contains("pentest") || t.contains(".apk") || t.contains(".ipa") || t.contains(".exe"))
            return "Auditoría";
        if (t.contains("terminal") || t.contains("depuración usb") || t.contains("depuracion usb") || t.contains("adb") || t.startsWith("nmap") || t.startsWith("curl "))
            return "Terminal";
        if (t.contains("```") || t.contains("public class") || t.contains("fun ") || t.contains("def ")
                || t.contains("function") || t.contains("corrige el error") || t.contains("lee este código")
                || t.contains("crea una función") || t.contains("programa") || t.contains("stack trace")
                || t.contains("exception") || t.contains(".kt") || t.contains(".java") || t.contains(".py"))
            return "Programar";
        return "general";
    }

    private void dialogoModeloChat(TextView deteccion) {
        List<String> nombres = new ArrayList<>();
        nombres.add("auto (el router elige)");
        nombres.add("fusion (varios modelos)");
        for (int i = 0; i < modelosCache.length() && nombres.size() < 40; i++) {
            JSONObject m = modelosCache.optJSONObject(i);
            if (m != null && m.optBoolean("enabled", true)) nombres.add(m.optString("modelId"));
        }
        new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Modelo")
                .setItems(nombres.toArray(new String[0]), (d, w) -> {
                    modeloChat = w == 0 ? "auto" : w == 1 ? "fusion" : nombres.get(w);
                    if (deteccion != null) deteccion.setText("Modelo " + modeloChat);
                    irA(seccionActual);
                }).show();
    }

    private void enviarChat(android.widget.EditText entrada, LinearLayout mensajes, TextView deteccion) {
        String texto = entrada.getText().toString().trim();
        if (texto.isEmpty()) return;
        if (!motorActivo()) { Ui.toast(this, "Inicia el motor en Inicio"); return; }
        String modo = modoChatManual.isEmpty() ? detectarModo(texto) : modoChatManual;
        mensajesChat.add(new String[]{"user", texto, horaActual()});
        mensajes.addView(burbuja("user", texto, horaActual()));
        entrada.setText("");
        TextView pensando = Ui.tv(this, "Pensando… (" + modo + ")", 13, Tema.tenue, false);
        mensajes.addView(Ui.tarjeta(this, pensando));
        JSONArray arr = new JSONArray();
        try {
            if (modo.equals("Programar")) arr.put(new JSONObject().put("role", "system")
                    .put("content", "Eres un asistente de programación. Responde en español, con código correcto y explicación breve."));
            else if (modo.equals("Auditoría")) arr.put(new JSONObject().put("role", "system")
                    .put("content", "Eres un asistente de auditoría de seguridad defensiva. Solo objetivos propios o autorizados. Responde en español con evidencia, severidad y corrección."));
            else if (modo.equals("Terminal")) arr.put(new JSONObject().put("role", "system")
                    .put("content", "Eres un asistente de terminal. Propón comandos seguros y explica cada uno en español; no afirmes haberlos ejecutado."));
            for (String[] m : mensajesChat) arr.put(new JSONObject().put("role", m[0]).put("content", m[1]));
        } catch (Exception ignored) { }
        final long inicio = System.currentTimeMillis();
        Api.chat(arr, modeloChat, new Api.JCb() {
            public void ok(JSONObject o) {
                ultimaLatenciaChat = System.currentTimeMillis() - inicio;
                String resp = "";
                try {
                    resp = o.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content");
                    JSONObject via = o.optJSONObject("_routed_via");
                    if (via != null) {
                        ultimoProveedorChat = nombreProveedor(via.optString("platform"));
                        resp = resp + "\n\n— " + via.optString("platform") + " · " + o.optString("model");
                    } else if (!o.optString("model").isEmpty()) {
                        ultimoProveedorChat = o.optString("model");
                    }
                    JSONObject uso = o.optJSONObject("usage");
                    if (uso != null) ultimosTokensChat = fmtNum(uso.optLong("total_tokens",
                            uso.optLong("prompt_tokens") + uso.optLong("completion_tokens")));
                } catch (Exception e) { resp = o.toString(); }
                mensajesChat.add(new String[]{"assistant", resp, horaActual()});
                pensando.setText(resp);
                deteccion.setText("Proveedor " + ultimoProveedorChat + " · " + ultimaLatenciaChat
                        + " ms · tokens " + ultimosTokensChat + " · " + horaActual());
            }
            public void err(String m) {
                ultimaLatenciaChat = System.currentTimeMillis() - inicio;
                pensando.setText("Error real del motor: " + m);
            }
        });
    }

    private String leerTexto(Uri uri, int max) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return "";
            byte[] buf = new byte[max];
            int n = in.read(buf);
            return n > 0 ? new String(buf, 0, n, "UTF-8") : "";
        } catch (Exception e) { return "[no se pudo leer: " + e.getMessage() + "]"; }
    }

    // ---------------- CLAVES (04) + IA LOCAL (15) ----------------
    private View vistaClaves() {
        LinearLayout c = Ui.col(this);

        // Resumen bóveda con cifras reales
        LinearLayout colResumen = Ui.col(this);
        LinearLayout filaResumen = Ui.row(this);
        filaResumen.addView(Omega.icono(this, "🔒", Omega.CIAN, 56));
        TextView tClaves = statMini("CLAVES", "—");
        TextView tActivas = statMini("ACTIVAS", "—");
        TextView tLocal = statMini("LOCAL", String.valueOf(modelosLocales().length()));
        filaResumen.addView(tClaves, peso());
        filaResumen.addView(tActivas, peso());
        filaResumen.addView(tLocal, peso());
        colResumen.addView(filaResumen);
        LinearLayout filaBoveda = Ui.row(this);
        LinearLayout textosBoveda = Ui.col(this);
        textosBoveda.addView(Ui.tv(this, "Bóveda digital segura", 22, Tema.texto, true));
        textosBoveda.addView(Ui.tv(this,
                "Tus claves se guardan solo en este dispositivo.",
                12, Tema.tenue, false));
        filaBoveda.addView(textosBoveda,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaBoveda.addView(Omega.chipEstado(this, motorActivo() ? "Protegido" : MotorService.estado, motorActivo()));
        colResumen.addView(filaBoveda);
        c.addView(Ui.tarjeta(this, colResumen));
        final boolean[] verTodas = {false};
        LinearLayout filaTitulo = Ui.row(this);
        filaTitulo.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 4));
        filaTitulo.addView(Ui.tv(this, "Tus proveedores", 17, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout lista = Ui.col(this);
        final Runnable[] pintarRef = new Runnable[1];
        TextView verTodasTv = Ui.tv(this, "Ver todas ›", 14, Omega.CIAN, true);
        verTodasTv.setOnClickListener(v -> { verTodas[0] = !verTodas[0]; pintarRef[0].run(); });
        filaTitulo.addView(verTodasTv);
        c.addView(filaTitulo);
        c.addView(lista);
        Runnable pintar = () -> {
            lista.removeAllViews();
            int activas = 0;
            for (int i = 0; i < clavesCache.length(); i++) {
                JSONObject k = clavesCache.optJSONObject(i);
                if (k != null && k.optBoolean("enabled", true)) activas++;
            }
            setStat(tClaves, "CLAVES", motorActivo() || clavesCache.length() > 0
                    ? String.valueOf(clavesCache.length()) : "—");
            setStat(tActivas, "ACTIVAS", motorActivo() || clavesCache.length() > 0
                    ? String.valueOf(activas) : "—");
            setStat(tLocal, "LOCAL", String.valueOf(modelosLocales().length()));
            verTodasTv.setText(verTodas[0] ? "Ver menos ‹" : "Ver todas ›");
            int limite = verTodas[0] ? clavesCache.length() : Math.min(5, clavesCache.length());
            for (int i = 0; i < limite; i++) {
                JSONObject k = clavesCache.optJSONObject(i);
                if (k == null) continue;
                lista.addView(tarjetaClave(k, lista, pintarRef));
            }
            if (clavesCache.length() == 0) lista.addView(Ui.tarjeta(this,
                    Ui.tv(this, motorActivo() ? "Sin claves todavía" : "Inicia el motor para ver las claves",
                            14, Tema.tenue, false)));
            else if (!verTodas[0] && clavesCache.length() > 5) lista.addView(Ui.tarjeta(this,
                    Ui.tv(this, "Y " + (clavesCache.length() - 5) + " más · toca «Ver todas»",
                            13, Tema.tenue, false)));
        };
        pintarRef[0] = pintar;
        pintar.run();
        if (motorActivo()) recargarClaves(lista, pintar);
        // Añadir clave
        LinearLayout alta = Ui.col(this);
        LinearLayout filaAlta = Ui.row(this);
        filaAlta.addView(Ui.tv(this, "Añadir clave", 19, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaAlta.addView(Omega.chipEstado(this, "✦ Auto-detecta",
                Prefs.getBool("deteccionAuto", true)));
        alta.addView(filaAlta);
        alta.addView(Ui.tv(this, "Campo clave", 13, Tema.tenue, false));
        android.widget.EditText entradaClave = Ui.input(this, "Pega tu clave aquí...", true);
        TextView detectado = Ui.tv(this, "Proveedor: sin detectar", 13, Tema.tenue, false);
        final String[] proveedorSel = {""};
        entradaClave.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int cc) { }
            public void onTextChanged(CharSequence s, int a, int b, int cc) {
                if (!Prefs.getBool("deteccionAuto", true)) return;
                String d = Api.detectarProveedor(s.toString().trim());
                proveedorSel[0] = d;
                detectado.setText(d.isEmpty()
                        ? "Proveedor: ambiguo o desconocido, elige manualmente"
                        : "✓ Proveedor detectado: " + nombreProveedor(d) + " · automático");
            }
            public void afterTextChanged(android.text.Editable s) { }
        });
        alta.addView(entradaClave);
        LinearLayout filaDet = Ui.row(this);
        LinearLayout textosDet = Ui.col(this);
        textosDet.addView(Ui.tv(this, "Detección automática proveedor", 15, Tema.texto, true));
        textosDet.addView(Ui.tv(this, "Detectamos el proveedor por el formato de la clave",
                12, Tema.tenue, false));
        filaDet.addView(textosDet, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        boolean detAuto = Prefs.getBool("deteccionAuto", true);
        filaDet.addView(Ui.btn(this, detAuto ? "● ACTIVA" : "○ INACTIVA", detAuto, v -> {
            Prefs.putBool("deteccionAuto", !Prefs.getBool("deteccionAuto", true));
            irA("claves");
        }));
        alta.addView(filaDet);
        alta.addView(detectado);
        alta.addView(Ui.filaBotones(this,
                Ui.btn(this, "Seleccionar proveedor ▾", false, v -> {
                    new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Proveedor")
                            .setItems(Api.PROVEEDOR_NOMBRES, (d, w) -> {
                                proveedorSel[0] = Api.PROVEEDORES[w];
                                detectado.setText("Proveedor elegido: " + Api.PROVEEDOR_NOMBRES[w]);
                            }).show();
                }),
                Ui.btn(this, "＋ Añadir clave", true, v -> {
                    String clave = entradaClave.getText().toString().trim();
                    if (clave.isEmpty() || proveedorSel[0].isEmpty()) {
                        Ui.toast(this, "Pega la clave y elige proveedor si es ambiguo");
                        return;
                    }
                    if (!motorActivo()) { Ui.toast(this, "Inicia el motor primero"); return; }
                    Api.anadirClave(proveedorSel[0], clave, "", new Api.JCb() {
                        public void ok(JSONObject o) {
                            entradaClave.setText("");
                            Ui.toast(MainActivity.this, "Clave guardada cifrada en el motor local");
                            recargarClaves(lista, pintarRef[0]);
                        }
                        public void err(String m) { Ui.toast(MainActivity.this, "No se guardó: " + m); }
                    });
                })));
        alta.addView(Ui.filaBotones(this,
                Ui.btn(this, "Añadir IA local", false, v -> irA("ia-local")),
                Ui.btn(this, "Catálogo Hugging Face ↗", false, v -> abrirUrl(
                        "https://huggingface.co/models?library=gguf"))));
        alta.addView(Ui.tv(this, "Modelos locales y de Hugging Face sin clave", 12, Tema.tenue, false));
        c.addView(Ui.tarjeta(this, alta));
        c.addView(tarjetaDescargaSync());
        c.addView(vistaIaLocal());
        return Ui.scroll(this, c);
    }

    private View tarjetaClave(JSONObject k, LinearLayout lista, Runnable[] pintarRef) {
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.addView(Omega.icono(this, inicial(k.optString("platform")), Omega.CIAN, 52));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 12), 0, 0, 0);
        col.addView(Ui.tv(this, nombreProveedor(k.optString("platform")), 16, Tema.texto, true));
        col.addView(Ui.tv(this, k.optBoolean("keyless") ? "Sin clave · proveedor gratuito"
                : "🔑 " + k.optString("maskedKey", "••••"), 13, Tema.tenue, false));
        String estado = k.optString("status", "");
        boolean validada = estado.toLowerCase(Locale.US).contains("valid")
                || estado.toLowerCase(Locale.US).contains("ok")
                || estado.toLowerCase(Locale.US).contains("active")
                || estado.toLowerCase(Locale.US).contains("activ");
        LinearLayout filaEstado = Ui.row(this);
        filaEstado.addView(Omega.chipEstado(this,
                estado.isEmpty() ? "Por validar" : (validada ? "✓ Validada" : estado), validada));
        if (!k.optString("label").isEmpty())
            filaEstado.addView(Ui.tv(this, "  " + k.optString("label"), 12, Tema.tenue, false));
        col.addView(filaEstado);
        if (!k.optBoolean("keyless")) {
            final int id = k.optInt("id");
            col.addView(Ui.filaBotones(this,
                    Ui.btn(this, "↻ Probar", false, v -> Api.probarClave(id, new Api.Cb() {
                        public void ok(String cuerpo, int s) {
                            Ui.toast(MainActivity.this, "Prueba: HTTP " + s);
                            recargarClaves(lista, pintarRef[0]);
                        }
                        public void err(String e) { Ui.toast(MainActivity.this, e); }
                    })),
                    Ui.btn(this, "🗑 Eliminar", false, v -> Api.borrarClave(id, new Api.Cb() {
                        public void ok(String cuerpo, int s) { recargarClaves(lista, pintarRef[0]); }
                        public void err(String e) { Ui.toast(MainActivity.this, e); }
                    }))));
        }
        fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return Ui.tarjeta(this, fila);
    }

    private View tarjetaDescargaSync() {
        LinearLayout col = Ui.col(this);
        LinearLayout fila = Ui.row(this);
        fila.addView(Omega.icono(this, "⬇", Omega.CIAN, 48));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 10), 0, 0, 0);
        textos.addView(Ui.tv(this, "Descargar y sincronizar", 16, Tema.texto, true));
        textos.addView(Ui.tv(this, "Modelos locales · Hugging Face", 13, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(Ui.tv(this, descargandoLocal ? pctDescargaLocal + " %"
                : modelosLocales().length() + " instalado(s)", 18, Tema.texto, true));
        col.addView(fila);
        col.addView(barraProgreso(descargandoLocal ? pctDescargaLocal
                : (modelosLocales().length() > 0 ? 100 : 0)));
        col.addView(Ui.tv(this, descargandoLocal ? detalleDescargaLocal
                : "Progreso sincronizado de 0 a 100 al descargar un modelo local",
                12, Tema.tenue, false));
        col.addView(Ui.filaBotones(this,
                Ui.btn(this, "⬇ Descargar", true, v -> irA("ia-local")),
                Ui.btn(this, "✕ Cancelar", false, v -> {
                    cancelarDescarga = true;
                    Ui.toast(this, descargandoLocal ? "Cancelando descarga…" : "Sin descarga en curso");
                }),
                Ui.btn(this, "🗑 Eliminar", false, v -> irA("ia-local"))));
        return Ui.tarjeta(this, col);
    }

    private void recargarClaves(LinearLayout lista, Runnable pintar) {
        Api.claves(new Api.ACb() {
            public void ok(JSONArray a) { clavesCache = a; pintar.run(); }
            public void err(String m) { Ui.toast(MainActivity.this, m); }
        });
    }

    private static final String[][] CATALOGO_LOCAL = {
            {"SmolLM2 360M Instruct Q4_K_M", "https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct-GGUF/resolve/main/smollm2-360m-instruct-q4_k_m.gguf", "~270 MB", "Chat ligero"},
            {"Qwen2.5 0.5B Instruct Q4_K_M", "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf", "~490 MB", "Chat y código ligero"},
            {"Qwen3 0.6B Q4_K_M", "https://huggingface.co/Qwen/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf", "~520 MB", "Razonamiento ligero"},
            {"Llama 3.2 1B Instruct Q4_K_M", "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf", "~810 MB", "Chat general"}};

    // Pantalla propia IA local (15)
    private View vistaIaLocalPantalla() {
        LinearLayout c = Ui.col(this);
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "—";
        c.addView(cabeceraGrande("⬇", Omega.VIOLETA, "AÑADIR IA LOCAL",
                "🤗 Catálogo Hugging Face · Modelos GGUF para ARM64 · sin nube",
                Omega.chipEstado(this, abi.toUpperCase(Locale.US) + " COMPATIBLE", true)));
        c.addView(Ui.tarjeta(this, contenidoIaLocal(true)));
        return Ui.scroll(this, c);
    }

    private View vistaIaLocal() {
        return Ui.tarjeta(this, contenidoIaLocal(false));
    }

    private View contenidoIaLocal(boolean pantallaPropia) {
        LinearLayout col = Ui.col(this);
        col.addView(Ui.tv(this, pantallaPropia ? "Modelos GGUF" : "Añadir agente local / IA local",
                16, Tema.texto, true));
        col.addView(Omega.proximamente(this));
        col.addView(Ui.tv(this, "Descargar, cancelar, eliminar y registrar sí funcionan. La inferencia GGUF aún no: falta runtime llama.cpp ARM64 dentro de la APK.",
                12, Tema.tenue, false));
        col.addView(Ui.tv(this, "Catálogo Hugging Face GGUF para ARM64. Descarga con progreso 0–100 sincronizado; al terminar queda instalado y registrado.",
                12, Tema.tenue, false));
        final String[] familiaSel = {"Todos"};
        final String[] ordenSel = {"Recomendados"};
        android.widget.EditText buscar = null;
        LinearLayout lista = Ui.col(this);
        final Runnable[] pintarRef = new Runnable[1];
        if (pantallaPropia) {
            buscar = Ui.input(this, "Buscar modelo GGUF…", false);
            col.addView(buscar);
            String[] familias = {"Todos", "Qwen", "Llama", "SmolLM"};
            col.addView(filaChips(familias, 0, i -> { familiaSel[0] = familias[i]; pintarRef[0].run(); }));
            LinearLayout filaDisp = Ui.row(this);
            String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "—";
            filaDisp.addView(Ui.tv(this, "Dispositivo: " + abi + " · " + ramTotalTexto()
                    + " RAM · " + espacioLibreTexto() + " libres", 13, Omega.CIAN, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            filaDisp.addView(Ui.btn(this, "Ordenar: " + ordenSel[0] + " ▾", false, v -> {
                String[] ops = {"Recomendados", "Tamaño menor", "Tamaño mayor"};
                new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Ordenar catálogo local")
                        .setItems(ops, (d, w) -> { ordenSel[0] = ops[w]; pintarRef[0].run(); }).show();
            }));
            col.addView(filaDisp);
            final android.widget.EditText buscarFinal = buscar;
            buscar.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int cc) { }
                public void onTextChanged(CharSequence s, int a, int b, int cc) { pintarRef[0].run(); }
                public void afterTextChanged(android.text.Editable s) { }
            });
            col.addView(lista);
            Runnable pintar = () -> {
                lista.removeAllViews();
                String q = buscarFinal.getText().toString().toLowerCase(Locale.US);
                List<String[]> modelos = new ArrayList<>();
                for (String[] m : CATALOGO_LOCAL) {
                    if (!"Todos".equals(familiaSel[0])
                            && !m[0].toLowerCase(Locale.US).contains(familiaSel[0].toLowerCase(Locale.US))) continue;
                    if (!q.isEmpty() && !m[0].toLowerCase(Locale.US).contains(q)) continue;
                    modelos.add(m);
                }
                if (!"Recomendados".equals(ordenSel[0])) {
                    Collections.sort(modelos, (a, b) -> "Tamaño menor".equals(ordenSel[0])
                            ? Integer.compare(mbDe(a[2]), mbDe(b[2]))
                            : Integer.compare(mbDe(b[2]), mbDe(a[2])));
                }
                for (String[] m : modelos) lista.addView(Ui.tarjeta(this, filaModeloLocal(m)));
                if (modelos.isEmpty()) lista.addView(Ui.tarjeta(this,
                        Ui.tv(this, "Sin modelos GGUF para ese filtro", 14, Tema.tenue, false)));
            };
            pintarRef[0] = pintar;
            pintar.run();
        } else {
            for (String[] m : CATALOGO_LOCAL) col.addView(filaModeloLocal(m));
        }
        return col;
    }

    private int mbDe(String texto) {
        String digitos = texto.replaceAll("[^0-9]", "");
        try { return Integer.parseInt(digitos); } catch (Exception e) { return 0; }
    }

    private View filaModeloLocal(String[] m) {
        JSONArray instalados = modelosLocales();
        JSONObject instaladoObj = null;
        for (int i = 0; i < instalados.length(); i++) {
            JSONObject o = instalados.optJSONObject(i);
            if (o != null && m[0].equals(o.optString("nombre"))) instaladoObj = o;
        }
        boolean instalado = instaladoObj != null;
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.addView(Omega.icono(this, inicial(m[0]), Omega.VIOLETA, 52));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 12), 0, 0, 0);
        LinearLayout filaNombre = Ui.row(this);
        filaNombre.addView(Ui.tv(this, m[0], 15, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (instalado) filaNombre.addView(Omega.chipEstado(this, "✓ Instalado", true));
        col.addView(filaNombre);
        col.addView(Ui.tv(this, "🤗 " + repoDeUrl(m[1]), 12, Tema.tenue, false));
        String detalle = m[2] + " · GGUF Q4_K_M · ARM64 · " + m[3];
        if (instalado) detalle += " · " + (instaladoObj.optLong("bytes") / 1048576)
                + " MB en disco · registrado";
        col.addView(Ui.tv(this, detalle, 12, Tema.tenue, false));
        ProgressBar barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        barra.setVisibility(View.GONE);
        TextView progreso = Ui.tv(this, "", 12, Tema.tenue, false);
        col.addView(barra);
        col.addView(progreso);
        if (instalado) {
            col.addView(Ui.filaBotones(this,
                    Ui.btnProximamente(this, "Usar modelo local", true,
                            v -> Ui.toast(this, "PRÓXIMAMENTE: falta runtime llama.cpp ARM64 dentro de la APK")),
                    Ui.btn(this, "🗑 Eliminar", false, v -> eliminarLocal(m[0]))));
        } else {
            boolean descargandoEste = descargandoLocal
                    && detalleDescargaLocal.contains(m[0]);
            if (descargandoEste) {
                barra.setVisibility(View.VISIBLE);
                barra.setProgress(pctDescargaLocal);
                progreso.setText(detalleDescargaLocal);
            }
            col.addView(Ui.filaBotones(this,
                    Ui.btn(this, "⬇ Descargar", true, v -> descargarLocal(m, barra, progreso)),
                    Ui.btn(this, descargandoEste ? "✕ Cancelar" : "✕ Cancelar (sin descarga)",
                            false, v -> {
                                if (descargandoLocal) cancelarDescarga = true;
                                else Ui.toast(this, "No hay descarga en curso de " + m[0]);
                            })));
        }
        fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return fila;
    }

    private String repoDeUrl(String url) {
        String s = url.replace("https://huggingface.co/", "");
        int i = s.indexOf("/resolve/");
        return i > 0 ? s.substring(0, i) : s;
    }

    private void descargarLocal(String[] m, ProgressBar barra, TextView progreso) {
        if (descargandoLocal) { Ui.toast(this, "Ya hay una descarga en curso"); return; }
        long libre = getFilesDir().getUsableSpace();
        long necesita = (long) mbDe(m[2]) * 1048576L;
        if (necesita > 0 && libre < necesita) {
            Ui.toast(this, "Espacio insuficiente: quedan " + (libre / 1048576)
                    + " MB y el modelo ocupa ~" + mbDe(m[2]) + " MB");
            return;
        }
        descargandoLocal = true;
        cancelarDescarga = false;
        pctDescargaLocal = 0;
        detalleDescargaLocal = "Descargando " + m[0] + "… 0 %";
        barra.setVisibility(View.VISIBLE);
        barra.setProgress(0);
        new Thread(() -> {
            File dir = new File(getFilesDir(), "modelos-locales");
            dir.mkdirs();
            String archivo = m[1].substring(m[1].lastIndexOf('/') + 1);
            File destino = new File(dir, archivo);
            File parcial = new File(dir, archivo + ".part");
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(m[1]).openConnection();
                con.setConnectTimeout(20000);
                con.setReadTimeout(60000);
                long total = con.getContentLengthLong();
                long leidos = 0;
                final long t0 = System.currentTimeMillis();
                try (InputStream in = con.getInputStream(); FileOutputStream out = new FileOutputStream(parcial)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        if (cancelarDescarga) throw new Exception("cancelada");
                        out.write(buf, 0, n);
                        leidos += n;
                        final long l = leidos;
                        handler.post(() -> {
                            int pct = total > 0 ? (int) (l * 100 / total) : 0;
                            pctDescargaLocal = pct;
                            detalleDescargaLocal = "Descargando " + m[0] + "… " + pct + " % · "
                                    + (l / 1048576) + " / " + (total > 0 ? total / 1048576 : 0) + " MB";
                            barra.setProgress(pct);
                            long seg = Math.max(1, (System.currentTimeMillis() - t0) / 1000);
                            progreso.setText(pct + " % · " + (l / 1048576) + " / "
                                    + (total > 0 ? total / 1048576 : 0) + " MB · "
                                    + String.format(Locale.US, "%.1f", l / 1048576.0 / seg)
                                    + " MB/s");
                        });
                    }
                }
                if (total > 0 && leidos != total) throw new Exception("descarga incompleta");
                if (!parcial.renameTo(destino)) throw new Exception("no se pudo instalar el archivo");
                JSONArray arr = modelosLocales();
                JSONObject o = new JSONObject();
                o.put("nombre", m[0]);
                o.put("archivo", destino.getAbsolutePath());
                o.put("bytes", destino.length());
                arr.put(o);
                Prefs.putArr("modelosLocales", arr);
                handler.post(() -> {
                    pctDescargaLocal = 100;
                    detalleDescargaLocal = "Instalado y registrado · 100 %";
                    barra.setProgress(100);
                    progreso.setText("Instalado y registrado · 100 % · " + (destino.length() / 1048576) + " MB");
                    descargandoLocal = false;
                    if (seccionActual.equals("claves") || seccionActual.equals("ia-local")) irA(seccionActual);
                });
            } catch (Exception e) {
                parcial.delete();
                handler.post(() -> {
                    detalleDescargaLocal = "Descarga cancelada o fallida: " + e.getMessage();
                    progreso.setText("Descarga cancelada o fallida: " + e.getMessage() + " · parcial borrado");
                    barra.setProgress(0);
                    pctDescargaLocal = 0;
                    descargandoLocal = false;
                });
            }
        }).start();
    }

    private void eliminarLocal(String nombre) {
        JSONArray arr = modelosLocales();
        JSONArray nuevo = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (nombre.equals(o.optString("nombre"))) new File(o.optString("archivo")).delete();
            else nuevo.put(o);
        }
        Prefs.putArr("modelosLocales", nuevo);
        Ui.toast(this, "Modelo local eliminado");
        irA(seccionActual);
    }

    // ---------------- MÁS ----------------
    private View vistaMas() {
        // Referencia 005: título Más + módulos, Multimedia ancha, pares
        // Agentes/Analítica, Registros/Auditoría, Terminal/Ajustes, Temas ancha.
        LinearLayout c = Ui.col(this);
        LinearLayout cab = Ui.row(this);
        cab.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 2));
        cab.addView(Omega.textoDegradado(this, "Más", 30));
        cab.addView(Omega.chipEstado(this, "8 módulos", true));
        c.addView(cab);
        c.addView(Ui.subtitulo(this, "Herramientas y utilidades avanzadas de tu instancia"));
        c.addView(tarjetaMasAncha("multimedia", "🎬", "Multimedia",
                "Generación de imágenes, vídeo y audio · Imagen · Vídeo · Audio"));
        c.addView(filaMas(
                new String[]{"agentes", "🤖", "Agentes", "Autónomos y flujos multi-paso"},
                new String[]{"analitica", "📊", "Analítica", "Uso, latencia y costos en tiempo real"}));
        c.addView(filaMas(
                new String[]{"registros", "📄", "Registros", "Logs de solicitudes y errores"},
                new String[]{"auditoria", "🛡", "Auditoría / Pentesting", "Escaneos y pruebas de seguridad"}));
        c.addView(filaMas(
                new String[]{"terminal", ">_", "Terminal", "Consola remota y comandos"},
                new String[]{"ajustes", "⚙", "Ajustes", "Configuración de la app"}));
        c.addView(tarjetaMasAncha("temas", "🎨", "Temas",
                "Personaliza el modo futurista · " + Tema.nombreTema));
        // Resto de apartados reales, sin perder funciones, en rejilla de 3.
        c.addView(Omega.seccion(this, "Más apartados", null, null));
        String[][] items = {
                {"acceso-sistema", "🛡", "Acceso del sistema", "Root, Shizuku e identidad UID"},
                {"hibrido", "∞", "Servidor híbrido", "FreeLLMAPI, online y Android"},
                {"acceso-rapido", "⚡", "Acceso rápido", "Hasta 8 accesos de Inicio"},
                {"ia-local", "⬇", "IA local", "Modelos GGUF de Hugging Face"}};
        LinearLayout filaActual = null;
        for (int i = 0; i < items.length; i++) {
            if (i % 3 == 0) {
                filaActual = Ui.row(this);
                filaActual.setGravity(android.view.Gravity.TOP);
                filaActual.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
                c.addView(filaActual);
            }
            String[] it = items[i];
            LinearLayout col = Ui.col(this);
            col.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            col.addView(Omega.icono(this, it[1], i % 2 == 0 ? Omega.CIAN : Omega.VIOLETA, 50));
            TextView nombre = Ui.tv(this, it[2], 14, Tema.texto, true);
            nombre.setGravity(android.view.Gravity.CENTER);
            col.addView(nombre);
            TextView desc = Ui.tv(this, it[3], 11, Tema.tenue, false);
            desc.setGravity(android.view.Gravity.CENTER);
            col.addView(desc);
            View tarjeta = Ui.tarjeta(this, col);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
            tarjeta.setLayoutParams(lp);
            tarjeta.setOnClickListener(v -> irA(it[0]));
            filaActual.addView(tarjeta);
        }
        LinearLayout pie = Ui.row(this);
        pie.addView(Omega.icono(this, "AI", Omega.CIAN, 44));
        LinearLayout pieTextos = Ui.col(this);
        pieTextos.setPadding(Ui.dp(this, 10), 0, 0, 0);
        pieTextos.addView(Ui.tv(this, "Servidor local", 14, Tema.texto, true));
        pieTextos.addView(Ui.tv(this, "127.0.0.1:3001 · " + MotorService.estado, 12, Tema.tenue, false));
        pie.addView(pieTextos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        pie.addView(Omega.chipEstado(this, MotorService.estado, motorActivo()));
        c.addView(Ui.tarjeta(this, pie));
        return Ui.scroll(this, c);
    }

    private View tarjetaMasAncha(String destino, String glifo, String nombre, String desc) {
        LinearLayout fila = Ui.row(this);
        fila.addView(Omega.icono(this, glifo, Omega.CIAN, 54));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textos.addView(Ui.tv(this, nombre, 18, Tema.texto, true));
        textos.addView(Ui.tv(this, desc, 12, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(Ui.tv(this, "›", 22, Omega.CIAN, true));
        View t = Ui.tarjeta(this, fila);
        t.setOnClickListener(v -> irA(destino));
        return t;
    }

    private View filaMas(String[] a, String[] b) {
        LinearLayout fila = Ui.row(this);
        fila.setGravity(android.view.Gravity.TOP);
        fila.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        for (String[] it : new String[][]{a, b}) {
            LinearLayout col = Ui.col(this);
            col.addView(Omega.icono(this, it[1], Omega.VIOLETA, 46));
            col.addView(Ui.tv(this, it[2], 16, Tema.texto, true));
            col.addView(Ui.tv(this, it[3], 12, Tema.tenue, false));
            View t = Ui.tarjeta(this, col);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            t.setLayoutParams(lp);
            t.setOnClickListener(v -> irA(it[0]));
            fila.addView(t);
        }
        return fila;
    }

    // ---------------- MULTIMEDIA (06) ----------------
    private View vistaMultimedia() {
        LinearLayout c = Ui.col(this);
        LinearLayout rejillaHerramientas = Ui.col(this);
        String[][] herramientas = {
                {"Imagen", "🖼", "Genera imágenes desde texto"},
                {"Vídeo", "🎥", "Crea clips a partir de prompts"},
                {"Texto a voz", "🔊", "Convierte texto a audio natural"},
                {"Transcripción", "🎙", "Audio a texto con Whisper"},
                {"Embeddings", "🧬", "Vectores para búsqueda semántica"},
                {"Búsqueda web", "🌐", "Resultados en tiempo real"}};
        LinearLayout filaActual = null;
        for (int i = 0; i < herramientas.length; i++) {
            if (i % 3 == 0) {
                filaActual = Ui.row(this);
                filaActual.setGravity(Gravity.TOP);
                filaActual.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
                rejillaHerramientas.addView(filaActual);
            }
            String[] h = herramientas[i];
            boolean pendiente = h[0].equals("Vídeo") || h[0].equals("Transcripción");
            boolean seleccionada = h[0].equals(herramientaMulti);
            LinearLayout col = Ui.col(this);
            col.addView(Omega.icono(this, h[1], i % 2 == 0 ? Omega.CIAN : Omega.MAGENTA, 52));
            col.addView(Ui.tv(this, h[0], 17, Tema.texto, true));
            if (pendiente) col.addView(Omega.proximamente(this));
            col.addView(Ui.tv(this, h[2], 13, Tema.tenue, false));
            col.addView(Omega.chipEstado(this, pendiente ? "Sin proveedor conectado"
                    : motorActivo() ? "Listo" : "Motor detenido", !pendiente && motorActivo()));
            if (seleccionada) col.addView(Ui.tv(this, "● Seleccionada", 12, Omega.CIAN, true));
            View tarjeta = Ui.tarjeta(this, col);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
            tarjeta.setLayoutParams(lp);
            tarjeta.setOnClickListener(v -> { herramientaMulti = h[0]; irA("multimedia"); });
            filaActual.addView(tarjeta);
        }
        // Panel de la herramienta seleccionada
        TextView salida = Ui.tv(this, motorActivo()
                ? "La respuesta real del motor aparecerá aquí."
                : "Inicia el motor en Inicio; si ningún proveedor conectado lo admite, verás el error real.",
                13, Tema.texto, false);
        salida.setTextIsSelectable(true);
        final android.widget.ImageView[] imgPreviaRef = {null};
        final byte[][][] imgBytesRef = {{null}};
        LinearLayout panel = Ui.col(this);
        LinearLayout filaPanel = Ui.row(this);
        filaPanel.addView(Ui.tv(this, "Modelo elegido", 17, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaPanel.addView(Omega.chipEstado(this, "MULTIMEDIA", true));
        panel.addView(filaPanel);
        LinearLayout filaModelo = Ui.row(this);
        filaModelo.addView(Omega.icono(this, "🖼", Omega.VIOLETA, 44));
        LinearLayout textosModelo = Ui.col(this);
        textosModelo.setPadding(Ui.dp(this, 10), 0, 0, 0);
        textosModelo.addView(Ui.tv(this, modeloMulti, 16, Tema.texto, true));
        textosModelo.addView(Ui.tv(this, "auto".equals(modeloMulti)
                ? "Selección automática del proveedor"
                : "Modelo del catálogo del motor", 12, Tema.tenue, false));
        filaModelo.addView(textosModelo,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaModelo.addView(Ui.btn(this, "Cambiar", false, v -> dialogoModeloMulti()));
        panel.addView(filaModelo);
        panel.addView(Ui.tv(this, "✨ Prompt", 17, Tema.texto, true));
        android.widget.EditText entrada = Ui.input(this, hintHerramienta(), false);
        entrada.setSingleLine(false);
        entrada.setMinLines(2);
        panel.addView(entrada);
        if (herramientaMulti.equals("Imagen")) {
            String[] tamanos = {"1024x1024", "512x512", "1792x1024", "1024x1792"};
            int sel = Math.max(0, java.util.Arrays.asList(tamanos).indexOf(tamanoImagen));
            panel.addView(filaChips(new String[]{"1:1 · 1024 × 1024", "512 × 512", "16:9 · 1792 × 1024", "9:16 · 1024 × 1792"},
                    sel, i -> { tamanoImagen = tamanos[i]; irA("multimedia"); }));
            panel.addView(Ui.tv(this, "Calidad\nProveedor · Calidad según el modelo · Sin texto base64",
                    12, Tema.tenue, false));
        } else if (herramientaMulti.equals("Texto a voz")) {
            String[] voces = {"alloy", "echo", "fable", "onyx", "nova", "shimmer"};
            int sel = Math.max(0, java.util.Arrays.asList(voces).indexOf(vozMulti));
            panel.addView(filaChips(voces, sel, i -> { vozMulti = voces[i]; irA("multimedia"); }));
        }
        boolean pendiente = herramientaMulti.equals("Vídeo") || herramientaMulti.equals("Transcripción");
        if (pendiente) {
            panel.addView(Omega.proximamente(this));
            panel.addView(Ui.btnProximamente(this, "✨ Generar", true, v -> salida.setText(
                    "PRÓXIMAMENTE: " + herramientaMulti.toLowerCase(Locale.US)
                            + " depende de un proveedor conectado que lo admita y de conectar su endpoint en el motor.")));
        } else {
            Button generar = Ui.btn(this, "✨ Generar", true,
                    v -> ejecutarMultimedia(entrada.getText().toString(), salida, imgPreviaRef[0], imgBytesRef[0]));
            generar.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            panel.addView(generar);
        }
        panel.addView(Ui.tv(this, "Se genera con tu clave de API local · 127.0.0.1:3001",
                12, Tema.tenue, false));
        c.addView(Ui.tarjeta(this, panel));
        // Vista previa universal (imagen/vídeo/voz/transcripción/visión):
        // nunca se vuelca base64; la imagen real se muestra y se guarda.
        LinearLayout previa = Ui.col(this);
        previa.addView(Ui.tv(this, "🖼 Vista previa", 17, Tema.texto, true));
        android.widget.ImageView imgPrevia = new android.widget.ImageView(this);
        imgPreviaRef[0] = imgPrevia;
        imgPrevia.setAdjustViewBounds(true);
        imgPrevia.setVisibility(View.GONE);
        previa.addView(imgPrevia);
        previa.addView(salida);
        final byte[][] imgBytes = imgBytesRef[0];
        LinearLayout filaPrevia1 = Ui.row(this);
        Button bGuardar = Ui.btn(this, "⬇ Guardar", false, v -> guardarImagenPrevia(imgBytes[0], salida));
        bGuardar.setLayoutParams(pesoTarjeta()); filaPrevia1.addView(bGuardar);
        Button bCompartir = Ui.btn(this, "Compartir", false, v -> compartirImagenPrevia(imgBytes[0], salida));
        bCompartir.setLayoutParams(pesoTarjeta()); filaPrevia1.addView(bCompartir);
        previa.addView(filaPrevia1);
        LinearLayout filaPrevia2 = Ui.row(this);
        Button bCopiarPrompt = Ui.btn(this, "Copiar prompt", false, v -> copiar(entrada.getText().toString()));
        bCopiarPrompt.setLayoutParams(pesoTarjeta()); filaPrevia2.addView(bCopiarPrompt);
        Button bRegenerar = Ui.btn(this, "Regenerar", false, v -> ejecutarMultimedia(
                entrada.getText().toString(), salida, imgPrevia, imgBytes));
        bRegenerar.setLayoutParams(pesoTarjeta()); filaPrevia2.addView(bRegenerar);
        previa.addView(filaPrevia2);
        c.addView(Ui.tarjeta(this, previa));
        c.addView(Omega.seccion(this, "Herramientas", herramientaMulti, null));
        c.addView(rejillaHerramientas);
        if (motorActivo() && modelosCache.length() == 0) Api.modelos(new Api.ACb() {
            public void ok(JSONArray a) { modelosCache = a; }
            public void err(String m) { }
        });
        return Ui.scroll(this, c);
    }

    private String hintHerramienta() {
        switch (herramientaMulti) {
            case "Imagen": return "Describe la imagen que quieres crear…";
            case "Vídeo": return "Describe el vídeo…";
            case "Texto a voz": return "Texto para leer en voz alta…";
            case "Transcripción": return "La transcripción necesita un archivo de audio…";
            case "Embeddings": return "Texto para vectorizar…";
            default: return "Qué quieres buscar en la web…";
        }
    }

    private void dialogoModeloMulti() {
        List<String> nombres = new ArrayList<>();
        nombres.add("auto (el router elige)");
        for (int i = 0; i < modelosCache.length() && nombres.size() < 40; i++) {
            JSONObject m = modelosCache.optJSONObject(i);
            if (m != null && m.optBoolean("enabled", true)) nombres.add(m.optString("modelId"));
        }
        new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Modelo multimedia")
                .setItems(nombres.toArray(new String[0]), (d, w) -> {
                    modeloMulti = w == 0 ? "auto" : nombres.get(w);
                    irA("multimedia");
                }).show();
    }

    private void guardarImagenPrevia(byte[] bytes, TextView salida) {
        if (bytes == null) { salida.setText("Sin imagen generada todavía para guardar"); return; }
        try {
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,
                    "freellmapi-" + System.currentTimeMillis() + ".png");
            cv.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FreeLLMAPI");
            android.net.Uri uri = getContentResolver().insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            try (java.io.OutputStream os = getContentResolver().openOutputStream(uri)) {
                os.write(bytes);
            }
            salida.setText("Imagen guardada en Pictures/FreeLLMAPI");
        } catch (Exception e) { salida.setText("No se pudo guardar: " + e.getMessage()); }
    }

    private void compartirImagenPrevia(byte[] bytes, TextView salida) {
        if (bytes == null) { salida.setText("Sin imagen generada todavía para compartir"); return; }
        try {
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,
                    "freellmapi-" + System.currentTimeMillis() + ".png");
            cv.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FreeLLMAPI");
            android.net.Uri uri = getContentResolver().insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            try (java.io.OutputStream os = getContentResolver().openOutputStream(uri)) {
                os.write(bytes);
            }
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
            i.setType("image/png");
            i.putExtra(android.content.Intent.EXTRA_STREAM, uri);
            i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(android.content.Intent.createChooser(i, "Compartir imagen"));
        } catch (Exception e) { salida.setText("No se pudo compartir: " + e.getMessage()); }
    }

    private void ejecutarMultimedia(String texto, TextView salida,
            android.widget.ImageView imgPrevia, byte[][] imgBytes) {
        if (!motorActivo()) { salida.setText("Inicia el motor en Inicio"); return; }
        if (texto.trim().isEmpty()) { salida.setText("Escribe primero el texto o la descripción"); return; }
        JSONObject body = new JSONObject();
        String ruta;
        try {
            switch (herramientaMulti) {
                case "Imagen":
                    ruta = "/v1/images/generations";
                    body.put("model", modeloMulti);
                    body.put("prompt", texto);
                    body.put("size", tamanoImagen);
                    break;
                case "Texto a voz":
                    ruta = "/v1/audio/speech";
                    body.put("model", modeloMulti);
                    body.put("input", texto);
                    body.put("voice", vozMulti);
                    break;
                case "Embeddings":
                    ruta = "/v1/embeddings";
                    body.put("model", modeloMulti);
                    body.put("input", texto);
                    break;
                default:
                    ruta = "/v1/search";
                    body.put("query", texto);
                    break;
            }
        } catch (Exception ignored) { ruta = "/v1/search"; }
        salida.setText("Generando con " + herramientaMulti + "…");
        final String rutaFinal = ruta;
        Api.postV1(rutaFinal, body, new Api.Cb() {
            public void ok(String cuerpo, int s) {
                // Nunca volcar base64: decodificar y mostrar la imagen real.
                try {
                    JSONObject o = new JSONObject(cuerpo);
                    JSONArray data = o.optJSONArray("data");
                    if (data != null && data.length() > 0) {
                        JSONObject d0 = data.optJSONObject(0);
                        String b64 = d0 == null ? "" : d0.optString("b64_json");
                        String url = d0 == null ? "" : d0.optString("url");
                        if (!b64.isEmpty()) {
                            byte[] bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
                            imgBytes[0] = bytes;
                            android.graphics.Bitmap bmp = android.graphics.BitmapFactory
                                    .decodeByteArray(bytes, 0, bytes.length);
                            if (bmp != null && imgPrevia != null) {
                                imgPrevia.setImageBitmap(bmp);
                                imgPrevia.setVisibility(View.VISIBLE);
                            }
                            salida.setText("● Generada · HTTP " + s + " · " + tamanoImagen
                                    + " · " + (bytes.length / 1024) + " KB · Sin texto base64");
                            return;
                        }
                        if (!url.isEmpty()) {
                            salida.setText("● Generada · HTTP " + s + "\n" + url);
                            return;
                        }
                        if (d0 != null && d0.has("embedding")) {
                            salida.setText("Embeddings · HTTP " + s + " · "
                                    + d0.optJSONArray("embedding").length() + " dimensiones");
                            return;
                        }
                    }
                } catch (Exception ignored) { }
                String limpio = cuerpo.replaceAll("[A-Za-z0-9+/=]{200,}", "[base64 omitido]");
                salida.setText(herramientaMulti + " · HTTP " + s + "\n" + recortar(limpio));
            }
            public void err(String e) { salida.setText(e); }
        });
    }

    private String recortar(String s) { return s.length() > 1500 ? s.substring(0, 1500) + "…" : s; }

    // ---------------- AGENTES (07) ----------------
    private static final String[][] AGENTES = {
            {"Claude Code", "FreeLLMAPI", "freellmapi"}, {"Codex CLI", "FreeLLMAPI", "freellmapi"},
            {"Gemini CLI", "FreeLLMAPI", "freellmapi"}, {"Cursor / Cline / Roo Code", "FreeLLMAPI", "freellmapi"},
            {"OpenCode / Aider", "API online", "online"}, {"ChatGPT vía MCP", "API online", "online"},
            {"Modelo local Hugging Face", "Android local", "android"}};

    private boolean origenActivo(String origen, String hibrido) {
        return hibrido.equals("los-tres") || hibrido.contains(origen);
    }

    private View vistaAgentes() {
        LinearLayout c = Ui.col(this);
        String hibrido = Prefs.get("hibrido", "freellmapi");
        LinearLayout filaApiOnline = Ui.row(this);
        filaApiOnline.addView(Omega.icono(this, "●", motorActivo() ? Tema.exito : Tema.peligro, 44));
        LinearLayout textosApi = Ui.col(this);
        textosApi.setPadding(Ui.dp(this, 10), 0, 0, 0);
        textosApi.addView(Ui.tv(this, "API online", 20, Tema.texto, true));
        textosApi.addView(Ui.tv(this, motorActivo() ? "Todos los servicios operativos"
                : "Motor detenido · modo " + nombreHibrido(hibrido), 13, Tema.tenue, false));
        filaApiOnline.addView(textosApi,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaApiOnline.addView(Omega.chipEstado(this, motorActivo() ? "● Operativo" : MotorService.estado,
                motorActivo()));
        c.addView(Ui.tarjeta(this, filaApiOnline));
        int activos = 0;
        for (String[] a : AGENTES) if (origenActivo(a[2], hibrido)) activos++;
        LinearLayout colResumen = Ui.col(this);
        LinearLayout filaResumen = Ui.row(this);
        filaResumen.addView(statMini("Agentes activos", activos + " / " + AGENTES.length), peso());
        TextView tPeticiones = statMini("Peticiones", "—");
        TextView tTokens = statMini("Tokens usados", "—");
        filaResumen.addView(tPeticiones, peso());
        filaResumen.addView(tTokens, peso());
        colResumen.addView(filaResumen);
        TextView tUso = Ui.tv(this, motorActivo() ? "Uso: cargando datos reales…" : "Uso: inicia el motor",
                13, Tema.tenue, false);
        colResumen.addView(tUso);
        LinearLayout barraUso = Ui.col(this);
        colResumen.addView(barraUso);
        c.addView(Ui.tarjeta(this, colResumen));
        // Endpoint
        LinearLayout filaEnd = Ui.row(this);
        filaEnd.addView(Omega.icono(this, "🔗", Omega.CIAN, 44));
        LinearLayout textosEnd = Ui.col(this);
        textosEnd.setPadding(Ui.dp(this, 10), 0, 0, 0);
        textosEnd.addView(Ui.tv(this, "Endpoint", 13, Tema.tenue, false));
        textosEnd.addView(Ui.tv(this, "http://127.0.0.1:3001/v1", 15, Omega.CIAN, true));
        filaEnd.addView(textosEnd, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaEnd.addView(Ui.btn(this, "Copiar", false, v -> copiar("http://127.0.0.1:3001/v1")));
        c.addView(Ui.tarjeta(this, filaEnd));
        // Android local
        JSONArray locales = modelosLocales();
        LinearLayout colLocal = Ui.col(this);
        LinearLayout filaLocal = Ui.row(this);
        filaLocal.addView(Omega.icono(this, "🤖", Omega.CIAN, 52));
        LinearLayout textosLocal = Ui.col(this);
        textosLocal.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosLocal.addView(Ui.tv(this, "Android local", 17, Tema.texto, true));
        textosLocal.addView(Omega.proximamente(this));
        textosLocal.addView(Ui.tv(this, "🤗 Hugging Face · ejecución en el dispositivo · sin internet",
                13, Tema.tenue, false));
        filaLocal.addView(textosLocal,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        boolean localActivo = origenActivo("android", hibrido) && locales.length() > 0;
        filaLocal.addView(Omega.chipEstado(this, localActivo ? "ACTIVO" : "INACTIVO", localActivo));
        colLocal.addView(filaLocal);
        if (locales.length() == 0) {
            colLocal.addView(Ui.tv(this, "Modelo: sin IA local instalada todavía", 13, Tema.tenue, false));
        } else {
            StringBuilder sb = new StringBuilder("Modelo(s): ");
            for (int i = 0; i < locales.length(); i++) {
                JSONObject o = locales.optJSONObject(i);
                if (o == null) continue;
                if (i > 0) sb.append(" · ");
                sb.append(o.optString("nombre")).append(" (")
                        .append(o.optLong("bytes") / 1048576).append(" MB)");
            }
            colLocal.addView(Ui.tv(this, sb.toString(), 13, Tema.texto, false));
        }
        colLocal.addView(Ui.tv(this,
                "La inferencia GGUF lleva PRÓXIMAMENTE: falta runtime llama.cpp ARM64 dentro de la APK.",
                12, Tema.tenue, false));
        colLocal.addView(Ui.filaBotones(this,
                Ui.btn(this, "Configurar ›", true, v -> irA("ia-local")),
                Ui.btn(this, "Servidor híbrido", false, v -> irA("hibrido"))));
        c.addView(Ui.tarjeta(this, colLocal));
        // Agentes por origen
        final boolean[] verTodos = {false};
        LinearLayout filaTitulo = Ui.row(this);
        filaTitulo.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 4));
        filaTitulo.addView(Ui.tv(this, "Agentes conectados por API  ·  " + activos + " activos",
                16, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout lista = Ui.col(this);
        final Runnable[] pintarRef = new Runnable[1];
        TextView verTodosTv = Ui.tv(this, "Ver todos ›", 14, Omega.CIAN, true);
        verTodosTv.setOnClickListener(v -> { verTodos[0] = !verTodos[0]; pintarRef[0].run(); });
        filaTitulo.addView(verTodosTv);
        c.addView(filaTitulo);
        c.addView(lista);
        Runnable pintar = () -> {
            lista.removeAllViews();
            verTodosTv.setText(verTodos[0] ? "Ver menos ‹" : "Ver todos ›");
            int limite = verTodos[0] ? AGENTES.length : Math.min(3, AGENTES.length);
            for (int i = 0; i < limite; i++) {
                String[] a = AGENTES[i];
                boolean activo = origenActivo(a[2], hibrido);
                LinearLayout fila = Ui.row(this);
                fila.setGravity(Gravity.TOP);
                fila.addView(Omega.icono(this, inicial(a[0]), activo ? Omega.CIAN : Omega.VIOLETA, 52));
                LinearLayout col = Ui.col(this);
                col.setPadding(Ui.dp(this, 12), 0, 0, 0);
                LinearLayout filaNombre = Ui.row(this);
                filaNombre.addView(Ui.tv(this, a[0], 16, Tema.texto, true),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                filaNombre.addView(Omega.chipEstado(this, activo ? "ACTIVO" : "INACTIVO", activo));
                col.addView(filaNombre);
                if ("android".equals(a[2])) col.addView(Omega.proximamente(this));
                col.addView(Ui.tv(this, "Origen: " + a[1] + " · Endpoint http://127.0.0.1:3001/v1",
                        13, Tema.tenue, false));
                col.addView(Ui.tv(this, activo
                        ? "Participa en el modo híbrido actual"
                        : "No participa: actívalo en Servidor híbrido", 12, Tema.tenue, false));
                col.addView(Ui.filaBotones(this,
                        Ui.btn(this, "Configurar origen", false, v -> irA("hibrido")),
                        Ui.btn(this, "Claves", false, v -> irA("claves"))));
                fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                lista.addView(Ui.tarjeta(this, fila));
            }
        };
        pintarRef[0] = pintar;
        pintar.run();
        // Actividad real por cliente
        LinearLayout conectados = Ui.col(this);
        conectados.addView(Ui.tv(this, "Actividad real por cliente", 16, Tema.texto, true));
        TextView detalle = Ui.tv(this, motorActivo() ? "Cargando actividad real…"
                : "Inicia el motor para ver actividad", 13, Tema.tenue, false);
        conectados.addView(detalle);
        LinearLayout filasCliente = Ui.col(this);
        conectados.addView(filasCliente);
        c.addView(Ui.tarjeta(this, conectados));
        LinearLayout info = Ui.col(this);
        info.addView(Ui.tv(this, "Cómo conectar un agente · 3 pasos", 16, Tema.texto, true));
        info.addView(Ui.tv(this, "1 Copia tu endpoint · 2 Añade tu agente (CLI, IDE o API) · 3 Empieza a usar: tus peticiones aparecerán aquí", 13, Tema.texto, false));
        info.addView(Ui.tv(this, "Usa el endpoint http://127.0.0.1:3001/v1 con la clave unificada del motor. La clave no se muestra completa aquí; se genera dentro del servidor y queda cifrada en sus datos.",
                13, Tema.tenue, false));
        info.addView(Ui.filaBotones(this,
                Ui.btn(this, "Copiar endpoint", false, v -> copiar("http://127.0.0.1:3001/v1")),
                Ui.btn(this, "Añadir agente local", false, v -> irA("ia-local"))));
        c.addView(Ui.tarjeta(this, info));
        if (motorActivo()) {
            Api.analitica(new Api.JCb() {
                public void ok(JSONObject o) {
                    setStat(tPeticiones, "Peticiones",
                            o.has("totalRequests") ? fmtNum(o.optLong("totalRequests")) : "—");
                    long tokens = o.optLong("totalInputTokens") + o.optLong("totalOutputTokens");
                    setStat(tTokens, "Tokens usados", tokens > 0 ? fmtNum(tokens) : "—");
                    if (o.has("successRate")) {
                        int pct = pctNormalizado(o.optDouble("successRate"));
                        tUso.setText("Uso gratuito · éxito " + pct + " % · latencia media "
                                + o.optInt("avgLatencyMs") + " ms");
                        barraUso.removeAllViews();
                        barraUso.addView(barraProgreso(pct));
                    }
                }
                public void err(String m) { tUso.setText("Uso: " + m); }
            });
            Api.get("/api/analytics/by-client", new Api.Cb() {
                public void ok(String cuerpo, int s) {
                    List<String[]> filas = filasAnalitica(cuerpo,
                            new String[]{"client", "clientName", "client_name", "name",
                                    "platform", "userAgent", "user_agent", "agent", "source"},
                            new String[]{"requests", "count", "total", "totalRequests",
                                    "requestCount", "peticiones"});
                    if (filas.isEmpty()) {
                        // Nunca JSON crudo en la UI: tarjeta legible en español.
                        detalle.setText(s < 300
                                ? "Sin actividad por cliente registrada todavía. "
                                        + "Cuando un agente haga peticiones aparecerá aquí."
                                : "No se pudo leer la actividad (HTTP " + s + ")");
                    } else {
                        detalle.setText(filas.size() + " cliente(s) con actividad registrada");
                        pintarBarras(filasCliente, filas, 6);
                    }
                }
                public void err(String e) { detalle.setText(e); }
            });
            Api.perfilesCliente(new Api.ACb() {
                public void ok(JSONArray a) {
                    if (a.length() > 0) detalle.setText(detalle.getText()
                            + "\nPerfiles de cliente: " + a.length());
                }
                public void err(String m) { }
            });
        }
        return Ui.scroll(this, c);
    }

    // ---------------- ANALÍTICA (08) ----------------
    private View vistaAnalitica() {
        LinearLayout c = Ui.col(this);
        LinearLayout filaActivo = Ui.row(this);
        filaActivo.setGravity(Gravity.END);
        filaActivo.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), 0);
        filaActivo.addView(Omega.chipEstado(this, motorActivo()
                ? "● ACTIVO · Todos los sistemas" : "● " + MotorService.estado, motorActivo()));
        c.addView(filaActivo);
        String[] rangos = {"Hoy", "7 días", "30 días", "Todo"};
        c.addView(filaChips(rangos, 0, i -> Ui.toast(this,
                "PRÓXIMAMENTE: el motor devuelve el resumen total, sin rango " + rangos[i])));
        TextView notaRango = Omega.proximamente(this);
        notaRango.setGravity(Gravity.START);
        notaRango.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 4));
        c.addView(notaRango);
        c.addView(Ui.subtitulo(this,
                "Rango por días aún sin conectar: las cifras son el resumen real total del motor."));
        // 4 tarjetas resumen
        TextView tPeticiones = statMini("PETICIONES", "—");
        TextView tTokens = statMini("TOKENS", "—");
        TextView tLatencia = statMini("LATENCIA MEDIA", "—");
        TextView tErrores = statMini("ERRORES", "—");
        LinearLayout fila1 = Ui.row(this);
        fila1.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        fila1.addView(tPeticiones, peso()); fila1.addView(tTokens, peso());
        c.addView(fila1);
        LinearLayout fila2 = Ui.row(this);
        fila2.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        fila2.addView(tLatencia, peso()); fila2.addView(tErrores, peso());
        c.addView(fila2);
        TextView detalle = Ui.tv(this, motorActivo() ? "Cargando datos reales…"
                : "Inicia el motor en Inicio", 13, Tema.tenue, false);
        c.addView(Ui.tarjeta(this, detalle));
        // Actividad por modelo + proveedores + salud
        LinearLayout colActividad = Ui.col(this);
        colActividad.addView(Ui.tv(this, "Actividad por modelo", 17, Tema.texto, true));
        colActividad.addView(Ui.tv(this, "Peticiones por modelo (el motor no da serie por días)",
                12, Tema.tenue, false));
        LinearLayout barrasActividad = Ui.col(this);
        barrasActividad.addView(Ui.tv(this, motorActivo() ? "Cargando…" : "Sin datos: motor detenido",
                13, Tema.tenue, false));
        colActividad.addView(barrasActividad);
        c.addView(Ui.tarjeta(this, colActividad));
        LinearLayout colProv = Ui.col(this);
        colProv.addView(Ui.tv(this, "Proveedores", 17, Tema.texto, true));
        colProv.addView(Ui.tv(this, "Distribución de peticiones · Ver todo ›", 12, Tema.tenue, false));
        LinearLayout barrasProv = Ui.col(this);
        barrasProv.addView(Ui.tv(this, motorActivo() ? "Cargando…" : "Sin datos: motor detenido",
                13, Tema.tenue, false));
        colProv.addView(barrasProv);
        c.addView(Ui.tarjeta(this, colProv));
        LinearLayout colSalud = Ui.col(this);
        LinearLayout filaSalud = Ui.row(this);
        filaSalud.addView(Ui.tv(this, "Salud de la API", 17, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView chipSalud = Omega.chipEstado(this, motorActivo() ? "Operativo" : MotorService.estado,
                motorActivo());
        filaSalud.addView(chipSalud);
        colSalud.addView(filaSalud);
        LinearLayout medidorSalud = Ui.col(this);
        medidorSalud.setGravity(Gravity.CENTER_HORIZONTAL);
        medidorSalud.addView(Ui.tv(this, "Disponibilidad: sin datos todavía", 13, Tema.tenue, false));
        colSalud.addView(medidorSalud);
        // Orden de la imagen: estado, tiempo de respuesta, uptime, cola.
        // Uptime/cola no los da el motor: PRÓXIMAMENTE honesto, sin inventar.
        colSalud.addView(Ui.tv(this, "Estado general: "
                + (motorActivo() ? "OPERATIVO" : MotorService.estado), 13, Tema.texto, false));
        colSalud.addView(Ui.tv(this, "Tiempo de respuesta: ver Latencia media arriba", 13, Tema.texto, false));
        LinearLayout filaUptime = Ui.col(this);
        filaUptime.addView(Ui.tv(this, "Uptime (30 días)", 13, Tema.texto, false));
        TextView proxUptime = Omega.proximamente(this);
        proxUptime.setGravity(Gravity.START);
        filaUptime.addView(proxUptime);
        filaUptime.addView(Ui.tv(this, "El motor no expone uptime histórico", 11, Tema.tenue, false));
        colSalud.addView(filaUptime);
        LinearLayout filaCola = Ui.col(this);
        filaCola.addView(Ui.tv(this, "Cola de peticiones", 13, Tema.texto, false));
        TextView proxCola = Omega.proximamente(this);
        proxCola.setGravity(Gravity.START);
        filaCola.addView(proxCola);
        filaCola.addView(Ui.tv(this, "El motor no expone la cola en vivo", 11, Tema.tenue, false));
        colSalud.addView(filaCola);
        c.addView(Ui.tarjeta(this, colSalud));
        LinearLayout colTop = Ui.col(this);
        LinearLayout filaTop = Ui.row(this);
        filaTop.addView(Ui.tv(this, "Modelos más usados", 17, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView verModelos = Ui.tv(this, "Ver todos ›", 14, Omega.CIAN, true);
        verModelos.setOnClickListener(v -> irA("modelos"));
        filaTop.addView(verModelos);
        colTop.addView(filaTop);
        colTop.addView(Ui.tv(this, "Por volumen de peticiones · TOP 5", 12, Tema.tenue, false));
        LinearLayout barrasTop = Ui.col(this);
        colTop.addView(barrasTop);
        c.addView(Ui.tarjeta(this, colTop));
        // Cuotas
        LinearLayout colCuotas = Ui.col(this);
        colCuotas.addView(Ui.tv(this, "Cuotas", 17, Tema.texto, true));
        colCuotas.addView(Ui.tv(this, "Uso de límites gratuitos · Hoy", 12, Tema.tenue, false));
        TextView tCuotaClaves = Ui.tv(this, "Claves activas: —", 13, Tema.texto, false);
        colCuotas.addView(tCuotaClaves);
        LinearLayout barraCuota = Ui.col(this);
        colCuotas.addView(barraCuota);
        colCuotas.addView(Ui.tv(this,
                "Peticiones/tokens diarios: sin límite conocido en el motor, no se inventa cuota.",
                12, Tema.tenue, false));
        c.addView(Ui.tarjeta(this, colCuotas));
        c.addView(Ui.filaBotones(this,
                Ui.btn(this, "Actualizar", true, v -> irA("analitica")),
                Ui.btn(this, "Ver registros", false, v -> irA("registros"))));
        if (motorActivo()) {
            Api.analitica(new Api.JCb() {
                public void ok(JSONObject o) {
                    long peticiones = o.optLong("totalRequests");
                    long tokensIn = o.optLong("totalInputTokens");
                    long tokensOut = o.optLong("totalOutputTokens");
                    setStat(tPeticiones, "PETICIONES",
                            o.has("totalRequests") ? fmtNum(peticiones) : "—");
                    setStat(tTokens, "TOKENS", (tokensIn + tokensOut) > 0
                            ? fmtNum(tokensIn + tokensOut) : "—");
                    setStat(tLatencia, "LATENCIA MEDIA",
                            o.has("avgLatencyMs") ? o.optInt("avgLatencyMs") + " ms" : "—");
                    if (o.has("successRate") && peticiones > 0) {
                        long errores = Math.round(peticiones * (1 - o.optDouble("successRate")));
                        double pctErr = peticiones > 0 ? errores * 100.0 / peticiones : 0;
                        setStat(tErrores, "ERRORES · " + fmtNum(errores) + " fallos",
                                String.format(java.util.Locale.ROOT, "%.1f%%", pctErr)
                                        .replace(".", ","));
                    }
                    detalle.setText("Éxito: " + Math.round(o.optDouble("successRate") * 100) + " %"
                            + "\nTokens entrada: " + fmtNum(tokensIn)
                            + " · salida: " + fmtNum(tokensOut)
                            + "\nPeticiones históricas: " + fmtNum(o.optLong("lifetimeTotalRequests")));
                    if (o.has("successRate")) {
                        int pct = (int) Math.round(o.optDouble("successRate") * 100);
                        medidorSalud.removeAllViews();
                        Omega.Medidor med = new Omega.Medidor(MainActivity.this, pct,
                                "disponibilidad", "éxito real del motor");
                        med.setLayoutParams(new LinearLayout.LayoutParams(
                                Ui.dp(MainActivity.this, 150), Ui.dp(MainActivity.this, 150)));
                        medidorSalud.addView(med);
                        chipSalud.setText(pct >= 90 ? "● Operativo" : "● Con errores");
                    }
                }
                public void err(String m) { detalle.setText(m); }
            });
            Api.get("/api/analytics/by-model", new Api.Cb() {
                public void ok(String cuerpo, int s) {
                    List<String[]> filas = filasAnalitica(cuerpo,
                            new String[]{"model", "modelId", "name", "displayName"},
                            new String[]{"requests", "count", "total", "totalRequests"});
                    if (filas.isEmpty()) {
                        barrasActividad.removeAllViews();
                        barrasActividad.addView(Ui.tv(MainActivity.this, "Sin actividad por modelo registrada todavía", 13, Tema.tenue, false));
                        barrasTop.removeAllViews();
                        barrasTop.addView(Ui.tv(MainActivity.this, "Sin desglose por modelo", 13, Tema.tenue, false));
                    } else {
                        pintarBarras(barrasActividad, filas, 7);
                        pintarBarras(barrasTop, filas, 5);
                    }
                }
                public void err(String e) {
                    barrasActividad.removeAllViews();
                    barrasActividad.addView(Ui.tv(MainActivity.this, e, 13, Tema.tenue, false));
                }
            });
            Api.get("/api/analytics/by-platform", new Api.Cb() {
                public void ok(String cuerpo, int s) {
                    List<String[]> filas = filasAnalitica(cuerpo,
                            new String[]{"platform", "provider", "name"},
                            new String[]{"requests", "count", "total", "totalRequests"});
                    if (filas.isEmpty()) {
                        barrasProv.removeAllViews();
                        barrasProv.addView(Ui.tv(MainActivity.this, "Sin actividad por proveedor registrada todavía", 13, Tema.tenue, false));
                    } else {
                        List<String[]> conNombre = new ArrayList<>();
                        for (String[] f : filas) conNombre.add(new String[]{nombreProveedor(f[0]), f[1]});
                        pintarBarras(barrasProv, conNombre, 6);
                    }
                }
                public void err(String e) {
                    barrasProv.removeAllViews();
                    barrasProv.addView(Ui.tv(MainActivity.this, e, 13, Tema.tenue, false));
                }
            });
            Api.claves(new Api.ACb() {
                public void ok(JSONArray a) {
                    clavesCache = a;
                    int activas = 0;
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject k = a.optJSONObject(i);
                        if (k != null && k.optBoolean("enabled", true)) activas++;
                    }
                    tCuotaClaves.setText("Claves activas: " + activas + " / " + a.length());
                    barraCuota.removeAllViews();
                    barraCuota.addView(barraProgreso(a.length() > 0 ? activas * 100 / a.length() : 0));
                }
                public void err(String m) { tCuotaClaves.setText("Claves activas: sin datos"); }
            });
        }
        return Ui.scroll(this, c);
    }

    // ---------------- REGISTROS (09) ----------------
    private View vistaRegistros() {
        LinearLayout c = Ui.col(this);
        c.addView(cabeceraGrande("</>", Omega.CIAN, "REGISTROS",
                "Consola de actividad de la API en tiempo real",
                Omega.chipEstado(this, motorActivo() ? "EN VIVO" : MotorService.estado, motorActivo())));
        final JSONArray[] entradas = {new JSONArray()};
        final String[] filtroSel = {"Todos"};
        final long[] rangoMs = {24L * 3600 * 1000};
        final boolean[] pausado = {false};
        TextView tTotal = statMini("Total", "—");
        TextView tExito = statMini("Éxito", "—");
        TextView tAvisos = statMini("Avisos", "—");
        TextView tErrores = statMini("Errores", "—");
        LinearLayout filaStats = Ui.row(this);
        filaStats.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        filaStats.addView(tTotal, peso()); filaStats.addView(tExito, peso());
        filaStats.addView(tAvisos, peso()); filaStats.addView(tErrores, peso());
        c.addView(filaStats);
        final Runnable[] pintarRef = new Runnable[1];
        LinearLayout filaFiltros = Ui.row(this);
        filaFiltros.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), 0);
        filaFiltros.addView(Ui.tv(this, "⧩ Filtros", 16, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        String[] rangos = {"Última 1 h", "Últimas 24 h", "Últimos 7 días", "Todo"};
        filaFiltros.addView(Ui.btn(this, "Últimas 24 h ▾", false, v -> {
            new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Rango de registros")
                    .setItems(rangos, (d, w) -> {
                        rangoMs[0] = w == 0 ? 3600_000L : w == 1 ? 24L * 3600_000
                                : w == 2 ? 7L * 24 * 3600_000 : 0;
                        ((Button) v).setText(rangos[w] + " ▾");
                        pintarRef[0].run();
                    }).show();
        }));
        c.addView(filaFiltros);
        android.widget.EditText buscar = Ui.input(this, "Buscar en registros…", false);
        c.addView(buscar);
        LinearLayout lista = Ui.col(this);
        TextView tConsola = Ui.tv(this, "CONSOLA DE LOGS", 14, Omega.CIAN, true);
        String[] filtros = {"Todos", "Info", "Éxito", "Aviso", "Error"};
        c.addView(filaChips(filtros, 0, i -> { filtroSel[0] = filtros[i]; pintarRef[0].run(); }));
        c.addView(Ui.filaBotones(this,
                Ui.btn(this, "Copiar logs", true, v -> copiar(textoRegistros(entradas[0]))),
                Ui.btn(this, "Exportar", false, v -> exportarRegistros(entradas[0])),
                Ui.btn(this, "Limpiar vista", false, v -> {
                    entradas[0] = new JSONArray();
                    pintarRef[0].run();
                    Ui.toast(this, "Vista limpia; el servidor conserva sus registros");
                }),
                Ui.btn(this, "⏸ Pausar", false, v -> {
                    pausado[0] = !pausado[0];
                    ((Button) v).setText(pausado[0] ? "▶ Reanudar" : "⏸ Pausar");
                    Ui.toast(this, pausado[0] ? "Consola pausada" : "Consola en vivo");
                })));
        LinearLayout colConsola = Ui.col(this);
        colConsola.addView(tConsola);
        colConsola.addView(lista);
        c.addView(Ui.tarjeta(this, colConsola));
        // Motor
        LinearLayout motor = Ui.col(this);
        motor.addView(Ui.tv(this, "Motor", 16, Tema.texto, true));
        TextView diag = Ui.tv(this, MotorService.diagnostico(), 12, Tema.texto, false);
        diag.setTextIsSelectable(true);
        motor.addView(diag);
        motor.addView(Ui.btn(this, "Copiar logs del motor", false,
                v -> copiar(MotorService.diagnostico())));
        c.addView(Ui.tarjeta(this, motor));
        Runnable pintar = () -> {
            lista.removeAllViews();
            JSONArray e = entradas[0];
            int exito = 0, avisos = 0, errores = 0;
            for (int i = 0; i < e.length(); i++) {
                JSONObject x = e.optJSONObject(i);
                if (x == null) continue;
                String clase = claseNivel(x.optString("level"));
                if (clase.equals("Éxito")) exito++;
                else if (clase.equals("Aviso")) avisos++;
                else if (clase.equals("Error")) errores++;
            }
            setStat(tTotal, "Total", motorActivo() || e.length() > 0 ? String.valueOf(e.length()) : "—");
            setStat(tExito, "Éxito", e.length() > 0
                    ? exito + " · " + Math.round(100.0 * exito / e.length()) + " %" : "—");
            setStat(tAvisos, "Avisos", motorActivo() || e.length() > 0 ? String.valueOf(avisos) : "—");
            setStat(tErrores, "Errores", motorActivo() || e.length() > 0 ? String.valueOf(errores) : "—");
            tConsola.setText("CONSOLA DE LOGS  ·  " + e.length() + " registros" + (pausado[0] ? " · PAUSADO" : ""));
            String q = buscar.getText().toString().toLowerCase(Locale.US);
            int mostrados = 0;
            for (int i = e.length() - 1; i >= 0 && mostrados < 80; i--) {
                JSONObject x = e.optJSONObject(i);
                if (x == null) continue;
                String nivel = x.optString("level");
                String clase = claseNivel(nivel);
                if (!"Todos".equals(filtroSel[0]) && !filtroSel[0].equals(clase)) continue;
                String mensaje = x.optString("message");
                if (rangoMs[0] > 0) {
                    long ts = x.optLong("timestamp", x.optLong("ts", 0));
                    if (ts > 0 && ts < 10_000_000_000L) ts *= 1000;
                    if (ts > 0 && System.currentTimeMillis() - ts > rangoMs[0]) continue;
                }
                if (!q.isEmpty() && !(nivel + " " + mensaje + " " + horaDeRegistro(x))
                        .toLowerCase(Locale.US).contains(q)) continue;
                mostrados++;
                LinearLayout fila = Ui.row(this);
                fila.setGravity(Gravity.TOP);
                String hora = horaDeRegistro(x);
                if (!hora.isEmpty()) fila.addView(Ui.tv(this, hora + "  ", 12, Omega.CIAN, false));
                LinearLayout col = Ui.col(this);
                LinearLayout filaNivel = Ui.row(this);
                filaNivel.addView(Omega.chipEstado(this, nivel.isEmpty() ? clase : nivel.toUpperCase(Locale.US),
                        clase.equals("Éxito")));
                java.util.regex.Matcher mc = java.util.regex.Pattern
                        .compile("\\b([1-5][0-9]{2})\\b").matcher(mensaje);
                if (mc.find()) filaNivel.addView(Omega.chipEstado(this, mc.group(1),
                        mc.group(1).startsWith("2")));
                col.addView(filaNivel);
                TextView tMensaje = Ui.tv(this, mensaje, 13,
                        clase.equals("Error") ? Tema.peligro : Tema.texto, false);
                tMensaje.setTextIsSelectable(true);
                col.addView(tMensaje);
                fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                final String detalle = (hora.isEmpty() ? "" : hora + " · ") + clase + "\n" + mensaje;
                fila.setOnClickListener(v -> new AlertDialog.Builder(this, R.style.DialogoFuturista)
                        .setTitle("Detalle del registro").setMessage(detalle)
                        .setPositiveButton("Copiar", (d, w) -> copiar(detalle))
                        .setNegativeButton("Cerrar", null).show());
                lista.addView(fila);
            }
            if (mostrados == 0) lista.addView(Ui.tv(this, motorActivo()
                    ? (e.length() == 0 ? "Cargando registros del servidor…" : "Sin registros para ese filtro")
                    : "Inicia el motor para ver registros del servidor", 13, Tema.tenue, false));
        };
        pintarRef[0] = pintar;
        buscar.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int cc) { }
            public void onTextChanged(CharSequence s, int a, int b, int cc) { pintar.run(); }
            public void afterTextChanged(android.text.Editable s) { }
        });
        pintar.run();
        final Runnable[] sondeo = new Runnable[1];
        sondeo[0] = () -> {
            if (!"registros".equals(seccionActual)) return;
            if (!pausado[0] && motorActivo()) Api.registros(new Api.JCb() {
                public void ok(JSONObject o) {
                    JSONArray e = o.optJSONArray("entries");
                    if (e != null) { entradas[0] = e; pintar.run(); }
                }
                public void err(String m) { }
            });
            handler.postDelayed(sondeo[0], 10000);
        };
        handler.postDelayed(sondeo[0], 10000);
        if (motorActivo()) Api.registros(new Api.JCb() {
            public void ok(JSONObject o) {
                JSONArray e = o.optJSONArray("entries");
                entradas[0] = e == null ? new JSONArray() : e;
                pintar.run();
                if (e == null) Ui.toast(MainActivity.this, recortar(o.toString()));
            }
            public void err(String m) { Ui.toast(MainActivity.this, m); }
        });
        return Ui.scroll(this, c);
    }

    private String claseNivel(String nivel) {
        String n = nivel.toLowerCase(Locale.US);
        if (n.contains("error") || n.contains("fatal")) return "Error";
        if (n.contains("warn") || n.contains("aviso")) return "Aviso";
        if (n.contains("success") || n.contains("éxito") || n.contains("exito") || n.equals("ok"))
            return "Éxito";
        return "Info";
    }

    private String horaDeRegistro(JSONObject x) {
        String[] claves = {"time", "timestamp", "ts", "createdAt", "date"};
        for (String clave : claves) {
            String v = x.optString(clave);
            if (!v.isEmpty()) return v.length() > 19 ? v.substring(11, 19) : v;
        }
        return "";
    }

    private String textoRegistros(JSONArray e) {
        StringBuilder sb = new StringBuilder();
        sb.append("Motor\n").append(MotorService.diagnostico()).append("\n\nServidor\n");
        for (int i = 0; i < e.length(); i++) {
            JSONObject x = e.optJSONObject(i);
            if (x != null) sb.append(x.optString("level")).append(" · ")
                    .append(x.optString("message")).append("\n");
        }
        return sb.toString();
    }

    private void exportarRegistros(JSONArray e) {
        new Thread(() -> {
            try {
                File destino = new File(getFilesDir(), "registros-freellmapi.txt");
                try (FileOutputStream out = new FileOutputStream(destino)) {
                    out.write(textoRegistros(e).getBytes("UTF-8"));
                }
                handler.post(() -> Ui.toast(this, "Exportado a " + destino.getAbsolutePath()
                        + " (" + destino.length() + " bytes)"));
            } catch (Exception ex) {
                handler.post(() -> Ui.toast(this, "No se pudo exportar: " + ex.getMessage()));
            }
        }).start();
    }

    // ---------------- AJUSTES (10) ----------------
    private View vistaAjustes() {
        LinearLayout c = Ui.col(this);
        c.addView(cabeceraGrande("⚙", Omega.CIAN, "AJUSTES",
                "Configura tu experiencia",
                Omega.chipEstado(this, motorActivo() ? "En línea" : MotorService.estado, motorActivo())));
        // App
        LinearLayout filaApp = Ui.row(this);
        filaApp.addView(Omega.icono(this, "F", Omega.VIOLETA, 52));
        LinearLayout textosApp = Ui.col(this);
        textosApp.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosApp.addView(Ui.tv(this, "FreeLLMAPI", 17, Tema.texto, true));
        textosApp.addView(Ui.tv(this, "v1.3.6 Alfa · Local · motor Node ARM64 dentro de la app",
                13, Tema.tenue, false));
        filaApp.addView(textosApp, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaApp.addView(Omega.chipEstado(this, "Local", true));
        c.addView(Ui.tarjeta(this, filaApp));
        // Servidor
        LinearLayout servidor = Ui.col(this);
        LinearLayout filaServ = Ui.row(this);
        filaServ.addView(Omega.icono(this, "▤", Omega.CIAN, 52));
        LinearLayout textosServ = Ui.col(this);
        textosServ.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosServ.addView(Ui.tv(this, "Servidor", 17, Tema.texto, true));
        textosServ.addView(Ui.tv(this, "http://127.0.0.1:3001/v1 · solo este teléfono",
                13, Omega.CIAN, true));
        filaServ.addView(textosServ, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaServ.addView(Omega.chipEstado(this, motorActivo() ? "En línea" : MotorService.estado, motorActivo()));
        servidor.addView(filaServ);
        LinearLayout statsServ = Ui.row(this);
        statsServ.addView(statMini("Puerto", "3001"), peso());
        TextView tLatencia = statMini("Latencia", "—");
        statsServ.addView(tLatencia, peso());
        long iniMotor = 0;
        try { iniMotor = Long.parseLong(Prefs.get("motorInicioMs", "0")); } catch (Exception e) { }
        statsServ.addView(statMini("Tiempo activo", motorActivo() && iniMotor > 0
                ? ((System.currentTimeMillis() - iniMotor) / 60000) + " min" : "—"), peso());
        statsServ.addView(statMini("Modelos en catálogo",
                modelosCache.length() > 0 ? String.valueOf(modelosCache.length()) : "—"), peso());
        servidor.addView(statsServ);
        servidor.addView(Ui.tv(this, "Estado: " + MotorService.estado + " · " + MotorService.fase
                + " · Servidor Casa/Rentado quedó solo como explicación y no se añadió.",
                12, Tema.tenue, false));
        servidor.addView(Ui.filaBotones(this,
                Ui.btn(this, motorActivo() ? "Detener motor" : "Iniciar motor", true,
                        v -> { if (motorActivo()) confirmarDetenerMotor(); else iniciarMotor(); }),
                Ui.btn(this, "Copiar endpoint", false, v -> copiar("http://127.0.0.1:3001/v1")),
                Ui.btn(this, "Probar /api/ping", false, v -> medirPing(tLatencia, "Latencia"))));
        c.addView(Ui.tarjeta(this, servidor));
        if (motorActivo()) medirPing(tLatencia, "Latencia");
        // Seguridad
        LinearLayout seguridad = Ui.col(this);
        LinearLayout filaSeg = Ui.row(this);
        filaSeg.addView(Omega.icono(this, "🛡", Omega.VIOLETA, 52));
        LinearLayout textosSeg = Ui.col(this);
        textosSeg.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosSeg.addView(Ui.tv(this, "Seguridad", 17, Tema.texto, true));
        textosSeg.addView(Ui.tv(this, "Autenticación local del motor y clave API unificada",
                13, Tema.tenue, false));
        filaSeg.addView(textosSeg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        seguridad.addView(filaSeg);
        seguridad.addView(Ui.tv(this, "Autenticación", 15, Tema.texto, true));
        seguridad.addView(Omega.proximamente(this));
        seguridad.addView(Ui.btnProximamente(this, "Activada", true, v -> Ui.toast(this,
                "PRÓXIMAMENTE: interruptor de autenticación sin conectar; el motor ya exige sesión local")));
        TextView tClave = Ui.tv(this, "Clave API local: •••••••• (oculta)", 13, Tema.tenue, false);
        seguridad.addView(tClave);
        seguridad.addView(Ui.filaBotones(this,
                Ui.btn(this, "Mostrar enmascarada", false, v -> {
                    if (!motorActivo()) { Ui.toast(this, "Inicia el motor primero"); return; }
                    Api.claveUnificada(new Api.JCb() {
                        public void ok(JSONObject o) {
                            String clave = o.optString("apiKey");
                            tClave.setText("Clave API local: ••••"
                                    + (clave.length() > 4 ? clave.substring(clave.length() - 4) : ""));
                        }
                        public void err(String m) { Ui.toast(MainActivity.this, m); }
                    });
                }),
                Ui.btn(this, "Copiar clave", false, v -> {
                    if (!motorActivo()) { Ui.toast(this, "Inicia el motor primero"); return; }
                    Api.claveUnificada(new Api.JCb() {
                        public void ok(JSONObject o) { copiar(o.optString("apiKey")); }
                        public void err(String m) { Ui.toast(MainActivity.this, m); }
                    });
                })));
        c.addView(Ui.tarjeta(this, seguridad));
        // Batería real
        int bateria = bateriaPorcentaje();
        LinearLayout colBateria = Ui.col(this);
        LinearLayout filaBat = Ui.row(this);
        filaBat.addView(Omega.icono(this, "🔋", Omega.CIAN, 52));
        LinearLayout textosBat = Ui.col(this);
        textosBat.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosBat.addView(Ui.tv(this, "Batería", 17, Tema.texto, true));
        textosBat.addView(Ui.tv(this, bateria >= 0 ? bateria + " %" : "sin datos", 15, Tema.texto, true));
        filaBat.addView(textosBat, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        boolean sinOptimizar = bateriaSinOptimizar();
        filaBat.addView(Omega.chipEstado(this, sinOptimizar ? "Sin restricción" : "Restringido", sinOptimizar));
        colBateria.addView(filaBat);
        if (bateria >= 0) colBateria.addView(barraProgreso(bateria));
        colBateria.addView(Ui.tv(this, sinOptimizar
                ? "Optimización de batería desactivada para FreeLLMAPI: el motor puede seguir en segundo plano."
                : "Android puede restringir el motor en segundo plano si la optimización está activa.",
                13, Tema.tenue, false));
        colBateria.addView(Ui.btn(this, "Abrir ajustes de batería", false, v -> {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e) { Ui.toast(this, "No se pudo abrir: " + e.getMessage()); }
        }));
        c.addView(Ui.tarjeta(this, colBateria));
        // Copias locales reales (sin secretos)
        LinearLayout copias = Ui.col(this);
        LinearLayout filaCopias = Ui.row(this);
        filaCopias.addView(Omega.icono(this, "🗂", Omega.VIOLETA, 52));
        LinearLayout textosCopias = Ui.col(this);
        textosCopias.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosCopias.addView(Ui.tv(this, "Copias", 17, Tema.texto, true));
        File copia = new File(getFilesDir(), "copia-ajustes.json");
        textosCopias.addView(Ui.tv(this, copia.exists()
                ? "Última copia: " + new java.text.SimpleDateFormat("dd/MM HH:mm", Locale.US)
                        .format(new java.util.Date(copia.lastModified()))
                        + " · " + (copia.length() / 1024) + " KB"
                : "Última copia: ninguna todavía", 13, Tema.tenue, false));
        textosCopias.addView(Ui.tv(this, "Almacenamiento de la app: " + tamanoAppTexto()
                + " · la copia guarda ajustes, nunca claves", 12, Tema.tenue, false));
        filaCopias.addView(textosCopias,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaCopias.addView(Omega.chipEstado(this, "Manual", true));
        copias.addView(filaCopias);
        copias.addView(Ui.filaBotones(this,
                Ui.btn(this, "Guardar copia", true, v -> guardarCopiaAjustes()),
                Ui.btn(this, "Restaurar copia", false, v -> restaurarCopiaAjustes())));
        c.addView(Ui.tarjeta(this, copias));
        // Acceso del sistema resumen
        LinearLayout acceso = Ui.col(this);
        acceso.addView(Ui.tv(this, "Acceso del sistema", 17, Tema.texto, true));
        acceso.addView(filaPermiso("🔔 Notificaciones",
                notificacionesPermitidas() ? "Permitido" : "No permitido", notificacionesPermitidas(),
                v -> pedirNotificaciones()));
        acceso.addView(filaPermiso("🗂 Almacenamiento propio", "Permitido", true,
                v -> Ui.toast(this, "La app usa su almacenamiento propio, sin permiso extra")));
        acceso.addView(filaPermiso("⚙ Segundo plano",
                bateriaSinOptimizar() ? "Sin restricción" : "Restringido", bateriaSinOptimizar(),
                v -> irA("acceso-sistema")));
        acceso.addView(Ui.btn(this, "Abrir Acceso del sistema ›", true, v -> irA("acceso-sistema")));
        c.addView(Ui.tarjeta(this, acceso));
        // Temas resumen
        LinearLayout temas = Ui.col(this);
        LinearLayout filaTemas = Ui.row(this);
        filaTemas.addView(Omega.icono(this, "🎨", Omega.MAGENTA, 52));
        LinearLayout textosTemas = Ui.col(this);
        textosTemas.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosTemas.addView(Ui.tv(this, "Temas", 17, Tema.texto, true));
        textosTemas.addView(Ui.tv(this, Tema.nombreTema + " · toca un círculo o abre Temas",
                13, Tema.tenue, false));
        filaTemas.addView(textosTemas, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaTemas.addView(Ui.btn(this, "Más ›", false, v -> irA("temas")));
        temas.addView(filaTemas);
        LinearLayout circulos = Ui.row(this);
        for (int i = 0; i < Math.min(4, Tema.TEMAS.length); i++) {
            final int idx = i;
            LinearLayout celda = Ui.col(this);
            celda.setGravity(Gravity.CENTER_HORIZONTAL);
            View circulo = new View(this);
            GradientDrawable gdCir = new GradientDrawable();
            gdCir.setShape(GradientDrawable.OVAL);
            gdCir.setColor(colorTema(idx));
            if (idx == Tema.indiceTema) gdCir.setStroke(Ui.dp(this, 3), Omega.CIAN);
            circulo.setBackground(gdCir);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
            p.setMargins(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 2));
            circulo.setLayoutParams(p);
            circulo.setOnClickListener(v -> { Prefs.putInt("tema", idx); refrescar(); });
            celda.addView(circulo);
            celda.addView(Ui.tv(this, (idx == Tema.indiceTema ? "✓ " : "") + Tema.TEMAS[idx],
                    12, Tema.tenue, false));
            circulos.addView(celda);
        }
        temas.addView(circulos);
        c.addView(Ui.tarjeta(this, temas));
        // Enlaces a pantallas 13/14/15
        c.addView(filaEnlace("∞", "Servidor híbrido", nombreHibrido(Prefs.get("hibrido", "freellmapi")),
                "hibrido"));
        c.addView(filaEnlace("⚡", "Acceso rápido", "Elige hasta 8 accesos de Inicio", "acceso-rapido"));
        c.addView(filaEnlace("⬇", "IA local", modelosLocales().length() + " modelo(s) instalado(s)", "ia-local"));
        c.addView(filaEnlace("ℹ", "Acerca de la aplicación",
                "FreeLLMAPI v1.3.6 Alfa · © 2026 Dujani · licencias y actualizaciones",
                "acerca"));
        c.addView(Actualizador.crearTarjetaRepo(this));
        return Ui.scroll(this, c);
    }

    private View filaPermiso(String nombre, String estado, boolean ok, View.OnClickListener accion) {
        LinearLayout fila = Ui.row(this);
        fila.addView(Ui.tv(this, nombre, 15, Tema.texto, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(Omega.chipEstado(this, estado, ok));
        fila.addView(Ui.tv(this, "  ›", 16, Tema.tenue, true));
        fila.setOnClickListener(accion);
        fila.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        return fila;
    }

    private View filaEnlace(String glifo, String nombre, String desc, String destino) {
        LinearLayout fila = Ui.row(this);
        fila.addView(Omega.icono(this, glifo, Omega.CIAN, 48));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textos.addView(Ui.tv(this, nombre, 16, Tema.texto, true));
        textos.addView(Ui.tv(this, desc, 13, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(Ui.tv(this, "›", 20, Tema.tenue, true));
        View tarjeta = Ui.tarjeta(this, fila);
        tarjeta.setOnClickListener(v -> irA(destino));
        return tarjeta;
    }

    private int colorTema(int idx) {
        int[] colores = {0xFF00E5FF, 0xFF10D98A, 0xFFFF3B30, 0xFF8B5CF6, 0xFFD4AF37, 0xFF0284C7};
        return colores[Math.max(0, Math.min(idx, colores.length - 1))];
    }

    private String descTema(int idx) {
        String[] desc = {"Cristal oscuro cian violeta", "Verde esmeralda cristal",
                "Plasma rojo intenso", "Aurora boreal suave", "Mármol negro y oro",
                "Hielo ártico cristalino"};
        return desc[Math.max(0, Math.min(idx, desc.length - 1))];
    }

    private void guardarCopiaAjustes() {
        new Thread(() -> {
            try {
                JSONObject o = new JSONObject();
                String[] clavesTexto = {"temaNombre", "hibrido", "accesoSistema", "rutaAcceso"};
                for (String k : clavesTexto) o.put(k, Prefs.get(k, ""));
                String[] clavesEnteras = {"tema", "acento", "acentoCustom", "fondo", "fondoCustom",
                        "relieve", "esquinas", "texto", "densidad", "barra", "fondoPantalla"};
                for (String k : clavesEnteras) o.put(k, Prefs.getInt(k, -1));
                o.put("accesoRapido", Prefs.getArr("accesoRapido"));
                File destino = new File(getFilesDir(), "copia-ajustes.json");
                try (FileOutputStream out = new FileOutputStream(destino)) {
                    out.write(o.toString().getBytes("UTF-8"));
                }
                handler.post(() -> { Ui.toast(this, "Copia guardada sin claves"); irA("ajustes"); });
            } catch (Exception e) {
                handler.post(() -> Ui.toast(this, "No se pudo guardar: " + e.getMessage()));
            }
        }).start();
    }

    private void restaurarCopiaAjustes() {
        File copia = new File(getFilesDir(), "copia-ajustes.json");
        if (!copia.exists()) { Ui.toast(this, "No hay copia guardada"); return; }
        new Thread(() -> {
            try {
                byte[] datos = new byte[(int) copia.length()];
                try (InputStream in = new java.io.FileInputStream(copia)) {
                    int total = 0, leidos;
                    while (total < datos.length
                            && (leidos = in.read(datos, total, datos.length - total)) > 0) {
                        total += leidos;
                    }
                    if (total == 0) throw new Exception("copia vacía");
                }
                JSONObject o = new JSONObject(new String(datos, "UTF-8"));
                String[] clavesTexto = {"hibrido", "accesoSistema", "rutaAcceso"};
                for (String k : clavesTexto)
                    if (!o.optString(k).isEmpty()) Prefs.put(k, o.optString(k));
                String[] clavesEnteras = {"tema", "acento", "acentoCustom", "fondo", "fondoCustom",
                        "relieve", "esquinas", "texto", "densidad", "barra", "fondoPantalla"};
                for (String k : clavesEnteras)
                    if (o.has(k) && o.optInt(k, -1) >= 0) Prefs.putInt(k, o.optInt(k));
                JSONArray accesos = o.optJSONArray("accesoRapido");
                if (accesos != null) Prefs.putArr("accesoRapido", accesos);
                handler.post(() -> { Ui.toast(this, "Copia restaurada"); refrescar(); });
            } catch (Exception e) {
                handler.post(() -> Ui.toast(this, "No se pudo restaurar: " + e.getMessage()));
            }
        }).start();
    }

    // ---------------- TEMAS (11) ----------------
    private View vistaTemasPantalla() {
        LinearLayout c = Ui.col(this);
        c.addView(cabeceraGrande("🎨", Omega.MAGENTA, "TEMAS",
                "Elige y personaliza tu estilo · se aplica al instante en toda la app",
                Omega.chipEstado(this, Tema.TEMAS.length + " temas", true)));
        c.addView(Omega.seccion(this, "Tema", Tema.nombreTema + " activo", null));
        LinearLayout filaActual = null;
        for (int i = 0; i < Tema.TEMAS.length; i++) {
            if (i % 3 == 0) {
                filaActual = Ui.row(this);
                filaActual.setGravity(Gravity.TOP);
                filaActual.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
                c.addView(filaActual);
            }
            final int idx = i;
            LinearLayout col = Ui.col(this);
            View vistaPrevia = new View(this);
            vistaPrevia.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFF05070D, colorTema(idx), 0xFF0B0620}));
            LinearLayout.LayoutParams pv = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 30));
            pv.setMargins(0, 0, 0, Ui.dp(this, 8));
            vistaPrevia.setLayoutParams(pv);
            col.addView(vistaPrevia);
            col.addView(Ui.tv(this, Tema.TEMAS[idx], 14, Tema.texto, true));
            col.addView(Ui.tv(this, descTema(idx), 11, Tema.tenue, false));
            if (idx == Tema.indiceTema) col.addView(Omega.chipEstado(this, "✓ Activo", true));
            View tarjeta = Ui.tarjeta(this, col);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
            tarjeta.setLayoutParams(lp);
            tarjeta.setOnClickListener(v -> { Prefs.putInt("tema", idx); refrescar(); });
            filaActual.addView(tarjeta);
        }
        // Vista previa con colores actuales
        LinearLayout previa = Ui.col(this);
        previa.addView(Ui.tv(this, "👁 Vista previa", 16, Tema.texto, true));
        View barraPrevia = new View(this);
        barraPrevia.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF0284C7, Tema.acento, Omega.VIOLETA}));
        barraPrevia.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 22)));
        previa.addView(barraPrevia);
        previa.addView(Ui.tv(this, "Así se verá tu app · " + Tema.nombreTema, 13, Tema.tenue, false));
        previa.addView(Ui.btn(this, "Botón de ejemplo", true, v -> Ui.toast(this, "Vista previa del tema actual")));
        c.addView(Ui.tarjeta(this, previa));
        c.addView(Ui.tarjeta(this, vistaTemasControles()));
        LinearLayout aplicar = Ui.col(this);
        aplicar.setGravity(Gravity.CENTER_HORIZONTAL);
        aplicar.addView(Ui.btn(this, "✓ Aplicar tema", true, v -> {
            refrescar();
            Ui.toast(this, "Tema aplicado en toda la app");
        }));
        aplicar.addView(Ui.tv(this, "Se aplicará al instante en toda la app", 12, Tema.tenue, false));
        c.addView(aplicar);
        return Ui.scroll(this, c);
    }

    private View vistaTemasControles() {
        LinearLayout col = Ui.col(this);
        col.addView(Ui.tv(this, "Color de acento", 16, Tema.texto, true));
        col.addView(filaColores(Tema.ACENTOS, Tema.ACENTO_NOMBRES, "acento", "acentoCustom"));
        col.addView(Ui.tv(this, "Color de fondo · " + Tema.FONDOS.length + " colores", 16, Tema.texto, true));
        col.addView(filaColores(Tema.FONDOS, Tema.FONDO_NOMBRES, "fondo", "fondoCustom"));
        col.addView(Ui.tv(this, "Personalizar colores", 16, Tema.texto, true));
        col.addView(Ui.tv(this, "en acento y fondo", 12, Tema.tenue, false));
        col.addView(filaColorPersonalizado("Acento personalizado", Tema.acento, "acentoCustom"));
        col.addView(filaColorPersonalizado("Fondo personalizado", Tema.fondo, "fondoCustom"));
        col.addView(segmentos("Relieve · efecto cristal 3D", "relieve",
                new String[]{"Plano", "Suave", "Medio", "Fuerte"}));
        col.addView(segmentos("Esquinas · radio de borde", "esquinas",
                new String[]{"Rectas", "Suaves", "Redondas", "Muy red."}));
        col.addView(segmentos("Texto · tamaño", "texto",
                new String[]{"Pequeño", "Normal", "Grande", "Muy grande"}));
        col.addView(segmentos("Densidad · espaciado", "densidad",
                new String[]{"Compacta", "Normal", "Amplia"}));
        col.addView(segmentos("Barra inferior · fondo", "barra",
                new String[]{"Sólida", "Cristal", "Mínima"}));
        col.addView(Ui.tv(this, "Degradado", 14, Tema.texto, true));
        col.addView(Omega.proximamente(this));
        col.addView(segmentos("Fondo de pantalla", "fondoPantalla",
                new String[]{"Liso", "Degradado", "Textura"}));
        return col;
    }

    private View filaColorPersonalizado(String nombre, int colorActual, String claveCustom) {
        LinearLayout fila = Ui.row(this);
        View circulo = new View(this);
        circulo.setBackgroundColor(colorActual);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
        p.setMargins(0, Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        circulo.setLayoutParams(p);
        fila.addView(circulo);
        LinearLayout textos = Ui.col(this);
        textos.addView(Ui.tv(this, nombre, 14, Tema.texto, true));
        textos.addView(Ui.tv(this, String.format(Locale.US, "#%06X", colorActual & 0xFFFFFF),
                13, Omega.CIAN, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(Ui.btn(this, "Elegir", false, v -> dialogoColorPersonalizado(claveCustom)));
        return fila;
    }

    private View segmentos(String titulo, String clave, String[] opciones) {
        LinearLayout col = Ui.col(this);
        col.addView(Ui.tv(this, titulo, 14, Tema.texto, true));
        int actual = Prefs.getInt(clave, 1);
        if (actual < 0 || actual >= opciones.length) actual = 0;
        col.addView(filaChips(opciones, actual, i -> { Prefs.putInt(clave, i); refrescar(); }));
        return col;
    }

    private View filaColores(int[] colores, String[] nombres, String clave, String claveCustom) {
        LinearLayout fila = Ui.row(this);
        for (int i = 0; i < colores.length; i++) {
            final int idx = i;
            LinearLayout celda = Ui.col(this);
            celda.setGravity(Gravity.CENTER_HORIZONTAL);
            View cuadrito = new View(this);
            GradientDrawable gdC = new GradientDrawable();
            gdC.setShape(GradientDrawable.OVAL);
            gdC.setColor(colores[i]);
            if (Prefs.getInt(clave, -1) == i) gdC.setStroke(Ui.dp(this, 3), Omega.CIAN);
            cuadrito.setBackground(gdC);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34));
            p.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 2));
            cuadrito.setLayoutParams(p);
            cuadrito.setOnClickListener(v -> { Prefs.putInt(clave, idx); Prefs.putInt(claveCustom, 0); refrescar(); });
            celda.addView(circuloConEtiqueta(cuadrito, (Prefs.getInt(clave, -1) == i ? "✓ " : "") + nombres[i]));
            fila.addView(celda);
        }
        LinearLayout celda = Ui.col(this);
        celda.setGravity(Gravity.CENTER_HORIZONTAL);
        View cuadrito = new View(this);
        cuadrito.setBackground(Tema.chip(true));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34));
        p.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 2));
        cuadrito.setLayoutParams(p);
        cuadrito.setOnClickListener(v -> dialogoColorPersonalizado(claveCustom));
        celda.addView(circuloConEtiqueta(cuadrito, "Personalizar colores"));
        fila.addView(celda);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.addView(fila);
        return hs;
    }

    private View circuloConEtiqueta(View cuadrito, String etiqueta) {
        LinearLayout celda = Ui.col(this);
        celda.setGravity(Gravity.CENTER_HORIZONTAL);
        celda.addView(cuadrito);
        TextView t = Ui.tv(this, etiqueta, 10, Tema.tenue, false);
        t.setGravity(Gravity.CENTER);
        celda.addView(t);
        return celda;
    }

    private void dialogoColorPersonalizado(String claveCustom) {
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        android.widget.EditText entrada = Ui.input(this, "#RRGGBB", false);
        col.addView(Ui.tv(this, "Escribe el color en hexadecimal, por ejemplo #00C853", 13, Tema.tenue, false));
        col.addView(entrada);
        new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Personalizar colores").setView(col)
                .setPositiveButton("Aplicar", (d, w) -> {
                    try {
                        int color = Color.parseColor(entrada.getText().toString().trim());
                        Prefs.putInt(claveCustom, color);
                        refrescar();
                    } catch (Exception e) {
                        Ui.toast(this, "Color no válido, usa #RRGGBB");
                    }
                })
                .setNegativeButton("Cancelar", null).show();
    }

    // ---------------- ACCESO DEL SISTEMA (12) ----------------
    private View vistaAccesoSistemaPantalla() {
        LinearLayout c = Ui.col(this);
        c.addView(cabeceraGrande("🛡", Omega.CIAN, "ACCESO DEL SISTEMA",
                "Elige cómo FreeLLMAPI accede al sistema para funciones avanzadas.",
                Omega.chipEstado(this, Prefs.get("accesoSistema", "ninguno").toUpperCase(Locale.US), true)));
        String actual = Prefs.get("accesoSistema", "ninguno");
        c.addView(tarjetaAccesoSistema("👑", "Root",
                "Acceso total al sistema mediante Magisk / KernelSU. Ideal para control completo.",
                "root", actual, false));
        c.addView(tarjetaAccesoSistema("🛡", "Shizuku",
                "Usa la API de Shizuku para permisos elevados sin root. Más seguro y compatible.",
                "shizuku", actual, true));
        c.addView(tarjetaAccesoSistema("📱", "Sin root ni Shizuku",
                "Modo básico. Solo funciones estándar de Android, sin privilegios especiales.",
                "ninguno", actual, false));
        boolean deteccionAuto = Prefs.getBool("deteccionAccesoAuto", true);
        TextView notaDet = Ui.tv(this, deteccionAuto ? "● Detección automática activada"
                : "○ Detección automática desactivada", 13, Omega.CIAN, true);
        notaDet.setGravity(Gravity.END);
        notaDet.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
        c.addView(notaDet);
        c.addView(Ui.tv(this, "Root da uid 0 si el teléfono está rooteado. Shizuku da shell uid 2000, sin root ni red cruda completa. Sin acceso, identidad de app. La detección es honesta: si no está disponible, las funciones que lo necesitan mostrarán el motivo.",
                12, Tema.tenue, false));
        // Identidad UID real
        c.addView(Omega.seccion(this, "Identidad UID", "VER", v -> irA("acceso-sistema")));
        LinearLayout colUid = Ui.col(this);
        int uid = android.os.Process.myUid();
        String usuario = "u0_a" + (uid % 100000);
        String androidId = android.provider.Settings.Secure.getString(
                getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
        LinearLayout filaUid = Ui.row(this);
        filaUid.addView(Omega.icono(this, "uid", Omega.CIAN, 52));
        LinearLayout textosUid = Ui.col(this);
        textosUid.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosUid.addView(Ui.tv(this, "UID actual", 13, Tema.tenue, false));
        textosUid.addView(Ui.tv(this, usuario + "  ·  uid " + uid, 18, Tema.texto, true));
        filaUid.addView(textosUid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaUid.addView(Ui.btn(this, "Copiar", false, v -> copiar(usuario + " uid=" + uid
                + " androidId=" + (androidId == null ? "—" : androidId))));
        colUid.addView(filaUid);
        LinearLayout filaDatos = Ui.row(this);
        filaDatos.addView(statMini("Usuario", "app_user"), peso());
        filaDatos.addView(statMini("Grupo", "gid " + android.system.Os.getgid()), peso());
        filaDatos.addView(statMini("Android ID", androidId == null || androidId.length() < 4
                ? "—" : "••••" + androidId.substring(androidId.length() - 4)), peso());
        colUid.addView(filaDatos);
        c.addView(Ui.tarjeta(this, colUid));
        // Filas de capacidades
        LinearLayout capacidades = Ui.col(this);
        capacidades.addView(filaCapacidad(">_", "Terminal",
                "Prueba shell, comandos y permisos de ejecución", "Disponible", true,
                v -> irA("terminal"), false));
        String ip = ipLocal();
        capacidades.addView(filaCapacidad("🌐", "Red",
                "ConnectivityManager · " + (ip != null ? "IP local " + ip : "sin IP local detectada"),
                ip != null ? "Conectada" : "Sin red local", ip != null, v -> irA("auditoria"), false));
        capacidades.addView(filaCapacidad("📷", "Captura",
                "Permiso de captura de pantalla y grabación", "Requiere permiso", false,
                v -> Ui.toast(this, "PRÓXIMAMENTE: captura MediaProjection sin conectar"), true));
        capacidades.addView(filaCapacidad("🛡", "Riesgo y detección automática",
                "Analiza root, hooks, emulador y entorno", "Escaneo auto", deteccionAuto,
                v -> irA("acceso-sistema"), false));
        c.addView(Ui.tarjeta(this, capacidades));
        // Nivel de riesgo con detecciones reales
        boolean root = rootDetectado();
        boolean emulador = esEmulador();
        boolean hook = hookDetectado();
        int factores = (root ? 1 : 0) + (emulador ? 1 : 0) + (hook ? 1 : 0);
        String nivel = factores == 0 ? "BAJO" : factores == 1 ? "MEDIO" : "ALTO";
        LinearLayout colRiesgo = Ui.col(this);
        LinearLayout filaRiesgo = Ui.row(this);
        Omega.Medidor med = new Omega.Medidor(this, factores * 33, "Riesgo", nivel);
        med.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 110), Ui.dp(this, 110)));
        filaRiesgo.addView(med);
        LinearLayout textosRiesgo = Ui.col(this);
        textosRiesgo.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosRiesgo.addView(Ui.tv(this, "Nivel de riesgo", 17, Tema.texto, true));
        textosRiesgo.addView(Ui.tv(this, factores == 0
                ? "Entorno seguro para el modo actual."
                : "Revisa los factores detectados antes de funciones avanzadas.", 13, Tema.tenue, false));
        textosRiesgo.addView(Ui.tv(this, "✓ Root detectado: " + (root ? "posible (su/Magisk)" : "No detectado"),
                13, Tema.texto, false));
        textosRiesgo.addView(Ui.tv(this, "✓ Emulador: " + (emulador ? "detectado" : "No detectado"),
                13, Tema.texto, false));
        textosRiesgo.addView(Ui.tv(this, "✓ Hook / Xposed: " + (hook ? "paquete detectado" : "No detectado"),
                13, Tema.texto, false));
        textosRiesgo.addView(Ui.tv(this, "✓ Shizuku: " + (instalado("moe.shizuku.privileged.api")
                ? "instalado" : "No instalado"), 13, Tema.texto, false));
        filaRiesgo.addView(textosRiesgo,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        colRiesgo.addView(filaRiesgo);
        LinearLayout filaAuto = Ui.row(this);
        LinearLayout textosAuto = Ui.col(this);
        textosAuto.addView(Ui.tv(this, "Detección automática", 15, Tema.texto, true));
        textosAuto.addView(Ui.tv(this, "Vuelve a escanear al cambiar de modo", 12, Tema.tenue, false));
        filaAuto.addView(textosAuto, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaAuto.addView(Ui.btn(this, deteccionAuto ? "● ACTIVA" : "○ INACTIVA", deteccionAuto, v -> {
            Prefs.putBool("deteccionAccesoAuto", !Prefs.getBool("deteccionAccesoAuto", true));
            irA("acceso-sistema");
        }));
        colRiesgo.addView(filaAuto);
        c.addView(Ui.tarjeta(this, colRiesgo));
        return Ui.scroll(this, c);
    }

    private View tarjetaAccesoSistema(String glifo, String nombre, String desc,
                                      String valor, String actual, boolean pendiente) {
        boolean seleccionado = valor.equals(actual);
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.addView(Omega.icono(this, glifo, seleccionado ? Omega.CIAN : Omega.VIOLETA, 56));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 12), 0, 0, 0);
        LinearLayout filaNombre = Ui.row(this);
        filaNombre.addView(Ui.tv(this, nombre, 18, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (seleccionado) filaNombre.addView(Omega.chipEstado(this, "ACTIVO", true));
        col.addView(filaNombre);
        if (pendiente) col.addView(Omega.proximamente(this));
        col.addView(Ui.tv(this, desc, 13, Tema.tenue, false));
        if (pendiente) col.addView(Ui.tv(this,
                "La invocación de Shizuku desde el sandbox aún no está conectada: falta integrar la API de Shizuku. La detección sí es honesta.",
                12, Tema.tenue, false));
        col.addView(Ui.tv(this, seleccionado ? "✓ Seleccionado" : "○ Toca para seleccionar",
                13, seleccionado ? Tema.exito : Tema.tenue, true));
        fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        View tarjeta = Ui.tarjeta(this, fila);
        tarjeta.setOnClickListener(v -> {
            if ("root".equals(valor) && !rootDetectado()) {
                Ui.toast(this, "Root no detectado en este teléfono: no se marca ACTIVO sin evidencia");
                return;
            }
            if ("shizuku".equals(valor) && !instalado("moe.shizuku.privileged.api")) {
                Ui.toast(this, "Shizuku no instalado: no se marca ACTIVO sin evidencia");
                return;
            }
            Prefs.put("accesoSistema", valor);
            if (Prefs.getBool("deteccionAccesoAuto", true))
                Ui.toast(this, "Modo " + nombre + " · " + detectarAcceso());
            refrescar();
        });
        return tarjeta;
    }

    private View filaCapacidad(String glifo, String nombre, String desc, String estado,
                               boolean ok, View.OnClickListener accion, boolean pendiente) {
        LinearLayout fila = Ui.row(this);
        fila.addView(Omega.icono(this, glifo, Omega.CIAN, 44));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 12), 0, 0, 0);
        col.addView(Ui.tv(this, nombre, 15, Tema.texto, true));
        if (pendiente) col.addView(Omega.proximamente(this));
        col.addView(Ui.tv(this, desc, 12, Tema.tenue, false));
        fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(Omega.chipEstado(this, estado, ok));
        fila.addView(Ui.tv(this, "  ›", 16, Tema.tenue, true));
        fila.setOnClickListener(accion);
        fila.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        return fila;
    }

    private boolean rootDetectado() {
        return new File("/system/bin/su").exists() || new File("/system/xbin/su").exists()
                || instalado("com.topjohnwu.magisk");
    }

    private boolean esEmulador() {
        String f = (Build.FINGERPRINT + " " + Build.MODEL + " " + Build.PRODUCT)
                .toLowerCase(Locale.US);
        return f.contains("generic") || f.contains("emulator") || f.contains("sdk_gphone")
                || f.contains("ranchu");
    }

    private boolean hookDetectado() {
        return instalado("de.robv.android.xposed.installer")
                || instalado("org.lsposed.manager") || instalado("io.github.lsposed.manager");
    }

    private String detectarAcceso() {
        return "Detectado: " + (rootDetectado() ? "posible root" : "sin root detectado")
                + " · " + (instalado("moe.shizuku.privileged.api")
                ? "Shizuku instalado" : "Shizuku no instalado");
    }

    // ---------------- SERVIDOR HÍBRIDO (13) ----------------
    private View vistaHibrido() {
        LinearLayout c = Ui.col(this);
        String hibrido = Prefs.get("hibrido", "freellmapi");
        c.addView(cabeceraGrande("∞", Omega.CIAN, "SERVIDOR HÍBRIDO",
                "Combina FreeLLMAPI, API online e IA local Android",
                Omega.chipEstado(this, motorActivo() ? "Online" : MotorService.estado, motorActivo())));
        LinearLayout colEstado = Ui.col(this);
        LinearLayout filaEstado = Ui.row(this);
        filaEstado.addView(Ui.tv(this, motorActivo() ? "● Online" : "○ " + MotorService.estado,
                22, motorActivo() ? Tema.exito : Tema.tenue, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaEstado.addView(Omega.chipEstado(this, "FreeLLMAPI " + nombreHibrido(hibrido), motorActivo()));
        colEstado.addView(filaEstado);
        colEstado.addView(Ui.tv(this, "Servidor híbrido " + (motorActivo() ? "activo" : "detenido")
                + " · 🤖 Android · v1.3.6 Alfa", 13, Tema.tenue, false));
        LinearLayout stats = Ui.row(this);
        TextView tLatencia = statMini("LATENCIA", "—");
        TextView tPeticiones = statMini("PETICIONES", "—");
        TextView tExito = statMini("ÉXITO", "—");
        stats.addView(tLatencia, peso()); stats.addView(tPeticiones, peso()); stats.addView(tExito, peso());
        stats.addView(statMini("CLAVES ACTIVAS", String.valueOf(clavesOnline())), peso());
        colEstado.addView(stats);
        LinearLayout filaEnd = Ui.row(this);
        filaEnd.addView(Ui.tv(this, "🔗 http://127.0.0.1:3001/v1", 14, Omega.CIAN, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaEnd.addView(Ui.btn(this, "Copiar", false, v -> copiar("http://127.0.0.1:3001/v1")));
        colEstado.addView(filaEnd);
        c.addView(Ui.tarjeta(this, colEstado));
        // Combinaciones: interruptores por origen
        c.addView(Omega.seccion(this, "Combinaciones", "Ver todas ›", v -> dialogoHibrido()));
        c.addView(Ui.subtitulo(this, "Activa al menos un origen; el modo se guarda al instante."));
        c.addView(tarjetaOrigen("🤖", "FreeLLMAPI", "Android · Principal · router del repositorio",
                "freellmapi", hibrido, motorActivo()));
        c.addView(tarjetaOrigen("🌐", "API online", "Android · Secundario (respaldo) · claves de proveedor",
                "online", hibrido, clavesOnline() > 0));
        java.util.Set<String> provs = new java.util.TreeSet<>();
        for (int i = 0; i < clavesCache.length(); i++) {
            JSONObject k = clavesCache.optJSONObject(i);
            if (k != null && !k.optString("platform").isEmpty()) provs.add(k.optString("platform"));
        }
        if (!provs.isEmpty()) {
            LinearLayout filaProv = Ui.row(this);
            filaProv.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 6));
            int np = 0;
            for (String pr : provs) {
                if (np++ >= 4) break;
                filaProv.addView(Omega.chipEstado(this, pr, true));
            }
            if (provs.size() > 4) filaProv.addView(Omega.chipEstado(this,
                    "+" + (provs.size() - 4) + " más", true));
            c.addView(filaProv);
        }
        c.addView(tarjetaOrigen("⬇", "IA local Android", "Hugging Face GGUF · "
                + modelosLocales().length() + " modelo(s) instalado(s)",
                "android", hibrido, modelosLocales().length() > 0));
        c.addView(Ui.btn(this, "Cambiar combinación", false, v -> dialogoHibrido()));
        // Agentes activos por origen (conteo real de la lista de agentes)
        LinearLayout colAgentes = Ui.col(this);
        int totalActivos = 0;
        String[][] origenes = {{"Android local", "android"}, {"FreeLLMAPI", "freellmapi"},
                {"API online", "online"}};
        int[] conteos = new int[origenes.length];
        for (int i = 0; i < origenes.length; i++) {
            for (String[] a : AGENTES)
                if (a[2].equals(origenes[i][1]) && origenActivo(a[2], hibrido)) conteos[i]++;
            totalActivos += conteos[i];
        }
        LinearLayout filaAg = Ui.row(this);
        filaAg.addView(Ui.tv(this, "Agentes activos por origen", 16, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaAg.addView(Omega.chipEstado(this, "Total " + totalActivos, totalActivos > 0));
        colAgentes.addView(filaAg);
        for (int i = 0; i < origenes.length; i++) {
            colAgentes.addView(Ui.tv(this, origenes[i][0] + " · " + conteos[i], 13, Tema.texto, false));
            colAgentes.addView(barraProgreso(AGENTES.length > 0
                    ? conteos[i] * 100 / AGENTES.length : 0));
        }
        c.addView(Ui.tarjeta(this, colAgentes));
        // Pestañas Familia / Endpoints / Proveedores
        String[] pestanas = {"Familia", "Endpoints", "Proveedores"};
        int selPestana = Math.max(0, java.util.Arrays.asList(pestanas).indexOf(pestanaHibrido));
        c.addView(filaChips(pestanas, selPestana, i -> { pestanaHibrido = pestanas[i]; irA("hibrido"); }));
        LinearLayout contenidoPestana = Ui.col(this);
        c.addView(contenidoPestana);
        pintarPestanaHibrido(contenidoPestana);
        if (motorActivo()) {
            medirPing(tLatencia, "LATENCIA");
            Api.analitica(new Api.JCb() {
                public void ok(JSONObject o) {
                    setStat(tPeticiones, "PETICIONES",
                            o.has("totalRequests") ? fmtNum(o.optLong("totalRequests")) : "—");
                    setStat(tExito, "ÉXITO", o.has("successRate")
                            ? Math.round(o.optDouble("successRate") * 100) + " %" : "—");
                }
                public void err(String m) { }
            });
            Api.modelos(new Api.ACb() {
                public void ok(JSONArray a) { modelosCache = a; pintarPestanaHibrido(contenidoPestana); }
                public void err(String m) { }
            });
            Api.claves(new Api.ACb() {
                public void ok(JSONArray a) { clavesCache = a; pintarPestanaHibrido(contenidoPestana); }
                public void err(String m) { }
            });
        }
        return Ui.scroll(this, c);
    }

    private View tarjetaOrigen(String glifo, String nombre, String desc, String origen,
                               String hibrido, boolean disponible) {
        boolean activo = origenActivo(origen, hibrido);
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.addView(Omega.icono(this, glifo, activo ? Omega.CIAN : Omega.VIOLETA, 52));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 12), 0, 0, 0);
        LinearLayout filaNombre = Ui.row(this);
        filaNombre.addView(Ui.tv(this, nombre, 16, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaNombre.addView(Omega.chipEstado(this, disponible ? "Online" : "Sin datos", disponible));
        col.addView(filaNombre);
        if ("android".equals(origen)) col.addView(Omega.proximamente(this));
        col.addView(Ui.tv(this, desc, 13, Tema.tenue, false));
        col.addView(Ui.btn(this, activo ? "● ACTIVO" : "○ INACTIVO", activo,
                v -> alternarOrigen(origen)));
        fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return Ui.tarjeta(this, fila);
    }

    private void alternarOrigen(String origen) {
        String hibrido = Prefs.get("hibrido", "freellmapi");
        java.util.Set<String> activos = new java.util.HashSet<>();
        if (hibrido.equals("los-tres")) {
            activos.add("freellmapi"); activos.add("online"); activos.add("android");
        } else {
            for (String parte : hibrido.split("\\+")) activos.add(parte);
        }
        if (activos.contains(origen)) {
            if (activos.size() == 1) {
                Ui.toast(this, "Deja al menos un origen activo");
                return;
            }
            activos.remove(origen);
        } else {
            activos.add(origen);
        }
        String nuevo;
        if (activos.size() == 3) nuevo = "los-tres";
        else {
            StringBuilder sb = new StringBuilder();
            for (String o : new String[]{"freellmapi", "online", "android"}) {
                if (!activos.contains(o)) continue;
                if (sb.length() > 0) sb.append("+");
                sb.append(o);
            }
            nuevo = sb.toString();
        }
        Prefs.put("hibrido", nuevo);
        Ui.toast(this, "Servidor híbrido: " + nombreHibrido(nuevo));
        irA("hibrido");
    }

    private void pintarPestanaHibrido(LinearLayout contenido) {
        contenido.removeAllViews();
        if ("Endpoints".equals(pestanaHibrido)) {
            String[][] endpoints = {
                    {"/v1/chat/completions", "POST"}, {"/v1/models", "GET"},
                    {"/v1/embeddings", "POST"}, {"/v1/images/generations", "POST"},
                    {"/v1/audio/speech", "POST"}, {"/v1/search", "POST"}};
            for (String[] e : endpoints) {
                LinearLayout fila = Ui.row(this);
                fila.addView(Omega.icono(this, "</>", Omega.CIAN, 44));
                LinearLayout col = Ui.col(this);
                col.setPadding(Ui.dp(this, 12), 0, 0, 0);
                col.addView(Ui.tv(this, e[0], 15, Tema.texto, true));
                col.addView(Ui.tv(this, e[1] + " · " + (motorActivo() ? "motor activo" : MotorService.estado),
                        12, Tema.tenue, false));
                fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                fila.addView(Omega.chipEstado(this, motorActivo() ? "Activo" : "Detenido", motorActivo()));
                contenido.addView(Ui.tarjeta(this, fila));
            }
            contenido.addView(Ui.btn(this, "Probar /api/ping", true, v -> probarPing()));
        } else if ("Proveedores".equals(pestanaHibrido)) {
            java.util.Map<String, Integer> porProveedor = new java.util.TreeMap<>();
            for (int i = 0; i < clavesCache.length(); i++) {
                JSONObject k = clavesCache.optJSONObject(i);
                if (k == null) continue;
                String p = k.optString("platform");
                porProveedor.put(p, porProveedor.containsKey(p) ? porProveedor.get(p) + 1 : 1);
            }
            LinearLayout col = Ui.col(this);
            col.addView(Ui.tv(this, "Proveedores · " + porProveedor.size() + " conectado(s)",
                    16, Tema.texto, true));
            if (porProveedor.isEmpty()) {
                col.addView(Ui.tv(this, motorActivo()
                        ? "Sin claves de proveedor todavía"
                        : "Inicia el motor para ver proveedores reales", 13, Tema.tenue, false));
            } else {
                for (java.util.Map.Entry<String, Integer> e : porProveedor.entrySet()) {
                    LinearLayout fila = Ui.row(this);
                    fila.addView(Omega.icono(this, inicial(e.getKey()), Omega.CIAN, 40));
                    fila.addView(Ui.tv(this, "  " + nombreProveedor(e.getKey()), 15, Tema.texto, true),
                            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                    fila.addView(Omega.chipEstado(this, e.getValue() + " clave(s)", true));
                    fila.setOnClickListener(v -> irA("claves"));
                    col.addView(fila);
                }
            }
            col.addView(Ui.btn(this, "Añadir clave", true, v -> irA("claves")));
            contenido.addView(Ui.tarjeta(this, col));
        } else {
            LinearLayout col = Ui.col(this);
            LinearLayout filaTitulo = Ui.row(this);
            filaTitulo.addView(Ui.tv(this, "Familia de modelos", 16, Tema.texto, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView verFamilia = Ui.tv(this, "Ver familia ›", 14, Omega.CIAN, true);
            verFamilia.setOnClickListener(v -> irA("modelos"));
            filaTitulo.addView(verFamilia);
            col.addView(filaTitulo);
            String[][] familias = {{"LLM", "Chat · Código", "Chat"}, {"Código", "Dev / Pro", "Código"},
                    {"Multimodal", "Visión · Audio", "Visión"}, {"Razonamiento", "Modelos que razonan", "Razonamiento"}};
            for (String[] f : familias) {
                int n = 0;
                for (int i = 0; i < modelosCache.length(); i++) {
                    JSONObject m = modelosCache.optJSONObject(i);
                    if (m != null && enFamilia(m, f[2])) n++;
                }
                LinearLayout fila = Ui.row(this);
                fila.addView(Omega.icono(this, inicial(f[0]), Omega.VIOLETA, 44));
                LinearLayout textos = Ui.col(this);
                textos.setPadding(Ui.dp(this, 12), 0, 0, 0);
                textos.addView(Ui.tv(this, f[0], 15, Tema.texto, true));
                textos.addView(Ui.tv(this, f[1], 12, Tema.tenue, false));
                fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                fila.addView(Omega.chipEstado(this, modelosCache.length() > 0
                        ? n + " modelo(s)" : "sin datos", n > 0));
                fila.setOnClickListener(v -> irA("modelos"));
                col.addView(fila);
            }
            contenido.addView(Ui.tarjeta(this, col));
        }
    }

    // ---------------- ACCESO RÁPIDO (14) ----------------
    private View vistaAccesoRapidoPantalla() {
        LinearLayout c = Ui.col(this);
        List<String> sel = seleccionAccesoRapido();
        c.addView(cabeceraGrande("⚡", Omega.CIAN, "ACCESO RÁPIDO PERSONALIZABLE",
                "Elige, añade, quita y reordena tus accesos directos. Hasta 8 en tu pantalla principal.",
                Omega.chipEstado(this, sel.size() + " / 8 ACCESOS", sel.size() < 8)));
        LinearLayout colModo = Ui.col(this);
        colModo.addView(Ui.tv(this, "Modo edición activado", 16, Tema.texto, true));
        colModo.addView(Ui.tv(this, "Toca ✕ para quitar · ↑ ↓ para reordenar"
                + (sel.size() >= 8 ? " · Límite alcanzado" : ""), 13, Tema.tenue, false));
        colModo.addView(barraProgreso(sel.size() * 100 / 8));
        c.addView(Ui.tarjeta(this, colModo));
        LinearLayout filaActual = null;
        for (int i = 0; i < sel.size(); i++) {
            if (i % 3 == 0) {
                filaActual = Ui.row(this);
                filaActual.setGravity(Gravity.TOP);
                filaActual.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
                c.addView(filaActual);
            }
            final int pos = i;
            String id = sel.get(i);
            LinearLayout col = Ui.col(this);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.addView(Omega.icono(this, glifoAcceso(id), i % 2 == 0 ? Omega.CIAN : Omega.VIOLETA, 54));
            TextView nombre = Ui.tv(this, nombreAcceso(id), 15, Tema.texto, true);
            nombre.setGravity(Gravity.CENTER);
            col.addView(nombre);
            TextView desc = Ui.tv(this, descAcceso(id), 11, Tema.tenue, false);
            desc.setGravity(Gravity.CENTER);
            col.addView(desc);
            col.addView(Omega.chipEstado(this, String.valueOf(pos + 1), true));
            col.addView(Ui.filaBotones(this,
                    Ui.btn(this, "✕", false, v -> {
                        List<String> nueva = seleccionAccesoRapido();
                        nueva.remove(pos);
                        guardarAccesoRapido(nueva);
                        irA("acceso-rapido");
                    }),
                    Ui.btn(this, "↑", false, v -> moverAcceso(pos, -1)),
                    Ui.btn(this, "↓", false, v -> moverAcceso(pos, 1))));
            View tarjeta = Ui.tarjeta(this, col);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            tarjeta.setLayoutParams(lp);
            tarjeta.setOnClickListener(v -> irA(id));
            filaActual.addView(tarjeta);
        }
        if (sel.isEmpty()) c.addView(Ui.tarjeta(this,
                Ui.tv(this, "Sin accesos: añade el primero con «Añadir acceso»", 14, Tema.tenue, false)));
        c.addView(Ui.filaBotones(this,
                Ui.btn(this, "＋ Añadir acceso", true, v -> dialogoAnadirAcceso()),
                Ui.btn(this, "Máximo 8 accesos", false,
                        v -> Ui.toast(this, sel.size() + " de 8 accesos en uso")),
                Ui.btn(this, "Reordenar", false,
                        v -> Ui.toast(this, "Usa ↑ ↓ en cada tarjeta para reordenar"))));
        LinearLayout previa = Ui.col(this);
        previa.addView(Ui.tv(this, "👁 Vista previa · así se verá en Inicio", 15, Tema.texto, true));
        LinearLayout filaPrevia = Ui.row(this);
        for (String id : sel) {
            LinearLayout celda = Ui.col(this);
            celda.setGravity(Gravity.CENTER_HORIZONTAL);
            celda.addView(Omega.icono(this, glifoAcceso(id), Omega.CIAN, 40));
            celda.addView(Ui.tv(this, nombreAcceso(id), 10, Tema.tenue, false));
            filaPrevia.addView(celda);
        }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.addView(filaPrevia);
        previa.addView(hs);
        c.addView(Ui.tarjeta(this, previa));
        c.addView(Ui.filaBotones(this,
                Ui.btn(this, "↻ Restablecer", false, v -> new AlertDialog.Builder(this,
                        R.style.DialogoFuturista).setTitle("Restablecer acceso rápido")
                        .setMessage("Volverá a Auditoría, Terminal, Chat y Claves. Los cambios se guardan al instante.")
                        .setPositiveButton("Restablecer", (d, w) -> {
                            guardarAccesoRapido(new ArrayList<>(
                                    java.util.Arrays.asList("auditoria", "terminal", "chat", "claves")));
                            irA("acceso-rapido");
                        }).setNegativeButton("Cancelar", null).show()),
                Ui.btn(this, "✓ Guardar e ir a Inicio", true, v -> {
                    Ui.toast(this, "Accesos guardados; se aplican al instante en Inicio");
                    irA("inicio");
                })));
        c.addView(Ui.subtitulo(this, "Tus cambios se aplican al instante en la pantalla principal."));
        return Ui.scroll(this, c);
    }

    private List<String> seleccionAccesoRapido() {
        JSONArray arr = Prefs.getArr("accesoRapido");
        List<String> sel = new ArrayList<>();
        for (int i = 0; i < arr.length() && sel.size() < 8; i++) sel.add(arr.optString(i));
        if (sel.isEmpty()) {
            sel.add("auditoria"); sel.add("terminal"); sel.add("chat"); sel.add("claves");
        }
        return sel;
    }

    private void guardarAccesoRapido(List<String> sel) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < sel.size() && i < 8; i++) arr.put(sel.get(i));
        Prefs.putArr("accesoRapido", arr);
    }

    private void moverAcceso(int pos, int delta) {
        List<String> sel = seleccionAccesoRapido();
        int destino = pos + delta;
        if (destino < 0 || destino >= sel.size()) return;
        Collections.swap(sel, pos, destino);
        guardarAccesoRapido(sel);
        irA("acceso-rapido");
    }

    private void dialogoAnadirAcceso() {
        List<String> sel = seleccionAccesoRapido();
        if (sel.size() >= 8) {
            Ui.toast(this, "Límite alcanzado: máximo 8 accesos");
            return;
        }
        List<String[]> disponibles = new ArrayList<>();
        for (String[] a : ACCESOS) if (!sel.contains(a[0])) disponibles.add(a);
        if (disponibles.isEmpty()) {
            Ui.toast(this, "Ya están todos los accesos añadidos");
            return;
        }
        String[] nombres = new String[disponibles.size()];
        for (int i = 0; i < disponibles.size(); i++) nombres[i] = disponibles.get(i)[1];
        new AlertDialog.Builder(this, R.style.DialogoFuturista).setTitle("Añadir acceso · elegir de la lista")
                .setItems(nombres, (d, w) -> {
                    List<String> nueva = seleccionAccesoRapido();
                    nueva.add(disponibles.get(w)[0]);
                    guardarAccesoRapido(nueva);
                    irA("acceso-rapido");
                }).show();
    }

    private String glifoAcceso(String id) {
        switch (id) {
            case "auditoria": return "🛡";
            case "terminal": return ">_";
            case "chat": return "💬";
            case "modelos": return "▦";
            case "claves": return "🔑";
            case "multimedia": return "🎬";
            case "agentes": return "🤖";
            case "analitica": return "📊";
            case "registros": return "📄";
            case "ajustes": return "⚙";
            case "temas": return "🎨";
            case "hibrido": return "∞";
            case "acceso-sistema": return "🛡";
            case "ia-local": return "⬇";
            default: return "⚡";
        }
    }

    private String descAcceso(String id) {
        switch (id) {
            case "auditoria": return "Registros y actividad";
            case "terminal": return "Consola y comandos";
            case "chat": return "Conversación IA";
            case "modelos": return "Catálogo de LLMs";
            case "claves": return "API Keys";
            case "multimedia": return "Imágenes y audio";
            case "agentes": return "Automatización IA";
            case "analitica": return "Uso y latencia";
            case "registros": return "Motor y servidor";
            case "ajustes": return "Configuración";
            case "temas": return "Apariencia";
            case "hibrido": return "Orígenes combinados";
            case "acceso-sistema": return "Root y Shizuku";
            case "ia-local": return "GGUF sin nube";
            default: return "";
        }
    }

    // ---------------- Ayudantes OMEGA 300 (02-15) ----------------
    private interface AccionEntera { void aplicar(int indice); }

    /** Cabecera grande: icono hexagonal + título degradado + subtítulo + chip de estado. */
    private View cabeceraGrande(String glifo, int color, String titulo, String subtitulo, TextView chip) {
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 4));
        fila.addView(Omega.icono(this, glifo, color, 46));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        textos.addView(Omega.textoDegradado(this, titulo, 22));
        textos.addView(Ui.tv(this, subtitulo, 13, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (chip != null) fila.addView(chip);
        return fila;
    }

    /** Chips/filtros pulsables funcionales en fila desplazable. */
    /** Chips en filas envueltas: todo dentro de la pantalla, sin salirse ni cortarse. */
    private View filaChipsEnvuelta(String[] etiquetas, int seleccionado, AccionEntera accion) {
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        List<Button> botones = new ArrayList<>();
        LinearLayout fila = null;
        for (int i = 0; i < etiquetas.length; i++) {
            if (i % 4 == 0) { fila = Ui.row(this); col.addView(fila); }
            final int idx = i;
            Button b = Ui.btn(this, etiquetas[i], idx == seleccionado, null);
            b.setTextSize(11.5f * Tema.escalaTexto);
            b.setSingleLine(true);
            b.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
            b.setOnClickListener(v -> {
                for (int j = 0; j < botones.size(); j++) {
                    botones.get(j).setBackground(Tema.boton(j == idx));
                    botones.get(j).setTextColor(j == idx ? Tema.sobreAcento : Tema.texto);
                }
                if (accion != null) accion.aplicar(idx);
            });
            botones.add(b);
            fila.addView(b, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        return col;
    }

    private View filaChips(String[] etiquetas, int seleccionado, AccionEntera accion) {
        LinearLayout fila = Ui.row(this);
        fila.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        List<Button> botones = new ArrayList<>();
        for (int i = 0; i < etiquetas.length; i++) {
            final int idx = i;
            Button b = Ui.btn(this, etiquetas[i], idx == seleccionado, null);
            b.setOnClickListener(v -> {
                for (int j = 0; j < botones.size(); j++) {
                    botones.get(j).setBackground(Tema.boton(j == idx));
                    botones.get(j).setTextColor(j == idx ? Tema.sobreAcento : Tema.texto);
                }
                if (accion != null) accion.aplicar(idx);
            });
            botones.add(b);
            fila.addView(b);
        }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(true);
        hs.setPadding(0, 0, Ui.dp(this, 18), 0);
        hs.setFadingEdgeLength(Ui.dp(this, 28));
        hs.setHorizontalFadingEdgeEnabled(true);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        hs.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        hs.addView(fila);
        return hs;
    }

    private TextView statMini(String titulo, String valor) {
        TextView t = Ui.tv(this, valor + "\n" + titulo, 12, Tema.texto, true);
        t.setMaxLines(3);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Tema.tarjeta());
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 7));
        return t;
    }

    private void setStat(TextView t, String titulo, String valor) {
        t.setText(valor + "\n" + titulo);
    }

    private View barraProgreso(int pct) {
        Omega.Barra barra = new Omega.Barra(this, pct);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 8));
        p.setMargins(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        barra.setLayoutParams(p);
        return barra;
    }

    private String fmtNum(long n) {
        return String.format(Locale.US, "%,d", n).replace(',', '.');
    }

    /** successRate del motor viene ya en % (62.5) o en fracción (0.625): normaliza 0-100. */
    static int pctNormalizado(double v) {
        double pct = v <= 1.0 ? v * 100.0 : v;
        if (Double.isNaN(pct) || pct < 0) return 0;
        return (int) Math.round(Math.min(100.0, pct));
    }

    static String fmtPct(double v) {
        double pct = v <= 1.0 ? v * 100.0 : v;
        if (Double.isNaN(pct) || pct < 0) return "sin datos";
        pct = Math.min(100.0, pct);
        return String.format(Locale.US, "%.1f %%", pct).replace('.', ',');
    }

    private String inicial(String texto) {
        if (texto == null || texto.trim().isEmpty()) return "?";
        return texto.trim().substring(0, 1).toUpperCase(Locale.US);
    }

    private String nombreProveedor(String plataforma) {
        if (plataforma == null || plataforma.isEmpty()) return "sin proveedor";
        for (int i = 0; i < Api.PROVEEDORES.length; i++)
            if (Api.PROVEEDORES[i].equals(plataforma)) return Api.PROVEEDOR_NOMBRES[i];
        return plataforma;
    }

    private String horaActual() {
        return new java.text.SimpleDateFormat("HH:mm", Locale.US).format(new java.util.Date());
    }

    private void abrirUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Ui.toast(this, "No se pudo abrir: " + e.getMessage());
        }
    }

    private void medirPing(TextView destino, String titulo) {
        new Thread(() -> {
            long inicio = System.currentTimeMillis();
            boolean ok = Api.motorActivo();
            long ms = System.currentTimeMillis() - inicio;
            handler.post(() -> setStat(destino, titulo, ok ? ms + " ms" : "sin respuesta"));
        }).start();
    }

    /** Filas [nombre, conteo] de una respuesta de analítica, ordenadas de mayor a menor. */
    private List<String[]> filasAnalitica(String cuerpo, String[] clavesNombre, String[] clavesConteo) {
        List<String[]> filas = new ArrayList<>();
        try {
            JSONArray arr = null;
            String limpio = cuerpo.trim();
            if (limpio.startsWith("[")) {
                arr = new JSONArray(limpio);
            } else {
                JSONObject o = new JSONObject(limpio);
                java.util.Iterator<String> claves = o.keys();
                while (claves.hasNext() && arr == null) {
                    Object v = o.opt(claves.next());
                    if (v instanceof JSONArray) arr = (JSONArray) v;
                }
            }
            if (arr == null) return filas;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String nombre = "";
                for (String clave : clavesNombre)
                    if (!item.optString(clave).isEmpty()) { nombre = item.optString(clave); break; }
                long conteo = -1;
                for (String clave : clavesConteo)
                    if (item.has(clave)) { conteo = item.optLong(clave); break; }
                if (!nombre.isEmpty() && conteo >= 0)
                    filas.add(new String[]{nombre, String.valueOf(conteo)});
            }
        } catch (Exception ignored) { }
        Collections.sort(filas, (a, b) -> Long.compare(
                Long.parseLong(b[1]), Long.parseLong(a[1])));
        return filas;
    }

    private void pintarBarras(LinearLayout destino, List<String[]> filas, int maximo) {
        destino.removeAllViews();
        long total = 0, mayor = 0;
        for (String[] f : filas) {
            long n = Long.parseLong(f[1]);
            total += n;
            mayor = Math.max(mayor, n);
        }
        int mostradas = 0;
        for (String[] f : filas) {
            if (mostradas++ >= maximo) break;
            long n = Long.parseLong(f[1]);
            LinearLayout fila = Ui.row(this);
            fila.addView(Omega.icono(this, inicial(f[0]), Omega.CIAN, 36));
            LinearLayout col = Ui.col(this);
            col.setPadding(Ui.dp(this, 10), 0, 0, 0);
            LinearLayout filaNombre = Ui.row(this);
            filaNombre.addView(Ui.tv(this, f[0], 14, Tema.texto, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            filaNombre.addView(Ui.tv(this, fmtNum(n)
                    + (total > 0 ? " · " + Math.round(100.0 * n / total) + " %" : ""),
                    13, Omega.CIAN, true));
            col.addView(filaNombre);
            col.addView(barraProgreso(mayor > 0 ? (int) (n * 100 / mayor) : 0));
            fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            destino.addView(fila);
        }
        if (filas.isEmpty()) destino.addView(
                Ui.tv(this, "Sin datos del motor", 13, Tema.tenue, false));
    }

    private int bateriaPorcentaje() {
        try {
            Intent estado = registerReceiver(null,
                    new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (estado == null) return -1;
            int nivel = estado.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
            int escala = estado.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1);
            if (nivel < 0 || escala <= 0) return -1;
            return Math.round(100f * nivel / escala);
        } catch (Exception e) { return -1; }
    }

    private boolean bateriaSinOptimizar() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Exception e) { return false; }
    }

    private boolean notificacionesPermitidas() {
        return Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void pedirNotificaciones() {
        if (Build.VERSION.SDK_INT >= 33 && !notificacionesPermitidas()) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        } else {
            Ui.toast(this, "Notificaciones permitidas");
        }
    }

    private String ramTotalTexto() {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return String.format(Locale.US, "%.1f GB", mi.totalMem / 1073741824.0);
        } catch (Exception e) { return "—"; }
    }

    private String espacioLibreTexto() {
        try {
            android.os.StatFs fs = new android.os.StatFs(getFilesDir().getAbsolutePath());
            return String.format(Locale.US, "%.1f GB", fs.getAvailableBytes() / 1073741824.0);
        } catch (Exception e) { return "—"; }
    }

    private String tamanoAppTexto() {
        long bytes = tamanoDirectorio(getFilesDir(), new int[]{0});
        if (bytes >= 1073741824L) return String.format(Locale.US, "%.1f GB", bytes / 1073741824.0);
        return (bytes / 1048576) + " MB";
    }

    private long tamanoDirectorio(File dir, int[] contador) {
        long total = 0;
        File[] hijos = dir.listFiles();
        if (hijos == null) return 0;
        for (File hijo : hijos) {
            if (contador[0]++ > 5000) break;
            total += hijo.isDirectory() ? tamanoDirectorio(hijo, contador) : hijo.length();
        }
        return total;
    }
}
