/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/**
 * Widget interno (equivalente a termux-widget): accesos en la pantalla de
 * inicio a Terminal, nueva sesión y estado real del bootstrap.
 * Layout en res/layout/termux_widget.xml, info en res/xml/termux_widget_info.xml.
 */
public class TermuxWidgetProvider extends AppWidgetProvider {

    public static final String ACCION_NUEVA_SESION =
            "com.dujani.freellmapi.WIDGET_NUEVA_SESION";

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        Prefs.init(ctx);
        for (int id : ids) {
            RemoteViews vistas = new RemoteViews(ctx.getPackageName(),
                    R.layout.termux_widget);
            vistas.setTextViewText(R.id.termux_widget_estado,
                    TermuxInterno.instalado(ctx)
                            ? "● Termux interno ACTIVO"
                            : "○ Termux interno no instalado");
            Intent abrir = new Intent(ctx, MainActivity.class);
            abrir.putExtra("seccion", "terminal");
            vistas.setOnClickPendingIntent(R.id.termux_widget_terminal,
                    PendingIntent.getActivity(ctx, id, abrir,
                            PendingIntent.FLAG_UPDATE_CURRENT
                                    | PendingIntent.FLAG_IMMUTABLE));
            Intent sesion = new Intent(ctx, TermuxWidgetProvider.class);
            sesion.setAction(ACCION_NUEVA_SESION);
            vistas.setOnClickPendingIntent(R.id.termux_widget_sesion,
                    PendingIntent.getBroadcast(ctx, id + 1000, sesion,
                            PendingIntent.FLAG_UPDATE_CURRENT
                                    | PendingIntent.FLAG_IMMUTABLE));
            mgr.updateAppWidget(id, vistas);
        }
    }

    @Override public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (intent != null && ACCION_NUEVA_SESION.equals(intent.getAction())) {
            Prefs.init(ctx);
            Intent abrir = new Intent(ctx, MainActivity.class);
            abrir.putExtra("seccion", "terminal");
            abrir.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(abrir);
            // Refresca el estado mostrado en todos los widgets.
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(
                    new ComponentName(ctx, TermuxWidgetProvider.class));
            onUpdate(ctx, mgr, ids);
        }
    }
}
