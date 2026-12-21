/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;

/**
 * OMEGA 300: temas + reconstrucción futurista de las 38 referencias (cristal oscuro cian/violeta).
 *
 * Capas, de base a personalización:
 *   1. Tema elegido (TEMAS): define fondo y acento base.
 *   2. Acento / fondo elegidos de las listas (ACENTOS / FONDOS):
 *      preferencia "acento" / "fondo" = índice, o -1 para usar el del tema.
 *   3. Color personalizado: "acentoCustom" / "fondoCustom" != 0 manda
 *      sobre el índice; 0 significa "sin personalizar".
 *
 * Otras preferencias que lee {@link #cargar(Context)}:
 *   relieve 0-3, esquinas 0-3, texto 0-3, densidad 0-2,
 *   barra 0-2, fondoPantalla 0-2.
 *
 * Todos los colores derivados (superficies, texto, tenue, borde) se calculan
 * desde el fondo final garantizando contraste legible: fondo claro => texto
 * oscuro, fondo oscuro => texto claro. {@link #sobreAcento} es el color de
 * texto legible sobre el acento (blanco o negro, el de mayor contraste).
 */
public final class Tema {

    // ---- Colores vigentes (tras cargar) ----
    public static int fondo = 0xFF00031A;
    public static int superficie = 0xFF021B3B;
    public static int superficie2 = 0xFF000B24;
    public static int texto = 0xFFDFE7F2;
    public static int tenue = 0xFF7A87AA;
    public static int acento = 0xFF3CC4EB;
    public static int sobreAcento = 0xFF000000;
    public static int borde = 0xFF3C5A95;
    public static int exito = 0xFF2EE982;
    public static int aviso = 0xFFFBBF24;
    public static int peligro = 0xFFE4575C;

    // ---- Métricas vigentes ----
    /** Radio de esquina en dp (los Drawable lo convierten a px). */
    public static float radio = 12f;
    /** Multiplicador de tamaño de texto (texto 0-3). */
    public static float escalaTexto = 1.0f;
    /** Multiplicador de densidad de la interfaz (densidad 0-2). */
    public static float densidad = 1.0f;
    /** Nivel de relieve/sombra 0-3. */
    public static int relieve = 1;
    /** Estilo de barra inferior 0-2: sólida, cristal, mínima. */
    public static int barra = 0;
    /** Estilo de fondo de pantalla 0-2: sólido, degradado, resplandor. */
    public static int modoFondoPantalla = 0;
    /** Índice del tema vigente en TEMAS. */
    public static int indiceTema = 0;
    public static String nombreTema = "Neón";

    // ---- Catálogos ----
    public static final String[] TEMAS = {
            "Neón", "Esmeralda", "Plasma rojo", "Aurora", "Mármol oro", "Hielo ártico", "Futurista",
            "Oscuro", "Claro", "Cristal", "Metal", "OLED", "Degradado",
            "Oscuro", "Claro", "Cristal", "Metal", "OLED", "Degradado"
    };

    /** Fondo y acento base de cada tema, en el mismo orden que TEMAS. */
    private static final int[][] PALETAS = {
            {0xFF05070D, 0xFF00E5FF}, // Neón
            {0xFF04120C, 0xFF10D98A}, // Esmeralda
            {0xFF140505, 0xFFFF3B30}, // Plasma rojo
            {0xFF0B0718, 0xFF8B5CF6}, // Aurora
            {0xFF12100A, 0xFFD4AF37}, // Mármol oro
            {0xFFEAF4FA, 0xFF0284C7}, // Hielo ártico (claro)
            {0xFF00031A, 0xFF3CC4EB}, // Clonación 108: cristal oscuro cian/violeta/magenta
            {0xFF0A0A0F, 0xFF8A93A6}, // Oscuro
            {0xFFF4F7FB, 0xFF2563EB}, // Claro
            {0xFF06121F, 0xFF7DD3FC}, // Cristal
            {0xFF14181D, 0xFFC0C8D4}, // Metal
            {0xFF000000, 0xFF00E5FF}, // OLED negro puro
            {0xFF120826, 0xFFD84E96}, // Degradado violeta/magenta
            {0xFF0A0A0F, 0xFF8A93A6}, // Oscuro
            {0xFFF4F7FB, 0xFF2563EB}, // Claro
            {0xFF06121F, 0xFF7DD3FC}, // Cristal
            {0xFF14181D, 0xFFC0C8D4}, // Metal
            {0xFF000000, 0xFF00E5FF}, // OLED negro puro
            {0xFF120826, 0xFFD84E96}, // Degradado violeta/magenta
    };

