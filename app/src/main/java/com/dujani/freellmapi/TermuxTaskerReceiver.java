/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/**
 * Tasker interno (equivalente a termux-tasker):
 *  - Plugin Locale/Tasker: acción com.twofortyfouram.locale.intent.action.FIRE_SETTING
 *    con el bundle configurado en TermuxTaskerActivity.
 *  - RUN_COMMAND propio protegido por el permiso
 *    com.dujani.freellmapi.permission.RUN_COMMAND (declarado en el manifiesto,
 *    nivel dangerous para que puedas concedérselo a Tasker u otra app).
 * Extras: comando/command, en_segundo_plano/background.
 */
public class TermuxTaskerReceiver extends BroadcastReceiver {

    public static final String ACCION_RUN_COMMAND =
            "com.dujani.freellmapi.RUN_COMMAND";
    public static final String EXTRA_COMANDO = "comando";

    @Override public void onReceive(Context ctx, Intent intent) {
        if (intent == null) return;
        Prefs.init(ctx);
        String comando = intent.getStringExtra(EXTRA_COMANDO);
        if (comando == null) comando = intent.getStringExtra("command");
        Bundle bundle = intent.getBundleExtra(
                "com.twofortyfouram.locale.intent.extra.BUNDLE");
        if (comando == null && bundle != null) {
            comando = bundle.getString(EXTRA_COMANDO);
            if (comando == null) comando = bundle.getString("command");
        }
        if (!Prefs.getBool(Prefs.K_TERMUX_TASKER_ACTIVO, true)) return;
        if (comando == null || comando.trim().isEmpty()) return;
        if (!TermuxInterno.instalado(ctx)) return;
        Intent servicio = new Intent(ctx, TermuxSesionService.class);
        servicio.setAction(TermuxSesionService.ACCION_EJECUTAR);
        servicio.putExtra(TermuxSesionService.EXTRA_COMANDO, comando);
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                ctx.startForegroundService(servicio);
            } else {
                ctx.startService(servicio);
            }
        } catch (Exception ignored) {}
    }
}
