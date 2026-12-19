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

    // ================================================================== USB

    public static View vistaUsb(MainActivity a) {
        Context ctx = a.ctx();
        LinearLayout raiz = Ui.col(ctx);
        raiz.setPadding(Ui.dp(ctx, 16), Ui.dp(ctx, 16), Ui.dp(ctx, 16), Ui.dp(ctx, 24));

        raiz.addView(Ui.tv(ctx, "USB / OTG", 22, C_TEXTO, true));
        raiz.addView(Omega.proximamente(ctx));
        raiz.addView(Ui.tv(ctx, "Descriptores USB sí se leen. ADB real y USB universal completo aún no: falta cliente ADB en la app, autorización del otro aparato y lectura USB host completa con permisos OTG.", 13, C_TENUE, false));
        raiz.addView(Ui.tv(ctx,
                "Dispositivos USB conectados al teléfono como anfitrión (OTG), leídos con "
                        + "UsbManager. Solo descriptores: no se envía nada al dispositivo.",
                13, C_TENUE, false));
        raiz.addView(Ui.espacio(ctx, 10));

        LinearLayout zona = Ui.col(ctx);
        raiz.addView(zona);

        LinearLayout fila = Ui.row(ctx);
        Button btnRefrescar = Ui.btn(ctx, "Refrescar", v -> pintarUsb(a, zona));
        LinearLayout.LayoutParams lp = Ui.lp(0, -2);
        lp.weight = 1f;
        btnRefrescar.setLayoutParams(lp);
        fila.addView(btnRefrescar);
        View btnAuditar = Ui.btnProximamente(ctx, "Todo auditar", true, v -> auditarUsb(a, zona));
        LinearLayout.LayoutParams lp2 = Ui.lp(0, -2);
        lp2.weight = 1f;
        btnAuditar.setLayoutParams(lp2);
        fila.addView(btnAuditar);
        raiz.addView(fila);

        pintarUsb(a, zona);
        return Ui.scroll(ctx, raiz);
    }

    private static List<UsbDevice> dispositivos(Context ctx) {
        List<UsbDevice> lista = new ArrayList<>();
        UsbManager um = (UsbManager) ctx.getSystemService(Context.USB_SERVICE);
        if (um == null) return lista;
        HashMap<String, UsbDevice> mapa = um.getDeviceList();
        if (mapa != null) lista.addAll(mapa.values());
        return lista;
    }

    private static void pintarUsb(MainActivity a, LinearLayout zona) {
        Context ctx = a.ctx();
        zona.removeAllViews();
        List<UsbDevice> lista = dispositivos(ctx);
        if (lista.isEmpty()) {
            zona.addView(Ui.tarjeta(ctx,
                    Ui.tv(ctx, "Ningún dispositivo USB conectado", 15, C_AVISO, true),
                    Ui.tv(ctx,
                            "Estado real: UsbManager no ve ningún dispositivo OTG ahora mismo.\n\n"
                                    + "Cómo conectar: usa un adaptador/cable USB-C OTG y conecta el "
                                    + "dispositivo (pendrive, teclado, ratón, cámara, adaptador de "
                                    + "red…). Algunos dispositivos necesitan alimentación externa. "
                                    + "Después pulsa Refrescar. Si Android pide permiso para la app, "
                                    + "hay que aceptarlo para ver descriptores completos.",
                            13, C_TEXTO, false)));
            zona.addView(Ui.espacio(ctx, 10));
            return;
        }
        zona.addView(Ui.tv(ctx, lista.size() + " dispositivo(s) conectado(s)", 14, C_EXITO, true));
        zona.addView(Ui.espacio(ctx, 8));
        for (UsbDevice d : lista) {
            zona.addView(tarjetaDispositivo(ctx, d));
            zona.addView(Ui.espacio(ctx, 10));
        }
    }

    private static View tarjetaDispositivo(Context ctx, UsbDevice d) {
        LinearLayout col = Ui.col(ctx);
        String producto = seguro(d.getProductName());
        String fabricante = seguro(d.getManufacturerName());
        col.addView(Ui.tv(ctx,
                !producto.isEmpty() ? producto : "Dispositivo USB sin nombre de producto",
                15, C_TEXTO, true));
        col.addView(Ui.tv(ctx, String.format(Locale.ROOT,
                "VID:PID  %04x:%04x", d.getVendorId(), d.getProductId()), 13, C_ACENTO, true));
        col.addView(Ui.tv(ctx, "Fabricante: " + (fabricante.isEmpty()
                ? "(no declarado o sin permiso)" : fabricante), 13, C_TEXTO, false));
        col.addView(Ui.tv(ctx, "Producto: " + (producto.isEmpty()
                ? "(no declarado o sin permiso)" : producto), 13, C_TEXTO, false));
        col.addView(Ui.tv(ctx, "Ruta: " + seguro(d.getDeviceName()), 12, C_TENUE, false));
        col.addView(Ui.tv(ctx, String.format(Locale.ROOT,
                "Clase: %s (0x%02x) · Subclase: 0x%02x · Protocolo: 0x%02x",
                nombreClase(d.getDeviceClass()), d.getDeviceClass(),
                d.getDeviceSubclass(), d.getDeviceProtocol()), 13, C_TEXTO, false));

        int nInterfaces = d.getInterfaceCount();
        col.addView(Ui.tv(ctx, "Interfaces: " + nInterfaces, 13, C_TEXTO, true));
        for (int i = 0; i < nInterfaces; i++) {
            UsbInterface itf = d.getInterface(i);
            if (itf == null) continue;
            StringBuilder sb = new StringBuilder();
            sb.append(String.format(Locale.ROOT,
                    "  #%d %s (clase 0x%02x, subclase 0x%02x, protocolo 0x%02x)",
                    itf.getId(), nombreClase(itf.getInterfaceClass()),
                    itf.getInterfaceClass(), itf.getInterfaceSubclass(), itf.getInterfaceProtocol()));
            String nombreItf = seguro(itf.getName());
            if (!nombreItf.isEmpty()) sb.append(" — ").append(nombreItf);
            sb.append("\n    Endpoints: ").append(itf.getEndpointCount());
            for (int j = 0; j < itf.getEndpointCount(); j++) {
                UsbEndpoint ep = itf.getEndpoint(j);
                if (ep == null) continue;
                sb.append(String.format(Locale.ROOT, "\n      EP 0x%02x %s %s, máx %d B",
                        ep.getAddress(),
                        ep.getDirection() == UsbConstants.USB_DIR_IN ? "IN" : "OUT",
                        nombreTipoEndpoint(ep.getType()), ep.getMaxPacketSize()));
            }
            col.addView(Ui.tv(ctx, sb.toString(), 12, C_TENUE, false));
        }
        return Ui.tarjeta(ctx, col);
    }

    private static String seguro(String s) {
        return s == null ? "" : s.trim();
    }

    private static String nombreClase(int clase) {
        switch (clase) {
            case UsbConstants.USB_CLASS_PER_INTERFACE: return "definida por interfaz";
            case UsbConstants.USB_CLASS_AUDIO: return "Audio";
            case UsbConstants.USB_CLASS_COMM: return "Comunicaciones (CDC)";
            case UsbConstants.USB_CLASS_HID: return "HID (teclado/ratón/entrada)";
            case UsbConstants.USB_CLASS_PHYSICA: return "Física";
            case UsbConstants.USB_CLASS_STILL_IMAGE: return "Imagen fija (cámara/PTP)";
            case UsbConstants.USB_CLASS_PRINTER: return "Impresora";
            case UsbConstants.USB_CLASS_MASS_STORAGE: return "Almacenamiento masivo";
            case UsbConstants.USB_CLASS_HUB: return "Hub USB";
            case UsbConstants.USB_CLASS_CDC_DATA: return "Datos CDC";
            case UsbConstants.USB_CLASS_CSCID: return "Tarjeta inteligente (CCID)";
            case UsbConstants.USB_CLASS_CONTENT_SEC: return "Seguridad de contenido";
            case UsbConstants.USB_CLASS_VIDEO: return "Vídeo (UVC)";
            case UsbConstants.USB_CLASS_WIRELESS_CONTROLLER: return "Controlador inalámbrico";
            case UsbConstants.USB_CLASS_MISC: return "Miscelánea";
            case UsbConstants.USB_CLASS_APP_SPEC: return "Específica de aplicación";
            case UsbConstants.USB_CLASS_VENDOR_SPEC: return "Específica del fabricante";
            default: return "desconocida";
        }
    }

    private static String nombreTipoEndpoint(int tipo) {
        switch (tipo) {
            case UsbConstants.USB_ENDPOINT_XFER_CONTROL: return "control";
            case UsbConstants.USB_ENDPOINT_XFER_ISOC: return "isócrono";
            case UsbConstants.USB_ENDPOINT_XFER_BULK: return "bulk";
            case UsbConstants.USB_ENDPOINT_XFER_INT: return "interrupt";
            default: return "tipo " + tipo;
        }
    }

    // ------------------------------------------------------------ auditoría USB

    private static void auditarUsb(MainActivity a, LinearLayout zona) {
        Context ctx = a.ctx();
        List<UsbDevice> lista = dispositivos(ctx);
        pintarUsb(a, zona);
        if (lista.isEmpty()) {
            zona.addView(Ui.tarjeta(ctx,
                    Ui.tv(ctx, "Auditoría USB: sin evidencia", 15, C_AVISO, true),
                    Ui.tv(ctx,
                            "No hay ningún dispositivo conectado, así que no hay nada que "
                                    + "identificar ni se registra ningún hallazgo.",
                            13, C_TEXTO, false)));
            return;
        }
        zona.addView(Ui.tv(ctx, "Resultado de la auditoría", 16, C_TEXTO, true));
        zona.addView(Ui.espacio(ctx, 6));
        for (UsbDevice d : lista) {
            zona.addView(tarjetaAuditoria(ctx, d));
            zona.addView(Ui.espacio(ctx, 10));
        }
    }

    private static View tarjetaAuditoria(Context ctx, UsbDevice d) {
        String fabricante = seguro(d.getManufacturerName());
        String producto = seguro(d.getProductName());
        boolean tieneVidPid = d.getVendorId() != 0 || d.getProductId() != 0;
        boolean tieneNombre = !fabricante.isEmpty() || !producto.isEmpty();
        boolean claseConocida = d.getDeviceClass() != UsbConstants.USB_CLASS_PER_INTERFACE
                && d.getDeviceClass() != UsbConstants.USB_CLASS_VENDOR_SPEC;
        int interfaces = d.getInterfaceCount();

        // Confianza de identificación SOLO a partir de descriptores.
        String confianza;
        int colorConfianza;
        if (tieneVidPid && tieneNombre && (claseConocida || interfaces > 0)) {
            confianza = "Alta";
            colorConfianza = C_EXITO;
        } else if (tieneVidPid && (tieneNombre || interfaces > 0)) {
            confianza = "Media";
            colorConfianza = C_AVISO;
        } else {
            confianza = "Baja";
            colorConfianza = C_PELIGRO;
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "VID:PID %04x:%04x", d.getVendorId(), d.getProductId()));
        if (!fabricante.isEmpty()) sb.append(" · ").append(fabricante);
        if (!producto.isEmpty()) sb.append(" · ").append(producto);
        sb.append("\nClase principal: ").append(nombreClase(d.getDeviceClass()));
        sb.append("\nInterfaces declaradas: ").append(interfaces);
        for (int i = 0; i < interfaces; i++) {
            UsbInterface itf = d.getInterface(i);
            if (itf == null) continue;
            sb.append("\n  - ").append(nombreClase(itf.getInterfaceClass()))
                    .append(" (").append(itf.getEndpointCount()).append(" endpoints)");
        }
        sb.append("\n\nQué se puede comprobar con los descriptores: identidad declarada "
                + "(VID/PID, fabricante, producto), tipo de dispositivo por clase/interfaz y "
                + "capacidad de transferencia por endpoints.");
        sb.append("\nQué NO se puede comprobar sin más: autenticidad real (VID/PID y nombres se "
                + "pueden falsificar), firmware, contenido de un almacenamiento, ni si un HID "
                + "inyectará pulsaciones. Para eso haría falta permiso USB explícito e "
                + "interacción controlada, que aquí no se hace.");
        if (d.getDeviceClass() == UsbConstants.USB_CLASS_HID
                || tieneInterfaz(d, UsbConstants.USB_CLASS_HID)) {
            sb.append("\n⚠ Declara interfaz HID: puede actuar como teclado/ratón. "
                    + "No lo dejes conectado si no lo reconoces.");
        }
        if (tieneInterfaz(d, UsbConstants.USB_CLASS_MASS_STORAGE)) {
            sb.append("\n⚠ Declara almacenamiento masivo: trátalo como un pendrive desconocido; "
                    + "no abras archivos sin analizarlos.");
        }

        // Registrar hallazgo SOLO si hay evidencia (dispositivo presente con VID/PID).
        boolean registrado = false;
        if (tieneVidPid) {
            registrado = registrarHallazgo(ctx, "usb",
                    String.format(Locale.ROOT, "USB %04x:%04x %s %s clase=%s interfaces=%d",
                            d.getVendorId(), d.getProductId(), fabricante, producto,
                            nombreClase(d.getDeviceClass()), interfaces),
                    confianza);
        }

        LinearLayout col = Ui.col(ctx);
        col.addView(Ui.tv(ctx,
                (producto.isEmpty() ? "Dispositivo USB" : producto)
                        + " — confianza de identificación: " + confianza,
                15, colorConfianza, true));
        col.addView(Ui.tv(ctx, sb.toString(), 13, C_TEXTO, false));
        col.addView(Ui.tv(ctx, registrado
                        ? "Hallazgo registrado en el historial (con evidencia de descriptores)."
                        : "No se registró hallazgo (sin evidencia suficiente).",
                12, registrado ? C_EXITO : C_TENUE, false));
        return Ui.tarjeta(ctx, col);
    }

    private static boolean tieneInterfaz(UsbDevice d, int clase) {
        for (int i = 0; i < d.getInterfaceCount(); i++) {
            UsbInterface itf = d.getInterface(i);
            if (itf != null && itf.getInterfaceClass() == clase) return true;
        }
        return false;
    }

    private static boolean registrarHallazgo(Context ctx, String tipo, String detalle, String confianza) {
        try {
            JSONArray arr = Prefs.getArr("hallazgos");
            if (arr == null) arr = new JSONArray();
            JSONObject o = new JSONObject();
            o.put("tipo", tipo);
            o.put("fecha", System.currentTimeMillis());
            o.put("detalle", detalle);
            o.put("confianza", confianza);
            arr.put(o);
            // Se conservan como máximo los 200 hallazgos más recientes.
            while (arr.length() > 200) arr.remove(0);
            Prefs.putArr("hallazgos", arr);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    // ================================================================== inalámbrica (mDNS / ADB)

    private static final String TIPO_CONNECT = "_adb-tls-connect._tcp";
    private static final String TIPO_PAIRING = "_adb-tls-pairing._tcp";

    private static final class EstadoNsd {
        NsdManager nsd;
        NsdManager.DiscoveryListener listenerConnect;
        NsdManager.DiscoveryListener listenerPairing;
        boolean buscando;
        final List<String> encontrados = new ArrayList<>();
    }

    public static View vistaInalambrica(MainActivity a) {
        Context ctx = a.ctx();
        EstadoNsd e = new EstadoNsd();
        e.nsd = (NsdManager) ctx.getSystemService(Context.NSD_SERVICE);

        LinearLayout raiz = Ui.col(ctx);
        raiz.setPadding(Ui.dp(ctx, 16), Ui.dp(ctx, 16), Ui.dp(ctx, 16), Ui.dp(ctx, 24));
        raiz.addView(Ui.tv(ctx, "Depuración inalámbrica (ADB)", 22, C_TEXTO, true));
        raiz.addView(Omega.proximamente(ctx));
        raiz.addView(Ui.tv(ctx, "El descubrimiento mDNS sí funciona. Conectar/emparejar ADB real aún no: falta cliente ADB dentro de la app y autorización con código/QR del otro aparato.", 13, C_TENUE, false));
        raiz.addView(Ui.tv(ctx,
                "Descubrimiento mDNS en la red local de servicios de depuración inalámbrica "
                        + "de Android (" + TIPO_CONNECT + " y " + TIPO_PAIRING + "). "
                        + "Solo se escucha el anuncio: no se conecta a ningún dispositivo.",
                13, C_TENUE, false));
        raiz.addView(Ui.espacio(ctx, 10));

        LinearLayout zona = Ui.col(ctx);
        zona.addView(Ui.tarjeta(ctx, Ui.tv(ctx,
                "Pulsa «Buscar dispositivos» para escuchar anuncios mDNS durante unos segundos. "
                        + "Ambos dispositivos deben estar en la misma red Wi-Fi.",
                13, C_TENUE, false)));
        raiz.addView(zona);
        raiz.addView(Ui.espacio(ctx, 10));

        LinearLayout fila = Ui.row(ctx);
        Button btnBuscar = Ui.btn(ctx, "Buscar dispositivos", v ->
                buscarNsd(ctx, e, zona, (Button) v));
        LinearLayout.LayoutParams lp = Ui.lp(0, -2);
        lp.weight = 1f;
        btnBuscar.setLayoutParams(lp);
        fila.addView(btnBuscar);
        fila.addView(Ui.btn(ctx, "Detener búsqueda", v -> detenerNsd(ctx, e, zona, btnBuscar)));
        raiz.addView(fila);
        raiz.addView(Ui.btnProximamente(ctx, "Conectar / emparejar ADB", true,
                v -> Ui.toast(ctx, "PRÓXIMAMENTE: falta cliente ADB en la app y autorización del otro aparato")));
        raiz.addView(Ui.espacio(ctx, 14));

        raiz.addView(Ui.tarjeta(ctx,
                Ui.tv(ctx, "Cómo emparejar (código o QR)", 15, C_TEXTO, true),
                Ui.tv(ctx,
                        "1. En el otro dispositivo: Ajustes → Opciones de desarrollador → "
                                + "Depuración inalámbrica → activarla.\n"
                                + "2. Emparejar con código: «Vincular dispositivo con código de "
                                + "vinculación» muestra IP, puerto y un código de 6 dígitos.\n"
                                + "3. Emparejar con QR: «Vincular dispositivo con código QR» y "
                                + "escanear el QR que genera la herramienta de emparejamiento.\n"
                                + "4. Tras emparejar, el servicio " + TIPO_CONNECT + " anuncia el "
                                + "puerto de conexión TLS.\n\n"
                                + "Esta pantalla solo descubre anuncios. Conectar exige tu "
                                + "autorización explícita y el código/QR del otro dispositivo; "
                                + "nunca se conecta sin autorización.",
                        13, C_TEXTO, false)));
        return Ui.scroll(ctx, raiz);
    }

    private static void buscarNsd(Context ctx, EstadoNsd e, LinearLayout zona, Button btnBuscar) {
        if (e.nsd == null) {
            zona.removeAllViews();
            zona.addView(Ui.tarjeta(ctx, Ui.tv(ctx,
                    "NsdManager no disponible en este dispositivo: no se puede hacer "
                            + "descubrimiento mDNS.", 13, C_PELIGRO, false)));
            return;
        }
        if (e.buscando) {
            Ui.toast(ctx, "Ya hay una búsqueda en curso");
            return;
        }
        e.buscando = true;
        e.encontrados.clear();
        btnBuscar.setEnabled(false);
        pintarNsd(ctx, e, zona, true);

        e.listenerConnect = crearListener(ctx, e, zona, "conexión (connect)");
        e.listenerPairing = crearListener(ctx, e, zona, "emparejamiento (pairing)");
        try {
            e.nsd.discoverServices(TIPO_CONNECT, NsdManager.PROTOCOL_DNS_SD, e.listenerConnect);
            e.nsd.discoverServices(TIPO_PAIRING, NsdManager.PROTOCOL_DNS_SD, e.listenerPairing);
        } catch (Exception ex) {
            e.buscando = false;
            btnBuscar.setEnabled(true);
            zona.removeAllViews();
            zona.addView(Ui.tarjeta(ctx, Ui.tv(ctx,
                    "No se pudo iniciar el descubrimiento mDNS: "
                            + (ex.getMessage() == null ? ex.toString() : ex.getMessage()),
                    13, C_PELIGRO, false)));
            return;
        }
        // Ventana de escucha de unos segundos; después se detiene sola.
        MAIN.postDelayed(() -> {
            if (e.buscando) detenerNsd(ctx, e, zona, btnBuscar);
        }, 9000);
    }

    private static NsdManager.DiscoveryListener crearListener(
            Context ctx, EstadoNsd e, LinearLayout zona, String etiqueta) {
        return new NsdManager.DiscoveryListener() {
            @Override public void onDiscoveryStarted(String serviceType) {}

            @Override public void onServiceFound(NsdServiceInfo info) {
                // Resolver para obtener host/puerto reales del anuncio.
                try {
                    e.nsd.resolveService(info, new NsdManager.ResolveListener() {
                        @Override public void onResolveFailed(NsdServiceInfo i, int errorCode) {
                            agregarEncontrado(ctx, e, zona,
                                    etiqueta + ": " + i.getServiceName()
                                            + " (anunciado, sin resolver; error " + errorCode + ")");
                        }
                        @Override public void onServiceResolved(NsdServiceInfo i) {
                            String host = i.getHost() == null ? "?" : i.getHost().getHostAddress();
                            agregarEncontrado(ctx, e, zona,
                                    etiqueta + ": " + i.getServiceName()
                                            + "\n  " + host + ":" + i.getPort()
                                            + "  (" + i.getServiceType() + ")");
                        }
                    });
                } catch (Exception ex) {
                    agregarEncontrado(ctx, e, zona,
                            etiqueta + ": " + info.getServiceName() + " (sin resolver)");
                }
            }

            @Override public void onServiceLost(NsdServiceInfo info) {
                agregarEncontrado(ctx, e, zona,
                        etiqueta + ": servicio retirado — " + info.getServiceName());
            }

            @Override public void onDiscoveryStopped(String serviceType) {}

            @Override public void onStartDiscoveryFailed(String serviceType, int errorCode) {
                agregarEncontrado(ctx, e, zona,
                        etiqueta + ": no se pudo descubrir " + serviceType
                                + " (error " + errorCode + ")");
            }

            @Override public void onStopDiscoveryFailed(String serviceType, int errorCode) {}
        };
    }

    private static void agregarEncontrado(Context ctx, EstadoNsd e, LinearLayout zona, String texto) {
        MAIN.post(() -> {
            if (!e.encontrados.contains(texto)) e.encontrados.add(texto);
            pintarNsd(ctx, e, zona, e.buscando);
        });
    }

    private static void pintarNsd(Context ctx, EstadoNsd e, LinearLayout zona, boolean buscando) {
        zona.removeAllViews();
        if (e.encontrados.isEmpty()) {
            zona.addView(Ui.tarjeta(ctx, Ui.tv(ctx,
                    buscando
                            ? "Escuchando anuncios mDNS… (unos segundos)"
                            : "Ningún servicio de depuración inalámbrica encontrado en esta red. "
                                    + "Comprueba que el otro dispositivo tenga la depuración "
                                    + "inalámbrica activada y esté en la misma Wi-Fi.",
                    13, buscando ? C_ACENTO : C_AVISO, false)));
            return;
        }
        zona.addView(Ui.tv(ctx,
                "Servicios encontrados" + (buscando ? " (buscando…)" : ""), 15, C_EXITO, true));
        zona.addView(Ui.espacio(ctx, 6));
        for (String s : e.encontrados) {
            zona.addView(Ui.tarjeta(ctx, Ui.tv(ctx, s, 13, C_TEXTO, false)));
            zona.addView(Ui.espacio(ctx, 6));
        }
        zona.addView(Ui.tv(ctx,
                "No se ha conectado a ninguno: conectar requiere tu autorización y el "
                        + "código/QR de emparejamiento del otro dispositivo.",
                12, C_TENUE, false));
    }

    private static void detenerNsd(Context ctx, EstadoNsd e, LinearLayout zona, Button btnBuscar) {
        if (e.nsd != null) {
            try {
                if (e.listenerConnect != null) e.nsd.stopServiceDiscovery(e.listenerConnect);
            } catch (Exception ignored) {
                // ya detenido
            }
            try {
                if (e.listenerPairing != null) e.nsd.stopServiceDiscovery(e.listenerPairing);
            } catch (Exception ignored) {
                // ya detenido
            }
        }
        e.listenerConnect = null;
        e.listenerPairing = null;
        boolean estaba = e.buscando;
        e.buscando = false;
        MAIN.post(() -> {
            btnBuscar.setEnabled(true);
            if (estaba) pintarNsd(ctx, e, zona, false);
        });
    }

    // ================================================================== escáner de puertos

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