    public static final int[] ACENTOS = {
            0xFF000000, // Negro
            0xFF00E5FF, // Cian neón
            0xFF10D98A, // Verde esmeralda
            0xFFFF3B30, // Rojo plasma
            0xFF8B5CF6, // Violeta aurora
            0xFFD4AF37, // Oro
            0xFF38BDF8, // Azul hielo
            0xFF2563EB, // Azul
            0xFFEC4899, // Rosa
            0xFFF97316, // Naranja
            0xFF84CC16, // Lima
            0xFFFFFFFF, // Blanco
    };

    public static final String[] ACENTO_NOMBRES = {
            "Negro", "Cian neón", "Verde esmeralda", "Rojo plasma",
            "Violeta aurora", "Oro", "Azul hielo", "Azul",
            "Rosa", "Naranja", "Lima", "Blanco"
    };

    public static final int[] FONDOS = {
            0xFF000000, // Negro
            0xFF1C1C1E, // Gris oscuro
            0xFF3A3A3C, // Gris
            0xFFFFFFFF, // Blanco
            0xFF1A0505, // Rojo casi negro
            0xFF991B1B, // Rojo
            0xFF050A1A, // Azul casi negro
            0xFF1E3A8A, // Azul
    };

    public static final String[] FONDO_NOMBRES = {
            "Negro", "Gris oscuro", "Gris", "Blanco",
            "Rojo casi negro", "Rojo", "Azul casi negro", "Azul"
    };

    private static final float[] RADIOS = {6f, 12f, 18f, 28f};
    private static final float[] ESCALAS_TEXTO = {0.9f, 1.0f, 1.15f, 1.3f};
    private static final float[] DENSIDADES = {0.85f, 1.0f, 1.15f};

    /** Píxeles por dp de la pantalla, fijado en cargar(). */
    private static float pxPorDp = 1f;

    private Tema() {
    }

    /**
     * Lee las preferencias y recalcula todos los colores y métricas.
     * Llamar al arrancar y tras cada cambio de personalización, antes de
     * (re)construir las vistas.
     */
    public static void cargar(Context context) {
        if (context != null) {
            Prefs.init(context);
            pxPorDp = context.getResources().getDisplayMetrics().density;
            if (pxPorDp <= 0f) pxPorDp = 1f;
        }

        indiceTema = clamp(Prefs.getInt(Prefs.K_TEMA, 0), 0, TEMAS.length - 1);
        nombreTema = TEMAS[indiceTema];
        int fondoTema = PALETAS[indiceTema][0];
        int acentoTema = PALETAS[indiceTema][1];

        // Acento: personalizado > índice elegido > el del tema.
        int acentoCustom = Prefs.getInt(Prefs.K_ACENTO_CUSTOM, 0);
        int idxAcento = Prefs.getInt(Prefs.K_ACENTO, -1);
        if (acentoCustom != 0) {
            acento = opaco(acentoCustom);
        } else if (idxAcento >= 0 && idxAcento < ACENTOS.length) {
            acento = ACENTOS[idxAcento];
        } else {
            acento = acentoTema;
        }

        // Fondo: personalizado > índice elegido > el del tema.
        int fondoCustom = Prefs.getInt(Prefs.K_FONDO_CUSTOM, 0);
        int idxFondo = Prefs.getInt(Prefs.K_FONDO, -1);
        if (fondoCustom != 0) {
            fondo = opaco(fondoCustom);
        } else if (idxFondo >= 0 && idxFondo < FONDOS.length) {
            fondo = FONDOS[idxFondo];
        } else {
            fondo = fondoTema;
        }

        relieve = clamp(Prefs.getInt(Prefs.K_RELIEVE, 1), 0, 3);
        radio = RADIOS[clamp(Prefs.getInt(Prefs.K_ESQUINAS, 1), 0, 3)];
        escalaTexto = ESCALAS_TEXTO[clamp(Prefs.getInt(Prefs.K_TEXTO, 1), 0, 3)];
        densidad = DENSIDADES[clamp(Prefs.getInt(Prefs.K_DENSIDAD, 1), 0, 2)];
        barra = clamp(Prefs.getInt(Prefs.K_BARRA, 0), 0, 2);
        modoFondoPantalla = clamp(Prefs.getInt(Prefs.K_FONDO_PANTALLA, 0), 0, 2);

        derivarColores();
        // Diseño editable: sobrescrituras globales del Editor de diseño.
        Diseno.aplicarGlobal();
    }

