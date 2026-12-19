/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.graphics.Color;

import org.json.JSONObject;

import java.util.Iterator;

/**
 * Registro editable del diseño de TODA la app (v1.4.3/v1.4.4).
 *
 * Cada token visual que usan Tema/Omega/Ui está catalogado aquí con su
 * nombre, tipo y valor vigente, y puede sobrescribirse sin límites desde
 * el Editor de diseño: globalmente o por apartado. Las sobrescrituras se
 * guardan como JSON en preferencias (clave diseno_overrides) con la forma
 * {"global":{token:valor},"apartados":{seccion:{token:valor}}} y se
 * aplican en vivo al reconstruir las vistas (Tema.cargar + irA).
 * Exportar/importar ese JSON mueve el diseño completo entre instalaciones.
 */
public final class Diseno {

    private Diseno() {
    }

    /** Métricas de componentes que consulta Ui (editables). */
    public static float padTarjetaDp = 11f;
    public static float margenTarjetaDp = 10f;
    public static float altoBotonDp = 44f;
    public static float padBotonHDp = 14f;
    public static float padBotonVDp = 8f;
    public static float tamanoBotonSp = 14f;
    public static float grosorBordeDp = 1f;
    /** Multiplicador de intensidad de luces PBR de Filament. */
    public static float luz3d = 1f;
    /** Exposición de cámara Filament (apertura). */
    public static float exposicion3d = 16f;
    /** Distancia de cámara Filament (profundidad). */
    public static float profundidad3d = 3.6f;

    /** Token catalogado: nombre, tipo (color/numero/entero) y descripción. */
    public static final String[][] TOKENS = {
            {"fondo", "color", "Fondo de pantalla"},
            {"superficie", "color", "Superficie de tarjeta"},
            {"superficie2", "color", "Superficie secundaria"},
            {"texto", "color", "Texto principal"},
            {"tenue", "color", "Texto secundario"},
            {"acento", "color", "Acento principal"},
            {"sobreAcento", "color", "Texto sobre acento"},
            {"borde", "color", "Bordes y contornos"},
            {"exito", "color", "Estado correcto"},
            {"aviso", "color", "Estado de aviso"},
            {"peligro", "color", "Estado de peligro/PRÓXIMAMENTE"},
            {"cian", "color", "Cian Omega (iconos, brillos)"},
            {"violeta", "color", "Violeta Omega"},
            {"magenta", "color", "Magenta Omega"},
            {"radioDp", "numero", "Radio de esquinas (dp)"},
            {"escalaTexto", "numero", "Escala de tipografía (×)"},
            {"densidad", "numero", "Densidad de interfaz (×)"},
            {"relieve", "entero", "Nivel de relieve/sombra 0-3"},
            {"barra", "entero", "Estilo barra inferior 0-2"},
            {"modoFondoPantalla", "entero", "Fondo 0 sólido, 1 degradado, 2 resplandor"},
            {"padTarjetaDp", "numero", "Relleno interior de tarjeta (dp)"},
            {"margenTarjetaDp", "numero", "Margen lateral de tarjeta (dp)"},
            {"altoBotonDp", "numero", "Alto mínimo de botón (dp)"},
            {"padBotonHDp", "numero", "Relleno horizontal de botón (dp)"},
            {"padBotonVDp", "numero", "Relleno vertical de botón (dp)"},
            {"tamanoBotonSp", "numero", "Tamaño de texto de botón (sp)"},
            {"grosorBordeDp", "numero", "Grosor de borde (dp)"},
            {"luz3d", "numero", "Intensidad luces PBR Filament (×)"},
            {"exposicion3d", "numero", "Exposición cámara Filament"},
            {"profundidad3d", "numero", "Distancia cámara Filament"},
    };

    /** Valor vigente de un token como texto editable (#RRGGBB o número). */
    public static String valorActual(String token) {
        switch (token) {
            case "fondo": return hex(Tema.fondo);
            case "superficie": return hex(Tema.superficie);
            case "superficie2": return hex(Tema.superficie2);
            case "texto": return hex(Tema.texto);
            case "tenue": return hex(Tema.tenue);
            case "acento": return hex(Tema.acento);
            case "sobreAcento": return hex(Tema.sobreAcento);
            case "borde": return hex(Tema.borde);
            case "exito": return hex(Tema.exito);
            case "aviso": return hex(Tema.aviso);
            case "peligro": return hex(Tema.peligro);
            case "cian": return hex(Omega.CIAN);
            case "violeta": return hex(Omega.VIOLETA);
            case "magenta": return hex(Omega.MAGENTA);
            case "radioDp": return num(Tema.radio);
            case "escalaTexto": return num(Tema.escalaTexto);
            case "densidad": return num(Tema.densidad);
            case "relieve": return String.valueOf(Tema.relieve);
            case "barra": return String.valueOf(Tema.barra);
            case "modoFondoPantalla": return String.valueOf(Tema.modoFondoPantalla);
            case "padTarjetaDp": return num(padTarjetaDp);
            case "margenTarjetaDp": return num(margenTarjetaDp);
            case "altoBotonDp": return num(altoBotonDp);
            case "padBotonHDp": return num(padBotonHDp);
            case "padBotonVDp": return num(padBotonVDp);
            case "tamanoBotonSp": return num(tamanoBotonSp);
            case "grosorBordeDp": return num(grosorBordeDp);
            case "luz3d": return num(luz3d);
            case "exposicion3d": return num(exposicion3d);
            case "profundidad3d": return num(profundidad3d);
            default: return "";
        }
    }

