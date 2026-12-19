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
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;

/**
 * Captura de pantalla del agente (v1.4.5) con MediaProjection: solo tras
 * el consentimiento que Android pide a Dujani en cada sesión. Guarda un
 * PNG en files/capturas-agente y se detiene. Sin OCR/visión fingidos:
 * eso queda PRÓXIMAMENTE en la pantalla del agente hasta tener motor.
 */
public class CapturaService extends Service {

    public interface Resultado {
        void ok(String ruta, long bytes);
        void err(String mensaje);
    }

    public static volatile int codigoResultado;
    public static volatile Intent datosResultado;
    public static volatile Resultado resultado;

    private MediaProjection proyeccion;
    private VirtualDisplay pantallaVirtual;
    private ImageReader lector;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            crearNotificacion();
            MediaProjectionManager mpm = (MediaProjectionManager)
                    getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            proyeccion = mpm.getMediaProjection(codigoResultado, datosResultado);
            WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            DisplayMetrics dm = new DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(dm);
            lector = ImageReader.newInstance(dm.widthPixels, dm.heightPixels,
                    PixelFormat.RGBA_8888, 2);
            pantallaVirtual = proyeccion.createVirtualDisplay("agente-captura",
                    dm.widthPixels, dm.heightPixels, dm.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    lector.getSurface(), null, null);
            new Handler(Looper.getMainLooper()).postDelayed(this::capturar, 700);
        } catch (Exception e) {
            fallar(e.getMessage());
        }
        return START_NOT_STICKY;
    }

    private void capturar() {
        try {
            Image imagen = lector.acquireLatestImage();
            if (imagen == null) {
                new Handler(Looper.getMainLooper()).postDelayed(this::capturar, 500);
                return;
            }
            Image.Plane plano = imagen.getPlanes()[0];
            ByteBuffer buffer = plano.getBuffer();
            int ancho = imagen.getWidth();
            int alto = imagen.getHeight();
            int relleno = plano.getRowStride() - plano.getPixelStride() * ancho;
            Bitmap bitmap = Bitmap.createBitmap(
                    ancho + relleno / plano.getPixelStride(), alto, Bitmap.Config.ARGB_8888);
            bitmap.copyPixelsFromBuffer(buffer);
            imagen.close();
            Bitmap recortado = Bitmap.createBitmap(bitmap, 0, 0, ancho, alto);
            File dir = new File(getFilesDir(), "capturas-agente");
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            File destino = new File(dir, "captura-" + System.currentTimeMillis() + ".png");
            try (FileOutputStream out = new FileOutputStream(destino)) {
                recortado.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            Resultado r = resultado;
            resultado = null;
            detener();
            if (r != null) r.ok(destino.getAbsolutePath(), destino.length());
        } catch (Exception e) {
            fallar(e.getMessage());
        }
    }

    private void fallar(String mensaje) {
        Resultado r = resultado;
        resultado = null;
        detener();
        if (r != null) r.err(String.valueOf(mensaje));
    }

    private void detener() {
        try { if (pantallaVirtual != null) pantallaVirtual.release(); } catch (Exception ignored) { }
        try { if (lector != null) lector.close(); } catch (Exception ignored) { }
        try { if (proyeccion != null) proyeccion.stop(); } catch (Exception ignored) { }
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void crearNotificacion() {
        NotificationManager nm = (NotificationManager)
                getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    "agente-captura", "Captura del agente",
                    NotificationManager.IMPORTANCE_LOW));
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, "agente-captura")
                : new Notification.Builder(this);
        Notification n = b.setContentTitle("FreeLLMAPI · captura del agente")
                .setContentText("Capturando la pantalla con tu consentimiento…")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(3002, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(3002, n);
        }
    }
}
