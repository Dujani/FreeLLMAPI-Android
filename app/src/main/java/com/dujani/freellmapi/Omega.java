/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * OMEGA 300 — motor visual nativo de FreeLLMAPI (Modo A Visual Only).
 * Reconstrucción de las 38 referencias futuristas con componentes reales:
 * fondo con rejilla/resplandor, iconos hexagonales, medidores circulares y
 * barras de progreso sincronizadas. Sin imágenes de fondo.
 */
public final class Omega {
    public static int CIAN = 0xFF3CC4EB;
    public static int VIOLETA = 0xFF7040DA;
    public static int MAGENTA = 0xFFD84E96;
    public static final int FONDO = 0xFF00031A;
    public static final int ROJO_PROXIMAMENTE = 0xFFFF2D2D;

    private Omega() {}

    /** Fondo futurista: degradado oscuro, rejilla, orbes de resplandor y diagonales. */
    public static class Fondo extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Fondo(Context c) { super(c); }
        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;
            p.setShader(new LinearGradient(0, 0, w, h,
                    new int[]{Tema.fondo, 0xFF050A1E, 0xFF0B0620, Tema.fondo},
                    new float[]{0f, 0.4f, 0.75f, 1f}, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, h, p);
            p.setShader(null);
            // Orbes de resplandor cian / violeta / magenta
            orbe(cv, w * 0.88f, h * 0.04f, w * 0.46f, CIAN, 44);
            orbe(cv, w * 0.98f, h * 0.16f, w * 0.38f, MAGENTA, 34);
            orbe(cv, w * 0.10f, h * 0.02f, w * 0.34f, VIOLETA, 30);
            orbe(cv, w * 0.05f, h * 0.42f, w * 0.38f, VIOLETA, 30);
            orbe(cv, w * 0.95f, h * 0.78f, w * 0.40f, MAGENTA, 16);
            orbe(cv, w * 0.15f, h * 0.97f, w * 0.45f, CIAN, 18);
            // Rejilla holográfica sutil
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1f);
            p.setColor(Color.argb(13, Color.red(CIAN), Color.green(CIAN), Color.blue(CIAN)));
            float paso = Ui.dp(getContext(), 36);
            for (float x = 0; x < w; x += paso) cv.drawLine(x, 0, x, h, p);
            for (float y = 0; y < h; y += paso) cv.drawLine(0, y, w, y, p);
            // Diagonales de circuito
            p.setColor(Color.argb(34, Color.red(VIOLETA), Color.green(VIOLETA), Color.blue(VIOLETA)));
            p.setStrokeWidth(1.4f);
            cv.drawLine(0, h * 0.30f, w * 0.35f, h * 0.18f, p);
            cv.drawLine(w, h * 0.55f, w * 0.62f, h * 0.68f, p);
            cv.drawLine(0, h * 0.88f, w * 0.4f, h * 0.80f, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(160, Color.red(CIAN), Color.green(CIAN), Color.blue(CIAN)));
            cv.drawCircle(w * 0.35f, h * 0.18f, 3f, p);
            cv.drawCircle(w * 0.62f, h * 0.68f, 3f, p);
        }
        private void orbe(Canvas cv, float x, float y, float r, int color, int alfa) {
            p.setShader(new android.graphics.RadialGradient(x, y, r,
                    Color.argb(alfa, Color.red(color), Color.green(color), Color.blue(color)),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP));
            cv.drawCircle(x, y, r, p);
            p.setShader(null);
        }
    }

    /** Icono hexagonal con glifo, como el logo/escudos de las referencias. */
    public static class Icono extends View {
        private final String glifo;
        private final int color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Icono(Context c, String glifo, int color) {
            super(c); this.glifo = glifo; this.color = color;
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f - 2f;
            Path hex = new Path();
            for (int i = 0; i < 6; i++) {
                double a = Math.PI / 3 * i - Math.PI / 2;
                float x = cx + (float) (r * Math.cos(a));
                float y = cy + (float) (r * Math.sin(a));
                if (i == 0) hex.moveTo(x, y); else hex.lineTo(x, y);
            }
            hex.close();
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, w, h,
                    Color.argb(70, Color.red(color), Color.green(color), Color.blue(color)),
                    Color.argb(24, 112, 64, 218), Shader.TileMode.CLAMP));
            cv.drawPath(hex, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, r * 0.07f));
            p.setColor(color);
            cv.drawPath(hex, p);
            p.setStrokeWidth(Math.max(1f, r * 0.035f));
            p.setColor(Color.argb(140, 255, 255, 255));
            Path hex2 = new Path();
            float r2 = r * 0.82f;
            for (int i = 0; i < 6; i++) {
                double a = Math.PI / 3 * i - Math.PI / 2;
                float x = cx + (float) (r2 * Math.cos(a));
                float y = cy + (float) (r2 * Math.sin(a));
                if (i == 0) hex2.moveTo(x, y); else hex2.lineTo(x, y);
            }
            hex2.close();
            cv.drawPath(hex2, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(r * (glifo.length() > 1 ? 0.62f : 0.85f));
            Paint.FontMetrics fm = p.getFontMetrics();
            cv.drawText(glifo, cx, cy - (fm.ascent + fm.descent) / 2f, p);
        }
    }

    /** Medidor circular con porcentaje real (0-100 sincronizado). */
    public static class Medidor extends View {
        private final int pct;
        private final String etiqueta;
        private final String detalle;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Medidor(Context c, int pct, String etiqueta, String detalle) {
            super(c);
            this.pct = Math.max(0, Math.min(100, pct));
            this.etiqueta = etiqueta;
            this.detalle = detalle == null ? "" : detalle;
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float r = Math.min(w, h) / 2f - Ui.dp(getContext(), 8);
            RectF arco = new RectF(cx - r, cy - r, cx + r, cy + r);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Ui.dp(getContext(), 7));
            p.setColor(Color.argb(52, 120, 140, 200));
            cv.drawArc(arco, 135, 270, false, p);
            p.setShader(new android.graphics.SweepGradient(cx, cy,
                    new int[]{CIAN, VIOLETA, MAGENTA, CIAN}, null));
            cv.drawArc(arco, 135, 270f * pct / 100f, false, p);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setColor(0xFFFFFFFF);
            p.setTextSize(r * 0.52f);
            cv.drawText(pct + "%", cx, cy + r * 0.10f, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setColor(Tema.tenue);
            p.setTextSize(r * 0.30f);
            cv.drawText(etiqueta, cx, cy + r * 0.48f, p);
            if (!detalle.isEmpty()) {
                p.setTextSize(r * 0.24f);
                cv.drawText(detalle, cx, cy + r * 0.78f, p);
            }
        }
    }

    /** Barra de progreso 0-100 con degradado cian→violeta. */
    public static class Barra extends View {
        private final int pct;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Barra(Context c, int pct) {
            super(c); this.pct = Math.max(0, Math.min(100, pct));
        }
        @Override protected void onMeasure(int wSpec, int hSpec) {
            setMeasuredDimension(MeasureSpec.getSize(wSpec), Ui.dp(getContext(), 8));
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(60, 120, 140, 200));
            cv.drawRoundRect(new RectF(0, 0, w, h), h / 2f, h / 2f, p);
            if (pct > 0) {
                p.setShader(new LinearGradient(0, 0, w, 0,
                        new int[]{CIAN, VIOLETA, MAGENTA}, null, Shader.TileMode.CLAMP));
                cv.drawRoundRect(new RectF(0, 0, w * pct / 100f, h), h / 2f, h / 2f, p);
                p.setShader(null);
            }
        }
    }

    public static Icono icono(Context c, String glifo, int color, int dp) {
        Icono i = new Icono(c, glifo, color);
        i.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, dp), Ui.dp(c, dp)));
        return i;
    }

    /** Cabecera de sección con barra de acento, como en las referencias. */
    public static View seccion(Context c, String titulo, String accion, View.OnClickListener l) {
        LinearLayout fila = Ui.row(c);
        fila.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 5));
        View barra = new View(c);
        barra.setBackgroundColor(CIAN);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(Ui.dp(c, 4), Ui.dp(c, 22));
        bp.setMargins(0, 0, Ui.dp(c, 10), 0);
        barra.setLayoutParams(bp);
        fila.addView(barra);
        TextView t = Ui.tv(c, titulo, 17, Tema.texto, true);
        fila.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (accion != null) {
            TextView a = Ui.tv(c, accion, 14, CIAN, true);
            a.setPadding(Ui.dp(c, 8), Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 4));
            if (l != null) a.setOnClickListener(l);
            fila.addView(a);
        }
        return fila;
    }

    /** Texto con degradado cian→violeta (títulos FreeLLMAPI de las referencias). */
    public static TextView textoDegradado(Context c, String texto, float sp) {
        TextView t = Ui.tv(c, texto, sp, 0xFFFFFFFF, true);
        t.post(() -> {
            float ancho = Math.max(1f, t.getPaint().measureText(texto));
            t.getPaint().setShader(new LinearGradient(0, 0, ancho, 0,
                    new int[]{0xFFFFFFFF, CIAN, VIOLETA}, new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP));
            t.invalidate();
        });
        return t;
    }

    /** Leyenda roja PRÓXIMAMENTE: siempre DEBAJO del nombre, nunca junto. */
    public static TextView proximamente(Context c) {
        TextView t = Ui.tv(c, "PRÓXIMAMENTE", 11, ROJO_PROXIMAMENTE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(c, 4), Ui.dp(c, 2), Ui.dp(c, 4), Ui.dp(c, 2));
        return t;
    }

    /** Aviso superior de pantalla pendiente: leyenda roja + motivo exacto. */
    public static View avisoProximamente(Context c, String motivo) {
        LinearLayout col = Ui.col(c);
        TextView leyenda = proximamente(c);
        leyenda.setGravity(Gravity.START);
        col.addView(leyenda);
        col.addView(Ui.tv(c, motivo, 13, Tema.tenue, false));
        return Ui.tarjeta(c, col);
    }

    public static TextView chipEstado(Context c, String texto, boolean activo) {
        TextView t = Ui.tv(c, "● " + texto, 12, activo ? Tema.sobreAcento : Tema.tenue, true);
        t.setBackground(Tema.chip(activo));
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(c, 10), Ui.dp(c, 5), Ui.dp(c, 10), Ui.dp(c, 5));
        return t;
    }
}
