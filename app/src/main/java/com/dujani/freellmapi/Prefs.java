/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

/**
 * Preferencias persistentes de la app (SharedPreferences privadas).
 *
 * Contrato usado por el resto de módulos:
 *   init / get / put / getInt / putInt / getBool / putBool / getArr / putArr.
 *
 * Las claves sensibles nunca se guardan aquí en claro: quien las guarde
 * debe cifrarlas antes con {@link Cripto} y guardar solo el texto cifrado.
 */
public final class Prefs {

    private static final String NOMBRE = "freellmapi";

    // Claves de preferencias (v1.4.2: única definición; los valores no cambian,
    // así que los datos ya guardados se siguen leyendo igual).
    public static final String K_ACCESO_RAPIDO = "accesoRapido";
    public static final String K_ACCESO_SISTEMA = "accesoSistema";
    public static final String K_ACENTO = "acento";
    public static final String K_ACENTO_CUSTOM = "acentoCustom";
    public static final String K_BARRA = "barra";
    public static final String K_CHAT_FEEDBACK_NEG = "chatFeedbackNeg";
    public static final String K_CHAT_FEEDBACK_POS = "chatFeedbackPos";
    public static final String K_CVE_SERVIDOR = "cve_servidor";
    public static final String K_CVE_SERVIDOR_CONSENTIMIENTO = "cve_servidor_consentimiento";
    public static final String K_DENSIDAD = "densidad";
    public static final String K_DETECCION_ACCESO_AUTO = "deteccionAccesoAuto";
    public static final String K_ALL_UNCENSORED_ACTIVO = "allUncensoredActivo";
    public static final String K_ALL_UNCENSORED_MODELO = "allUncensoredModelo";
    public static final String K_ALL_UNCENSORED_SYNC = "allUncensoredSync";
    public static final String K_DETECCION_AUTO = "deteccionAuto";
    public static final String K_ENRUTAMIENTO_AUTO = "enrutamientoAuto";
    public static final String K_ESQUINAS = "esquinas";
    public static final String K_FONDO = "fondo";
    public static final String K_FONDO_CUSTOM = "fondoCustom";
    public static final String K_FONDO_PANTALLA = "fondoPantalla";
    public static final String K_HALLAZGOS = "hallazgos";
    public static final String K_HIBRIDO = "hibrido";
    public static final String K_MODELO = "modelo";
    public static final String K_MODELOS_LOCALES = "modelosLocales";
    public static final String K_MOTOR_INICIO_MS = "motorInicioMs";
    public static final String K_PLANES = "planes";
    public static final String K_RELIEVE = "relieve";
    public static final String K_RUTA_ACCESO = "rutaAcceso";
    public static final String K_SERVIDOR_LOCAL_ANDROID_ACTIVO = "servidorLocalAndroidActivo";
    public static final String K_TEMA = "tema";
    public static final String K_TERMINAL_COMANDOS_CUSTOM = "terminal_comandos_custom";
    public static final String K_TERMINAL_COMANDOS_SEL = "terminal_comandos_sel";
    public static final String K_TERMINAL_CWD = "terminal_cwd";
    public static final String K_TERMINAL_DISTRO = "terminal_distro";
    public static final String K_TERMINAL_HISTORIAL = "terminal_historial";
    public static final String K_TERMINAL_NIVEL = "terminal_nivel";
    public static final String K_TERMINAL_PANTALLA_ENCENDIDA = "terminal_pantalla_encendida";
    public static final String K_TERMINAL_PAQUETES_SEL = "terminal_paquetes_sel";
    public static final String K_TERMINAL_SUPERVISAR = "terminal_supervisar";
    public static final String K_TERMUX_API_ACTIVO = "termux_api_activo";
    public static final String K_TERMUX_TASKER_ACTIVO = "termux_tasker_activo";
    public static final String K_TERMUX_ESTRATEGIA_APP = "termux_estrategia_app";
    public static final String K_TERMUX_BOOT_ACTIVO = "termux_boot_activo";
    public static final String K_TERMUX_BOOTSTRAP_VERSION = "termux_bootstrap_version";
    public static final String K_TERMUX_ESTILO_ACENTO = "termux_estilo_acento";
    public static final String K_TERMUX_ESTILO_COLOR = "termux_estilo_color";
    public static final String K_TERMUX_ESTILO_FONDO = "termux_estilo_fondo";
    public static final String K_TERMUX_ESTILO_FUENTE_NOMBRE = "termux_estilo_fuente_nombre";
    public static final String K_TERMUX_ESTILO_FUENTE_PX = "termux_estilo_fuente_px";
    public static final String K_TERMUX_ESTILO_TECLAS_EXTRA = "termux_estilo_teclas_extra";
    public static final String K_TERMUX_ESTILO_TEXTO = "termux_estilo_texto";
    public static final String K_TERMUX_ESTRATEGIA = "termux_estrategia";
    public static final String K_TERMUX_ESTRATEGIA_VERSION = "termux_estrategia_version";
    public static final String K_TERMUX_REPO_ROOT = "termux_repo_root";
    public static final String K_TERMUX_REPO_X11 = "termux_repo_x11";
    public static final String K_TERMUX_SONDA_LOG = "termux_sonda_log";
    public static final String K_TERMUX_USAR_INTERNO = "termux_usar_interno";
    public static final String K_TEXTO = "texto";
    public static final String K_PKGS_TOR = "pkgsTor";
    public static final String K_PKGS_TAILSCALE = "pkgsTailscale";
    public static final String K_PKGS_VPN = "pkgsVpn";
    public static final String K_DISENO_OVERRIDES = "diseno_overrides";
    public static final String K_IA_MAPEO = "ia_mapeo";
    /** Prefijo de la clave por distro: K_DISTRO_PREFIJO + id. */
    public static final String K_DISTRO_PREFIJO = "distro_";

