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
