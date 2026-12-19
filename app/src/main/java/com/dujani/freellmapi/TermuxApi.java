/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * API interna estilo termux-api, sin app extra ni permisos sensibles.
 *
 * Transporte: socket TCP solo en 127.0.0.1 con puerto efímero y token
 * aleatorio guardado en ~/.freellmapi/api.json (0600) dentro del home
 * interno. Los comandos termux-* son scripts en $PREFIX/bin generados por
 * {@link #generarScripts(Context)} que hablan con este servidor usando
 * /dev/tcp de bash (sin depender de curl/nc).
 *
 * Comandos reales: toast, clipboard-get/set, vibrate, battery-status,
 * notification, open-url, share, info, wifi-connectioninfo, torch,
 * wake-lock/unlock. Sin implementar (permisos sensibles o sin equivalente
 * seguro): sms-*, call, location, camera-photo, microphone-record,
 * contact-list, sensor, usb, fingerprint, infrared, media-player,
 * telephony-* → la UI los marca PRÓXIMAMENTE y el servidor responde error
 * explícito, nunca un éxito fingido.
 */
public final class TermuxApi {

    private TermuxApi() {}

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile ServerSocket servidor;
    private static volatile String token;
    private static volatile int puerto = -1;
    private static PowerManager.WakeLock wakeLock;
    private static boolean linternaEncendida = false;

    public static final String[] COMANDOS = {
            "termux-toast", "termux-clipboard-get", "termux-clipboard-set",
            "termux-vibrate", "termux-battery-status", "termux-notification",
            "termux-open-url", "termux-share", "termux-info",
            "termux-wifi-connectioninfo", "termux-torch",
            "termux-wake-lock", "termux-wake-unlock",
    };

    public static final String[][] PROXIMAMENTE = {
            {"termux-sms-send / sms-list", "permiso sensible SMS; no se pide"},
            {"termux-telephony-call", "permiso sensible de llamada; no se pide"},
            {"termux-location", "permiso sensible de ubicación; no se pide"},
            {"termux-camera-photo", "permiso de cámara; no se pide en esta versión"},
            {"termux-microphone-record", "permiso de micrófono; no se pide"},
            {"termux-contact-list", "permiso de contactos; no se pide"},
            {"termux-sensor", "sin equivalente verificado en esta versión"},
            {"termux-usb", "la app ya tiene su módulo USB; falta puente termux-usb"},
            {"termux-fingerprint", "requiere BiometricPrompt con actividad visible"},
            {"termux-infrared-transmit", "la mayoría de dispositivos no tiene IR"},
            {"termux-media-player", "sin reproductor interno verificado"},
            {"termux-dialog", "diálogos interactivos pendientes de UI propia"},
    };

    /** Arranca el servidor API si no está en marcha. Idempotente. */
    public static synchronized void iniciar(Context ctx) {
        if (servidor != null && !servidor.isClosed()) return;
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            try {
                byte[] azar = new byte[24];
                new SecureRandom().nextBytes(azar);
                token = Base64.getUrlEncoder().withoutPadding().encodeToString(azar);
                servidor = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
                puerto = servidor.getLocalPort();
                escribirDescriptor(app);
                while (!servidor.isClosed()) {
                    Socket s = servidor.accept();
                    new Thread(() -> atender(app, s), "termux-api-cliente").start();
                }
            } catch (Exception ignored) {
                servidor = null;
                puerto = -1;
            }
        }, "termux-api").start();
    }

    public static boolean activo() {
        return servidor != null && !servidor.isClosed() && puerto > 0;
    }

    private static File descriptor(Context ctx) {
        File dir = new File(TermuxInterno.home(ctx), ".freellmapi");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return new File(dir, "api.json");
    }

    private static void escribirDescriptor(Context ctx) {
        try {
            JSONObject o = new JSONObject();
            o.put("port", puerto);
            o.put("token", token);
            File f = descriptor(ctx);
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(o.toString().getBytes(StandardCharsets.UTF_8));
            }
            //noinspection ResultOfMethodCallIgnored
            f.setReadable(false, false);
            //noinspection ResultOfMethodCallIgnored
            f.setReadable(true, true);
            //noinspection ResultOfMethodCallIgnored
            f.setWritable(true, true);
        } catch (Exception ignored) {
            // Sin descriptor los scripts informan del error al ejecutarse.
        }
    }

    private static void atender(Context ctx, Socket s) {
        try (Socket socket = s;
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = socket.getOutputStream()) {
            socket.setSoTimeout(15000);
            String linea = in.readLine();
            JSONObject respuesta = new JSONObject();
            if (linea == null) {
                respuesta.put("error", "sin petición");
            } else {
                JSONObject peticion = new JSONObject(linea);
                if (token == null || !token.equals(peticion.optString("token"))) {
                    respuesta.put("error", "token inválido");
                } else {
                    respuesta = despachar(ctx, peticion.optString("cmd"),
                            peticion.optString("arg", ""));
                }
            }
            out.write((respuesta.toString() + "\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
        } catch (Exception ignored) {
            // Cliente que cierra antes de tiempo: nada que registrar con datos.
        }
    }

    /** Ejecuta un comando en el hilo principal y espera su resultado. */
    private static JSONObject despachar(Context ctx, String cmd, String arg) {
        final JSONObject[] resultado = {new JSONObject()};
        CountDownLatch listo = new CountDownLatch(1);
        MAIN.post(() -> {
            try {
                resultado[0] = ejecutar(ctx, cmd, arg == null ? "" : arg);
            } catch (Exception e) {
                try {
                    resultado[0] = new JSONObject().put("error",
                            e.getMessage() == null ? e.toString() : e.getMessage());
                } catch (Exception ignored) {}
            } finally {
                listo.countDown();
            }
        });
        try {
            if (!listo.await(10, TimeUnit.SECONDS)) {
                return new JSONObject().put("error", "tiempo de espera agotado");
            }
        } catch (Exception e) {
            try {
                return new JSONObject().put("error", String.valueOf(e.getMessage()));
            } catch (Exception e2) {
                return new JSONObject();
            }
        }
        return resultado[0];
    }

    private static JSONObject ejecutar(Context ctx, String cmd, String arg) throws Exception {
        JSONObject r = new JSONObject();
        switch (cmd) {
            case "toast":
                Toast.makeText(ctx, arg, Toast.LENGTH_LONG).show();
                return r.put("ok", true);
            case "clipboard-get": {
                ClipboardManager cm = (ClipboardManager)
                        ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                String texto = "";
                if (cm != null && cm.hasPrimaryClip()
                        && cm.getPrimaryClip().getItemCount() > 0) {
                    CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(ctx);
                    texto = cs == null ? "" : cs.toString();
                }
                return r.put("text", texto);
            }
            case "clipboard-set": {
                ClipboardManager cm = (ClipboardManager)
                        ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm == null) return r.put("error", "portapapeles no disponible");
                cm.setPrimaryClip(ClipData.newPlainText("FreeLLMAPI", arg));
                return r.put("ok", true);
            }
            case "vibrate": {
                long ms = 200;
                try { ms = Math.max(1, Math.min(5000, Long.parseLong(arg.trim()))); }
                catch (Exception ignored) {}
                Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
                if (v == null || !v.hasVibrator()) return r.put("error", "sin vibrador");
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                return r.put("ok", true).put("ms", ms);
            }
            case "battery-status": {
                Intent i = ctx.registerReceiver(null,
                        new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (i == null) return r.put("error", "sin datos de batería");
                int nivel = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int escala = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                int estado = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                int temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
                r.put("percentage", escala > 0 ? nivel * 100 / escala : nivel);
                r.put("status", estado == BatteryManager.BATTERY_STATUS_CHARGING ? "CHARGING"
                        : estado == BatteryManager.BATTERY_STATUS_FULL ? "FULL"
                        : estado == BatteryManager.BATTERY_STATUS_DISCHARGING ? "DISCHARGING"
                        : "UNKNOWN");
                r.put("temperature", temp / 10.0);
                r.put("health", i.getIntExtra(BatteryManager.EXTRA_HEALTH, -1));
                return r;
            }
            case "notification": {
                String[] partes = arg.split("\n", 2);
                NotificationManager nm = (NotificationManager)
                        ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm == null) return r.put("error", "notificaciones no disponibles");
                String canal = "termux-interno";
                nm.createNotificationChannel(new NotificationChannel(canal,
                        "Termux interno", NotificationManager.IMPORTANCE_DEFAULT));
                android.app.Notification n = new android.app.Notification.Builder(ctx, canal)
                        .setSmallIcon(android.R.drawable.stat_notify_chat)
                        .setContentTitle(partes[0].isEmpty() ? "FreeLLMAPI" : partes[0])
                        .setContentText(partes.length > 1 ? partes[1] : "")
                        .setAutoCancel(true)
                        .build();
                nm.notify((int) (System.currentTimeMillis() & 0x7fffffff), n);
                return r.put("ok", true);
            }
            case "open-url": {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(arg.trim()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return r.put("ok", true);
            }
            case "share": {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, arg);
                Intent chooser = Intent.createChooser(i, "Compartir");
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(chooser);
                return r.put("ok", true);
            }
            case "info":
                r.put("device", Build.DEVICE);
                r.put("model", Build.MODEL);
                r.put("manufacturer", Build.MANUFACTURER);
                r.put("android", Build.VERSION.RELEASE);
                r.put("sdk", Build.VERSION.SDK_INT);
                r.put("abi", Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "");
                r.put("package", ctx.getPackageName());
                return r;
            case "wifi-connectioninfo": {
                WifiManager wm = (WifiManager) ctx.getApplicationContext()
                        .getSystemService(Context.WIFI_SERVICE);
                if (wm == null) return r.put("error", "Wi-Fi no disponible");
                WifiInfo info = wm.getConnectionInfo();
                if (info == null) return r.put("error", "sin conexión Wi-Fi");
                r.put("ssid", info.getSSID());
                r.put("bssid", info.getBSSID());
                r.put("rssi", info.getRssi());
                r.put("link_speed_mbps", info.getLinkSpeed());
                r.put("frequency_mhz", info.getFrequency());
                int ip = info.getIpAddress();
                r.put("ip", (ip & 0xff) + "." + ((ip >> 8) & 0xff) + "."
                        + ((ip >> 16) & 0xff) + "." + ((ip >> 24) & 0xff));
                return r;
            }
            case "torch": {
                CameraManager cm = (CameraManager)
                        ctx.getSystemService(Context.CAMERA_SERVICE);
                if (cm == null) return r.put("error", "cámara no disponible");
                boolean encender = !"off".equalsIgnoreCase(arg.trim());
                String camara = null;
                for (String id : cm.getCameraIdList()) {
                    Boolean flash = cm.getCameraCharacteristics(id).get(
                            android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (flash != null && flash) { camara = id; break; }
                }
                if (camara == null) return r.put("error", "sin flash");
                cm.setTorchMode(camara, encender);
                linternaEncendida = encender;
                return r.put("ok", true).put("torch", encender ? "on" : "off");
            }
            case "wake-lock": {
                PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                if (pm == null) return r.put("error", "PowerManager no disponible");
                if (wakeLock == null) {
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
                            "FreeLLMAPI:termux-interno");
                    wakeLock.setReferenceCounted(false);
                }
                wakeLock.acquire(60 * 60 * 1000L);
                return r.put("ok", true);
            }
            case "wake-unlock":
                if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
                return r.put("ok", true);
            default:
                return r.put("error", "PRÓXIMAMENTE: comando no implementado en la API "
                        + "interna: " + cmd);
        }
    }

    /**
     * Genera los scripts termux-* en $PREFIX/bin. Se regeneran en cada
     * instalación/actualización del bootstrap; un `pkg upgrade` no los toca
     * porque no pertenecen a ningún paquete dpkg.
     */
    public static void generarScripts(Context ctx) {
        File bin = new File(TermuxInterno.prefix(ctx), "bin");
        //noinspection ResultOfMethodCallIgnored
        bin.mkdirs();
        String[][] mapa = {
                {"termux-toast", "toast", "args"},
                {"termux-clipboard-get", "clipboard-get", "ninguno"},
                {"termux-clipboard-set", "clipboard-set", "stdin-o-args"},
                {"termux-vibrate", "vibrate", "args"},
                {"termux-battery-status", "battery-status", "ninguno"},
                {"termux-notification", "notification", "notificacion"},
                {"termux-open-url", "open-url", "args"},
                {"termux-share", "share", "stdin-o-args"},
                {"termux-info", "info", "ninguno"},
                {"termux-wifi-connectioninfo", "wifi-connectioninfo", "ninguno"},
                {"termux-torch", "torch", "args"},
                {"termux-wake-lock", "wake-lock", "ninguno"},
                {"termux-wake-unlock", "wake-unlock", "ninguno"},
        };
        for (String[] m : mapa) {
            String script = "#!/data/data/com.termux/files/usr/bin/bash\n"
                    + "# Generado por FreeLLMAPI: API interna sin app extra.\n"
                    + "DESC=\"$HOME/.freellmapi/api.json\"\n"
                    + "if [ ! -f \"$DESC\" ]; then echo 'API interna no activa: abre FreeLLMAPI' >&2; exit 1; fi\n"
                    + "PORT=$(sed -n 's/.*\"port\":\\([0-9]*\\).*/\\1/p' \"$DESC\")\n"
                    + "TOKEN=$(sed -n 's/.*\"token\":\"\\([^\"]*\\)\".*/\\1/p' \"$DESC\")\n"
                    + "ARG=\"\"\n"
                    + ("stdin-o-args".equals(m[2])
                            ? "if [ $# -gt 0 ]; then ARG=\"$*\"; else ARG=$(cat); fi\n"
                            : "notificacion".equals(m[2])
                            ? "TITULO=\"\"; TEXTO=\"\"; while [ $# -gt 0 ]; do case \"$1\" in -t|--title) TITULO=\"$2\"; shift 2;; -c|--content) TEXTO=\"$2\"; shift 2;; *) TEXTO=\"$TEXTO $1\"; shift;; esac; done; ARG=$(printf '%s\\n%s' \"$TITULO\" \"$TEXTO\")\n"
                            : "args".equals(m[2]) ? "ARG=\"$*\"\n" : "")
                    + "ESC=$(printf '%s' \"$ARG\" | sed -e 's/\\\\/\\\\\\\\/g' -e 's/\"/\\\\\"/g' "
                    + "| awk 'BEGIN{ORS=\"\"} {if(NR>1)printf \"\\\\n\"; printf \"%s\",$0}')\n"
                    + "exec 3<>/dev/tcp/127.0.0.1/\"$PORT\" || { echo 'sin conexión con la API interna' >&2; exit 1; }\n"
                    + "printf '{\"token\":\"%s\",\"cmd\":\"" + m[1] + "\",\"arg\":\"%s\"}\\n' \"$TOKEN\" \"$ESC\" >&3\n"
                    + "cat <&3\n";
            try {
                File f = new File(bin, m[0]);
                try (FileOutputStream out = new FileOutputStream(f)) {
                    out.write(script.getBytes(StandardCharsets.UTF_8));
                }
                //noinspection ResultOfMethodCallIgnored
                f.setExecutable(true, true);
            } catch (Exception ignored) {
                // Se informa en el diagnóstico si faltan scripts.
            }
        }
    }
}