    /** Calcula superficies, texto, tenue, borde y semánticos desde fondo+acento. */
    private static void derivarColores() {
        boolean claro = luminancia(fondo) > 0.45f;

        texto = claro ? 0xFF14181F : 0xFFDFE7F2;
        // Si el fondo es de un tono medio, elige el extremo con más contraste.
        if (contraste(texto, fondo) < 4.5f) {
            texto = contraste(0xFF000000, fondo) >= contraste(0xFFFFFFFF, fondo)
                    ? 0xFF000000 : 0xFFFFFFFF;
        }
        tenue = mezclar(texto, fondo, 0.38f);
        if (contraste(tenue, fondo) < 3.0f) {
            tenue = mezclar(texto, fondo, 0.22f);
        }

        int hacia = claro ? 0xFF000000 : 0xFFFFFFFF;
        superficie = mezclar(mezclar(fondo, hacia, claro ? 0.04f : 0.07f), acento, 0.05f);
        superficie2 = mezclar(mezclar(fondo, hacia, claro ? 0.09f : 0.14f), acento, 0.07f);
        borde = mezclar(mezclar(fondo, texto, claro ? 0.18f : 0.22f), acento, 0.10f);

        sobreAcento = legibleSobre(acento);

        if (claro) {
            exito = 0xFF047857;
            aviso = 0xFFB45309;
            peligro = 0xFFB91C1C;
        } else {
            exito = 0xFF2EE982;
            aviso = 0xFFFBBF24;
            peligro = 0xFFE4575C;
        }
    }

    // ---- Fondos y componentes ----

    /** Fondo de tarjeta cristal clonación 1:1 (AGSL API 33+). */
    public static Drawable tarjeta() {
        return tarjeta(Clon.CIAN);
    }

