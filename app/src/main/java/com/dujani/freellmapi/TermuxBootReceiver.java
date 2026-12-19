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
import android.os.Build;

/**
 * Boot interno (equivalente a termux-boot): al arrancar el dispositivo,
 * si está activado, arranca el servicio que ejecuta ~/.termux/boot/*.
 */
public class TermuxBootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent intent) {
        String accion = intent == null ? "" : intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(accion)
                && !"android.intent.action.QUICKBOOT_POWERON".equals(accion)) {
            return;
        }
        Prefs.init(ctx);
        if (!Prefs.getBool(Prefs.K_TERMUX_BOOT_ACTIVO, true)) return;
        if (!TermuxInterno.instalado(ctx)) return;
        Intent servicio = new Intent(ctx, TermuxSesionService.class);
        servicio.setAction(TermuxSesionService.ACCION_BOOT);
        try {
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(servicio);
            else ctx.startService(servicio);
        } catch (Exception ignored) {
            // Android puede restringir el arranque en segundo plano; se
            // reintenta al abrir la app (MainActivity inicia la API).
        }
    }
}
