/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * USB/OTG (UsbManager), descubrimiento inalámbrico de depuración ADB (mDNS con
 * NsdManager) y escáner de puertos TCP. Todo honesto: si no hay dispositivos o
 * servicios, se dice; no se conecta a nada sin autorización del usuario.
 */
public final class UsbRed {

    private UsbRed() {}

    private static final int C_TEXTO = 0xFFE6EDF3;
    private static final int C_TENUE = 0xFF9AA7B4;
    private static final int C_ACENTO = 0xFF4CC2FF;
    private static final int C_EXITO = 0xFF3FB950;
    private static final int C_AVISO = 0xFFD29922;
    private static final int C_PELIGRO = 0xFFF85149;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface ScanCb {
        void resultado(int puerto, boolean abierto, String servicio, String banner);
        void fin();
    }

    private static final Map<Integer, String> SERVICIOS = new HashMap<>();
    static {
        SERVICIOS.put(21, "FTP");
        SERVICIOS.put(22, "SSH");
        SERVICIOS.put(23, "Telnet");
        SERVICIOS.put(25, "SMTP");
        SERVICIOS.put(53, "DNS");
        SERVICIOS.put(80, "HTTP");
        SERVICIOS.put(110, "POP3");
        SERVICIOS.put(143, "IMAP");
        SERVICIOS.put(443, "HTTPS");
        SERVICIOS.put(445, "SMB");
        SERVICIOS.put(993, "IMAPS");
        SERVICIOS.put(995, "POP3S");
        SERVICIOS.put(3306, "MySQL");
        SERVICIOS.put(3389, "RDP");
        SERVICIOS.put(5432, "PostgreSQL");
        SERVICIOS.put(5900, "VNC");
        SERVICIOS.put(6379, "Redis");
        SERVICIOS.put(8080, "HTTP-alt");
        SERVICIOS.put(8443, "HTTPS-alt");
        SERVICIOS.put(27017, "MongoDB");
    }

    /**
     * Escaneo TCP connect (timeout 800 ms por puerto) en un hilo de fondo.
     * Banner grab corto en puertos conocidos. Callbacks en el hilo principal.
     */
    public static void escanearPuertos(String host, int[] puertos, ScanCb cb) {
        if (cb == null) return;
        if (host == null || host.trim().isEmpty() || puertos == null || puertos.length == 0) {
            MAIN.post(cb::fin);
            return;
        }
        String destino = host.trim();
        int[] lista = puertos.clone();
        new Thread(() -> {
            try {
                for (int puerto : lista) {
                    if (puerto < 1 || puerto > 65535) {
                        entregar(cb, puerto, false, servicioDe(puerto), "");
                        continue;
                    }
                    boolean abierto = false;
                    String banner = "";
                    Socket socket = new Socket();
                    try {
                        socket.connect(new InetSocketAddress(destino, puerto), 800);
                        abierto = true;
                        banner = capturarBanner(socket, puerto, destino);
                    } catch (Exception ex) {
                        abierto = false;
                    } finally {
                        try { socket.close(); } catch (Exception ignored) {}
                    }
                    entregar(cb, puerto, abierto, servicioDe(puerto), banner);
                }
            } finally {
                MAIN.post(cb::fin);
            }
        }, "escaner-puertos").start();
    }

    private static void entregar(ScanCb cb, int puerto, boolean abierto,
                                 String servicio, String banner) {
        MAIN.post(() -> cb.resultado(puerto, abierto, servicio, banner == null ? "" : banner));
    }

    private static String servicioDe(int puerto) {
        String s = SERVICIOS.get(puerto);
        return s == null ? "desconocido" : s;
    }

    /** Banner grab corto: en HTTP se pide la cabecera; en el resto se lee el saludo. */
    private static String capturarBanner(Socket socket, int puerto, String host) {
        try {
            socket.setSoTimeout(600);
            if (puerto == 80 || puerto == 8080 || puerto == 8000 || puerto == 8888) {
                OutputStream out = socket.getOutputStream();
                out.write(("HEAD / HTTP/1.0\r\nHost: " + host + "\r\n\r\n")
                        .getBytes(StandardCharsets.UTF_8));
                out.flush();
            } else if (!SERVICIOS.containsKey(puerto)) {
                return "";
            }
            InputStream in = socket.getInputStream();
            byte[] buf = new byte[512];
            int n = in.read(buf);
            if (n <= 0) return "";
            String texto = new String(buf, 0, n, StandardCharsets.UTF_8);
            // Primera línea legible, sin caracteres de control.
            String primera = texto.split("\r?\n")[0].trim();
            StringBuilder limpio = new StringBuilder();
            for (char c : primera.toCharArray()) {
                limpio.append(c >= 32 && c < 127 ? c : '·');
            }
            String resultado = limpio.toString().trim();
            return resultado.length() > 160 ? resultado.substring(0, 160) : resultado;
        } catch (Exception ex) {
            return "";
        }
    }
}
