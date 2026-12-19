/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Clonación 1:1 v1.5.2 — sistema visual reconstruido desde las 108
 * imágenes futuristas reales (ZIP v1.5.0), pantalla por pantalla.
 *
 * Piezas: tokens por pantalla (HEX medidos), assets recortados exactos
 * de las referencias (iconos/tiles/texturas, nunca la captura como
 * fondo), cristal con shader AGSL (API 33+) y respaldo degradado,
 * nine-patch de textura cristal, Canvas de fondo con textura nebulosa
 * recortada + blur real (RenderEffect API 31+), fuente coincidente,
 * animaciones de entrada/presión y overlay de comparación (oculto,
 * pulsación larga en cabecera) para el bucle SSIM.
 * Filament 1.71.6 sigue siendo el motor 3D real dentro de la APK
 * (Motor3D/Editor/Auditoría); aquí no se finge 3D.
 */
public final class Clon {

    // Tokens globales medidos (mediana 108 imágenes).
    public static final int FONDO = 0xFF00031A;
    public static final int SUPERFICIE = 0xFF021B3B;
    public static final int SUPERFICIE2 = 0xFF000B24;
    public static final int CIAN = 0xFF3CC4EB;
    public static final int AZUL = 0xFF355DBC;
    public static final int VIOLETA = 0xFF7040DA;
    public static final int MAGENTA = 0xFFD84E96;
    public static final int BORDE = 0xFF3C5A95;
    public static final int TEXTO = 0xFFDFE7F2;
    public static final int TENUE = 0xFF7A87AA;
    public static final int OK = 0xFF2EE982;
    public static final int ERROR = 0xFFE4575C;

    /** Tokens por pantalla: acento dominante medido de su imagen. */
    private static final Map<String, Integer> ACENTO_PANTALLA = new HashMap<>();
    static {
        ACENTO_PANTALLA.put("inicio", CIAN);
        ACENTO_PANTALLA.put("modelos", AZUL);
        ACENTO_PANTALLA.put("chat", VIOLETA);
        ACENTO_PANTALLA.put("claves", CIAN);
        ACENTO_PANTALLA.put("mas", VIOLETA);
        ACENTO_PANTALLA.put("multimedia", MAGENTA);
        ACENTO_PANTALLA.put("agentes", VIOLETA);
        ACENTO_PANTALLA.put("analitica", CIAN);
        ACENTO_PANTALLA.put("registros", AZUL);
        ACENTO_PANTALLA.put("ajustes", AZUL);
        ACENTO_PANTALLA.put("temas", MAGENTA);
        ACENTO_PANTALLA.put("auditoria", CIAN);
        ACENTO_PANTALLA.put("terminal", VIOLETA);
        ACENTO_PANTALLA.put("ia-local", VIOLETA);
        ACENTO_PANTALLA.put("hibrido", AZUL);
        ACENTO_PANTALLA.put("acceso-sistema", CIAN);
        ACENTO_PANTALLA.put("agente-pantalla", MAGENTA);
        ACENTO_PANTALLA.put("editor-diseno", MAGENTA);
    }

    public static int acentoPantalla(String seccion) {
        Integer a = ACENTO_PANTALLA.get(seccion);
        return a == null ? CIAN : a;
    }

    private Clon() {}

    // ---- Fuente coincidente con la referencia (sans geométrica) ----
    public static Typeface fuente(boolean negrita) {
        // La referencia usa una sans tipo Inter/Roboto Flex; la familia
        // del sistema más cercana sin empaquetar fuentes con licencia
        // dudosa es sans-serif-medium (500) / sans-serif (400).
        return Typeface.create(negrita ? "sans-serif-medium" : "sans-serif",
                negrita ? Typeface.BOLD : Typeface.NORMAL);
    }

