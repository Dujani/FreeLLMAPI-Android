/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Float interno (equivalente a termux-float): mini-terminal flotante sobre
 * otras apps, arrastrable, con el bash del bootstrap. Requiere el permiso
 * de superposición que concede el usuario; sin él no se muestra nada.
 */
public class TermuxFloatService extends Service {

    private WindowManager wm;
    private View ventana;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Prefs.init(this);
        if (ventana != null) return START_STICKY;
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        LinearLayout col = Ui.col(this);
        col.setBackgroundColor(0xF20A0E14);
        int pad = Ui.dp(this, 10);
        col.setPadding(pad, pad, pad, pad);

        LinearLayout filaTitulo = Ui.row(this);
        TextView titulo = Ui.tv(this, "⠿ Terminal — FreeLLMAPI", 13, 0xFFE6EDF3, true);
        filaTitulo.addView(titulo, new LinearLayout.LayoutParams(0, -2, 1f));
        Button cerrar = Ui.btn(this, "✕", false, v -> stopSelf());
        cerrar.setTextSize(12);
        filaTitulo.addView(cerrar);
        col.addView(filaTitulo);

        TextView salida = Ui.tv(this, TermuxInterno.instalado(this)
                ? "Termux interno listo. Escribe un comando.\n"
                : "Instala el Termux interno en la app primero.\n",
                12, TermuxEstilo.texto(), false);
        salida.setTypeface(android.graphics.Typeface.MONOSPACE);
        salida.setTextIsSelectable(true);
        ScrollView scroll = Ui.scroll(this, salida);
        scroll.setLayoutParams(Ui.lp(-1, Ui.dp(this, 180)));
        col.addView(scroll);

        EditText entrada = Ui.input(this, "Comando…", false);
        entrada.setTypeface(android.graphics.Typeface.MONOSPACE);
        col.addView(entrada);
        Button ejecutar = Ui.btn(this, "Ejecutar", true, v -> {
            String comando = entrada.getText() == null ? ""
                    : entrada.getText().toString().trim();
            if (comando.isEmpty()) return;
            entrada.setText("");
            salida.append("$ " + comando + "\n");
            new Thread(() -> {
                String texto;
                try {
                    TermuxInterno.Resultado r = TermuxInterno.ejecutarCapturando(
                            this, comando, TermuxInterno.GUEST_HOME, 120000);
                    texto = r.salida + "[exit " + r.exit + "]\n";
                } catch (Exception e) {
                    texto = "[error: " + e.getMessage() + "]\n";
                }
                final String textoFinal = texto;
                main.post(() -> {
                    salida.append(textoFinal);
                    scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
                });
            }, "termux-float").start();
        });
        col.addView(ejecutar);

        int tipo = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                Ui.dp(this, 340), WindowManager.LayoutParams.WRAP_CONTENT,
                tipo,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = Ui.dp(this, 16);
        params.y = Ui.dp(this, 80);

        // Arrastrar desde el título.
        final float[] toque = new float[4];
        titulo.setOnTouchListener((v, ev) -> {
            switch (ev.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    toque[0] = ev.getRawX(); toque[1] = ev.getRawY();
                    toque[2] = params.x; toque[3] = params.y;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    params.x = (int) (toque[2] + ev.getRawX() - toque[0]);
                    params.y = (int) (toque[3] + ev.getRawY() - toque[1]);
                    try { wm.updateViewLayout(col, params); } catch (Exception ignored) {}
                    return true;
                default:
                    return false;
            }
        });

        ventana = col;
        try {
            wm.addView(col, params);
        } catch (Exception e) {
            ventana = null;
            stopSelf();
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        if (wm != null && ventana != null) {
            try { wm.removeView(ventana); } catch (Exception ignored) {}
        }
        ventana = null;
        super.onDestroy();
    }
}