    public static Drawable tarjeta(int acento) {
        // Contexto no disponible aquí: radio/borde en px aproximados por
        // densidad guardada; Clon.cristal usa dp vía Ui cuando hay Context.
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            try {
                return new Clon.CristalPublico(acento, 20f * pxPorDp, 1.4f * pxPorDp);
            } catch (Throwable ignorado) { }
        }
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xF2021B3B, 0xF2010E2E, 0xF2000B24});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(20f * pxPorDp);
        g.setStroke(Math.max(1, Math.round(1.4f * pxPorDp)),
                Color.argb(215, Color.red(acento), Color.green(acento), Color.blue(acento)));
        return g;
    }

    /**
     * Fondo de botón. Primario: relleno de acento (texto en sobreAcento).
     * Secundario: superficie con borde (texto en texto). Incluye estados
     * presionado y deshabilitado.
     */
    public static Drawable boton(boolean primario) {
        int relleno = primario ? acento : superficie2;
        int trazo = primario ? mezclar(acento, sobreAcento, 0.25f)
                : Color.argb(210, 112, 64, 218);
        int presionado = primario
                ? mezclar(acento, sobreAcento, 0.18f)
                : mezclar(superficie2, texto, 0.12f);

        StateListDrawable estados = new StateListDrawable();
        estados.addState(new int[]{-android.R.attr.state_enabled},
                rect(conAlpha(relleno, 90), conAlpha(trazo, 90), radio));
        estados.addState(new int[]{android.R.attr.state_pressed},
                rect(presionado, trazo, radio));
        if (primario) {
            GradientDrawable grad = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xFF3CC4EB, 0xFF355DBC, 0xFF7040DA});
            grad.setShape(GradientDrawable.RECTANGLE);
            grad.setCornerRadius(Math.max(radio, 18f) * pxPorDp);
            grad.setStroke(Math.max(1, Math.round(Diseno.grosorBordeDp * pxPorDp)), Color.argb(235, 60, 196, 235));
            estados.addState(new int[]{}, grad);
        } else {
            GradientDrawable oscuro = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{0xF2021B3B, 0xF2000B24});
            oscuro.setShape(GradientDrawable.RECTANGLE);
            oscuro.setCornerRadius(Math.max(radio, 18f) * pxPorDp);
            oscuro.setStroke(Math.max(1, Math.round(Diseno.grosorBordeDp * pxPorDp)), trazo);
            estados.addState(new int[]{}, oscuro);
        }
        return estados;
    }

    /** Fondo de chip/etiqueta seleccionable. Activo: acento (texto sobreAcento). */
    public static Drawable chip(boolean activo) {
        float pill = Math.max(radio, 999f);
        if (activo) {
            return rect(acento, mezclar(acento, sobreAcento, 0.25f), pill);
        }
        return rect(superficie2, borde, pill);
    }

    /** Fondo de campo de texto (EditText), con borde de acento al enfocar. */
    public static Drawable campo() {
        int relleno = mezclar(fondo, superficie2, 0.65f);
        StateListDrawable estados = new StateListDrawable();
        estados.addState(new int[]{android.R.attr.state_focused},
                rect(relleno, acento, radio, 2f));
        estados.addState(new int[]{-android.R.attr.state_enabled},
                rect(conAlpha(relleno, 120), conAlpha(borde, 120), radio));
        estados.addState(new int[]{}, rect(relleno, borde, radio));
        return estados;
    }

    /** Barra inferior flotante futurista: cristal oscuro, borde cian, esquinas redondas. */
    public static Drawable barraInferior() {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xF2021B3B, 0xF2010E2E, 0xF2000B24});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(26f * pxPorDp);
        g.setStroke(Math.max(1, Math.round(1.2f * Diseno.grosorBordeDp * pxPorDp)), Color.argb(220, 60, 196, 235));
        return g;
    }

    // ---- Utilidades de color (públicas para otros módulos) ----

    /** Mezcla dos colores: t=0 devuelve a, t=1 devuelve b. */
    public static int mezclar(int a, int b, float t) {
        float f = Math.max(0f, Math.min(1f, t));
        int alfa = Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * f);
        int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * f);
        int g = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * f);
        int bl = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f);
        return Color.argb(alfa, r, g, bl);
    }

    /** Luminancia relativa WCAG (0 negro, 1 blanco). */
    public static float luminancia(int color) {
        return (float) (0.2126 * canal(Color.red(color))
                + 0.7152 * canal(Color.green(color))
                + 0.0722 * canal(Color.blue(color)));
    }

    /** Razón de contraste WCAG entre dos colores (1 a 21). */
    public static float contraste(int a, int b) {
        float la = luminancia(a);
        float lb = luminancia(b);
        float mayor = Math.max(la, lb);
        float menor = Math.min(la, lb);
        return (mayor + 0.05f) / (menor + 0.05f);
    }

    /** Negro o blanco, el que mejor se lea sobre el color dado. */
    public static int legibleSobre(int color) {
        return contraste(0xFF000000, color) >= contraste(0xFFFFFFFF, color)
                ? 0xFF000000 : 0xFFFFFFFF;
    }

    // ---- Internos ----

    private static GradientDrawable rect(int relleno, int trazo, float radioDp) {
        return rect(relleno, trazo, radioDp, 1f);
    }

    private static GradientDrawable rect(int relleno, int trazo, float radioDp, float trazoDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(relleno);
        g.setCornerRadius(radioDp * pxPorDp);
        if (Color.alpha(trazo) > 0) {
            int ancho = Math.max(1, Math.round(trazoDp * Diseno.grosorBordeDp * pxPorDp));
            g.setStroke(ancho, trazo);
        }
        return g;
    }

    private static int opaco(int color) {
        return Color.argb(0xFF, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static int conAlpha(int color, int alfa) {
        return Color.argb(alfa, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static double canal(int valor) {
        double c = valor / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