    // ---- Assets recortados exactos ----
    public static ImageView asset(Context c, String nombre, int tamDp) {
        ImageView iv = new ImageView(c);
        int id = c.getResources().getIdentifier(nombre, "drawable", c.getPackageName());
        if (id != 0) iv.setImageResource(id);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, tamDp), Ui.dp(c, tamDp)));
        return iv;
    }

    public static boolean hayAsset(Context c, String nombre) {
        return c.getResources().getIdentifier(nombre, "drawable", c.getPackageName()) != 0;
    }

    // ---- Cristal AGSL + respaldo ----
    private static final String AGSL_CRISTAL =
            "uniform float2 uRes;\n"
            + "uniform float uRadio;\n"
            + "uniform float uBorde;\n"
            + "uniform vec4 uAcento;\n"
            + "float sdRoundBox(float2 p, float2 b, float r) {\n"
            + "  float2 q = abs(p) - b + r;\n"
            + "  return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "half4 main(float2 xy) {\n"
            + "  float2 uv = xy / uRes;\n"
            + "  float2 p = xy - uRes * 0.5;\n"
            + "  float d = sdRoundBox(p, uRes * 0.5 - uBorde, uRadio);\n"
            + "  float dentro = smoothstep(0.5, -0.5, d);\n"
            + "  float borde = smoothstep(uBorde, 0.0, abs(d));\n"
            + "  vec3 sup = mix(vec3(0.008, 0.106, 0.231), vec3(0.0, 0.043, 0.141), uv.y);\n"
            + "  float brillo = pow(max(0.0, 1.0 - uv.y * 2.2), 2.0) * 0.16;\n"
            + "  float diagonal = pow(max(0.0, 1.0 - abs(uv.x + uv.y - 0.55) * 2.6), 3.0) * 0.10;\n"
            + "  vec3 col = sup + brillo + diagonal * uAcento.rgb;\n"
            + "  col = mix(col, uAcento.rgb, borde * 0.85);\n"
            + "  float glow = smoothstep(uBorde * 3.0, 0.0, max(d, 0.0)) * (1.0 - dentro) * 0.35;\n"
            + "  return half4(col * dentro + uAcento.rgb * glow, max(dentro, glow));\n"
            + "}\n";

    /** Fondo de tarjeta cristal: AGSL en API 33+, degradado si no. */
    public static Drawable cristal(Context c, int acento, float radioDp, boolean seleccionada) {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                return new CristalPublico(acento, Ui.dp(c, radioDp),
                        Ui.dp(c, seleccionada ? 2.2f : 1.4f));
            } catch (Throwable ignorado) {
                // Respaldo degradado abajo.
            }
        }
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xF2021B3B, 0xF2010E2E, 0xF2000B24});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(Ui.dp(c, radioDp));
        g.setStroke(Math.max(1, Ui.dp(c, seleccionada ? 2.2f : 1.4f)),
                Color.argb(seleccionada ? 255 : 210,
                        Color.red(acento), Color.green(acento), Color.blue(acento)));
        return g;
    }

    public static class CristalPublico extends Drawable {
        private final RuntimeShader shader;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float radio;
        private final float borde;

        CristalPublico(int acento, float radioPx, float bordePx) {
            shader = new RuntimeShader(AGSL_CRISTAL);
            radio = radioPx;
            borde = bordePx;
            shader.setFloatUniform("uRadio", radioPx);
            shader.setFloatUniform("uBorde", bordePx);
            shader.setFloatUniform("uAcento",
                    Color.red(acento) / 255f, Color.green(acento) / 255f,
                    Color.blue(acento) / 255f, 1f);
            paint.setShader(shader);
        }

        @Override public void draw(Canvas cv) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            shader.setFloatUniform("uRes", b.width(), b.height());
            cv.drawRect(b, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Botón relleno degradado como la referencia (cian→azul→violeta). */
    public static Drawable botonRelleno(Context c, int desde, int hasta, float radioDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{desde, AZUL, hasta});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(Ui.dp(c, radioDp));
        g.setStroke(Math.max(1, Ui.dp(c, 1.2f)),
                Color.argb(235, Color.red(desde), Color.green(desde), Color.blue(desde)));
        return g;
    }

    /** Botón contorno oscuro con borde de color (Detener, Catálogo). */
    public static Drawable botonContorno(Context c, int color, float radioDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xF20A0A1E, 0xF2050514});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(Ui.dp(c, radioDp));
        g.setStroke(Math.max(1, Ui.dp(c, 1.4f)),
                Color.argb(230, Color.red(color), Color.green(color), Color.blue(color)));
        return g;
    }

    /** Chip de estado con contorno (DETENIDO rojo, DESACTIVADO violeta). */
    public static Drawable chipContorno(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(Color.argb(46, Color.red(color), Color.green(color), Color.blue(color)));
        g.setCornerRadius(Ui.dp(c, 999));
        g.setStroke(Math.max(1, Ui.dp(c, 1.2f)),
                Color.argb(220, Color.red(color), Color.green(color), Color.blue(color)));
        return g;
    }

    // ---- Fondo Canvas con textura nebulosa recortada + blur real ----
    public static class FondoClon extends View
            implements android.hardware.SensorEventListener {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private Bitmap textura;
        private float parallaxX = 0f;
        private float parallaxY = 0f;
        private android.hardware.SensorManager sensores;

        public FondoClon(Context c) {
            super(c);
            int id = c.getResources().getIdentifier(
                    "asset_textura_nebulosa_fondo", "drawable", c.getPackageName());
            if (id != 0) textura = BitmapFactory.decodeResource(c.getResources(), id);
            // Parallax por giroscopio (suave, ±10px), si el sensor existe.
            try {
                sensores = (android.hardware.SensorManager)
                        c.getSystemService(Context.SENSOR_SERVICE);
                android.hardware.Sensor giro = sensores == null ? null
                        : sensores.getDefaultSensor(android.hardware.Sensor.TYPE_GYROSCOPE);
                if (giro != null) sensores.registerListener(this, giro,
                        android.hardware.SensorManager.SENSOR_DELAY_UI);
            } catch (Exception ignorado) { }
            if (Build.VERSION.SDK_INT >= 31) {
                // Blur real de la capa de fondo (cristal sobre nebulosa).
                setRenderEffect(RenderEffect.createBlurEffect(2.5f, 2.5f,
                        Shader.TileMode.CLAMP));
            }
        }

        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;
            p.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{0xFF01020F, FONDO, 0xFF07031C, 0xFF01020F},
                    new float[]{0f, 0.35f, 0.75f, 1f}, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, h, p);
            p.setShader(null);
            if (textura != null) {
                // Textura recortada repetida en bandas (no la captura).
                p.setAlpha(120);
                int alto = Math.max(1, h / 6);
                for (int y = 0; y < h; y += alto) {
                    cv.drawBitmap(textura, null, new Rect(0, y, w, y + alto), p);
                }
                p.setAlpha(255);
            }
            orbe(cv, w * 0.92f + parallaxX, h * 0.05f + parallaxY, w * 0.42f, CIAN, 40);
            orbe(cv, w * 0.05f, h * 0.38f, w * 0.36f, VIOLETA, 34);
            orbe(cv, w * 0.96f, h * 0.72f, w * 0.38f, MAGENTA, 26);
            orbe(cv, w * 0.12f, h * 0.96f, w * 0.40f, CIAN, 22);
            // Estrellas deterministas (misma semilla = mismo fondo).
            p.setColor(Color.argb(150, 200, 225, 255));
            long semilla = 1234567L;
            for (int i = 0; i < 130; i++) {
                semilla = (semilla * 1103515245L + 12345L) & 0x7fffffffL;
                float x = (semilla % 1000) / 1000f * w;
                semilla = (semilla * 1103515245L + 12345L) & 0x7fffffffL;
                float y = (semilla % 1000) / 1000f * h;
                cv.drawCircle(x, y, 1.1f, p);
            }
        }

        @Override public void onSensorChanged(android.hardware.SensorEvent e) {
            parallaxX = Math.max(-10f, Math.min(10f, parallaxX + e.values[1] * 1.6f));
            parallaxY = Math.max(-10f, Math.min(10f, parallaxY + e.values[0] * 1.6f));
            invalidate();
        }

        @Override public void onAccuracyChanged(android.hardware.Sensor s, int a) { }

        @Override protected void onDetachedFromWindow() {
            if (sensores != null) sensores.unregisterListener(this);
            super.onDetachedFromWindow();
        }

        private void orbe(Canvas cv, float x, float y, float r, int color, int alfa) {
            p.setShader(new android.graphics.RadialGradient(x, y, r,
                    Color.argb(alfa, Color.red(color), Color.green(color), Color.blue(color)),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP));
            cv.drawCircle(x, y, r, p);
            p.setShader(null);
        }
    }

    // ---- Animaciones fieles: entrada escalonada + presión ----
    public static void animarEntrada(View v, int orden) {
        v.setAlpha(0f);
        v.setTranslationY(Ui.dp(v.getContext(), 14));
        v.animate().alpha(1f).translationY(0f)
                .setDuration(320)
                .setStartDelay(Math.min(orden, 8) * 45L)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    public static void animarPresion(View v) {
        // Ripple/pressed real sobre el fondo cristal.
        android.graphics.drawable.RippleDrawable ripple =
                new android.graphics.drawable.RippleDrawable(
                        android.content.res.ColorStateList.valueOf(
                                Color.argb(70, 60, 196, 235)), null, null);
        v.setForeground(ripple);
        v.setOnTouchListener((vista, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                vista.performHapticFeedback(
                        android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                vista.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP
                    || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                // Física spring: rebote elástico al soltar.
                vista.animate().scaleX(1f).scaleY(1f).setDuration(260)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(2.2f))
                        .start();
            }
            return false;
        });
    }

    // ---- Overlay de comparación (bucle 1:1, oculto por defecto) ----
    public static ImageView overlayReferencia(Context c, String assetRef) {
        ImageView iv = new ImageView(c);
        try (InputStream in = c.getAssets().open("clon/" + assetRef)) {
            iv.setImageBitmap(BitmapFactory.decodeStream(in));
        } catch (Exception ignorado) {
            return null;
        }
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        iv.setAlpha(0.45f);
        iv.setVisibility(View.GONE);
        iv.setClickable(false);
        iv.setFocusable(false);
        return iv;
    }

    /** Hexágono vectorial trazado (Canvas) para iconos sin asset. */
    public static Path hexagono(float cx, float cy, float r) {
        Path path = new Path();
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i - Math.PI / 2;
            float x = cx + (float) (r * Math.cos(a));
            float y = cy + (float) (r * Math.sin(a));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
        return path;
    }

    public static RectF rectF(Rect r) {
        return new RectF(r.left, r.top, r.right, r.bottom);
    }
}
