/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import java.io.File;
import java.util.Arrays;

/**
 * Servicio en primer plano del Termux interno: mantiene viva la API interna
 * y ejecuta los scripts de Boot (~/.termux/boot/* ejecutables, en orden).
 */
public class TermuxSesionService extends Service {

    public static final String ACCION_BOOT = "com.dujani.freellmapi.TERMUX_BOOT";
    public static final String ACCION_EJECUTAR = "com.dujani.freellmapi.TERMUX_EJECUTAR";
    public static final String EXTRA_COMANDO = "comando";

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Prefs.init(this);
        iniciarPrimerPlano();
        TermuxApi.iniciar(this);
        String accion = intent == null ? "" : intent.getAction();
        if (ACCION_BOOT.equals(accion)) {
            new Thread(this::ejecutarBoot, "termux-boot").start();
        } else if (ACCION_EJECUTAR.equals(accion) && intent != null) {
            String comando = intent.getStringExtra(EXTRA_COMANDO);
            if (comando != null && !comando.trim().isEmpty()) {
                new Thread(() -> {
                    try {
                        TermuxInterno.ejecutarCapturando(this, comando,
                                TermuxInterno.GUEST_HOME, 300000);
                    } catch (Exception ignored) {}
                }, "termux-ejecutar").start();
            }
        }
        return START_STICKY;
    }

    private void iniciarPrimerPlano() {
        String canal = "termux-interno";
        NotificationManager nm = (NotificationManager)
                getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.createNotificationChannel(new NotificationChannel(canal,
                    "Termux interno", NotificationManager.IMPORTANCE_LOW));
        }
        Intent abrir = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, abrir,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, canal)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle("Termux interno activo")
                .setContentText("API interna y sesiones dentro de FreeLLMAPI")
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(4711, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(4711, n);
            }
        } catch (Exception ignored) {}
    }

    private void ejecutarBoot() {
        try {
            File dir = new File(TermuxInterno.home(this), ".termux/boot");
            File[] scripts = dir.listFiles();
            if (scripts == null || scripts.length == 0) return;
            Arrays.sort(scripts);
            for (File script : scripts) {
                if (!script.isFile() || !script.canExecute()) continue;
                String rutaGuest = TermuxInterno.GUEST_HOME
                        + "/.termux/boot/" + script.getName();
                // Invocación explícita con bash: funciona con y sin proot.
                TermuxInterno.ejecutarCapturando(this,
                        "bash " + rutaGuest + " >> $HOME/.termux/boot.log 2>&1",
                        TermuxInterno.GUEST_HOME, 300000);
            }
        } catch (Exception ignored) {}
    }
}