    /** Aplica un token con su valor textual. Devuelve false si no es válido. */
    public static boolean aplicarToken(String token, String valor) {
        try {
            switch (token) {
                case "fondo": Tema.fondo = color(valor); return true;
                case "superficie": Tema.superficie = color(valor); return true;
                case "superficie2": Tema.superficie2 = color(valor); return true;
                case "texto": Tema.texto = color(valor); return true;
                case "tenue": Tema.tenue = color(valor); return true;
                case "acento": Tema.acento = color(valor); return true;
                case "sobreAcento": Tema.sobreAcento = color(valor); return true;
                case "borde": Tema.borde = color(valor); return true;
                case "exito": Tema.exito = color(valor); return true;
                case "aviso": Tema.aviso = color(valor); return true;
                case "peligro": Tema.peligro = color(valor); return true;
                case "cian": Omega.CIAN = color(valor); return true;
                case "violeta": Omega.VIOLETA = color(valor); return true;
                case "magenta": Omega.MAGENTA = color(valor); return true;
                case "radioDp": Tema.radio = Float.parseFloat(valor); return true;
                case "escalaTexto": Tema.escalaTexto = Float.parseFloat(valor); return true;
                case "densidad": Tema.densidad = Float.parseFloat(valor); return true;
                case "relieve": Tema.relieve = Integer.parseInt(valor.trim()); return true;
                case "barra": Tema.barra = Integer.parseInt(valor.trim()); return true;
                case "modoFondoPantalla":
                    Tema.modoFondoPantalla = Integer.parseInt(valor.trim()); return true;
                case "padTarjetaDp": padTarjetaDp = Float.parseFloat(valor); return true;
                case "margenTarjetaDp": margenTarjetaDp = Float.parseFloat(valor); return true;
                case "altoBotonDp": altoBotonDp = Float.parseFloat(valor); return true;
                case "padBotonHDp": padBotonHDp = Float.parseFloat(valor); return true;
                case "padBotonVDp": padBotonVDp = Float.parseFloat(valor); return true;
                case "tamanoBotonSp": tamanoBotonSp = Float.parseFloat(valor); return true;
                case "grosorBordeDp": grosorBordeDp = Float.parseFloat(valor); return true;
                case "luz3d": luz3d = Float.parseFloat(valor); return true;
                case "exposicion3d": exposicion3d = Float.parseFloat(valor); return true;
                case "profundidad3d": profundidad3d = Float.parseFloat(valor); return true;
                default: return false;
            }
        } catch (Exception e) {
            return false;
        }
    }

    public static String hex(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
    }

    private static String num(float v) {
        return v == Math.round(v) ? String.valueOf(Math.round(v)) : String.valueOf(v);
    }

    private static int color(String valor) {
        String v = valor.trim();
        if (!v.startsWith("#")) v = "#" + v;
        int c = Color.parseColor(v);
        return Color.argb(255, Color.red(c), Color.green(c), Color.blue(c));
    }

    // ---------- Sobrescrituras guardadas (JSON editable) ----------

    public static JSONObject overrides() {
        try {
            String s = Prefs.get(Prefs.K_DISENO_OVERRIDES, "");
            if (s != null && !s.trim().isEmpty()) return new JSONObject(s);
        } catch (Exception ignored) {
        }
        return new JSONObject();
    }

    public static void guardarOverrides(JSONObject o) {
        Prefs.put(Prefs.K_DISENO_OVERRIDES, o == null ? "" : o.toString());
    }

    /** Guarda (o borra si valor vacío) un token global o de un apartado. */
    public static void guardarToken(String apartado, String token, String valor) {
        try {
            JSONObject raiz = overrides();
            JSONObject destino;
            if (apartado == null || apartado.isEmpty() || "global".equals(apartado)) {
                destino = raiz.optJSONObject("global");
                if (destino == null) { destino = new JSONObject(); raiz.put("global", destino); }
            } else {
                JSONObject apartados = raiz.optJSONObject("apartados");
                if (apartados == null) { apartados = new JSONObject(); raiz.put("apartados", apartados); }
                destino = apartados.optJSONObject(apartado);
                if (destino == null) { destino = new JSONObject(); apartados.put(apartado, destino); }
            }
            if (valor == null || valor.trim().isEmpty()) destino.remove(token);
            else destino.put(token, valor.trim());
            guardarOverrides(raiz);
        } catch (Exception ignored) {
        }
    }

