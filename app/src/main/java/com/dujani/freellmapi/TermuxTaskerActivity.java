/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

/**
 * Configuración del plugin Tasker/Locale: escribe el comando y devuelve el
 * bundle + texto resumen, como exige el protocolo Locale.
 */
public class TermuxTaskerActivity extends Activity {

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        Prefs.init(this);
        Tema.cargar(this);
        LinearLayout col = Ui.col(this);
        int pad = Ui.dp(this, 16);
        col.setPadding(pad, pad, pad, pad);
        col.addView(Ui.tv(this, "FreeLLMAPI · Ejecutar comando", 20, Tema.texto, true));
        col.addView(Ui.tv(this,
                "Comando para el Termux interno (bash del bootstrap, apt/pkg reales). "
                        + "Se ejecutará cuando Tasker dispare esta acción.",
                13, Tema.tenue, false));
        EditText entrada = Ui.input(this, "Comando (ej.: termux-toast Hola)", false);
        entrada.setTypeface(android.graphics.Typeface.MONOSPACE);
        Bundle previo = getIntent() == null ? null : getIntent().getBundleExtra(
                "com.twofortyfouram.locale.intent.extra.BUNDLE");
        if (previo != null && previo.getString(TermuxTaskerReceiver.EXTRA_COMANDO) != null) {
            entrada.setText(previo.getString(TermuxTaskerReceiver.EXTRA_COMANDO));
        }
        col.addView(entrada);
        Button guardar = Ui.btn(this, "Guardar", true, v -> {
            String comando = entrada.getText() == null ? ""
                    : entrada.getText().toString().trim();
            if (comando.isEmpty()) {
                Ui.toast(this, "Escribe un comando");
                return;
            }
            Bundle bundle = new Bundle();
            bundle.putString(TermuxTaskerReceiver.EXTRA_COMANDO, comando);
            Intent resultado = new Intent();
            resultado.putExtra("com.twofortyfouram.locale.intent.extra.BUNDLE", bundle);
            resultado.putExtra("com.twofortyfouram.locale.intent.extra.BLURB",
                    comando.length() > 60 ? comando.substring(0, 60) + "…" : comando);
            setResult(RESULT_OK, resultado);
            finish();
        });
        col.addView(guardar);
        Button cancelar = Ui.btn(this, "Cancelar", false, v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        col.addView(cancelar);
        setContentView(Ui.scroll(this, col));
    }
}
