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
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class Ui {
    /** Versión real instalada (versionName), nunca fosilizada en textos. */
    public static String version(Context c) {
        try {
            String v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            return v == null || v.isEmpty() ? "—" : "v" + v.replace("-Alfa", " Alfa");
        } catch (Exception e) { return "—"; }
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density * Tema.densidad);
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static TextView tv(Context c, String texto, float sp, int color, boolean negrita) {
        TextView t = new TextView(c);
        t.setText(texto);
        t.setTextSize(sp * Tema.escalaTexto);
        t.setTextColor(color);
        t.setTypeface(Clon.fuente(negrita));
        t.setLineSpacing(0, 1.08f);
        return t;
    }

    public static Button btn(Context c, String texto, View.OnClickListener l) {
        return btn(c, texto, true, l);
    }

    public static Button btn(Context c, String texto, boolean primario, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(texto);
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(Diseno.tamanoBotonSp * Tema.escalaTexto);
        b.setTypeface(Clon.fuente(true));
        b.setTextColor(primario ? Tema.sobreAcento : Tema.texto);
        b.setBackground(Tema.boton(primario));
        b.setPadding(dp(c, Diseno.padBotonHDp), dp(c, Diseno.padBotonVDp),
                dp(c, Diseno.padBotonHDp), dp(c, Diseno.padBotonVDp));
        b.setMinHeight(dp(c, Diseno.altoBotonDp));
        if (l != null) b.setOnClickListener(l);
        LinearLayout.LayoutParams p = lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
        b.setLayoutParams(p);
        return b;
    }

    /** Botón pendiente: nombre del botón y, DEBAJO, leyenda roja PRÓXIMAMENTE. Sigue pulsable. */
    public static View btnProximamente(Context c, String texto, boolean primario, View.OnClickListener l) {
        LinearLayout col = col(c);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(btn(c, texto, primario, l));
        col.addView(Omega.proximamente(c));
        return col;
    }

    /** Texto de tarjeta con altura uniforme: líneas fijas y elipsis, sin
     *  recortes ni tarjetas de distinta altura dentro de una rejilla. */
    public static TextView uniforme(TextView tv, int lineas) {
        tv.setMinLines(lineas);
        tv.setMaxLines(lineas);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return tv;
    }

    /** Hueco invisible con el mismo peso: completa la última fila de una
     *  rejilla de 3 para que ninguna tarjeta salga más ancha que otra. */
    public static View hueco(Context c) {
        View v = new View(c);
        LinearLayout.LayoutParams lp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.weight = 1f;
        lp.setMargins(dp(c, 5), dp(c, 5), dp(c, 5), dp(c, 5));
        v.setLayoutParams(lp);
        v.setVisibility(View.INVISIBLE);
        return v;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout tarjeta(Context c, View... hijos) {
        LinearLayout l = col(c);
        l.setBackground(Tema.tarjeta());
        int pad = dp(c, Diseno.padTarjetaDp);
        l.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams p = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(c, Diseno.margenTarjetaDp), dp(c, 4), dp(c, Diseno.margenTarjetaDp), dp(c, 4));
        l.setLayoutParams(p);
        for (View h : hijos) if (h != null) l.addView(h);
        return l;
    }

    public static ScrollView scroll(Context c, View v) {
        ScrollView s = new ScrollView(c);
        // Fondo casi opaco: sin capas fantasma/encimadas al desplazar sobre el
        // fondo futurista; todo el contenido queda dentro de la aplicación.
        s.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        s.setFillViewport(false);
        s.setClipToPadding(false);
        s.setPadding(0, 0, 0, dp(c, 18));
        s.setOverScrollMode(View.OVER_SCROLL_NEVER);
        s.addView(v, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return s;
    }

    public static EditText input(Context c, String hint, boolean password) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(Tema.tenue);
        e.setTextColor(Tema.texto);
        e.setTextSize(15 * Tema.escalaTexto);
        e.setBackground(Tema.campo());
        int pad = dp(c, 12);
        e.setPadding(pad, pad, pad, pad);
        e.setSingleLine(!hint.contains("\n"));
        if (password) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams p = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(c, 3), dp(c, 4), dp(c, 3), dp(c, 4));
        e.setLayoutParams(p);
        return e;
    }

    public static CheckBox check(Context c, String texto, boolean marcado) {
        CheckBox cb = new CheckBox(c);
        cb.setText(texto);
        cb.setTextColor(Tema.texto);
        cb.setTextSize(12.5f * Tema.escalaTexto);
        cb.setChecked(marcado);
        return cb;
    }

    public static View espacio(Context c, int altoDp) {
        View v = new View(c);
        v.setLayoutParams(lp(1, dp(c, altoDp)));
        return v;
    }

    /**
     * v1.8.0: TODOS los diálogos de la app pasan por aquí y salen con el
     * mismo shell futurista cristal neón de las referencias 103 (confirmar),
     * 100 (descargar) y 104 (compartir): ventana Clon.cristal cian/violeta,
     * fondo atenuado, botones degradado/contorno y texto claro. Ningún
     * diálogo viejo/genérico de Android: incluso dialogo(c,false) usa el
     * shell nuevo (el parámetro queda solo por compatibilidad de llamadas).
     * Los diálogos del sistema (permisos, MediaProjection, selector de
     * archivos, desinstalar) los pinta Android y no se pueden restilar.
     */
    public static AlertDialog.Builder dialogo(Context c) {
        return new ConstructorCristal(c);
    }

    /** Igual que dialogo(c): ya no existe variante genérica. */
    public static AlertDialog.Builder dialogo(Context c, boolean futurista) {
        return dialogo(c);
    }

    private static final class ConstructorCristal extends AlertDialog.Builder {
        private final Context ctx;
        ConstructorCristal(Context c) {
            super(c, R.style.DialogoFuturista);
            ctx = c;
        }
        @Override public AlertDialog create() {
            AlertDialog d = super.create();
            d.setOnShowListener(x -> estilar(d));
            android.view.Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(Clon.cristal(ctx, Clon.CIAN, 22f, true));
                w.setDimAmount(0.72f);
                android.view.WindowManager.LayoutParams lp = w.getAttributes();
                lp.width = (int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.94f);
                w.setAttributes(lp);
            }
            return d;
        }
        private void estilar(AlertDialog d) {
            int[] ids = {android.content.DialogInterface.BUTTON_POSITIVE,
                    android.content.DialogInterface.BUTTON_NEGATIVE,
                    android.content.DialogInterface.BUTTON_NEUTRAL};
            for (int id : ids) {
                Button b = d.getButton(id);
                if (b == null) continue;
                boolean principal = id == android.content.DialogInterface.BUTTON_POSITIVE;
                b.setAllCaps(false);
                b.setTypeface(Clon.fuente(true));
                b.setTextColor(principal ? 0xFFFFFFFF
                        : android.graphics.Color.argb(255, 255, 150, 165));
                b.setBackground(principal
                        ? Clon.botonRelleno(ctx, Clon.CIAN, Clon.VIOLETA, 14f)
                        : Clon.botonContorno(ctx, Clon.MAGENTA, 14f));
                b.setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8));
            }
        }
    }

    public static void toast(Context c, String m) {
        Toast.makeText(c, m, Toast.LENGTH_LONG).show();
    }

    public static TextView titulo(Context c, String texto) {
        TextView t = tv(c, texto, 20, Tema.texto, true);
        t.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 2));
        return t;
    }

    public static TextView subtitulo(Context c, String texto) {
        TextView t = tv(c, texto, 13, Tema.tenue, false);
        t.setPadding(dp(c, 14), 0, dp(c, 14), dp(c, 8));
        return t;
    }

    public static View filaBotones(Context c, View... botones) {
        LinearLayout r = row(c);
        r.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        // Botones de una fila: mismo ancho (peso 1) y misma altura mínima.
        for (View b : botones) if (b != null) {
            LinearLayout.LayoutParams lp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.weight = 1f;
            lp.setMargins(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
            b.setLayoutParams(lp);
            r.addView(b);
        }
        return r;
    }
}
