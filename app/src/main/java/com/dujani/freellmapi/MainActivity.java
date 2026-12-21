/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.Manifest;
import android.app.Activity;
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
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    public interface ArchivoCb { void ok(Uri uri, String nombre); }

    private FrameLayout contenido;
    private LinearLayout raiz;
    private TextView tituloVista;
    private TextView tituloGrande;
    private android.widget.ImageView iconoCabecera;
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
    private android.widget.EditText entradaDictado;
    private double[] ultimoVector;
    private double[] vectorAnterior;
    private android.widget.EditText entradaDictado;
    private double[] ultimoVector;
    private double[] vectorAnterior;
    private String modeloChat = "auto";
    private volatile boolean descargandoLocal = false;
    private volatile boolean cancelarDescarga = false;
    private String ultimoProveedorChat = "—";
    private long ultimaLatenciaChat = -1;
    private String ultimosTokensChat = "—";
    private volatile int pctDescargaLocal = 0;
    private volatile String detalleDescargaLocal = "";
    private String herramientaMulti = "Imagen";
    private boolean subMulti = false; // 021-026: subpantalla dedicada
    private String modeloMulti = "auto";
    private String tamanoImagen = "1024x1024";
    private String vozMulti = "alloy";
    private String pestanaHibrido = "Familia";

    public Context ctx() { return this; }

    /** Sección vigente (agente de pantalla / mapeo forense). */
    public String seccionActualPublica() { return seccionActual; }

    /** Vista de contenido vigente (árbol real para el agente). */
    public View vistaActualPublica() { return vistaActual; }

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
        // 120 Hz si la pantalla lo ofrece + calibración de color amplia.
        try {
            android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
            float maxHz = 60f;
            for (android.view.Display.Mode m
                    : getWindowManager().getDefaultDisplay().getSupportedModes())
                maxHz = Math.max(maxHz, m.getRefreshRate());
            if (maxHz > 60f) lp.preferredRefreshRate = maxHz;
            if (Build.VERSION.SDK_INT >= 26)
                getWindow().setColorMode(
                        android.content.pm.ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT);
            getWindow().setAttributes(lp);
        } catch (Exception ignorado) { }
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
        marco.addView(new Clon.FondoClon(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        raiz = Ui.col(this);
        // Cabecera imagen 01: logo hexagonal + FreeLLMAPI degradado + sección
        // cian debajo + campana + perfil. Sin chip extra visible.
        LinearLayout cabecera = Ui.row(this);
        cabecera.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 2));
        android.widget.ImageView iconoPrincipal = new android.widget.ImageView(this);
        iconoPrincipal.setImageResource(Clon.hayAsset(this, "asset_logo_f_hexagonal")
                ? getResources().getIdentifier("asset_logo_f_hexagonal", "drawable", getPackageName())
                : R.drawable.ic_principal);
        iconoPrincipal.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        iconoPrincipal.setContentDescription("FreeLLMAPI");
        iconoPrincipal.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.dp(this, 52), Ui.dp(this, 52)));
        // Overlay de comparación 1:1: pulsación larga en el logo.
        iconoPrincipal.setOnLongClickListener(v -> {
            android.view.ViewGroup padre = (android.view.ViewGroup) contenido.getParent();
            android.view.View existente = padre.findViewWithTag("overlay-clon");
            if (existente != null) {
                existente.setVisibility(existente.getVisibility() == View.VISIBLE
                        ? View.GONE : View.VISIBLE);
            } else {
                android.widget.ImageView ov = Clon.overlayReferencia(this, "ref_inicio.webp");
                if (ov != null) {
                    ov.setTag("overlay-clon");
                    ov.setVisibility(View.VISIBLE);
                    padre.addView(ov, new android.widget.FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
                }
            }
            return true;
        });
        iconoCabecera = iconoPrincipal;
        cabecera.addView(iconoPrincipal);
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 10), 0, 0, 0);
        tituloGrande = Omega.textoDegradado(this, "FreeLLMAPI", 27);
        textos.addView(tituloGrande);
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
        android.widget.ImageView campana = Clon.asset(this, "asset_campana", 42);
        campana.setOnClickListener(v -> irA("registros"));
        Clon.animarPresion(campana);
        cabecera.addView(campana);
        android.widget.ImageView perfil = Clon.asset(this, "asset_avatar", 46);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46));
        cp.setMargins(Ui.dp(this, 8), 0, 0, 0);
        perfil.setLayoutParams(cp);
        perfil.setOnClickListener(v -> irA("ajustes"));
        Clon.animarPresion(perfil);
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
        String[][] items = {{"inicio", "Inicio", "ic_vec_inicio"}, {"modelos", "Modelos", "ic_vec_modelos"},
                {"chat", "Chat", "ic_vec_chat"}, {"claves", "Claves", "ic_vec_claves"},
                {"mas", "Más", "ic_vec_mas"}};
        for (String[] it : items) {
            boolean activo = seccionActual.equals(it[0])
                    || ("mas".equals(it[0]) && !seccionActual.equals("inicio")
                    && !seccionActual.equals("modelos") && !seccionActual.equals("chat")
                    && !seccionActual.equals("claves"));
            Button b = Ui.btn(this, it[1], activo, v -> irA(it[0]));
            int icId = getResources().getIdentifier(it[2], "drawable", getPackageName());
            if (icId != 0) {
                android.graphics.drawable.Drawable ic = getDrawable(icId);
                if (ic != null) {
                    ic.setBounds(0, 0, Ui.dp(this, 22), Ui.dp(this, 22));
                    b.setCompoundDrawables(null, ic, null, null);
                    b.setCompoundDrawablePadding(Ui.dp(this, 2));
                }
            }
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
        // Cabecera clonación: título grande de la imagen de cada sección
        // (002 «Modelos», 004 «Claves y proveedores», 005 «Más»…);
        // Inicio conserva FreeLLMAPI. Logo llave solo en Claves (004).
        if (tituloGrande != null) {
            String grande = "inicio".equals(seccionActual) ? "FreeLLMAPI" : titulo;
            tituloGrande.setText(grande);
            tituloGrande.setTextSize(grande.length() > 14 ? 21 : 27);
            tituloGrande.post(() -> {
                float ancho = Math.max(1f, tituloGrande.getPaint()
                        .measureText(tituloGrande.getText().toString()));
                tituloGrande.getPaint().setShader(new android.graphics.LinearGradient(
                        0, 0, ancho, 0,
                        new int[]{0xFFFFFFFF, Omega.CIAN, Omega.VIOLETA},
                        new float[]{0f, 0.55f, 1f},
                        android.graphics.Shader.TileMode.CLAMP));
                tituloGrande.invalidate();
            });
        }
        if (iconoCabecera != null) {
            String logo = "claves".equals(seccionActual)
                    && Clon.hayAsset(this, "asset_clv_llave_cabecera")
                    ? "asset_clv_llave_cabecera" : "asset_logo_f_hexagonal";
            int lid = getResources().getIdentifier(logo, "drawable", getPackageName());
            if (lid != 0) iconoCabecera.setImageResource(lid);
        }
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
        String claveDialogo = seccion.startsWith("dialogo:")
                ? seccion.substring("dialogo:".length()) : null;
        if (claveDialogo != null) seccion = "mas";
        if (seccion.startsWith("auditoria:")) seccion = "auditoria";
        if (seccion.startsWith("terminal:")) seccion = "terminal";
        if (seccion.startsWith("multimedia:")) {
            herramientaMulti = seccion.substring("multimedia:".length());
            subMulti = true; seccion = "multimedia";
        }
        // Diseño editable por apartado sobre el global.
        Tema.cargar(this);
        Diseno.aplicarApartado(seccion);
        // Reconstruir barra para marcar activo
        raiz.removeViewAt(raiz.getChildCount() - 1);
        raiz.addView(barraInferior());
        if (claveDialogo != null) {
            switch (claveDialogo) {
                case "ordenar":
                    mostrar(vistaDialogo101(), "Ordenar catálogo local"); break;
                case "cambiar-modelo":
                    mostrar(vistaDialogo102(), "Cambiar modelo Chat"); break;
                case "detener":
                    mostrar(vistaDialogo103(), "Confirmar detener servidor"); break;
                case "compartir":
                    mostrar(vistaDialogo104(), "Compartir endpoint"); break;
                case "puerto-ocupado":
                    mostrar(vistaDialogo105(), "Puerto ocupado"); break;
                case "sin-conexion":
                    mostrar(vistaDialogo106(), "Sin conexión"); break;
                case "primera-configuracion":
                    mostrar(vistaDialogo107(), "Primera configuración"); break;
                default:
                    mostrar(vistaDialogo108(), "Actualizar aplicación"); break;
            }
            return;
        }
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
            case "agente-pantalla": mostrar(AgentePantalla.crear(this), "Agente de pantalla"); break;
            case "editor-diseno": mostrar(EditorDiseno.crear(this), "Editor de diseño"); break;
            default: mostrar(vistaInicio(), "Inicio"); break;
        }
    }


    private void actualizarChip() {
        boolean activo = "ACTIVO".equals(MotorService.estado);
        chipMotor.setText(activo ? "● ACTIVO" : "● " + MotorService.estado);
        chipMotor.setTextColor(activo ? Tema.exito : Tema.tenue);
        chipMotor.setBackground(Tema.chip(activo));
    }

    /** Pide consentimiento de captura (MediaProjection) para el agente. */
    public void pedirCaptura(CapturaService.Resultado cb) {
        CapturaService.resultado = cb;
        android.media.projection.MediaProjectionManager mpm =
                (android.media.projection.MediaProjectionManager)
                        getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        startActivityForResult(mpm.createScreenCaptureIntent(), 43);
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
        if (req == 44 && res == RESULT_OK && data != null && entradaDictado != null) {
            java.util.ArrayList<String> textos = data.getStringArrayListExtra(
                    android.speech.RecognizerIntent.EXTRA_RESULTS);
            if (textos != null && !textos.isEmpty()) {
                String previo = entradaDictado.getText().toString();
                entradaDictado.setText((previo.isEmpty() ? "" : previo + " ") + textos.get(0));
                entradaDictado.setSelection(entradaDictado.getText().length());
            }
        }
        if (req == 44 && res == RESULT_OK && data != null && entradaDictado != null) {
            java.util.ArrayList<String> textos = data.getStringArrayListExtra(
                    android.speech.RecognizerIntent.EXTRA_RESULTS);
            if (textos != null && !textos.isEmpty()) {
                String previo = entradaDictado.getText().toString();
                entradaDictado.setText((previo.isEmpty() ? "" : previo + " ") + textos.get(0));
                entradaDictado.setSelection(entradaDictado.getText().length());
            }
        }
        if (req == 43) {
            if (res == RESULT_OK && data != null) {
                CapturaService.codigoResultado = res;
                CapturaService.datosResultado = data;
                Intent i = new Intent(this, CapturaService.class);
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
                else startService(i);
            } else if (CapturaService.resultado != null) {
                CapturaService.Resultado r = CapturaService.resultado;
                CapturaService.resultado = null;
                r.err("consentimiento de captura denegado");
            }
        }
    }

    private void iniciarMotor() {
        if (motorActivo()) { Ui.toast(this, "El servidor ya está activo"); return; }
        if ("INICIANDO".equals(MotorService.estado)) {
            Ui.toast(this, "Cargando servidor: " + MotorService.fase); return;
        }
        Prefs.put(Prefs.K_MOTOR_INICIO_MS, String.valueOf(System.currentTimeMillis()));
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
                if (motorActivo()) Ui.toast(this, "Servidor activo en " + Red.HOST_MOTOR);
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
        // 103 Confirmar detener servidor clonado (diálogo real).
        mostrarDialogoClon(alCerrar -> construirDialogo103(alCerrar));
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


    private void detenerMotor() {
        Prefs.remove(Prefs.K_MOTOR_INICIO_MS);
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

    private JSONArray modelosLocales() { return Prefs.getArr(Prefs.K_MODELOS_LOCALES); }

    // ---------------- INICIO (imagen 01 «Panel de control») ----------------
    // Orden exacto de la referencia: Panel de control + chip versión,
    // subtítulo, hero Servidor local con CPU/RAM, Tipo de servidor (3),
    // Familia Endpoints (2), Acceso (5), Acceso rápido (2x2), botones
    // Iniciar/Detener. Debajo, sin eliminar nada, el detalle que no sale
    // en la imagen: 3 servidores, híbrido, familias y logs del motor.

    private View vistaInicio() {
        LinearLayout c = Ui.col(this);
        boolean activo = motorActivo();
        String hibrido = Prefs.get(Prefs.K_HIBRIDO, "freellmapi");

        LinearLayout filaPanel = Ui.row(this);
        filaPanel.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), 0);
        View estadosInicioView = estadosInicio();


        View heroInicio = heroServidor();

        // ---- Tipo de servidor: 3 tarjetas en fila, pulsables ----
        View seccionTipoInicio = seccionInicio("⧉", Omega.CIAN, "Tipo de servidor",
                null);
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
        boolean servidorAndroidActivo = Prefs.getBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, false)
                && locales.length() > 0;
        TextView descAndroid = Ui.tv(this,
                locales.length() > 0
                        ? (servidorAndroidActivo ? "Activo · " : "Desactivado · ")
                                + locales.length() + " modelo(s) local(es)"
                        : "Sin IA local · toca para descargar",
                10, Tema.tenue, false);
        descAndroid.setGravity(Gravity.CENTER);
        TextView descHibrido = Ui.tv(this, nombreHibrido(hibrido), 10, Tema.tenue, false);
        descHibrido.setGravity(Gravity.CENTER);
        boolean selOnline = hibrido.equals("online");
        boolean selAndroid = hibrido.equals("android");
        boolean selHibrido = hibrido.contains("+") || hibrido.equals("los-tres");
        filaTipo.addView(tarjetaTipo("asset_icono_local", "Local", "Este dispositivo", Omega.CIAN,
                null, hibrido.equals("freellmapi"), false, v -> {
                    Prefs.put(Prefs.K_HIBRIDO, "freellmapi");
                    Ui.toast(this, "Tipo de servidor: Local FreeLLMAPI");
                    irA("inicio");
                }));
        filaTipo.addView(tarjetaTipo("asset_icono_remoto", "Remoto", "API · HTTPS", Omega.CIAN,
                null, selOnline, false, v -> {
                    Prefs.put(Prefs.K_HIBRIDO, "online");
                    Ui.toast(this, "Tipo de servidor: Servidor local online");
                    irA("inicio");
                }));
        View tarjetaAndroidInicio = tarjetaTipo("asset_icono_motor_ai", "Android", "IA local", Tema.exito,
                descAndroid, selAndroid && servidorAndroidActivo, true, v -> {
                    if (modelosLocales().length() == 0) {
                        // Sin IA local: a descargar (progreso 0-100 real).
                        Ui.toast(this, "Descarga una IA local para activar el servidor Android");
                        irA("ia-local");
                        return;
                    }
                    boolean activar = !Prefs.getBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, false);
                    Prefs.putBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, activar);
                    if (activar) Prefs.put(Prefs.K_HIBRIDO, "android");
                    else if ("android".equals(Prefs.get(Prefs.K_HIBRIDO, "freellmapi")))
                        Prefs.put(Prefs.K_HIBRIDO, "freellmapi");
                    Ui.toast(this, activar
                            ? "Servidor local Android activado"
                            : "Servidor local Android desactivado");
                    irA("inicio");
                });
        filaTipo.addView(tarjetaTipo("asset_icono_hibrido", "Híbrido", "Local + Online", Omega.VIOLETA,
                null, selHibrido, false, v -> {
                    if (selHibrido) { irA("hibrido"); return; }
                    Prefs.put(Prefs.K_HIBRIDO, "freellmapi+online");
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

        c.addView(estadosInicioView);
        // Clonación 108 (imagen 001 Inicio): Servidor local, All
        // Uncensored AI, Tipo de servidor y Acceso rápido, en ese orden.
        // Lo que no sale en la imagen se conserva debajo, sin perder
        // funciones: Acceso y Familia Endpoints.
        c.addView(heroInicio);
        c.addView(tarjetaAllUncensoredInicio());
        c.addView(seccionTipoInicio);
        c.addView(filaTipo);
        c.addView(accesoRapidoInicio);
        c.addView(filaMotorInicio());
        // v1.8.0: lo que no sale en la imagen 001 vive DENTRO del diseño
        // nuevo como filas cristal que abren subpantalla; nada debajo.
        LinearLayout filaAndroid = Ui.row(this);
        filaAndroid.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        filaAndroid.addView(tarjetaAndroidInicio);
        filaAndroid.addView(Ui.hueco(this));
        filaAndroid.addView(Ui.hueco(this));
        c.addView(filaSub("Servidor Android", "IA local en el dispositivo",
                "Inicio  ›  Servidor Android", () -> filaAndroid));
        c.addView(filaSub("Acceso", "Rutas local, red y Tailscale",
                "Inicio  ›  Acceso", () -> accesoInicio));
        c.addView(filaSub("Familia Endpoints", "Endpoints y proveedores reales",
                "Inicio  ›  Familia Endpoints",
                () -> colSub(seccionFamInicio, filaFam)));
        c.addView(filaSub("Detalle del servidor", "CPU, RAM, endpoint y red",
                "Inicio  ›  Detalle del servidor",
                () -> detalleServidorInicio()));
        return Ui.scroll(this, c);
    }

    /** Estados reales integrados en Inicio (sin pantallas numeradas):
     *  sin conexión, carga del servidor, primera configuración, puerto
     *  3001 ocupado y compartir endpoint. Solo aparecen si ocurren. */
    private View estadosInicio() {
        LinearLayout col = Ui.col(this);
        boolean puertoOcupado = "ERROR".equals(MotorService.estado)
                && (MotorService.ultimoError.contains(String.valueOf(Red.PUERTO_MOTOR))
                || MotorService.fase.contains(String.valueOf(Red.PUERTO_MOTOR)));
        if (!hayConexion()) col.addView(Ui.tarjeta(this,
                construirDialogo106(() -> irA("inicio"))));
        if (clavesCache.length() == 0
                && !Prefs.getBool("primeraConfiguracionHecha", false))
            col.addView(Ui.tarjeta(this,
                    construirDialogo107(() -> irA("inicio"))));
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
        if (puertoOcupado) col.addView(Ui.tarjeta(this,
                construirDialogo105(() -> irA("inicio"))));
        return col;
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

    /** Tarjeta cristal clonación 1:1: AGSL (API 33+) o degradado. */
    private android.graphics.drawable.Drawable fondoTarjetaSel(boolean seleccionada) {
        return Clon.cristal(this, Clon.acentoPantalla(seccionActual), 20f, seleccionada);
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
        TextView marca = Ui.tv(this, seleccionada ? "●" : "", 12, Omega.CIAN, true);
        marca.setGravity(Gravity.CENTER);
        marca.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 18)));
        filaMarca.addView(marca);
        filaMarca.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(filaMarca);
        if (icono.startsWith("asset_")) {
            col.addView(Clon.asset(this, icono, 62));
        } else {
            TextView ic = Ui.tv(this, icono, 30, color2, true);
            ic.setGravity(Gravity.CENTER);
            col.addView(ic);
        }
        TextView n1 = Ui.tv(this, nombre1, 12.5f, Tema.texto, true);
        n1.setGravity(Gravity.CENTER);
        col.addView(n1);
        TextView n2 = Ui.tv(this, nombre2, 12.5f, color2, true);
        n2.setGravity(Gravity.CENTER);
        col.addView(n2);
        View proxTipo = Omega.proximamente(this);
        if (!proximamente) proxTipo.setVisibility(View.INVISIBLE);
        col.addView(proxTipo);
        if (desc != null) col.addView(Ui.uniforme(desc, 2));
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


    /** Hero clonación imagen 001: tile servidor exacto, título, chip de
     *  estado con contorno, Puerto real arriba a la derecha y botones
     *  relleno/contorno lado a lado. Datos extra en detalleServidorInicio. */
    private View heroServidor() {
        boolean activo = motorActivo();
        boolean iniciando = "INICIANDO".equals(MotorService.estado);
        LinearLayout col = Ui.col(this);
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.addView(Clon.asset(this, "asset_tile_servidor", 76));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), 0, 0);
        textos.addView(Ui.tv(this, "Servidor local", 21, Tema.texto, true));
        textos.addView(Ui.tv(this, "FreeLLMAPI", 14, Tema.tenue, false));
        LinearLayout filaChip = Ui.row(this);
        filaChip.setPadding(0, Ui.dp(this, 7), 0, 0);
        TextView chip = Ui.tv(this, "● " + (activo ? "ACTIVO" : MotorService.estado),
                11, activo ? Tema.exito : Tema.peligro, true);
        chip.setBackground(Clon.chipContorno(this, activo ? Tema.exito : Tema.peligro));
        chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
        filaChip.addView(chip);
        textos.addView(filaChip);
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView puerto = Ui.tv(this, "Puerto :" + Red.PUERTO_MOTOR, 11, Tema.tenue, false);
        fila.addView(puerto);
        col.addView(fila);
        if (!activo && !MotorService.ultimoError.isEmpty()) {
            col.addView(Ui.tv(this, MotorService.fase + " · " + MotorService.ultimoError,
                    11, Tema.peligro, false));
        }
        LinearLayout botones = Ui.row(this);
        botones.setPadding(0, Ui.dp(this, 14), 0, 0);
        View iniciar = botonClon("▶  Iniciar servidor", true, Clon.CIAN, v -> iniciarMotor());
        iniciar.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1));
        botones.addView(iniciar);
        View detener = botonClon("■  Detener servidor", false, Tema.peligro,
                v -> confirmarDetenerMotor());
        LinearLayout.LayoutParams detLp = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1);
        detLp.setMargins(Ui.dp(this, 10), 0, 0, 0);
        detener.setLayoutParams(detLp);
        botones.addView(detener);
        col.addView(botones);
        View tarjeta = tarjetaCompacta(col);
        Clon.animarEntrada(tarjeta, 0);
        return tarjeta;
    }

    /** Botón clonación: relleno degradado o contorno, texto blanco/rosa. */
    private View botonClon(String texto, boolean relleno, int color,
                           View.OnClickListener accion) {
        TextView b = Ui.tv(this, texto, 15,
                relleno ? 0xFFFFFFFF : Color.argb(255, 255, 150, 165), true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(relleno
                ? Clon.botonRelleno(this, Clon.CIAN, Clon.VIOLETA, 16f)
                : Clon.botonContorno(this, color, 16f));
        b.setOnClickListener(accion);
        Clon.animarPresion(b);
        return b;
    }


    /** Tile clonación 1:1 (imágenes 002/004/005): asset recortado exacto
     *  grande, nombre debajo y subtítulo tenue opcional, tarjeta cristal
     *  del mismo tamaño en rejilla de 3. */
    private View tileClon(String asset, String nombre, String sub, int acento,
                          boolean seleccionada, View.OnClickListener accion) {
        return tileClon(asset, nombre, sub, acento, seleccionada, accion,
                sub == null ? 142 : 162, 72, false);
    }

    /** Tile con altura y asset medidos por pantalla: 002=142dp, 004=162dp
     *  (con subtítulo), 005=118dp, 006/007=168dp, 008=132dp. */
    public View tileClon(String asset, String nombre, String sub, int acento,
                          boolean seleccionada, View.OnClickListener accion,
                          int altoDp, int assetDp, boolean proximamente) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setBackground(Clon.cristal(this, acento, 18f, seleccionada));
        col.setPadding(Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 8));
        if (Clon.hayAsset(this, asset)) col.addView(Clon.asset(this, asset, assetDp));
        else col.addView(Omega.icono(this, nombre.substring(0, 1), acento, assetDp));
        TextView n = Ui.uniforme(Ui.tv(this, nombre, 15, Tema.texto, true), 2);
        n.setGravity(Gravity.CENTER);
        n.setPadding(0, Ui.dp(this, 8), 0, 0);
        col.addView(n);
        if (proximamente) col.addView(Omega.proximamente(this));
        if (sub != null) {
            TextView d = Ui.uniforme(Ui.tv(this, sub, 11.5f, Tema.tenue, false), 2);
            d.setGravity(Gravity.CENTER);
            col.addView(d);
        }
        LinearLayout.LayoutParams par = new LinearLayout.LayoutParams(
                0, Ui.dp(this, altoDp), 1);
        par.setMargins(Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
        col.setLayoutParams(par);
        col.setOnClickListener(accion);
        Clon.animarPresion(col);
        return col;
    }

    /** Fila de 3 tiles clonación con márgenes de la referencia. */
    public LinearLayout filaTiles() {
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.setPadding(Ui.dp(this, 7), 0, Ui.dp(this, 7), 0);
        return fila;
    }

    // ---- v1.8.0: funciones fuera del diseño 108 DENTRO del diseño nuevo.
    // Lo que antes quedaba como bloque viejo debajo de la rejilla/hero se
    // abre en subpantalla con el mismo shell nuevo (Clon cristal, migas,
    // Atrás ventana por ventana vía pilaNav). Nada se pierde: el contenido
    // es el módulo real íntegro, solo cambia dónde vive.

    /** Columna para agrupar bloques reales que pasan a una subpantalla. */
    public LinearLayout colSub(View... hijos) {
        LinearLayout col = Ui.col(this);
        for (View h : hijos) if (h != null) col.addView(h);
        return col;
    }

    /** Abre una subpantalla del diseño nuevo con el contenido real dado. */
    public void abrirSub(String titulo, String migas,
                         java.util.function.Supplier<View> contenido) {
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 16));
        LinearLayout cab = Ui.row(this);
        TextView atras = Ui.tv(this, "‹ Atrás", 15, Omega.CIAN, true);
        atras.setBackground(Clon.cristal(this, Clon.acentoPantalla(seccionActual), 14f, false));
        atras.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        atras.setOnClickListener(v -> retroceder());
        Clon.animarPresion(atras);
        cab.addView(atras);
        TextView migasTv = Ui.tv(this, migas, 13, Omega.CIAN, true);
        migasTv.setPadding(Ui.dp(this, 12), 0, 0, 0);
        cab.addView(migasTv, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        col.addView(cab);
        col.addView(Ui.espacio(this, 10));
        View cuerpo = contenido.get();
        if (cuerpo != null) {
            // Reutilizar el módulo real sin duplicarlo: se despega de su
            // padre anterior (p. ej. al reabrir la subpantalla).
            if (cuerpo.getParent() instanceof ViewGroup)
                ((ViewGroup) cuerpo.getParent()).removeView(cuerpo);
            col.addView(cuerpo);
        }
        mostrar(Ui.scroll(this, col), titulo);
    }

    /** v1.8.3 corrección Dujani: lo no presente en la imagen 108 se
     *  ELIMINA de la vista y del acceso, no se reubica ni se esconde
     *  dentro de controles de la imagen. Solo queda el diseño imagen. */
    public View filaSub(String nombre, String sub, String migas,
                        java.util.function.Supplier<View> contenido) {
        View v = new View(this);
        v.setVisibility(View.GONE);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 0));
        return v;
    }

    /** v1.8.3: bloque no presente en la imagen: eliminado, sin acceso. */
    public LinearLayout envolverViejo(LinearLayout root, int desde,
            String nombre, String sub, String migas) {
        while (root.getChildCount() > desde) root.removeViewAt(desde);
        return root;
    }

    /** Fila Motor imagen 001: icono AI, estado real y flecha. */
    private View filaMotorInicio() {
        boolean activo = motorActivo();
        LinearLayout fila = Ui.row(this);
        fila.addView(Clon.asset(this, "asset_icono_motor_ai", 42));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textos.addView(Ui.tv(this, "Motor", 16, Tema.texto, true));
        textos.addView(Ui.tv(this, activo
                ? "Listo · " + modelosCache.length() + " modelos cargados"
                : "Detenido · toca Iniciar servidor", 12, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView chip = Ui.tv(this, activo ? "● Operativo" : "● Detenido", 12,
                activo ? Tema.exito : Tema.peligro, true);
        chip.setBackground(Clon.chipContorno(this, activo ? Tema.exito : Tema.peligro));
        chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 12), Ui.dp(this, 5));
        fila.addView(chip);
        fila.addView(Ui.tv(this, "  ›", 18, Tema.tenue, true));
        fila.setOnClickListener(v -> irA("registros"));
        Clon.animarPresion(fila);
        return tarjetaCompacta(fila);
    }

    /** Detalle real conservado debajo: CPU/RAM, endpoint, tiempo, datos, red. */
    private View detalleServidorInicio() {
        boolean activo = motorActivo();
        LinearLayout col = Ui.col(this);
        col.addView(Ui.tv(this, "Detalle del servidor", 15, Tema.texto, true));
        LinearLayout fila = Ui.row(this);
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
        MedidorInicio medRam = new MedidorInicio(this, ramPorcentaje(), "RAM", ramDetalle());
        medRam.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 80), Ui.dp(this, 80)));
        fila.addView(medRam);
        LinearLayout datos = Ui.col(this);
        datos.setPadding(Ui.dp(this, 12), 0, 0, 0);
        TextView endpoint = Ui.tv(this, Red.ENDPOINT_V1, 12.5f, Omega.CIAN, true);
        endpoint.setOnClickListener(v -> copiar(Red.ENDPOINT_V1));
        datos.addView(endpoint);
        // 104 Compartir endpoint clonado (diálogo real con QR).
        datos.addView(Ui.btn(this, "Compartir endpoint", false,
                v -> mostrarDialogoClon(
                        alCerrar -> construirDialogo104(alCerrar))));
        final String tiempo = tiempoActivoTexto();
        final TextView tvDatos = Ui.tv(this,
                "◷ Tiempo activo " + tiempo + "\n⚡ — peticiones", 11.5f, Tema.tenue, false);
        datos.addView(tvDatos);
        final TextView chipTamano = chipPequeno("▦ Datos —", false);
        final TextView chipRed = chipPequeno(activo ? "◎ Red —" : "◎ Red sin datos", false);
        datos.addView(chipTamano);
        datos.addView(chipRed);
        fila.addView(datos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        col.addView(fila);
        medirCpu(medCpu, proxCpu);
        new Thread(() -> {
            String tam = tamanoAppTexto();
            handler.post(() -> chipTamano.setText("▦ Datos " + tam));
        }).start();
        if (activo) {
            Api.analitica(new Api.JCb() {
                public void ok(JSONObject o) {
                    tvDatos.setText("◷ Tiempo activo " + tiempo + "\n⚡ "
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


    /** Botón de servidor en Inicio: mismo formato tarjeta que Acceso
     *  (fondo, icono, nombre y estado), en fila compacta. */
    private View botonServidorInicio(String icono, int color, String nombre, String estado,
                                     boolean seleccionada, View.OnClickListener accion) {
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setBackground(fondoTarjetaSel(seleccionada));
        fila.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        fila.addView(Ui.tv(this, icono, 18, color, true));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textos.addView(Ui.tv(this, nombre, 14, Tema.texto, true));
        textos.addView(Ui.tv(this, estado, 10,
                seleccionada ? Tema.exito : Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.setOnClickListener(accion);
        return fila;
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
        try { inicio = Long.parseLong(Prefs.get(Prefs.K_MOTOR_INICIO_MS, "0")); } catch (Exception ignored) { }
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
        boolean torInstalado = algunPaqueteInstalado(Prefs.K_PKGS_TOR, "org.torproject.android");
        boolean tailscaleInstalado = algunPaqueteInstalado(Prefs.K_PKGS_TAILSCALE, "com.tailscale.ipn");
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
                v -> dialogoPaquetes("Tailscale", Prefs.K_PKGS_TAILSCALE)));
        fila.addView(tarjetaAcceso("🧅", Omega.VIOLETA, "Tor",
                torInstalado ? "Instalado" : "No detectado", false,
                v -> dialogoPaquetes("Tor", Prefs.K_PKGS_TOR)));
        fila.addView(tarjetaAcceso("🛡", Omega.CIAN, "VPN",
                vpn ? "Activa" : "Sin VPN", vpn,
                v -> dialogoPaquetes("VPN", Prefs.K_PKGS_VPN)));
        col.addView(fila);
        String ruta = Prefs.get(Prefs.K_RUTA_ACCESO, "Local");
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
        TextView e = Ui.uniforme(Ui.tv(this, estado, 9, seleccionada ? Tema.exito : Tema.tenue, false), 2);
        e.setGravity(Gravity.CENTER);
        col.addView(e);
        col.setLayoutParams(pesoTarjeta());
        col.setOnClickListener(accion);
        return col;
    }

    private void dialogoRutaAcceso(String nombre, String detalle) {
        String[] rutas = {"Local", "Wi-Fi LAN", "Tailscale", "Tor", "VPN"};
        Ui.dialogo(this).setTitle("Personalizar " + nombre)
                .setMessage(detalle + "\nRuta guardada: " + Prefs.get(Prefs.K_RUTA_ACCESO, "Local")
                        + "\nEl motor escucha solo en 127.0.0.1; elegir ruta no lo expone por sí solo.")
                .setItems(rutas, (d, w) -> {
                    Prefs.put(Prefs.K_RUTA_ACCESO, rutas[w]);
                    Ui.toast(this, "Ruta de acceso: " + rutas[w]);
                    irA("inicio");
                })
                .setNegativeButton("Cerrar", null).show();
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


    private boolean vpnActiva() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            android.net.Network n = cm.getActiveNetwork();
            android.net.NetworkCapabilities caps = n == null ? null : cm.getNetworkCapabilities(n);
            return caps != null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN);
        } catch (Exception e) { return false; }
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
        Ui.dialogo(this).setTitle("Personalizar " + nombre).setView(col)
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

    // Acceso rápido: rejilla 3 columnas. Sin personalizar: Auditoría /
    // Terminal / Multimedia (v1.4.7: sin repetir la barra inferior).
    // Estadísticas/Uso y límites salió de Inicio por orden de Dujani
    // (v1.3.7); Analítica sigue en Más y puede elegirse aquí.
    // Catálogo de acceso rápido = los 15 apartados de Más, agrupados igual
    // que en Más. Inicio/Modelos/Chat/Claves/Más ya están en la barra
    // inferior: no se repiten aquí (v1.4.7).
    private static final String[][] ACCESOS = {
            {"multimedia", "Multimedia"}, {"agentes", "Agentes"}, {"ia-local", "IA local"},
            {"hibrido", "Servidor híbrido"}, {"analitica", "Analítica"}, {"registros", "Registros"},
            {"auditoria", "Auditoría / Pentesting"}, {"terminal", "Terminal"},
            {"agente-pantalla", "Agente de pantalla"},
            {"acceso-sistema", "Acceso del sistema"}, {"acceso-rapido", "Acceso rápido"},
            {"temas", "Temas"},
            {"editor-diseno", "Editor de diseño"}, {"ajustes", "Ajustes"}, {"acerca", "Acerca de"}};

    private static boolean esAccesoValido(String id) {
        for (String[] a : ACCESOS) if (a[0].equals(id)) return true;
        return false;
    }

    private View vistaAccesoRapido() {
        LinearLayout col = Ui.col(this);
        TextView personalizable = Ui.tv(this, "Ver todo  ›", 13, Omega.CIAN, true);
        personalizable.setBackground(fondoTarjetaSel(false));
        personalizable.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        personalizable.setOnClickListener(v -> irA("acceso-rapido"));
        col.addView(seccionInicio("✦", Clon.VIOLETA, "Acceso rápido", personalizable));
        List<String> ids = seleccionAccesoRapido();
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
            // Rejilla de 3 columnas: completar solo la última fila parcial
            // para que las tarjetas conserven su ancho (sin hueco si es
            // múltiplo de 3; con 3 accesos no va ningún hueco).
            if (i == ids.size() - 1 && ids.size() % 3 != 0) {
                for (int h = ids.size() % 3; h < 3; h++) {
                    View hueco = new View(this);
                    hueco.setLayoutParams(pesoTarjeta());
                    filaActual.addView(hueco);
                }
            }
        }
        return col;
    }

    private String[] datosRapido(String id) {
        switch (id) {
            default: return new String[]{glifoAcceso(id), nombreAcceso(id), descAcceso(id)};
        }
    }

    private View tarjetaRapida(String icono, String nombre, String desc,
                               View.OnClickListener accion) {
        // Misma tarjeta vertical que Más: icono 50dp, nombre 14sp y
        // descripción 11sp, líneas fijas; sin truncar nombres largos.
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setBackground(fondoTarjetaSel(false));
        col.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
        String assetRapido = nombre.equals("Auditoría") ? "asset_tile_auditoria"
                : nombre.equals("Terminal") ? "asset_tile_terminal"
                : nombre.equals("Multimedia") ? "asset_tile_multimedia" : null;
        if (assetRapido != null && Clon.hayAsset(this, assetRapido)) {
            col.addView(Clon.asset(this, assetRapido, 72));
        } else {
            col.addView(Omega.icono(this, icono, Omega.CIAN, 50));
        }
        TextView n = Ui.uniforme(Ui.tv(this, nombre, 14, Tema.texto, true), 2);
        n.setGravity(Gravity.CENTER);
        col.addView(n);
        TextView d = Ui.uniforme(Ui.tv(this, desc, 11, Tema.tenue, false), 2);
        d.setGravity(Gravity.CENTER);
        col.addView(d);
        col.setLayoutParams(pesoTarjeta());
        col.setOnClickListener(accion);
        return col;
    }

    private String nombreAcceso(String id) {
        for (String[] a : ACCESOS) if (a[0].equals(id)) return a[1];
        return id;
    }


    // ---------------- MODELOS (02) ----------------
    // v1.4.9: sin Familias, sin Proveedores, sin buscador/ordenar/micrófono
    // (orden de Dujani). Quedan gestión, enrutamiento y la lista completa
    // en rejilla uniforme de 3 columnas, tarjetas del mismo tamaño.
    // ---------------- MODELOS (002, clonación 1:1 v1.5.3) ----------------
    // Reconstruida desde cero según imagen 002: buscador con botón de
    // ajustes, rejilla 3x3 de tiles con assets recortados exactos
    // (Todos/Gratuitos/Locales/Online/Favoritos/Sincronizar/Descargar/
    // Compatibilidad/Ordenar catálogo) y tarjeta ancha IA local con
    // Activar/Desactivar. Debajo, sin perder nada: Gestiona activa,
    // enrutamiento y la lista real de modelos con filtro/búsqueda/orden.
    private String filtroModelos = "Todos";
    private String ordenModelos = "Nombre";
    private String buscaModelos = "";

    private View vistaModelos() {
        LinearLayout c = Ui.col(this);
        // Buscador imagen 002
        LinearLayout filaBuscar = Ui.row(this);
        filaBuscar.setBackground(Clon.cristal(this, Clon.CIAN, 18f, false));
        filaBuscar.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        TextView lupa = Ui.tv(this, "⌕", 24, Omega.CIAN, true);
        filaBuscar.addView(lupa);
        android.widget.EditText buscar = new android.widget.EditText(this);
        buscar.setHint("Buscar modelo");
        buscar.setHintTextColor(Tema.tenue);
        buscar.setText(buscaModelos);
        buscar.setTextColor(Tema.texto);
        buscar.setTextSize(16);
        buscar.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        buscar.setSingleLine(true);
        filaBuscar.addView(buscar, new LinearLayout.LayoutParams(
                0, Ui.dp(this, 52), 1));
        TextView ajustesBuscar = Ui.tv(this, "≣", 22, 0xFFFFFFFF, true);
        ajustesBuscar.setGravity(Gravity.CENTER);
        ajustesBuscar.setBackground(Clon.botonRelleno(this, Clon.CIAN, Clon.VIOLETA, 14f));
        ajustesBuscar.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.dp(this, 64), Ui.dp(this, 48)));
        Clon.animarPresion(ajustesBuscar);
        filaBuscar.addView(ajustesBuscar);
        LinearLayout.LayoutParams fbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fbLp.setMargins(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        filaBuscar.setLayoutParams(fbLp);
        c.addView(filaBuscar);

        LinearLayout lista = Ui.col(this);
        lista.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        TextView tituloLista = Ui.tv(this, "MODELOS", 18, Tema.texto, true);
        tituloLista.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 4));
        final Runnable[] pintarRef = new Runnable[1];
        Runnable pintar = () -> {
            lista.removeAllViews();
            List<JSONObject> todos = new ArrayList<>();
            for (int i = 0; i < modelosCache.length(); i++) {
                JSONObject m = modelosCache.optJSONObject(i);
                if (m == null) continue;
                String id = (m.optString("modelId") + " " + m.optString("displayName")
                        + " " + m.optString("platform")).toLowerCase(Locale.US);
                if (!buscaModelos.isEmpty()
                        && !id.contains(buscaModelos.toLowerCase(Locale.US))) continue;
                switch (filtroModelos) {
                    case "Gratuitos":
                        if (!m.optBoolean("keyless") && m.optInt("keyCount") > 0) continue;
                        break;
                    case "Locales":
                        if (!id.contains("local") && !id.contains("gguf")) continue;
                        break;
                    case "Online":
                        if (id.contains("local")) continue;
                        break;
                    case "Favoritos":
                        if (!Prefs.getBool("fav_modelo_" + m.optString("modelId"), false))
                            continue;
                        break;
                    default: break;
                }
                todos.add(m);
            }
            if ("Proveedor".equals(ordenModelos)) {
                Collections.sort(todos, (a, b) -> nombreProveedor(a.optString("platform"))
                        .compareToIgnoreCase(nombreProveedor(b.optString("platform"))));
            } else if ("Contexto".equals(ordenModelos)) {
                Collections.sort(todos, (a, b) ->
                        Integer.compare(b.optInt("contextWindow"), a.optInt("contextWindow")));
            } else {
                Collections.sort(todos, (a, b) -> a.optString("displayName", a.optString("modelId"))
                        .compareToIgnoreCase(b.optString("displayName", b.optString("modelId"))));
            }
            tituloLista.setText("MODELOS  ·  " + filtroModelos + "  ·  " + todos.size()
                    + (motorActivo() ? " de " + modelosCache.length() : ""));
            int mostrados = 0;
            LinearLayout fila = null;
            for (JSONObject m : todos) {
                if (mostrados >= 120) break;
                if (mostrados % 3 == 0) {
                    fila = Ui.row(this);
                    fila.setGravity(Gravity.TOP);
                    lista.addView(fila);
                }
                fila.addView(tarjetaModelo(m, lista, pintarRef));
                mostrados++;
            }
            if (fila != null) while (mostrados % 3 != 0) { fila.addView(Ui.hueco(this)); mostrados++; }
            if (todos.isEmpty()) lista.addView(Ui.tarjeta(this,
                    Ui.tv(this, motorActivo()
                            ? "Sin modelos para «" + filtroModelos + "»"
                                    + (buscaModelos.isEmpty() ? "" : " con «" + buscaModelos + "»")
                            : "Motor detenido: inicia el motor en Inicio para ver el catálogo real",
                            14, Tema.tenue, false)));
        };
        pintarRef[0] = pintar;
        buscar.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int cc) { }
            public void onTextChanged(CharSequence s, int a, int b, int cc) {
                buscaModelos = s.toString().trim();
                pintar.run();
            }
            public void afterTextChanged(android.text.Editable s) { }
        });
        ajustesBuscar.setOnClickListener(v -> dialogoOrdenModelos(pintar));

        // Rejilla 3x3 imagen 002, en su orden exacto
        String[][] tiles = {
                {"asset_mdl_todos", "Todos"}, {"asset_mdl_gratuitos", "Gratuitos"},
                {"asset_mdl_locales", "Locales"}, {"asset_mdl_online", "Online"},
                {"asset_mdl_favoritos", "Favoritos"}, {"asset_mdl_sincronizar", "Sincronizar"},
                {"asset_mdl_descargar", "Descargar"}, {"asset_mdl_compatibilidad", "Compatibilidad"},
                {"asset_mdl_ordenar", "Ordenar catálogo"}};
        int[] acentos = {Clon.CIAN, Clon.VIOLETA, Clon.CIAN, Clon.AZUL, Clon.MAGENTA,
                Clon.VIOLETA, Clon.CIAN, Clon.AZUL, Clon.VIOLETA};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                String nombre = tiles[i][1];
                fila.addView(tileClon(tiles[i][0], nombre, null, acentos[i],
                        nombre.equals(filtroModelos), v -> {
                            switch (nombre) {
                                case "Sincronizar":
                                    if (!motorActivo()) {
                                        Ui.toast(this, "Motor detenido: inicia el motor en Inicio");
                                    } else {
                                        Ui.toast(this, "Sincronizando catálogo real…");
                                        Api.modelos(new Api.ACb() {
                                            public void ok(JSONArray a) {
                                                modelosCache = a;
                                                Ui.toast(MainActivity.this,
                                                        "Catálogo sincronizado: " + a.length() + " modelos");
                                                pintar.run();
                                            }
                                            public void err(String m) {
                                                Ui.toast(MainActivity.this, m);
                                            }
                                        });
                                    }
                                    break;
                                case "Descargar":
                                case "Compatibilidad":
                                    irA("ia-local");
                                    break;
                                case "Ordenar catálogo":
                                    dialogoOrdenModelos(pintar);
                                    break;
                                default:
                                    filtroModelos = nombre;
                                    irA("modelos");
                                    break;
                            }
                        }));
            }
            c.addView(fila);
        }

        // Tarjeta ancha IA local imagen 002
        boolean iaActiva = Prefs.getBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, false)
                && modelosLocales().length() > 0;
        LinearLayout filaIa = Ui.row(this);
        filaIa.setBackground(Clon.cristal(this, Clon.VIOLETA, 20f, iaActiva));
        filaIa.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        if (Clon.hayAsset(this, "asset_mdl_ia_local"))
            filaIa.addView(Clon.asset(this, "asset_mdl_ia_local", 72));
        else filaIa.addView(Clon.asset(this, "asset_icono_motor_ai", 72));
        LinearLayout textosIa = Ui.col(this);
        textosIa.setPadding(Ui.dp(this, 14), 0, 0, 0);
        textosIa.addView(Ui.tv(this, "IA local", 20, Tema.texto, true));
        textosIa.addView(Ui.tv(this, "Ejecución en el dispositivo", 12.5f, Tema.tenue, false));
        filaIa.addView(textosIa, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView toggleIa = Ui.tv(this,
                "Activar / Desactivar  " + (iaActiva ? "●" : "○"), 13,
                iaActiva ? Tema.exito : Tema.texto, true);
        toggleIa.setGravity(Gravity.CENTER);
        toggleIa.setBackground(Clon.chipContorno(this, iaActiva ? Tema.exito : Clon.CIAN));
        toggleIa.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        toggleIa.setOnClickListener(v -> {
            if (modelosLocales().length() == 0) {
                Ui.toast(this, "Descarga primero un modelo GGUF en IA local");
                irA("ia-local");
                return;
            }
            boolean activar = !Prefs.getBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, false);
            Prefs.putBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, activar);
            Ui.toast(this, activar ? "IA local activada" : "IA local desactivada");
            irA("modelos");
        });
        Clon.animarPresion(toggleIa);
        filaIa.addView(toggleIa);
        LinearLayout.LayoutParams iaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        iaLp.setMargins(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        filaIa.setLayoutParams(iaLp);
        c.addView(filaIa);

        // Conservado debajo de la imagen: gestión, enrutamiento y lista real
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
        View tarjetaGestiona = Ui.tarjeta(this, filaGestiona);
        View tarjetaEnr = tarjetaEnrutamiento();
        c.addView(filaSub("Gestiona y enrutamiento", "API local y cadena de respaldo",
                "Modelos  ›  Gestiona y enrutamiento",
                () -> colSub(tarjetaGestiona, tarjetaEnr)));
        c.addView(filaSub("Catálogo de modelos", "Lista real con favoritos",
                "Modelos  ›  Catálogo de modelos",
                () -> colSub(tituloLista, lista)));
        pintar.run();
        if (motorActivo()) Api.modelos(new Api.ACb() {
            public void ok(JSONArray a) { modelosCache = a; pintar.run(); }
            public void err(String m) { Ui.toast(MainActivity.this, m); }
        });
        return Ui.scroll(this, c);
    }

    private void dialogoOrdenModelos(Runnable pintar) {
        String[] opciones = {"Nombre", "Proveedor", "Contexto"};
        Ui.dialogo(this).setTitle("Ordenar catálogo")
                .setItems(opciones, (d, w) -> {
                    ordenModelos = opciones[w];
                    pintar.run();
                }).show();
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

    /** Tarjeta de modelo para la rejilla de 3: mismo ancho (peso 1) y
     *  misma altura fija en todas, con Usar en Chat y Activar/Desactivar. */
    private View tarjetaModelo(JSONObject m, LinearLayout lista, Runnable[] pintarRef) {
        boolean activo = m.optBoolean("enabled", true);
        String nombre = m.optString("displayName", m.optString("modelId"));
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setBackground(fondoTarjetaSel(activo));
        int pad = Ui.dp(this, 8);
        col.setPadding(pad, pad, pad, pad);
        col.addView(Omega.icono(this, inicial(m.optString("platform")),
                activo ? Omega.CIAN : Omega.VIOLETA, 44));
        TextView n = Ui.uniforme(Ui.tv(this, nombre, 13, Tema.texto, true), 2);
        n.setGravity(Gravity.CENTER);
        col.addView(n);
        TextView prov = Ui.uniforme(Ui.tv(this, nombreProveedor(m.optString("platform"))
                + " · " + (activo ? "Activo" : "Inactivo"), 11,
                activo ? Tema.exito : Tema.tenue, true), 1);
        prov.setGravity(Gravity.CENTER);
        col.addView(prov);
        StringBuilder chips = new StringBuilder();
        if (m.optInt("contextWindow") > 0)
            chips.append(fmtNum(m.optInt("contextWindow"))).append(" ctx");
        if (m.optBoolean("supportsVision")) chips.append(chips.length() > 0 ? " · " : "").append("Visión");
        if (m.optBoolean("supportsTools")) chips.append(chips.length() > 0 ? " · " : "").append("Herramientas");
        if (m.optInt("keyCount") > 0)
            chips.append(chips.length() > 0 ? " · " : "").append(m.optInt("keyCount")).append(" clave(s)");
        TextView detalle = Ui.uniforme(Ui.tv(this,
                chips.length() > 0 ? chips.toString() : "Sin datos de cuota", 11, Omega.CIAN, false), 2);
        detalle.setGravity(Gravity.CENTER);
        col.addView(detalle);
        final JSONObject modelo = m;
        Button usar = Ui.btn(this, "Usar en Chat", false,
                v -> { modeloChat = modelo.optString("modelId"); irA("chat"); });
        usar.setTextSize(12 * Tema.escalaTexto);
        usar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(usar);
        Button alternar = Ui.btn(this, activo ? "● Desactivar" : "○ Activar", activo, v -> {
            JSONObject body = new JSONObject();
            try { body.put("enabled", !modelo.optBoolean("enabled", true)); }
            catch (Exception ignored) { }
            Api.post("/api/models/" + modelo.optInt("id"), body, new Api.Cb() {
                public void ok(String cuerpo, int st) {
                    Ui.toast(MainActivity.this, st < 300 ? "Actualizado" : "El motor respondió " + st);
                    cargarModelos(lista, pintarRef[0]);
                }
                public void err(String e) { Ui.toast(MainActivity.this, e); }
            });
        });
        alternar.setTextSize(12 * Tema.escalaTexto);
        alternar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(alternar);
        LinearLayout.LayoutParams par = new LinearLayout.LayoutParams(
                0, Ui.dp(this, 252), 1);
        par.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        col.setLayoutParams(par);
        return col;
    }

    private View tarjetaEnrutamiento() {
        boolean auto = Prefs.getBool(Prefs.K_ENRUTAMIENTO_AUTO, true);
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
            boolean nuevo = !Prefs.getBool(Prefs.K_ENRUTAMIENTO_AUTO, true);
            Prefs.putBool(Prefs.K_ENRUTAMIENTO_AUTO, nuevo);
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
        textosEnd.addView(Ui.tv(this, Red.ENDPOINT_V1, 14, Omega.CIAN, true));
        textosEnd.addView(Ui.tv(this, "Respaldo: automático del router si falla el principal",
                12, Tema.tenue, false));
        filaEnd.addView(textosEnd, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaEnd.addView(Omega.chipEstado(this, motorActivo() ? "Activo" : MotorService.estado, motorActivo()));
        filaEnd.addView(Ui.btn(this, "Copiar", false, v -> copiar(Red.ENDPOINT_V1)));
        col.addView(filaEnd);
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
    // v1.4.9 (orden de Dujani): fuera Automático/Programar/Auditoría/
    // Terminal, fuera el apartado Detección automática, fuera Copiar,
    // pulgar arriba/abajo y el botón Enviar. La conversación ocupa toda
    // la pantalla disponible; debajo quedan Adjuntar/Ajustes/Micrófono
    // y Sugerir código/Limpiar junto a «Escribir mensaje…». Se envía con
    // la tecla Enviar del teclado.
    private View vistaChat() {
        LinearLayout c = Ui.col(this);
        // Fila compacta de estado y modelo (funciones que quedan).
        LinearLayout filaEstadoChat = Ui.row(this);
        filaEstadoChat.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 4));
        filaEstadoChat.addView(Ui.tv(this, motorActivo() ? "● ACTIVO" : "❚❚ " + MotorService.estado,
                16, motorActivo() ? Tema.exito : Tema.peligro, true));
        TextView deteccion = Ui.tv(this, "Modelo: " + modeloChat, 13, Tema.tenue, false);
        deteccion.setPadding(Ui.dp(this, 12), 0, 0, 0);
        deteccion.setMaxLines(1);
        deteccion.setEllipsize(android.text.TextUtils.TruncateAt.END);
        filaEstadoChat.addView(deteccion,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaEstadoChat.addView(Ui.btn(this, "Cambiar ▾", false, v -> dialogoModeloChat(deteccion)));
        c.addView(filaEstadoChat);
        // Conversación a pantalla completa: todo el alto que sobra entre
        // la fila de estado y los controles de abajo, con su propio scroll.
        LinearLayout mensajes = Ui.col(this);
        for (String[] m : mensajesChat) mensajes.addView(burbuja(m[0], m[1], m.length > 2 ? m[2] : ""));
        if (mensajesChat.isEmpty()) mensajes.addView(Ui.tarjeta(this,
                Ui.tv(this, motorActivo()
                        ? "Hola, estoy listo. Puedo ayudarte a programar, auditar o ejecutar comandos en la Terminal. ¿En qué trabajamos hoy?"
                        : "Inicia el motor en Ajustes para chatear con los modelos reales.", 14, Tema.tenue, false)));
        android.widget.ScrollView scrollMensajes = Ui.scroll(this, mensajes);
        scrollMensajes.setFillViewport(true);
        // v1.5.0: sin campo «Escribir mensaje». La conversación va
        // dentro de un contorno futurista claro y se escribe
        // directamente dentro, como en la terminal: tocar abre el
        // teclado, Enter o la tecla Enviar manda.
        android.widget.EditText entrada = new android.widget.EditText(this);
        entradaDictado = entrada;
        entrada.setHint("Toca aquí y escribe directamente… Enter envía");
        entrada.setHintTextColor(Tema.tenue);
        entrada.setTextColor(Tema.texto);
        entrada.setTextSize(15);
        entrada.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        entrada.setGravity(Gravity.TOP | Gravity.START);
        entrada.setSingleLine(false);
        entrada.setMinLines(3);
        entrada.setPadding(Ui.dp(this, 12), Ui.dp(this, 10),
                Ui.dp(this, 12), Ui.dp(this, 10));
        entrada.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
        entrada.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        Runnable enviar = () -> {
            enviarChat(entrada, mensajes, deteccion);
            scrollMensajes.post(() -> scrollMensajes.fullScroll(View.FOCUS_DOWN));
        };
        entrada.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) {
                enviar.run();
                return true;
            }
            return false;
        });
        entrada.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == android.view.KeyEvent.ACTION_DOWN
                    && (keyCode == android.view.KeyEvent.KEYCODE_ENTER
                    || keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                enviar.run();
                return true;
            }
            return false;
        });
        LinearLayout contornoChat = Ui.col(this);
        GradientDrawable fondoContorno = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xE6050818, 0xE60A1226, 0xE6050818});
        fondoContorno.setCornerRadius(Ui.dp(this, 16));
        fondoContorno.setStroke(Ui.dp(this, 2), Omega.CIAN);
        contornoChat.setBackground(fondoContorno);
        int altoChat = (int) (getResources().getDisplayMetrics().heightPixels * 0.58);
        LinearLayout.LayoutParams lpContorno = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, altoChat);
        lpContorno.setMargins(Ui.dp(this, 10), Ui.dp(this, 6),
                Ui.dp(this, 10), Ui.dp(this, 6));
        contornoChat.setLayoutParams(lpContorno);
        LinearLayout cabConversacion = Ui.row(this);
        cabConversacion.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 6));
        cabConversacion.addView(Ui.tv(this, "Conversación", 18, Tema.texto, true));
        TextView chipRouter = Ui.tv(this, "  router local  ", 12, Omega.CIAN, true);
        chipRouter.setBackground(Clon.chipContorno(this, Clon.CIAN));
        chipRouter.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.setMargins(Ui.dp(this, 10), 0, 0, 0);
        chipRouter.setLayoutParams(chipLp);
        chipRouter.setOnClickListener(v -> dialogoModeloChat(deteccion));
        cabConversacion.addView(chipRouter);
        contornoChat.addView(cabConversacion);
        contornoChat.addView(scrollMensajes, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        View separador = new View(this);
        separador.setBackgroundColor(Omega.CIAN);
        contornoChat.addView(separador, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        contornoChat.addView(entrada);
        View.OnClickListener tocarConversacion = v -> {
            entrada.requestFocus();
            entrada.setSelection(entrada.getText().length());
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                            getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(entrada,
                    android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        };
        mensajes.setOnClickListener(tocarConversacion);
        scrollMensajes.setOnClickListener(tocarConversacion);
        contornoChat.setOnClickListener(tocarConversacion);
        c.addView(contornoChat);
        scrollMensajes.post(() -> scrollMensajes.fullScroll(View.FOCUS_DOWN));
        // Controles imagen 003: una fila de 5 tiles con assets exactos;
        // Micrófono: dictado real del sistema (v1.8.4).
        LinearLayout filaCtl = Ui.row(this);
        filaCtl.setPadding(Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 7), Ui.dp(this, 4));
        String[][] controlesChat = {
                {"asset_chat_adjuntar", "Adjuntar"}, {"asset_chat_ajustes", "Ajustes"},
                {"asset_chat_microfono", "Micrófono"}, {"asset_chat_sugerir", "Sugerir código"},
                {"asset_chat_limpiar", "Limpiar"}};
        int[] acentosChat = {Clon.CIAN, Clon.VIOLETA, Clon.VIOLETA, Clon.CIAN, Clon.MAGENTA};
        for (int i = 0; i < controlesChat.length; i++) {
            String nombreCtl = controlesChat[i][1];
            LinearLayout colCtl = Ui.col(this);
            colCtl.setGravity(Gravity.CENTER_HORIZONTAL);
            colCtl.setBackground(Clon.cristal(this, acentosChat[i], 16f, false));
            colCtl.setPadding(Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 8));
            if (Clon.hayAsset(this, controlesChat[i][0]))
                colCtl.addView(Clon.asset(this, controlesChat[i][0], 44));
            TextView nCtl = Ui.uniforme(Ui.tv(this, nombreCtl, 12.5f, Tema.texto, true), 2);
            nCtl.setGravity(Gravity.CENTER);
            colCtl.addView(nCtl);
            View proxCtl = Omega.proximamente(this);
            proxCtl.setVisibility(View.INVISIBLE); // v1.8.4 dictado real
            colCtl.addView(proxCtl);
            LinearLayout.LayoutParams ctlLp = new LinearLayout.LayoutParams(
                    0, Ui.dp(this, 118), 1);
            ctlLp.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            colCtl.setLayoutParams(ctlLp);
            colCtl.setOnClickListener(v -> {
                switch (nombreCtl) {
                    case "Adjuntar":
                        pedirArchivo((uri, nombre) -> {
                            String texto = leerTexto(uri, 60000);
                            entrada.setText(entrada.getText() + "\n[Archivo " + nombre + "]\n" + texto);
                            entrada.requestFocus();
                            entrada.setSelection(entrada.getText().length());
                        });
                        break;
                    case "Ajustes": irA("ajustes"); break;
                    case "Micrófono": {
                        Intent voz = new Intent(
                                android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                        voz.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                        voz.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "es-MX");
                        voz.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,
                                "Dicta tu mensaje");
                        if (voz.resolveActivity(getPackageManager()) != null)
                            startActivityForResult(voz, 44);
                        else Ui.toast(this,
                                "Este teléfono no tiene reconocedor de voz del sistema");
                        break;
                    }
                    case "Sugerir código":
                        entrada.setText("Crea una función que detecte la latencia de una API y cambie al modelo de respaldo si supera los 800 ms.");
                        entrada.setSelection(entrada.getText().length());
                        break;
                    default:
                        mensajesChat.clear();
                        irA("chat");
                        break;
                }
            });
            Clon.animarPresion(colCtl);
            filaCtl.addView(colCtl);
        }
        c.addView(filaCtl);
        return c;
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
        if (!rol.equals("user") && Clon.hayAsset(this, "asset_chat_logo_burbuja"))
            fila.addView(Clon.asset(this, "asset_chat_logo_burbuja", 44));
        else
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
        // 102 Cambiar modelo Chat clonado (diálogo real).
        mostrarDialogoClon(alCerrar -> construirDialogo102(() -> {
            if (deteccion != null) deteccion.setText("Modelo " + modeloChat);
            irA(seccionActual);
        }, alCerrar));
    }

    private void enviarChat(android.widget.EditText entrada, LinearLayout mensajes, TextView deteccion) {
        String texto = entrada.getText().toString().trim();
        if (texto.isEmpty()) return;
        if (!motorActivo()) { Ui.toast(this, "Inicia el motor en Ajustes"); return; }
        String modo = detectarModo(texto);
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
                pensando.setText(renderMarkdown(resp));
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

    // ---------------- DIÁLOGOS 101-108 clonados ----------------
    // Organización tal cual cada imagen + assets exactos recortados,
    // sobre el módulo real conservado debajo (opción 2 de la skill,
    // honesto: no desde cero ni 1:1). El mismo constructor sirve
    // para el diálogo real y para su pantalla dialogo:<clave>
    // (captura CI), como se hizo con el 100. Datos reales; lo que
    // no tiene capacidad real lleva PRÓXIMAMENTE rojo y motivo.

    private LinearLayout cabDialogoClon(String asset, String titulo,
            String sub, Runnable alCerrar) {
        LinearLayout cab = Ui.row(this);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(this, asset)) cab.addView(Clon.asset(this, asset, 64));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        textos.addView(Ui.tv(this, titulo, 21, Tema.texto, true));
        textos.addView(Ui.tv(this, sub, 12.5f, Tema.tenue, false));
        cab.addView(textos, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView x = Ui.tv(this, "✕", 18, Omega.CIAN, true);
        x.setGravity(Gravity.CENTER);
        x.setBackground(Clon.chipContorno(this, Clon.CIAN));
        x.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.dp(this, 42), Ui.dp(this, 42)));
        x.setOnClickListener(v -> { if (alCerrar != null) alCerrar.run(); });
        Clon.animarPresion(x);
        cab.addView(x);
        return cab;
    }

    private View filaDialogoClon(String asset, String nombre, String sub,
            boolean prox, boolean sel, View.OnClickListener accion) {
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setBackground(Clon.cristal(this,
                sel ? Clon.VIOLETA : Clon.CIAN, 18f, sel));
        fila.setPadding(Ui.dp(this, 10), Ui.dp(this, 8),
                Ui.dp(this, 12), Ui.dp(this, 8));
        if (Clon.hayAsset(this, asset)) fila.addView(Clon.asset(this, asset, 58));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        textos.addView(Ui.tv(this, nombre, 17, Tema.texto, true));
        if (prox) {
            TextView p = Omega.proximamente(this);
            p.setGravity(Gravity.START);
            textos.addView(p);
        }
        if (sub != null) textos.addView(Ui.tv(this, sub, 12, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView marca = Ui.tv(this, sel ? "✓" : "○", 20,
                sel ? Omega.CIAN : Tema.tenue, true);
        marca.setGravity(Gravity.CENTER);
        marca.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.dp(this, 40), Ui.dp(this, 40)));
        fila.addView(marca);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Ui.dp(this, prox ? 104 : 92));
        lp.setMargins(Ui.dp(this, 2), Ui.dp(this, 5),
                Ui.dp(this, 2), Ui.dp(this, 5));
        fila.setLayoutParams(lp);
        fila.setOnClickListener(accion);
        Clon.animarPresion(fila);
        return fila;
    }

    private View botonesDialogoClon(String txtCancelar, String txtOk,
            boolean okPeligro, Runnable alCancelar, Runnable alOk) {
        LinearLayout fila = Ui.row(this);
        Button cancelar = Ui.btn(this, "✕  " + txtCancelar, false,
                v -> { if (alCancelar != null) alCancelar.run(); });
        cancelar.setBackground(Clon.botonContorno(this, Clon.ERROR, 16f));
        cancelar.setTextColor(0xFFF2A0A4);
        cancelar.setLayoutParams(new LinearLayout.LayoutParams(
                0, Ui.dp(this, 58), 1f));
        fila.addView(cancelar);
        Button ok = Ui.btn(this, (okPeligro ? "■  " : "✓  ") + txtOk, true,
                v -> { if (alOk != null) alOk.run(); });
        if (okPeligro) {
            ok.setBackground(Clon.botonRelleno(this,
                    0xFFE4575C, 0xFF8E1F2F, 16f));
            ok.setTextColor(0xFFFFFFFF);
        }
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(
                0, Ui.dp(this, 58), 1f);
        okLp.setMargins(Ui.dp(this, 10), 0, 0, 0);
        ok.setLayoutParams(okLp);
        fila.addView(ok);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        fila.setLayoutParams(lp);
        return fila;
    }

    private void mostrarDialogoClon(java.util.function.Function<Runnable, View> constructor) {
        final android.app.AlertDialog[] holder = new android.app.AlertDialog[1];
        View vista = constructor.apply(() -> {
            if (holder[0] != null) holder[0].dismiss();
        });
        android.widget.ScrollView scroll = Ui.scroll(this, vista);
        holder[0] = Ui.dialogo(this).setView(scroll).create();
        holder[0].show();
    }

    private LinearLayout raizDialogoClon(String titulo, String migas,
            String seccionPadre) {
        LinearLayout root = Ui.col(this);
        root.setPadding(Ui.dp(this, 10), Ui.dp(this, 6),
                Ui.dp(this, 10), Ui.dp(this, 6));
        TextView m = Ui.tv(this, migas, 13, Omega.CIAN, true);
        m.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 2));
        root.addView(m);
        TextView t = Ui.tv(this, titulo, 28, Tema.texto, true);
        t.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), Ui.dp(this, 8));
        root.addView(t);
        return root;
    }

    // ---- 101 Ordenar catálogo local ----
    private long fechaDescargaLocal(String nombre) {
        JSONArray arr = modelosLocales();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && nombre.equals(o.optString("nombre")))
                return o.optLong("fecha", 0);
        }
        return 0;
    }

    private View construirDialogo101(String ordenActual,
            java.util.function.Consumer<String> alAplicar, Runnable alCerrar) {
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 12), Ui.dp(this, 10),
                Ui.dp(this, 12), Ui.dp(this, 10));
        col.addView(cabDialogoClon("asset_d101_ordenar",
                "Ordenar catálogo local",
                "Elige el criterio para mostrar tus modelos", alCerrar));
        final String[] sel = {ordenActual};
        LinearLayout filas = Ui.col(this);
        col.addView(filas);
        final Runnable[] pintar = new Runnable[1];
        pintar[0] = () -> {
            filas.removeAllViews();
            boolean esNombre = "Nombre A-Z".equals(sel[0]);
            boolean esTamano = sel[0].startsWith("Tamaño");
            boolean esCompat = sel[0].startsWith("Recomendados");
            boolean esFecha = "Fecha de descarga".equals(sel[0]);
            filas.addView(filaDialogoClon("asset_d101_az", "Nombre A-Z",
                    "Orden alfabético de la A a la Z", false, esNombre,
                    v -> { sel[0] = "Nombre A-Z"; pintar[0].run(); }));
            filas.addView(filaDialogoClon("asset_d101_tamano", "Tamaño",
                    esTamano && "Tamaño mayor".equals(sel[0])
                            ? "De mayor a menor · toca otra vez para invertir"
                            : "De menor a mayor · toca otra vez para invertir",
                    false, esTamano, v -> {
                        sel[0] = "Tamaño menor".equals(sel[0])
                                ? "Tamaño mayor" : "Tamaño menor";
                        pintar[0].run();
                    }));
            filas.addView(filaDialogoClon("asset_d101_compat",
                    "Compatibilidad",
                    esCompat ? "Modelos compatibles primero · "
                            + sel[0] + " · toca para cambiar el mínimo"
                            : "Modelos compatibles primero",
                    false, esCompat, v -> {
                        String[] umbrales = {"Recomendados 100 %",
                                "Recomendados 90 %", "Recomendados 80 %",
                                "Recomendados 60 %", "Recomendados 50 %"};
                        int idx = 4;
                        for (int i = 0; i < umbrales.length; i++)
                            if (umbrales[i].equals(sel[0])) idx = i;
                        sel[0] = esCompat
                                ? umbrales[(idx + 1) % umbrales.length]
                                : umbrales[idx];
                        pintar[0].run();
                    }));
            filas.addView(filaDialogoClon("asset_d101_fecha",
                    "Fecha de descarga",
                    "Más recientes primero · " + modelosLocales().length()
                            + " descargado(s) en este dispositivo",
                    false, esFecha,
                    v -> { sel[0] = "Fecha de descarga"; pintar[0].run(); }));
        };
        pintar[0].run();
        col.addView(botonesDialogoClon("Cancelar", "Aplicar", false,
                alCerrar, () -> {
                    if (alAplicar != null) alAplicar.accept(sel[0]);
                    if (alCerrar != null) alCerrar.run();
                }));
        return col;
    }

    private View vistaDialogo101() {
        LinearLayout root = raizDialogoClon("Ordenar catálogo local",
                "Diálogos  ›  Ordenar catálogo local", "ia-local");
        final String[] orden = {"Recomendados 50 %"};
        LinearLayout tarjeta = Ui.col(this);
        final Runnable[] repintar = new Runnable[1];
        repintar[0] = () -> {
            tarjeta.removeAllViews();
            tarjeta.addView(construirDialogo101(orden[0], nuevo -> {
                orden[0] = nuevo;
                Ui.toast(this, "Orden aplicado: " + nuevo
                        + " · el catálogo real va debajo");
                repintar[0].run();
            }, () -> irA("ia-local")));
        };
        repintar[0].run();
        root.addView(Ui.tarjeta(this, tarjeta));
        root.addView(Ui.tv(this, "Módulo real conservado", 15,
                Tema.texto, true));
        root.addView(contenidoIaLocal(true));
        envolverViejo(root, root.getChildCount() - 2, "Módulo real", "Contenido real íntegro", "Diálogos  ›  Módulo real");
        return Ui.scroll(this, root);
    }

    // ---- 102 Cambiar modelo Chat ----
    private View construirDialogo102(Runnable alAplicar, Runnable alCerrar) {
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 12), Ui.dp(this, 10),
                Ui.dp(this, 12), Ui.dp(this, 10));
        col.addView(cabDialogoClon("asset_d102_hero", "Cambiar modelo",
                "Elige el modelo para esta conversación", alCerrar));
        LinearLayout actual = Ui.row(this);
        actual.setGravity(Gravity.CENTER_VERTICAL);
        actual.setBackground(Clon.cristal(this, Clon.CIAN, 16f, false));
        actual.setPadding(Ui.dp(this, 14), Ui.dp(this, 10),
                Ui.dp(this, 14), Ui.dp(this, 10));
        actual.addView(Ui.tv(this, "Modelo actual", 14, Tema.tenue, false),
                new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        actual.addView(Ui.tv(this, modeloChat
                + ("auto".equals(modeloChat) ? "  ⚡ AUTO" : ""),
                15, Omega.CIAN, true));
        LinearLayout.LayoutParams actualLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        actualLp.setMargins(Ui.dp(this, 2), Ui.dp(this, 8),
                Ui.dp(this, 2), Ui.dp(this, 8));
        actual.setLayoutParams(actualLp);
        col.addView(actual);
        final String[] sel = {modeloChat};
        LinearLayout filas = Ui.col(this);
        col.addView(filas);
        final Runnable[] pintar = new Runnable[1];
        pintar[0] = () -> {
            filas.removeAllViews();
            filas.addView(filaDialogoClon("asset_d102_auto", "Automático",
                    "RECOMENDADO · Detecta el mejor modelo disponible",
                    false, "auto".equals(sel[0]),
                    v -> { sel[0] = "auto"; pintar[0].run(); }));
            filas.addView(filaDialogoClon("asset_d102_smol", "SmolLM2",
                    "Ligero · Rápido · Local · falta runtime llama.cpp ARM64",
                    true, false, v -> Ui.toast(this,
                            "PRÓXIMAMENTE: SmolLM2 local sin runtime "
                                    + "llama.cpp ARM64 dentro de la APK")));
            filas.addView(filaDialogoClon("asset_d102_qwen", "Qwen3",
                    "Equilibrado · Multilingüe · falta runtime llama.cpp ARM64",
                    true, false, v -> Ui.toast(this,
                            "PRÓXIMAMENTE: Qwen3 local sin runtime "
                                    + "llama.cpp ARM64 dentro de la APK")));
            filas.addView(filaDialogoClon("asset_d102_local", "Modelo local",
                    modelosLocales().length() + " descargado(s) · "
                            + "descargar y gestionar en IA local",
                    false, false, v -> {
                        if (alCerrar != null) alCerrar.run();
                        irA("ia-local");
                    }));
            // Conservado debajo de la imagen: fusión y modelos reales
            // del motor, seleccionables de verdad.
            filas.addView(Ui.tv(this, "Modelos reales del motor", 14,
                    Tema.texto, true));
            filas.addView(filaDialogoClon("asset_d102_auto", "Fusión",
                    "Varios modelos del router", false,
                    "fusion".equals(sel[0]),
                    v -> { sel[0] = "fusion"; pintar[0].run(); }));
            int mostrados = 0;
            for (int i = 0; i < modelosCache.length() && mostrados < 20; i++) {
                JSONObject m = modelosCache.optJSONObject(i);
                if (m == null || !m.optBoolean("enabled", true)) continue;
                final String id = m.optString("modelId");
                if (id.isEmpty()) continue;
                mostrados++;
                String sub = nombreProveedor(m.optString("platform"));
                if (m.optInt("contextWindow") > 0)
                    sub += " · " + fmtNum(m.optInt("contextWindow")) + " ctx";
                filas.addView(filaDialogoClon("asset_d102_qwen", id, sub,
                        false, id.equals(sel[0]),
                        v -> { sel[0] = id; pintar[0].run(); }));
            }
            if (mostrados == 0) filas.addView(Ui.tv(this,
                    motorActivo()
                            ? "El motor no devolvió modelos activos todavía"
                            : "Motor " + MotorService.estado
                                    + ": inicia el servidor para listar "
                                    + "modelos reales",
                    12.5f, Tema.tenue, false));
        };
        pintar[0].run();
        col.addView(botonesDialogoClon("Cancelar", "Aceptar", false,
                alCerrar, () -> {
                    modeloChat = sel[0];
                    if (alAplicar != null) alAplicar.run();
                    if (alCerrar != null) alCerrar.run();
                }));
        return col;
    }

    private View vistaDialogo102() {
        LinearLayout root = raizDialogoClon("Cambiar modelo Chat",
                "Diálogos  ›  Cambiar modelo Chat", "chat");
        LinearLayout tarjeta = Ui.col(this);
        final Runnable[] repintar = new Runnable[1];
        repintar[0] = () -> {
            tarjeta.removeAllViews();
            tarjeta.addView(construirDialogo102(() -> {
                Ui.toast(this, "Modelo de Chat: " + modeloChat);
                repintar[0].run();
            }, () -> irA("chat")));
        };
        repintar[0].run();
        root.addView(Ui.tarjeta(this, tarjeta));
        root.addView(Ui.tv(this, "Módulo real conservado", 15,
                Tema.texto, true));
        root.addView(vistaChat());
        envolverViejo(root, root.getChildCount() - 2, "Módulo real", "Contenido real íntegro", "Diálogos  ›  Módulo real");
        return Ui.scroll(this, root);
    }

    // ---- 103 Confirmar detener servidor ----
    private View construirDialogo103(Runnable alCerrar) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 14),
                Ui.dp(this, 16), Ui.dp(this, 12));
        if (Clon.hayAsset(this, "asset_d103_servidor"))
            col.addView(Clon.asset(this, "asset_d103_servidor", 150));
        TextView titulo = Ui.tv(this, "¿Detener el servidor?", 24,
                Tema.texto, true);
        titulo.setGravity(Gravity.CENTER);
        col.addView(titulo);
        TextView sub = Ui.tv(this, "Se cerrarán las conexiones activas\n"
                + "del puerto " + Red.PUERTO_MOTOR + ".", 14,
                Tema.tenue, false);
        sub.setGravity(Gravity.CENTER);
        col.addView(sub);
        TextView estado = Ui.tv(this, "Estado real: " + MotorService.estado
                + " · " + Red.ENDPOINT_V1, 12,
                motorActivo() ? Tema.exito : Tema.tenue, true);
        estado.setGravity(Gravity.CENTER);
        col.addView(estado);
        col.addView(botonesDialogoClon("Cancelar", "Detener servidor",
                true, alCerrar, () -> {
                    if (motorActivo()
                            || "INICIANDO".equals(MotorService.estado)) {
                        detenerMotor();
                        Ui.toast(this, "Deteniendo servidor…");
                    } else {
                        Ui.toast(this, "El servidor ya está detenido ("
                                + MotorService.estado + ")");
                    }
                    if (alCerrar != null) alCerrar.run();
                }));
        return col;
    }

    private View vistaDialogo103() {
        LinearLayout root = raizDialogoClon("Confirmar detener servidor",
                "Diálogos  ›  Confirmar detener servidor", "inicio");
        LinearLayout tarjeta = Ui.col(this);
        final Runnable[] repintar = new Runnable[1];
        repintar[0] = () -> {
            tarjeta.removeAllViews();
            tarjeta.addView(construirDialogo103(() -> irA("inicio")));
        };
        repintar[0].run();
        root.addView(Ui.tarjeta(this, tarjeta));
        root.addView(Ui.tv(this, "Módulo real conservado", 15,
                Tema.texto, true));
        root.addView(detalleServidorInicio());
        envolverViejo(root, root.getChildCount() - 2, "Módulo real", "Contenido real íntegro", "Diálogos  ›  Módulo real");
        return Ui.scroll(this, root);
    }

    // ---- 104 Compartir endpoint ----
    private android.graphics.Bitmap qrEndpoint(String texto) {
        try {
            com.google.zxing.qrcode.QRCodeWriter writer =
                    new com.google.zxing.qrcode.QRCodeWriter();
            com.google.zxing.common.BitMatrix matriz = writer.encode(texto,
                    com.google.zxing.BarcodeFormat.QR_CODE, 640, 640);
            android.graphics.Bitmap bmp = android.graphics.Bitmap
                    .createBitmap(640, 640,
                            android.graphics.Bitmap.Config.ARGB_8888);
            for (int y = 0; y < 640; y++)
                for (int x = 0; x < 640; x++)
                    bmp.setPixel(x, y, matriz.get(x, y)
                            ? 0xFF000000 : 0xFFFFFFFF);
            return bmp;
        } catch (Exception e) { return null; }
    }

    private View botonAnchoDialogo(String asset, String texto, int desde,
            int hasta, boolean contorno, View.OnClickListener accion) {
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.CENTER);
        fila.setBackground(contorno
                ? Clon.botonContorno(this, Clon.ERROR, 16f)
                : Clon.botonRelleno(this, desde, hasta, 16f));
        fila.setPadding(Ui.dp(this, 14), Ui.dp(this, 8),
                Ui.dp(this, 14), Ui.dp(this, 8));
        if (Clon.hayAsset(this, asset)) fila.addView(Clon.asset(this, asset, 40));
        TextView t = Ui.tv(this, texto, 18, 0xFFFFFFFF, true);
        t.setPadding(Ui.dp(this, 12), 0, 0, 0);
        fila.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 62));
        lp.setMargins(Ui.dp(this, 2), Ui.dp(this, 5),
                Ui.dp(this, 2), Ui.dp(this, 5));
        fila.setLayoutParams(lp);
        fila.setOnClickListener(accion);
        Clon.animarPresion(fila);
        return fila;
    }

    private View construirDialogo104(Runnable alCerrar) {
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 14), Ui.dp(this, 10),
                Ui.dp(this, 14), Ui.dp(this, 12));
        col.addView(cabDialogoClon("asset_d104_compartir",
                "Compartir endpoint",
                "Diálogos  ›  Compartir endpoint", alCerrar));
        TextView sub = Ui.tv(this, "Escanea el código QR para conectar\n"
                + "otros dispositivos a este endpoint.", 13.5f,
                Tema.tenue, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        col.addView(sub);
        android.graphics.Bitmap qr = qrEndpoint(Red.ENDPOINT_V1);
        if (qr != null) {
            android.widget.ImageView img = new android.widget.ImageView(this);
            img.setImageBitmap(qr);
            img.setBackgroundColor(0xFFFFFFFF);
            int pad = Ui.dp(this, 10);
            img.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 240), Ui.dp(this, 240));
            qrLp.gravity = Gravity.CENTER_HORIZONTAL;
            img.setLayoutParams(qrLp);
            col.addView(img);
        } else {
            col.addView(Ui.tv(this, "PRÓXIMAMENTE: no se pudo generar "
                    + "el QR en este dispositivo", 13, Omega.ROJO_PROXIMAMENTE,
                    true));
        }
        LinearLayout filaUrl = Ui.row(this);
        filaUrl.setGravity(Gravity.CENTER_VERTICAL);
        filaUrl.setBackground(Clon.cristal(this, Clon.CIAN, 16f, false));
        filaUrl.setPadding(Ui.dp(this, 10), Ui.dp(this, 8),
                Ui.dp(this, 12), Ui.dp(this, 8));
        if (Clon.hayAsset(this, "asset_d104_enlace"))
            filaUrl.addView(Clon.asset(this, "asset_d104_enlace", 42));
        TextView url = Ui.tv(this, Red.ENDPOINT_V1, 16, Tema.texto, true);
        url.setPadding(Ui.dp(this, 10), 0, 0, 0);
        filaUrl.addView(url, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaUrl.addView(Ui.tv(this, "⧉", 18, Omega.CIAN, true));
        filaUrl.setOnClickListener(v -> copiar(Red.ENDPOINT_V1));
        Clon.animarPresion(filaUrl);
        LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        urlLp.setMargins(Ui.dp(this, 2), Ui.dp(this, 12),
                Ui.dp(this, 2), Ui.dp(this, 8));
        filaUrl.setLayoutParams(urlLp);
        col.addView(filaUrl);
        String ip = ipLocal();
        if (ip != null && !ip.isEmpty()) {
            TextView lan = Ui.tv(this, "Red local: http://" + ip + ":"
                    + Red.PUERTO_MOTOR + "/v1", 12.5f, Tema.tenue, false);
            lan.setGravity(Gravity.CENTER);
            lan.setOnClickListener(v -> copiar("http://" + ip + ":"
                    + Red.PUERTO_MOTOR + "/v1"));
            col.addView(lan);
        }
        col.addView(botonAnchoDialogo("asset_d104_copiar", "Copiar",
                Clon.CIAN, Clon.AZUL, false,
                v -> copiar(Red.ENDPOINT_V1)));
        col.addView(botonAnchoDialogo("asset_d104_enviar", "Compartir",
                Clon.VIOLETA, Clon.MAGENTA, false, v -> {
                    try {
                        Intent i = new Intent(Intent.ACTION_SEND);
                        i.setType("text/plain");
                        i.putExtra(Intent.EXTRA_TEXT, Red.ENDPOINT_V1);
                        startActivity(Intent.createChooser(i,
                                "Compartir endpoint"));
                    } catch (Exception e) {
                        Ui.toast(this, "No se pudo compartir: "
                                + e.getMessage());
                    }
                }));
        col.addView(botonAnchoDialogo("asset_d104_cerrar", "Cerrar",
                0, 0, true,
                v -> { if (alCerrar != null) alCerrar.run(); }));
        TextView pie = Ui.tv(this, (motorActivo() ? "● " : "○ ")
                + "Conexión local · Red local · servidor "
                + MotorService.estado, 12,
                motorActivo() ? Tema.exito : Tema.tenue, true);
        pie.setGravity(Gravity.CENTER);
        pie.setPadding(0, Ui.dp(this, 8), 0, 0);
        col.addView(pie);
        return col;
    }

    private View vistaDialogo104() {
        LinearLayout root = raizDialogoClon("Compartir endpoint",
                "Diálogos  ›  Compartir endpoint", "inicio");
        LinearLayout tarjeta = Ui.col(this);
        tarjeta.addView(construirDialogo104(() -> irA("inicio")));
        root.addView(Ui.tarjeta(this, tarjeta));
        root.addView(Ui.tv(this, "Módulo real conservado", 15,
                Tema.texto, true));
        root.addView(detalleServidorInicio());
        envolverViejo(root, root.getChildCount() - 2, "Módulo real", "Contenido real íntegro", "Diálogos  ›  Módulo real");
        return Ui.scroll(this, root);
    }


    // ---- 105 Puerto ocupado ----
    private View construirDialogo105(Runnable alCerrar) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 12));
        col.addView(cabDialogoClon("asset_d105_cabecera", "Puerto ocupado",
                "Diálogos  ›  Puerto ocupado", alCerrar));
        if (Clon.hayAsset(this, "asset_d105_hero"))
            col.addView(Clon.asset(this, "asset_d105_hero", 170));
        boolean ocupado = "ERROR".equals(MotorService.estado);
        TextView msg = Ui.tv(this, ocupado
                ? "El puerto " + Red.PUERTO_MOTOR + " ya está en uso por otro proceso."
                : "Estado real del puerto " + Red.PUERTO_MOTOR + ": "
                        + MotorService.estado + ".", 16, Tema.texto, true);
        msg.setGravity(Gravity.CENTER); col.addView(msg);
        TextView sub = Ui.tv(this, (MotorService.ultimoError.isEmpty()
                ? "Elige otro puerto o detén el proceso para iniciar el servidor."
                : MotorService.ultimoError), 13, Tema.tenue, false);
        sub.setGravity(Gravity.CENTER); col.addView(sub);
        LinearLayout campo = Ui.row(this);
        campo.setGravity(Gravity.CENTER_VERTICAL);
        campo.setBackground(Clon.cristal(this, Clon.CIAN, 16f, false));
        campo.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        if (Clon.hayAsset(this, "asset_d105_campo")) campo.addView(Clon.asset(this, "asset_d105_campo", 48));
        TextView puerto = Ui.tv(this, String.valueOf(Red.PUERTO_MOTOR), 26, Tema.texto, true);
        puerto.setPadding(Ui.dp(this, 14), 0, 0, 0); campo.addView(puerto);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 72));
        clp.setMargins(Ui.dp(this, 2), Ui.dp(this, 12), Ui.dp(this, 2), Ui.dp(this, 8));
        campo.setLayoutParams(clp); col.addView(campo);
        col.addView(botonAnchoDialogo("asset_d105_cambiar", "Cambiar puerto",
                Clon.CIAN, Clon.VIOLETA, false, v -> Ui.toast(this,
                "PRÓXIMAMENTE: el motor usa el puerto fijo " + Red.PUERTO_MOTOR
                        + "; cambiarlo exige parametrizar motor y endpoint")));
        TextView prox = Omega.proximamente(this); prox.setGravity(Gravity.CENTER); col.addView(prox);
        col.addView(botonAnchoDialogo("asset_d105_reintentar", "Reintentar",
                Clon.AZUL, Clon.VIOLETA, false, v -> {
                    if (alCerrar != null) alCerrar.run(); iniciarMotor(); }));
        col.addView(botonAnchoDialogo("asset_d105_cancelar", "Cancelar",
                0, 0, true, v -> { if (alCerrar != null) alCerrar.run(); }));
        return col;
    }
    private View vistaDialogo105() {
        LinearLayout root = raizDialogoClon("Puerto ocupado",
                "Diálogos  ›  Puerto ocupado", "inicio");
        LinearLayout tarjeta = Ui.col(this);
        tarjeta.addView(construirDialogo105(() -> irA("inicio")));
        root.addView(Ui.tarjeta(this, tarjeta));
        root.addView(Ui.tv(this, "Módulo real conservado", 15, Tema.texto, true));
        root.addView(detalleServidorInicio());
        envolverViejo(root, root.getChildCount() - 2, "Módulo real", "Contenido real íntegro", "Diálogos  ›  Módulo real");
        return Ui.scroll(this, root);
    }

    // ---- 106 Sin conexión ----
    private View construirDialogo106(Runnable alCerrar) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 12));
        col.addView(cabDialogoClon("asset_d106_hero", "Sin conexión",
                "Diálogos  ›  Sin conexión", alCerrar));
        if (Clon.hayAsset(this, "asset_d106_hero"))
            col.addView(Clon.asset(this, "asset_d106_hero", 190));
        boolean hay = hayConexion();
        TextView msg = Ui.tv(this, hay ? "Conexión detectada."
                : "No hay conexión a Internet.", 20, Tema.texto, true);
        msg.setGravity(Gravity.CENTER); col.addView(msg);
        TextView sub = Ui.tv(this, hay
                ? "Red activa detectada en este dispositivo."
                : "Comprueba tu red e inténtalo de nuevo.\nEl servidor local sigue disponible en "
                        + Red.HOST_MOTOR + " (" + MotorService.estado + ").",
                13.5f, Tema.tenue, false);
        sub.setGravity(Gravity.CENTER); col.addView(sub);
        col.addView(botonAnchoDialogo("asset_d106_reintentar", "Reintentar",
                Clon.CIAN, Clon.VIOLETA, false, v -> {
                    Ui.toast(this, hayConexion() ? "Conexión recuperada"
                            : "Sigue sin conexión");
                    if (alCerrar != null) alCerrar.run(); irA("inicio"); }));
        col.addView(botonAnchoDialogo("asset_d106_sinconexion", "Usar sin conexión",
                Clon.AZUL, Clon.VIOLETA, false, v -> {
                    Ui.toast(this, "Modo local: " + Red.ENDPOINT_V1);
                    if (alCerrar != null) alCerrar.run(); irA("inicio"); }));
        col.addView(botonAnchoDialogo("asset_d105_cancelar", "Cancelar",
                0, 0, true, v -> { if (alCerrar != null) alCerrar.run(); }));
        return col;
    }
    private View vistaDialogo106() {
        LinearLayout root = raizDialogoClon("Sin conexión",
                "Diálogos  ›  Sin conexión", "inicio");
        LinearLayout tarjeta = Ui.col(this);
        tarjeta.addView(construirDialogo106(() -> irA("inicio")));
        root.addView(Ui.tarjeta(this, tarjeta));
        root.addView(Ui.tv(this, "Módulo real conservado", 15, Tema.texto, true));
        root.addView(detalleServidorInicio());
        envolverViejo(root, root.getChildCount() - 2, "Módulo real", "Contenido real íntegro", "Diálogos  ›  Módulo real");
        return Ui.scroll(this, root);
    }

    // ---- 107 Primera configuración ----
    private View construirDialogo107(Runnable alCerrar) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 12));
        if (Clon.hayAsset(this, "asset_d107_engranaje"))
            col.addView(Clon.asset(this, "asset_d107_engranaje", 150));
        TextView titulo = Ui.tv(this, "Primera configuración", 25, Tema.texto, true);
        titulo.setGravity(Gravity.CENTER); col.addView(titulo);
        TextView migas = Ui.tv(this, "Diálogos  ›  Primera configuración",
                13, Omega.CIAN, true);
        migas.setGravity(Gravity.CENTER); col.addView(migas);
        col.addView(filaDialogoClon("asset_d107_servidor",
                "1. Inicia el servidor local",
                "Estado real: " + MotorService.estado + " · " + Red.HOST_MOTOR,
                false, motorActivo(), v -> { iniciarMotor(); }));
        col.addView(filaDialogoClon("asset_d107_clave", "2. Añade tus claves",
                clavesCache.length() + " clave(s) en la bóveda",
                false, clavesCache.length() > 0, v -> irA("claves")));
        col.addView(filaDialogoClon("asset_d107_modelo", "3. Elige un modelo",
                "Modelo de Chat: " + modeloChat + " · "
                        + modelosLocales().length() + " local(es)",
                false, !"auto".equals(modeloChat), v -> irA("modelos")));
        LinearLayout fila = Ui.row(this);
        Button empezar = Ui.btn(this, "➤  Empezar", true, v -> {
            Prefs.putBool("primeraConfiguracionHecha", true);
            if (alCerrar != null) alCerrar.run(); iniciarMotor(); });
        empezar.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, 58), 1f));
        fila.addView(empezar);
        Button omitir = Ui.btn(this, "Omitir", false, v -> {
            Prefs.putBool("primeraConfiguracionHecha", true);
            if (alCerrar != null) alCerrar.run(); irA("inicio"); });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, Ui.dp(this, 58), 1f);
        olp.setMargins(Ui.dp(this, 10), 0, 0, 0); omitir.setLayoutParams(olp);
        fila.addView(omitir); col.addView(fila);
        return col;
    }
    private View vistaDialogo107() {
        LinearLayout root = raizDialogoClon("Primera configuración",
                "Diálogos  ›  Primera configuración", "inicio");
        LinearLayout tarjeta = Ui.col(this);
        tarjeta.addView(construirDialogo107(() -> irA("inicio")));
        root.addView(Ui.tarjeta(this, tarjeta));
        root.addView(Ui.tv(this, "Módulo real conservado", 15, Tema.texto, true));
        root.addView(detalleServidorInicio());
        envolverViejo(root, root.getChildCount() - 2, "Módulo real", "Contenido real íntegro", "Diálogos  ›  Módulo real");
        return Ui.scroll(this, root);
    }

    // ---- 108 Actualizar aplicación ----
    private View construirDialogo108(Runnable alCerrar) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 12));
        if (Clon.hayAsset(this, "asset_d108_hero"))
            col.addView(Clon.asset(this, "asset_d108_hero", 175));
        TextView msg = Ui.tv(this, "Hay una nueva versión de FreeLLMAPI disponible.",
                16, Tema.texto, true);
        msg.setGravity(Gravity.CENTER); col.addView(msg);
        TextView sub = Ui.tv(this, "Descárgala e instálala cuando quieras;\n"
                + "no se actualizará sola.\nInstalada: " + Ui.version(this)
                + "\n" + Actualizador.estadoGuardado(), 13, Tema.tenue, false);
        sub.setGravity(Gravity.CENTER); col.addView(sub);
        LinearLayout filaProg = Ui.row(this);
        filaProg.setGravity(Gravity.CENTER_VERTICAL);
        ProgressBar barra = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100); barra.setProgress(0);
        filaProg.addView(barra, new LinearLayout.LayoutParams(0, Ui.dp(this, 22), 1f));
        TextView pct = Ui.tv(this, "  0 %", 18, Tema.texto, true);
        filaProg.addView(pct);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.setMargins(Ui.dp(this, 2), Ui.dp(this, 14), Ui.dp(this, 2), Ui.dp(this, 10));
        filaProg.setLayoutParams(plp); col.addView(filaProg);
        col.addView(botonAnchoDialogo("asset_d108_descargar", "Descargar e instalar",
                Clon.CIAN, Clon.VIOLETA, false, v -> {
                    Ui.toast(this, "Comprobando release real en "
                            + Actualizador.repoConfigurado() + "…");
                    Actualizador.comprobar(this, true, null); }));
        col.addView(botonAnchoDialogo("asset_d105_cancelar", "Ahora no",
                0, 0, true, v -> { if (alCerrar != null) alCerrar.run(); }));
        return col;
    }
    private View vistaDialogo108() {
        LinearLayout root = raizDialogoClon("Actualizar aplicación",
                "Diálogos  ›  Actualizar aplicación", "inicio");
        LinearLayout tarjeta = Ui.col(this);
        tarjeta.addView(construirDialogo108(() -> irA("inicio")));
        root.addView(Ui.tarjeta(this, tarjeta));
        root.addView(Ui.tv(this, "Módulo real conservado", 15, Tema.texto, true));
        root.addView(Actualizador.crearTarjetaRepo(this));
        envolverViejo(root, root.getChildCount() - 2, "Módulo real", "Contenido real íntegro", "Diálogos  ›  Módulo real");
        return Ui.scroll(this, root);
    }

    // ---------------- CLAVES (04) + IA LOCAL (15) ----------------
    private View vistaClaves() {
        LinearLayout c = Ui.col(this);


        // Rejilla 3x3 imagen 004, en su orden exacto, subtítulos con
        // datos reales de la bóveda (no los «Activo» de la imagen).
        int activasReales = 0;
        for (int i = 0; i < clavesCache.length(); i++) {
            JSONObject k = clavesCache.optJSONObject(i);
            if (k != null && k.optBoolean("enabled", true)) activasReales++;
        }
        final int activasFinal = activasReales;
        String[][] tilesClaves = {
                {"asset_clv_anadir", "Añadir clave", "Nueva conexión"},
                {"asset_clv_proveedores", "Proveedores", activasReales + " activos"},
                {"asset_clv_sinclave", "Sin clave", "Modo gratuito"},
                {"asset_clv_kilo", "Kilo", estadoProveedorClaves("kilo")},
                {"asset_clv_pollinations", "Pollinations", estadoProveedorClaves("pollinations")},
                {"asset_clv_llm7", "LLM7", estadoProveedorClaves("llm7")},
                {"asset_clv_ovh", "OVH", estadoProveedorClaves("ovh")},
                {"asset_clv_aihorde", "AI Horde", estadoProveedorClaves("horde")},
                {"asset_clv_probar", "Probar conexión", "Ping · :" + Red.PUERTO_MOTOR}};
        int[] acentosClaves = {Clon.CIAN, Clon.VIOLETA, Clon.MAGENTA, Clon.AZUL,
                Clon.CIAN, Clon.VIOLETA, Clon.AZUL, Clon.MAGENTA, Clon.CIAN};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                String nombreTile = tilesClaves[i][1];
                fila.addView(tileClon(tilesClaves[i][0], nombreTile, tilesClaves[i][2],
                        acentosClaves[i], false, v -> {
                            switch (nombreTile) {
                                case "Probar conexión":
                                    new Thread(() -> {
                                        int codigo = -1;
                                        try { codigo = Red.pingMotor(2500); } catch (Exception ignorado) { }
                                        final int codigoFinal = codigo;
                                        runOnUiThread(() -> Ui.toast(this, codigoFinal > 0
                                                ? "Ping real :" + Red.PUERTO_MOTOR + " · HTTP " + codigoFinal
                                                : "Sin respuesta del motor en :" + Red.PUERTO_MOTOR));
                                    }).start();
                                    break;
                                case "Añadir clave":
                                    dialogoAnadirClave();
                                    break;
                                case "Proveedores":
                                case "Sin clave":
                                    Ui.toast(this, motorActivo()
                                            ? clavesCache.length() + " claves · "
                                                    + activasFinal + " activas en la bóveda"
                                            : "Motor detenido: inicia el motor en Inicio");
                                    break;
                                default:
                                    Ui.toast(this, nombreTile + ": "
                                            + estadoProveedorClaves(nombreTile.toLowerCase(Locale.US)
                                                    .replace(" ", "")));
                                    break;
                            }
                        }));
            }
            c.addView(fila);
        }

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
        View bloqueProveedores = colSub(filaTitulo, lista);
        c.addView(filaSub("Tus proveedores", "Claves de la bóveda, probar y eliminar",
                "Claves  ›  Tus proveedores", () -> bloqueProveedores));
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
                Prefs.getBool(Prefs.K_DETECCION_AUTO, true)));
        alta.addView(filaAlta);
        alta.addView(Ui.tv(this, "Campo clave", 13, Tema.tenue, false));
        android.widget.EditText entradaClave = Ui.input(this, "Pega tu clave aquí...", true);
        TextView detectado = Ui.tv(this, "Proveedor: sin detectar", 13, Tema.tenue, false);
        final String[] proveedorSel = {""};
        entradaClave.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int cc) { }
            public void onTextChanged(CharSequence s, int a, int b, int cc) {
                if (!Prefs.getBool(Prefs.K_DETECCION_AUTO, true)) return;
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
        boolean detAuto = Prefs.getBool(Prefs.K_DETECCION_AUTO, true);
        filaDet.addView(Ui.btn(this, detAuto ? "● ACTIVA" : "○ INACTIVA", detAuto, v -> {
            Prefs.putBool(Prefs.K_DETECCION_AUTO, !Prefs.getBool(Prefs.K_DETECCION_AUTO, true));
            irA("claves");
        }));
        alta.addView(filaDet);
        alta.addView(detectado);
        alta.addView(Ui.filaBotones(this,
                Ui.btn(this, "Seleccionar proveedor ▾", false, v -> {
                    Ui.dialogo(this).setTitle("Proveedor")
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
                Ui.btn(this, "Catálogo Hugging Face ↗", false, v -> abrirUrl(
                        "https://huggingface.co/models?library=gguf"))));
        alta.addView(Ui.tv(this, "Modelos locales y de Hugging Face sin clave", 12, Tema.tenue, false));
        View tarjetaAlta = Ui.tarjeta(this, alta);
        c.addView(filaSub("Añadir clave", "Detección automática de proveedor",
                "Claves  ›  Añadir clave", () -> tarjetaAlta));
        return Ui.scroll(this, c);
    }


    /** Estado real de un proveedor en la bóveda para la rejilla 004. */
    private String estadoProveedorClaves(String clave) {
        for (int i = 0; i < clavesCache.length(); i++) {
            JSONObject k = clavesCache.optJSONObject(i);
            if (k != null && k.optString("platform").toLowerCase(Locale.US).contains(clave))
                return k.optBoolean("keyless") ? "Sin clave"
                        : (k.optBoolean("enabled", true) ? "● API · Activo" : "API · Inactivo");
        }
        return motorActivo() ? "Sin configurar" : "Motor detenido";
    }

    /** Diálogo Añadir clave (tile 004) con detección automática real. */
    private void dialogoAnadirClave() {
        android.widget.EditText entrada = Ui.input(this, "Pega tu clave aquí...", true);
        Ui.dialogo(this).setTitle("Añadir clave")
                .setView(entrada)
                .setPositiveButton("Guardar", (d, w) -> {
                    String clave = entrada.getText().toString().trim();
                    String proveedor = Api.detectarProveedor(clave);
                    if (clave.isEmpty() || proveedor.isEmpty()) {
                        Ui.toast(this, "Proveedor ambiguo: usa el formulario de abajo");
                        return;
                    }
                    if (!motorActivo()) { Ui.toast(this, "Inicia el motor primero"); return; }
                    Api.anadirClave(proveedor, clave, "", new Api.JCb() {
                        public void ok(JSONObject o) {
                            Ui.toast(MainActivity.this, "Clave guardada cifrada en el motor local");
                            irA("claves");
                        }
                        public void err(String m) {
                            Ui.toast(MainActivity.this, "No se guardó: " + m);
                        }
                    });
                })
                .setNegativeButton("Cancelar", null)
                .show();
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

    private void recargarClaves(LinearLayout lista, Runnable pintar) {
        Api.claves(new Api.ACb() {
            public void ok(JSONArray a) { clavesCache = a; pintar.run(); }
            public void err(String m) { Ui.toast(MainActivity.this, m); }
        });
    }

    private static final String[][] CATALOGO_LOCAL = {
            {"SmolLM2 360M Instruct Q4_K_M", "https://huggingface.co/bartowski/SmolLM2-360M-Instruct-GGUF/resolve/main/SmolLM2-360M-Instruct-Q4_K_M.gguf", "~271 MB", "Chat ligero"},
            {"Qwen2.5 0.5B Instruct Q4_K_M", "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf", "~490 MB", "Chat y código ligero"},
            {"Qwen3 0.6B Q4_K_M", "https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf", "~397 MB", "Razonamiento ligero"},
            {"Llama 3.2 1B Instruct Q4_K_M", "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf", "~810 MB", "Chat general"}};

    // Pantalla propia IA local (15)
    private View vistaIaLocalPantalla() {
        LinearLayout c = Ui.col(this);
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "—";
        c.addView(cabeceraGrande("⬇", Omega.VIOLETA, "AÑADIR IA LOCAL",
                "🤗 Catálogo Hugging Face · Modelos GGUF para ARM64 · sin nube",
                Omega.chipEstado(this, abi.toUpperCase(Locale.US) + " COMPATIBLE", true)));
        // 016 IA local: rejilla 3x3 exacta de la imagen; catálogo, descarga
        // y activación reales, RAM/almacenamiento reales; Inferencia
        // PRÓXIMAMENTE rojo (falta runtime llama.cpp ARM64).
        boolean iaActiva16 = Prefs.getBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, false)
                && modelosLocales().length() > 0;
        String modeloActivo16 = modelosLocales().length() > 0
                ? modelosLocales().optJSONObject(0) != null
                        ? modelosLocales().optJSONObject(0).optString("nombre", "—") : "—"
                : "Ninguno descargado";
        int mejorCompat16 = 0;
        for (String[] m : CATALOGO_LOCAL)
            mejorCompat16 = Math.max(mejorCompat16, compatibilidadLocal(m));
        String[][] tilesIal = {
                {"asset_ial_catalogo", "Catálogo GGUF",
                        CATALOGO_LOCAL.length + " modelos"},
                {"asset_ial_descargar", "Descargar modelo", "Reanudable 0–100"},
                {"asset_ial_modeloactivo", "Modelo activo", modeloActivo16},
                {"asset_ial_activar", "Activar", iaActiva16 ? "Activo ●" : "Servidor local"},
                {"asset_ial_desactivar", "Desactivar", iaActiva16 ? "Activo ahora" : "Inactivo"},
                {"asset_ial_compatibilidad", "Compatibilidad",
                        "Mejor " + mejorCompat16 + " % aquí"},
                {"asset_ial_ram", "RAM", ramDetalle()},
                {"asset_ial_almacenamiento", "Almacenamiento",
                        espacioLibreTexto() + " libres"},
                {"asset_ial_inferencia", "Inferencia", "GGUF en el teléfono"}};
        int[] acentosIal = {Omega.CIAN, Omega.CIAN, Tema.exito, Omega.CIAN,
                Tema.peligro, Omega.CIAN, Omega.CIAN, Omega.CIAN, Omega.VIOLETA};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                View.OnClickListener accion;
                switch (i) {
                    case 0: accion = v -> {
                            StringBuilder sb = new StringBuilder();
                            for (String[] m : CATALOGO_LOCAL)
                                sb.append("• ").append(m[0]).append(" · ").append(m[2])
                                        .append(" · compatibilidad ")
                                        .append(compatibilidadLocal(m)).append(" %\n");
                            Ui.dialogo(this).setTitle("Catálogo GGUF")
                                    .setMessage(sb.toString().trim())
                                    .setPositiveButton("Cerrar", null).show();
                        }; break;
                    case 1: accion = v -> Ui.toast(this,
                            "Elige el modelo en el catálogo de abajo y pulsa "
                                    + "Descargar: progreso real 0–100 y reanudable"); break;
                    case 2: accion = v -> Ui.dialogo(this).setTitle("Modelo activo")
                            .setMessage(modelosLocales().length() == 0
                                    ? "Ningún modelo GGUF descargado todavía."
                                    : modeloActivo16 + " · " + modelosLocales().length()
                                            + " modelo(s) descargado(s) · servidor local "
                                            + (iaActiva16 ? "ACTIVO" : "DESACTIVADO"))
                            .setPositiveButton("Cerrar", null).show(); break;
                    case 3: accion = v -> {
                            if (modelosLocales().length() == 0) {
                                Ui.toast(this, "Descarga primero un modelo GGUF "
                                        + "del catálogo de abajo");
                            } else {
                                Prefs.putBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, true);
                                Prefs.put(Prefs.K_HIBRIDO, "android");
                                Ui.toast(this, "Servidor local Android activado");
                                irA("ia-local");
                            }
                        }; break;
                    case 4: accion = v -> {
                            Prefs.putBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, false);
                            if ("android".equals(Prefs.get(Prefs.K_HIBRIDO, "freellmapi")))
                                Prefs.put(Prefs.K_HIBRIDO, "freellmapi");
                            Ui.toast(this, "Servidor local Android desactivado");
                            irA("ia-local");
                        }; break;
                    case 5: accion = v -> {
                            StringBuilder sb = new StringBuilder(fichaDispositivo())
                                    .append("\n\n");
                            for (String[] m : CATALOGO_LOCAL)
                                sb.append(detalleCompatibilidad(m)).append("\n");
                            Ui.dialogo(this).setTitle("Compatibilidad")
                                    .setMessage(sb.toString().trim())
                                    .setPositiveButton("Cerrar", null).show();
                        }; break;
                    case 6: accion = v -> Ui.dialogo(this).setTitle("RAM")
                            .setMessage("En uso: " + ramDetalle() + " (" + ramPorcentaje()
                                    + " %) · total " + ramTotalTexto())
                            .setPositiveButton("Cerrar", null).show(); break;
                    case 7: accion = v -> Ui.dialogo(this).setTitle("Almacenamiento")
                            .setMessage(espacioLibreTexto() + " libres · datos de la app: "
                                    + tamanoAppTexto())
                            .setPositiveButton("Cerrar", null).show(); break;
                    default: accion = v -> Ui.toast(this,
                            "PRÓXIMAMENTE: inferencia GGUF sin runtime llama.cpp ARM64 "
                                    + "dentro de la APK");
                }
                fila.addView(tileClon(tilesIal[i][0], tilesIal[i][1], tilesIal[i][2],
                        acentosIal[i], i == 3 && iaActiva16, accion, 178, 84, i == 8));
            }
            c.addView(fila);
        }
        c.addView(filaSub("Modelos GGUF", "Descargar y gestionar IA local",
                "IA local  ›  Modelos GGUF",
                () -> Ui.tarjeta(this, contenidoIaLocal(true))));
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
        col.addView(Ui.tv(this, "Catálogo Hugging Face GGUF para ARM64. Descarga reanudable con progreso 0–100 sincronizado (bytes y MB/s reales); si se cancela o falla, el parcial se conserva y «Reanudar» continúa donde iba. El 100 % solo aparece tras verificar e instalar el archivo.",
                12, Tema.tenue, false));
        if (pantallaPropia) col.addView(seccionAllUncensored());
        if (modelosLocales().length() > 0) {
            boolean activoLocal = Prefs.getBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, false);
            col.addView(Ui.tv(this, "Servidor local Android: "
                    + (activoLocal ? "ACTIVO" : "DESACTIVADO") + " · "
                    + modelosLocales().length() + " modelo(s) descargado(s). "
                    + "La inferencia GGUF sigue PRÓXIMAMENTE: falta runtime llama.cpp ARM64.",
                    12, activoLocal ? Tema.exito : Tema.tenue, true));
            col.addView(Ui.btn(this,
                    activoLocal ? "■ Desactivar servidor local" : "▶ Activar servidor local",
                    true, v -> {
                        boolean activar = !Prefs.getBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, false);
                        Prefs.putBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, activar);
                        if (activar) Prefs.put(Prefs.K_HIBRIDO, "android");
                        else if ("android".equals(Prefs.get(Prefs.K_HIBRIDO, "freellmapi")))
                            Prefs.put(Prefs.K_HIBRIDO, "freellmapi");
                        Ui.toast(this, activar
                                ? "Servidor local Android activado"
                                : "Servidor local Android desactivado");
                        irA(seccionActual);
                    }));
        }
        final String[] familiaSel = {"Todos"};
        final String[] ordenSel = {"Recomendados 50 %"};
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
            filaDisp.addView(Ui.tv(this, fichaDispositivo(), 12, Omega.CIAN, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            final Button[] btnOrden = new Button[1];
            btnOrden[0] = Ui.btn(this, "Ordenar: " + ordenSel[0] + " ▾", false, v ->
                // 101 Ordenar catálogo local clonado (diálogo real).
                mostrarDialogoClon(alCerrar -> construirDialogo101(ordenSel[0],
                        nuevo -> {
                            ordenSel[0] = nuevo;
                            btnOrden[0].setText("Ordenar: " + nuevo + " ▾");
                            pintarRef[0].run();
                        }, alCerrar)));
            filaDisp.addView(btnOrden[0]);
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
                if ("Nombre A-Z".equals(ordenSel[0])) {
                    Collections.sort(modelos, (a, b) ->
                            a[0].compareToIgnoreCase(b[0]));
                } else if ("Fecha de descarga".equals(ordenSel[0])) {
                    Collections.sort(modelos, (a, b) -> {
                        int c = Long.compare(fechaDescargaLocal(b[0]),
                                fechaDescargaLocal(a[0]));
                        return c != 0 ? c
                                : a[0].compareToIgnoreCase(b[0]);
                    });
                } else if (ordenSel[0].startsWith("Recomendados")) {
                    int umbral = Integer.parseInt(
                            ordenSel[0].replaceAll("[^0-9]", ""));
                    modelos.removeIf(m -> compatibilidadLocal(m) < umbral);
                    Collections.sort(modelos, (a, b) -> {
                        int c = Integer.compare(compatibilidadLocal(b),
                                compatibilidadLocal(a));
                        return c != 0 ? c
                                : Integer.compare(mbDe(a[2]), mbDe(b[2]));
                    });
                } else {
                    Collections.sort(modelos, (a, b) -> "Tamaño menor".equals(ordenSel[0])
                            ? Integer.compare(mbDe(a[2]), mbDe(b[2]))
                            : Integer.compare(mbDe(b[2]), mbDe(a[2])));
                }
                for (String[] m : modelos) lista.addView(Ui.tarjeta(this, filaModeloLocal(m)));
                if (modelos.isEmpty()) lista.addView(Ui.tarjeta(this,
                        Ui.tv(this, "Ningún modelo alcanza " + ordenSel[0]
                                + " en este dispositivo (sin inventar el 100 %)",
                                14, Tema.tenue, false)));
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

    // ---------------- ALL UNCENSORED AI (v1.5.0) ----------------
    // Mismo diseño futurista de FreeLLMAPI: tarjeta en Inicio junto a
    // Tipo de servidor y sección en IA local con las tarjetas/botones
    // de siempre. Catálogo de 51bodila/all-uncensored-ai (MIT), sin
    // ejecutar install.sh ni Ollama.

    private double ramGb() {
        try {
            android.app.ActivityManager am =
                    (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo mi =
                    new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return mi.totalMem / 1073741824.0;
        } catch (Exception e) { return 0; }
    }

    private List<String[]> catalogoAllUncensored() {
        File cache = new File(getFilesDir(), "all-uncensored-models.json");
        if (cache.isFile()) {
            try {
                String json = new String(java.nio.file.Files.readAllBytes(cache.toPath()),
                        java.nio.charset.StandardCharsets.UTF_8);
                List<String[]> lista = AllUncensored.desdeJson(json);
                if (!lista.isEmpty()) return lista;
            } catch (Exception ignored) { }
        }
        return new ArrayList<>(java.util.Arrays.asList(AllUncensored.EMBEBIDO));
    }

    private List<String[]> aptosAllUncensored() {
        return AllUncensored.aptos(catalogoAllUncensored(), ramGb());
    }

    private boolean allUncensoredDescargado() {
        String elegido = Prefs.get(Prefs.K_ALL_UNCENSORED_MODELO, "");
        JSONArray locales = modelosLocales();
        for (int i = 0; i < locales.length(); i++) {
            JSONObject o = locales.optJSONObject(i);
            if (o == null) continue;
            if (!elegido.isEmpty() && elegido.equals(o.optString("nombre"))) return true;
        }
        if (!elegido.isEmpty()) return false;
        for (String[] apto : aptosAllUncensored()) {
            String nombre = AllUncensored.filaDescarga(apto)[0];
            for (int i = 0; i < locales.length(); i++) {
                JSONObject o = locales.optJSONObject(i);
                if (o != null && nombre.equals(o.optString("nombre"))) return true;
            }
        }
        return false;
    }

    private void alternarAllUncensored() {
        boolean activo = Prefs.getBool(Prefs.K_ALL_UNCENSORED_ACTIVO, false);
        if (!activo && !allUncensoredDescargado()) {
            Ui.toast(this, "Descarga primero un modelo de All Uncensored AI");
            irA("ia-local");
            return;
        }
        Prefs.putBool(Prefs.K_ALL_UNCENSORED_ACTIVO, !activo);
        if (!activo) {
            Prefs.putBool(Prefs.K_SERVIDOR_LOCAL_ANDROID_ACTIVO, true);
            Prefs.put(Prefs.K_HIBRIDO, "android");
        }
        Ui.toast(this, !activo
                ? "All Uncensored AI activado"
                : "All Uncensored AI desactivado");
        irA(seccionActual);
    }

    /** Tarjeta All Uncensored clonación imagen 001: tile cerebro exacto,
     *  chip contorno violeta y botones Activar/Catálogo. El detalle
     *  (recomendado, PRÓXIMAMENTE inferencia) se conserva debajo. */
    private View tarjetaAllUncensoredInicio() {
        boolean activo = Prefs.getBool(Prefs.K_ALL_UNCENSORED_ACTIVO, false)
                && allUncensoredDescargado();
        List<String[]> aptos = aptosAllUncensored();
        LinearLayout col = Ui.col(this);
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.TOP);
        fila.addView(Clon.asset(this, "asset_tile_cerebro_all_uncensored", 76));
        LinearLayout textos = Ui.col(this);
        textos.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), 0, 0);
        textos.addView(Ui.tv(this, "All Uncensored AI", 20, Tema.texto, true));
        textos.addView(Ui.tv(this, "Modelos sin filtros · IA local", 13, Tema.tenue, false));
        LinearLayout filaChip = Ui.row(this);
        filaChip.setPadding(0, Ui.dp(this, 7), 0, 0);
        TextView chip = Ui.tv(this, activo ? "● ACTIVO" : "● DESACTIVADO", 11,
                activo ? Tema.exito : 0xFFB79CFF, true);
        chip.setBackground(Clon.chipContorno(this, activo ? Tema.exito : Clon.VIOLETA));
        chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
        filaChip.addView(chip);
        textos.addView(filaChip);
        fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(Ui.tv(this, "✦", 16, 0xFFB79CFF, true));
        col.addView(fila);
        LinearLayout botones = Ui.row(this);
        botones.setPadding(0, Ui.dp(this, 14), 0, 0);
        View activar = botonClon(activo ? "■  Desactivar" : "⚡  Activar", true, Clon.VIOLETA,
                v -> alternarAllUncensored());
        activar.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1));
        botones.addView(activar);
        View catalogo = botonClon("▦  Catálogo IA local", false, Clon.VIOLETA,
                v -> irA("ia-local"));
        LinearLayout.LayoutParams catLp = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1);
        catLp.setMargins(Ui.dp(this, 10), 0, 0, 0);
        catalogo.setLayoutParams(catLp);
        botones.addView(catalogo);
        col.addView(botones);
        col.addView(Omega.proximamente(this));
        View tarjeta = tarjetaCompacta(col);
        tarjeta.setBackground(Clon.cristal(this, Clon.VIOLETA, 20f, false));
        Clon.animarEntrada(tarjeta, 1);
        return tarjeta;
    }


    private View seccionAllUncensored() {
        LinearLayout col = Ui.col(this);
        boolean activo = Prefs.getBool(Prefs.K_ALL_UNCENSORED_ACTIVO, false)
                && allUncensoredDescargado();
        List<String[]> aptos = aptosAllUncensored();
        LinearLayout filaNombre = Ui.row(this);
        filaNombre.addView(Omega.icono(this, "🔓", Omega.VIOLETA, 52));
        LinearLayout colNombre = Ui.col(this);
        colNombre.setPadding(Ui.dp(this, 12), 0, 0, 0);
        colNombre.addView(Ui.tv(this, "All Uncensored AI", 16, Tema.texto, true));
        colNombre.addView(Ui.tv(this,
                "51bodila/all-uncensored-ai (MIT) · modelos sin censura para teléfono",
                12, Tema.tenue, false));
        filaNombre.addView(colNombre, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaNombre.addView(Omega.chipEstado(this,
                activo ? "● ACTIVO" : "○ DESACTIVADO", activo));
        col.addView(filaNombre);
        col.addView(Omega.proximamente(this));
        String sync = Prefs.get(Prefs.K_ALL_UNCENSORED_SYNC, "");
        col.addView(Ui.tv(this, "Tu RAM: " + ramTotalTexto()
                        + " · archivo máximo " + String.format(Locale.US, "%.1f", ramGb() * 0.5)
                        + " GB (50 % en Android) · " + aptos.size()
                        + " modelo(s) apto(s) · catálogo "
                        + (sync.isEmpty() ? "embebido auditado" : "sincronizado " + sync)
                        + ". Inferencia PRÓXIMAMENTE: falta runtime llama.cpp ARM64 "
                        + "dentro de la APK; no se finge chat.",
                12, Tema.tenue, false));
        ProgressBar barra = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        barra.setVisibility(View.GONE);
        TextView progreso = Ui.tv(this, "", 12, Tema.tenue, false);
        String[] recomendado = aptos.isEmpty() ? null
                : AllUncensored.filaDescarga(aptos.get(0));
        if (recomendado != null) {
            col.addView(Ui.tv(this, "★ Recomendado para tu RedMagic: "
                            + recomendado[0] + " · " + recomendado[2]
                            + " · score " + aptos.get(0)[3],
                    13, Omega.CIAN, true));
        }
        col.addView(barra);
        col.addView(progreso);
        col.addView(Ui.filaBotones(this,
                Ui.btn(this, "↻ Sincronizar", false,
                        v -> sincronizarAllUncensored(progreso)),
                Ui.btn(this, "⬇ Recomendado", true, v -> {
                    if (recomendado == null) {
                        Ui.toast(this, "Sin modelo apto para tu RAM");
                        return;
                    }
                    Prefs.put(Prefs.K_ALL_UNCENSORED_MODELO, recomendado[0]);
                    descargarLocal(recomendado, barra, progreso);
                }),
                Ui.btn(this, activo ? "■ Desactivar" : "▶ Activar", false,
                        v -> alternarAllUncensored())));
        int limite = Math.min(12, aptos.size());
        for (int i = 0; i < limite; i++) {
            String[] fila = AllUncensored.filaDescarga(aptos.get(i));
            LinearLayout tarjeta = Ui.col(this);
            tarjeta.addView(filaModeloLocal(fila));
            boolean elegido = fila[0].equals(
                    Prefs.get(Prefs.K_ALL_UNCENSORED_MODELO, ""));
            tarjeta.addView(Ui.btn(this,
                    elegido ? "★ Elegido" : "☆ Elegir este modelo", elegido, v -> {
                        Prefs.put(Prefs.K_ALL_UNCENSORED_MODELO, fila[0]);
                        Ui.toast(this, "Modelo elegido: " + fila[0]);
                        irA(seccionActual);
                    }));
            col.addView(Ui.tarjeta(this, tarjeta));
        }
        if (aptos.isEmpty()) {
            col.addView(Ui.tarjeta(this, Ui.tv(this,
                    "Ningún modelo del catálogo cabe en el 50 % de tu RAM",
                    14, Tema.tenue, false)));
        }
        return col;
    }

    private void sincronizarAllUncensored(TextView estado) {
        estado.setText("Sincronizando catálogo All Uncensored AI…");
        new Thread(() -> {
            try {
                Red.Opciones op = new Red.Opciones();
                op.timeoutConexionMs = 20000;
                op.timeoutLecturaMs = 60000;
                byte[] bytes = Red.descargarBytes(AllUncensored.URL_CATALOGO, op);
                String json = new String(bytes,
                        java.nio.charset.StandardCharsets.UTF_8);
                List<String[]> lista = AllUncensored.desdeJson(json);
                if (lista.isEmpty()) throw new Exception("catálogo sin modelos de teléfono");
                File cache = new File(getFilesDir(), "all-uncensored-models.json");
                try (FileOutputStream out = new FileOutputStream(cache)) {
                    out.write(bytes);
                }
                String fecha = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",
                        Locale.US).format(new java.util.Date());
                Prefs.put(Prefs.K_ALL_UNCENSORED_SYNC, fecha);
                handler.post(() -> {
                    Ui.toast(this, "Catálogo sincronizado: " + lista.size()
                            + " modelos de teléfono");
                    irA(seccionActual);
                });
            } catch (Exception e) {
                handler.post(() -> estado.setText(
                        "Sincronización fallida: " + mensajeErrorDescarga(e)
                                + " · se conserva el catálogo anterior"));
            }
        }).start();
    }

    /** Ficha real del dispositivo para IA local. */
    private String fichaDispositivo() {
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "—";
        String soc = Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != null
                && !Build.SOC_MODEL.isEmpty() ? Build.SOC_MODEL : "procesador no declarado";
        return Build.MANUFACTURER + " " + Build.MODEL
                + " · Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ")"
                + " · " + soc + " · " + abi
                + " · " + Runtime.getRuntime().availableProcessors() + " núcleos"
                + " · " + ramTotalTexto() + " RAM · "
                + espacioLibreTexto() + " libres";
    }

    /**
     * Compatibilidad real 0-100 de un modelo GGUF con este teléfono.
     * Criterios transparentes (100 solo si cumple todo al máximo):
     * ABI arm64-v8a 25 · RAM (archivo ≤25 %: 35, ≤50 %: 25,
     * ≤75 %: 10) · almacenamiento libre (≥2× archivo: 20, ≥1×: 10)
     * · Android ≥12: 10 · núcleos (≥8: 10, ≥4: 5).
     */
    private int compatibilidadLocal(String[] m) {
        long archivo = (long) mbDe(m[2]) * 1048576L;
        if (archivo <= 0) return 0;
        int puntos = 0;
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "";
        if ("arm64-v8a".equals(abi)) puntos += 25;
        double ram = ramGb() * 1073741824.0;
        if (ram > 0) {
            double fraccion = archivo / ram;
            if (fraccion <= 0.25) puntos += 35;
            else if (fraccion <= 0.50) puntos += 25;
            else if (fraccion <= 0.75) puntos += 10;
        }
        long libre = getFilesDir().getUsableSpace();
        if (libre >= archivo * 2) puntos += 20;
        else if (libre >= archivo) puntos += 10;
        if (Build.VERSION.SDK_INT >= 31) puntos += 10;
        int nucleos = Runtime.getRuntime().availableProcessors();
        if (nucleos >= 8) puntos += 10;
        else if (nucleos >= 4) puntos += 5;
        return Math.min(100, puntos);
    }

    private String detalleCompatibilidad(String[] m) {
        return "Compatibilidad " + compatibilidadLocal(m) + " % en tu "
                + Build.MODEL + " · criterios: ABI arm64 25 + RAM 35 + "
                + "almacenamiento 20 + Android 10 + núcleos 10";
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
        String detalle = m[2] + " · GGUF · ARM64 · " + m[3];
        if (instalado) detalle += " · " + (instaladoObj.optLong("bytes") / 1048576)
                + " MB en disco · registrado";
        col.addView(Ui.tv(this, detalle, 12, Tema.tenue, false));
        col.addView(Ui.tv(this, detalleCompatibilidad(m), 11,
                compatibilidadLocal(m) >= 80 ? Tema.exito : Omega.CIAN, true));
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
            File parcialExistente = new File(new File(getFilesDir(), "modelos-locales"),
                    m[1].substring(m[1].lastIndexOf('/') + 1) + ".part");
            long parcialBytes = parcialExistente.isFile() ? parcialExistente.length() : 0;
            if (parcialBytes > 0 && !descargandoEste) {
                progreso.setText("Parcial conservado: "
                        + mb1(parcialBytes)
                        + " MB · pulsa Reanudar para continuar la descarga");
            }
            col.addView(Ui.filaBotones(this,
                    Ui.btn(this, parcialBytes > 0
                                    ? "▶ Reanudar (" + (parcialBytes / 1048576) + " MB)"
                                    : "⬇ Descargar",
                            true, v -> descargarLocal(m, barra, progreso)),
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
        if (necesita > 0 && libre < necesita) { // el parcial ya ocupa su parte en disco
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
            long yaDescargado = parcial.isFile() ? parcial.length() : 0;
            try {
                final long t0 = System.currentTimeMillis();
                Red.Opciones op = new Red.Opciones();
                op.timeoutConexionMs = 20000;
                op.timeoutLecturaMs = 60000;
                op.userAgent = "FreeLLMAPI-Android";
                op.cancelacion = () -> cancelarDescarga;
                op.mensajeCancelacion = "cancelada";
                op.intervaloAvisoMs = 250;
                op.progreso = (l, total) -> handler.post(() -> {
                    // 100 solo tras verificar e instalar: en descarga, máx. 99.
                    int pct = total > 0 ? Math.min(99, (int) (l * 100 / total)) : 0;
                    pctDescargaLocal = pct;
                    double seg = Math.max(0.1, (System.currentTimeMillis() - t0) / 1000.0);
                    double mbps = Math.max(0, l - yaDescargado) / 1048576.0 / seg;
                    detalleDescargaLocal = "Descargando " + m[0] + "… " + pct + " %";
                    barra.setProgress(pct);
                    progreso.setText(pct + " % · "
                            + mb1(l) + " / "
                            + (total > 0 ? mb1(total) : "—")
                            + " MB · " + l + " bytes · "
                            + String.format(Locale.US, "%.1f", mbps) + " MB/s");
                });
                Red.Resultado res = Red.descargarReanudable(m[1], parcial, op);
                if (res.total > 0 && res.hechos != res.total) {
                    throw new Exception("descarga incompleta: " + res.hechos
                            + " de " + res.total + " bytes");
                }
                // Verificación real antes del 100: cabecera GGUF y tamaño.
                byte[] magia = new byte[4];
                try (java.io.FileInputStream fis = new java.io.FileInputStream(parcial)) {
                    if (fis.read(magia) != 4 || !"GGUF".equals(
                            new String(magia, java.nio.charset.StandardCharsets.US_ASCII))) {
                        throw new Exception("el archivo descargado no es un GGUF válido");
                    }
                }
                if (destino.exists()) destino.delete();
                if (!parcial.renameTo(destino)) throw new Exception("no se pudo instalar el archivo");
                JSONArray arr = modelosLocales();
                JSONObject o = new JSONObject();
                o.put("nombre", m[0]);
                o.put("archivo", destino.getAbsolutePath());
                o.put("bytes", destino.length());
                o.put("fecha", System.currentTimeMillis());
                arr.put(o);
                Prefs.putArr(Prefs.K_MODELOS_LOCALES, arr);
                handler.post(() -> {
                    pctDescargaLocal = 100;
                    detalleDescargaLocal = "Instalado y registrado · 100 %";
                    barra.setProgress(100);
                    progreso.setText("Instalado y registrado · 100 % · "
                            + mb1(destino.length())
                            + " MB · " + destino.length() + " bytes");
                    descargandoLocal = false;
                    if (seccionActual.equals("claves") || seccionActual.equals("ia-local")) irA(seccionActual);
                });
            } catch (Exception e) {
                // Nunca borrar el parcial: es reanudable con Range.
                long conservado = parcial.isFile() ? parcial.length() : 0;
                boolean cancelada = cancelarDescarga
                        || "cancelada".equals(e.getMessage());
                String motivo = cancelada ? "Descarga cancelada por ti"
                        : "Descarga fallida: " + mensajeErrorDescarga(e);
                handler.post(() -> {
                    detalleDescargaLocal = motivo;
                    progreso.setText(motivo + " · parcial conservado ("
                            + mb1(conservado)
                            + " MB): pulsa Reanudar para continuar donde iba");
                    descargandoLocal = false;
                    if (seccionActual.equals("claves") || seccionActual.equals("ia-local")) irA(seccionActual);
                });
            }
        }).start();
    }

    /** MB con un decimal, formato único de la descarga IA local. */
    private String mb1(long bytes) {
        return String.format(Locale.US, "%.1f", bytes / 1048576.0);
    }

    /** Motivo claro en español de un fallo de descarga. */
    private String mensajeErrorDescarga(Exception e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        if (msg.startsWith("HTTP ")) return msg;
        if (e instanceof java.net.UnknownHostException) {
            return "sin conexión o DNS no resuelve el servidor";
        }
        if (e instanceof java.net.SocketTimeoutException) {
            return "el servidor tardó demasiado en responder";
        }
        if (e instanceof java.io.IOException) {
            return "fallo de red o de escritura (" + msg + ")";
        }
        return msg.isEmpty() ? e.getClass().getSimpleName() : msg;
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
        Prefs.putArr(Prefs.K_MODELOS_LOCALES, nuevo);
        Ui.toast(this, "Modelo local eliminado");
        irA(seccionActual);
    }

    // ---------------- MÁS ----------------
    private View vistaMas() {
        // v1.5.3 clonación imagen 005: rejilla 3x5 de tiles con assets
        // recortados exactos, en el orden exacto de la imagen, solo
        // nombre debajo. Los 15 apartados, cada uno una sola vez.
        LinearLayout c = Ui.col(this);
        String[][] apartados = {
                {"multimedia", "asset_mas_multimedia", "Multimedia"},
                {"agentes", "asset_mas_agentes", "Agentes"},
                {"analitica", "asset_mas_analitica", "Analítica"},
                {"registros", "asset_mas_registros", "Registros"},
                {"ajustes", "asset_mas_ajustes", "Ajustes"},
                {"acerca", "asset_mas_acerca", "Acerca de"},
                {"temas", "asset_mas_temas", "Temas"},
                {"acceso-sistema", "asset_mas_acceso", "Acceso del sistema"},
                {"hibrido", "asset_mas_hibrido", "Servidor híbrido"},
                {"acceso-rapido", "asset_mas_rapido", "Acceso rápido"},
                {"ia-local", "asset_mas_ialocal", "IA local"},
                {"auditoria", "asset_mas_auditoria", "Auditoría"},
                {"terminal", "asset_mas_terminal", "Terminal"},
                {"agente-pantalla", "asset_mas_agente", "Agente de pantalla"},
                {"editor-diseno", "asset_mas_editor", "Editor de diseño"}};
        int[] acentos = {Clon.CIAN, Clon.VIOLETA, Clon.AZUL};
        for (int f = 0; f < 5; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                String[] it = apartados[f * 3 + colI];
                fila.addView(tileClon(it[1], it[2], null, acentos[colI], false,
                        v -> irA(it[0]), 118, 58, false));
            }
            c.addView(fila);
        }
        return Ui.scroll(this, c);
    }

    // ---------------- MULTIMEDIA (06) ----------------
    private boolean esSubMulti(String h) {
        return h.equals("Imagen") || h.equals("Vídeo")
                || h.equals("Texto a voz") || h.equals("Transcripción")
                || h.equals("Embeddings") || h.equals("Búsqueda web");
    }

    private View vistaMultimedia() {
        if (subMulti && esSubMulti(herramientaMulti)) return vistaHerramientaMulti();
        LinearLayout c = Ui.col(this);
        // 006 clonada: cabecera de sección + rejilla 3x2 con assets exactos
        LinearLayout cabMm = Ui.row(this);
        cabMm.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 4));
        LinearLayout textosMm = Ui.col(this);
        textosMm.addView(Ui.tv(this, "Herramientas multimedia", 20, Tema.texto, true));
        textosMm.addView(Ui.tv(this, "Genera, convierte y procesa contenido con IA", 12.5f, Tema.tenue, false));
        cabMm.addView(textosMm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView chipMm = Ui.tv(this, "✦ 6 funciones", 12.5f, Omega.CIAN, true);
        chipMm.setBackground(Clon.chipContorno(this, Omega.CIAN));
        chipMm.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        cabMm.addView(chipMm);
        c.addView(cabMm);
        LinearLayout rejillaHerramientas = Ui.col(this);
        String[][] herramientas = {
                {"Imagen", "asset_mm_imagen", "Genera y edita imágenes"},
                {"Vídeo", "asset_mm_video", "Genera y edita vídeo"},
                {"Texto a voz", "asset_mm_voz", "Convierte texto en audio"},
                {"Transcripción", "asset_mm_transcripcion", "Audio a texto preciso"},
                {"Embeddings", "asset_mm_embeddings", "Vectores y semántica"},
                {"Búsqueda web", "asset_mm_busqueda", "Información en tiempo real"}};
        int[] acentosMm = {Clon.CIAN, Clon.VIOLETA, Clon.AZUL};
        for (int f = 0; f < 2; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                String[] h = herramientas[f * 3 + colI];
                boolean pendiente = h[0].equals("Vídeo") || h[0].equals("Transcripción");
                fila.addView(tileClon(h[1], h[0], h[2], acentosMm[colI],
                        h[0].equals(herramientaMulti),
                        v -> { herramientaMulti = h[0]; subMulti = esSubMulti(h[0]); irA("multimedia"); },
                        178, 84, pendiente));
            }
            rejillaHerramientas.addView(fila);
        }
        c.addView(rejillaHerramientas);
        // Tarjeta ancha Audio en vivo (006): va a Texto a voz real
        LinearLayout filaAudio = Ui.row(this);
        filaAudio.addView(Clon.asset(this, "asset_mm_audio_vivo", 56));
        LinearLayout textosAudio = Ui.col(this);
        textosAudio.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosAudio.addView(Ui.tv(this, "Audio en vivo", 17, Tema.texto, true));
        textosAudio.addView(Ui.tv(this, "Voces neuronales · " + (motorActivo() ? "motor operativo" : "motor detenido"), 12.5f, Tema.tenue, false));
        filaAudio.addView(textosAudio, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaAudio.addView(Ui.tv(this, "▶", 20, Omega.CIAN, true));
        filaAudio.setOnClickListener(v -> { herramientaMulti = "Texto a voz"; subMulti = true; irA("multimedia"); });
        Clon.animarPresion(filaAudio);
        c.addView(tarjetaCompacta(filaAudio));
        // Panel de la herramienta seleccionada
        TextView salida = Ui.tv(this, motorActivo()
                ? "La respuesta real del motor aparecerá aquí."
                : "Inicia el motor en Ajustes; si ningún proveedor conectado lo admite, verás el error real.",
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
        panel.addView(Ui.tv(this, "Se genera con tu clave de API local · " + Red.HOST_MOTOR,
                12, Tema.tenue, false));
        View tarjetaPanelMulti = Ui.tarjeta(this, panel);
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
        previa.addView(filaPrevia2);
        View tarjetaPreviaMulti = Ui.tarjeta(this, previa);
        c.addView(filaSub("Generar", "Modelo, prompt, calidad y vista previa",
                "Multimedia  ›  Generar",
                () -> colSub(tarjetaPanelMulti, tarjetaPreviaMulti)));
        if (motorActivo() && modelosCache.length() == 0) Api.modelos(new Api.ACb() {
            public void ok(JSONArray a) { modelosCache = a; }
            public void err(String m) { }
        });
        return Ui.scroll(this, c);
    }

    /** 021-024 clonadas: subpantalla por herramienta (Imagen/Vídeo/Texto a
     *  voz/Transcripción) con hero y tiles de assets recortados exactos,
     *  orden de la imagen y panel real conservado debajo. El hero es arte
     *  de referencia hasta generar: al generar Imagen se sustituye por la
     *  imagen real; Vídeo/Transcripción PRÓXIMAMENTE rojo sin fingir. */
    private View vistaHerramientaMulti() {
        final String h = herramientaMulti;
        if (h.equals("Embeddings") || h.equals("Búsqueda web"))
            return vistaRejillaMulti(h);
        String pref = h.equals("Imagen") ? "asset_mimg_"
                : h.equals("Vídeo") ? "asset_mvid_"
                : h.equals("Texto a voz") ? "asset_mvoz_" : "asset_mtra_";
        LinearLayout c = Ui.col(this);
        TextView migas = Ui.tv(this, "Más  ›  Multimedia  ›  " + h, 13, Omega.CIAN, true);
        migas.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 2));
        c.addView(migas);
        TextView titulo = Ui.tv(this, h, 30, Tema.texto, true);
        titulo.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        c.addView(titulo);
        // Hero / vista previa
        android.widget.ImageView hero = new android.widget.ImageView(this);
        int idHero = getResources().getIdentifier(pref + "hero", "drawable", getPackageName());
        if (idHero != 0) hero.setImageResource(idHero);
        hero.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        hero.setBackground(Clon.cristal(this, Clon.CIAN, 20f, false));
        LinearLayout.LayoutParams parHero = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 230));
        parHero.setMargins(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 6));
        hero.setLayoutParams(parHero);
        c.addView(hero);
        final byte[][] imgBytes = {null};
        TextView salida = Ui.tv(this, motorActivo()
                ? "Vista previa de referencia; la respuesta real del motor aparecerá aquí y sustituirá la previa al generar."
                : "Inicia el motor en Ajustes; si ningún proveedor conectado lo admite, verás el error real.",
                13, Tema.texto, false);
        salida.setTextIsSelectable(true);
        // Entrada según imagen
        String hint = h.equals("Imagen") ? "Describe tu imagen"
                : h.equals("Vídeo") ? "Describe tu vídeo"
                : h.equals("Texto a voz") ? "Escribe tu texto"
                : "La transcripción necesita un archivo de audio…";
        android.widget.EditText entrada = Ui.input(this, hint, false);
        entrada.setSingleLine(false);
        entrada.setMinLines(h.equals("Texto a voz") ? 4 : 2);
        LinearLayout cajaEntrada = Ui.col(this);
        cajaEntrada.addView(entrada);
        c.addView(tarjetaCompacta(cajaEntrada));
        boolean pendiente = h.equals("Vídeo") || h.equals("Transcripción");
        View.OnClickListener prox = v -> salida.setText("PRÓXIMAMENTE: "
                + h.toLowerCase(Locale.US)
                + " depende de un proveedor conectado que lo admita y de conectar su endpoint en el motor.");
        // Botones principales en el orden de cada imagen
        LinearLayout filaBotones = Ui.row(this);
        filaBotones.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        if (h.equals("Imagen")) {
            Button gen = Ui.btn(this, "✨ Generar imagen", true,
                    v -> ejecutarMultimedia(entrada.getText().toString(), salida, hero, imgBytes));
            gen.setLayoutParams(pesoTarjeta()); filaBotones.addView(gen);
            View edi = Ui.btnProximamente(this, "Editar imagen", false, v -> salida.setText(
                    "PRÓXIMAMENTE: editar imagen necesita conectar el endpoint de edición del proveedor en el motor."));
            edi.setLayoutParams(pesoTarjeta()); filaBotones.addView(edi);
        } else if (h.equals("Vídeo")) {
            View gen = Ui.btnProximamente(this, "Generar vídeo", true, prox);
            gen.setLayoutParams(pesoTarjeta()); filaBotones.addView(gen);
        } else if (h.equals("Texto a voz")) {
            Button gen = Ui.btn(this, "✨ Generar audio", true,
                    v -> ejecutarMultimedia(entrada.getText().toString(), salida, hero, imgBytes));
            gen.setLayoutParams(pesoTarjeta()); filaBotones.addView(gen);
            View rep = Ui.btnProximamente(this, "▶ Reproducir", false, v -> salida.setText(
                    "PRÓXIMAMENTE: reproducir el audio generado necesita guardar el binario de /v1/audio/speech; hoy la respuesta real se muestra abajo."));
            rep.setLayoutParams(pesoTarjeta()); filaBotones.addView(rep);
        } else {
            View sub = Ui.btnProximamente(this, "Subir audio", false, prox);
            sub.setLayoutParams(pesoTarjeta()); filaBotones.addView(sub);
            View gra = Ui.btnProximamente(this, "● Grabar", false, prox);
            gra.setLayoutParams(pesoTarjeta()); filaBotones.addView(gra);
        }
        c.addView(filaBotones);
        if (h.equals("Transcripción")) {
            LinearLayout filaTr = Ui.row(this);
            filaTr.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
            View tr = Ui.btnProximamente(this, "Transcribir", true, prox);
            tr.setLayoutParams(pesoTarjeta()); filaTr.addView(tr);
            c.addView(filaTr);
        }
        if (pendiente) c.addView(Omega.proximamente(this));
        // Tiles en el orden exacto de cada imagen
        int[] acentos = {Clon.CIAN, Clon.VIOLETA, Clon.AZUL};
        if (h.equals("Imagen") || h.equals("Vídeo") || h.equals("Texto a voz")) {
            String[][] tiles = h.equals("Imagen")
                    ? new String[][]{{"modelo", "Modelo"}, {"tamano", "Tamaño"}, {"estilo", "Estilo"}}
                    : h.equals("Vídeo")
                    ? new String[][]{{"modelo", "Modelo"}, {"duracion", "Duración"}, {"resolucion", "Resolución"},
                            {"formato", "Formato"}, {"historial", "Historial"}, {"descargar", "Descargar"}}
                    : new String[][]{{"voz", "Voz"}, {"idioma", "Idioma"}, {"espanol", "Español"},
                            {"velocidad", "Velocidad"}, {"tono", "Tono"}, {"descargar", "Descargar"}};
            for (int f = 0; f < tiles.length / 3; f++) {
                LinearLayout fila = filaTiles();
                for (int colI = 0; colI < 3; colI++) {
                    String[] t = tiles[f * 3 + colI];
                    boolean proxTile = !(t[1].equals("Modelo") || t[1].equals("Tamaño")
                            || t[1].equals("Historial") || t[1].equals("Voz"));
                    fila.addView(tileClon(pref + t[0], t[1], null, acentos[colI], false,
                            accionTileMulti(t[1], salida, imgBytes), 150, 76, proxTile));
                }
                c.addView(fila);
            }
        }
        if (h.equals("Imagen")) {
            LinearLayout fila = Ui.row(this);
            fila.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
            fila.addView(tileAnchoMulti(pref + "historial", "Historial",
                    v -> irA("registros")));
            fila.addView(tileAnchoMulti(pref + "descargar", "Descargar",
                    v -> guardarImagenPrevia(imgBytes[0], salida)));
            c.addView(fila);
        }
        if (h.equals("Transcripción")) {
            String[][] anchos = {{"idioma", "Idioma\nEspañol"}, {"modelo", "Modelo\nResultado"},
                    {"copiar", "Copiar"}, {"descargar", "Descargar"}};
            for (int f = 0; f < 2; f++) {
                LinearLayout fila = Ui.row(this);
                fila.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
                for (int colI = 0; colI < 2; colI++) {
                    String[] t = anchos[f * 2 + colI];
                    View.OnClickListener acc = t[0].equals("modelo")
                            ? v -> dialogoModeloMulti()
                            : t[0].equals("copiar") ? v -> copiar(salida.getText().toString())
                            : v -> salida.setText("PRÓXIMAMENTE: " + t[1].replace("\n", " ")
                                    + " sin transcripción real todavía.");
                    fila.addView(tileAnchoMulti(pref + t[0], t[1], acc));
                }
                c.addView(fila);
            }
        }
        // Panel real conservado debajo: modelo, chips y salida
        LinearLayout panel = Ui.col(this);
        LinearLayout filaModelo = Ui.row(this);
        filaModelo.addView(Ui.tv(this, "Modelo elegido: " + modeloMulti, 15, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaModelo.addView(Ui.btn(this, "Cambiar", false, v -> dialogoModeloMulti()));
        panel.addView(filaModelo);
        if (h.equals("Imagen")) {
            String[] tamanos = {"1024x1024", "512x512", "1792x1024", "1024x1792"};
            int sel = Math.max(0, java.util.Arrays.asList(tamanos).indexOf(tamanoImagen));
            panel.addView(filaChips(new String[]{"1:1 · 1024 × 1024", "512 × 512",
                    "16:9 · 1792 × 1024", "9:16 · 1024 × 1792"},
                    sel, i -> { tamanoImagen = tamanos[i]; irA("multimedia"); }));
        } else if (h.equals("Texto a voz")) {
            String[] voces = {"alloy", "echo", "fable", "onyx", "nova", "shimmer"};
            int sel = Math.max(0, java.util.Arrays.asList(voces).indexOf(vozMulti));
            panel.addView(filaChips(voces, sel, i -> { vozMulti = voces[i]; irA("multimedia"); }));
        }
        LinearLayout filaPrevia = Ui.row(this);
        Button bGuardar = Ui.btn(this, "⬇ Guardar", false,
                v -> guardarImagenPrevia(imgBytes[0], salida));
        bGuardar.setLayoutParams(pesoTarjeta()); filaPrevia.addView(bGuardar);
        Button bCompartir = Ui.btn(this, "Compartir", false,
                v -> compartirImagenPrevia(imgBytes[0], salida));
        bCompartir.setLayoutParams(pesoTarjeta()); filaPrevia.addView(bCompartir);
        Button bCopiar = Ui.btn(this, "Copiar prompt", false,
                v -> copiar(entrada.getText().toString()));
        bCopiar.setLayoutParams(pesoTarjeta()); filaPrevia.addView(bCopiar);
        panel.addView(filaPrevia);
        panel.addView(Ui.tv(this, "Se genera con tu clave de API local · " + Red.HOST_MOTOR,
                12, Tema.tenue, false));
        c.addView(Ui.tarjeta(this, salida));
        c.addView(filaSub("Modelo y acciones", "Modelo, tamaño/voz, guardar, compartir y copiar",
                "Más  ›  Multimedia  ›  " + h + "  ›  Modelo y acciones",
                () -> Ui.tarjeta(this, panel)));
        if (motorActivo() && modelosCache.length() == 0) Api.modelos(new Api.ACb() {
            public void ok(JSONArray a) { modelosCache = a; }
            public void err(String m) { }
        });
        return Ui.scroll(this, c);
    }


    /** 025 Embeddings / 026 Búsqueda web clonadas: rejilla 3x3 exacta de
     *  la imagen (assets recortados, orden exacto) y panel real conservado
     *  debajo (entrada, ejecutar /v1/embeddings o /v1/search, modelo y
     *  salida). Sin capacidad real: PRÓXIMAMENTE rojo bajo el nombre y
     *  motivo al tocar, sin fingir. */
    private View vistaRejillaMulti(final String h) {
        boolean emb = h.equals("Embeddings");
        LinearLayout c = Ui.col(this);
        TextView migas = Ui.tv(this, "Más  ›  Multimedia  ›  " + h, 13, Omega.CIAN, true);
        migas.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 2));
        c.addView(migas);
        TextView titulo = Ui.tv(this, h, 30, Tema.texto, true);
        titulo.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        c.addView(titulo);
        TextView salida = Ui.tv(this, motorActivo()
                ? "La respuesta real del motor aparecerá aquí."
                : "Inicia el motor en Ajustes; si ningún proveedor conectado lo admite, verás el error real.",
                13, Tema.texto, false);
        salida.setTextIsSelectable(true);
        android.widget.EditText entrada = Ui.input(this, hintHerramienta(), false);
        entrada.setSingleLine(false);
        entrada.setMinLines(2);
        final byte[][] imgBytes = {null};
        String[][] tiles = emb
                ? new String[][]{
                        {"asset_memb_generar", "Generar\nvector", ""},
                        {"asset_memb_texto", "Texto a\nvector", ""},
                        {"asset_memb_similitud", "Similitud", ""},
                        {"asset_memb_buscar", "Buscar\nsimilares", ""},
                        {"asset_memb_modelo", "Modelo", ""},
                        {"asset_memb_dimensiones", "Dimensiones", ""},
                        {"asset_memb_historial", "Historial", ""},
                        {"asset_memb_copiar", "Copiar\nvector", ""},
                        {"asset_memb_exportar", "Exportar", ""}}
                : new String[][]{
                        {"asset_mbus_buscar", "Buscar", ""},
                        {"asset_mbus_proveedor", "Proveedor", ""},
                        {"asset_mbus_resultados", "Resultados", ""},
                        {"asset_mbus_fuentes", "Fuentes", "prox"},
                        {"asset_mbus_resumir", "Resumir", "prox"},
                        {"asset_mbus_historial", "Historial", ""},
                        {"asset_mbus_filtros", "Filtros", "prox"},
                        {"asset_mbus_idioma", "Idioma", "prox"},
                        {"asset_mbus_seguridad", "Seguridad", "prox"}};
        int[] acentos = {Clon.CIAN, Clon.VIOLETA, Clon.AZUL};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                String[] t = tiles[f * 3 + colI];
                fila.addView(tileClon(t[0], t[1], null, acentos[colI], false,
                        accionTileRejilla(t[1].replace("\n", " "), entrada, salida, imgBytes),
                        196, 96, t[2].equals("prox")));
            }
            c.addView(fila);
        }
        // Panel real conservado debajo de la rejilla
        LinearLayout panel = Ui.col(this);
        LinearLayout filaModelo = Ui.row(this);
        filaModelo.addView(Ui.tv(this, "Modelo elegido: " + modeloMulti, 15, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaModelo.addView(Ui.btn(this, "Cambiar", false, v -> dialogoModeloMulti()));
        panel.addView(filaModelo);
        Button generar = Ui.btn(this, emb ? "✨ Generar vector" : "🔍 Buscar", true,
                v -> ejecutarMultimedia(entrada.getText().toString(), salida, null, imgBytes));
        generar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(generar);
        LinearLayout filaPrevia = Ui.row(this);
        Button bCopiar = Ui.btn(this, emb ? "Copiar vector" : "Copiar resultado", false,
                v -> copiar(salida.getText().toString()));
        bCopiar.setLayoutParams(pesoTarjeta()); filaPrevia.addView(bCopiar);
        Button bHistorial = Ui.btn(this, "Historial", false, v -> irA("registros"));
        bHistorial.setLayoutParams(pesoTarjeta()); filaPrevia.addView(bHistorial);
        panel.addView(filaPrevia);
        panel.addView(Ui.tv(this, "Se genera con tu clave de API local · " + Red.HOST_MOTOR,
                12, Tema.tenue, false));
        c.addView(Ui.tarjeta(this, entrada));
        c.addView(Ui.tarjeta(this, salida));
        c.addView(filaSub("Modelo y acciones", "Modelo, generar, copiar e historial",
                "Más  ›  Multimedia  ›  " + h + "  ›  Modelo y acciones",
                () -> Ui.tarjeta(this, panel)));
        if (motorActivo() && modelosCache.length() == 0) Api.modelos(new Api.ACb() {
            public void ok(JSONArray a) { modelosCache = a; }
            public void err(String m) { }
        });
        return Ui.scroll(this, c);
    }

    /** Acción real o PRÓXIMAMENTE con motivo para tiles 025/026. */
    private View.OnClickListener accionTileRejilla(String nombre,
            android.widget.EditText entrada, TextView salida, byte[][] imgBytes) {
        switch (nombre) {
            case "Generar vector": case "Texto a vector": case "Buscar":
                return v -> ejecutarMultimedia(entrada.getText().toString(), salida, null, imgBytes);
            case "Modelo": return v -> dialogoModeloMulti();
            case "Proveedor": return v -> irA("claves");
            case "Historial": return v -> irA("registros");
            case "Copiar vector": return v -> copiar(salida.getText().toString());
            case "Resultados": return v -> Ui.dialogo(this).setTitle("Resultados")
                    .setMessage(salida.getText().toString())
                    .setPositiveButton("Cerrar", null).show();
            case "Similitud": case "Buscar similares": return v -> {
                if (ultimoVector == null || vectorAnterior == null) {
                    salida.setText("Genera dos vectores (dos textos) y luego toca "
                            + nombre + ": se comparan con similitud coseno real.");
                    return;
                }
                int n = Math.min(ultimoVector.length, vectorAnterior.length);
                double dot = 0, a = 0, b = 0;
                for (int i = 0; i < n; i++) {
                    dot += ultimoVector[i] * vectorAnterior[i];
                    a += ultimoVector[i] * ultimoVector[i];
                    b += vectorAnterior[i] * vectorAnterior[i];
                }
                double cos = (a > 0 && b > 0) ? dot / (Math.sqrt(a) * Math.sqrt(b)) : 0;
                salida.setText(String.format(Locale.US,
                        "Similitud coseno entre tus dos últimos vectores: %.4f "
                                + "(%.1f %%) · %d dimensiones comparadas",
                        cos, cos * 100, n));
            };
            case "Dimensiones": return v -> salida.setText(ultimoVector == null
                    ? "Genera un vector primero: aquí verás sus dimensiones reales."
                    : "Último vector: " + ultimoVector.length + " dimensiones · modelo "
                            + modeloMulti);
            case "Exportar": return v -> {
                if (ultimoVector == null) {
                    salida.setText("Genera un vector primero para exportarlo.");
                    return;
                }
                StringBuilder sb = new StringBuilder("[");
                for (int i = 0; i < ultimoVector.length; i++)
                    sb.append(i == 0 ? "" : ",").append(ultimoVector[i]);
                sb.append("]");
                Intent compartir = new Intent(Intent.ACTION_SEND)
                        .setType("application/json")
                        .putExtra(Intent.EXTRA_SUBJECT, "Vector embeddings FreeLLMAPI")
                        .putExtra(Intent.EXTRA_TEXT, sb.toString());
                startActivity(Intent.createChooser(compartir, "Exportar vector"));
            };
            case "Fuentes": return v -> salida.setText(
                    "PRÓXIMAMENTE: fuentes citadas dependen de que el proveedor de búsqueda las devuelva en /v1/search.");
            case "Resumir": return v -> salida.setText(
                    "PRÓXIMAMENTE: resumir resultados necesita encadenar búsqueda y modelo en el motor.");
            case "Filtros": return v -> salida.setText(
                    "PRÓXIMAMENTE: filtros de búsqueda aún sin parámetros conectados en /v1/search.");
            case "Idioma": return v -> salida.setText(
                    "PRÓXIMAMENTE: idioma de búsqueda aún sin parámetro conectado en /v1/search.");
            case "Seguridad": return v -> salida.setText(
                    "PRÓXIMAMENTE: nivel de seguridad de búsqueda aún sin parámetro conectado en /v1/search.");
            default: return v -> salida.setText("PRÓXIMAMENTE: " + nombre
                    + " aún no tiene capacidad real conectada en el motor.");
        }
    }

    /** Acción real o PRÓXIMAMENTE con motivo para tiles 021-023. */
    private View.OnClickListener accionTileMulti(String nombre, TextView salida, byte[][] imgBytes) {
        switch (nombre) {
            case "Modelo": return v -> dialogoModeloMulti();
            case "Historial": return v -> irA("registros");
            case "Tamaño": return v -> {
                String[] tamanos = {"1024x1024", "512x512", "1792x1024", "1024x1792"};
                Ui.dialogo(this).setTitle("Tamaño de imagen")
                        .setItems(new String[]{"1:1 · 1024 × 1024", "512 × 512",
                                "16:9 · 1792 × 1024", "9:16 · 1024 × 1792"},
                                (d, w) -> { tamanoImagen = tamanos[w]; irA("multimedia"); })
                        .show();
            };
            case "Voz": return v -> {
                String[] voces = {"alloy", "echo", "fable", "onyx", "nova", "shimmer"};
                Ui.dialogo(this).setTitle("Voz")
                        .setItems(voces, (d, w) -> { vozMulti = voces[w]; irA("multimedia"); })
                        .show();
            };
            case "Descargar": return v -> guardarImagenPrevia(imgBytes[0], salida);
            default: return v -> salida.setText("PRÓXIMAMENTE: " + nombre
                    + " aún no tiene capacidad real conectada en el motor.");
        }
    }

    /** Tile ancho (2 columnas) 021/024: asset a la izquierda y nombre. */
    private View tileAnchoMulti(String asset, String nombre, View.OnClickListener accion) {
        LinearLayout fila = Ui.row(this);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setBackground(Clon.cristal(this, Clon.VIOLETA, 18f, false));
        fila.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        fila.addView(Clon.asset(this, asset, 64));
        TextView n = Ui.tv(this, nombre, 16, Tema.texto, true);
        n.setPadding(Ui.dp(this, 12), 0, 0, 0);
        fila.addView(n, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fila.addView(Ui.tv(this, "›", 20, Omega.CIAN, true));
        LinearLayout.LayoutParams par = new LinearLayout.LayoutParams(
                0, Ui.dp(this, 104), 1);
        par.setMargins(Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
        fila.setLayoutParams(par);
        fila.setOnClickListener(accion);
        Clon.animarPresion(fila);
        return fila;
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
        Ui.dialogo(this).setTitle("Modelo multimedia")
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
        if (!motorActivo()) { salida.setText("Inicia el motor en Ajustes"); return; }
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
                            JSONArray embArr = d0.optJSONArray("embedding");
                            vectorAnterior = ultimoVector;
                            ultimoVector = new double[embArr.length()];
                            for (int i = 0; i < embArr.length(); i++)
                                ultimoVector[i] = embArr.optDouble(i);
                            salida.setText("Embeddings · HTTP " + s + " · "
                                    + embArr.length() + " dimensiones"
                                    + (vectorAnterior != null
                                            ? " · ya puedes tocar Similitud" : ""));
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
        // 007 clonada: rejilla 3x3 con assets exactos; acciones reales o
        // PRÓXIMAMENTE con motivo donde aún no hay capacidad.
        String[][] tilesAg = {
                {"asset_ag_pantalla", "Agente de pantalla", "Controla y automatiza UI", "agente-pantalla"},
                {"asset_ag_codigo", "Agente de código", "Escribe · Corrige · Refactoriza", "chat"},
                {"asset_ag_web", "Agente web", "Navega · Extrae · Verifica", "multimedia"},
                {"asset_ag_terminal", "Agente terminal", "Comandos · Shell · Logs", "terminal"},
                {"asset_ag_memoria", "Memoria", "Contexto · Recuerdos · RAG", ""},
                {"asset_ag_herramientas", "Herramientas", "Conecta · Ejecuta · Expande", "auditoria"},
                {"asset_ag_flujos", "Flujos", "Orquesta · Encadena · Escala", ""},
                {"asset_ag_historial", "Historial", "Sesiones · Trazas · Reanuda", "registros"},
                {"asset_ag_automatizacion", "Automatización", "Tareas · Rutinas · Programado", ""}};
        int[] acentosAg = {Clon.CIAN, Clon.VIOLETA, Clon.AZUL};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                String[] t = tilesAg[f * 3 + colI];
                fila.addView(tileClon(t[0], t[1], t[2], acentosAg[colI], false,
                        v -> { if (t[3].isEmpty()) Ui.toast(this,
                                "PRÓXIMAMENTE: " + t[1] + " aún sin capacidad real conectada");
                            else irA(t[3]); }, 168, 80, t[3].isEmpty()));
            }
            c.addView(fila);
        }
        String hibrido = Prefs.get(Prefs.K_HIBRIDO, "freellmapi");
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
        View tarjetaResumenAg = Ui.tarjeta(this, colResumen);
        // Endpoint
        LinearLayout filaEnd = Ui.row(this);
        filaEnd.addView(Omega.icono(this, "🔗", Omega.CIAN, 44));
        LinearLayout textosEnd = Ui.col(this);
        textosEnd.setPadding(Ui.dp(this, 10), 0, 0, 0);
        textosEnd.addView(Ui.tv(this, "Endpoint", 13, Tema.tenue, false));
        textosEnd.addView(Ui.tv(this, Red.ENDPOINT_V1, 15, Omega.CIAN, true));
        filaEnd.addView(textosEnd, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaEnd.addView(Ui.btn(this, "Copiar", false, v -> copiar(Red.ENDPOINT_V1)));
        View tarjetaEndAg = Ui.tarjeta(this, filaEnd);
        c.addView(filaSub("Resumen y endpoint", "Peticiones, tokens y endpoint real",
                "Agentes  ›  Resumen y endpoint",
                () -> colSub(tarjetaResumenAg, tarjetaEndAg)));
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
        View tarjetaLocalAg = Ui.tarjeta(this, colLocal);
        c.addView(filaSub("Android local", "IA local e híbrido",
                "Agentes  ›  Android local", () -> tarjetaLocalAg));
        // Agentes por origen
        final boolean[] verTodos = {false};
        LinearLayout filaTitulo = Ui.row(this);
        filaTitulo.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 4));
        filaTitulo.addView(Ui.tv(this, "Agentes conectados por API  ·  " + activos + " activos",
                16, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout lista = Ui.col(this);
        final Runnable[] pintarRef = new Runnable[1];
        TextView verTodosTv = Ui.tv(this, "Ver todos los agentes ›", 14, Omega.CIAN, true);
        verTodosTv.setOnClickListener(v -> { verTodos[0] = !verTodos[0]; pintarRef[0].run(); });
        filaTitulo.addView(verTodosTv);
        View bloqueListaAg = colSub(filaTitulo, lista);
        Runnable pintar = () -> {
            lista.removeAllViews();
            verTodosTv.setText(verTodos[0] ? "Ver menos ‹" : "Ver todos los agentes ›");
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
                col.addView(Ui.tv(this, "Origen: " + a[1] + " · Endpoint " + Red.ENDPOINT_V1,
                        13, Tema.tenue, false));
                col.addView(Ui.tv(this, activo
                        ? "Participa en el modo híbrido actual"
                        : "No participa: actívalo en Servidor híbrido", 12, Tema.tenue, false));
                fila.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                lista.addView(Ui.tarjeta(this, fila));
            }
        };
        pintarRef[0] = pintar;
        pintar.run();
        View btnIrClaves = Ui.btn(this, "Ir a Claves", false, v -> irA("claves"));
        // Actividad real por cliente
        LinearLayout conectados = Ui.col(this);
        conectados.addView(Ui.tv(this, "Actividad real por cliente", 16, Tema.texto, true));
        TextView detalle = Ui.tv(this, motorActivo() ? "Cargando actividad real…"
                : "Inicia el motor para ver actividad", 13, Tema.tenue, false);
        conectados.addView(detalle);
        LinearLayout filasCliente = Ui.col(this);
        conectados.addView(filasCliente);
        View tarjetaConectados = Ui.tarjeta(this, conectados);
        c.addView(filaSub("Agentes conectados", "Lista, actividad por cliente e ir a Claves",
                "Agentes  ›  Agentes conectados",
                () -> colSub(bloqueListaAg, btnIrClaves, tarjetaConectados)));
        LinearLayout info = Ui.col(this);
        info.addView(Ui.tv(this, "Cómo conectar un agente · 3 pasos", 16, Tema.texto, true));
        info.addView(Ui.tv(this, "1 Copia tu endpoint · 2 Añade tu agente (CLI, IDE o API) · 3 Empieza a usar: tus peticiones aparecerán aquí", 13, Tema.texto, false));
        info.addView(Ui.tv(this, "Usa el endpoint " + Red.ENDPOINT_V1 + " con la clave unificada del motor. La clave no se muestra completa aquí; se genera dentro del servidor y queda cifrada en sus datos.",
                13, Tema.tenue, false));
        View tarjetaInfoAg = Ui.tarjeta(this, info);
        c.addView(filaSub("Cómo conectar un agente", "3 pasos con tu endpoint",
                "Agentes  ›  Cómo conectar", () -> tarjetaInfoAg));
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
        // 008 clonada: rejilla 3x3 con assets exactos y valores reales/—
        String[][] tilesAn = {
                {"asset_an_uso", "Uso", motorActivo() ? "Resumen real abajo" : "Motor detenido"},
                {"asset_an_tokens", "Tokens", "Resumen real abajo"},
                {"asset_an_latencia", "Latencia", "Resumen real abajo"},
                {"asset_an_costes", "Costes", "Sin facturación local"},
                {"asset_an_proveedores", "Proveedores", "Ver distribución abajo"},
                {"asset_an_modelos", "Modelos", modelosCache.length() + " en catálogo"},
                {"asset_an_errores", "Errores", "Resumen real abajo"},
                {"asset_an_graficos", "Gráficos", "Ver tendencias"},
                {"asset_an_exportar", "Exportar", "PDF · CSV · JSON"}};
        int[] acentosAn = {Clon.CIAN, Clon.VIOLETA, Clon.AZUL};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                String[] t = tilesAn[f * 3 + colI];
                fila.addView(tileClon(t[0], t[1], t[2], acentosAn[colI], false,
                        v -> {
                            if (!t[1].equals("Exportar")) {
                                Ui.toast(this, t[1] + ": " + t[2]); return;
                            }
                            String resumen = "FreeLLMAPI · Analítica\n"
                                    + "Motor: " + MotorService.estado + "\n"
                                    + "Modelos en catálogo: " + modelosCache.length()
                                    + "\nResumen real del motor en pantalla; "
                                    + "rango por días aún sin conectar.";
                            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                                    .setType("text/plain")
                                    .putExtra(Intent.EXTRA_SUBJECT, "Analítica FreeLLMAPI")
                                    .putExtra(Intent.EXTRA_TEXT, resumen),
                                    "Exportar analítica"));
                        }, 140, 66, false));
            }
            c.addView(fila);
        }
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
                : "Inicia el motor en Ajustes", 13, Tema.tenue, false);
        View tarjetaDetalleAn = Ui.tarjeta(this, detalle);
        // Actividad por modelo + proveedores + salud
        LinearLayout colActividad = Ui.col(this);
        colActividad.addView(Ui.tv(this, "Actividad por modelo", 17, Tema.texto, true));
        colActividad.addView(Ui.tv(this, "Peticiones por modelo (el motor no da serie por días)",
                12, Tema.tenue, false));
        LinearLayout barrasActividad = Ui.col(this);
        barrasActividad.addView(Ui.tv(this, motorActivo() ? "Cargando…" : "Sin datos: motor detenido",
                13, Tema.tenue, false));
        colActividad.addView(barrasActividad);
        View tarjetaActividadAn = Ui.tarjeta(this, colActividad);
        LinearLayout colProv = Ui.col(this);
        colProv.addView(Ui.tv(this, "Proveedores", 17, Tema.texto, true));
        colProv.addView(Ui.tv(this, "Distribución de peticiones · Ver todo ›", 12, Tema.tenue, false));
        LinearLayout barrasProv = Ui.col(this);
        barrasProv.addView(Ui.tv(this, motorActivo() ? "Cargando…" : "Sin datos: motor detenido",
                13, Tema.tenue, false));
        colProv.addView(barrasProv);
        View tarjetaProvAn = Ui.tarjeta(this, colProv);
        c.addView(filaSub("Actividad y proveedores", "Detalle, actividad por modelo y proveedor",
                "Analítica  ›  Actividad y proveedores",
                () -> colSub(tarjetaDetalleAn, tarjetaActividadAn, tarjetaProvAn)));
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
        View tarjetaSaludAn = Ui.tarjeta(this, colSalud);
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
        View tarjetaCuotasAn = Ui.tarjeta(this, colCuotas);
        c.addView(filaSub("Salud y cuotas", "Salud de la API y límites gratuitos",
                "Analítica  ›  Salud y cuotas",
                () -> colSub(tarjetaSaludAn, tarjetaCuotasAn)));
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
                    } else {
                        pintarBarras(barrasActividad, filas, 7);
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
        final Runnable[] pintarRef0 = new Runnable[1];
        // 009 Registros: rejilla 3x3 exacta de la imagen, acciones reales.
        String[][] tilesReg = {
                {"asset_reg_servidor", "Servidor"}, {"asset_reg_peticiones", "Peticiones"},
                {"asset_reg_errores", "Errores"}, {"asset_reg_auditoria", "Auditoría"},
                {"asset_reg_terminal", "Terminal"}, {"asset_reg_sistema", "Sistema"},
                {"asset_reg_filtrar", "Filtrar"}, {"asset_reg_exportar", "Exportar"},
                {"asset_reg_borrar", "Borrar"}};
        int[] acentosReg = {Omega.CIAN, Omega.CIAN, Tema.peligro, Omega.VIOLETA,
                Omega.CIAN, Omega.CIAN, Omega.VIOLETA, Omega.CIAN, Tema.peligro};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                View.OnClickListener accion;
                switch (i) {
                    case 0: accion = v -> { filtroSel[0] = "Todos"; if (pintarRef0[0] != null) pintarRef0[0].run(); }; break;
                    case 1: accion = v -> { filtroSel[0] = "Info"; if (pintarRef0[0] != null) pintarRef0[0].run(); }; break;
                    case 2: accion = v -> { filtroSel[0] = "Error"; if (pintarRef0[0] != null) pintarRef0[0].run(); }; break;
                    case 3: accion = v -> irA("auditoria"); break;
                    case 4: accion = v -> irA("terminal"); break;
                    case 5: accion = v -> Ui.dialogo(this).setTitle("Sistema")
                            .setMessage(MotorService.diagnostico())
                            .setPositiveButton("Cerrar", null).show(); break;
                    case 6: accion = v -> {
                        String[] fs = {"Todos", "Info", "Éxito", "Aviso", "Error"};
                        Ui.dialogo(this).setTitle("Filtrar registros")
                                .setItems(fs, (d, w) -> { filtroSel[0] = fs[w];
                                    if (pintarRef0[0] != null) pintarRef0[0].run(); }).show();
                    }; break;
                    case 7: accion = v -> exportarRegistros(entradas[0]); break;
                    default: accion = v -> { entradas[0] = new JSONArray();
                        if (pintarRef0[0] != null) pintarRef0[0].run();
                        Ui.toast(this, "Vista limpia; el servidor conserva sus registros"); };
                }
                fila.addView(tileClon(tilesReg[i][0], tilesReg[i][1], null, acentosReg[i],
                        false, accion, 168, 92, false));
            }
            c.addView(fila);
        }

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
        final Runnable[] pintarRef = pintarRef0;
        LinearLayout filaFiltros = Ui.row(this);
        filaFiltros.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), 0);
        filaFiltros.addView(Ui.tv(this, "⧩ Filtros", 16, Tema.texto, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        String[] rangos = {"Última 1 h", "Últimas 24 h", "Últimos 7 días", "Todo"};
        filaFiltros.addView(Ui.btn(this, "Últimas 24 h ▾", false, v -> {
            Ui.dialogo(this).setTitle("Rango de registros")
                    .setItems(rangos, (d, w) -> {
                        rangoMs[0] = w == 0 ? 3600_000L : w == 1 ? 24L * 3600_000
                                : w == 2 ? 7L * 24 * 3600_000 : 0;
                        ((Button) v).setText(rangos[w] + " ▾");
                        pintarRef[0].run();
                    }).show();
        }));
        android.widget.EditText buscar = Ui.input(this, "Buscar en registros…", false);
        LinearLayout lista = Ui.col(this);
        TextView tConsola = Ui.tv(this, "CONSOLA DE LOGS", 14, Omega.CIAN, true);
        String[] filtros = {"Todos", "Info", "Éxito", "Aviso", "Error"};
        LinearLayout colConsola = Ui.col(this);
        colConsola.addView(tConsola);
        colConsola.addView(lista);
        // Motor
        LinearLayout motor = Ui.col(this);
        motor.addView(Ui.tv(this, "Motor", 16, Tema.texto, true));
        TextView diag = Ui.tv(this, MotorService.diagnostico(), 12, Tema.texto, false);
        diag.setTextIsSelectable(true);
        motor.addView(diag);
        View tarjetaMotorReg = Ui.tarjeta(this, motor);
        c.addView(filaSub("Diagnóstico del motor", "Estado y diagnóstico real",
                "Registros  ›  Diagnóstico del motor", () -> tarjetaMotorReg));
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
                fila.setOnClickListener(v -> Ui.dialogo(this)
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

        // 010 Ajustes: rejilla 3x3 exacta; datos reales (puerto 3001, versión real).
        String[][] tilesAju = {
                {"asset_aju_servidor", "Servidor", "Local · Remoto"},
                {"asset_aju_puerto", "Puerto", Red.PUERTO_MOTOR + " · HTTP"},
                {"asset_aju_tema", "Tema", Tema.nombreTema},
                {"asset_aju_idioma", "Idioma", "Español"},
                {"asset_aju_notificaciones", "Notificaciones",
                        notificacionesPermitidas() ? "Activadas" : "No permitidas"},
                {"asset_aju_seguridad", "Seguridad", "Clave local"},
                {"asset_aju_copia", "Copia", "Respaldo"},
                {"asset_aju_actualizaciones", "Actualizaciones", Ui.version(this)},
                {"asset_aju_avanzado", "Avanzado", "Editor de diseño"}};
        int[] acentosAju = {Omega.CIAN, Omega.VIOLETA, Omega.MAGENTA, Omega.CIAN,
                Omega.VIOLETA, Omega.CIAN, Omega.CIAN, Omega.VIOLETA, Omega.CIAN};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                View.OnClickListener accion;
                switch (i) {
                    case 0: accion = v -> copiar(Red.ENDPOINT_V1); break;
                    case 1: accion = v -> copiar(String.valueOf(Red.PUERTO_MOTOR)); break;
                    case 2: accion = v -> irA("temas"); break;
                    case 3: accion = v -> Ui.toast(this, "Idioma de la aplicación: Español"); break;
                    case 4: accion = v -> pedirNotificaciones(); break;
                    case 5: accion = v -> Ui.toast(this,
                            "PRÓXIMAMENTE: PIN/biometría sin conectar; la clave local está abajo"); break;
                    case 6: accion = v -> guardarCopiaAjustes(); break;
                    case 7: accion = v -> Actualizador.comprobar(this, true, null); break;
                    default: accion = v -> irA("editor-diseno");
                }
                fila.addView(tileClon(tilesAju[i][0], tilesAju[i][1], tilesAju[i][2],
                        acentosAju[i], false, accion, 178, 84, i == 5));
            }
            c.addView(fila);
        }
        LinearLayout filaLibre = Ui.row(this);
        filaLibre.addView(Clon.asset(this, "asset_logo_f_hexagonal", 44));
        LinearLayout textosLibre = Ui.col(this);
        textosLibre.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosLibre.addView(Ui.tv(this, "FreeLLMAPI", 16, Tema.texto, true));
        textosLibre.addView(Ui.tv(this, motorActivo()
                ? "Ajustes guardados · Motor en línea" : "Ajustes guardados · Motor detenido",
                12, Tema.tenue, false));
        filaLibre.addView(textosLibre,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView chipLibre = Ui.tv(this, motorActivo() ? "● Activo" : "● Detenido", 12,
                motorActivo() ? Tema.exito : Tema.peligro, true);
        chipLibre.setBackground(Clon.chipContorno(this,
                motorActivo() ? Tema.exito : Tema.peligro));
        chipLibre.setPadding(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 12), Ui.dp(this, 5));
        filaLibre.addView(chipLibre);
        c.addView(Ui.tarjeta(this, filaLibre));
        // App
        LinearLayout filaApp = Ui.row(this);
        filaApp.addView(Omega.icono(this, "F", Omega.VIOLETA, 52));
        LinearLayout textosApp = Ui.col(this);
        textosApp.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosApp.addView(Ui.tv(this, "FreeLLMAPI", 17, Tema.texto, true));
        textosApp.addView(Ui.tv(this, Ui.version(this) + " · Local · motor Node ARM64 dentro de la app",
                13, Tema.tenue, false));
        filaApp.addView(textosApp, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaApp.addView(Omega.chipEstado(this, "Local", true));
        c.addView(Ui.tarjeta(this, filaApp));
        LinearLayout bloqueServSeg = Ui.col(this);
        bloqueServSeg.addView(Omega.seccion(this, "Servidor y seguridad", null, null));
        // Servidor
        LinearLayout servidor = Ui.col(this);
        LinearLayout filaServ = Ui.row(this);
        filaServ.addView(Omega.icono(this, "▤", Omega.CIAN, 52));
        LinearLayout textosServ = Ui.col(this);
        textosServ.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosServ.addView(Ui.tv(this, "Servidor", 17, Tema.texto, true));
        textosServ.addView(Ui.tv(this, Red.ENDPOINT_V1 + " · solo este teléfono",
                13, Omega.CIAN, true));
        filaServ.addView(textosServ, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaServ.addView(Omega.chipEstado(this, motorActivo() ? "En línea" : MotorService.estado, motorActivo()));
        servidor.addView(filaServ);
        LinearLayout statsServ = Ui.row(this);
        statsServ.addView(statMini("Puerto", String.valueOf(Red.PUERTO_MOTOR)), peso());
        TextView tLatencia = statMini("Latencia", "—");
        statsServ.addView(tLatencia, peso());
        long iniMotor = 0;
        try { iniMotor = Long.parseLong(Prefs.get(Prefs.K_MOTOR_INICIO_MS, "0")); } catch (Exception e) { }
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
                Ui.btn(this, "Copiar endpoint", false, v -> copiar(Red.ENDPOINT_V1)),
                Ui.btn(this, "Probar /api/ping", false, v -> medirPing(tLatencia, "Latencia"))));
        bloqueServSeg.addView(Ui.tarjeta(this, servidor));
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
        seguridad.addView(Ui.filaBotones(this, Ui.btnProximamente(this, "Activada", true,
                v -> Ui.toast(this,
                "PRÓXIMAMENTE: interruptor de autenticación sin conectar; el motor ya exige sesión local"))));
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
        bloqueServSeg.addView(Ui.tarjeta(this, seguridad));
        c.addView(filaSub("Servidor y seguridad", "Endpoint, autenticación y clave unificada",
                "Ajustes  ›  Servidor y seguridad", () -> bloqueServSeg));
        LinearLayout bloqueSistema = Ui.col(this);
        bloqueSistema.addView(Omega.seccion(this, "Sistema y datos", null, null));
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
        bloqueSistema.addView(Ui.tarjeta(this, colBateria));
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
        bloqueSistema.addView(Ui.tarjeta(this, copias));
        // Acceso del sistema resumen
        LinearLayout acceso = Ui.col(this);
        acceso.addView(Ui.tv(this, "Permisos", 17, Tema.texto, true));
        acceso.addView(filaPermiso("🔔 Notificaciones",
                notificacionesPermitidas() ? "Permitido" : "No permitido", notificacionesPermitidas(),
                v -> pedirNotificaciones()));
        acceso.addView(filaPermiso("🗂 Almacenamiento propio", "Permitido", true,
                v -> Ui.toast(this, "La app usa su almacenamiento propio, sin permiso extra")));
        acceso.addView(filaPermiso("⚙ Segundo plano",
                bateriaSinOptimizar() ? "Sin restricción" : "Restringido", bateriaSinOptimizar(),
                v -> Ui.toast(this, bateriaSinOptimizar()
                        ? "Sin restricción de batería: el motor puede seguir en segundo plano"
                        : "Restringido por optimización de batería de Android")));
        bloqueSistema.addView(Ui.tarjeta(this, acceso));
        bloqueSistema.addView(Actualizador.crearTarjetaRepo(this));
        c.addView(filaSub("Sistema y datos", "Batería, copias, acceso y actualización",
                "Ajustes  ›  Sistema y datos", () -> bloqueSistema));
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

    private int colorTema(int idx) {
        int[] colores = {0xFF00E5FF, 0xFF10D98A, 0xFFFF3B30, 0xFF8B5CF6, 0xFFD4AF37, 0xFF0284C7};
        return colores[Math.max(0, Math.min(idx, colores.length - 1))];
    }

    private String descTema(int idx) {
        String[] desc = {"Cristal oscuro cian violeta", "Verde esmeralda cristal",
                "Plasma rojo intenso", "Aurora boreal suave", "Mármol negro y oro",
                "Hielo ártico cristalino", "Futurista cian y violeta"};
        return desc[Math.max(0, Math.min(idx, desc.length - 1))];
    }

    private void guardarCopiaAjustes() {
        new Thread(() -> {
            try {
                JSONObject o = new JSONObject();
                String[] clavesTexto = {"temaNombre", Prefs.K_HIBRIDO, Prefs.K_ACCESO_SISTEMA, Prefs.K_RUTA_ACCESO};
                for (String k : clavesTexto) o.put(k, Prefs.get(k, ""));
                String[] clavesEnteras = {Prefs.K_TEMA, Prefs.K_ACENTO, Prefs.K_ACENTO_CUSTOM, Prefs.K_FONDO, Prefs.K_FONDO_CUSTOM,
                        Prefs.K_RELIEVE, Prefs.K_ESQUINAS, Prefs.K_TEXTO, Prefs.K_DENSIDAD, Prefs.K_BARRA, Prefs.K_FONDO_PANTALLA};
                for (String k : clavesEnteras) o.put(k, Prefs.getInt(k, -1));
                o.put("accesoRapido", Prefs.getArr(Prefs.K_ACCESO_RAPIDO));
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
                String[] clavesTexto = {Prefs.K_HIBRIDO, Prefs.K_ACCESO_SISTEMA, Prefs.K_RUTA_ACCESO};
                for (String k : clavesTexto)
                    if (!o.optString(k).isEmpty()) Prefs.put(k, o.optString(k));
                String[] clavesEnteras = {Prefs.K_TEMA, Prefs.K_ACENTO, Prefs.K_ACENTO_CUSTOM, Prefs.K_FONDO, Prefs.K_FONDO_CUSTOM,
                        Prefs.K_RELIEVE, Prefs.K_ESQUINAS, Prefs.K_TEXTO, Prefs.K_DENSIDAD, Prefs.K_BARRA, Prefs.K_FONDO_PANTALLA};
                for (String k : clavesEnteras)
                    if (o.has(k) && o.optInt(k, -1) >= 0) Prefs.putInt(k, o.optInt(k));
                JSONArray accesos = o.optJSONArray("accesoRapido");
                if (accesos != null) Prefs.putArr(Prefs.K_ACCESO_RAPIDO, accesos);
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

        // 012 Temas: rejilla 3x3 exacta; v1.8.4 todos reales (paletas Tema).
        int[] idxTem = {6, 7, 8, 0, 9, 10, 11, 12, -1};
        String[][] tilesTem = {
                {"asset_tem_futurista", "Futurista", "Cian y violeta"},
                {"asset_tem_oscuro", "Oscuro", "Noche profunda"},
                {"asset_tem_claro", "Claro", "Luz diurna"},
                {"asset_tem_neon", "Neón", "Brillo intenso"},
                {"asset_tem_cristal", "Cristal", "Transparente"},
                {"asset_tem_metal", "Metal", "Acero pulido"},
                {"asset_tem_oled", "OLED", "Negro puro"},
                {"asset_tem_degradado", "Degradado", "Color fluido"},
                {"asset_tem_personalizado", "Personalizado", "A tu estilo"}};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                boolean actual = idxTem[i] >= 0 && Tema.indiceTema == idxTem[i];
                View.OnClickListener accion;
                if (i == 8) accion = v -> Ui.toast(this,
                        "Personaliza acento, fondo y relieve en los controles de abajo");
                else accion = v -> { Prefs.putInt(Prefs.K_TEMA, idxTem[i]); refrescar(); };
                fila.addView(tileClon(tilesTem[i][0], tilesTem[i][1],
                        actual ? "Actual ●" : tilesTem[i][2],
                        Omega.CIAN, actual, accion, 188, 96, false));
            }
            c.addView(fila);
        }
        c.addView(Omega.seccion(this, "Más temas", Tema.nombreTema + " activo", null));
        LinearLayout filaActual = null;
        for (int i = 0; i < Tema.TEMAS.length; i++) {
            if (i == 0 || i == 6) continue;
            if (filaActual == null || filaActual.getChildCount() >= 3) {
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
            col.addView(Ui.uniforme(Ui.tv(this, Tema.TEMAS[idx], 14, Tema.texto, true), 2));
            col.addView(Ui.uniforme(Ui.tv(this, descTema(idx), 11, Tema.tenue, false), 2));
            View tarjeta = Ui.tarjeta(this, col);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
            tarjeta.setLayoutParams(lp);
            tarjeta.setOnClickListener(v -> { Prefs.putInt(Prefs.K_TEMA, idx); refrescar(); });
            filaActual.addView(tarjeta);
        }
        if (filaActual != null) while (filaActual.getChildCount() < 3)
            filaActual.addView(Ui.hueco(this));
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
        c.addView(filaSub("Personalización", "Colores, relieve, esquinas, texto y densidad",
                "Temas  ›  Personalización",
                () -> Ui.tarjeta(this, vistaTemasControles())));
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
        col.addView(filaColores(Tema.ACENTOS, Tema.ACENTO_NOMBRES, Prefs.K_ACENTO, Prefs.K_ACENTO_CUSTOM));
        col.addView(Ui.tv(this, "Color de fondo · " + Tema.FONDOS.length + " colores", 16, Tema.texto, true));
        col.addView(filaColores(Tema.FONDOS, Tema.FONDO_NOMBRES, Prefs.K_FONDO, Prefs.K_FONDO_CUSTOM));
        col.addView(Ui.tv(this, "Personalizar colores", 16, Tema.texto, true));
        col.addView(Ui.tv(this, "en acento y fondo", 12, Tema.tenue, false));
        col.addView(filaColorPersonalizado("Acento personalizado", Tema.acento, Prefs.K_ACENTO_CUSTOM));
        col.addView(filaColorPersonalizado("Fondo personalizado", Tema.fondo, Prefs.K_FONDO_CUSTOM));
        col.addView(segmentos("Relieve · efecto cristal 3D", Prefs.K_RELIEVE,
                new String[]{"Plano", "Suave", "Medio", "Fuerte"}));
        col.addView(segmentos("Esquinas · radio de borde", Prefs.K_ESQUINAS,
                new String[]{"Rectas", "Suaves", "Redondas", "Muy red."}));
        col.addView(segmentos("Texto · tamaño", Prefs.K_TEXTO,
                new String[]{"Pequeño", "Normal", "Grande", "Muy grande"}));
        col.addView(segmentos("Densidad · espaciado", Prefs.K_DENSIDAD,
                new String[]{"Compacta", "Normal", "Amplia"}));
        col.addView(segmentos("Barra inferior · fondo", Prefs.K_BARRA,
                new String[]{"Sólida", "Cristal", "Mínima"}));
        col.addView(Ui.tv(this, "Degradado", 14, Tema.texto, true));
        col.addView(Omega.proximamente(this));
        col.addView(segmentos("Fondo de pantalla", Prefs.K_FONDO_PANTALLA,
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
        Ui.dialogo(this).setTitle("Personalizar colores").setView(col)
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
    /** Abre un ajuste real del sistema; si el teléfono no lo ofrece, lo dice. */
    private void abrirAjustesSistema(String accion, Uri datos) {
        try {
            Intent i = new Intent(accion);
            if (datos != null) i.setData(datos);
            startActivity(i);
        } catch (Exception e) {
            Ui.toast(this, "Este teléfono no ofrece ese ajuste: " + e.getMessage());
        }
    }

    /** Ubicación real v1.8.4: permiso + última fijación del sistema. */
    private void mostrarUbicacion() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 45);
            Ui.toast(this, "Concede el permiso y toca Ubicación otra vez");
            return;
        }
        try {
            android.location.LocationManager lm = (android.location.LocationManager)
                    getSystemService(LOCATION_SERVICE);
            android.location.Location mejor = null;
            if (lm != null) for (String p : lm.getProviders(true)) {
                android.location.Location l = lm.getLastKnownLocation(p);
                if (l != null && (mejor == null || l.getTime() > mejor.getTime())) mejor = l;
            }
            String msg = mejor == null
                    ? "Permiso concedido. Aún no hay fijación guardada: activa la "
                            + "ubicación del teléfono y vuelve a tocar."
                    : "Latitud " + mejor.getLatitude() + "\nLongitud "
                            + mejor.getLongitude() + "\nPrecisión ±"
                            + Math.round(mejor.getAccuracy()) + " m · proveedor "
                            + mejor.getProvider();
            Ui.dialogo(this).setTitle("Ubicación").setMessage(msg)
                    .setPositiveButton("Cerrar", null).show();
        } catch (Exception e) {
            Ui.toast(this, "No se pudo leer la ubicación: " + e.getMessage());
        }
    }

    private View vistaAccesoSistemaPantalla() {
        LinearLayout c = Ui.col(this);
        c.addView(cabeceraGrande("🛡", Omega.CIAN, "ACCESO DEL SISTEMA",
                "Elige cómo FreeLLMAPI accede al sistema para funciones avanzadas.",
                Omega.chipEstado(this, Prefs.get(Prefs.K_ACCESO_SISTEMA, "ninguno").toUpperCase(Locale.US), true)));
        // 013 Acceso del sistema: rejilla 3x3 exacta de la imagen, estados
        // y acciones reales (permisos/ajustes del sistema); Ubicación real v1.8.4.
        boolean camOk = checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
        boolean micOk = checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
        int batPct = bateriaPorcentaje();
        String[][] tilesAcs = {
                {"asset_acs_accesibilidad", "Accesibilidad", "Agente de pantalla"},
                {"asset_acs_notificaciones", "Notificaciones",
                        notificacionesPermitidas() ? "Activadas" : "No permitidas"},
                {"asset_acs_bateria", "Batería", (batPct >= 0 ? batPct + " % · " : "")
                        + (bateriaSinOptimizar() ? "sin optimizar" : "optimizada")},
                {"asset_acs_almacenamiento", "Almacenamiento",
                        espacioLibreTexto() + " libres"},
                {"asset_acs_camara", "Cámara", camOk ? "Permitida" : "Sin permiso"},
                {"asset_acs_microfono", "Micrófono", micOk ? "Permitido" : "Sin permiso"},
                {"asset_acs_ubicacion", "Ubicación",
                        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                                == PackageManager.PERMISSION_GRANTED
                                ? "Permitida" : "Sin permiso"},
                {"asset_acs_superposicion", "Superposición",
                        android.provider.Settings.canDrawOverlays(this)
                                ? "Permitida" : "Sin permiso"},
                {"asset_acs_arranque", "Arranque", "Al encender"}};
        int[] acentosAcs = {Omega.CIAN, Omega.CIAN, Tema.exito, Omega.VIOLETA,
                Omega.CIAN, Omega.VIOLETA, Tema.peligro, Omega.CIAN, Omega.CIAN};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                View.OnClickListener accion;
                switch (i) {
                    case 0: accion = v -> abrirAjustesSistema(
                            android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS, null); break;
                    case 1: accion = v -> pedirNotificaciones(); break;
                    case 2: accion = v -> abrirAjustesSistema(
                            android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                            null); break;
                    case 3: accion = v -> abrirAjustesSistema(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName())); break;
                    case 4: accion = v -> {
                        if (checkSelfPermission(Manifest.permission.CAMERA)
                                == PackageManager.PERMISSION_GRANTED)
                            Ui.toast(this, "Cámara permitida");
                        else requestPermissions(
                                new String[]{Manifest.permission.CAMERA}, 41);
                    }; break;
                    case 5: accion = v -> {
                        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                                == PackageManager.PERMISSION_GRANTED)
                            Ui.toast(this, "Micrófono permitido");
                        else requestPermissions(
                                new String[]{Manifest.permission.RECORD_AUDIO}, 42);
                    }; break;
                    case 6: accion = v -> mostrarUbicacion(); break;
                    case 7: accion = v -> abrirAjustesSistema(
                            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())); break;
                    default: accion = v -> Ui.dialogo(this).setTitle("Arranque")
                            .setMessage("FreeLLMAPI declara RECEIVE_BOOT_COMPLETED: "
                                    + "al encender el teléfono puede restaurar sus "
                                    + "servicios. El motor no se inicia solo sin tu orden.")
                            .setPositiveButton("Cerrar", null).show();
                }
                fila.addView(tileClon(tilesAcs[i][0], tilesAcs[i][1], tilesAcs[i][2],
                        acentosAcs[i], false, accion, 178, 84, false));
            }
            c.addView(fila);
        }
        // Tarjeta ancha de la imagen 013: Permisos del sistema.
        LinearLayout filaPerm = Ui.row(this);
        filaPerm.addView(Clon.asset(this, "asset_acs_permisos", 48));
        LinearLayout textosPerm = Ui.col(this);
        textosPerm.setPadding(Ui.dp(this, 12), 0, 0, 0);
        textosPerm.addView(Ui.tv(this, "Permisos del sistema", 16, Tema.texto, true));
        textosPerm.addView(Ui.tv(this, "Gestiona los accesos de FreeLLMAPI",
                12, Tema.tenue, false));
        filaPerm.addView(textosPerm,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaPerm.addView(Ui.tv(this, "›", 20, Omega.CIAN, true));
        filaPerm.setOnClickListener(v -> abrirAjustesSistema(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName())));
        c.addView(Ui.tarjeta(this, filaPerm));
        String actual = Prefs.get(Prefs.K_ACCESO_SISTEMA, "ninguno");
        LinearLayout bloqueModoAcceso = Ui.col(this);
        bloqueModoAcceso.addView(tarjetaAccesoSistema("👑", "Root",
                "Acceso total al sistema mediante Magisk / KernelSU. Ideal para control completo.",
                "root", actual, false));
        bloqueModoAcceso.addView(tarjetaAccesoSistema("🛡", "Shizuku",
                "Usa la API de Shizuku para permisos elevados sin root. Más seguro y compatible.",
                "shizuku", actual, true));
        bloqueModoAcceso.addView(tarjetaAccesoSistema("📱", "Sin root ni Shizuku",
                "Modo básico. Solo funciones estándar de Android, sin privilegios especiales.",
                "ninguno", actual, false));
        boolean deteccionAuto = Prefs.getBool(Prefs.K_DETECCION_ACCESO_AUTO, true);
        TextView notaDet = Ui.tv(this, deteccionAuto ? "● Detección automática activada"
                : "○ Detección automática desactivada", 13, Omega.CIAN, true);
        notaDet.setGravity(Gravity.END);
        notaDet.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
        bloqueModoAcceso.addView(notaDet);
        bloqueModoAcceso.addView(Ui.tv(this, "Root da uid 0 si el teléfono está rooteado. Shizuku da shell uid 2000, sin root ni red cruda completa. Sin acceso, identidad de app. La detección es honesta: si no está disponible, las funciones que lo necesitan mostrarán el motivo.",
                12, Tema.tenue, false));
        // Identidad UID real
        c.addView(filaSub("Modo de acceso", "Root, Shizuku o sin privilegios",
                "Acceso del sistema  ›  Modo de acceso", () -> bloqueModoAcceso));
        LinearLayout bloqueUid = Ui.col(this);
        bloqueUid.addView(Omega.seccion(this, "Identidad UID", null, null));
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
        bloqueUid.addView(Ui.tarjeta(this, colUid));
        c.addView(filaSub("Identidad UID", "Usuario, grupo y Android ID",
                "Acceso del sistema  ›  Identidad UID", () -> bloqueUid));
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
                "Captura MediaProjection real con tu consentimiento", "Disponible", true,
                v -> pedirCaptura(new CapturaService.Resultado() {
                    public void ok(String ruta, long bytes) {
                        Ui.toast(MainActivity.this,
                                "Captura guardada: " + ruta + " (" + bytes + " bytes)");
                    }
                    public void err(String mensaje) {
                        Ui.toast(MainActivity.this, "Captura no realizada: " + mensaje);
                    }
                }), false));
        capacidades.addView(filaCapacidad("🛡", "Riesgo y detección automática",
                "Analiza root, hooks, emulador y entorno", "Escaneo auto", deteccionAuto,
                v -> irA("acceso-sistema"), false));
        View tarjetaCapacidades = Ui.tarjeta(this, capacidades);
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
            Prefs.putBool(Prefs.K_DETECCION_ACCESO_AUTO, !Prefs.getBool(Prefs.K_DETECCION_ACCESO_AUTO, true));
            irA("acceso-sistema");
        }));
        colRiesgo.addView(filaAuto);
        View tarjetaRiesgo = Ui.tarjeta(this, colRiesgo);
        c.addView(filaSub("Capacidades y riesgo", "Terminal, red, captura y detección",
                "Acceso del sistema  ›  Capacidades y riesgo",
                () -> colSub(tarjetaCapacidades, tarjetaRiesgo)));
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
            Prefs.put(Prefs.K_ACCESO_SISTEMA, valor);
            if (Prefs.getBool(Prefs.K_DETECCION_ACCESO_AUTO, true))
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
        String hibrido = Prefs.get(Prefs.K_HIBRIDO, "freellmapi");
        c.addView(cabeceraGrande("∞", Omega.CIAN, "SERVIDOR HÍBRIDO",
                "Combina FreeLLMAPI, API online e IA local Android",
                Omega.chipEstado(this, motorActivo() ? "Online" : MotorService.estado, motorActivo())));
        // 014 Servidor híbrido: rejilla 3x3 exacta de la imagen; modos y
        // acciones reales (orígenes guardados, ping real, motor real).
        String[][] tilesHib = {
                {"asset_hib_local", "Local", "Puerto " + Red.PUERTO_MOTOR},
                {"asset_hib_nube", "Nube", clavesOnline() + " clave(s) online"},
                {"asset_hib_hibrido", "Híbrido", nombreHibrido(hibrido)},
                {"asset_hib_sincronizar", "Sincronizar", "Modelos y claves"},
                {"asset_hib_estado", "Estado", motorActivo() ? "Activo" : MotorService.estado},
                {"asset_hib_latencia", "Latencia", "Medir /api/ping"},
                {"asset_hib_respaldo", "Respaldo", "Copia de ajustes"},
                {"asset_hib_conectar", "Conectar", "Iniciar servidor"},
                {"asset_hib_desconectar", "Desconectar", "Detener servidor"}};
        int[] acentosHib = {Omega.CIAN, Omega.CIAN, Omega.VIOLETA, Omega.CIAN,
                Tema.exito, Omega.VIOLETA, Omega.CIAN, Omega.CIAN, Tema.peligro};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                View.OnClickListener accion;
                switch (i) {
                    case 0: accion = v -> { Prefs.put(Prefs.K_HIBRIDO, "freellmapi");
                            Ui.toast(this, "Servidor híbrido: Solo FreeLLMAPI (local)");
                            irA("hibrido"); }; break;
                    case 1: accion = v -> {
                            if (clavesOnline() == 0) {
                                Ui.toast(this, "Sin claves online: añade una en Claves "
                                        + "para usar solo Nube");
                                irA("claves");
                            } else {
                                Prefs.put(Prefs.K_HIBRIDO, "online");
                                Ui.toast(this, "Servidor híbrido: Solo Online (nube)");
                                irA("hibrido");
                            }
                        }; break;
                    case 2: accion = v -> { Prefs.put(Prefs.K_HIBRIDO, "los-tres");
                            Ui.toast(this, "Servidor híbrido: Los tres orígenes");
                            irA("hibrido"); }; break;
                    case 3: accion = v -> {
                            if (!motorActivo()) {
                                Ui.toast(this, "Motor detenido: inicia el servidor "
                                        + "para sincronizar modelos y claves");
                            } else {
                                Api.modelos(new Api.ACb() {
                                    public void ok(JSONArray a) { modelosCache = a; }
                                    public void err(String m) { }
                                });
                                Api.claves(new Api.ACb() {
                                    public void ok(JSONArray a) { clavesCache = a; }
                                    public void err(String m) { }
                                });
                                Ui.toast(this, "Sincronizando modelos y claves…");
                                irA("hibrido");
                            }
                        }; break;
                    case 4: accion = v -> Ui.dialogo(this).setTitle("Estado del servidor")
                            .setMessage(MotorService.diagnostico())
                            .setPositiveButton("Cerrar", null).show(); break;
                    case 5: accion = v -> new Thread(() -> {
                            long t0 = System.currentTimeMillis();
                            boolean ok = Api.motorActivo();
                            long ms = System.currentTimeMillis() - t0;
                            handler.post(() -> Ui.toast(this, ok
                                    ? "Latencia /api/ping: " + ms + " ms"
                                    : "/api/ping sin respuesta (motor detenido)"));
                        }).start(); break;
                    case 6: accion = v -> guardarCopiaAjustes(); break;
                    case 7: accion = v -> iniciarMotor(); break;
                    default: accion = v -> confirmarDetenerMotor();
                }
                boolean selHib = (i == 0 && "freellmapi".equals(hibrido))
                        || (i == 1 && "online".equals(hibrido))
                        || (i == 2 && "los-tres".equals(hibrido));
                fila.addView(tileClon(tilesHib[i][0], tilesHib[i][1], tilesHib[i][2],
                        acentosHib[i], selHib, accion, 178, 84, false));
            }
            c.addView(fila);
        }
        LinearLayout colEstado = Ui.col(this);
        LinearLayout filaEstado = Ui.row(this);
        filaEstado.addView(Ui.tv(this, motorActivo() ? "● Online" : "○ " + MotorService.estado,
                22, motorActivo() ? Tema.exito : Tema.tenue, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaEstado.addView(Omega.chipEstado(this, "FreeLLMAPI " + nombreHibrido(hibrido), motorActivo()));
        colEstado.addView(filaEstado);
        colEstado.addView(Ui.tv(this, "Servidor híbrido " + (motorActivo() ? "activo" : "detenido")
                + " · 🤖 Android · " + Ui.version(this), 13, Tema.tenue, false));
        LinearLayout stats = Ui.row(this);
        TextView tLatencia = statMini("LATENCIA", "—");
        TextView tPeticiones = statMini("PETICIONES", "—");
        TextView tExito = statMini("ÉXITO", "—");
        stats.addView(tLatencia, peso()); stats.addView(tPeticiones, peso()); stats.addView(tExito, peso());
        stats.addView(statMini("CLAVES ACTIVAS", String.valueOf(clavesOnline())), peso());
        colEstado.addView(stats);
        LinearLayout filaEnd = Ui.row(this);
        filaEnd.addView(Ui.tv(this, "🔗 " + Red.ENDPOINT_V1, 14, Omega.CIAN, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        filaEnd.addView(Ui.btn(this, "Copiar", false, v -> copiar(Red.ENDPOINT_V1)));
        colEstado.addView(filaEnd);
        c.addView(Ui.tarjeta(this, colEstado));
        // Combinaciones: interruptores por origen
        LinearLayout bloqueCombinaciones = Ui.col(this);
        bloqueCombinaciones.addView(Omega.seccion(this, "Combinaciones", null, null));
        bloqueCombinaciones.addView(Ui.subtitulo(this, "Activa al menos un origen; el modo se guarda al instante."));
        bloqueCombinaciones.addView(tarjetaOrigen("🤖", "FreeLLMAPI", "Android · Principal · router del repositorio",
                "freellmapi", hibrido, motorActivo()));
        bloqueCombinaciones.addView(tarjetaOrigen("🌐", "API online", "Android · Secundario (respaldo) · claves de proveedor",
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
            bloqueCombinaciones.addView(filaProv);
        }
        bloqueCombinaciones.addView(tarjetaOrigen("⬇", "IA local Android", "Hugging Face GGUF · "
                + modelosLocales().length() + " modelo(s) instalado(s)",
                "android", hibrido, modelosLocales().length() > 0));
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
        bloqueCombinaciones.addView(Ui.tarjeta(this, colAgentes));
        c.addView(filaSub("Combinaciones", "Orígenes y agentes activos por origen",
                "Servidor híbrido  ›  Combinaciones", () -> bloqueCombinaciones));
        // Pestañas Familia / Endpoints / Proveedores
        String[] pestanas = {"Familia", "Endpoints", "Proveedores"};
        int selPestana = Math.max(0, java.util.Arrays.asList(pestanas).indexOf(pestanaHibrido));
        View chipsPestanas = filaChips(pestanas, selPestana, i -> { pestanaHibrido = pestanas[i]; irA("hibrido"); });
        LinearLayout contenidoPestana = Ui.col(this);
        c.addView(filaSub("Familia, endpoints y proveedores", "Pestañas del servidor híbrido",
                "Servidor híbrido  ›  Familia y endpoints",
                () -> colSub(chipsPestanas, contenidoPestana)));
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
        String hibrido = Prefs.get(Prefs.K_HIBRIDO, "freellmapi");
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
        Prefs.put(Prefs.K_HIBRIDO, nuevo);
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
    /** Botón mini de icono: padding mínimo para que el glifo quepa y se
     *  vea dentro de una tarjeta de rejilla de 3 columnas. */
    private Button botonMini(String glifo, View.OnClickListener accion) {
        Button b = Ui.btn(this, glifo, false, accion);
        b.setTextSize(16);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6));
        return b;
    }

    private View vistaAccesoRapidoPantalla() {
        LinearLayout c = Ui.col(this);
        List<String> sel = seleccionAccesoRapido();
        c.addView(cabeceraGrande("⚡", Omega.CIAN, "ACCESO RÁPIDO PERSONALIZABLE",
                "Elige, añade, quita y reordena tus accesos directos. Hasta 8 en tu pantalla principal.",
                Omega.chipEstado(this, sel.size() + " / 8 ACCESOS", sel.size() < 8)));
        // 015 Acceso rápido: rejilla 3x3 exacta de la imagen; cada tile
        // ejecuta/navega de verdad. El editor personalizable sigue debajo.
        String[][] tilesRap = {
                {"asset_rap_iniciar", "Iniciar servidor",
                        motorActivo() ? "Ya activo" : "Puerto " + Red.PUERTO_MOTOR},
                {"asset_rap_detener", "Detener servidor",
                        motorActivo() ? "Activo ahora" : "Detenido"},
                {"asset_rap_chat", "Chat rápido", "Conversar"},
                {"asset_rap_modelos", "Modelos", modelosCache.length() + " cargados"},
                {"asset_rap_claves", "Claves", clavesOnline() + " online"},
                {"asset_rap_terminal", "Terminal", "Consola"},
                {"asset_rap_ialocal", "IA local",
                        modelosLocales().length() + " modelo(s) GGUF"},
                {"asset_rap_auditoria", "Auditoría", "Escaneos y CVE"},
                {"asset_rap_ajustes", "Ajustes", "Configuración"}};
        int[] acentosRap = {Omega.CIAN, Tema.peligro, Omega.VIOLETA, Omega.VIOLETA,
                Omega.CIAN, Omega.CIAN, Omega.CIAN, Omega.CIAN, Omega.CIAN};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                View.OnClickListener accion;
                switch (i) {
                    case 0: accion = v -> iniciarMotor(); break;
                    case 1: accion = v -> confirmarDetenerMotor(); break;
                    case 2: accion = v -> irA("chat"); break;
                    case 3: accion = v -> irA("modelos"); break;
                    case 4: accion = v -> irA("claves"); break;
                    case 5: accion = v -> irA("terminal"); break;
                    case 6: accion = v -> irA("ia-local"); break;
                    case 7: accion = v -> irA("auditoria"); break;
                    default: accion = v -> irA("ajustes");
                }
                fila.addView(tileClon(tilesRap[i][0], tilesRap[i][1], tilesRap[i][2],
                        acentosRap[i], false, accion, 178, 84, false));
            }
            c.addView(fila);
        }
        LinearLayout colModo = Ui.col(this);
        colModo.addView(Ui.tv(this, "Modo edición activado", 16, Tema.texto, true));
        colModo.addView(Ui.tv(this, "Toca ✕ para quitar · ↑ ↓ para reordenar"
                + (sel.size() >= 8 ? " · Límite alcanzado" : ""), 13, Tema.tenue, false));
        colModo.addView(barraProgreso(sel.size() * 100 / 8));
        LinearLayout bloqueEdicionRapido = Ui.col(this);
        bloqueEdicionRapido.addView(Ui.tarjeta(this, colModo));
        LinearLayout filaActual = null;
        for (int i = 0; i < sel.size(); i++) {
            if (i % 3 == 0) {
                filaActual = Ui.row(this);
                filaActual.setGravity(Gravity.TOP);
                filaActual.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
                bloqueEdicionRapido.addView(filaActual);
            }
            final int pos = i;
            String id = sel.get(i);
            LinearLayout col = Ui.col(this);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.addView(Omega.icono(this, glifoAcceso(id), i % 2 == 0 ? Omega.CIAN : Omega.VIOLETA, 50));
            TextView nombre = Ui.uniforme(Ui.tv(this, nombreAcceso(id), 14, Tema.texto, true), 2);
            nombre.setGravity(Gravity.CENTER);
            col.addView(nombre);
            TextView desc = Ui.uniforme(Ui.tv(this, descAcceso(id), 11, Tema.tenue, false), 2);
            desc.setGravity(Gravity.CENTER);
            col.addView(desc);
            col.addView(Omega.chipEstado(this, String.valueOf(pos + 1), true));
            col.addView(Ui.filaBotones(this,
                    botonMini("✕", v -> {
                        List<String> nueva = seleccionAccesoRapido();
                        nueva.remove(pos);
                        guardarAccesoRapido(nueva);
                        irA("acceso-rapido");
                    }),
                    botonMini("↑", v -> moverAcceso(pos, -1)),
                    botonMini("↓", v -> moverAcceso(pos, 1))));
            View tarjeta = Ui.tarjeta(this, col);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            tarjeta.setLayoutParams(lp);
            filaActual.addView(tarjeta);
            if (pos == sel.size() - 1 && sel.size() % 3 != 0 && filaActual != null) {
                for (int h = sel.size() % 3; h < 3; h++) filaActual.addView(Ui.hueco(this));
            }
        }
        if (sel.isEmpty()) bloqueEdicionRapido.addView(Ui.tarjeta(this,
                Ui.tv(this, "Sin accesos: añade el primero con «Añadir acceso»", 14, Tema.tenue, false)));
        bloqueEdicionRapido.addView(Ui.filaBotones(this,
                Ui.btn(this, "＋ Añadir acceso", true, v -> dialogoAnadirAcceso())));
        c.addView(filaSub("Personalizar accesos", "Quitar, reordenar y añadir accesos",
                "Acceso rápido  ›  Personalizar accesos", () -> bloqueEdicionRapido));
        LinearLayout previa = Ui.col(this);
        previa.addView(Ui.tv(this, "👁 Vista previa · así se verá en Inicio", 15, Tema.texto, true));
        LinearLayout filaPrevia = null;
        for (int i = 0; i < sel.size(); i++) {
            if (i % 3 == 0) {
                filaPrevia = Ui.row(this);
                filaPrevia.setGravity(Gravity.TOP);
                previa.addView(filaPrevia);
            }
            String id = sel.get(i);
            LinearLayout celda = Ui.col(this);
            celda.setGravity(Gravity.CENTER_HORIZONTAL);
            celda.addView(Omega.icono(this, glifoAcceso(id), Omega.CIAN, 50));
            TextView nombrePrevia = Ui.uniforme(
                    Ui.tv(this, nombreAcceso(id), 11, Tema.tenue, false), 2);
            nombrePrevia.setGravity(Gravity.CENTER);
            celda.addView(nombrePrevia);
            LinearLayout.LayoutParams lpPrevia = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lpPrevia.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            celda.setLayoutParams(lpPrevia);
            filaPrevia.addView(celda);
            if (i == sel.size() - 1 && sel.size() % 3 != 0) {
                for (int h = sel.size() % 3; h < 3; h++) filaPrevia.addView(Ui.hueco(this));
            }
        }
        c.addView(Ui.tarjeta(this, previa));
        c.addView(Ui.filaBotones(this,
                Ui.btn(this, "↻ Restablecer", false, v -> Ui.dialogo(this)
                        .setTitle("Restablecer acceso rápido")
                        .setMessage("Volverá a Auditoría, Terminal y Multimedia. Los cambios se guardan al instante.")
                        .setPositiveButton("Restablecer", (d, w) -> {
                            guardarAccesoRapido(new ArrayList<>(
                                    java.util.Arrays.asList("auditoria", "terminal", "multimedia")));
                            irA("acceso-rapido");
                        }).setNegativeButton("Cancelar", null).show()),
                Ui.btn(this, "Ir a Inicio", true, v -> {
                    Ui.toast(this, "Accesos guardados; se aplican al instante en Inicio");
                    irA("inicio");
                })));
        c.addView(Ui.subtitulo(this, "Tus cambios se aplican al instante en la pantalla principal."));
        return Ui.scroll(this, c);
    }

    private List<String> seleccionAccesoRapido() {
        JSONArray arr = Prefs.getArr(Prefs.K_ACCESO_RAPIDO);
        List<String> sel = new ArrayList<>();
        for (int i = 0; i < arr.length() && sel.size() < 8; i++) {
            String id = arr.optString(i);
            // Guardados antiguos con Inicio/Modelos/Chat/Claves se retiran:
            // ya viven en la barra inferior, no se duplican en Inicio.
            if (esAccesoValido(id) && !sel.contains(id)) sel.add(id);
        }
        if (sel.isEmpty()) {
            sel.add("auditoria"); sel.add("terminal"); sel.add("multimedia");
        }
        return sel;
    }

    private void guardarAccesoRapido(List<String> sel) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < sel.size() && i < 8; i++) arr.put(sel.get(i));
        Prefs.putArr(Prefs.K_ACCESO_RAPIDO, arr);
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
        Ui.dialogo(this).setTitle("Añadir acceso · elegir de la lista")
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
            case "multimedia": return "🎬";
            case "agentes": return "🤖";
            case "analitica": return "📊";
            case "registros": return "📄";
            case "ajustes": return "⚙";
            case "temas": return "🎨";
            case "hibrido": return "∞";
            case "acceso-sistema": return "🛡";
            case "ia-local": return "⬇";
            case "agente-pantalla": return "◉";
            case "editor-diseno": return "✎";
            case "acerca": return "ℹ";
            default: return "⚡";
        }
    }

    private String descAcceso(String id) {
        switch (id) {
            case "auditoria": return "Escaneos y CVE";
            case "terminal": return "Consola y comandos";
            case "multimedia": return "Imágenes y audio";
            case "agentes": return "Automatización IA";
            case "analitica": return "Uso y latencia";
            case "registros": return "Motor y servidor";
            case "ajustes": return "Configuración";
            case "temas": return "Apariencia";
            case "hibrido": return "Orígenes combinados";
            case "acceso-sistema": return "Root y Shizuku";
            case "ia-local": return "GGUF sin nube";
            case "agente-pantalla": return "Pantalla y mapeo";
            case "editor-diseno": return "Tokens en vivo";
            case "acerca": return "Versión y licencias";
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
            if (i % 3 == 0) { fila = Ui.row(this); col.addView(fila); }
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
        t.setMinLines(3);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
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