    private static volatile SharedPreferences sp;

    private Prefs() {
    }

    /** Debe llamarse una vez al arrancar (Application o Activity principal). Idempotente. */
    public static void init(Context context) {
        if (context == null) return;
        if (sp == null) {
            synchronized (Prefs.class) {
                if (sp == null) {
                    sp = context.getApplicationContext()
                            .getSharedPreferences(NOMBRE, Context.MODE_PRIVATE);
                }
            }
        }
    }

    private static SharedPreferences prefs() {
        SharedPreferences p = sp;
        if (p == null) {
            throw new IllegalStateException("Prefs.init(Context) no ha sido llamado");
        }
        return p;
    }

    public static String get(String k, String def) {
        if (k == null) return def;
        try {
            String v = prefs().getString(k, def);
            return v == null ? def : v;
        } catch (ClassCastException e) {
            return def;
        }
    }

    public static void put(String k, String v) {
        if (k == null) return;
        SharedPreferences.Editor e = prefs().edit();
        if (v == null) {
            e.remove(k);
        } else {
            e.putString(k, v);
        }
        e.apply();
    }

    public static int getInt(String k, int def) {
        if (k == null) return def;
        try {
            return prefs().getInt(k, def);
        } catch (ClassCastException e) {
            return def;
        }
    }

    public static void putInt(String k, int v) {
        if (k == null) return;
        prefs().edit().putInt(k, v).apply();
    }

    public static boolean getBool(String k, boolean def) {
        if (k == null) return def;
        try {
            return prefs().getBoolean(k, def);
        } catch (ClassCastException e) {
            return def;
        }
    }

    public static void putBool(String k, boolean v) {
        if (k == null) return;
        prefs().edit().putBoolean(k, v).apply();
    }

    /**
     * Lee un JSONArray guardado como texto. Devuelve un array vacío si la
     * clave no existe o el contenido no es un array JSON válido (nunca null).
     */
    public static JSONArray getArr(String k) {
        if (k == null) return new JSONArray();
        String s = get(k, null);
        if (s == null || s.isEmpty()) return new JSONArray();
        try {
            return new JSONArray(s);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static void putArr(String k, JSONArray a) {
        if (k == null) return;
        if (a == null) {
            prefs().edit().remove(k).apply();
        } else {
            prefs().edit().putString(k, a.toString()).apply();
        }
    }

    /** Extra (fuera de contrato): borrar una clave. */
    public static void remove(String k) {
        if (k == null) return;
        prefs().edit().remove(k).apply();
    }
}