    /** Aplica las sobrescrituras globales (lo llama Tema.cargar al final). */
    public static void aplicarGlobal() {
        aplicarBloque(overrides().optJSONObject("global"));
    }

    /** Aplica las sobrescrituras de un apartado sobre las globales. */
    public static void aplicarApartado(String seccion) {
        if (seccion == null) return;
        JSONObject apartados = overrides().optJSONObject("apartados");
        if (apartados != null) aplicarBloque(apartados.optJSONObject(seccion));
    }

    private static void aplicarBloque(JSONObject bloque) {
        if (bloque == null) return;
        Iterator<String> it = bloque.keys();
        while (it.hasNext()) {
            String token = it.next();
            aplicarToken(token, bloque.optString(token, ""));
        }
    }

    /**
     * Preset futurista medido de las imágenes ejemplo f895960c (Inicio) y
     * 2ff1c513 (Auditoría), 1008×2240: fondo dominante #000020/#001020,
     * tarjeta #020E23/#00050F, centro #1E2A7C/#091B33, acentos saturados
     * en clústeres #303090/#4830A8 (violeta) y cian #186090-#3090A8.
     * Relieve alto, esquinas 18dp, borde 1.5dp y luces PBR Filament.
     */
    public static void aplicarPresetFuturista() {
        guardarToken("global", "fondo", "#000818");
        guardarToken("global", "superficie", "#020E23");
        guardarToken("global", "superficie2", "#0A1830");
        guardarToken("global", "acento", "#18D8F0");
        guardarToken("global", "cian", "#18D8F0");
        guardarToken("global", "violeta", "#6A3DF0");
        guardarToken("global", "magenta", "#D946EF");
        guardarToken("global", "borde", "#1E4A6A");
        guardarToken("global", "relieve", "3");
        guardarToken("global", "radioDp", "18");
        guardarToken("global", "grosorBordeDp", "1.5");
        guardarToken("global", "padTarjetaDp", "13");
        guardarToken("global", "altoBotonDp", "48");
        guardarToken("global", "modoFondoPantalla", "2");
        guardarToken("global", "luz3d", "1.4");
        guardarToken("global", "exposicion3d", "14");
    }

    /** JSON completo del diseño vigente: tokens, valores y sobrescrituras. */
    public static JSONObject exportar() throws Exception {
        JSONObject raiz = new JSONObject();
        raiz.put("formato", "freellmapi-diseno-v1");
        JSONObject tokens = new JSONObject();
        for (String[] t : TOKENS) {
            JSONObject o = new JSONObject();
            o.put("tipo", t[1]);
            o.put("descripcion", t[2]);
            o.put("valor", valorActual(t[0]));
            tokens.put(t[0], o);
        }
        raiz.put("tokens", tokens);
        raiz.put("overrides", overrides());
        return raiz;
    }

    /**
     * Importa un JSON de diseño: acepta el formato exportado (con overrides
     * y/o tokens) o directamente {"global":{...},"apartados":{...}}.
     * Devuelve cuántos tokens quedaron sobrescritos.
     */
    public static int importar(String json) throws Exception {
        JSONObject raiz = new JSONObject(json);
        JSONObject nuevos = new JSONObject();
        if (raiz.has("overrides")) {
            nuevos = raiz.optJSONObject("overrides");
            if (nuevos == null) nuevos = new JSONObject();
        } else if (raiz.has("global") || raiz.has("apartados")) {
            nuevos = raiz;
        }
        // Tokens sueltos del export se convierten en sobrescritura global.
        JSONObject tokens = raiz.optJSONObject("tokens");
        if (tokens != null) {
            JSONObject global = nuevos.optJSONObject("global");
            if (global == null) { global = new JSONObject(); nuevos.put("global", global); }
            Iterator<String> it = tokens.keys();
            while (it.hasNext()) {
                String token = it.next();
                Object v = tokens.opt(token);
                String valor = v instanceof JSONObject
                        ? ((JSONObject) v).optString("valor", "") : String.valueOf(v);
                if (!valor.isEmpty() && !global.has(token)) global.put(token, valor);
            }
        }
        guardarOverrides(nuevos);
        int n = 0;
        JSONObject global = nuevos.optJSONObject("global");
        if (global != null) n += global.length();
        JSONObject apartados = nuevos.optJSONObject("apartados");
        if (apartados != null) {
            Iterator<String> it = apartados.keys();
            while (it.hasNext()) {
                JSONObject b = apartados.optJSONObject(it.next());
                if (b != null) n += b.length();
            }
        }
        return n;
    }
}
