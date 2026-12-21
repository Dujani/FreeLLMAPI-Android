/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.ComponentInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.content.pm.Signature;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.net.ssl.HttpsURLConnection;

/**
 * Auditoría local y autorizada.
 *
 * Solo comprueba el propio dispositivo, archivos elegidos por el usuario y
 * objetivos de red/web que el usuario declara propios o autorizados.
 * No inventa CVE: sin una fuente CVE local, lo dice expresamente.
 */
public class Auditoria {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Object LOCK_HALLAZGOS = new Object();
    private static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT;
    private static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;

    // Orden de la referencia 016: Android, iPhone/iOS, Red / Web/API, Linux,
    // Windows / EXE, Código, Nube/IoT / Depuración USB, inalámbrica, USB universal.
    private static final String[] SECCIONES = {
            "Android", "iPhone/iOS", "Red", "Web/API", "Linux", "Windows EXE",
            "Código", "Nube/IoT", "Depuración USB", "Depuración inalámbrica",
            "Conexión USB universal", "Terminal", "Hallazgos", "Plan", "Flujo"
    };

    private static final String[] DESCRIPCIONES = {
            "APK · ADB · Apps",
            "IPA · Entitlements",
            "Escaneo · Puertos",
            "TLS · Cabeceras",
            "ELF · Hash",
            "PE · DLL · Firma",
            "Secretos · SAST",
            "Nube · Firmware · IoT",
            "ADB · Fastboot",
            "Wi-Fi ADB",
            "Todo auditar",
            "Shell segura",
            "CVSS · Reporte",
            "Metodología",
            "Automatización"
    };

    private static final String[] ICONOS = {
            "🤖", "🍎", "🌐", "</>", "🐧", "🪟", "</>", "☁",
            "🔌", "📶", "🔱", ">_", "📄", "📋", "⚙"
    };

    private static final Set<String> PERMISOS_PELIGROSOS = new HashSet<String>(Arrays.asList(
            "android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS",
            "android.permission.GET_ACCOUNTS", "android.permission.READ_CALL_LOG",
            "android.permission.WRITE_CALL_LOG", "android.permission.PROCESS_OUTGOING_CALLS",
            "android.permission.CALL_PHONE", "android.permission.READ_PHONE_STATE",
            "android.permission.READ_PHONE_NUMBERS", "android.permission.ANSWER_PHONE_CALLS",
            "android.permission.ADD_VOICEMAIL", "android.permission.USE_SIP",
            "android.permission.BODY_SENSORS", "android.permission.BODY_SENSORS_BACKGROUND",
            "android.permission.SEND_SMS", "android.permission.RECEIVE_SMS",
            "android.permission.READ_SMS", "android.permission.RECEIVE_WAP_PUSH",
            "android.permission.RECEIVE_MMS", "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO",
            "android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.ACCESS_BACKGROUND_LOCATION", "android.permission.RECORD_AUDIO",
            "android.permission.CAMERA", "android.permission.ACTIVITY_RECOGNITION",
            "android.permission.BLUETOOTH_CONNECT", "android.permission.BLUETOOTH_SCAN",
            "android.permission.BLUETOOTH_ADVERTISE", "android.permission.NEARBY_WIFI_DEVICES",
            "android.permission.POST_NOTIFICATIONS", "android.permission.READ_CALENDAR",
            "android.permission.WRITE_CALENDAR", "android.permission.ACCESS_MEDIA_LOCATION",
            "android.permission.UWB_RANGING", "android.permission.READ_HEALTH_DATA_IN_BACKGROUND"
    ));

    // ------------------------------------------------------------------
    // Pantalla principal
    // ------------------------------------------------------------------

    public static View crear(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        int pad = Ui.dp(c, 14);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout cab = Ui.row(c);
        cab.addView(Omega.icono(c, "</>", Omega.CIAN, 48));
        LinearLayout textos = Ui.col(c);
        textos.setPadding(Ui.dp(c, 12), 0, 0, 0);
        textos.addView(Ui.tv(c, "AUDITORÍA", 23, Tema.texto, true));
        textos.addView(Omega.textoDegradado(c, "PENTESTING", 19));
        textos.addView(Ui.tv(c, "FreeLLMAPI · solo objetivos propios o autorizados", 12, Tema.tenue, false));
        cab.addView(textos, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout escudo3d = Ui.col(c);
        escudo3d.addView(Motor3D.crear(c, 76));
        cab.addView(escudo3d, new LinearLayout.LayoutParams(Ui.dp(c, 92), Ui.dp(c, 84)));
        root.addView(cab);
        root.addView(Ui.espacio(c, 12));

        // 017 Auditoría: rejilla 3x5 exacta de la imagen; cada tile abre
        // el módulo real existente (abrirSeccion). Windows (AD ·
        // Credenciales) no tiene módulo propio: PRÓXIMAMENTE rojo; EXE
        // abre el analizador PE real («Windows EXE»). Depuración USB,
        // inalámbrica y Conexión USB universal conservan el
        // PRÓXIMAMENTE parcial que ya marcaba la rejilla anterior.
        String[][] tilesAud = {
                {"asset_aud_android", "Android", "APK · ADB · Frida", "Android"},
                {"asset_aud_iphone", "iPhone / iOS", "IPA · Jailbreak · Sideload", "iPhone/iOS"},
                {"asset_aud_red", "Red", "Escaneo · Nmap · MITM", "Red"},
                {"asset_aud_web", "Web / API", "XSS · SQLi · Burp", "Web/API"},
                {"asset_aud_linux", "Linux", "Exploits · PrivEsc", "Linux"},
                {"asset_aud_windows", "Windows", "AD · Credenciales", null},
                {"asset_aud_exe", "EXE", "Análisis · Malware", "Windows EXE"},
                {"asset_aud_codigo", "Código", "Revisión · SAST", "Código"},
                {"asset_aud_nube", "Nube / IoT", "AWS · Azure · MQTT", "Nube/IoT"},
                {"asset_aud_dep_usb", "Depuración\nUSB", "ADB · Fastboot", "Depuración USB"},
                {"asset_aud_dep_inalambrica", "Depuración\ninalámbrica", "Wi-Fi ADB · BLE", "Depuración inalámbrica"},
                {"asset_aud_usb_universal", "Conexión USB\nuniversal", "BadUSB · Ducky", "Conexión USB universal"},
                {"asset_aud_hallazgos", "Hallazgos", "CVSS · Reporte", "Hallazgos"},
                {"asset_aud_plan", "Plan", "Metodología", "Plan"},
                {"asset_aud_flujo", "Flujo", "Automatización", "Flujo"}};
        int[] acentosAud = {Tema.exito, Omega.CIAN, Omega.CIAN,
                Omega.VIOLETA, Omega.CIAN, Omega.CIAN,
                Omega.VIOLETA, Omega.VIOLETA, Omega.CIAN,
                Omega.CIAN, Omega.VIOLETA, Omega.CIAN,
                Tema.peligro, Omega.VIOLETA, Omega.VIOLETA};
        for (int f = 0; f < 5; f++) {
            LinearLayout fila = a.filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                final String destino = tilesAud[i][3];
                boolean proxAud = destino == null
                        || "Depuración USB".equals(destino)
                        || "Depuración inalámbrica".equals(destino)
                        || "Conexión USB universal".equals(destino);
                View.OnClickListener accion = destino == null
                        ? v -> Ui.toast(c, "PRÓXIMAMENTE: auditoría Windows "
                                + "AD · Credenciales aún sin módulo propio; "
                                + "el análisis PE real está en EXE")
                        : v -> abrirSeccion(a, destino);
                fila.addView(a.tileClon(tilesAud[i][0], tilesAud[i][1],
                        tilesAud[i][2], acentosAud[i], false, accion,
                        146, 54, proxAud));
            }
            root.addView(fila);
        }
        // Tarjeta ancha de la imagen 017: FreeLLMAPI con estado real
        // del motor (MotorService.estado), sin fingir «Activo».
        boolean motorActivoAud = "ACTIVO".equals(MotorService.estado);
        LinearLayout filaIa = Ui.row(c);
        filaIa.addView(Clon.asset(c, "asset_aud_freellmapi", 48));
        LinearLayout textosIa = Ui.col(c);
        textosIa.setPadding(Ui.dp(c, 12), 0, 0, 0);
        textosIa.addView(Ui.tv(c, "FreeLLMAPI", 16, Tema.texto, true));
        textosIa.addView(Ui.tv(c, motorActivoAud
                ? "IA conectada · Modelos gratuitos"
                : "IA sin conectar · motor " + MotorService.estado,
                12, Tema.tenue, false));
        filaIa.addView(textosIa, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        filaIa.addView(Omega.chipEstado(c, motorActivoAud ? "Activo"
                : MotorService.estado, motorActivoAud));
        filaIa.addView(Ui.tv(c, "  ›", 20, Omega.CIAN, true));
        filaIa.setOnClickListener(v -> a.irA("inicio"));
        root.addView(Ui.tarjeta(c, filaIa));
        root.addView(Ui.espacio(c, 10));

        final EditText buscador = Ui.input(c, "🔍  Buscar herramientas, técnicas, CVE…", false);
        buscador.setSingleLine(true);
        LinearLayout bloqueCategorias = Ui.col(c);
        bloqueCategorias.addView(buscador);
        bloqueCategorias.addView(Ui.espacio(c, 10));

        final LinearLayout grid = Ui.col(c);
        // Filtros presentes y pulsables (filtran la rejilla real)
        LinearLayout filtros = Ui.row(c);
        String[] nombresFiltro = {"▦ Todos", "🤖 Android", "🌐 Red", "◎ Web", "🐧 Linux", "🧠 Terminal"};
        String[] consultas = {"", "android", "red", "web", "linux", "terminal"};
        for (int i = 0; i < nombresFiltro.length; i++) {
            final String q = consultas[i];
            Button f = Ui.btn(c, nombresFiltro[i], i == 0, v -> {
                buscador.setText(q);
                llenarGrid(a, grid, q);
            });
            f.setTextSize(12);
            filtros.addView(f);
        }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(filtros);
        bloqueCategorias.addView(hs);
        bloqueCategorias.addView(Omega.seccion(c, "Categorías de Auditoría", SECCIONES.length + " módulos ›", null));
        bloqueCategorias.addView(grid);
        llenarGrid(a, grid, "");

        buscador.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { }
            public void afterTextChanged(Editable s) {
                llenarGrid(a, grid, s == null ? "" : s.toString());
            }
        });


        bloqueCategorias.addView(tenue(c, resumenHallazgosCorto()));
        bloqueCategorias.addView(tenue(c, "Alcance seguro: antes de escanear se exige autorización. GLOBAL CVE consulta OSV, NVD, CISA KEV, FIRST EPSS, GitHub, CIRCL y EUVD con caché offline; sin evidencia no se inventa CVE."));
        root.addView(a.filaSub("Categorías de Auditoría",
                "Buscar y filtrar los " + SECCIONES.length + " módulos",
                "Auditoría  ›  Categorías", () -> bloqueCategorias));
        return Ui.scroll(c, root);
    }

    private static void llenarGrid(final MainActivity a, LinearLayout grid, String consulta) {
        Context c = a.ctx();
        grid.removeAllViews();
        String q = normalizarBusqueda(consulta);
        List<Integer> visibles = new ArrayList<Integer>();
        for (int i = 0; i < SECCIONES.length; i++) {
            String texto = normalizarBusqueda(SECCIONES[i] + " " + DESCRIPCIONES[i]);
            if (q.length() == 0 || texto.contains(q)) visibles.add(i);
        }
        if (visibles.isEmpty()) {
            grid.addView(tarjetaTexto(c, "Sin resultados", "Ninguna sección coincide con «" + consulta + "»."));
            return;
        }
        for (int base = 0; base < visibles.size(); base += 3) {
            LinearLayout fila = Ui.row(c);
            fila.setGravity(Gravity.TOP);
            for (int col = 0; col < 3; col++) {
                int pos = base + col;
                if (pos >= visibles.size()) {
                    View hueco = new View(c);
                    LinearLayout.LayoutParams lp = Ui.lp(0, 1);
                    lp.weight = 1f;
                    lp.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
                    hueco.setLayoutParams(lp);
                    fila.addView(hueco);
                    continue;
                }
                final int idx = visibles.get(pos);
                LinearLayout contenido = Ui.col(c);
                contenido.setGravity(Gravity.CENTER_HORIZONTAL);
                contenido.addView(Omega.icono(c, ICONOS[idx],
                        idx % 3 == 0 ? Omega.CIAN : (idx % 3 == 1 ? Omega.VIOLETA : Omega.MAGENTA), 50));
                TextView nombre = Ui.uniforme(Ui.tv(c, SECCIONES[idx], 14, Tema.texto, true), 2);
                nombre.setGravity(Gravity.CENTER);
                TextView desc = Ui.uniforme(Ui.tv(c, DESCRIPCIONES[idx], 11, Tema.tenue, false), 2);
                desc.setGravity(Gravity.CENTER);
                contenido.addView(nombre);
                View proxAud = Omega.proximamente(c);
                if (!("Depuración USB".equals(SECCIONES[idx])
                        || "Depuración inalámbrica".equals(SECCIONES[idx])
                        || "Conexión USB universal".equals(SECCIONES[idx]))) {
                    proxAud.setVisibility(View.INVISIBLE);
                }
                contenido.addView(proxAud);
                contenido.addView(desc);
                LinearLayout tarjeta = Ui.tarjeta(c, contenido);
                LinearLayout.LayoutParams lp = Ui.lp(0, WRAP);
                lp.weight = 1f;
                lp.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
                tarjeta.setLayoutParams(lp);
                tarjeta.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, SECCIONES[idx]); }
                });
                fila.addView(tarjeta);
            }
            grid.addView(fila);
        }
    }

    /** Apertura directa por clave (enlace "auditoria:<clave>" / capturas ADB). */
    public static void abrirPublica(MainActivity a, String clave) {
        if (clave == null) return;
        switch (clave) {
            case "Aplicaciones":
                a.mostrar(envolver(a, "Aplicaciones", vistaApps(a)), "Aplicaciones"); break;
            case "EcosistemaAndroid":
                a.mostrar(envolver(a, "Ecosistema Android", vistaEcosistemaAndroid(a)), "Ecosistema Android"); break;
            case "APK":
                a.mostrar(envolver(a, "APK", vistaApk(a)), "APK"); break;
            case "Dispositivo":
                a.mostrar(envolver(a, "Dispositivo", vistaDispositivo(a)), "Dispositivo"); break;
            case "Root":
                abrirEcoClon(a, "Root"); break;
            case "Bootloader":
                abrirEcoClon(a, "Bootloader"); break;
            case "Vulnerabilidades":
                abrirEcoClon(a, "Vulnerabilidades"); break;
            case "CustomROM":
                abrirEcoClon(a, "Custom ROM"); break;
            case "Recovery":
                abrirEcoClon(a, "Recovery"); break;
            case "Firmware":
                abrirEcoClon(a, "Firmware"); break;
            case "Kernel":
                abrirEcoClon(a, "Kernel"); break;
            case "Herramientas":
                abrirEcoClon(a, "Herramientas"); break;
            case "Particiones":
                abrirEcoClon(a, "Particiones"); break;
            case "Sideload":
                abrirEcoClon(a, "Sideload"); break;
            case "Archivos":
                abrirEcoClon(a, "Archivos"); break;
            case "Repositorios":
                abrirEcoClon(a, "Repositorios"); break;
            case "Compatibilidad":
                abrirEcoClon(a, "Compatibilidad"); break;
            case "Diagnostico":
                abrirEcoClon(a, "Diagnóstico"); break;
            case "Instalacion":
                abrirEcoClon(a, "Instalación"); break;
            case "Restauracion":
                abrirEcoClon(a, "Restauración"); break;
            case "IA":
                abrirEcoClon(a, "IA"); break;
            case "IPA":
                a.mostrar(envolver(a, "IPA", vistaIpa(a)), "IPA"); break;
            case "Jailbreak":
                abrirJailbreakClon(a); break;
            case "EcosistemaIos":
                a.mostrar(envolver(a, "Ecosistema iOS", vistaEcosistemaIos(a)), "Ecosistema iOS"); break;
            case "VulnerabilidadesIos":
                abrirVulnerabilidadesIosClon(a); break;
            case "FirmwareIpsw":
                abrirFirmwareIpswClon(a); break;
            case "HerramientasIos":
                abrirHerramientasIosClon(a); break;
            case "RepositoriosIos":
                abrirRepositoriosIosClon(a); break;
            case "CompatibilidadIos":
                abrirCompatibilidadIosClon(a); break;
            case "DiagnosticoIos":
                abrirDiagnosticoIosClon(a); break;
            case "InstalacionIos":
                abrirInstalacionIosClon(a); break;
            case "RestauracionIos":
                abrirRestauracionIosClon(a); break;
            case "FirmaAppsIos":
                abrirFirmaAppsIosClon(a); break;
            default:
                abrirSeccion(a, clave); break;
        }
    }

    private static void abrirSeccion(MainActivity a, String seccion) {
        // Diseño editable por módulo de Auditoría sobre el global/ruta.
        Tema.cargar(a.ctx());
        Diseno.aplicarApartado("auditoria");
        Diseno.aplicarApartado("auditoria:" + seccion);
        if ("Android".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaAndroid(a)), seccion);
        } else if ("Red".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaRed(a)), seccion);
        } else if ("Web/API".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaWeb(a)), seccion);
        } else if ("iPhone/iOS".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaIos(a)), seccion);
        } else if ("Linux".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaArchivo(a, "linux", seccion,
                    "Analiza un binario o archivo Linux elegido por ti: tipo real por cabecera, ELF, hash, bibliotecas y secretos enmascarados. No lo ejecuta.")), seccion);
        } else if ("Windows EXE".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaArchivo(a, "windows", seccion,
                    "Analiza un EXE/DLL elegido por ti: cabecera PE, secciones, DLL referenciadas, tabla de firma y hash. No lo ejecuta.")), seccion);
        } else if ("Código".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaArchivo(a, "codigo", seccion,
                    "Revisa un archivo de código o manifiesto elegido por ti: secretos enmascarados, dependencias y patrones de riesgo.")), seccion);
        } else if ("Nube/IoT".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaArchivo(a, "nube", seccion,
                    "Revisa configuración, firmware o archivo IoT elegido por ti: claves enmascaradas, endpoints, indicadores de nube y ajustes inseguros.")), seccion);
        } else if ("Depuración USB".equals(seccion)) {
            a.mostrar(envolverSinScroll(a, seccion, vistaDepuracionUsb(a)), seccion);
        } else if ("Depuración inalámbrica".equals(seccion)) {
            a.mostrar(envolverSinScroll(a, seccion, vistaDepuracionInalambrica(a)), seccion);
        } else if ("Conexión USB universal".equals(seccion)) {
            a.mostrar(envolverSinScroll(a, seccion, vistaUsbUniversal(a)), seccion);
        } else if ("Terminal".equals(seccion)) {
            a.mostrar(envolverSinScroll(a, seccion, vistaTerminal(a)), seccion);
        } else if ("Hallazgos".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaHallazgos(a)), seccion);
        } else if ("Plan".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaPlan(a)), seccion);
        } else if ("Flujo".equals(seccion)) {
            a.mostrar(envolver(a, seccion, vistaFlujo(a)), seccion);
        } else {
            a.mostrar(crear(a), "Auditoría");
        }
    }

    // ------------------------------------------------------------------
    // Hallazgos: registro persistente compartido
    // ------------------------------------------------------------------

    /** Registra un hallazgo real. Deduplica por título + evidencia. */
    public static void registrarHallazgo(String severidad, String titulo, String evidencia,
                                         String correccion, String origen) {
        synchronized (LOCK_HALLAZGOS) {
            try {
                JSONArray arr = Prefs.getArr(Prefs.K_HALLAZGOS);
                if (arr == null) arr = new JSONArray();
                String t = seguro(titulo);
                String e = truncar(seguro(evidencia), 2000);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null && t.equals(o.optString("titulo")) && e.equals(o.optString("evidencia"))) {
                        return;
                    }
                }
                JSONObject o = new JSONObject();
                o.put("fecha", fechaAhora());
                o.put("severidad", normalizarSeveridad(severidad));
                o.put("titulo", t);
                o.put("evidencia", e);
                o.put("correccion", truncar(seguro(correccion), 2000));
                o.put("origen", seguro(origen));
                arr.put(o);
                if (arr.length() > 500) {
                    JSONArray recortado = new JSONArray();
                    for (int i = arr.length() - 500; i < arr.length(); i++) recortado.put(arr.opt(i));
                    arr = recortado;
                }
                Prefs.putArr(Prefs.K_HALLAZGOS, arr);
            } catch (Exception ex) {
                // Un fallo al guardar no debe tumbar la auditoría en curso.
            }
        }
    }

    private static JSONArray hallazgosGuardados() {
        try {
            JSONArray arr = Prefs.getArr(Prefs.K_HALLAZGOS);
            return arr == null ? new JSONArray() : arr;
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static String normalizarSeveridad(String s) {
        String v = normalizarBusqueda(seguro(s));
        if (v.contains("crit")) return "Crítica";
        if (v.contains("alta") || v.contains("alto")) return "Alta";
        if (v.contains("media") || v.contains("medio")) return "Media";
        return "Baja";
    }

    private static int colorSeveridad(String severidad) {
        String s = normalizarSeveridad(severidad);
        if ("Crítica".equals(s)) return Color.rgb(211, 47, 47);   // rojo
        if ("Alta".equals(s)) return Color.rgb(245, 124, 0);      // naranja
        if ("Media".equals(s)) return Color.rgb(249, 168, 37);    // amarillo
        return Color.rgb(56, 142, 60);                            // verde
    }

    private static String resumenHallazgosCorto() {
        JSONArray arr = hallazgosGuardados();
        int[] n = contarSeveridades(arr);
        return "Hallazgos guardados: " + arr.length()
                + "  ·  Crítica " + n[0] + "  ·  Alta " + n[1]
                + "  ·  Media " + n[2] + "  ·  Baja " + n[3];
    }

    private static int[] contarSeveridades(JSONArray arr) {
        int[] n = new int[4];
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String s = normalizarSeveridad(o.optString("severidad"));
            if ("Crítica".equals(s)) n[0]++;
            else if ("Alta".equals(s)) n[1]++;
            else if ("Media".equals(s)) n[2]++;
            else n[3]++;
        }
        return n;
    }

    // ------------------------------------------------------------------
    // Utilidades de interfaz
    // ------------------------------------------------------------------

    private static View envolver(final MainActivity a, String titulo, View contenido) {
        return envolverConVolver(a, titulo, contenido, new Runnable() {
            public void run() { a.mostrar(crear(a), "Auditoría"); }
        }, true);
    }

    private static View envolverSinScroll(final MainActivity a, String titulo, View contenido) {
        return envolverConVolver(a, titulo, contenido, new Runnable() {
            public void run() { a.mostrar(crear(a), "Auditoría"); }
        }, false);
    }

    private static View envolverConVolver(MainActivity a, String titulo, View contenido,
                                          final Runnable volver, boolean conScroll) {
        return envolverConVolver(a, titulo, contenido, volver, conScroll,
                "← Volver a Auditoría");
    }

    private static View envolverConVolver(MainActivity a, String titulo, View contenido,
                                          final Runnable volver, boolean conScroll,
                                          String etiquetaVolver) {
        Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        int pad = Ui.dp(c, 16);
        root.setPadding(pad, pad, pad, pad);
        Button atras = Ui.btn(c, etiquetaVolver, new View.OnClickListener() {
            public void onClick(View v) { volver.run(); }
        });
        atras.setLayoutParams(Ui.lp(WRAP, WRAP));
        root.addView(atras);
        root.addView(Ui.espacio(c, 8));
        // Las vistas reconstruidas ya llevan su cabecera grande con degradado.
        if (!titulo.equals("Android") && !titulo.equals("Red") && !titulo.equals("Web/API")
                && !titulo.equals("iPhone/iOS") && !titulo.equals("Linux")
                && !titulo.equals("Windows EXE") && !titulo.equals("Código")
                && !titulo.equals("Nube/IoT") && !titulo.equals("Depuración USB")
                && !titulo.equals("Depuración inalámbrica")
                && !titulo.equals("Conexión USB universal") && !titulo.equals("Hallazgos")
                && !titulo.equals("Plan") && !titulo.equals("Flujo")
                && !titulo.equals("Aplicaciones") && !titulo.equals("APK")
                && !titulo.equals("Ecosistema Android") && !titulo.equals("Ecosistema iOS")
                && !titulo.equals("Root") && !titulo.equals("Bootloader")
                && !titulo.equals("Vulnerabilidades") && !titulo.equals("Custom ROM")
                && !titulo.equals("Firmware IPSW") && !titulo.equals("Herramientas iOS")
                && !titulo.equals("Repositorios iOS")
                && !titulo.equals("Compatibilidad iOS")
                && !titulo.equals("Diagnóstico iOS")
                && !titulo.equals("Instalación iOS")
                && !titulo.equals("Restauración iOS")
                && !titulo.equals("Firma de apps")) {
            root.addView(titulo(c, titulo));
        }
        if ("Depuración USB".equals(titulo) || "Depuración inalámbrica".equals(titulo)) {
            root.addView(Omega.avisoProximamente(c,
                    "ADB real aún no conectado: falta cliente ADB dentro de la app y autorización del otro aparato. El descubrimiento/descriptores sí funcionan."));
        } else if ("Conexión USB universal".equals(titulo)) {
            root.addView(Omega.avisoProximamente(c,
                    "USB universal completo aún no: falta lectura USB host completa y permisos OTG. Descriptores y auditoría de este dispositivo sí funcionan."));
        } else if (!"Hallazgos".equals(titulo) && !"Plan".equals(titulo)
                && !"Flujo".equals(titulo) && !"Terminal".equals(titulo)) {
            root.addView(Ui.tarjeta(c, Ui.tv(c,
                    "GLOBAL CVE activo: OSV · NVD · CISA KEV · FIRST EPSS · GitHub Advisory · CIRCL · EUVD, con caché offline y semáforo por hallazgo en Hallazgos.", 13, Tema.tenue, false)));
        }
        root.addView(Ui.espacio(c, 8));
        if (conScroll) {
            root.addView(contenido);
            return Ui.scroll(c, root);
        }
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, 0);
        lp.weight = 1f;
        contenido.setLayoutParams(lp);
        root.addView(contenido);
        return root;
    }

    private static TextView titulo(Context c, String texto) {
        return Ui.tv(c, texto, 22, Tema.texto, true);
    }

    private static TextView subtitulo(Context c, String texto) {
        TextView t = Ui.tv(c, texto, 17, Tema.texto, true);
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
        lp.setMargins(0, Ui.dp(c, 14), 0, Ui.dp(c, 6));
        t.setLayoutParams(lp);
        return t;
    }

    private static TextView texto(Context c, String s) {
        return Ui.tv(c, s, 14, Tema.texto, false);
    }

    private static TextView tenue(Context c, String s) {
        return Ui.tv(c, s, 13, Tema.tenue, false);
    }

    private static LinearLayout tarjetaTexto(Context c, String titulo, String cuerpo) {
        LinearLayout t = Ui.tarjeta(c,
                Ui.tv(c, titulo, 15, Tema.texto, true),
                Ui.tv(c, cuerpo, 13, Tema.tenue, false));
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
        lp.setMargins(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        t.setLayoutParams(lp);
        return t;
    }

    private static LinearLayout tarjetaTextoProximamente(Context c, String titulo, String cuerpo) {
        LinearLayout t = Ui.tarjeta(c,
                Ui.tv(c, titulo, 15, Tema.texto, true),
                Omega.proximamente(c),
                Ui.tv(c, cuerpo, 13, Tema.tenue, false));
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
        lp.setMargins(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        t.setLayoutParams(lp);
        return t;
    }

    private static View botonProximamente(Context c, String texto, View.OnClickListener listener) {
        View b = Ui.btnProximamente(c, texto, true, listener);
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
        lp.setMargins(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        b.setLayoutParams(lp);
        return b;
    }

    private static View botonFilaProximamente(Context c, String texto, View.OnClickListener listener) {
        View b = Ui.btnProximamente(c, texto, false, listener);
        LinearLayout.LayoutParams lp = Ui.lp(0, WRAP);
        lp.weight = 1f;
        lp.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        b.setLayoutParams(lp);
        return b;
    }

    private static Button boton(Context c, String texto, View.OnClickListener listener) {
        Button b = Ui.btn(c, texto, listener);
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
        lp.setMargins(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        b.setLayoutParams(lp);
        return b;
    }

    private static Button botonFila(Context c, String texto, View.OnClickListener listener) {
        Button b = Ui.btn(c, texto, listener);
        LinearLayout.LayoutParams lp = Ui.lp(0, WRAP);
        lp.weight = 1f;
        lp.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        b.setLayoutParams(lp);
        return b;
    }

    // ------------------------------------------------------------------
    // Organización OMEGA 300 (cabeceras, módulos, filas) — solo presentación
    // ------------------------------------------------------------------

    /** Cabecera grande: icono hexagonal + título + título degradado + subtítulo + chip. */
    private static View cabecera(Context c, String icono, String titulo1, String titulo2,
                                 String subtitulo, String chip, boolean chipActivo) {
        LinearLayout fila = Ui.row(c);
        fila.setGravity(Gravity.TOP);
        fila.addView(Omega.icono(c, icono, Omega.CIAN, 46));
        LinearLayout textos = Ui.col(c);
        textos.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 8), 0);
        textos.addView(Ui.tv(c, titulo1, 29, Tema.texto, true));
        if (titulo2 != null && titulo2.length() > 0) {
            textos.addView(Omega.textoDegradado(c, titulo2, 25));
        }
        textos.addView(Ui.tv(c, subtitulo, 13, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
        if (chip != null && chip.length() > 0) fila.addView(Omega.chipEstado(c, chip, chipActivo));
        LinearLayout col = Ui.col(c);
        col.addView(fila);
        col.addView(Ui.espacio(c, 10));
        return col;
    }

    /** Fila etiqueta → valor real (o «no identificado/no comprobable»). */
    private static View filaDato(Context c, String etiqueta, String valorTexto) {
        LinearLayout fila = Ui.row(c);
        fila.setGravity(Gravity.TOP);
        TextView e = Ui.tv(c, etiqueta, 13, Tema.tenue, false);
        fila.addView(e, new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView v = Ui.tv(c, valorTexto, 13, Tema.texto, true);
        v.setGravity(Gravity.END);
        v.setTextIsSelectable(true);
        fila.addView(v, new LinearLayout.LayoutParams(0, WRAP, 1.4f));
        fila.setPadding(0, Ui.dp(c, 5), 0, Ui.dp(c, 5));
        return fila;
    }

    /** Tarjeta de identificación/resumen con filas de datos. */
    private static LinearLayout tarjetaDatos(Context c, String titulo, String desc,
                                             String chip, boolean chipActivo, String[][] datos) {
        LinearLayout col = Ui.col(c);
        LinearLayout cab = Ui.row(c);
        LinearLayout textos = Ui.col(c);
        textos.addView(Ui.tv(c, titulo, 17, Tema.texto, true));
        if (desc != null && desc.length() > 0) textos.addView(Ui.tv(c, desc, 12, Tema.tenue, false));
        cab.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
        if (chip != null && chip.length() > 0) cab.addView(Omega.chipEstado(c, chip, chipActivo));
        col.addView(cab);
        for (String[] d : datos) col.addView(filaDato(c, d[0], d[1]));
        LinearLayout t = Ui.tarjeta(c, col);
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
        lp.setMargins(0, Ui.dp(c, 5), 0, Ui.dp(c, 5));
        t.setLayoutParams(lp);
        return t;
    }

    /** Fila semáforo: punto de color + título + descripción + estado. Pulsable si hay listener. */
    private static View filaSemaforo(Context c, int color, String titulo, String desc,
                                     String estado, View.OnClickListener l) {
        LinearLayout fila = Ui.row(c);
        fila.setGravity(Gravity.TOP);
        fila.addView(Ui.tv(c, "●", 15, color, true));
        LinearLayout textos = Ui.col(c);
        textos.setPadding(Ui.dp(c, 8), 0, Ui.dp(c, 8), 0);
        textos.addView(Ui.tv(c, titulo, 14, Tema.texto, true));
        if (desc != null && desc.length() > 0) textos.addView(Ui.tv(c, desc, 12, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
        if (estado != null && estado.length() > 0) {
            TextView e = Ui.tv(c, estado, 12, color, true);
            e.setGravity(Gravity.END);
            fila.addView(e);
        }
        fila.setPadding(Ui.dp(c, 4), Ui.dp(c, 6), Ui.dp(c, 4), Ui.dp(c, 6));
        if (l != null) fila.setOnClickListener(l);
        return fila;
    }

    /**
     * Rejilla de módulos 2-3 columnas: icono + nombre (+PRÓXIMAMENTE debajo si
     * pendiente) + descripción + estado. Cada tarjeta es pulsable.
     * items[i] = {icono, nombre, descripción, estado, "prox"|""}
     */
    private static LinearLayout modulos(Context c, int columnas, String[][] items,
                                        View.OnClickListener[] listeners) {
        LinearLayout grid = Ui.col(c);
        for (int base = 0; base < items.length; base += columnas) {
            LinearLayout fila = Ui.row(c);
            fila.setGravity(Gravity.TOP);
            for (int col = 0; col < columnas; col++) {
                int pos = base + col;
                LinearLayout.LayoutParams lp = Ui.lp(0, WRAP);
                lp.weight = 1f;
                lp.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
                if (pos >= items.length) {
                    View hueco = new View(c);
                    hueco.setLayoutParams(lp);
                    fila.addView(hueco);
                    continue;
                }
                String[] it = items[pos];
                LinearLayout contenido = Ui.col(c);
                contenido.addView(Omega.icono(c, it[0],
                        pos % 3 == 0 ? Omega.CIAN : (pos % 3 == 1 ? Omega.VIOLETA : Omega.MAGENTA), 50));
                contenido.addView(Ui.uniforme(Ui.tv(c, it[1], 14, Tema.texto, true), 2));
                View p = Omega.proximamente(c);
                if (!(it.length > 4 && "prox".equals(it[4]))) p.setVisibility(View.INVISIBLE);
                contenido.addView(p);
                contenido.addView(Ui.uniforme(Ui.tv(c, it[2], 11, Tema.tenue, false), 2));
                TextView estadoMod = Ui.uniforme(Ui.tv(c,
                        it.length > 3 ? it[3] : "", 11, Omega.CIAN, true), 1);
                if (!(it.length > 3 && it[3].length() > 0)) estadoMod.setVisibility(View.INVISIBLE);
                contenido.addView(estadoMod);
                LinearLayout tarjeta = Ui.tarjeta(c, contenido);
                tarjeta.setLayoutParams(lp);
                if (listeners != null && pos < listeners.length && listeners[pos] != null) {
                    tarjeta.setOnClickListener(listeners[pos]);
                }
                fila.addView(tarjeta);
            }
            grid.addView(fila);
        }
        return grid;
    }

    /** Fila de cifras (valor grande + etiqueta), como las tarjetas de resumen. */
    private static LinearLayout estadisticas(Context c, String[][] datos) {
        LinearLayout fila = Ui.row(c);
        fila.setGravity(Gravity.TOP);
        for (String[] d : datos) {
            LinearLayout col = Ui.col(c);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView v = Ui.tv(c, d[0], 20, Tema.texto, true);
            v.setGravity(Gravity.CENTER);
            col.addView(v);
            TextView e = Ui.uniforme(Ui.tv(c, d[1], 11, Tema.tenue, false), 2);
            e.setGravity(Gravity.CENTER);
            col.addView(e);
            LinearLayout tarjeta = Ui.tarjeta(c, col);
            LinearLayout.LayoutParams lp = Ui.lp(0, WRAP);
            lp.weight = 1f;
            lp.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
            tarjeta.setLayoutParams(lp);
            fila.addView(tarjeta);
        }
        return fila;
    }

    /** Chips/filtros pulsables en fila desplazable. */
    private static View chipsFiltro(Context c, String[] nombres,
                                    final View.OnClickListener[] listeners) {
        LinearLayout fila = Ui.row(c);
        for (int i = 0; i < nombres.length; i++) {
            Button b = Ui.btn(c, nombres[i], i == 0,
                    listeners != null && i < listeners.length ? listeners[i] : null);
            b.setTextSize(12);
            fila.addView(b);
        }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(fila);
        return hs;
    }

    /** Acción pendiente: confirmación con el motivo, sin ejecutar nada fingido. */
    private static View.OnClickListener accionProximamente(final Context c, final String nombre,
                                                           final String motivo) {
        return new View.OnClickListener() {
            public void onClick(View v) {
                confirmar(c, nombre, "PRÓXIMAMENTE\n\n" + motivo
                        + "\n\nNo se ejecutará nada.", new Runnable() {
                    public void run() {
                        Ui.toast(c, "PRÓXIMAMENTE: " + motivo);
                    }
                });
            }
        };
    }

    /**
     * Tarjeta CVE existente, misma estructura visual: ahora con GLOBAL CVE
     * real (fuentes públicas + caché offline + semáforo en Hallazgos).
     */
    private static LinearLayout tarjetaCve(final Context c, String contexto) {
        LinearLayout col = Ui.col(c);
        LinearLayout cab = Ui.row(c);
        cab.addView(Omega.icono(c, "⚠", Omega.MAGENTA, 40));
        LinearLayout textos = Ui.col(c);
        textos.setPadding(Ui.dp(c, 10), 0, 0, 0);
        textos.addView(Ui.tv(c, "Vulnerabilidades CVE", 16, Tema.texto, true));
        textos.addView(Ui.tv(c, "Evidencia y exposición", 12, Tema.tenue, false));
        cab.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
        int enCache = 0;
        String ultima = "";
        try {
            enCache = CveDb.get(c).contar();
            String u = CveDb.get(c).getSync("ultima_sync", "");
            if (!u.isEmpty()) ultima = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT)
                    .format(new Date(Long.parseLong(u)));
        } catch (Exception ignored) { }
        cab.addView(Omega.chipEstado(c, enCache > 0 ? "GLOBAL CVE · " + enCache + " en caché" : "GLOBAL CVE", true));
        col.addView(cab);
        final TextView estado = Ui.tv(c, contexto + " Fuentes reales: OSV, NVD, CISA KEV, "
                + "FIRST EPSS, GitHub Advisory, CIRCL y EUVD. Caché offline: " + enCache
                + " registros" + (ultima.isEmpty() ? " · sin sincronizar aún" : " · última sincronización " + ultima)
                + ". Cada hallazgo muestra su semáforo y CVE en Hallazgos; sin producto/versión "
                + "confirmados queda POTENTIAL/UNKNOWN, nunca inventado.", 13, Tema.tenue, false);
        col.addView(estado);
        LinearLayout fila = Ui.row(c);
        fila.addView(botonFila(c, "↻ Sincronizar CVE", new View.OnClickListener() {
            public void onClick(View v) {
                estado.setText("Sincronizando GLOBAL CVE (KEV + hallazgos)…");
                new Thread(new Runnable() {
                    public void run() {
                        java.util.Set<String> cves = new java.util.LinkedHashSet<String>();
                        JSONArray arr = hallazgosGuardados();
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            if (o == null) continue;
                            for (String id : CveCore.extraerIdentificadores(
                                    o.optString("titulo") + " " + o.optString("evidencia")))
                                if (id.startsWith("CVE-")) cves.add(id);
                        }
                        final CveSync.Resultado r = CveSync.sincronizar(c, cves);
                        // Evaluar hallazgos para poblar semáforos offline
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            if (o != null) CveSync.evaluarHallazgo(c, o.optString("titulo"),
                                    o.optString("evidencia"), o.optString("origen"));
                        }
                        MAIN.post(new Runnable() {
                            public void run() {
                                estado.setText(r.texto() + "\nCaché offline: "
                                        + CveDb.get(c).contar() + " registros. Semáforos actualizados en Hallazgos.");
                            }
                        });
                    }
                }).start();
            }
        }));
        fila.addView(botonFila(c, "Fuentes CVE", new View.OnClickListener() {
            public void onClick(View v) {
                StringBuilder sb = new StringBuilder();
                for (CveCore.Fuente f : CveCore.catalogoFuentes()) {
                    sb.append(f.integrada ? "● INTEGRADA " : "○ " + f.clase.name() + " ")
                      .append(f.nombre).append("\n  ").append(f.url).append("\n");
                }
                confirmar(c, "Fuentes GLOBAL CVE", sb.toString(), new Runnable() {
                    public void run() { copiar(c, sb.toString()); }
                });
            }
        }));
        col.addView(fila);
        LinearLayout t = Ui.tarjeta(c, col);
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
        lp.setMargins(0, Ui.dp(c, 5), 0, Ui.dp(c, 5));
        t.setLayoutParams(lp);
        return t;
    }

    /** Hallazgos guardados cuyo origen contiene el texto (datos reales). */
    private static List<JSONObject> hallazgosDeOrigen(String fragmento) {
        List<JSONObject> lista = new ArrayList<JSONObject>();
        JSONArray arr = hallazgosGuardados();
        String f = normalizarBusqueda(fragmento);
        for (int i = arr.length() - 1; i >= 0; i--) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && normalizarBusqueda(o.optString("origen")).contains(f)) lista.add(o);
        }
        return lista;
    }

    /** Filas semáforo con los hallazgos reales de un origen (máx. indicados). */
    private static void anadirHallazgosOrigen(final MainActivity a, LinearLayout col,
                                              String fragmento, int maximo) {
        Context c = a.ctx();
        List<JSONObject> lista = hallazgosDeOrigen(fragmento);
        if (lista.isEmpty()) {
            col.addView(filaSemaforo(c, Tema.tenue, "Sin hallazgos guardados de este origen",
                    "Ejecuta la auditoría correspondiente y lo encontrado quedará aquí.",
                    "—", null));
            return;
        }
        for (int i = 0; i < lista.size() && i < maximo; i++) {
            JSONObject o = lista.get(i);
            String sev = normalizarSeveridad(o.optString("severidad"));
            col.addView(filaSemaforo(c, colorSeveridad(sev), o.optString("titulo"),
                    truncar(o.optString("evidencia"), 140),
                    sev.toUpperCase(Locale.ROOT), null));
        }
    }

    /** Dispositivos USB que UsbManager ve ahora mismo (datos reales). */
    private static List<UsbDevice> dispositivosUsb(Context c) {
        List<UsbDevice> lista = new ArrayList<UsbDevice>();
        try {
            UsbManager um = (UsbManager) c.getSystemService(Context.USB_SERVICE);
            if (um != null && um.getDeviceList() != null) lista.addAll(um.getDeviceList().values());
        } catch (Exception ignored) { }
        return lista;
    }

    private static TextView resultado(Context c, String inicial) {
        TextView t = Ui.tv(c, inicial, 13, Tema.texto, false);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
        lp.setMargins(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
        t.setLayoutParams(lp);
        return t;
    }

    private static CheckBox checkAutorizacion(Context c, String texto) {
        CheckBox ch = Ui.check(c, texto, false);
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
        lp.setMargins(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        ch.setLayoutParams(lp);
        return ch;
    }

    private static boolean exigirAutorizacion(Context c, CheckBox ch) {
        if (ch != null && ch.isChecked()) return true;
        Ui.toast(c, "Marca primero la autorización: solo objetivos propios o autorizados.");
        return false;
    }

    private static Button botonCopiar(final Context c, final TextView fuente, String etiqueta) {
        return boton(c, etiqueta, new View.OnClickListener() {
            public void onClick(View v) {
                copiar(c, fuente.getText() == null ? "" : fuente.getText().toString());
            }
        });
    }

    private static void copiar(Context c, String texto) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Auditoría", texto == null ? "" : texto));
                Ui.toast(c, "Copiado al portapapeles.");
            } else {
                Ui.toast(c, "Portapapeles no disponible.");
            }
        } catch (Exception e) {
            Ui.toast(c, "No se pudo copiar: " + mensajeError(e));
        }
    }

    private static void confirmar(Context c, String titulo, String mensaje, final Runnable accion) {
        Ui.dialogo(c)
                .setTitle(titulo)
                .setMessage(mensaje)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Continuar", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) { accion.run(); }
                })
                .show();
    }

    private static void ui(Runnable r) { MAIN.post(r); }

    private static void enHilo(Runnable r) {
        Thread t = new Thread(r, "auditoria");
        t.setDaemon(true);
        t.start();
    }

    private static void ponerTexto(final TextView destino, final String s) {
        ui(new Runnable() {
            public void run() { destino.setText(s); }
        });
    }

    private static void anexarTexto(final TextView destino, final String s) {
        ui(new Runnable() {
            public void run() {
                CharSequence actual = destino.getText();
                destino.setText((actual == null ? "" : actual.toString()) + s);
            }
        });
    }

    // ------------------------------------------------------------------
    // Utilidades generales
    // ------------------------------------------------------------------

    private static String seguro(String s) { return s == null ? "" : s; }

    private static String valor(String s) {
        return s == null || s.trim().length() == 0 ? "no consta" : s;
    }

    private static String truncar(String s, int max) {
        if (s == null) return "";
        if (s.length() <= max) return s;
        return s.substring(0, max) + "… [recortado, " + s.length() + " caracteres en total]";
    }

    private static String mensajeError(Throwable e) {
        if (e == null) return "error desconocido";
        String m = e.getMessage();
        return e.getClass().getSimpleName() + (m == null || m.length() == 0 ? "" : ": " + m);
    }

    private static String fechaAhora() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date());
    }

    private static String fechaDe(long millis) {
        if (millis <= 0) return "no consta";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date(millis));
    }

    private static String tamanoLegible(long bytes) {
        if (bytes < 0) return "no consta";
        if (bytes < 1024) return bytes + " B";
        double v = bytes;
        String[] u = {"KB", "MB", "GB", "TB"};
        int i = -1;
        while (v >= 1024 && i < u.length - 1) { v /= 1024.0; i++; }
        return String.format(Locale.ROOT, "%.2f %s (%d bytes)", v, u[i], bytes);
    }

    private static String normalizarBusqueda(String s) {
        String v = seguro(s).toLowerCase(Locale.ROOT);
        try {
            v = Normalizer.normalize(v, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        } catch (Exception ignored) { }
        return v.trim();
    }

    private static String unir(List<String> partes, String separador) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < partes.size(); i++) {
            if (i > 0) sb.append(separador);
            sb.append(partes.get(i));
        }
        return sb.toString();
    }

    private static String hex(byte[] datos) {
        StringBuilder sb = new StringBuilder();
        for (byte b : datos) sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        return sb.toString();
    }

    private static String sha256(byte[] datos) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(datos));
        } catch (Exception e) {
            return "no calculable: " + mensajeError(e);
        }
    }

    // ------------------------------------------------------------------
    // Android
    // ------------------------------------------------------------------


    /** 027 Android / 028 iPhone-iOS clonadas: migas + título + rejilla 3x3
     *  exacta de la imagen (assets recortados, orden exacto). Cada tile
     *  abre el módulo real existente; sin capacidad real lleva
     *  PRÓXIMAMENTE rojo bajo el nombre. El resto de la vista (módulos
     *  reales) se conserva debajo, nada perdido. */
    private static View cabeceraRejilla(final MainActivity a, String titulo,
            String[][] tiles, View.OnClickListener[] acciones) {
        return cabeceraRejillaMigas(a, "Más  ›  Auditoría  ›  " + titulo,
                titulo, tiles, acciones);
    }

    /** 041-044: migas Más › Auditoría › Android › título, rejilla 3x4. */
    private static View cabeceraRejillaAndroid(final MainActivity a, String titulo,
            String[][] tiles, View.OnClickListener[] acciones) {
        return cabeceraRejillaMigas(a,
                "Más  ›  Auditoría  ›  Android  ›  " + titulo,
                titulo, tiles, acciones);
    }

    private static View cabeceraRejillaMigas(final MainActivity a, String migasTexto,
            String titulo, String[][] tiles, View.OnClickListener[] acciones) {
        Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        TextView migas = Ui.tv(c, migasTexto, 13, Omega.CIAN, true);
        migas.setPadding(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 2));
        col.addView(migas);
        TextView t = Ui.tv(c, titulo, 30, Tema.texto, true);
        t.setPadding(Ui.dp(c, 4), 0, Ui.dp(c, 4), Ui.dp(c, 6));
        col.addView(t);
        int[] acentos = {Clon.CIAN, Clon.VIOLETA, Clon.AZUL};
        boolean conSub = false;
        for (String[] tile : tiles) if (tile.length > 3 && tile[3] != null) conSub = true;
        for (int f = 0; f < tiles.length / 3; f++) {
            LinearLayout fila = a.filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                fila.addView(a.tileClon(tiles[i][0], tiles[i][1],
                        tiles[i].length > 3 ? tiles[i][3] : null,
                        acentos[colI], false, acciones[i], conSub ? 214 : 196, 96,
                        tiles[i][2].equals("prox")));
            }
            col.addView(fila);
        }
        return col;
    }


    /** 033-036 clonadas: lista de filas exacta de la imagen (asset
     *  recortado, nombre, subtítulo, flecha) + botón grande degradado.
     *  Sin capacidad real: PRÓXIMAMENTE rojo bajo el nombre y motivo
     *  al pulsar. Los módulos reales se conservan debajo. */
    private static View filaClonLista(Context c, String asset, String nombre,
            String sub, boolean prox, String derecha,
            View.OnClickListener accion) {
        LinearLayout fila = Ui.row(c);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setBackground(Clon.cristal(c, Clon.CIAN, 18f, false));
        fila.setPadding(Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 12), Ui.dp(c, 8));
        if (Clon.hayAsset(c, asset)) fila.addView(Clon.asset(c, asset, 64));
        LinearLayout textos = Ui.col(c);
        textos.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 8), 0);
        textos.addView(Ui.tv(c, nombre, 17, Tema.texto, true));
        if (prox) {
            TextView p = Omega.proximamente(c);
            p.setGravity(Gravity.START);
            textos.addView(p);
        }
        if (sub != null) textos.addView(Ui.tv(c, sub, 12, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
        fila.addView(Ui.tv(c, derecha != null ? derecha : "›", 18,
                derecha != null ? Tema.exito : Omega.CIAN, true));
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, Ui.dp(c, prox ? 104 : 92));
        lp.setMargins(Ui.dp(c, 2), Ui.dp(c, 5), Ui.dp(c, 2), Ui.dp(c, 5));
        fila.setLayoutParams(lp);
        fila.setOnClickListener(accion);
        Clon.animarPresion(fila);
        return fila;
    }

    private static View botonGrandeClon(Context c, String texto,
            View.OnClickListener accion) {
        return botonGrandeClon(c, texto, null, accion);
    }

    private static View botonGrandeClon(Context c, String texto,
            String asset, View.OnClickListener accion) {
        Button b = Ui.btn(c, texto, true, accion);
        if (asset != null && Clon.hayAsset(c, asset)) {
            int id = c.getResources().getIdentifier(asset, "drawable",
                    c.getPackageName());
            if (id != 0) {
                android.graphics.drawable.Drawable d = c.getDrawable(id);
                if (d != null) {
                    int tam = Ui.dp(c, 28);
                    d.setBounds(0, 0, tam, tam);
                    b.setCompoundDrawables(d, null, null, null);
                    b.setCompoundDrawablePadding(Ui.dp(c, 10));
                }
            }
        }
        b.setTextSize(17);
        b.setBackground(Clon.botonRelleno(c, Clon.CIAN, Clon.VIOLETA, 18f));
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, Ui.dp(c, 64));
        lp.setMargins(Ui.dp(c, 2), Ui.dp(c, 10), Ui.dp(c, 2), Ui.dp(c, 10));
        b.setLayoutParams(lp);
        Clon.animarPresion(b);
        return b;
    }

    private static LinearLayout tituloClon(Context c, String titulo,
            String subtitulo) {
        LinearLayout col = Ui.col(c);
        TextView migas = Ui.tv(c, "Más  ›  Auditoría  ›  " + titulo, 13,
                Omega.CIAN, true);
        migas.setPadding(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 2));
        col.addView(migas);
        TextView t = Ui.tv(c, titulo, 30, Tema.texto, true);
        t.setPadding(Ui.dp(c, 4), 0, Ui.dp(c, 4), Ui.dp(c, 2));
        col.addView(t);
        if (subtitulo != null) {
            TextView s = Ui.tv(c, subtitulo, 13, Tema.tenue, false);
            s.setPadding(Ui.dp(c, 4), 0, Ui.dp(c, 4), Ui.dp(c, 8));
            col.addView(s);
        }
        return col;
    }

    private static View cabeceraLista(final MainActivity a, String titulo,
            String subtitulo, String[][] filas,
            View.OnClickListener[] acciones, String botonTexto,
            View.OnClickListener botonAccion) {
        Context c = a.ctx();
        LinearLayout col = tituloClon(c, titulo, subtitulo);
        for (int i = 0; i < filas.length; i++) {
            col.addView(filaClonLista(c, filas[i][0], filas[i][1], filas[i][2],
                    "prox".equals(filas[i][3]),
                    filas[i].length > 4 ? filas[i][4] : null, acciones[i]));
        }
        if (botonTexto != null) col.addView(botonGrandeClon(c, botonTexto, botonAccion));
        return col;
    }

    /** Hero 037-040: asset recortado grande + título/subtítulo/estado real. */
    private static View heroClon(Context c, String asset, String titulo,
            String subtitulo, String estado) {
        LinearLayout fila = Ui.row(c);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setBackground(Clon.cristal(c, Clon.VIOLETA, 20f, false));
        fila.setPadding(Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12));
        if (Clon.hayAsset(c, asset)) fila.addView(Clon.asset(c, asset, 96));
        LinearLayout textos = Ui.col(c);
        textos.setPadding(Ui.dp(c, 14), 0, 0, 0);
        textos.addView(Ui.tv(c, titulo, 24, Tema.texto, true));
        if (subtitulo != null) textos.addView(Ui.tv(c, subtitulo, 13, Tema.tenue, false));
        if (estado != null) textos.addView(Ui.tv(c, estado, 12, Tema.exito, true));
        fila.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
        LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
        lp.setMargins(Ui.dp(c, 2), Ui.dp(c, 6), Ui.dp(c, 2), Ui.dp(c, 6));
        fila.setLayoutParams(lp);
        return fila;
    }

    private static View vistaAndroid(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(cabeceraRejilla(a, "Android", new String[][]{
                {"asset_aand_aplicaciones", "Aplicaciones", ""},
                {"asset_aand_apk", "APK", ""},
                {"asset_aand_ecosistema", "Ecosistema\nAndroid", "prox"},
                {"asset_aand_dispositivo", "Dispositivo", ""},
                {"asset_aand_permisos", "Permisos", ""},
                {"asset_aand_vulnerabilidades", "Vulnerabilidades", ""},
                {"asset_aand_root", "Root", "prox"},
                {"asset_aand_bootloader", "Bootloader", "prox"},
                {"asset_aand_diagnostico", "Diagnóstico", ""}},
                new View.OnClickListener[]{
                v -> a.mostrar(envolver(a, "Aplicaciones", vistaApps(a)), "Aplicaciones"),
                v -> a.mostrar(envolver(a, "APK", vistaApk(a)), "APK"),
                v -> a.mostrar(envolver(a, "Ecosistema Android", vistaEcosistemaAndroid(a)), "Ecosistema Android"),
                v -> a.mostrar(envolver(a, "Dispositivo Android", vistaDispositivo(a)), "Dispositivo Android"),
                v -> a.mostrar(envolver(a, "Aplicaciones", vistaApps(a)), "Aplicaciones"),
                v -> abrirEcoClon(a, "Vulnerabilidades"),
                v -> abrirEcoClon(a, "Root"),
                v -> abrirEcoClon(a, "Bootloader"),
                v -> a.mostrar(envolver(a, "Dispositivo Android", vistaDispositivo(a)), "Dispositivo Android")}));

        // Dispositivo propio + ESCANEAR AHORA (auditoría real de este equipo)
        final TextView salidaEscaneo = resultado(c, "");
        LinearLayout propio = Ui.col(c);
        LinearLayout cabPropio = Ui.row(c);
        cabPropio.addView(Omega.icono(c, "🛡", Omega.CIAN, 44));
        LinearLayout textosPropio = Ui.col(c);
        textosPropio.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0);
        textosPropio.addView(Ui.tv(c, "Dispositivo propio", 16, Tema.texto, true));
        textosPropio.addView(Ui.tv(c, "Análisis en este equipo. Sin envío a la nube.", 12, Tema.tenue, false));
        cabPropio.addView(textosPropio, new LinearLayout.LayoutParams(0, WRAP, 1f));
        propio.addView(cabPropio);
        propio.addView(boton(c, "◎  ESCANEAR AHORA", new View.OnClickListener() {
            public void onClick(View v) {
                salidaEscaneo.setText("Auditando este dispositivo…");
                enHilo(new Runnable() {
                    public void run() { ponerTexto(salidaEscaneo, auditarDispositivo(c)); }
                });
            }
        }));
        propio.addView(salidaEscaneo);
        root.addView(Ui.tarjeta(c, propio));

        // Identificación real (Build), nunca datos de la imagen
        String parche = Build.VERSION.SDK_INT >= 23
                ? valor(Build.VERSION.SECURITY_PATCH) : "no comprobable en API < 23";
        String seguridad = selinuxActivado()
                ? (selinuxEnforcing() ? "SELinux enforcing" : "SELinux NO enforcing")
                : "SELinux no activado";
        LinearLayout identificacion = tarjetaDatos(c, "Identificación", "Datos del dispositivo",
                seguridad, selinuxActivado() && selinuxEnforcing(), new String[][]{
                        {"Marca", valor(Build.MANUFACTURER) + " / " + valor(Build.BRAND)},
                        {"Modelo", valor(Build.MODEL)},
                        {"Sistema", "Android " + valor(Build.VERSION.RELEASE)
                                + " · API " + Build.VERSION.SDK_INT},
                        {"Firmware", valor(Build.DISPLAY)},
                        {"Nivel de parche", parche},
                        {"Seguridad", seguridad + " · GLOBAL CVE con caché offline"}});
        root.addView(identificacion);
        root.addView(boton(c, "Identificación del dispositivo", new View.OnClickListener() {
            public void onClick(View v) {
                a.mostrar(envolver(a, "Dispositivo Android", vistaDispositivo(a)), "Dispositivo Android");
            }
        }));

        // Teléfono propio: conexión y depuración con estado real
        int adb = 0;
        try {
            adb = Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0);
        } catch (Exception ignored) { }
        int usb = dispositivosUsb(c).size();
        LinearLayout telefono = tarjetaDatos(c, "Teléfono propio", "Conexión y depuración",
                "LISTO", true, new String[][]{
                        {"OTG", usb > 0 ? usb + " dispositivo(s) USB visible(s)"
                                : "ningún dispositivo OTG visible"},
                        {"Depuración USB", adb == 1 ? "ajuste global activado"
                                : "desactivada/no consta"},
                        {"Depuración inalámbrica", "no comprobable sin descubrimiento mDNS"}});
        LinearLayout filaTelefono = Ui.row(c);
        filaTelefono.addView(botonFilaProximamente(c, "ADB",
                accionProximamente(c, "ADB", "Falta cliente ADB dentro de la app y autorización del otro aparato.")));
        filaTelefono.addView(botonFilaProximamente(c, "⚡ Fastboot",
                accionProximamente(c, "Fastboot", "Falta modo fastboot verificado y autorización; no se flashea nada.")));
        filaTelefono.addView(botonFila(c, ">_ Shell", new View.OnClickListener() {
            public void onClick(View v) { abrirSeccion(a, "Terminal"); }
        }));
        telefono.addView(filaTelefono);
        telefono.addView(boton(c, "Vincular depuración inalámbrica", new View.OnClickListener() {
            public void onClick(View v) { abrirSeccion(a, "Depuración inalámbrica"); }
        }));
        root.addView(telefono);

        // Aplicaciones instaladas + Ecosistema Android (3 columnas)
        final TextView cuentaApps = Ui.tv(c, "… apps", 20, Tema.texto, true);
        final TextView detalleApps = Ui.tv(c, "Contando con PackageManager…", 11, Tema.tenue, false);
        LinearLayout colApps = Ui.col(c);
        colApps.addView(Omega.icono(c, "▦", Omega.CIAN, 44));
        colApps.addView(Ui.tv(c, "Aplicaciones instaladas", 15, Tema.texto, true));
        colApps.addView(Ui.tv(c, "Ecosistema Android", 11, Tema.tenue, false));
        colApps.addView(cuentaApps);
        colApps.addView(detalleApps);
        colApps.addView(Ui.tv(c, "Ver lista ›", 12, Omega.CIAN, true));
        LinearLayout tarjetaApps = Ui.tarjeta(c, colApps);
        tarjetaApps.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                a.mostrar(envolver(a, "Aplicaciones", vistaApps(a)), "Aplicaciones");
            }
        });
        enHilo(new Runnable() {
            public void run() {
                try {
                    List<PackageInfo> paquetes = obtenerPaquetes(c);
                    int sistema = 0;
                    for (PackageInfo pi : paquetes) {
                        if (pi.applicationInfo != null
                                && (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) sistema++;
                    }
                    final int total = paquetes.size();
                    final int sis = sistema;
                    ui(new Runnable() {
                        public void run() {
                            cuentaApps.setText(total + " apps");
                            detalleApps.setText("Sistema " + sis + " · Usuario " + (total - sis)
                                    + " (devueltas por PackageManager)");
                        }
                    });
                } catch (final Exception e) {
                    ui(new Runnable() {
                        public void run() {
                            cuentaApps.setText("no comprobable");
                            detalleApps.setText(mensajeError(e));
                        }
                    });
                }
            }
        });
        LinearLayout colEco = Ui.col(c);
        colEco.addView(Omega.icono(c, "⬡", Omega.VIOLETA, 44));
        colEco.addView(Ui.tv(c, "Ecosistema Android", 15, Tema.texto, true));
        TextView proxEco = Omega.proximamente(c);
        proxEco.setGravity(Gravity.START);
        colEco.addView(proxEco);
        colEco.addView(Ui.tv(c, "Compatibilidad", 11, Tema.tenue, false));
        colEco.addView(filaDato(c, "Android", valor(Build.VERSION.RELEASE)));
        colEco.addView(filaDato(c, "SDK / API", String.valueOf(Build.VERSION.SDK_INT)));
        colEco.addView(filaDato(c, "Google Play", "no comprobable aquí"));
        colEco.addView(filaDato(c, "Root/bootloader", "no comprobable sin privilegios"));
        LinearLayout tarjetaEco = Ui.tarjeta(c, colEco);
        tarjetaEco.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                a.mostrar(envolver(a, "Ecosistema Android", vistaEcosistemaAndroid(a)), "Ecosistema Android");
            }
        });
        LinearLayout filaDos = Ui.row(c);
        filaDos.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams lpMitad = Ui.lp(0, WRAP);
        lpMitad.weight = 1f;
        lpMitad.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        tarjetaApps.setLayoutParams(lpMitad);
        LinearLayout.LayoutParams lpMitad2 = Ui.lp(0, WRAP);
        lpMitad2.weight = 1f;
        lpMitad2.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        tarjetaEco.setLayoutParams(lpMitad2);
        filaDos.addView(tarjetaApps);
        filaDos.addView(tarjetaEco);
        root.addView(filaDos);

        // APK
        LinearLayout apk = Ui.col(c);
        LinearLayout cabApk = Ui.row(c);
        cabApk.addView(Omega.icono(c, "⬢", Omega.MAGENTA, 44));
        LinearLayout textosApk = Ui.col(c);
        textosApk.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0);
        textosApk.addView(Ui.tv(c, "APK", 16, Tema.texto, true));
        textosApk.addView(Ui.tv(c, "ANÁLISIS LOCAL · permisos, firma y código", 12, Tema.tenue, false));
        cabApk.addView(textosApk, new LinearLayout.LayoutParams(0, WRAP, 1f));
        apk.addView(cabApk);
        apk.addView(filaSemaforo(c, Tema.tenue, "Sin archivo analizado en esta pantalla",
                "Elige un APK/AAB/ZIP tuyo: SHA-256, paquete, permisos y certificado reales.",
                "Sin analizar", null));
        apk.addView(chipsFiltro(c, new String[]{"🔍 Código ofuscado"},
                new View.OnClickListener[]{
                        accionProximamente(c, "Código ofuscado",
                                "Falta análisis de ofuscación DEX; el análisis APK actual no lo afirma.")}));
        apk.addView(boton(c, "Analizar APK", new View.OnClickListener() {
            public void onClick(View v) {
                a.mostrar(envolver(a, "APK", vistaApk(a)), "APK");
            }
        }));
        root.addView(Ui.tarjeta(c, apk));

        // Vulnerabilidades: hallazgos reales + CVE honesto + riesgo general
        root.addView(tarjetaCve(c, "Para este dispositivo (" + valor(Build.MANUFACTURER) + " "
                + valor(Build.MODEL) + ", parche " + parche + ")."));
        LinearLayout hallazgos = Ui.col(c);
        hallazgos.addView(Omega.seccion(c, "Hallazgos guardados", "Ver evidencia ›",
                new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        anadirHallazgosOrigen(a, hallazgos, "Android", 3);
        int[] n = contarSeveridades(hallazgosGuardados());
        int totalHallazgos = hallazgosGuardados().length();
        int pctRiesgo = totalHallazgos == 0 ? 0
                : Math.min(100, (n[0] * 100 + n[1] * 70 + n[2] * 40 + n[3] * 15) / totalHallazgos);
        hallazgos.addView(filaDato(c, "Riesgo general (hallazgos guardados)",
                totalHallazgos == 0 ? "sin hallazgos" : pctRiesgo + "/100 · " + resumenHallazgosCorto()));
        hallazgos.addView(new Omega.Barra(c, pctRiesgo));
        root.addView(Ui.tarjeta(c, hallazgos));
        return a.envolverViejo(root, 1, "Módulo Android", "Identificación, APK, CVE y hallazgos", "Más  ›  Auditoría  ›  Android  ›  Módulo");
    }

    private static View vistaDispositivo(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        // 044 Dispositivo: rejilla 3x4 exacta sobre la identificación real.
        root.addView(cabeceraRejillaAndroid(a, "Dispositivo", new String[][]{
                {"asset_adisp_modelo", "Modelo", ""},
                {"asset_adisp_android", "Android", ""},
                {"asset_adisp_procesador", "Procesador", ""},
                {"asset_adisp_ram", "Memoria RAM", ""},
                {"asset_adisp_almacenamiento", "Almacenamiento", ""},
                {"asset_adisp_pantalla", "Pantalla", ""},
                {"asset_adisp_bateria", "Batería", ""},
                {"asset_adisp_sensores", "Sensores", ""},
                {"asset_adisp_red", "Red", ""},
                {"asset_adisp_seguridad", "Seguridad", ""},
                {"asset_adisp_parche", "Parche", ""},
                {"asset_adisp_diagnostico", "Diagnóstico", ""}},
                new View.OnClickListener[]{
                v -> Ui.toast(c, "Modelo real abajo: marca, modelo, dispositivo y placa de este equipo"),
                v -> Ui.toast(c, "Android real abajo: versión, API, compilación y huella"),
                v -> Ui.toast(c, "Procesador/placa/hardware y ABI reales abajo; no se inventa el SoC si Android no lo expone"),
                v -> Ui.toast(c, "RAM total y disponible reales abajo (ActivityManager)"),
                v -> Ui.toast(c, "Almacenamiento interno libre/total real abajo (StatFs)"),
                v -> Ui.toast(c, "Pantalla real abajo: píxeles y densidad de este equipo"),
                v -> Ui.toast(c, "Batería real abajo: nivel y estado de carga de este equipo"),
                v -> Ui.toast(c, "Sensores reales abajo: conteo de SensorManager de este equipo"),
                v -> abrirSeccion(a, "Red"),
                v -> Ui.toast(c, "Seguridad observable real abajo: SELinux, cifrado y administradores"),
                v -> Ui.toast(c, "Parche de seguridad real abajo (Build.VERSION.SECURITY_PATCH)"),
                v -> Ui.toast(c, "Diagnóstico real abajo: auditar dispositivo y registrar hallazgos")}));
        root.addView(cabecera(c, "📱", "IDENTIFICACIÓN", "del dispositivo",
                valor(Build.MANUFACTURER) + " " + valor(Build.MODEL)
                        + " · Android " + valor(Build.VERSION.RELEASE)
                        + " (API " + Build.VERSION.SDK_INT + ")",
                "LOCAL", true));
        final TextView salida = resultado(c, "Leyendo el dispositivo…");
        root.addView(Ui.tarjeta(c, salida));
        root.addView(botonCopiar(c, salida, "Copiar identificación"));
        root.addView(boton(c, "Auditar dispositivo y registrar hallazgos", new View.OnClickListener() {
            public void onClick(View v) {
                enHilo(new Runnable() {
                    public void run() {
                        String informe = auditarDispositivo(c);
                        ponerTexto(salida, informe);
                    }
                });
            }
        }));
        enHilo(new Runnable() {
            public void run() { ponerTexto(salida, textoDispositivo(c)); }
        });
        return a.envolverViejo(root, 1, "Módulo Dispositivo", "Identificación, auditar y copiar", "Más  ›  Auditoría  ›  Android  ›  Dispositivo  ›  Módulo");
    }

    private static String textoDispositivo(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("Marca: ").append(valor(Build.MANUFACTURER)).append(" / ").append(valor(Build.BRAND)).append('\n');
        sb.append("Modelo: ").append(valor(Build.MODEL)).append('\n');
        sb.append("Dispositivo: ").append(valor(Build.DEVICE)).append(" · Producto: ").append(valor(Build.PRODUCT)).append('\n');
        sb.append("Placa: ").append(valor(Build.BOARD)).append(" · Hardware: ").append(valor(Build.HARDWARE)).append('\n');
        sb.append("Android: ").append(valor(Build.VERSION.RELEASE))
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        if (Build.VERSION.SDK_INT >= 23) {
            sb.append("Parche de seguridad: ").append(valor(Build.VERSION.SECURITY_PATCH)).append('\n');
        } else {
            sb.append("Parche de seguridad: no comprobable en API < 23\n");
        }
        sb.append("Compilación: ").append(valor(Build.DISPLAY)).append('\n');
        sb.append("ID de compilación: ").append(valor(Build.ID)).append('\n');
        sb.append("Huella: ").append(valor(Build.FINGERPRINT)).append('\n');
        sb.append("Bootloader (cadena): ").append(valor(Build.BOOTLOADER)).append('\n');
        sb.append("Radio/baseband: ").append(valor(Build.getRadioVersion())).append('\n');
        sb.append("Etiquetas: ").append(valor(Build.TAGS)).append(" · Tipo: ").append(valor(Build.TYPE)).append('\n');
        if (Build.SUPPORTED_ABIS != null) {
            sb.append("ABI: ").append(unir(Arrays.asList(Build.SUPPORTED_ABIS), ", ")).append('\n');
        }
        sb.append("Idioma: ").append(Locale.getDefault().toString())
                .append(" · Zona horaria: ").append(TimeZone.getDefault().getID()).append('\n');
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                sb.append("RAM total: ").append(tamanoLegible(mi.totalMem))
                        .append(" · disponible: ").append(tamanoLegible(mi.availMem)).append('\n');
            }
        } catch (Exception e) {
            sb.append("RAM: no comprobable (").append(mensajeError(e)).append(")\n");
        }
        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getPath());
            sb.append("Almacenamiento interno: ").append(tamanoLegible(st.getAvailableBytes()))
                    .append(" libres de ").append(tamanoLegible(st.getTotalBytes())).append('\n');
        } catch (Exception e) {
            sb.append("Almacenamiento: no comprobable (").append(mensajeError(e)).append(")\n");
        }
        try {
            android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
            sb.append("Pantalla: ").append(dm.widthPixels).append("x")
                    .append(dm.heightPixels).append(" px · densidad ")
                    .append(dm.densityDpi).append(" dpi\n");
        } catch (Exception e) {
            sb.append("Pantalla: no comprobable (").append(mensajeError(e)).append(")\n");
        }
        try {
            Intent bat = c.registerReceiver(null,
                    new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                int nivel = bat.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
                int escala = bat.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1);
                int estadoBat = bat.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1);
                String pct = (nivel >= 0 && escala > 0)
                        ? String.valueOf(Math.round(100f * nivel / escala)) + "%"
                        : "no comprobable";
                sb.append("Batería: ").append(pct).append(" · estado ")
                        .append(estadoBat == android.os.BatteryManager.BATTERY_STATUS_CHARGING
                                ? "cargando"
                                : estadoBat == android.os.BatteryManager.BATTERY_STATUS_FULL
                                        ? "llena" : "sin cargar/no consta")
                        .append('\n');
            } else {
                sb.append("Batería: no comprobable\n");
            }
        } catch (Exception e) {
            sb.append("Batería: no comprobable (").append(mensajeError(e)).append(")\n");
        }
        try {
            android.hardware.SensorManager sm = (android.hardware.SensorManager)
                    c.getSystemService(Context.SENSOR_SERVICE);
            sb.append("Sensores: ").append(sm == null ? "no comprobable"
                    : sm.getSensorList(android.hardware.Sensor.TYPE_ALL).size()
                            + " sensor(es) visibles por SensorManager").append('\n');
        } catch (Exception e) {
            sb.append("Sensores: no comprobable (").append(mensajeError(e)).append(")\n");
        }
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    c.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network activa = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities cap = (cm == null || activa == null)
                    ? null : cm.getNetworkCapabilities(activa);
            sb.append("Red activa: ").append(cap == null ? "sin red activa comprobable"
                    : cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                    : cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? "móvil"
                    : cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "Ethernet"
                    : cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ? "VPN"
                    : "otra").append('\n');
        } catch (Exception e) {
            sb.append("Red activa: no comprobable (").append(mensajeError(e)).append(")\n");
        }
        if (Build.VERSION.SDK_INT >= 31) {
            sb.append("SoC: ").append(valor(Build.SOC_MANUFACTURER)).append(" ")
                    .append(valor(Build.SOC_MODEL)).append('\n');
        }
        sb.append('\n').append(estadoSeguridadDispositivo(c));
        sb.append("\nCVE: GLOBAL CVE en Hallazgos (sin evidencia queda UNKNOWN) solo con marca/modelo/parche. ")
                .append("No se inventa ninguna vulnerabilidad.\n");
        return sb.toString();
    }

    private static String propiedadSistema(String clave) {
        try {
            Class<?> cls = Class.forName("android.os.SystemProperties");
            Method m = cls.getMethod("get", String.class, String.class);
            Object v = m.invoke(null, clave, "");
            return v == null ? "" : v.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean existeRuta(String ruta) {
        try { return new File(ruta).exists(); } catch (Exception e) { return false; }
    }

    private static List<String> indicadoresRoot() {
        String[] rutas = {
                "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
                "/data/adb/magisk", "/data/adb/ksu", "/data/adb/ap",
                "/system/app/Superuser.apk", "/system/app/Magisk.apk"
        };
        List<String> hallados = new ArrayList<String>();
        for (String r : rutas) if (existeRuta(r)) hallados.add(r);
        if (Build.TAGS != null && Build.TAGS.contains("test-keys")) {
            hallados.add("Build.TAGS contiene test-keys");
        }
        return hallados;
    }


    private static boolean selinuxActivado() {
        return new java.io.File("/sys/fs/selinux/enforce").exists();
    }

    private static boolean selinuxEnforcing() {
        try {
            byte[] b = java.nio.file.Files.readAllBytes(new java.io.File("/sys/fs/selinux/enforce").toPath());
            return b.length > 0 && b[0] == '1';
        } catch (Exception e) { return false; }
    }

    private static String estadoSeguridadDispositivo(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("Seguridad observable sin privilegios:\n");
        try {
            sb.append("- SELinux: ").append(selinuxActivado()
                    ? (selinuxEnforcing() ? "activado y en modo enforcing" : "activado pero NO enforcing")
                    : "no activado").append('\n');
        } catch (Exception e) {
            sb.append("- SELinux: no comprobable (").append(mensajeError(e)).append(")\n");
        }
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (dpm != null) {
                int enc = dpm.getStorageEncryptionStatus();
                String textoEnc;
                if (enc == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE
                        || enc == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY
                        || enc == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER) {
                    textoEnc = "cifrado activo";
                } else if (enc == DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE) {
                    textoEnc = "sin cifrar";
                } else if (enc == DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED) {
                    textoEnc = "no compatible / no comprobable";
                } else {
                    textoEnc = "estado " + enc;
                }
                sb.append("- Cifrado de almacenamiento: ").append(textoEnc).append('\n');
                List<ComponentName> admins = dpm.getActiveAdmins();
                sb.append("- Administradores de dispositivo activos: ")
                        .append(admins == null ? 0 : admins.size());
                if (admins != null && !admins.isEmpty()) {
                    sb.append(" (");
                    for (int i = 0; i < admins.size(); i++) {
                        if (i > 0) sb.append(", ");
                        sb.append(admins.get(i).flattenToShortString());
                    }
                    sb.append(')');
                }
                sb.append('\n');
            }
        } catch (Exception e) {
            sb.append("- Cifrado/admin: no comprobable (").append(mensajeError(e)).append(")\n");
        }
        try {
            int adb = Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0);
            int dev = Settings.Global.getInt(c.getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0);
            sb.append("- Opciones de desarrollador: ").append(dev == 1 ? "activadas" : "desactivadas/no consta").append('\n');
            sb.append("- Depuración ADB (ajuste global): ").append(adb == 1 ? "activada" : "desactivada/no consta").append('\n');
        } catch (Exception e) {
            sb.append("- ADB/desarrollador: no comprobable (").append(mensajeError(e)).append(")\n");
        }
        String accesibilidad = seguro(Settings.Secure.getString(
                c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES));
        sb.append("- Servicios de accesibilidad activados: ")
                .append(accesibilidad.length() == 0 ? "ninguno consta" : accesibilidad).append('\n');
        String notificaciones = seguro(Settings.Secure.getString(
                c.getContentResolver(), "enabled_notification_listeners"));
        sb.append("- Escuchas de notificaciones activadas: ")
                .append(notificaciones.length() == 0 ? "ninguna consta" : notificaciones).append('\n');

        List<String> root = indicadoresRoot();
        sb.append("- Indicadores de root visibles: ")
                .append(root.isEmpty() ? "ninguno visible" : unir(root, ", ")).append('\n');
        sb.append("  Root real: no comprobable sin ejecutar su; no se ha ejecutado.\n");

        String verified = propiedadSistema("ro.boot.verifiedbootstate");
        String flashLocked = propiedadSistema("ro.boot.flash.locked");
        String vbmeta = propiedadSistema("ro.boot.vbmeta.device_state");
        sb.append("- Verified Boot (propiedad): ").append(verified.length() == 0 ? "no comprobable" : verified).append('\n');
        sb.append("- flash.locked (propiedad): ").append(flashLocked.length() == 0 ? "no comprobable" : flashLocked).append('\n');
        sb.append("- vbmeta.device_state (propiedad): ").append(vbmeta.length() == 0 ? "no comprobable" : vbmeta).append('\n');
        if (verified.length() == 0 && flashLocked.length() == 0 && vbmeta.length() == 0) {
            sb.append("  Estado del bootloader: no comprobable sin acceso privilegiado o modo fastboot.\n");
        }
        return sb.toString();
    }

    private static String auditarDispositivo(Context c) {
        String informe = textoDispositivo(c);
        String origen = "Android · Dispositivo";
        try {
            int adb = Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0);
            if (adb == 1) {
                registrarHallazgo("Media", "Depuración ADB activada",
                        Build.MANUFACTURER + " " + Build.MODEL + ": Settings.Global.ADB_ENABLED=1",
                        "Desactiva la depuración USB/inalámbrica cuando no la estés usando y revoca autorizaciones ADB desconocidas.",
                        origen);
            }
        } catch (Exception ignored) { }
        String accesibilidad = seguro(Settings.Secure.getString(
                c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES));
        if (accesibilidad.length() > 0) {
            registrarHallazgo("Alta", "Servicios de accesibilidad activados",
                    accesibilidad,
                    "Comprueba que cada servicio es de una app de confianza; accesibilidad puede leer pantalla y actuar en tu nombre.",
                    origen);
        }
        String notificaciones = seguro(Settings.Secure.getString(
                c.getContentResolver(), "enabled_notification_listeners"));
        if (notificaciones.length() > 0) {
            registrarHallazgo("Media", "Escuchas de notificaciones activadas",
                    notificaciones,
                    "Retira el acceso a notificaciones a las apps que no lo necesiten; pueden leer códigos y mensajes.",
                    origen);
        }
        try {
            if (selinuxActivado() && !selinuxEnforcing()) {
                registrarHallazgo("Alta", "SELinux no está en modo enforcing",
                        Build.FINGERPRINT,
                        "Usa una compilación con SELinux enforcing; en permisivo se pierde una barrera importante.",
                        origen);
            }
        } catch (Exception ignored) { }
        List<String> root = indicadoresRoot();
        if (!root.isEmpty()) {
            registrarHallazgo("Media", "Indicadores de root visibles",
                    unir(root, ", "),
                    "Confirma que el root es tuyo y está controlado; revisa qué apps tienen permiso de superusuario.",
                    origen);
        }
        return informe + "\nAuditoría registrada en Hallazgos (sin duplicar hallazgos idénticos).\n";
    }

    // ------------------------------------------------------------------
    // Aplicaciones instaladas
    // ------------------------------------------------------------------

    /** Paquetes ya auditados en esta sesión (para el filtro «Sin auditar»). */
    private static final Set<String> APPS_AUDITADAS = new HashSet<String>();

    private static View vistaApps(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        // 041 Aplicaciones: rejilla 3x4 exacta sobre el inventario real.
        root.addView(cabeceraRejillaAndroid(a, "Aplicaciones", new String[][]{
                {"asset_aapps_inventario", "Inventario", ""},
                {"asset_aapps_permisos", "Permisos", ""},
                {"asset_aapps_componentes", "Componentes", ""},
                {"asset_aapps_firmas", "Firmas", ""},
                {"asset_aapps_datos", "Datos", "prox"},
                {"asset_aapps_cache", "Caché", "prox"},
                {"asset_aapps_servicios", "Servicios", ""},
                {"asset_aapps_receptores", "Receptores", ""},
                {"asset_aapps_proveedores", "Proveedores", ""},
                {"asset_aapps_exportar", "Exportar", ""},
                {"asset_aapps_riesgos", "Riesgos", ""},
                {"asset_aapps_detalle", "Detalle", ""}},
                new View.OnClickListener[]{
                v -> Ui.toast(c, "Inventario real abajo: lista de PackageManager con buscador y filtros"),
                v -> Ui.toast(c, "Permisos reales en la auditoría/detalle de cada app abajo"),
                v -> Ui.toast(c, "Componentes exportados reales en el detalle de cada app abajo"),
                v -> Ui.toast(c, "Firma/certificado real en el detalle de cada app abajo"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: Android no da acceso a los datos privados de otras apps sin privilegios"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: caché de otras apps no comprobable sin acceso de uso/privilegios; no se inventa tamaño"),
                v -> Ui.toast(c, "Servicios reales en el detalle de cada app abajo"),
                v -> Ui.toast(c, "Receptores reales en el detalle de cada app abajo"),
                v -> Ui.toast(c, "Proveedores reales en el detalle de cada app abajo"),
                v -> abrirSeccion(a, "Hallazgos"),
                v -> Ui.toast(c, "Riesgos reales abajo: filtro «Con riesgo» y auditoría de seguridad"),
                v -> Ui.toast(c, "Detalle real: toca una aplicación de la lista de abajo")}));
        root.addView(cabecera(c, "▦", "APLICACIONES", "INSTALADAS",
                "Gestiona, audita y controla el riesgo de tus apps", "cargando…", false));
        final CheckBox auth = checkAutorizacion(c, "Autorizo auditar las aplicaciones de este dispositivo (es mío).");
        final EditText buscador = Ui.input(c, "🔍  Buscar aplicaciones…", false);
        buscador.setSingleLine(true);
        root.addView(buscador);

        final List<PackageInfo> paquetes = new ArrayList<PackageInfo>();
        final boolean[] cargado = new boolean[]{false};
        final String[] filtro = new String[]{"Todas"};
        final LinearLayout lista = Ui.col(c);
        final TextView estado = tenue(c, "Cargando aplicaciones…");
        final TextView salida = resultado(c, "");

        final Runnable refrescar = new Runnable() {
            public void run() {
                if (cargado[0]) {
                    llenarApps(a, lista, paquetes, buscador.getText().toString(), auth, filtro[0]);
                }
            }
        };
        String[] filtros = {"▦ Todas", "⚠ Con riesgo", "👁 Sin auditar", "⚙ Sistema", "⬢ Terceros"};
        final String[] clavesFiltro = {"Todas", "Con riesgo", "Sin auditar", "Sistema", "Terceros"};
        View.OnClickListener[] listenersFiltro = new View.OnClickListener[filtros.length];
        for (int i = 0; i < filtros.length; i++) {
            final String clave = clavesFiltro[i];
            listenersFiltro[i] = new View.OnClickListener() {
                public void onClick(View v) { filtro[0] = clave; refrescar.run(); }
            };
        }
        root.addView(chipsFiltro(c, filtros, listenersFiltro));

        // Auditoría de seguridad: todas / una / informe
        LinearLayout auditoria = Ui.col(c);
        LinearLayout cabAud = Ui.row(c);
        cabAud.addView(Omega.icono(c, "🛡", Omega.VIOLETA, 46));
        LinearLayout textosAud = Ui.col(c);
        textosAud.setPadding(Ui.dp(c, 10), 0, 0, 0);
        textosAud.addView(Ui.tv(c, "Auditoría de seguridad", 17, Tema.texto, true));
        textosAud.addView(Ui.tv(c, "Analiza permisos, componentes y vulnerabilidades", 12, Tema.tenue, false));
        cabAud.addView(textosAud, new LinearLayout.LayoutParams(0, WRAP, 1f));
        auditoria.addView(cabAud);
        LinearLayout filaAud = Ui.row(c);
        filaAud.addView(botonFila(c, "🛡 Auditar todas", new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, auth)) return;
                salida.setText("Auditando todas…");
                enHilo(new Runnable() {
                    public void run() {
                        auditarTodasApps(c, salida);
                        synchronized (paquetes) {
                            for (PackageInfo pi : paquetes) APPS_AUDITADAS.add(seguro(pi.packageName));
                        }
                    }
                });
            }
        }));
        auditoria.addView(filaAud);
        LinearLayout filaInforme = Ui.row(c);
        TextView ultima = Ui.tv(c, "● Última auditoría: " + (APPS_AUDITADAS.isEmpty()
                ? "sin auditar en esta sesión" : APPS_AUDITADAS.size() + " app(s) en esta sesión"),
                12, Tema.tenue, false);
        filaInforme.addView(ultima, new LinearLayout.LayoutParams(0, WRAP, 1f));
        Button verInforme = Ui.btn(c, "Ver informe ›", false, new View.OnClickListener() {
            public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
        });
        filaInforme.addView(verInforme);
        auditoria.addView(filaInforme);
        auditoria.addView(auth);
        auditoria.addView(tenue(c, "Lista real de PackageManager. Si Android limita la visibilidad de paquetes a esta app, la lista puede ser parcial; se indica el total devuelto."));
        auditoria.addView(salida);
        root.addView(Ui.tarjeta(c, auditoria));

        final LinearLayout zonaStats = Ui.col(c);
        root.addView(zonaStats);
        root.addView(estado);
        root.addView(lista);

        buscador.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { }
            public void afterTextChanged(Editable s) { refrescar.run(); }
        });
        enHilo(new Runnable() {
            public void run() {
                try {
                    List<PackageInfo> todas = obtenerPaquetes(c);
                    synchronized (paquetes) { paquetes.addAll(todas); }
                    cargado[0] = true;
                    int sistema = 0;
                    int conRiesgo = 0;
                    for (PackageInfo pi : todas) {
                        if (pi.applicationInfo != null
                                && (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) sistema++;
                        if (appConRiesgo(c, pi)) conRiesgo++;
                    }
                    final int total = todas.size();
                    final int sis = sistema;
                    final int riesgo = conRiesgo;
                    ui(new Runnable() {
                        public void run() {
                            estado.setText(total + " instaladas · " + sis + " de sistema · "
                                    + (total - sis) + " de terceros. Se muestran como máximo 200; usa el buscador y los filtros.");
                            zonaStats.removeAllViews();
                            zonaStats.addView(estadisticas(c, new String[][]{
                                    {String.valueOf(total), "Apps"},
                                    {String.valueOf(riesgo), "Con riesgo"},
                                    {"—", "CVE: GLOBAL CVE"},
                                    {"—", "Rastreadores: no comprobable"}}));
                            refrescar.run();
                        }
                    });
                } catch (final Exception e) {
                    ponerTexto(estado, "No se pudo listar: " + mensajeError(e));
                }
            }
        });
        return a.envolverViejo(root, 1, "Módulo Aplicaciones", "Inventario, permisos y detalle por app", "Más  ›  Auditoría  ›  Android  ›  Aplicaciones  ›  Módulo");
    }

    /** Riesgo observable: permisos peligrosos concedidos o app depurable. */
    private static boolean appConRiesgo(Context c, PackageInfo pi) {
        if (!permisosPeligrososConcedidos(c, pi).isEmpty()) return true;
        return pi.applicationInfo != null
                && (pi.applicationInfo.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    private static List<PackageInfo> obtenerPaquetes(Context c) {
        PackageManager pm = c.getPackageManager();
        List<PackageInfo> lista = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS);
        if (lista == null) lista = new ArrayList<PackageInfo>();
        Collections.sort(lista, new Comparator<PackageInfo>() {
            public int compare(PackageInfo x, PackageInfo y) {
                String lx = etiquetaApp(c, x);
                String ly = etiquetaApp(c, y);
                return lx.compareToIgnoreCase(ly);
            }
        });
        return lista;
    }

    private static String etiquetaApp(Context c, PackageInfo pi) {
        try {
            if (pi.applicationInfo != null) {
                CharSequence l = pi.applicationInfo.loadLabel(c.getPackageManager());
                if (l != null && l.length() > 0) return l.toString();
            }
        } catch (Exception ignored) { }
        return pi.packageName == null ? "(sin paquete)" : pi.packageName;
    }

    private static void llenarApps(final MainActivity a, LinearLayout lista,
                                   List<PackageInfo> paquetes, String consulta,
                                   final CheckBox auth, String filtro) {
        final Context c = a.ctx();
        lista.removeAllViews();
        String q = normalizarBusqueda(consulta);
        String accesibilidad = seguro(Settings.Secure.getString(
                c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES));
        List<ComponentName> admins = null;
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (dpm != null) admins = dpm.getActiveAdmins();
        } catch (Exception ignored) { }
        int mostradas = 0;
        int coincidentes = 0;
        synchronized (paquetes) {
            for (final PackageInfo pi : paquetes) {
                String nombre = etiquetaApp(c, pi);
                String texto = normalizarBusqueda(nombre + " " + seguro(pi.packageName));
                if (q.length() > 0 && !texto.contains(q)) continue;
                boolean sistema = pi.applicationInfo != null
                        && (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                if ("Sistema".equals(filtro) && !sistema) continue;
                if ("Terceros".equals(filtro) && sistema) continue;
                if ("Sin auditar".equals(filtro) && APPS_AUDITADAS.contains(seguro(pi.packageName))) continue;
                List<String> peligrosos = permisosPeligrososConcedidos(c, pi);
                boolean depurable = pi.applicationInfo != null
                        && (pi.applicationInfo.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
                if ("Con riesgo".equals(filtro) && peligrosos.isEmpty() && !depurable) continue;
                coincidentes++;
                if (mostradas >= 200) continue;
                mostradas++;
                boolean activada = pi.applicationInfo == null || pi.applicationInfo.enabled;
                int totalPermisos = pi.requestedPermissions == null ? 0 : pi.requestedPermissions.length;
                String nivel = depurable || peligrosos.size() >= 6 ? "RIESGO ALTO"
                        : peligrosos.size() >= 3 ? "RIESGO MEDIO"
                        : peligrosos.size() >= 1 ? "RIESGO BAJO" : "SEGURO";
                int colorNivel = "SEGURO".equals(nivel) ? Tema.exito
                        : "RIESGO BAJO".equals(nivel) ? Omega.CIAN
                        : "RIESGO MEDIO".equals(nivel) ? Tema.aviso : Tema.peligro;
                boolean esAdmin = false;
                if (admins != null) {
                    for (ComponentName cn : admins) {
                        if (seguro(pi.packageName).equals(cn.getPackageName())) esAdmin = true;
                    }
                }
                boolean accesible = accesibilidad.contains(seguro(pi.packageName));
                LinearLayout col = Ui.col(c);
                LinearLayout cab = Ui.row(c);
                cab.setGravity(Gravity.TOP);
                cab.addView(Omega.icono(c, sistema ? "⚙" : "▦",
                        sistema ? Omega.VIOLETA : Omega.CIAN, 46));
                LinearLayout textos = Ui.col(c);
                textos.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0);
                textos.addView(Ui.tv(c, nombre, 16, Tema.texto, true));
                textos.addView(Ui.tv(c, "v" + valor(pi.versionName) + " · " + seguro(pi.packageName)
                        + (sistema ? " · Sistema" : " · Terceros"), 12, Tema.tenue, false));
                textos.addView(Ui.tv(c, "⬇ Origen: " + instaladorDe(c, pi.packageName), 11, Tema.tenue, false));
                cab.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
                cab.addView(Ui.tv(c, "● " + nivel, 12, colorNivel, true));
                col.addView(cab);
                col.addView(filaDato(c, "🔒 Permisos peligrosos concedidos",
                        peligrosos.size() + " / " + totalPermisos + " declarados"));
                col.addView(filaDato(c, "♿ Accesibilidad", accesible ? "ACTIVA" : "Inactivo"));
                col.addView(filaDato(c, "🔑 Administrador", esAdmin ? "Sí" : "No"));
                col.addView(filaDato(c, "⬢ Componentes exportados", "no comprobable en esta lista"));
                col.addView(filaDato(c, "🐛 CVE / Rastreadores", "GLOBAL CVE: ver Hallazgos"));
                col.addView(filaDato(c, "⏻ Estado", activada ? "Habilitada" : "Deshabilitada"));
                LinearLayout filaBotones = Ui.row(c);
                filaBotones.addView(botonFila(c, "Auditar", new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!exigirAutorizacion(c, auth)) return;
                        APPS_AUDITADAS.add(seguro(pi.packageName));
                        a.mostrar(envolverConVolver(a, "Aplicación", vistaAppDetalle(a, pi.packageName),
                                new Runnable() {
                                    public void run() {
                                        a.mostrar(envolver(a, "Aplicaciones", vistaApps(a)), "Aplicaciones");
                                    }
                                }, true), "Aplicación");
                    }
                }));
                filaBotones.addView(botonFilaProximamente(c, "Deshabilitar con autorización",
                        accionProximamente(c, "Deshabilitar con autorización",
                                "Deshabilitar otra app exige root o shell privilegiado; sin eso Android lo impide. La vía sin root es «Auditar» → Ajustes de la aplicación.")));
                col.addView(filaBotones);
                LinearLayout tarjeta = Ui.tarjeta(c, col);
                LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
                lp.setMargins(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
                tarjeta.setLayoutParams(lp);
                lista.addView(tarjeta);
            }
        }
        if (coincidentes == 0) {
            lista.addView(tarjetaTexto(c, "Sin resultados",
                    "Ninguna aplicación coincide con la búsqueda y el filtro «" + filtro + "»."));
        } else if (coincidentes > mostradas) {
            lista.addView(tenue(c, "Mostradas " + mostradas + " de " + coincidentes + " coincidentes. Afina la búsqueda."));
        }
    }

    private static boolean esPermisoPeligroso(Context c, String permiso) {
        if (PERMISOS_PELIGROSOS.contains(permiso)) return true;
        try {
            PermissionInfo info = c.getPackageManager().getPermissionInfo(permiso, 0);
            return (info.protectionLevel & PermissionInfo.PROTECTION_MASK_BASE)
                    == PermissionInfo.PROTECTION_DANGEROUS;
        } catch (Exception e) {
            return false;
        }
    }

    private static String instaladorDe(Context c, String paquete) {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                android.content.pm.InstallSourceInfo isi =
                        c.getPackageManager().getInstallSourceInfo(paquete);
                if (isi != null) {
                    String instalador = isi.getInstallingPackageName();
                    String iniciador = isi.getInitiatingPackageName();
                    String origen = isi.getOriginatingPackageName();
                    return "instalador=" + valor(instalador)
                            + ", iniciador=" + valor(iniciador)
                            + ", origen=" + valor(origen);
                }
            }
        } catch (Exception ignored) { }
        try {
            @SuppressWarnings("deprecation")
            String viejo = c.getPackageManager().getInstallerPackageName(paquete);
            return "instalador=" + valor(viejo);
        } catch (Exception e) {
            return "instalador=no comprobable (" + mensajeError(e) + ")";
        }
    }

    private static void auditarTodasApps(Context c, TextView salida) {
        try {
            List<PackageInfo> paquetes = obtenerPaquetes(c);
            int conPeligrosos = 0;
            int permisosPeligrososConcedidos = 0;
            int depurables = 0;
            int sinInstaladorConocido = 0;
            int deshabilitadas = 0;
            String accesibilidad = seguro(Settings.Secure.getString(
                    c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES));
            String notificaciones = seguro(Settings.Secure.getString(
                    c.getContentResolver(), "enabled_notification_listeners"));
            List<String> ejemplosPeligrosos = new ArrayList<String>();
            for (int i = 0; i < paquetes.size(); i++) {
                PackageInfo pi = paquetes.get(i);
                List<String> peligrosos = permisosPeligrososConcedidos(c, pi);
                if (!peligrosos.isEmpty()) {
                    conPeligrosos++;
                    permisosPeligrososConcedidos += peligrosos.size();
                    if (ejemplosPeligrosos.size() < 15) {
                        ejemplosPeligrosos.add(pi.packageName + " (" + peligrosos.size() + ")");
                    }
                }
                if (pi.applicationInfo != null) {
                    if ((pi.applicationInfo.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) depurables++;
                    if (!pi.applicationInfo.enabled) deshabilitadas++;
                }
                String instalador = instaladorDe(c, pi.packageName);
                if (instalador.contains("instalador=no consta")) sinInstaladorConocido++;
                if (i % 50 == 49) {
                    ponerTexto(salida, "Auditando… " + (i + 1) + " / " + paquetes.size());
                }
            }
            StringBuilder sb = new StringBuilder();
            sb.append("Aplicaciones auditadas: ").append(paquetes.size()).append('\n');
            sb.append("Con permisos peligrosos concedidos: ").append(conPeligrosos)
                    .append(" (").append(permisosPeligrososConcedidos).append(" permisos)\n");
            if (!ejemplosPeligrosos.isEmpty()) {
                sb.append("Ejemplos: ").append(unir(ejemplosPeligrosos, ", ")).append('\n');
            }
            sb.append("Depurables (FLAG_DEBUGGABLE): ").append(depurables).append('\n');
            sb.append("Sin instalador conocido: ").append(sinInstaladorConocido).append('\n');
            sb.append("Deshabilitadas: ").append(deshabilitadas).append('\n');
            sb.append("Accesibilidad activada: ")
                    .append(accesibilidad.length() == 0 ? "ninguna consta" : accesibilidad).append('\n');
            sb.append("Escuchas de notificaciones: ")
                    .append(notificaciones.length() == 0 ? "ninguna consta" : notificaciones).append('\n');
            sb.append("CVE: GLOBAL CVE en Hallazgos (sin evidencia queda UNKNOWN) por nombre/versión sin esa fuente.\n");
            String origen = "Android · Aplicaciones";
            if (conPeligrosos > 0) {
                registrarHallazgo("Media", "Aplicaciones con permisos peligrosos concedidos",
                        conPeligrosos + " de " + paquetes.size() + " apps; ejemplos: "
                                + unir(ejemplosPeligrosos, ", "),
                        "Revisa permiso a permiso en Ajustes y retira los que no sean necesarios.",
                        origen);
            }
            if (depurables > 0) {
                registrarHallazgo("Alta", "Aplicaciones depurables instaladas",
                        depurables + " apps con FLAG_DEBUGGABLE",
                        "Desinstala o sustituye por compilaciones de producción las apps depurables que no estés desarrollando.",
                        origen);
            }
            if (sinInstaladorConocido > 0) {
                registrarHallazgo("Baja", "Aplicaciones sin instalador conocido",
                        sinInstaladorConocido + " de " + paquetes.size() + " apps sin instalador registrado",
                        "Comprueba el origen de esas apps; pueden venir de instalación manual, restauración o sistema.",
                        origen);
            }
            ponerTexto(salida, sb.toString());
        } catch (Exception e) {
            ponerTexto(salida, "Error auditando aplicaciones: " + mensajeError(e));
        }
    }

    private static List<String> permisosPeligrososConcedidos(Context c, PackageInfo pi) {
        List<String> lista = new ArrayList<String>();
        if (pi.requestedPermissions == null) return lista;
        for (int i = 0; i < pi.requestedPermissions.length; i++) {
            String permiso = pi.requestedPermissions[i];
            boolean concedido = pi.requestedPermissionsFlags != null
                    && i < pi.requestedPermissionsFlags.length
                    && (pi.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0;
            if (concedido && esPermisoPeligroso(c, permiso)) lista.add(permiso);
        }
        return lista;
    }

    private static View vistaAppDetalle(final MainActivity a, final String paquete) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(cabecera(c, "▦", "APLICACIÓN", "Auditoría",
                paquete, "LOCAL", true));
        final TextView salida = resultado(c, "Auditando " + paquete + "…");
        root.addView(Ui.tarjeta(c, salida));
        root.addView(botonCopiar(c, salida, "Copiar informe de la aplicación"));
        root.addView(boton(c, "Abrir ajustes de la aplicación", new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    i.setData(Uri.fromParts("package", paquete, null));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                } catch (Exception e) {
                    Ui.toast(c, "No se pudieron abrir los ajustes: " + mensajeError(e));
                }
            }
        }));
        LinearLayout fila = Ui.row(c);
        fila.addView(botonFilaProximamente(c, "Deshabilitar", new View.OnClickListener() {
            public void onClick(View v) { cambiarEstadoApp(a, paquete, false, salida); }
        }));
        fila.addView(botonFilaProximamente(c, "Habilitar", new View.OnClickListener() {
            public void onClick(View v) { cambiarEstadoApp(a, paquete, true, salida); }
        }));
        root.addView(fila);
        root.addView(tenue(c, "Habilitar/deshabilitar otra aplicación exige root o shell privilegiado. Sin eso, Android lo impide y aquí se dice el motivo; la vía sin root es Ajustes de la aplicación."));
        root.addView(boton(c, "Solicitar desinstalación", new View.OnClickListener() {
            public void onClick(View v) {
                confirmar(c, "Desinstalar",
                        "Se abrirá la confirmación del sistema para desinstalar " + paquete + ". Nada se borra sin tu confirmación allí.",
                        new Runnable() {
                            public void run() {
                                try {
                                    Intent i = new Intent(Intent.ACTION_DELETE);
                                    i.setData(Uri.fromParts("package", paquete, null));
                                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    c.startActivity(i);
                                } catch (Exception e) {
                                    Ui.toast(c, "No se pudo abrir la desinstalación: " + mensajeError(e));
                                }
                            }
                        });
            }
        }));
        enHilo(new Runnable() {
            public void run() { ponerTexto(salida, auditarApp(c, paquete)); }
        });
        return root;
    }

    private static String auditarApp(Context c, String paquete) {
        String origen = "Android · Aplicación";
        try {
            PackageManager pm = c.getPackageManager();
            int flags = PackageManager.GET_PERMISSIONS
                    | PackageManager.GET_ACTIVITIES | PackageManager.GET_SERVICES
                    | PackageManager.GET_RECEIVERS | PackageManager.GET_PROVIDERS
                    | PackageManager.GET_META_DATA;
            if (Build.VERSION.SDK_INT >= 28) flags |= PackageManager.GET_SIGNING_CERTIFICATES;
            else flags |= PackageManager.GET_SIGNATURES;
            PackageInfo pi = pm.getPackageInfo(paquete, flags);
            ApplicationInfo ai = pi.applicationInfo;
            StringBuilder sb = new StringBuilder();
            sb.append("Nombre: ").append(etiquetaApp(c, pi)).append('\n');
            sb.append("Paquete: ").append(pi.packageName).append('\n');
            sb.append("Versión: ").append(valor(pi.versionName));
            if (Build.VERSION.SDK_INT >= 28) sb.append(" (código ").append(pi.getLongVersionCode()).append(')');
            else sb.append(" (código ").append(pi.versionCode).append(')');
            sb.append('\n');
            if (ai != null) {
                sb.append("Tipo: ").append((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0 ? "sistema" : "usuario")
                        .append(" · Estado: ").append(ai.enabled ? "activada" : "deshabilitada").append('\n');
                sb.append("targetSdk: ").append(ai.targetSdkVersion);
                if (Build.VERSION.SDK_INT >= 24) sb.append(" · minSdk: ").append(ai.minSdkVersion);
                sb.append('\n');
                sb.append("Depurable: ").append((ai.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0 ? "sí" : "no").append('\n');
                sb.append("Permite copia de seguridad: ")
                        .append((ai.flags & ApplicationInfo.FLAG_ALLOW_BACKUP) != 0 ? "sí" : "no").append('\n');
                sb.append("Ruta APK: ").append(valor(ai.sourceDir)).append('\n');
                sb.append("Datos: ").append(valor(ai.dataDir)).append('\n');
            }
            sb.append("Primera instalación: ").append(fechaDe(pi.firstInstallTime)).append('\n');
            sb.append("Última actualización: ").append(fechaDe(pi.lastUpdateTime)).append('\n');
            sb.append("Origen de instalación: ").append(instaladorDe(c, paquete)).append('\n');
            sb.append("Certificado de firma SHA-256: ").append(certificadosDe(pi)).append('\n');

            List<String> peligrosos = permisosPeligrososConcedidos(c, pi);
            sb.append("\nPermisos solicitados: ")
                    .append(pi.requestedPermissions == null ? 0 : pi.requestedPermissions.length).append('\n');
            if (pi.requestedPermissions != null) {
                for (int i = 0; i < pi.requestedPermissions.length; i++) {
                    String permiso = pi.requestedPermissions[i];
                    boolean concedido = pi.requestedPermissionsFlags != null
                            && i < pi.requestedPermissionsFlags.length
                            && (pi.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0;
                    sb.append(concedido ? "  [concedido] " : "  [no concedido] ")
                            .append(permiso)
                            .append(esPermisoPeligroso(c, permiso) ? "  (peligroso)" : "")
                            .append('\n');
                }
            }
            String accesibilidad = seguro(Settings.Secure.getString(
                    c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES));
            boolean esAccesibilidad = accesibilidad.contains(paquete + "/");
            String notificaciones = seguro(Settings.Secure.getString(
                    c.getContentResolver(), "enabled_notification_listeners"));
            boolean esNotificaciones = notificaciones.contains(paquete + "/");
            boolean esAdmin = false;
            try {
                DevicePolicyManager dpm = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
                if (dpm != null && dpm.getActiveAdmins() != null) {
                    for (ComponentName cn : dpm.getActiveAdmins()) {
                        if (paquete.equals(cn.getPackageName())) esAdmin = true;
                    }
                }
            } catch (Exception ignored) { }
            sb.append("\nAccesibilidad activada para esta app: ").append(esAccesibilidad ? "sí" : "no consta").append('\n');
            sb.append("Escucha de notificaciones activada: ").append(esNotificaciones ? "sí" : "no consta").append('\n');
            sb.append("Administrador de dispositivo activo: ").append(esAdmin ? "sí" : "no consta").append('\n');

            List<String> exportados = componentesExportados(pi);
            sb.append("Componentes exportados: ").append(exportados.size()).append('\n');
            for (int i = 0; i < exportados.size() && i < 30; i++) {
                sb.append("  ").append(exportados.get(i)).append('\n');
            }
            if (exportados.size() > 30) sb.append("  … y ").append(exportados.size() - 30).append(" más\n");
            sb.append("\nCVE: producto y versión constan arriba; GLOBAL CVE lo evalúa en Hallazgos sin inventar CVE.\n");

            if (!peligrosos.isEmpty()) {
                registrarHallazgo("Media", "Permisos peligrosos concedidos: " + paquete,
                        unir(peligrosos, ", "),
                        "Retira en Ajustes los permisos que la app no necesite para su función.",
                        origen);
            }
            if (ai != null && (ai.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                registrarHallazgo("Alta", "Aplicación depurable: " + paquete,
                        "FLAG_DEBUGGABLE activo, versión " + valor(pi.versionName),
                        "Usa una compilación de producción; una app depurable facilita inspección y manipulación.",
                        origen);
            }
            if (esAccesibilidad) {
                registrarHallazgo("Alta", "Accesibilidad activada: " + paquete,
                        accesibilidad,
                        "Desactiva el servicio si no lo necesitas o no confías plenamente en la app.",
                        origen);
            }
            if (esNotificaciones) {
                registrarHallazgo("Media", "Acceso a notificaciones: " + paquete,
                        notificaciones,
                        "Retira el acceso si la app no necesita leer notificaciones.",
                        origen);
            }
            if (esAdmin) {
                registrarHallazgo("Alta", "Administrador de dispositivo: " + paquete,
                        paquete + " consta como administrador activo",
                        "Comprueba que ese administrador es legítimo; puede imponer políticas y dificultar la desinstalación.",
                        origen);
            }
            if (instaladorDe(c, paquete).contains("instalador=no consta")
                    && ai != null && (ai.flags & ApplicationInfo.FLAG_SYSTEM) == 0) {
                registrarHallazgo("Baja", "Origen de instalación no registrado: " + paquete,
                        instaladorDe(c, paquete),
                        "Verifica de dónde salió la app y que su firma coincide con la esperada.",
                        origen);
            }
            return sb.toString();
        } catch (Exception e) {
            return "No se pudo auditar " + paquete + ": " + mensajeError(e);
        }
    }

    private static List<String> componentesExportados(PackageInfo pi) {
        List<String> lista = new ArrayList<String>();
        agregarExportados(lista, "actividad", pi.activities);
        agregarExportados(lista, "servicio", pi.services);
        agregarExportados(lista, "receptor", pi.receivers);
        agregarExportados(lista, "proveedor", pi.providers);
        return lista;
    }

    private static void agregarExportados(List<String> lista, String tipo, ComponentInfo[] componentes) {
        if (componentes == null) return;
        for (ComponentInfo ci : componentes) {
            if (ci != null && ci.exported) lista.add(tipo + ": " + ci.name);
        }
    }

    private static String certificadosDe(PackageInfo pi) {
        List<String> hashes = new ArrayList<String>();
        try {
            Signature[] firmas = null;
            if (Build.VERSION.SDK_INT >= 28 && pi.signingInfo != null) {
                firmas = pi.signingInfo.hasMultipleSigners()
                        ? pi.signingInfo.getApkContentsSigners()
                        : pi.signingInfo.getSigningCertificateHistory();
            }
            if ((firmas == null || firmas.length == 0) && pi.signatures != null) firmas = pi.signatures;
            if (firmas != null) {
                for (Signature s : firmas) {
                    if (s != null) hashes.add(sha256(s.toByteArray()));
                }
            }
        } catch (Exception e) {
            return "no comprobable (" + mensajeError(e) + ")";
        }
        return hashes.isEmpty() ? "no consta" : unir(hashes, ", ");
    }

    private static void cambiarEstadoApp(final MainActivity a, final String paquete,
                                         final boolean habilitar, final TextView salida) {
        final Context c = a.ctx();
        List<String> root = indicadoresRoot();
        boolean haySu = false;
        for (String r : root) if (r.endsWith("/su")) haySu = true;
        if (!haySu) {
            String motivo = "No se puede " + (habilitar ? "habilitar" : "deshabilitar") + " " + paquete
                    + " desde esta app: no se encontró binario su visible y no hay shell privilegiado conectado. "
                    + "Android solo permite a una app normal cambiar su propio estado. "
                    + "Sin root, usa «Abrir ajustes de la aplicación» o conecta un shell autorizado en Depuración USB/inalámbrica.";
            anexarTexto(salida, "\n" + motivo + "\n");
            Ui.toast(c, "Sin root/shell privilegiado: no se puede cambiar el estado de otra app.");
            return;
        }
        if (!paquete.matches("[A-Za-z0-9_.]+")) {
            Ui.toast(c, "Nombre de paquete no válido para shell.");
            return;
        }
        confirmar(c, habilitar ? "Habilitar con root" : "Deshabilitar con root",
                "Se pedirá root (su) para ejecutar: pm " + (habilitar ? "enable " : "disable ") + paquete
                        + "\nDeshabilitar una app del sistema puede romper funciones. Continúa solo si es tu dispositivo y sabes qué haces.",
                new Runnable() {
                    public void run() {
                        enHilo(new Runnable() {
                            public void run() {
                                ResultadoExec r = ejecutar(new String[]{
                                        "su", "-c", "pm " + (habilitar ? "enable " : "disable ") + paquete}, 20);
                                anexarTexto(salida, "\nResultado pm " + (habilitar ? "enable" : "disable")
                                        + " (código " + r.codigo + "):\n" + r.salida + "\n");
                            }
                        });
                    }
                });
    }

    private static class ResultadoExec {
        int codigo = -1;
        String salida = "";
    }

    private static ResultadoExec ejecutar(String[] comando, int timeoutSegundos) {
        ResultadoExec resultado = new ResultadoExec();
        Process proceso = null;
        try {
            proceso = new ProcessBuilder(comando).redirectErrorStream(true).start();
            final Process p = proceso;
            final StringBuilder sb = new StringBuilder();
            Thread lector = new Thread(new Runnable() {
                public void run() {
                    try {
                        BufferedReader br = new BufferedReader(
                                new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
                        String linea;
                        while ((linea = br.readLine()) != null) {
                            synchronized (sb) {
                                if (sb.length() < 20000) sb.append(linea).append('\n');
                            }
                        }
                    } catch (Exception ignored) { }
                }
            });
            lector.setDaemon(true);
            lector.start();
            long limite = System.currentTimeMillis() + timeoutSegundos * 1000L;
            while (System.currentTimeMillis() < limite) {
                try {
                    resultado.codigo = proceso.exitValue();
                    break;
                } catch (IllegalThreadStateException e) {
                    Thread.sleep(100);
                }
            }
            if (resultado.codigo == -1) {
                proceso.destroy();
                resultado.salida = "Sin respuesta en " + timeoutSegundos
                        + " s (posible petición de root sin responder). Proceso detenido.";
                return resultado;
            }
            lector.join(1000);
            synchronized (sb) { resultado.salida = sb.toString().trim(); }
            if (resultado.salida.length() == 0) resultado.salida = "(sin salida)";
            return resultado;
        } catch (Exception e) {
            resultado.salida = "No se pudo ejecutar: " + mensajeError(e);
            return resultado;
        } finally {
            if (proceso != null) {
                try { proceso.destroy(); } catch (Exception ignored) { }
            }
        }
    }

    // ------------------------------------------------------------------
    // Archivos elegidos: utilidades
    // ------------------------------------------------------------------

    private static class DatosArchivo {
        String nombre = "";
        long tamanoDeclarado = -1;
        long tamanoReal = 0;
        String sha256 = "";
        byte[] cabecera = new byte[0];       // primeros bytes
        byte[] muestra = new byte[0];        // hasta ~1 MB para cabeceras PE/ELF
        byte[] muestraTexto = new byte[0];   // hasta ~5 MB para escaneo de texto
    }

    private static class EntradaZip {
        String nombre;
        long tamano;
        EntradaZip(String nombre, long tamano) { this.nombre = nombre; this.tamano = tamano; }
    }

    private static String nombreDeUri(Context c, Uri uri) {
        String nombre = "";
        Cursor cursor = null;
        try {
            cursor = c.getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) nombre = seguro(cursor.getString(idx));
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        if (nombre.length() == 0) {
            String seg = uri.getLastPathSegment();
            nombre = seg == null ? "archivo" : seg;
        }
        return nombre;
    }

    private static long tamanoDeUri(Context c, Uri uri) {
        Cursor cursor = null;
        try {
            cursor = c.getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !cursor.isNull(idx)) return cursor.getLong(idx);
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return -1;
    }

    private static DatosArchivo leerArchivo(Context c, Uri uri) throws Exception {
        DatosArchivo d = new DatosArchivo();
        d.nombre = nombreDeUri(c, uri);
        d.tamanoDeclarado = tamanoDeUri(c, uri);
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        ByteArrayOutputStream muestra = new ByteArrayOutputStream();
        ByteArrayOutputStream muestraTexto = new ByteArrayOutputStream();
        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("El proveedor no devolvió contenido para el archivo elegido");
        try {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
                d.tamanoReal += n;
                if (muestra.size() < 1048576) {
                    muestra.write(buf, 0, Math.min(n, 1048576 - muestra.size()));
                }
                if (muestraTexto.size() < 5242880) {
                    muestraTexto.write(buf, 0, Math.min(n, 5242880 - muestraTexto.size()));
                }
            }
        } finally {
            in.close();
        }
        d.sha256 = hex(md.digest());
        d.muestra = muestra.toByteArray();
        d.muestraTexto = muestraTexto.toByteArray();
        int lenCab = Math.min(64, d.muestra.length);
        d.cabecera = Arrays.copyOf(d.muestra, lenCab);
        return d;
    }

    private static File copiarATemporal(Context c, Uri uri, String nombre) throws Exception {
        File dir = new File(c.getCacheDir(), "auditoria");
        if (!dir.exists()) dir.mkdirs();
        String limpio = seguro(nombre).replaceAll("[^A-Za-z0-9._-]", "_");
        if (limpio.length() == 0) limpio = "archivo.bin";
        File destino = new File(dir, System.currentTimeMillis() + "-" + limpio);
        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("El proveedor no devolvió contenido para el archivo elegido");
        OutputStream out = new FileOutputStream(destino);
        try {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            in.close();
            out.close();
        }
        return destino;
    }

    private static List<EntradaZip> listarZip(Context c, Uri uri, int maximo) {
        List<EntradaZip> lista = new ArrayList<EntradaZip>();
        InputStream in = null;
        ZipInputStream zin = null;
        try {
            in = c.getContentResolver().openInputStream(uri);
            if (in == null) return lista;
            zin = new ZipInputStream(in);
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                lista.add(new EntradaZip(e.getName(), e.getSize()));
                if (lista.size() >= maximo) break;
                zin.closeEntry();
            }
        } catch (Exception ignored) {
        } finally {
            try { if (zin != null) zin.close(); } catch (Exception ignored) { }
            try { if (in != null) in.close(); } catch (Exception ignored) { }
        }
        return lista;
    }

    private static byte[] leerEntradaZip(Context c, Uri uri, String nombreContiene, int limite) {
        InputStream in = null;
        ZipInputStream zin = null;
        try {
            in = c.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            zin = new ZipInputStream(in);
            ZipEntry e;
            byte[] buf = new byte[16384];
            while ((e = zin.getNextEntry()) != null) {
                if (e.getName() != null && e.getName().contains(nombreContiene)) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    int n;
                    while ((n = zin.read(buf)) > 0 && out.size() < limite) {
                        out.write(buf, 0, Math.min(n, limite - out.size()));
                    }
                    return out.toByteArray();
                }
                zin.closeEntry();
            }
        } catch (Exception ignored) {
        } finally {
            try { if (zin != null) zin.close(); } catch (Exception ignored) { }
            try { if (in != null) in.close(); } catch (Exception ignored) { }
        }
        return null;
    }

    private static boolean empiezaCon(byte[] datos, int... bytes) {
        if (datos == null || datos.length < bytes.length) return false;
        for (int i = 0; i < bytes.length; i++) {
            if ((datos[i] & 0xff) != bytes[i]) return false;
        }
        return true;
    }

    private static String tipoPorCabecera(byte[] h, String nombre) {
        if (empiezaCon(h, 0x7f, 'E', 'L', 'F')) return "ELF (Linux/Android nativo)";
        if (empiezaCon(h, 'M', 'Z')) return "PE/DOS (Windows EXE/DLL o similar)";
        if (empiezaCon(h, 'P', 'K', 3, 4) || empiezaCon(h, 'P', 'K', 5, 6) || empiezaCon(h, 'P', 'K', 7, 8)) {
            String n = normalizarBusqueda(nombre);
            if (n.endsWith(".apk")) return "ZIP contenedor APK";
            if (n.endsWith(".aab")) return "ZIP contenedor AAB";
            if (n.endsWith(".ipa")) return "ZIP contenedor IPA";
            if (n.endsWith(".jar")) return "ZIP contenedor JAR";
            return "ZIP";
        }
        if (empiezaCon(h, 0xfe, 0xed, 0xfa, 0xce) || empiezaCon(h, 0xfe, 0xed, 0xfa, 0xcf)
                || empiezaCon(h, 0xce, 0xfa, 0xed, 0xfe) || empiezaCon(h, 0xcf, 0xfa, 0xed, 0xfe)
                || empiezaCon(h, 0xca, 0xfe, 0xba, 0xbe)) return "Mach-O (Apple)";
        if (empiezaCon(h, '%', 'P', 'D', 'F')) return "PDF";
        if (empiezaCon(h, 0x89, 'P', 'N', 'G')) return "PNG";
        if (empiezaCon(h, 0xff, 0xd8, 0xff)) return "JPEG";
        if (empiezaCon(h, 0x1f, 0x8b)) return "gzip";
        if (empiezaCon(h, '#', '!')) return "script con shebang (texto)";
        if (empiezaCon(h, 'd', 'e', 'x', '\n')) return "DEX (Android)";
        if (esTexto(h)) return "texto";
        return "binario no identificado por cabecera";
    }

    private static boolean esTexto(byte[] datos) {
        if (datos == null || datos.length == 0) return false;
        int limite = Math.min(datos.length, 4096);
        int imprimibles = 0;
        for (int i = 0; i < limite; i++) {
            int b = datos[i] & 0xff;
            if (b == 0) return false;
            if (b == '\n' || b == '\r' || b == '\t' || (b >= 32 && b < 127) || b >= 128) imprimibles++;
        }
        return imprimibles * 100 / limite >= 90;
    }

    private static String extensionDe(String nombre) {
        String n = seguro(nombre);
        int p = n.lastIndexOf('.');
        return p >= 0 && p < n.length() - 1 ? n.substring(p + 1).toLowerCase(Locale.ROOT) : "";
    }

    // ------------------------------------------------------------------
    // APK / AAB / ZIP
    // ------------------------------------------------------------------

    private static View vistaApk(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        // 042 APK: rejilla 3x4 exacta sobre el analizador real.
        root.addView(cabeceraRejillaAndroid(a, "APK", new String[][]{
                {"asset_aapk_analizar", "Analizar APK", ""},
                {"asset_aapk_manifiesto", "Manifiesto", ""},
                {"asset_aapk_certificado", "Certificado", ""},
                {"asset_aapk_permisos", "Permisos", ""},
                {"asset_aapk_dex", "Código DEX", ""},
                {"asset_aapk_recursos", "Recursos", ""},
                {"asset_aapk_bibliotecas", "Bibliotecas", ""},
                {"asset_aapk_firmas", "Firmas", ""},
                {"asset_aapk_hash", "Hash\nSHA-256", ""},
                {"asset_aapk_comparar", "Comparar", "prox"},
                {"asset_aapk_exportar", "Exportar\ninforme", ""},
                {"asset_aapk_historial", "Historial", ""}},
                new View.OnClickListener[]{
                v -> Ui.toast(c, "Analizar real abajo: marca autorización y selecciona tu APK/AAB/ZIP; no se instala ni se ejecuta"),
                v -> Ui.toast(c, "Manifiesto real en el informe de abajo al analizar el archivo"),
                v -> Ui.toast(c, "Certificado real (SHA-256, titular, validez) en el informe de abajo"),
                v -> Ui.toast(c, "Permisos declarados reales en el informe de abajo"),
                v -> Ui.toast(c, "Entradas DEX reales del paquete en el informe de abajo; DEX suelto aún no"),
                v -> Ui.toast(c, "Recursos/entradas ZIP reales en el informe de abajo"),
                v -> Ui.toast(c, "Bibliotecas nativas lib/ y .so reales en el informe de abajo"),
                v -> Ui.toast(c, "Firmas reales en el informe de abajo al analizar"),
                v -> Ui.toast(c, "Hash SHA-256 real del archivo elegido, en el informe de abajo"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: falta comparar dos APK lado a lado; analiza uno y su informe queda abajo"),
                v -> Ui.toast(c, "Exportar real abajo: Copiar informe APK (evidencia completa)"),
                v -> abrirSeccion(a, "Hallazgos")}));
        root.addView(cabecera(c, "🛡", "APK", "Auditoría FreeLLMAPI",
                "Analiza, detecta riesgos y genera evidencia. Sin instalar ni ejecutar nada.",
                "HERRAMIENTA ANDROID", true));
        final CheckBox auth = checkAutorizacion(c, "El archivo es mío o tengo autorización para analizarlo.");
        final TextView salida = resultado(c, "Sin archivo elegido todavía.");
        final TextView archivoEstado = Ui.tv(c, "Archivo a auditar: no identificado (sin elegir)",
                14, Tema.texto, true);
        final View.OnClickListener elegirListener = new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, auth)) return;
                a.pedirArchivo(new MainActivity.ArchivoCb() {
                    public void ok(final Uri uri, final String nombre) {
                        archivoEstado.setText("Archivo a auditar: " + valor(nombre));
                        salida.setText("Analizando " + valor(nombre) + "…");
                        enHilo(new Runnable() {
                            public void run() {
                                ponerTexto(salida, analizarPaqueteAndroid(c, uri, nombre));
                            }
                        });
                    }
                });
            }
        };

        // Archivo a auditar + formatos
        LinearLayout archivo = Ui.col(c);
        LinearLayout cabArchivo = Ui.row(c);
        cabArchivo.addView(Omega.icono(c, "📄", Omega.CIAN, 44));
        LinearLayout textosArchivo = Ui.col(c);
        textosArchivo.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0);
        textosArchivo.addView(archivoEstado);
        textosArchivo.addView(Ui.tv(c, "Selecciona un paquete o binario · Toca para seleccionar: APK, AAB y ZIP",
                12, Tema.tenue, false));
        cabArchivo.addView(textosArchivo, new LinearLayout.LayoutParams(0, WRAP, 1f));
        cabArchivo.addView(Omega.chipEstado(c, "100% LOCAL", true));
        archivo.addView(cabArchivo);
        archivo.addView(auth);
        archivo.addView(boton(c, "📁  Seleccionar archivo", elegirListener));
        String[] formatos = {"APKS", "XAPK", "DEX", "ODEX", "VDEX", "ART", "JAR", "ELF", "SO"};
        View.OnClickListener[] listenersFormato = new View.OnClickListener[formatos.length];
        for (int i = 0; i < formatos.length; i++) {
            final String formato = formatos[i];
            {
                listenersFormato[i] = accionProximamente(c, formato,
                        "El análisis directo de " + formato + " suelto aún no está conectado; "
                                + "sí se analizan APK, AAB y ZIP (y dentro de ellos DEX/SO como entradas).");
            }
        }
        archivo.addView(chipsFiltro(c, formatos, listenersFormato));
        TextView proxFormatos = Omega.proximamente(c);
        proxFormatos.setGravity(Gravity.START);
        archivo.addView(proxFormatos);
        archivo.addView(Ui.tv(c, "APKS, XAPK, DEX, ODEX, VDEX, ART, JAR, ELF y SO sueltos: aún no. "
                + "APK, AAB y ZIP sí, con análisis real.", 12, Tema.tenue, false));
        root.addView(Ui.tarjeta(c, archivo));

        // Módulos de auditoría
        root.addView(Omega.seccion(c, "Módulos de auditoría", "8 chequeos", null));
        final TextView detalleModulo = tenue(c, "Pulsa un módulo para ver qué comprueba; el informe completo queda en Evidencia.");
        String[][] mods = {
                {"📄", "Manifiesto", "Paquete, versión, SDK y permisos declarados", "en el informe", ""},
                {"▤", "Recursos", "Entradas ZIP y entradas notables", "en el informe", ""},
                {"🏅", "Certificados", "SHA-256 del certificado, titular y validez", "en el informe", ""},
                {"⬢", "Librerías", "ABI nativas en lib/ y archivos .so", "en el informe", ""},
                {"👆", "SHA-256", "Hash real del archivo elegido", "en el informe", ""},
                {"⚠", "Hallazgos", "Depurable, permisos peligrosos, sin manifiesto", "se guardan", ""},
                {"🐛", "CVE", "Vulnerabilidades conocidas del paquete", "GLOBAL CVE", ""},
                {"📋", "Evidencia", "Informe completo copiable", "abajo", ""}
        };
        View.OnClickListener[] listenersMods = new View.OnClickListener[mods.length];
        for (int i = 0; i < mods.length; i++) {
            final String[] m = mods[i];
            if ("CVE".equals(m[1])) {
                listenersMods[i] = new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                };
            } else {
                listenersMods[i] = new View.OnClickListener() {
                    public void onClick(View v) {
                        detalleModulo.setText(m[1] + ": " + m[2]
                                + ". Se comprueba al analizar el archivo y consta en Evidencia.");
                    }
                };
            }
        }
        root.addView(modulos(c, 3, mods, listenersMods));
        root.addView(detalleModulo);

        // Listo para auditar (sin puntuación inventada)
        LinearLayout listo = Ui.col(c);
        LinearLayout filaListo = Ui.row(c);
        filaListo.setGravity(Gravity.TOP);
        Omega.Medidor medidor = new Omega.Medidor(c, 0, "RIESGO", "Sin analizar");
        medidor.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 110), Ui.dp(c, 110)));
        filaListo.addView(medidor);
        LinearLayout textosListo = Ui.col(c);
        textosListo.setPadding(Ui.dp(c, 12), 0, 0, 0);
        textosListo.addView(Ui.tv(c, "Listo para auditar", 16, Tema.texto, true));
        textosListo.addView(Ui.tv(c, "Se analizarán manifiesto, permisos, certificados y librerías. "
                + "CVE: GLOBAL CVE en Hallazgos.", 12, Tema.tenue, false));
        textosListo.addView(filaDato(c, "SHA-256", "— — — (al elegir archivo)"));
        textosListo.addView(filaDato(c, "Hallazgos guardados (Android · APK)",
                String.valueOf(hallazgosDeOrigen("Android · APK").size())));
        textosListo.addView(filaDato(c, "CVE detectados", "ver Hallazgos"));
        filaListo.addView(textosListo, new LinearLayout.LayoutParams(0, WRAP, 1f));
        listo.addView(filaListo);
        root.addView(Ui.tarjeta(c, listo));

        root.addView(tenue(c, "Análisis local · FreeLLMAPI · nada sale de tu dispositivo"));
        root.addView(Omega.seccion(c, "Evidencia", "Informe real", null));
        root.addView(Ui.tarjeta(c, salida));
        root.addView(botonCopiar(c, salida, "Copiar informe APK"));
        root.addView(estadisticas(c, new String[][]{
                {"🔒", "Privado: nada sale del dispositivo"},
                {"⚡", "Rápido: DEX, ELF y SO como entradas"},
                {"📄", "Informe: evidencia copiable"}}));
        return a.envolverViejo(root, 1, "Analizador APK", "Elegir APK, evidencia y hallazgos", "Más  ›  Auditoría  ›  Android  ›  APK  ›  Analizador");
    }

    private static String analizarPaqueteAndroid(Context c, Uri uri, String nombreDado) {
        String origen = "Android · APK";
        File temporal = null;
        try {
            DatosArchivo d = leerArchivo(c, uri);
            String nombre = nombreDado != null && nombreDado.length() > 0 ? nombreDado : d.nombre;
            StringBuilder sb = new StringBuilder();
            sb.append("Archivo: ").append(nombre).append('\n');
            sb.append("Tamaño: ").append(tamanoLegible(d.tamanoReal)).append('\n');
            sb.append("SHA-256: ").append(d.sha256).append('\n');
            sb.append("Tipo por cabecera: ").append(tipoPorCabecera(d.cabecera, nombre)).append('\n');

            List<EntradaZip> entradas = listarZip(c, uri, 5000);
            sb.append("Entradas ZIP leídas: ").append(entradas.size());
            if (entradas.size() >= 5000) sb.append(" (límite de lectura alcanzado)");
            sb.append('\n');
            List<String> notables = new ArrayList<String>();
            Set<String> abis = new LinkedHashSet<String>();
            int dex = 0;
            boolean manifiesto = false;
            boolean bundleConfig = false;
            for (EntradaZip e : entradas) {
                String n = seguro(e.nombre);
                if (n.equals("AndroidManifest.xml") || n.endsWith("/AndroidManifest.xml")
                        || n.equals("base/manifest/AndroidManifest.xml")) manifiesto = true;
                if (n.equals("BundleConfig.pb")) bundleConfig = true;
                if (n.matches("classes[0-9]*\\.dex") || n.matches("base/dex/classes[0-9]*\\.dex")) dex++;
                if (n.startsWith("lib/")) {
                    String[] partes = n.split("/");
                    if (partes.length >= 3) abis.add(partes[1]);
                }
                if (n.startsWith("base/lib/")) {
                    String[] partes = n.split("/");
                    if (partes.length >= 4) abis.add(partes[2]);
                }
                if ((n.startsWith("META-INF/") || n.equals("AndroidManifest.xml")
                        || n.endsWith(".dex") || n.endsWith(".so")) && notables.size() < 60) {
                    notables.add(n + (e.tamano >= 0 ? " (" + tamanoLegible(e.tamano) + ")" : ""));
                }
            }
            sb.append("AndroidManifest.xml presente: ").append(manifiesto ? "sí" : "no consta").append('\n');
            sb.append("Archivos DEX: ").append(dex).append('\n');
            sb.append("ABI nativas en lib/: ").append(abis.isEmpty() ? "ninguna consta" : unir(new ArrayList<String>(abis), ", ")).append('\n');
            if (bundleConfig) sb.append("BundleConfig.pb presente: parece AAB; PackageManager no analiza AAB directamente.\n");
            if (!notables.isEmpty()) {
                sb.append("Entradas notables:\n");
                for (String n : notables) sb.append("  ").append(n).append('\n');
            }

            // PackageManager necesita ruta real: copia temporal en caché privada.
            temporal = copiarATemporal(c, uri, nombre);
            int flags = PackageManager.GET_PERMISSIONS | PackageManager.GET_META_DATA;
            if (Build.VERSION.SDK_INT >= 28) flags |= PackageManager.GET_SIGNING_CERTIFICATES;
            else flags |= PackageManager.GET_SIGNATURES;
            PackageInfo pi = c.getPackageManager().getPackageArchiveInfo(temporal.getAbsolutePath(), flags);
            if (pi == null) {
                sb.append("\nPackageManager.getPackageArchiveInfo: no pudo leerlo como APK");
                sb.append(bundleConfig ? " (esperable en un AAB).\n" : ".\n");
                if (!manifiesto && entradas.size() > 0) {
                    registrarHallazgo("Baja", "ZIP sin AndroidManifest.xml: " + nombre,
                            "SHA-256 " + d.sha256 + ", " + entradas.size() + " entradas",
                            "Confirma que el archivo es el esperado; no parece un APK instalable.",
                            origen);
                }
            } else {
                if (pi.applicationInfo != null) {
                    pi.applicationInfo.sourceDir = temporal.getAbsolutePath();
                    pi.applicationInfo.publicSourceDir = temporal.getAbsolutePath();
                }
                sb.append("\nPaquete: ").append(valor(pi.packageName)).append('\n');
                sb.append("Nombre: ").append(etiquetaApp(c, pi)).append('\n');
                sb.append("Versión: ").append(valor(pi.versionName));
                if (Build.VERSION.SDK_INT >= 28) sb.append(" (código ").append(pi.getLongVersionCode()).append(')');
                else sb.append(" (código ").append(pi.versionCode).append(')');
                sb.append('\n');
                if (pi.applicationInfo != null) {
                    sb.append("targetSdk: ").append(pi.applicationInfo.targetSdkVersion);
                    if (Build.VERSION.SDK_INT >= 24) sb.append(" · minSdk: ").append(pi.applicationInfo.minSdkVersion);
                    sb.append('\n');
                    boolean depurable = (pi.applicationInfo.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
                    sb.append("Depurable: ").append(depurable ? "sí" : "no").append('\n');
                    if (depurable) {
                        registrarHallazgo("Alta", "APK depurable: " + valor(pi.packageName),
                                nombre + " · SHA-256 " + d.sha256,
                                "No distribuyas un APK depurable; compila en modo producción.",
                                origen);
                    }
                }
                List<String> peligrosos = new ArrayList<String>();
                sb.append("Permisos declarados: ")
                        .append(pi.requestedPermissions == null ? 0 : pi.requestedPermissions.length).append('\n');
                if (pi.requestedPermissions != null) {
                    for (String permiso : pi.requestedPermissions) {
                        boolean peligroso = esPermisoPeligroso(c, permiso);
                        if (peligroso) peligrosos.add(permiso);
                        sb.append("  ").append(permiso).append(peligroso ? "  (peligroso)" : "").append('\n');
                    }
                }
                if (!peligrosos.isEmpty()) {
                    registrarHallazgo("Media", "APK con permisos peligrosos: " + valor(pi.packageName),
                            nombre + " declara: " + unir(peligrosos, ", "),
                            "Comprueba que cada permiso peligroso es imprescindible y se pide en contexto.",
                            origen);
                }
                sb.append("Certificado SHA-256: ").append(certificadosDe(pi)).append('\n');
                sb.append(detalleCertificado(pi));
                sb.append("CVE: paquete y versión constan; GLOBAL CVE lo evalúa en Hallazgos.\n");
            }
            sb.append("\nPrimeras entradas:\n");
            for (int i = 0; i < entradas.size() && i < 80; i++) {
                EntradaZip e = entradas.get(i);
                sb.append("  ").append(e.nombre)
                        .append(e.tamano >= 0 ? " (" + tamanoLegible(e.tamano) + ")" : "").append('\n');
            }
            if (entradas.size() > 80) sb.append("  … y ").append(entradas.size() - 80).append(" más\n");
            return sb.toString();
        } catch (Exception e) {
            return "No se pudo analizar el archivo: " + mensajeError(e);
        } finally {
            if (temporal != null) {
                try { temporal.delete(); } catch (Exception ignored) { }
            }
        }
    }

    private static String detalleCertificado(PackageInfo pi) {
        try {
            Signature[] firmas = null;
            if (Build.VERSION.SDK_INT >= 28 && pi.signingInfo != null) {
                firmas = pi.signingInfo.hasMultipleSigners()
                        ? pi.signingInfo.getApkContentsSigners()
                        : pi.signingInfo.getSigningCertificateHistory();
            }
            if ((firmas == null || firmas.length == 0) && pi.signatures != null) firmas = pi.signatures;
            if (firmas == null || firmas.length == 0 || firmas[0] == null) {
                return "Certificado: no disponible vía PackageManager.\n";
            }
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            Certificate cert = cf.generateCertificate(new ByteArrayInputStream(firmas[0].toByteArray()));
            if (cert instanceof X509Certificate) {
                X509Certificate x = (X509Certificate) cert;
                return "Titular certificado: " + x.getSubjectDN().getName() + "\n"
                        + "Emisor certificado: " + x.getIssuerDN().getName() + "\n"
                        + "Validez certificado: " + x.getNotBefore() + " → " + x.getNotAfter() + "\n";
            }
            return "Certificado presente, tipo " + cert.getType() + ".\n";
        } catch (Exception e) {
            return "Certificado: no comprobable (" + mensajeError(e) + ").\n";
        }
    }

    // ------------------------------------------------------------------
    // Ecosistema Android (informativo, sin ejecutar nada)
    // ------------------------------------------------------------------


    // ------------------------------------------------------------------
    // 045-056 clonadas: hero + filas exactas de cada imagen sobre el
    // modulo real existente (vistaEcoOpcion), conservado debajo integro.
    // Datos reales en el hero; PRÓXIMAMENTE rojo bajo el nombre con
    // motivo donde no hay capacidad. Nunca se ejecuta root, no se
    // desbloquea el bootloader y no se flashea nada.
    // ------------------------------------------------------------------

    private static void abrirEcoClon(final MainActivity a, final String nombre) {
        a.mostrar(envolverConVolver(a, nombre, vistaEcoClon(a, nombre),
                new Runnable() {
                    public void run() {
                        a.mostrar(envolver(a, "Ecosistema Android",
                                vistaEcosistemaAndroid(a)), "Ecosistema Android");
                    }
                }, true, "← Volver a Ecosistema Android"), nombre);
    }

    /** Mismo modulo real de Ecosistema Android, para conservarlo debajo. */
    private static String[] moduloEco(String nombre) {
        if ("Root".equals(nombre)) return new String[]{"🛡", "Root",
                "Acceso total, Magisk, KernelSU y gestión de permisos.", "SISTEMA", "prox",
                "Magisk: root con módulos y parcheo de boot/init_boot en muchos dispositivos. KernelSU: root a nivel de kernel (GKI o integrado). APatch: parcheando el kernel (KernelPatch). Estado aquí: no comprobado; los indicadores visibles están arriba. Requiere en la práctica bootloader desbloqueado y copia previa. Ejecución root aún no conectada."};
        if ("Bootloader".equals(nombre)) return new String[]{"🔓", "Bootloader",
                "Desbloqueo, estado, Fastboot y seguridad.", "SISTEMA", "prox",
                "Desbloquear suele borrar datos y puede afectar a atestación e integridad. Aquí solo se leen propiedades si Android las expone (Verified Boot, flash.locked, vbmeta); si no constan, queda «no comprobable». No se desbloquea nada."};
        if ("Vulnerabilidades".equals(nombre)) return new String[]{"⚠", "Vulnerabilidades",
                "CVEs, parches de seguridad y análisis de riesgos.", "SEGURIDAD", "",
                "GLOBAL CVE evalúa este dispositivo con OSV/NVD/KEV/EPSS/GitHub/CIRCL/EUVD y caché offline; el parche real consta en el perfil de arriba y el semáforo en Hallazgos."};
        if ("Custom ROM".equals(nombre)) return new String[]{"🤖", "Custom ROM",
                "LineageOS, crDroid, EvolutionX, InfinityX y más.", "DESARROLLO", "prox",
                "Sistemas alternativos por dispositivo. Estado aquí: informativo. Antes de cualquier cambio: copia completa, imagen de vuelta a stock, batería y guía oficial del modelo exacto. Abajo puedes subir una ROM solo para identificarla; instalar/flashear aún no está conectado."};
        if ("Recovery".equals(nombre)) return new String[]{"↻", "Recovery",
                "TWRP, OrangeFox, backups y flasheo.", "SISTEMA", "prox",
                "Recovery para copias e instalación de ZIP. Estado aquí: no comprobable sin reiniciar a recovery. Debe ser la imagen exacta del dispositivo. Abajo puedes identificar una recovery.img; flashearla aún no está conectado."};
        if ("Firmware".equals(nombre)) return new String[]{"⬢", "Firmware",
                "Stock ROM, drivers y versiones oficiales.", "SISTEMA", "prox",
                "Firmware oficial solo del fabricante para el modelo y región exactos. Aquí no se descarga ni se flashea firmware; la compilación actual consta arriba. Abajo puedes identificar un firmware/payload.bin."};
        if ("Kernel".equals(nombre)) return new String[]{"⚛", "Kernel",
                "Compilación, módulos, overclock y tuning.", "DESARROLLO", "prox",
                "La versión observable consta arriba; el kernel exacto y su configuración no siempre son legibles sin privilegios. KernelSU/APatch dependen de él. Abajo puedes identificar una imagen boot/init_boot."};
        if ("Particiones".equals(nombre)) return new String[]{"🧩", "Particiones",
                "boot, recovery, vbmeta, super_empty, sparse y extraer .img.", "SISTEMA", "prox",
                "Inspector de particiones: una imagen .img por partición (boot, init_boot, recovery, vendor_boot, vbmeta, super_empty), coincidencia por nombre, sparse splitting y extraer .img de un ZIP. Identificar archivo funciona abajo; flashear la partición aún no está conectado y no se toca ninguna partición de este teléfono."};
        if ("Sideload".equals(nombre)) return new String[]{"📲", "Sideload",
                "ADB Sideload: GApps, Magisk, KernelSU y OTA de recovery.", "SISTEMA", "prox",
                "ADB Sideload por USB OTG hacia un objetivo propio/autorizado en modo sideload. Identificar el ZIP funciona abajo; el protocolo sideload-host aún no está conectado y no se instala nada."};
        if ("Archivos".equals(nombre)) return new String[]{"🗂", "Archivos",
                "Explorador ADB/Recovery/MTP host ↔ objetivo.", "UTILIDADES", "prox",
                "Explorador entre este teléfono (host) y el objetivo por ADB, Recovery o MTP. Aún no conectado: falta cliente ADB/MTP verificado y autorización del objetivo. El almacenamiento real de este equipo consta arriba."};
        if ("Repositorios".equals(nombre)) return new String[]{"🗄", "Repositorios",
                "Fuentes, mirrors y paquetes verificados.", "DESARROLLO", "prox",
                "Sin catálogo de repositorios verificado en la app: no se afirma ninguna fuente activa ni sincronizada. Usa solo fuentes oficiales del proyecto y comprueba hashes publicados."};
        if ("Compatibilidad".equals(nombre)) return new String[]{"⬡", "Compatibilidad",
                "Modelos, Android y requisitos por módulo.", "SISTEMA", "prox",
                "Compatibilidad por proyecto no comprobada para este modelo/compilación exactos en la fuente oficial; los datos reales de este equipo constan arriba. Confírmala antes de cualquier paso."};
        if ("Diagnóstico".equals(nombre)) return new String[]{"📈", "Diagnóstico",
                "Análisis del dispositivo, batería y rendimiento.", "UTILIDADES", "",
                "El estado observable real (batería, sensores, red, SELinux, cifrado, ADB, Verified Boot) consta arriba y en Dispositivo; no se afirma «sin errores» ni porcentajes inventados."};
        if ("Instalación".equals(nombre)) return new String[]{"⬇", "Instalación",
                "Guías paso a paso para flasheo seguro.", "GUÍAS", "prox",
                "Guía general: copia completa, batería cargada, imagen de vuelta a stock, guía oficial del modelo exacto y confirmación antes de cada paso destructivo. Identificar un archivo sí, abajo; instalar/flashear aún no está conectado y no se instala nada."};
        if ("Restauración".equals(nombre)) return new String[]{"↺", "Restauración",
                "Backups, unbrick y recuperación de sistema.", "SISTEMA", "prox",
                "Restaurar exige firmware oficial exacto y modo de descarga/fastboot verificados. Sin copia comprobada no se afirma ningún punto de restauración; aquí no se ejecuta ninguna restauración."};
        if ("IA".equals(nombre)) return new String[]{"🧠", "IA",
                "Asistente FreeLLMAPI para dudas y scripts.", "FreeLLMAPI", "",
                "Pregunta a la IA de FreeLLMAPI en el chat y gestiona la IA local en su apartado. La inferencia GGUF en el dispositivo sigue PRÓXIMAMENTE hasta tener runtime llama.cpp ARM64 verificado; no se finge respuesta local."};
        return new String[]{"🧰", "Herramientas",
                "ADB, Fastboot, Platform-Tools y utilidades.", "UTILIDADES", "prox",
                "ADB/Fastboot reales aún no conectados: falta cliente ADB/Fastboot en la app y autorización del otro aparato. La terminal local y la detección USB de abajo sí funcionan."};
    }

    private static LinearLayout tituloClonEco(Context c, String titulo) {
        LinearLayout col = Ui.col(c);
        TextView migas = Ui.tv(c, "Más  ›  Auditoría  ›  Android  ›  Ecosistema Android  ›  "
                + titulo, 13, Omega.CIAN, true);
        migas.setPadding(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 2));
        col.addView(migas);
        TextView t = Ui.tv(c, titulo, 30, Tema.texto, true);
        t.setPadding(Ui.dp(c, 4), 0, Ui.dp(c, 4), Ui.dp(c, 6));
        col.addView(t);
        return col;
    }

    private static LinearLayout tituloClonMigas(Context c, String migas,
            String titulo) {
        LinearLayout col = Ui.col(c);
        TextView m = Ui.tv(c, migas, 13, Omega.CIAN, true);
        m.setPadding(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 2));
        col.addView(m);
        TextView t = Ui.tv(c, titulo, 30, Tema.texto, true);
        t.setPadding(Ui.dp(c, 4), 0, Ui.dp(c, 4), Ui.dp(c, 6));
        col.addView(t);
        return col;
    }

    private static String paqueteInstalado(Context c, String paquete) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(paquete, 0);
            return pi.versionName == null ? "instalado" : "instalado · v" + pi.versionName;
        } catch (Exception e) {
            return null;
        }
    }

    private static View.OnClickListener proxEco(final Context c, final String motivo) {
        return new View.OnClickListener() {
            public void onClick(View v) {
                Ui.toast(c, "PRÓXIMAMENTE: " + motivo);
            }
        };
    }


    /** Tile 053-056: rejilla 2 columnas exacta de la imagen (asset,
     *  nombre, PRÓXIMAMENTE rojo bajo el nombre si falta capacidad,
     *  subtítulo, flecha). */
    private static View tileEco2(Context c, String asset, String nombre,
            String sub, boolean prox, View.OnClickListener accion) {
        LinearLayout fila = Ui.row(c);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setBackground(Clon.cristal(c, Clon.CIAN, 18f, false));
        fila.setPadding(Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 6), Ui.dp(c, 8));
        if (Clon.hayAsset(c, asset)) fila.addView(Clon.asset(c, asset, 54));
        LinearLayout textos = Ui.col(c);
        textos.setPadding(Ui.dp(c, 8), 0, Ui.dp(c, 2), 0);
        textos.addView(Ui.tv(c, nombre, 15, Tema.texto, true));
        if (prox) {
            TextView p = Omega.proximamente(c);
            p.setGravity(Gravity.START);
            textos.addView(p);
        }
        if (sub != null) textos.addView(Ui.tv(c, sub, 11, Tema.tenue, false));
        fila.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
        fila.addView(Ui.tv(c, "›", 18, Omega.CIAN, true));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, Ui.dp(c, prox ? 116 : 100), 1f);
        lp.setMargins(Ui.dp(c, 4), Ui.dp(c, 5), Ui.dp(c, 4), Ui.dp(c, 5));
        fila.setLayoutParams(lp);
        fila.setOnClickListener(accion);
        Clon.animarPresion(fila);
        return fila;
    }

    private static View filaEco2(Context c, View izq, View der) {
        LinearLayout fila = Ui.row(c);
        fila.addView(izq);
        fila.addView(der);
        return fila;
    }

    /** Dos botones grandes 053-056 (azul y violeta de la imagen). */
    private static View botonesEco2(Context c, String izqTexto,
            View.OnClickListener izqAccion, String derTexto,
            View.OnClickListener derAccion) {
        LinearLayout fila = Ui.row(c);
        Button b1 = Ui.btn(c, izqTexto, true, izqAccion);
        b1.setTextSize(15);
        b1.setBackground(Clon.botonRelleno(c, Clon.CIAN, Clon.AZUL, 18f));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                0, Ui.dp(c, 64), 1f);
        lp1.setMargins(Ui.dp(c, 4), Ui.dp(c, 10), Ui.dp(c, 4), Ui.dp(c, 10));
        b1.setLayoutParams(lp1);
        Clon.animarPresion(b1);
        fila.addView(b1);
        Button b2 = Ui.btn(c, derTexto, true, derAccion);
        b2.setTextSize(15);
        b2.setBackground(Clon.botonRelleno(c, Clon.VIOLETA, Clon.CIAN, 18f));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                0, Ui.dp(c, 64), 1f);
        lp2.setMargins(Ui.dp(c, 4), Ui.dp(c, 10), Ui.dp(c, 4), Ui.dp(c, 10));
        b2.setLayoutParams(lp2);
        Clon.animarPresion(b2);
        fila.addView(b2);
        return fila;
    }

    /** Porcentaje real de almacenamiento interno usado (StatFs), o -1. */
    private static int almacenamientoUsadoPct() {
        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getPath());
            long total = st.getTotalBytes();
            if (total <= 0) return -1;
            return (int) Math.round(100.0 * (total - st.getAvailableBytes()) / total);
        } catch (Exception e) {
            return -1;
        }
    }

    private static String textoAlmacenamiento() {
        int pct = almacenamientoUsadoPct();
        return pct < 0 ? "Almacenamiento no comprobable desde aquí"
                : "Almacenamiento usado real: " + pct + "% (StatFs)";
    }

    private static String textoRamReal(Context c) {
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(
                    Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                return tamanoLegible(mi.totalMem) + " total · "
                        + tamanoLegible(mi.availMem) + " disponible";
            }
        } catch (Exception e) { }
        return "RAM no comprobable desde aquí";
    }

    private static String textoBateriaReal(Context c) {
        try {
            Intent bat = c.registerReceiver(null, new android.content.IntentFilter(
                    Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                int nivel = bat.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
                int escala = bat.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1);
                int temp = bat.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, -1);
                if (nivel >= 0 && escala > 0) {
                    return "Nivel " + Math.round(100f * nivel / escala) + "%"
                            + (temp >= 0 ? " · " + (temp / 10f) + " °C" : "");
                }
            }
        } catch (Exception e) { }
        return "Batería no comprobable desde aquí";
    }

    private static String textoSensoresReal(Context c) {
        try {
            android.hardware.SensorManager sm = (android.hardware.SensorManager)
                    c.getSystemService(Context.SENSOR_SERVICE);
            if (sm != null) return sm.getSensorList(
                    android.hardware.Sensor.TYPE_ALL).size()
                    + " sensor(es) visibles";
        } catch (Exception e) { }
        return "Sensores no comprobables desde aquí";
    }

    private static String textoRedReal(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(
                    Context.CONNECTIVITY_SERVICE);
            Network activa = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities cap = (cm == null || activa == null) ? null
                    : cm.getNetworkCapabilities(activa);
            if (cap == null) return "Sin red activa comprobable";
            return cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi activo"
                    : cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                            ? "Datos móviles activos" : "Red activa (otro transporte)";
        } catch (Exception e) {
            return "Red no comprobable desde aquí";
        }
    }

    private static View vistaEcoClon(final MainActivity a, String nombre) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonEco(c, nombre));
        if ("Root".equals(nombre)) {
            // 045 Root: hero Estado root con indicadores reales, no
            // «Verificado» de la imagen; 7 filas exactas.
            List<String> ind = indicadoresRoot();
            root.addView(heroClon(c, "asset_aroot_hero", "Estado root",
                    "Acceso de superusuario",
                    ind.isEmpty()
                            ? "Sin indicadores visibles · root no comprobable sin su"
                            : "Indicadores visibles: " + unir(ind, ", ")));
            final String magisk = paqueteInstalado(c, "com.topjohnwu.magisk");
            final String ksu = paqueteInstalado(c, "me.weishu.kernelsu");
            final String apatch = paqueteInstalado(c, "me.bmax.apatch");
            root.addView(filaClonLista(c, "asset_aroot_magisk", "Magisk",
                    "Gestión root y módulos", true, null,
                    proxEco(c, "gestión Magisk no conectada sin privilegios; app Magisk "
                            + (magisk == null ? "no detectada" : magisk)
                            + ". No se ejecuta root")));
            root.addView(filaClonLista(c, "asset_aroot_kernelsu", "KernelSU",
                    "Root a nivel de kernel", true, null,
                    proxEco(c, "gestión KernelSU no conectada sin privilegios; app KernelSU "
                            + (ksu == null ? "no detectada" : ksu)
                            + ". No se ejecuta root")));
            root.addView(filaClonLista(c, "asset_aroot_apatch", "APatch",
                    "Parcheo del kernel", true, null,
                    proxEco(c, "parcheo APatch no conectado; app APatch "
                            + (apatch == null ? "no detectada" : apatch)
                            + ". No se parchea el kernel")));
            root.addView(filaClonLista(c, "asset_aroot_permisos", "Permisos su",
                    "Aplicaciones autorizadas", true, null,
                    proxEco(c, "las autorizaciones su no son legibles sin privilegios; no se concede ni revoca nada")));
            root.addView(filaClonLista(c, "asset_aroot_modulos", "Módulos",
                    "Módulos instalados", true, null,
                    proxEco(c, "módulos root no enumerables sin privilegios; no se instala ninguno")));
            root.addView(filaClonLista(c, "asset_aroot_ocultar", "Ocultar root",
                    "Lista de denegación", true, null,
                    proxEco(c, "ocultar root exige el gestor root con privilegios; no se modifica ninguna lista")));
            root.addView(filaClonLista(c, "asset_aroot_integridad",
                    "Verificar integridad", "Play Integrity y SafetyNet", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "Play Integrity no comprobable desde aquí; "
                                    + "estado observable real en Dispositivo");
                            a.mostrar(envolver(a, "Dispositivo Android",
                                    vistaDispositivo(a)), "Dispositivo Android");
                        }
                    }));
        } else if ("Bootloader".equals(nombre)) {
            // 046 Bootloader: hero con propiedades reales, no
            // «Bloqueado» fijo de la imagen; 7 filas exactas.
            String verified = propiedadSistema("ro.boot.verifiedbootstate");
            String flashLocked = propiedadSistema("ro.boot.flash.locked");
            String vbmeta = propiedadSistema("ro.boot.vbmeta.device_state");
            boolean consta = verified.length() > 0 || flashLocked.length() > 0
                    || vbmeta.length() > 0;
            root.addView(heroClon(c, "asset_aboot_hero", "Estado del bootloader",
                    "green".equals(verified) ? "Arranque verificado activo"
                            : "Estado observable sin privilegios",
                    consta ? "Verified Boot: " + (verified.length() == 0 ? "no consta" : verified)
                            + " · flash.locked: " + (flashLocked.length() == 0 ? "no consta" : flashLocked)
                            + " · vbmeta: " + (vbmeta.length() == 0 ? "no consta" : vbmeta)
                            : "No comprobable sin privilegios ni modo fastboot"));
            root.addView(filaClonLista(c, "asset_aboot_desbloquear", "Desbloquear",
                    "Guía paso a paso", true, null,
                    proxEco(c, "no se desbloquea desde aquí: depende del fabricante, borra datos y exige el procedimiento oficial del modelo exacto; guía informativa abajo")));
            root.addView(filaClonLista(c, "asset_aboot_bloquear", "Bloquear",
                    "Restaurar bloqueo OEM", true, null,
                    proxEco(c, "no se bloquea desde aquí: exige firmware oficial exacto y fastboot verificado")));
            root.addView(filaClonLista(c, "asset_aboot_fastboot", "Fastboot",
                    "Modo fastboot y comandos", true, null,
                    proxEco(c, "falta cliente Fastboot verificado y objetivo autorizado conectado; detectar USB sí, abajo")));
            root.addView(filaClonLista(c, "asset_aboot_fastbootd", "Fastbootd",
                    "Particiones dinámicas", true, null,
                    proxEco(c, "falta cliente FastbootD verificado; no se toca ninguna partición")));
            root.addView(filaClonLista(c, "asset_aboot_oem", "Desbloqueo OEM",
                    "Ajuste de desarrollador", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            try {
                                Intent i = new Intent(
                                        Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                c.startActivity(i);
                            } catch (Exception e) {
                                Ui.toast(c, "No se pudo abrir Ajustes de desarrollador: "
                                        + mensajeError(e));
                            }
                        }
                    }));
            root.addView(filaClonLista(c, "asset_aboot_verified", "Verified Boot",
                    "Cadena de arranque segura", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            a.mostrar(envolver(a, "Dispositivo Android",
                                    vistaDispositivo(a)), "Dispositivo Android");
                        }
                    }));
            root.addView(filaClonLista(c, "asset_aboot_copia", "Copia de seguridad",
                    "Antes de desbloquear", true, null,
                    proxEco(c, "copia completa previa no conectada sin privilegios/recovery; no se afirma ninguna copia")));
        } else if ("Vulnerabilidades".equals(nombre)) {
            // 047 Vulnerabilidades: hero Escaneo CVE con conteo real
            // de críticos guardados, no «3 críticos» de la imagen.
            int[] n = contarSeveridades(hallazgosGuardados());
            String parche = Build.VERSION.SDK_INT >= 23
                    ? valor(Build.VERSION.SECURITY_PATCH) : "no comprobable";
            root.addView(heroClon(c, "asset_avuln_hero", "Escaneo CVE",
                    "Boletín de seguridad Android",
                    n[0] + " crítico(s) guardado(s) · parche " + parche));
            root.addView(filaClonLista(c, "asset_avuln_parche", "Parche de seguridad",
                    "Nivel de parche actual", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "Parche de seguridad real: " + parche
                                    + " · Android " + valor(Build.VERSION.RELEASE));
                        }
                    }));
            root.addView(filaClonLista(c, "asset_avuln_kernel", "Kernel",
                    "Versión y CVEs del kernel", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            String k = System.getProperty("os.version", "");
                            Ui.toast(c, "Kernel observable: "
                                    + (k.length() == 0 ? "no comprobable" : k)
                                    + " · CVEs en Hallazgos (GLOBAL CVE)");
                        }
                    }));
            root.addView(filaClonLista(c, "asset_avuln_selinux", "SELinux",
                    "Modo enforcing o permisivo", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "SELinux real: " + (selinuxActivado()
                                    ? (selinuxEnforcing() ? "activado y enforcing"
                                            : "activado pero NO enforcing")
                                    : "no activado"));
                        }
                    }));
            root.addView(filaClonLista(c, "asset_avuln_criticos", "Hallazgos críticos",
                    "Riesgo alto y medio", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                    }));
            root.addView(filaClonLista(c, "asset_avuln_cvss", "Informe CVSS",
                    "Puntuación de severidad", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                    }));
            root.addView(filaClonLista(c, "asset_avuln_exploits", "Exploits conocidos",
                    "Base de datos CVE", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                    }));
            root.addView(filaClonLista(c, "asset_avuln_recomendaciones",
                    "Recomendaciones", "Cómo mitigar riesgos", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) { abrirSeccion(a, "Plan"); }
                    }));
        } else if ("Custom ROM".equals(nombre)) {
            // 048 Custom ROM: hero ROM actual con compilación real,
            // no «Oficial» fijo de la imagen; 7 filas exactas.
            root.addView(heroClon(c, "asset_acrom_hero", "ROM actual",
                    "Sistema instalado en el dispositivo",
                    "Compilación real: " + valor(Build.DISPLAY) + " · "
                            + valor(Build.MANUFACTURER) + " " + valor(Build.MODEL)));
            root.addView(filaClonLista(c, "asset_acrom_lineage", "LineageOS",
                    "ROM ligera y privada", true, null,
                    proxEco(c, "sin catálogo verificado por dispositivo ni flasheo conectado; identificar una ROM sí, abajo")));
            root.addView(filaClonLista(c, "asset_acrom_pixel", "Pixel Experience",
                    "Experiencia Pixel pura", true, null,
                    proxEco(c, "sin catálogo verificado por dispositivo ni flasheo conectado; identificar una ROM sí, abajo")));
            root.addView(filaClonLista(c, "asset_acrom_crdroid", "crDroid",
                    "Personalización avanzada", true, null,
                    proxEco(c, "sin catálogo verificado por dispositivo ni flasheo conectado; identificar una ROM sí, abajo")));
            root.addView(filaClonLista(c, "asset_acrom_descargar", "Descargar ROM",
                    "Catálogo por dispositivo", true, null,
                    proxEco(c, "sin catálogo de ROMs verificado para el modelo exacto; no se descarga ni se flashea nada")));
            root.addView(filaClonLista(c, "asset_acrom_gapps", "GApps",
                    "Paquete de Google Apps", true, null,
                    proxEco(c, "instalar GApps exige recovery/sideload verificado; identificar el ZIP sí, abajo")));
            root.addView(filaClonLista(c, "asset_acrom_nandroid", "Copia Nandroid",
                    "Respaldo completo", true, null,
                    proxEco(c, "copia Nandroid exige recovery con privilegios; no se afirma ningún respaldo")));
            root.addView(filaClonLista(c, "asset_acrom_ota", "Actualizaciones OTA",
                    "Comprobar actualizaciones", true, null,
                    proxEco(c, "OTA del sistema no comprobable desde aquí; la actualización de FreeLLMAPI va en Ajustes")));
        } else if ("Recovery".equals(nombre)) {
            // 049 Recovery: hero Estado de Recovery honesto (no el
            // check de la imagen); 6 filas exactas.
            root.addView(heroClon(c, "asset_arec_hero", "Estado de Recovery",
                    "Comprobar antes de modificar",
                    "No comprobable sin reiniciar a recovery · compilación real: "
                            + valor(Build.DISPLAY)));
            root.addView(filaClonLista(c, "asset_arec_actual", "Recovery actual",
                    "Tipo y versión detectados", true, null,
                    proxEco(c, "tipo/versión del recovery no legibles sin reiniciar a recovery ni privilegios; identificar una recovery.img sí, abajo")));
            root.addView(filaClonLista(c, "asset_arec_copia", "Copia de seguridad",
                    "Crear copia completa", true, null,
                    proxEco(c, "copia completa exige recovery con privilegios conectado y verificado; no se afirma ninguna copia")));
            root.addView(filaClonLista(c, "asset_arec_restaurar", "Restaurar copia",
                    "Recuperar una copia guardada", true, null,
                    proxEco(c, "restaurar exige recovery verificado y copia previa comprobada; no se restaura nada")));
            root.addView(filaClonLista(c, "asset_arec_zip", "Instalar ZIP",
                    "Elegir archivo para instalar", true, null,
                    proxEco(c, "falta protocolo ADB sideload-host/recovery verificado; identificar el ZIP sí, abajo. No se instala nada")));
            root.addView(filaClonLista(c, "asset_arec_cache", "Borrar caché",
                    "Limpiar caché del sistema", true, null,
                    proxEco(c, "la caché del sistema no es borrable sin privilegios/recovery; no se borra nada")));
            root.addView(filaClonLista(c, "asset_arec_reiniciar", "Reiniciar en Recovery",
                    "Entrar en modo recuperación", true, null,
                    proxEco(c, "reiniciar a recovery exige privilegios o ADB autorizado; no se reinicia este teléfono")));
        } else if ("Firmware".equals(nombre)) {
            // 050 Firmware: hero Versión instalada real; 6 filas.
            String parcheFw = Build.VERSION.SDK_INT >= 23
                    ? valor(Build.VERSION.SECURITY_PATCH) : "no comprobable";
            root.addView(heroClon(c, "asset_afirm_hero", "Versión instalada",
                    "Comprobar el firmware actual",
                    "Compilación real: " + valor(Build.DISPLAY) + " · parche " + parcheFw));
            root.addView(filaClonLista(c, "asset_afirm_buscar", "Buscar actualización",
                    "Comprobar versión nueva", true, null,
                    proxEco(c, "OTA del sistema no comprobable desde aquí; la actualización de FreeLLMAPI va en Ajustes")));
            root.addView(filaClonLista(c, "asset_afirm_descargar", "Descargar firmware",
                    "Obtener paquete oficial", true, null,
                    proxEco(c, "sin catálogo oficial verificado para el modelo/región exactos; no se descarga firmware")));
            root.addView(filaClonLista(c, "asset_afirm_verificar", "Verificar firma",
                    "Comprobar integridad y firma", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "Identifica el firmware/payload.bin y su hash "
                                    + "en el módulo de abajo; la firma OTA no se "
                                    + "valida sin la clave del fabricante");
                        }
                    }));
            root.addView(filaClonLista(c, "asset_afirm_copia", "Copia previa",
                    "Guardar copia antes de instalar", true, null,
                    proxEco(c, "copia completa previa no conectada sin privilegios/recovery; no se afirma ninguna copia")));
            root.addView(filaClonLista(c, "asset_afirm_instalar", "Instalar firmware",
                    "Aplicar el paquete elegido", true, null,
                    proxEco(c, "falta motor payload.bin/Fastboot verificado y firmware exacto del modelo; no se instala nada")));
            root.addView(filaClonLista(c, "asset_afirm_historial", "Historial",
                    "Versiones instaladas", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                    }));
        } else if ("Kernel".equals(nombre)) {
            // 051 Kernel: hero Versión del kernel real (os.version).
            final String kern = System.getProperty("os.version", "");
            root.addView(heroClon(c, "asset_akern_hero", "Versión del kernel",
                    "Núcleo detectado en el dispositivo",
                    kern.length() == 0 ? "Kernel no comprobable desde aquí"
                            : "Kernel observable: " + kern));
            root.addView(filaClonLista(c, "asset_akern_configuracion", "Configuración",
                    "Opciones compiladas del núcleo", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            boolean cfg = new File("/proc/config.gz").canRead();
                            Ui.toast(c, cfg
                                    ? "/proc/config.gz legible en este dispositivo"
                                    : "Configuración del kernel no legible sin privilegios (/proc/config.gz no accesible)");
                        }
                    }));
            root.addView(filaClonLista(c, "asset_akern_modulos", "Módulos",
                    "Módulos cargados y disponibles", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, new File("/proc/modules").canRead()
                                    ? "/proc/modules legible en este dispositivo"
                                    : "Módulos del kernel no enumerables sin privilegios (/proc/modules no accesible)");
                        }
                    }));
            root.addView(filaClonLista(c, "asset_akern_registro", "Registro del kernel",
                    "Mensajes recientes del sistema", true, null,
                    proxEco(c, "dmesg/registro del kernel no accesible sin privilegios; no se inventa ningún mensaje")));
            root.addView(filaClonLista(c, "asset_akern_rendimiento", "Rendimiento",
                    "Frecuencias y gobernador", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "Núcleos reales: "
                                    + Runtime.getRuntime().availableProcessors()
                                    + " · frecuencias/gobernador no legibles sin privilegios en la mayoría de dispositivos");
                        }
                    }));
            root.addView(filaClonLista(c, "asset_akern_seguridad", "Seguridad",
                    "Protecciones del núcleo", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "SELinux real: " + (selinuxActivado()
                                    ? (selinuxEnforcing() ? "activado y enforcing"
                                            : "activado pero NO enforcing")
                                    : "no activado"));
                        }
                    }));
            root.addView(filaClonLista(c, "asset_akern_diagnostico", "Diagnóstico",
                    "Comprobar estado y errores", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            a.mostrar(envolver(a, "Dispositivo Android",
                                    vistaDispositivo(a)), "Dispositivo Android");
                        }
                    }));
        } else if ("Herramientas".equals(nombre)) {
            // 052 Herramientas: hero + 6 filas exactas.
            root.addView(heroClon(c, "asset_aherr_hero", "Herramientas de Android",
                    "Utilidades del ecosistema",
                    "Terminal local y detección USB reales · ADB/Fastboot aún no conectados"));
            root.addView(filaClonLista(c, "asset_aherr_adb", "ADB y Fastboot",
                    "Conexión y comandos del dispositivo", true, null,
                    proxEco(c, "falta cliente ADB/Fastboot verificado y objetivo autorizado; detectar USB OTG sí, abajo")));
            root.addView(filaClonLista(c, "asset_aherr_copia", "Copia y restauración",
                    "Guardar y recuperar datos", true, null,
                    proxEco(c, "copia/restauración completa no conectada sin privilegios/recovery; no se afirma ninguna copia")));
            root.addView(filaClonLista(c, "asset_aherr_explorador", "Explorador de archivos",
                    "Revisar almacenamiento y carpetas", true, null,
                    proxEco(c, "falta cliente ADB/MTP verificado y autorización del objetivo; identificar archivos sí en los módulos")));
            root.addView(filaClonLista(c, "asset_aherr_terminal", "Terminal",
                    "Consola de comandos", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) { a.irA("terminal"); }
                    }));
            root.addView(filaClonLista(c, "asset_aherr_diagnostico", "Diagnóstico",
                    "Comprobar estado del dispositivo", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            a.mostrar(envolver(a, "Dispositivo Android",
                                    vistaDispositivo(a)), "Dispositivo Android");
                        }
                    }));
            root.addView(filaClonLista(c, "asset_aherr_registros", "Registros",
                    "Ver registros y errores", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                    }));

        } else if ("Particiones".equals(nombre)) {
            // 053 Particiones: hero + rejilla 2x4 + 2 botones exactos.
            // Sin «Ranura activa: A / Integridad verificada / 68%» fijos
            // de la imagen: ranura y almacenamiento reales o no consta.
            String ranura = propiedadSistema("ro.boot.slot_suffix");
            root.addView(heroClon(c, "asset_apart_hero", "Particiones",
                    "Mapa del almacenamiento del dispositivo",
                    (ranura.length() == 0
                            ? "Ranura activa no comprobable sin privilegios"
                            : "Ranura activa real: " + ranura)
                            + " · " + textoAlmacenamiento()));
            String motivoPart = "las particiones de este teléfono no son "
                    + "enumerables ni tocables sin privilegios; identificar "
                    + "una .img sí, en el módulo de abajo. No se flashea nada";
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_apart_boot", "boot", "Arranque", true,
                            proxEco(c, motivoPart)),
                    tileEco2(c, "asset_apart_system", "system", "Sistema", true,
                            proxEco(c, motivoPart))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_apart_vendor", "vendor", "Proveedor", true,
                            proxEco(c, motivoPart)),
                    tileEco2(c, "asset_apart_recovery", "recovery", "Recuperación", true,
                            proxEco(c, motivoPart))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_apart_userdata", "userdata", "Datos de usuario",
                            false, new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, textoAlmacenamiento()
                                            + " · detalle en Dispositivo");
                                    a.mostrar(envolver(a, "Dispositivo Android",
                                            vistaDispositivo(a)), "Dispositivo Android");
                                }
                            }),
                    tileEco2(c, "asset_apart_super", "super", "Particiones dinámicas",
                            true, proxEco(c, motivoPart))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_apart_vbmeta", "vbmeta",
                            "Verificación de arranque", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    String vb = propiedadSistema(
                                            "ro.boot.vbmeta.device_state");
                                    Ui.toast(c, vb.length() == 0
                                            ? "vbmeta no comprobable sin privilegios ni fastboot"
                                            : "vbmeta.device_state real: " + vb);
                                }
                            }),
                    tileEco2(c, "asset_apart_copia", "Copia de seguridad",
                            "Respaldar particiones", true,
                            proxEco(c, "respaldar particiones exige privilegios/recovery verificado; no se afirma ninguna copia"))));
            root.addView(botonesEco2(c, "Escanear particiones",
                    proxEco(c, motivoPart),
                    "Exportar mapa",
                    proxEco(c, "sin mapa de particiones legible no hay nada real que exportar; no se inventa ningún mapa")));
        } else if ("Sideload".equals(nombre)) {
            // 054 Sideload: hero + rejilla 2x4 + 2 botones exactos.
            // Sin «ADB conectado / Firma verificada» de la imagen.
            root.addView(heroClon(c, "asset_asidel_hero", "Sideload",
                    "Instalación lateral de paquetes",
                    "ADB sideload-host aún no conectado · progreso real: sin instalación en curso (0%)"));
            String motivoSide = "falta protocolo ADB sideload-host verificado "
                    + "y objetivo propio/autorizado en modo sideload; "
                    + "identificar el ZIP sí, abajo. No se instala nada";
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_asidel_cargar", "Cargar APK",
                            "Seleccionar archivo", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, "Selecciona e identifica el APK/ZIP "
                                            + "en el módulo de abajo; no se instala");
                                }
                            }),
                    tileEco2(c, "asset_asidel_adb", "ADB sideload",
                            "Instalar por USB", true, proxEco(c, motivoSide))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_asidel_recovery", "Recovery",
                            "Modo de recuperación", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    abrirEcoClon(a, "Recovery");
                                }
                            }),
                    tileEco2(c, "asset_asidel_firma", "Firma y hash",
                            "Verificar integridad", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, "Hash e identificación reales del "
                                            + "archivo en el módulo de abajo; la firma "
                                            + "OTA no se valida sin la clave del fabricante");
                                }
                            })));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_asidel_origenes", "Orígenes desconocidos",
                            "Permisos de instalación", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    try {
                                        Intent i = new Intent(Settings
                                                .ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                        c.startActivity(i);
                                    } catch (Exception e) {
                                        Ui.toast(c, "No se pudo abrir el ajuste: "
                                                + mensajeError(e));
                                    }
                                }
                            }),
                    tileEco2(c, "asset_asidel_historial", "Historial",
                            "Instalaciones recientes", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    abrirSeccion(a, "Hallazgos");
                                }
                            })));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_asidel_riesgos", "Riesgos",
                            "Análisis de seguridad", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    abrirEcoClon(a, "Vulnerabilidades");
                                }
                            }),
                    tileEco2(c, "asset_asidel_registro", "Registro",
                            "Salida de la instalación", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    abrirSeccion(a, "Hallazgos");
                                }
                            })));
            root.addView(botonesEco2(c, "Seleccionar archivo",
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "Selecciona e identifica el archivo "
                                    + "en el módulo de abajo; no se instala");
                        }
                    },
                    "Instalar por ADB", proxEco(c, motivoSide)));
        } else if ("Archivos".equals(nombre)) {
            // 055 Archivos: buscador + hero + rejilla 2x4 + 2 botones.
            // Sin «Acceso concedido / 68%» fijos: almacenamiento real.
            EditText buscarArch = Ui.input(c, "🔍  Buscar archivos…", false);
            buscarArch.setSingleLine(true);
            root.addView(buscarArch);
            root.addView(heroClon(c, "asset_aarch_hero", "Archivos",
                    "Explorador del almacenamiento",
                    "Almacenamiento interno · " + textoAlmacenamiento()
                            + " · explorador del objetivo aún no conectado"));
            String motivoArch = "falta cliente ADB/MTP verificado y "
                    + "autorización del objetivo; detectar USB OTG sí, abajo";
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_aarch_descargas", "Descargas",
                            "Archivos descargados", true, proxEco(c, motivoArch)),
                    tileEco2(c, "asset_aarch_documentos", "Documentos",
                            "PDF y texto", true, proxEco(c, motivoArch))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_aarch_imagenes", "Imágenes",
                            "Fotos y capturas", true, proxEco(c, motivoArch)),
                    tileEco2(c, "asset_aarch_copias", "Copias de seguridad",
                            "Respaldos", true,
                            proxEco(c, "copia/restauración completa no conectada sin privilegios/recovery; no se afirma ningún respaldo"))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_aarch_sistema", "Archivos del sistema",
                            "Solo lectura", true,
                            proxEco(c, "los archivos del sistema no son enumerables sin privilegios; no se afirma ningún listado")),
                    tileEco2(c, "asset_aarch_apk", "APK guardados",
                            "Paquetes locales", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    a.mostrar(envolver(a, "APK", vistaApk(a)), "APK");
                                }
                            })));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_aarch_papelera", "Papelera",
                            "Elementos eliminados", true,
                            proxEco(c, "la papelera del sistema/objetivo no es accesible sin cliente verificado; no se borra ni restaura nada")),
                    tileEco2(c, "asset_aarch_permisos", "Permisos",
                            "Acceso a archivos", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    a.mostrar(envolver(a, "Aplicaciones",
                                            vistaApps(a)), "Aplicaciones");
                                }
                            })));
            root.addView(botonesEco2(c, "Abrir explorador",
                    proxEco(c, motivoArch),
                    "Analizar archivos",
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            a.mostrar(envolver(a, "APK", vistaApk(a)), "APK");
                        }
                    }));
        } else if ("Repositorios".equals(nombre)) {
            // 056 Repositorios: hero + rejilla 2x4 + 2 botones exactos.
            // Sin «4 fuentes activas / Sincronizado / hace 12 min» fijos.
            root.addView(heroClon(c, "asset_arepo_hero", "Repositorios",
                    "Fuentes de aplicaciones y paquetes",
                    "Sin catálogo verificado: 0 fuentes afirmadas · ninguna sincronización realizada"));
            String motivoRepo = "sin catálogo de repositorios verificado en "
                    + "la app; no se afirma ninguna fuente ni se descarga nada";
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_arepo_fdroid", "F-Droid",
                            "Catálogo libre", true, proxEco(c, motivoRepo)),
                    tileEco2(c, "asset_arepo_github", "GitHub",
                            "Lanzamientos", true, proxEco(c, motivoRepo))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_arepo_personalizados", "Personalizados",
                            "Fuentes propias", true, proxEco(c, motivoRepo)),
                    tileEco2(c, "asset_arepo_anadir", "Añadir repositorio",
                            "Nueva fuente", true, proxEco(c, motivoRepo))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_arepo_firmas", "Firmas y claves",
                            "Verificación", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, "Comprueba siempre el hash/firma "
                                            + "publicado por la fuente oficial; "
                                            + "identificar un APK y su certificado sí, en APK");
                                    a.mostrar(envolver(a, "APK", vistaApk(a)), "APK");
                                }
                            }),
                    tileEco2(c, "asset_arepo_actualizaciones", "Actualizaciones",
                            "Paquetes nuevos", true, proxEco(c, motivoRepo))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_arepo_espejos", "Espejos",
                            "Servidores alternativos", true, proxEco(c, motivoRepo)),
                    tileEco2(c, "asset_arepo_historial", "Historial",
                            "Sincronizaciones", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    abrirSeccion(a, "Hallazgos");
                                }
                            })));
            root.addView(botonesEco2(c, "Sincronizar ahora",
                    proxEco(c, motivoRepo),
                    "Añadir fuente", proxEco(c, motivoRepo)));
        } else if ("Compatibilidad".equals(nombre)) {
            // 057 Compatibilidad: buscador + rejilla 2x3 + Estado
            // general + botón exactos. Sin «100% / 6 de 6 / 128 GB»
            // fijos: datos reales de este equipo o no comprobable.
            root.addView(heroClon(c, "asset_acomp_hero", "Compatibilidad",
                    "FreeLLMAPI · datos reales de este equipo",
                    valor(Build.MANUFACTURER) + " " + valor(Build.MODEL)
                            + " · Android " + valor(Build.VERSION.RELEASE)));
            EditText buscarComp = Ui.input(c, "🔍  Buscar compatibilidad…", false);
            buscarComp.setSingleLine(true);
            root.addView(buscarComp);
            final String abi = Build.SUPPORTED_ABIS != null
                    && Build.SUPPORTED_ABIS.length > 0
                    ? Build.SUPPORTED_ABIS[0] : "no comprobable";
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_acomp_version", "Versión Android",
                            "Android " + valor(Build.VERSION.RELEASE), false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, "Android real: "
                                            + valor(Build.VERSION.RELEASE)
                                            + " · parche " + (Build.VERSION.SDK_INT >= 23
                                                    ? valor(Build.VERSION.SECURITY_PATCH)
                                                    : "no comprobable"));
                                }
                            }),
                    tileEco2(c, "asset_acomp_arquitectura", "Arquitectura",
                            abi, false, new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, "ABI real: " + abi);
                                }
                            })));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_acomp_api", "API y permisos",
                            "Nivel API " + Build.VERSION.SDK_INT, false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    a.mostrar(envolver(a, "Aplicaciones",
                                            vistaApps(a)), "Aplicaciones");
                                }
                            }),
                    tileEco2(c, "asset_acomp_ram", "Memoria RAM",
                            textoRamReal(c), false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, "RAM real: " + textoRamReal(c));
                                }
                            })));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_acomp_almacenamiento", "Almacenamiento",
                            textoAlmacenamiento(), false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, textoAlmacenamiento());
                                }
                            }),
                    tileEco2(c, "asset_acomp_apps", "Compatibilidad de apps",
                            "Por proyecto: no comprobada", true,
                            proxEco(c, "la compatibilidad de cada app/proyecto con el modelo y compilación exactos no está verificada en su fuente oficial; no se afirma «compatible»"))));
            root.addView(heroClon(c, "asset_acomp_estado", "Estado general",
                    valor(Build.MANUFACTURER) + " " + valor(Build.MODEL)
                            + " · " + valor(Build.DEVICE),
                    "Datos reales arriba · compatibilidad por proyecto sin verificar (sin porcentaje inventado)"));
            root.addView(botonGrandeClon(c, "Verificar compatibilidad",
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.toast(c, "Android " + valor(Build.VERSION.RELEASE)
                                    + " · API " + Build.VERSION.SDK_INT + " · " + abi
                                    + " · " + textoRamReal(c)
                                    + " · confirma cada proyecto en su fuente oficial");
                        }
                    }));
        } else if ("Diagnóstico".equals(nombre)) {
            // 058 Diagnóstico: buscador + rejilla 2x3 + botón exactos.
            // Sin «82% / 100% / 76% / sin errores» fijos: reales.
            root.addView(heroClon(c, "asset_adiag_hero", "Diagnóstico",
                    "FreeLLMAPI · estado observable real",
                    textoBateriaReal(c) + " · " + textoRedReal(c)));
            EditText buscarDiag = Ui.input(c, "🔍  Buscar diagnóstico…", false);
            buscarDiag.setSingleLine(true);
            root.addView(buscarDiag);
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_adiag_estado", "Estado del sistema",
                            "SELinux: " + (selinuxActivado()
                                    ? (selinuxEnforcing() ? "enforcing" : "no enforcing")
                                    : "no activado"), false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    a.mostrar(envolver(a, "Dispositivo Android",
                                            vistaDispositivo(a)), "Dispositivo Android");
                                }
                            }),
                    tileEco2(c, "asset_adiag_bateria", "Batería y temperatura",
                            textoBateriaReal(c), false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, textoBateriaReal(c));
                                }
                            })));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_adiag_sensores", "Sensores",
                            textoSensoresReal(c), false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, textoSensoresReal(c)
                                            + " · detalle en Dispositivo");
                                }
                            }),
                    tileEco2(c, "asset_adiag_conectividad", "Conectividad",
                            textoRedReal(c), false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    abrirSeccion(a, "Red");
                                }
                            })));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_adiag_rendimiento", "Rendimiento",
                            Runtime.getRuntime().availableProcessors()
                                    + " núcleos · " + textoRamReal(c), false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, "Núcleos reales: "
                                            + Runtime.getRuntime().availableProcessors()
                                            + " · " + textoRamReal(c)
                                            + " · sin porcentaje de rendimiento inventado");
                                }
                            }),
                    tileEco2(c, "asset_adiag_registros", "Registros",
                            "Errores y avisos guardados", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    abrirSeccion(a, "Hallazgos");
                                }
                            })));
            root.addView(botonGrandeClon(c, "Ejecutar diagnóstico",
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            a.mostrar(envolver(a, "Dispositivo Android",
                                    vistaDispositivo(a)), "Dispositivo Android");
                        }
                    }));
        } else if ("Instalación".equals(nombre)) {
            // 059 Instalación: buscador + rejilla 2x3 + botón exactos.
            // Sin «fuentes verificadas» fijo: 0% real sin instalación.
            root.addView(heroClon(c, "asset_ainst_hero", "Instalación",
                    "FreeLLMAPI · identificar sí, instalar aún no",
                    "Sin instalación en curso: 0%"));
            EditText buscarInst = Ui.input(c, "🔍  Buscar instalación…", false);
            buscarInst.setSingleLine(true);
            root.addView(buscarInst);
            String motivoInst = "instalar/flashear aún no está conectado: falta "
                    + "protocolo verificado, copia previa y confirmación; "
                    + "identificar el archivo sí, abajo. No se instala nada";
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_ainst_apk", "Instalar APK",
                            "Archivo local: identificar abajo", true,
                            proxEco(c, motivoInst)),
                    tileEco2(c, "asset_ainst_repositorio", "Instalar desde repositorio",
                            "Sin catálogo verificado", true,
                            proxEco(c, "sin catálogo de repositorios verificado; no se afirma ninguna fuente verificada ni se descarga nada"))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_ainst_paquetes", "Paquetes",
                            "Gestionar paquetes", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    a.mostrar(envolver(a, "Aplicaciones",
                                            vistaApps(a)), "Aplicaciones");
                                }
                            }),
                    tileEco2(c, "asset_ainst_permisos", "Permisos de instalación",
                            "Autorizaciones", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    try {
                                        Intent i = new Intent(Settings
                                                .ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                        c.startActivity(i);
                                    } catch (Exception e) {
                                        Ui.toast(c, "No se pudo abrir el ajuste: "
                                                + mensajeError(e));
                                    }
                                }
                            })));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_ainst_progreso", "Progreso de instalación",
                            "Sin instalación en curso: 0%", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    Ui.toast(c, "Progreso real: sin instalación "
                                            + "en curso (0% de 0–100)");
                                }
                            }),
                    tileEco2(c, "asset_ainst_historial", "Historial",
                            "Instalaciones recientes", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    abrirSeccion(a, "Hallazgos");
                                }
                            })));
            root.addView(botonGrandeClon(c, "Instalar ahora",
                    proxEco(c, motivoInst)));
        } else if ("Restauración".equals(nombre)) {
            // 060 Restauración: buscador + 6 filas + botón exactos.
            // Sin «Disponible / Hoy 09:12 / 3 / última copia» fijos.
            root.addView(heroClon(c, "asset_arest_hero", "Restauración",
                    "FreeLLMAPI · sin copia comprobada",
                    "Ningún punto de restauración afirmado"));
            EditText buscarRest = Ui.input(c, "🔍  Buscar restauración…", false);
            buscarRest.setSingleLine(true);
            root.addView(buscarRest);
            String motivoRest = "copia/restauración completa no conectada sin "
                    + "privilegios/recovery verificado y copia previa "
                    + "comprobada; no se afirma ninguna copia ni se restaura nada";
            root.addView(filaClonLista(c, "asset_arest_copia", "Copia de seguridad",
                    "Crear copia completa", true, null, proxEco(c, motivoRest)));
            root.addView(filaClonLista(c, "asset_arest_sistema", "Restaurar sistema",
                    "Desde copia guardada", true, null, proxEco(c, motivoRest)));
            root.addView(filaClonLista(c, "asset_arest_apps", "Restaurar aplicaciones",
                    "Apps y datos", true, null, proxEco(c, motivoRest)));
            root.addView(filaClonLista(c, "asset_arest_ajustes", "Restaurar ajustes",
                    "Configuración anterior", true, null, proxEco(c, motivoRest)));
            root.addView(filaClonLista(c, "asset_arest_punto", "Punto de restauración",
                    "Sin punto comprobado", true, null, proxEco(c, motivoRest)));
            root.addView(filaClonLista(c, "asset_arest_historial", "Historial",
                    "Restauraciones recientes", false, null,
                    new View.OnClickListener() {
                        public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                    }));
            root.addView(botonGrandeClon(c, "Restaurar ahora",
                    proxEco(c, motivoRest)));
        } else if ("IA".equals(nombre)) {
            // 061 IA: hero + rejilla 2x3 + botón exactos. Sin
            // «Local/Privado» afirmados como estado: motor y RAM reales.
            root.addView(heroClon(c, "asset_aia_hero",
                    "Inteligencia artificial en tu dispositivo",
                    "Ecosistema Android · control local, modelos y rendimiento",
                    textoRamReal(c) + " · " + Runtime.getRuntime()
                            .availableProcessors() + " núcleos"));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_aia_local", "IA local",
                            "Motor de IA integrado en Android", false,
                            new View.OnClickListener() {
                                public void onClick(View v) { a.irA("ia-local"); }
                            }),
                    tileEco2(c, "asset_aia_modelos", "Modelos en el dispositivo",
                            "Gestión y descarga de modelos", false,
                            new View.OnClickListener() {
                                public void onClick(View v) { a.irA("ia-local"); }
                            })));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_aia_inferencia", "Inferencia",
                            "Ejecución y pruebas de respuesta", true,
                            proxEco(c, "inferencia GGUF local aún sin runtime llama.cpp ARM64 verificado dentro de la APK; el chat contra el motor FreeLLMAPI sí funciona")),
                    tileEco2(c, "asset_aia_aceleracion", "Aceleración NPU / GPU",
                            "Rendimiento y optimización del hardware", true,
                            proxEco(c, "aceleración NPU/GPU no comprobable sin runtime de inferencia local verificado; no se afirma ningún TOPS"))));
            root.addView(filaEco2(c,
                    tileEco2(c, "asset_aia_privacidad", "Privacidad",
                            "Datos y permisos siempre locales", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    a.mostrar(envolver(a, "Aplicaciones",
                                            vistaApps(a)), "Aplicaciones");
                                }
                            }),
                    tileEco2(c, "asset_aia_diagnostico", "Diagnóstico de IA",
                            "Salud, errores y estado del sistema", false,
                            new View.OnClickListener() {
                                public void onClick(View v) {
                                    abrirEcoClon(a, "Diagnóstico");
                                }
                            })));
            root.addView(botonGrandeClon(c, "Auditar IA",
                    new View.OnClickListener() {
                        public void onClick(View v) { a.irA("chat"); }
                    }));
            root.addView(tenue(c, "Análisis seguro · sin enviar datos externos salvo el proveedor que tú configures en Claves"));
        }
        // Modulo real existente conservado debajo integro.
        root.addView(vistaEcoOpcion(a, moduloEco(nombre)));
        return a.envolverViejo(root, root.getChildCount() - 1, "Módulo " + nombre, "Opciones reales y PRÓXIMAMENTE con motivo", "Más  ›  Auditoría  ›  Ecosistema Android  ›  " + nombre + "  ›  Módulo");
    }

    /**
     * Opciones de un módulo de Ecosistema Android, con las opciones de
     * flasheo Android-a-Android por USB OTG adaptadas de LeafFlasher
     * (Apache-2.0, devvsid/sid_imp) a cada opción compatible. Función real
     * donde es viable; PRÓXIMAMENTE rojo debajo del nombre donde falta el
     * protocolo verificado. Nunca se finge un flasheo.
     */
    private static View vistaEcoOpcion(final MainActivity a, final String[] m) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(cabecera(c, m[0], m[1].toUpperCase(), "ECOSISTEMA ANDROID",
                m[2], m[3], "prox".equals(m[4])));
        if ("prox".equals(m[4])) {
            root.addView(tarjetaTextoProximamente(c, m[1],
                    m[5] + "\nEstado: informativo / no comprobado en este dispositivo."));
        } else {
            root.addView(tarjetaTexto(c, m[1], m[5]));
        }
        root.addView(tarjetaTexto(c, "Seguridad antes de flashear",
                "Solo un objetivo propio o autorizado, nunca este teléfono. "
                + "Fastboot exige bootloader desbloqueado del objetivo, copia "
                + "previa completa, batería cargada y modelo/compilación "
                + "exactos confirmados. Flashear, formatear o borrar pedirá "
                + "confirmación explícita cuando el protocolo esté conectado."));
        final TextView salida = resultado(c, "Sin acción todavía.");
        final CheckBox auth = checkAutorizacion(c,
                "El archivo/objetivo es mío o tengo autorización para usarlo.");
        root.addView(auth);

        // nombre, tipo, motivo/destino. Tipos: prox, identificar, usb,
        // terminal, chat, hallazgos, dispositivo.
        String[][] botones;
        String n = m[1];
        if ("Custom ROM".equals(n) || "Instalación".equals(n)) {
            botones = new String[][]{
                {"Seleccionar ROM .zip / payload.bin / carpeta e identificarla", "identificar", ""},
                {"Asistente de flasheo: slot A / B / A+B", "prox", "falta protocolo Fastboot/FastbootD verificado por USB OTG"},
                {"Wipe limpio (clean) o sucio (dirty)", "prox", "falta protocolo verificado; formatear exige confirmación y copia previa"},
                {"Desactivar dm-verity / vbmeta", "prox", "falta protocolo verificado y vbmeta exacto del objetivo"},
                {"Ver pasos del flasheo antes de ejecutar", "pasos", ""},
                {"Reiniciar objetivo: Bootloader ↔ FastbootD", "prox", "falta cliente Fastboot verificado y objetivo autorizado conectado"},
                {"Ejecutar script .bat / .sh de flasheo", "prox", "falta intérprete seguro de scripts con confirmación paso a paso"},
                {"Instalar / flashear ROM", "prox", "falta bootloader/recovery verificados, copia y recuperación para el modelo exacto"}};
        } else if ("Recovery".equals(n)) {
            botones = new String[][]{
                {"Seleccionar recovery.img e identificarla", "identificar", ""},
                {"Flashear recovery.img al objetivo", "prox", "falta protocolo Fastboot verificado por USB OTG"},
                {"Arrancar recovery sin flashear (fastboot boot)", "prox", "falta protocolo Fastboot verificado"},
                {"Sideload de ZIP/OTA de recovery", "prox", "falta protocolo ADB sideload-host verificado"},
                {"Copia de seguridad desde recovery", "prox", "falta recovery del objetivo conectado y verificado"}};
        } else if ("Firmware".equals(n)) {
            botones = new String[][]{
                {"Seleccionar firmware / payload.bin e identificarlo", "identificar", ""},
                {"Flashear vendor_boot / vbmeta / super_empty", "prox", "falta protocolo Fastboot verificado y particiones exactas del objetivo"},
                {"Actualizar firmware completo (OTA payload.bin)", "prox", "falta motor payload.bin verificado; nunca con firmware de otro modelo/región"}};
        } else if ("Kernel".equals(n)) {
            botones = new String[][]{
                {"Seleccionar boot / init_boot / vendor_kernel_boot / dtbo .img", "identificar", ""},
                {"Flashear imagen de kernel al objetivo", "prox", "falta protocolo Fastboot verificado y kernel exacto del objetivo"},
                {"Arrancar kernel sin flashear (fastboot boot)", "prox", "falta protocolo Fastboot verificado"}};
        } else if ("Bootloader".equals(n)) {
            botones = new String[][]{
                {"Detectar objetivo USB OTG y su modo", "usb", ""},
                {"Leer variables Fastboot (getvar)", "prox", "falta cliente Fastboot verificado"},
                {"Ver / cambiar slot activo A/B", "prox", "falta cliente Fastboot verificado; cambiar slot exige confirmación"},
                {"Reiniciar objetivo a Bootloader / FastbootD / Recovery", "prox", "falta cliente Fastboot/ADB verificado y objetivo autorizado"},
                {"Desbloquear bootloader", "prox", "no se desbloquea desde aquí: depende del fabricante, borra datos y exige el procedimiento oficial del modelo exacto"}};
        } else if ("Root".equals(n)) {
            botones = new String[][]{
                {"Seleccionar imagen parcheada Magisk/KernelSU/APatch", "identificar", ""},
                {"Sideload de Magisk / KernelSU (ZIP)", "prox", "falta protocolo ADB sideload-host verificado"},
                {"Flashear boot/init_boot parcheado", "prox", "falta protocolo Fastboot verificado; sin fingir root"},
                {"Comprobar root de este teléfono", "dispositivo", ""}};
        } else if ("Particiones".equals(n)) {
            botones = new String[][]{
                {"Seleccionar .img e identificar su partición", "identificar", ""},
                {"Extraer .img de un ZIP de ROM", "prox", "falta extractor verificado con destino y hash por imagen"},
                {"Dividir imagen sparse (sparse splitting)", "prox", "falta motor sparse verificado"},
                {"Flashear una partición al objetivo", "prox", "falta protocolo Fastboot verificado y partición exacta"}};
        } else if ("Sideload".equals(n)) {
            botones = new String[][]{
                {"Seleccionar ZIP de sideload e identificarlo", "identificar", ""},
                {"Enviar GApps por ADB Sideload", "prox", "falta protocolo ADB sideload-host verificado"},
                {"Enviar Magisk / KernelSU por ADB Sideload", "prox", "falta protocolo ADB sideload-host verificado"},
                {"Enviar OTA de recovery por ADB Sideload", "prox", "falta protocolo ADB sideload-host verificado"}};
        } else if ("Archivos".equals(n)) {
            botones = new String[][]{
                {"Detectar objetivo USB OTG y su modo", "usb", ""},
                {"Explorar archivos del objetivo (ADB/Recovery/MTP)", "prox", "falta cliente ADB/MTP verificado y autorización del objetivo"},
                {"Subir / descargar archivos host ↔ objetivo", "prox", "falta cliente ADB/MTP verificado"},
                {"Copiar, pegar, renombrar o borrar en el objetivo", "prox", "falta cliente verificado; borrar exige confirmación explícita"}};
        } else if ("Herramientas".equals(n)) {
            botones = new String[][]{
                {"Detectar modos USB OTG: MTP / ADB / Recovery / Sideload / FastbootD", "usb", ""},
                {"Command Runner con archivo adjunto", "prox", "falta cliente ADB/Fastboot verificado con confirmación por comando"},
                {"Abrir Terminal local de FreeLLMAPI", "terminal", ""},
                {"Reiniciar objetivo (sistema / recovery / bootloader)", "prox", "falta cliente ADB/Fastboot verificado"},
                {"Format Data del objetivo", "prox", "formatear borra todo: falta protocolo verificado, copia y confirmación explícita"}};
        } else if ("Diagnóstico".equals(n) || "Historial".equals(n)) {
            botones = new String[][]{
                {"Diagnóstico de este dispositivo", "dispositivo", ""},
                {"Recoger logs del objetivo en ZIP (Grab Device Logs)", "prox", "falta cliente ADB verificado y objetivo autorizado conectado"},
                {"Ver historial y hallazgos guardados", "hallazgos", ""}};
        } else if ("Restauración".equals(n)) {
            botones = new String[][]{
                {"Seleccionar firmware de restauración e identificarlo", "identificar", ""},
                {"Restaurar / unbrick del objetivo", "prox", "falta firmware oficial exacto y modo de descarga/fastboot verificados"}};
        } else if ("Compatibilidad".equals(n) || "Repositorios".equals(n)
                || "Vulnerabilidades".equals(n)) {
            botones = new String[][]{
                {"Identificar archivo y comprobar su hash", "identificar", ""},
                {"Preguntar a la IA de FreeLLMAPI", "chat", ""}};
        } else {
            botones = new String[][]{
                {"Preguntar a la IA de FreeLLMAPI", "chat", ""}};
        }

        root.addView(Omega.seccion(c, "Opciones", botones.length + " acciones", null));
        for (final String[] b : botones) {
            final String nombre = b[0], tipo = b[1], motivo = b[2];
            if ("prox".equals(tipo)) {
                root.addView(botonProximamente(c, nombre, new View.OnClickListener() {
                    public void onClick(View v) {
                        Ui.toast(c, "PRÓXIMAMENTE: " + motivo);
                        salida.setText(nombre + "\nPRÓXIMAMENTE: " + motivo
                                + ".\nNo se ha ejecutado nada.");
                    }
                }));
            } else {
                root.addView(boton(c, nombre, new View.OnClickListener() {
                    public void onClick(View v) {
                        if ("identificar".equals(tipo)) {
                            if (!exigirAutorizacion(c, auth)) return;
                            a.pedirArchivo(new MainActivity.ArchivoCb() {
                                public void ok(final Uri uri, final String nombreArchivo) {
                                    salida.setText("Identificando " + valor(nombreArchivo) + "…");
                                    enHilo(new Runnable() {
                                        public void run() {
                                            ponerTexto(salida, analizarRom(c, uri, nombreArchivo));
                                        }
                                    });
                                }
                            });
                        } else if ("usb".equals(tipo)) {
                            List<UsbDevice> lista = dispositivosUsb(c);
                            if (lista.isEmpty()) {
                                salida.setText("Sin dispositivos USB OTG visibles ahora.\n"
                                        + "Conecta el objetivo propio/autorizado por USB OTG "
                                        + "y vuelve a detectar. Modo (MTP/ADB/Recovery/"
                                        + "Sideload/Bootloader/FastbootD): no comprobable "
                                        + "sin objetivo conectado.");
                            } else {
                                StringBuilder sb = new StringBuilder("Dispositivos USB OTG visibles: ")
                                        .append(lista.size()).append('\n');
                                for (UsbDevice d : lista) {
                                    sb.append("· VID ").append(d.getVendorId())
                                      .append(" PID ").append(d.getProductId())
                                      .append(" · ").append(valor(d.getProductName()))
                                      .append(" · interfaces ").append(d.getInterfaceCount())
                                      .append('\n');
                                }
                                sb.append("Modo exacto: se confirma al conectar el protocolo "
                                        + "correspondiente; no se afirma sin evidencia.");
                                salida.setText(sb.toString());
                            }
                        } else if ("pasos".equals(tipo)) {
                            salida.setText("Vista de pasos (sin ejecutar):\n"
                                    + "1. Identificar ROM/payload y SHA-256.\n"
                                    + "2. Confirmar modelo/compilación exactos del objetivo.\n"
                                    + "3. Copia previa completa y batería cargada.\n"
                                    + "4. Objetivo en Bootloader/FastbootD, bootloader desbloqueado.\n"
                                    + "5. Elegir slot A/B/A+B y wipe limpio/sucio.\n"
                                    + "6. Confirmación explícita antes de flashear.\n"
                                    + "7. Flasheo con progreso 0–100 y registro.\n"
                                    + "8. Reinicio y comprobación. Nada de esto se ha ejecutado.");
                        } else if ("terminal".equals(tipo)) {
                            a.irA("terminal");
                        } else if ("chat".equals(tipo)) {
                            a.irA("chat");
                        } else if ("hallazgos".equals(tipo)) {
                            abrirSeccion(a, "Hallazgos");
                        } else if ("dispositivo".equals(tipo)) {
                            a.mostrar(envolver(a, "Dispositivo Android", vistaDispositivo(a)),
                                    "Dispositivo Android");
                        }
                    }
                }));
            }
        }
        root.addView(Ui.tarjeta(c, salida));
        root.addView(botonCopiar(c, salida, "Copiar resultado"));
        root.addView(tarjetaTexto(c, "Atribución",
                "Opciones de flasheo adaptadas de LeafFlasher (devvsid / sid_imp), "
                + "Apache License 2.0: https://github.com/devvsid/LeafFlasher. "
                + "Implementación propia en FreeLLMAPI; ver Ajustes → Acerca de → Licencias."));
        return root;
    }

    private static View vistaEcosistemaAndroid(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        // 043 Ecosistema Android: rejilla 3x4 exacta sobre los módulos reales.
        root.addView(cabeceraRejillaAndroid(a, "Ecosistema Android", new String[][]{
                {"asset_aeco_root", "Root", "prox"},
                {"asset_aeco_bootloader", "Bootloader", "prox"},
                {"asset_aeco_vulnerabilidades", "Vulnerabilidades", ""},
                {"asset_aeco_customrom", "Custom\nROM", "prox"},
                {"asset_aeco_recovery", "Recovery", "prox"},
                {"asset_aeco_firmware", "Firmware", "prox"},
                {"asset_aeco_kernel", "Kernel", "prox"},
                {"asset_aeco_herramientas", "Herramientas", "prox"},
                {"asset_aeco_particiones", "Particiones", "prox"},
                {"asset_aeco_sideload", "Sideload", "prox"},
                {"asset_aeco_archivos", "Archivos", "prox"},
                {"asset_aeco_repositorios", "Repositorios", "prox"}},
                new View.OnClickListener[]{
                v -> abrirEcoClon(a, "Root"),
                v -> abrirEcoClon(a, "Bootloader"),
                v -> abrirEcoClon(a, "Vulnerabilidades"),
                v -> abrirEcoClon(a, "Custom ROM"),
                v -> abrirEcoClon(a, "Recovery"),
                v -> abrirEcoClon(a, "Firmware"),
                v -> abrirEcoClon(a, "Kernel"),
                v -> abrirEcoClon(a, "Herramientas"),
                v -> abrirEcoClon(a, "Particiones"),
                v -> abrirEcoClon(a, "Sideload"),
                v -> abrirEcoClon(a, "Archivos"),
                v -> abrirEcoClon(a, "Repositorios")}));
        root.addView(cabecera(c, "🤖", "ECOSISTEMA", "ANDROID · FreeLLMAPI",
                "Todo para Android. Solo Android. · informativo, sin ejecutar root ni flasheo",
                "API " + Build.VERSION.SDK_INT, true));
        View perfilEco = tarjetaDatos(c, "Perfil del dispositivo", "Datos reales de este equipo",
                "LOCAL", true, new String[][]{
                        {"Marca / Modelo", valor(Build.MANUFACTURER) + " " + valor(Build.MODEL)},
                        {"Android", valor(Build.VERSION.RELEASE) + " (API " + Build.VERSION.SDK_INT + ")"},
                        {"Dispositivo", valor(Build.DEVICE)},
                        {"Compilación", valor(Build.DISPLAY)},
                        {"Parche", Build.VERSION.SDK_INT >= 23
                                ? valor(Build.VERSION.SECURITY_PATCH) : "no comprobable"}});
        final TextView estado = resultado(c, "Comprobando estado observable…");
        View estadoEco = Ui.tarjeta(c, estado);
        enHilo(new Runnable() {
            public void run() { ponerTexto(estado, estadoSeguridadDispositivo(c)); }
        });
        View limitesEco = tarjetaTexto(c, "Qué no se puede afirmar aquí",
                "Root real y bloqueo del bootloader no son comprobables sin ejecutar su, sin shell privilegiado o sin modo fastboot. " +
                "Esta pantalla no ejecuta root, no desbloquea y no flashea. Cualquier compatibilidad debe confirmarse para el modelo y compilación exactos en la fuente oficial del proyecto.");

        // Buscador + filtros + módulos del ecosistema (3 columnas)
        final EditText buscador = Ui.input(c, "🔍  Buscar herramientas, ROMs, guías…", false);
        buscador.setSingleLine(true);
        root.addView(buscador);
        final String[][] modulosEco = {
                {"🛡", "Root", "Acceso total, Magisk, KernelSU y gestión de permisos.", "SISTEMA", "prox",
                        "Magisk: root con módulos y parcheo de boot/init_boot en muchos dispositivos. KernelSU: root a nivel de kernel (GKI o integrado). APatch: parcheando el kernel (KernelPatch). Estado aquí: no comprobado; los indicadores visibles están arriba. Requiere en la práctica bootloader desbloqueado y copia previa. Ejecución root aún no conectada."},
                {"🔓", "Bootloader", "Desbloqueo, estado, Fastboot y seguridad.", "SISTEMA", "prox",
                        "Desbloquear suele borrar datos y puede afectar a atestación e integridad. Aquí solo se leen propiedades si Android las expone (Verified Boot, flash.locked, vbmeta); si no constan, queda «no comprobable». No se desbloquea nada."},
                {"⚠", "Vulnerabilidades", "CVEs, parches de seguridad y análisis de riesgos.", "SEGURIDAD", "",
                        "GLOBAL CVE evalúa este dispositivo con OSV/NVD/KEV/EPSS/GitHub/CIRCL/EUVD y caché offline; el parche real consta en el perfil de arriba y el semáforo en Hallazgos."},
                {"🤖", "Custom ROM", "LineageOS, crDroid, EvolutionX, InfinityX y más.", "DESARROLLO", "prox",
                        "Sistemas alternativos por dispositivo. Estado aquí: informativo. Antes de cualquier cambio: copia completa, imagen de vuelta a stock, batería y guía oficial del modelo exacto. Abajo puedes subir una ROM solo para identificarla; instalar/flashear aún no está conectado."},
                {"↻", "Recovery", "TWRP, OrangeFox, backups y flasheo.", "SISTEMA", "prox",
                        "Recovery para copias e instalación de ZIP. Estado aquí: no comprobable sin reiniciar a recovery. Debe ser la imagen exacta del dispositivo."},
                {"⬢", "Firmware", "Stock ROM, drivers y versiones oficiales.", "SISTEMA", "prox",
                        "Firmware oficial solo del fabricante para el modelo y región exactos. Aquí no se descarga ni se flashea firmware; la compilación actual consta en el perfil."},
                {"⚛", "Kernel", "Compilación, módulos, overclock y tuning.", "DESARROLLO", "prox",
                        "El kernel exacto no se identifica desde aquí sin privilegios. KernelSU/APatch dependen de él; verifica compatibilidad en la fuente oficial antes de cualquier paso."},
                {"🧰", "Herramientas", "ADB, Fastboot, Platform-Tools y utilidades.", "UTILIDADES", "prox",
                        "ADB/Fastboot reales aún no conectados: falta cliente ADB en la app y autorización del otro aparato. La terminal local y el descubrimiento sí funcionan desde Auditoría."},
                {"🧩", "Particiones", "boot, recovery, vbmeta, super_empty, sparse y extraer .img.", "SISTEMA", "prox",
                        "Inspector de particiones adaptado de LeafFlasher: una imagen .img por partición (boot, init_boot, recovery, vendor_boot, vbmeta, super_empty), coincidencia automática por nombre, sparse splitting y extraer .img de un ZIP. Identificar archivo funciona; flashear la partición aún no está conectado."},
                {"📲", "Sideload", "ADB Sideload: GApps, Magisk, KernelSU y OTA de recovery.", "SISTEMA", "prox",
                        "ADB Sideload por USB OTG adaptado de LeafFlasher: ZIP de GApps, Magisk, KernelSU u OTA de recovery hacia un objetivo propio/autorizado en modo sideload. Identificar el ZIP funciona; el protocolo sideload-host aún no está conectado."},
                {"🗂", "Archivos", "Explorador ADB/Recovery/MTP host ↔ objetivo.", "UTILIDADES", "prox",
                        "Explorador de archivos adaptado de LeafFlasher entre este teléfono (host) y el objetivo por ADB, Recovery o MTP: copiar, pegar, renombrar, borrar, subir y descargar. Aún no conectado: falta cliente ADB/MTP verificado y autorización del objetivo."},
                {"🗄", "Repositorios", "Fuentes, mirrors y paquetes verificados.", "DESARROLLO", "prox",
                        "Sin catálogo de repositorios verificado en la app: no se afirma ninguna fuente. Usa solo fuentes oficiales del proyecto y comprueba hashes publicados."},
                {"⬡", "Compatibilidad", "Modelos, Android y requisitos por módulo.", "SISTEMA", "prox",
                        "Compatibilidad no comprobada para " + valor(Build.MANUFACTURER) + " " + valor(Build.MODEL)
                                + " (" + valor(Build.DEVICE) + "). Confírmala para el modelo y compilación exactos en la fuente oficial de cada proyecto."},
                {"📈", "Diagnóstico", "Análisis del dispositivo, batería y rendimiento.", "UTILIDADES", "",
                        "El estado observable real (SELinux, cifrado, ADB, accesibilidad, indicadores de root, Verified Boot) está en la tarjeta de arriba y en Android → Identificación."},
                {"⬇", "Instalación", "Guías paso a paso para flasheo seguro.", "GUÍAS", "prox",
                        "Guía general: copia completa, batería cargada, imagen de vuelta a stock, guía oficial del modelo exacto y confirmación antes de cada paso destructivo. La instalación guiada aún no está conectada; no se flashea nada."},
                {"↺", "Restauración", "Backups, unbrick y recuperación de sistema.", "SISTEMA", "prox",
                        "Restaurar exige firmware oficial exacto y modo de descarga/fastboot verificados. Aquí no se ejecuta ninguna restauración."},
                {"🧠", "IA", "Asistente FreeLLMAPI para dudas y scripts.", "FreeLLMAPI", "",
                        "Pregunta a la IA de FreeLLMAPI en el chat. La IA no ejecuta root ni flasheo por ti."}
        };
        final LinearLayout zonaModulos = Ui.col(c);
        final LinearLayout detalle = Ui.col(c);
        final String[] filtroEco = new String[]{""};
        final Runnable pintarModulos = new Runnable() {
            public void run() {
                zonaModulos.removeAllViews();
                String q = normalizarBusqueda(buscador.getText().toString());
                List<String[]> visibles = new ArrayList<String[]>();
                List<View.OnClickListener> listeners = new ArrayList<View.OnClickListener>();
                for (final String[] m : modulosEco) {
                    String texto = normalizarBusqueda(m[1] + " " + m[2] + " " + m[3]);
                    if (q.length() > 0 && !texto.contains(q)) continue;
                    if (filtroEco[0].length() > 0 && !filtroEco[0].equals(m[3])) continue;
                    visibles.add(new String[]{m[0], m[1], m[2], m[3], m[4]});
                    listeners.add(new View.OnClickListener() {
                        public void onClick(View v) {
                            if ("IA".equals(m[1])) { abrirEcoClon(a, "IA"); return; }
                            if ("Historial".equals(m[1])) { abrirSeccion(a, "Hallazgos"); return; }
                            if ("Root".equals(m[1]) || "Bootloader".equals(m[1])
                                    || "Vulnerabilidades".equals(m[1])
                                    || "Custom ROM".equals(m[1])
                                    || "Recovery".equals(m[1])
                                    || "Firmware".equals(m[1])
                                    || "Kernel".equals(m[1])
                                    || "Herramientas".equals(m[1])
                                    || "Particiones".equals(m[1])
                                    || "Sideload".equals(m[1])
                                    || "Archivos".equals(m[1])
                                    || "Repositorios".equals(m[1])
                                    || "Compatibilidad".equals(m[1])
                                    || "Diagnóstico".equals(m[1])
                                    || "Instalación".equals(m[1])
                                    || "Restauración".equals(m[1])) {
                                abrirEcoClon(a, m[1]);
                                return;
                            }
                            a.mostrar(envolver(a, m[1], vistaEcoOpcion(a, m)), m[1]);
                        }
                    });
                }
                if (visibles.isEmpty()) {
                    zonaModulos.addView(tarjetaTexto(c, "Sin resultados",
                            "Ningún módulo coincide con la búsqueda o el filtro."));
                } else {
                    zonaModulos.addView(modulos(c, 3,
                            visibles.toArray(new String[0][]),
                            listeners.toArray(new View.OnClickListener[0])));
                }
            }
        };
        String[] filtrosEco = {"▦ Todos", "⚙ Sistema", "</> Desarrollo", "🛡 Seguridad", "🧰 Utilidades", "✦ IA"};
        final String[] clavesEco = {"", "SISTEMA", "DESARROLLO", "SEGURIDAD", "UTILIDADES", "FreeLLMAPI"};
        View.OnClickListener[] listenersEco = new View.OnClickListener[filtrosEco.length];
        for (int i = 0; i < filtrosEco.length; i++) {
            final String clave = clavesEco[i];
            listenersEco[i] = new View.OnClickListener() {
                public void onClick(View v) { filtroEco[0] = clave; pintarModulos.run(); }
            };
        }
        root.addView(chipsFiltro(c, filtrosEco, listenersEco));
        root.addView(Omega.seccion(c, "Módulos del ecosistema",
                modulosEco.length + " módulos", null));
        root.addView(zonaModulos);
        root.addView(detalle);
        pintarModulos.run();
        root.addView(perfilEco);
        root.addView(estadoEco);
        root.addView(limitesEco);
        buscador.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { }
            public void afterTextChanged(Editable s) { pintarModulos.run(); }
        });

        // Historial real + ayuda IA
        int planes = 0;
        try {
            JSONArray arrPlanes = Prefs.getArr(Prefs.K_PLANES);
            planes = arrPlanes == null ? 0 : arrPlanes.length();
        } catch (Exception ignored) { }
        LinearLayout historial = Ui.col(c);
        historial.addView(filaSemaforo(c, Omega.CIAN, "Historial",
                "Tus consultas e instalaciones recientes en la app",
                hallazgosGuardados().length() + " hallazgos · " + planes + " planes ›",
                new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        root.addView(Ui.tarjeta(c, historial));

        root.addView(subtitulo(c, "Custom ROM: identificar archivo"));
        root.addView(tenue(c, "Sube una ROM/ZIP/IMG solo para identificarla por nombre, tamaño, SHA-256 y entradas. No se instala ni se flashea."));
        final CheckBox auth = checkAutorizacion(c, "El archivo es mío o tengo autorización para analizarlo.");
        root.addView(auth);
        final TextView salida = resultado(c, "Sin ROM elegida todavía.");
        root.addView(boton(c, "Subir ROM personalizada para identificarla", new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, auth)) return;
                a.pedirArchivo(new MainActivity.ArchivoCb() {
                    public void ok(final Uri uri, final String nombre) {
                        salida.setText("Identificando " + valor(nombre) + "…");
                        enHilo(new Runnable() {
                            public void run() { ponerTexto(salida, analizarRom(c, uri, nombre)); }
                        });
                    }
                });
            }
        }));
        root.addView(botonProximamente(c, "Instalar / flashear ROM", new View.OnClickListener() {
            public void onClick(View v) {
                Ui.toast(c, "PRÓXIMAMENTE: falta bootloader/recovery verificados, copia y recuperación para el modelo exacto");
            }
        }));
        root.addView(Ui.tarjeta(c, salida));
        root.addView(botonCopiar(c, salida, "Copiar identificación de la ROM"));
        return a.envolverViejo(root, 1, "Módulos del ecosistema", "Buscar, módulos, perfil, historial e identificar ROM", "Más  ›  Auditoría  ›  Android  ›  Ecosistema  ›  Módulos");
    }

    private static String analizarRom(Context c, Uri uri, String nombreDado) {
        try {
            DatosArchivo d = leerArchivo(c, uri);
            String nombre = nombreDado != null && nombreDado.length() > 0 ? nombreDado : d.nombre;
            StringBuilder sb = new StringBuilder();
            sb.append("Archivo: ").append(nombre).append('\n');
            sb.append("Tamaño: ").append(tamanoLegible(d.tamanoReal)).append('\n');
            sb.append("SHA-256: ").append(d.sha256).append('\n');
            sb.append("Tipo por cabecera: ").append(tipoPorCabecera(d.cabecera, nombre)).append('\n');
            List<EntradaZip> entradas = listarZip(c, uri, 5000);
            if (!entradas.isEmpty()) {
                sb.append("Entradas ZIP: ").append(entradas.size()).append('\n');
                boolean payload = false;
                boolean updateBinary = false;
                boolean superImg = false;
                List<String> imagenes = new ArrayList<String>();
                for (EntradaZip e : entradas) {
                    String n = seguro(e.nombre);
                    if (n.equals("payload.bin")) payload = true;
                    if (n.contains("update-binary") || n.contains("updater-script")) updateBinary = true;
                    if (n.endsWith("super.img") || n.equals("super_empty.img")) superImg = true;
                    if ((n.endsWith(".img") || n.endsWith(".bin")) && imagenes.size() < 40) imagenes.add(n);
                }
                sb.append("payload.bin (OTA A/B): ").append(payload ? "sí" : "no consta").append('\n');
                sb.append("update-binary/updater-script (ZIP de recovery): ").append(updateBinary ? "sí" : "no consta").append('\n');
                sb.append("super.img: ").append(superImg ? "sí" : "no consta").append('\n');
                if (!imagenes.isEmpty()) sb.append("Imágenes/binarios: ").append(unir(imagenes, ", ")).append('\n');
                byte[] metadata = leerEntradaZip(c, uri, "META-INF/com/android/metadata", 65536);
                if (metadata != null) {
                    sb.append("\nMETA-INF/com/android/metadata:\n");
                    sb.append(truncar(new String(metadata, StandardCharsets.UTF_8), 4000)).append('\n');
                } else {
                    sb.append("Metadatos OTA: no constan en el ZIP.\n");
                }
                sb.append("\nPrimeras entradas:\n");
                for (int i = 0; i < entradas.size() && i < 60; i++) {
                    sb.append("  ").append(entradas.get(i).nombre).append('\n');
                }
            } else {
                sb.append("No se leyeron entradas ZIP: puede ser una imagen .img suelta u otro formato.\n");
            }
            sb.append("\nCompatibilidad con ").append(valor(Build.MANUFACTURER)).append(' ')
                    .append(valor(Build.MODEL)).append(" (").append(valor(Build.DEVICE))
                    .append("): NO comprobada. Confírmala en la fuente oficial de la ROM antes de cualquier paso. ");
            sb.append("No se ha flasheado nada.\n");
            registrarHallazgo("Baja", "ROM identificada sin verificar compatibilidad: " + nombre,
                    "SHA-256 " + d.sha256 + ", " + tamanoLegible(d.tamanoReal),
                    "Verifica modelo exacto, hash publicado por la fuente oficial y ten copia y vía de vuelta a stock antes de instalar.",
                    "Android · Ecosistema");
            return sb.toString();
        } catch (Exception e) {
            return "No se pudo identificar la ROM: " + mensajeError(e);
        }
    }

    // ------------------------------------------------------------------
    // iPhone / iOS
    // ------------------------------------------------------------------

    private static View vistaIos(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(cabeceraRejilla(a, "iPhone/iOS", new String[][]{
                {"asset_aios_ipa", "IPA", ""},
                {"asset_aios_ecosistema", "Ecosistema\niOS", "prox"},
                {"asset_aios_jailbreak", "Jailbreak", "prox"},
                {"asset_aios_vulnerabilidades", "Vulnerabilidades", ""},
                {"asset_aios_firmware", "Firmware\nIPSW", "prox"},
                {"asset_aios_herramientas", "Herramientas", "prox"},
                {"asset_aios_firma", "Firma de\napps", ""},
                {"asset_aios_diagnostico", "Diagnóstico", "prox"},
                {"asset_aios_compatibilidad", "Compatibilidad", "prox"}},
                new View.OnClickListener[]{
                v -> a.mostrar(envolver(a, "IPA", vistaIpa(a)), "IPA"),
                v -> a.mostrar(envolver(a, "Ecosistema iOS", vistaEcosistemaIos(a)), "Ecosistema iOS"),
                v -> abrirJailbreakClon(a),
                v -> abrirVulnerabilidadesIosClon(a),
                v -> abrirFirmwareIpswClon(a),
                v -> abrirHerramientasIosClon(a),
                v -> abrirFirmaAppsIosClon(a),
                v -> abrirDiagnosticoIosClon(a),
                v -> abrirCompatibilidadIosClon(a)}));
        root.addView(tenue(c, "Sin un iPhone conectado no se afirma jailbreak, versión ni compatibilidad."));

        List<JSONObject> hallazgosIos = hallazgosDeOrigen("iPhone/iOS");
        int criticos = 0;
        for (JSONObject o : hallazgosIos) {
            if ("Crítica".equals(normalizarSeveridad(o.optString("severidad")))) criticos++;
        }
        LinearLayout resumen = Ui.col(c);
        LinearLayout filaResumen = Ui.row(c);
        filaResumen.setGravity(Gravity.TOP);
        filaResumen.addView(Omega.icono(c, "🛡", Omega.CIAN, 52));
        LinearLayout textosResumen = Ui.col(c);
        textosResumen.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0);
        textosResumen.addView(Ui.tv(c, "Auditoría IPA", 19, Tema.texto, true));
        textosResumen.addView(Ui.tv(c, "Análisis local · Sin subir archivos", 12, Tema.tenue, false));
        textosResumen.addView(Ui.tv(c, "● Modo privado activo", 12, Tema.exito, true));
        filaResumen.addView(textosResumen, new LinearLayout.LayoutParams(0, WRAP, 1f));
        Omega.Medidor medidor = new Omega.Medidor(c, 0, "CONFIANZA", "Sin analizar");
        medidor.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 100), Ui.dp(c, 100)));
        filaResumen.addView(medidor);
        resumen.addView(filaResumen);
        resumen.addView(estadisticas(c, new String[][]{
                {"6", "Chequeos disponibles"},
                {String.valueOf(hallazgosIos.size()), "Avisos guardados"},
                {String.valueOf(criticos), "Críticos guardados"}}));
        root.addView(Ui.tarjeta(c, resumen));

        LinearLayout archivo = Ui.col(c);
        archivo.addView(filaSemaforo(c, Tema.tenue, "Sin IPA elegido todavía",
                "Elige un IPA/ZIP tuyo o autorizado: tamaño, hash y estructura reales.",
                "Sin analizar", null));
        root.addView(Ui.tarjeta(c, archivo));

        root.addView(Omega.seccion(c, "Módulos de auditoría", "6 chequeos", null));
        View.OnClickListener abrirIpa = new View.OnClickListener() {
            public void onClick(View v) {
                a.mostrar(envolver(a, "IPA", vistaIpa(a)), "IPA");
            }
        };
        root.addView(modulos(c, 3, new String[][]{
                {"⬢", "IPA / App", "Estructura, firma y ofuscación", "al analizar", ""},
                {"⬢", "Mach-O", "Binario, CPU, símbolos", "magia detectada", ""},
                {"</>", "dylib", "Librerías inyectadas", "al analizar", ""},
                {"▤", "Framework", "Dependencias y versiones", "entradas", ""},
                {"📄", ".plist", "Permisos y URLs (Info.plist/ATS)", "al analizar", ""},
                {"🔑", "Entitlements", "Capacidades y sandbox", "claves detectables", ""}
        }, null));

        LinearLayout filas = Ui.col(c);
        filas.addView(filaSemaforo(c, Tema.tenue, "Provisioning",
                "embedded.mobileprovision si consta en el IPA", "al analizar", null));
        filas.addView(filaSemaforo(c, Tema.aviso, "DEB / Tweak",
                "Paquetes .deb de jailbreak", "no comprobable", null));
        TextView proxDeb = Omega.proximamente(c);
        proxDeb.setGravity(Gravity.START);
        filas.addView(proxDeb);
        filas.addView(filaSemaforo(c, Tema.tenue, "Copias de aplicaciones",
                "Contenedor y accesos de un iPhone", "sin iPhone conectado", null));
        filas.addView(filaSemaforo(c, Tema.tenue, "Almacenamiento",
                "Caché y datos de un iPhone", "no comprobable", null));
        filas.addView(filaSemaforo(c, Tema.tenue, "Red",
                "Dominios y permisos del IPA (ATS en Info.plist)", "al analizar", null));
        root.addView(Ui.tarjeta(c, filas));

        LinearLayout filaDos = Ui.row(c);
        filaDos.setGravity(Gravity.TOP);
        LinearLayout privacidad = Ui.tarjeta(c,
                Ui.tv(c, "👁 Privacidad", 15, Tema.texto, true),
                Ui.tv(c, "Trackers y SDKs: no comprobable sin analizar el IPA y sin base de rastreadores.",
                        12, Tema.tenue, false));
        LinearLayout jailbreak = Ui.tarjeta(c,
                Ui.tv(c, "🔓 Jailbreak", 15, Tema.texto, true),
                Omega.proximamente(c),
                Ui.tv(c, "No comprobable sin un iPhone conectado; no se afirma «no detectado».",
                        12, Tema.tenue, false));
        LinearLayout.LayoutParams lp1 = Ui.lp(0, WRAP);
        lp1.weight = 1f;
        lp1.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        privacidad.setLayoutParams(lp1);
        LinearLayout.LayoutParams lp2 = Ui.lp(0, WRAP);
        lp2.weight = 1f;
        lp2.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        jailbreak.setLayoutParams(lp2);
        filaDos.addView(privacidad);
        filaDos.addView(jailbreak);
        root.addView(filaDos);

        root.addView(tarjetaCve(c, "Para iOS/app sin producto y versión confirmados en un dispositivo."));
        LinearLayout hallazgos = Ui.col(c);
        hallazgos.addView(Omega.seccion(c, "Hallazgos iOS guardados", "Ver detalle ›",
                new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        anadirHallazgosOrigen(a, hallazgos, "iPhone/iOS", 3);
        root.addView(Ui.tarjeta(c, hallazgos));

        root.addView(boton(c, "INICIAR AUDITORÍA COMPLETA", abrirIpa));
        root.addView(tenue(c, "Análisis en el dispositivo del archivo elegido · sin subir archivos"));
        root.addView(botonProximamente(c, "Ecosistema iPhone/iOS", new View.OnClickListener() {
            public void onClick(View v) {
                a.mostrar(envolver(a, "Ecosistema iOS", vistaEcosistemaIos(a)), "Ecosistema iOS");
            }
        }));
        return a.envolverViejo(root, 1, "Módulo iPhone/iOS", "Resumen, IPA, módulos, CVE y hallazgos", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Módulo");
    }

    private static View vistaIpa(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        final CheckBox authIpa = checkAutorizacion(c, "El archivo es mío o tengo autorización para analizarlo.");
        final TextView salidaIpa = resultado(c, "Sin archivo elegido todavía.");
        final TextView archivoEstadoIpa = Ui.tv(c, "Archivo a auditar: no identificado (sin elegir)",
                14, Tema.texto, true);
        final View.OnClickListener elegirIpa = new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, authIpa)) return;
                a.pedirArchivo(new MainActivity.ArchivoCb() {
                    public void ok(final Uri uri, final String nombre) {
                        archivoEstadoIpa.setText("Archivo a auditar: " + valor(nombre));
                        salidaIpa.setText("Analizando " + valor(nombre) + "…");
                        enHilo(new Runnable() {
                            public void run() { ponerTexto(salidaIpa, analizarIpa(c, uri, nombre)); }
                        });
                    }
                });
            }
        };
        // 062 IPA clonada: migas + hero + Seleccionar + rejilla 2x3
        // exactos sobre el analizador real conservado debajo.
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  IPA", "IPA"));
        root.addView(heroClon(c, "asset_aipa_hero", "Paquete de aplicación",
                "iPhone / iOS · análisis local",
                "Listo para analizar · archivo .ipa · sin subir datos"));
        root.addView(botonGrandeClon(c, "Seleccionar IPA", elegirIpa));
        root.addView(tenue(c, "Formatos .ipa · análisis en el dispositivo"));
        root.addView(filaEco2(c,
                tileEco2(c, "asset_aipa_analizar", "Analizar IPA",
                        "Estructura, código y riesgos", false, elegirIpa),
                tileEco2(c, "asset_aipa_firma", "Firma y certificados",
                        "Válida, caducidad y perfiles", false,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                Ui.toast(c, "Firma y provisión reales al analizar el IPA abajo; sin archivo no se afirma validez ni caducidad");
                            }
                        })));
        root.addView(filaEco2(c,
                tileEco2(c, "asset_aipa_permisos", "Permisos y privacidad",
                        "Accesos, datos y rastreo", false,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                Ui.toast(c, "Info.plist/ATS y entitlements reales al analizar el IPA abajo");
                            }
                        }),
                tileEco2(c, "asset_aipa_binarios", "Binarios y librerías",
                        "Frameworks y símbolos", false,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                Ui.toast(c, "Mach-O y dylibs reales al analizar el IPA abajo");
                            }
                        })));
        root.addView(filaEco2(c,
                tileEco2(c, "asset_aipa_recursos", "Recursos",
                        "Imágenes, textos y assets", false,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                Ui.toast(c, "Entradas y recursos reales al analizar el IPA abajo");
                            }
                        }),
                tileEco2(c, "asset_aipa_informe", "Informe de auditoría",
                        "Hallazgos y recomendaciones", false,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                        })));
        root.addView(heroClon(c, "asset_aipa_hero", "Auditoría local",
                "Tus archivos no salen del dispositivo", "Seguro · 100% local"));
        root.addView(cabecera(c, "🍎", "IPA", "Auditoría FreeLLMAPI",
                "Entradas, Info.plist, entitlements, Mach-O/dylib y hash. No se instala nada.",
                "100% LOCAL", true));
        final CheckBox auth = authIpa;
        root.addView(auth);
        final TextView salida = salidaIpa;
        final TextView archivoEstado = archivoEstadoIpa;
        root.addView(Ui.tarjeta(c, archivoEstado,
                Ui.tv(c, "Toca para seleccionar un IPA o ZIP tuyo o autorizado.", 12, Tema.tenue, false)));
        root.addView(modulos(c, 3, new String[][]{
                {"⬢", "IPA / App", "Payload/*.app", "al analizar", ""},
                {"⬢", "Mach-O", "Magia y binarios", "al analizar", ""},
                {"</>", "dylib", "Librerías", "al analizar", ""},
                {"📄", ".plist", "Info.plist y ATS", "al analizar", ""},
                {"🔑", "Entitlements", "Claves detectables", "al analizar", ""},
                {"👆", "SHA-256", "Hash real", "al analizar", ""}
        }, null));
        root.addView(boton(c, "Elegir IPA / ZIP", elegirIpa));
        root.addView(Omega.seccion(c, "Evidencia", "Informe real", null));
        root.addView(Ui.tarjeta(c, salida));
        root.addView(botonCopiar(c, salida, "Copiar informe IPA"));
        return a.envolverViejo(root, 7, "Auditoría IPA", "Elegir IPA, módulos, evidencia e informe", "Más  ›  Auditoría  ›  iPhone/iOS  ›  IPA  ›  Auditoría");
    }

    private static String analizarIpa(Context c, Uri uri, String nombreDado) {
        String origen = "iPhone/iOS · IPA";
        try {
            DatosArchivo d = leerArchivo(c, uri);
            String nombre = nombreDado != null && nombreDado.length() > 0 ? nombreDado : d.nombre;
            StringBuilder sb = new StringBuilder();
            sb.append("Archivo: ").append(nombre).append('\n');
            sb.append("Tamaño: ").append(tamanoLegible(d.tamanoReal)).append('\n');
            sb.append("SHA-256: ").append(d.sha256).append('\n');
            sb.append("Tipo por cabecera: ").append(tipoPorCabecera(d.cabecera, nombre)).append('\n');

            List<EntradaZip> entradas = new ArrayList<EntradaZip>();
            List<String> macho = new ArrayList<String>();
            List<String> dylibs = new ArrayList<String>();
            List<String> entitlementsArchivos = new ArrayList<String>();
            byte[] infoPlist = null;
            byte[] provision = null;
            Set<String> clavesEntitlement = new LinkedHashSet<String>();
            boolean getTaskAllow = false;

            InputStream in = c.getContentResolver().openInputStream(uri);
            if (in == null) return sb + "\nEl proveedor no devolvió contenido.\n";
            ZipInputStream zin = new ZipInputStream(in);
            try {
                ZipEntry e;
                byte[] buf = new byte[32768];
                while ((e = zin.getNextEntry()) != null && entradas.size() < 8000) {
                    String n = seguro(e.getName());
                    entradas.add(new EntradaZip(n, e.getSize()));
                    String bajo = n.toLowerCase(Locale.ROOT);
                    boolean esInfo = bajo.matches("payload/[^/]+\\.app/info\\.plist");
                    boolean esProvision = bajo.endsWith("embedded.mobileprovision");
                    boolean esEntitlements = bajo.endsWith(".entitlements") || bajo.endsWith(".xcent");
                    boolean candidatoMacho = bajo.endsWith(".dylib")
                            || bajo.matches("payload/[^/]+\\.app/[^/]+")
                            || bajo.contains(".framework/");
                    ByteArrayOutputStream captura = null;
                    if (esInfo || esProvision || esEntitlements) captura = new ByteArrayOutputStream();
                    byte[] primeros = new byte[4];
                    int leidosPrimeros = 0;
                    StringBuilder restoTexto = new StringBuilder();
                    int leidos;
                    long totalEntrada = 0;
                    while ((leidos = zin.read(buf)) > 0) {
                        totalEntrada += leidos;
                        if (leidosPrimeros < 4) {
                            int copiar = Math.min(leidos, 4 - leidosPrimeros);
                            System.arraycopy(buf, 0, primeros, leidosPrimeros, copiar);
                            leidosPrimeros += copiar;
                        }
                        if (captura != null && captura.size() < 1048576) {
                            captura.write(buf, 0, Math.min(leidos, 1048576 - captura.size()));
                        }
                        if (candidatoMacho || esProvision) {
                            // Buscar claves de entitlements como texto imprimible, sin guardar el binario.
                            String trozo = restoTexto.toString()
                                    + new String(buf, 0, leidos, StandardCharsets.ISO_8859_1);
                            buscarClavesEntitlement(trozo, clavesEntitlement);
                            if (trozo.contains("get-task-allow")) getTaskAllow = true;
                            restoTexto.setLength(0);
                            if (trozo.length() > 256) restoTexto.append(trozo.substring(trozo.length() - 256));
                            else restoTexto.append(trozo);
                        }
                    }
                    if (esInfo && captura != null) infoPlist = captura.toByteArray();
                    if (esProvision && captura != null) provision = captura.toByteArray();
                    if (esEntitlements) entitlementsArchivos.add(n);
                    if (candidatoMacho && esMagiaMachO(primeros)) {
                        if (bajo.endsWith(".dylib")) {
                            if (dylibs.size() < 80) dylibs.add(n);
                        } else if (macho.size() < 80) {
                            macho.add(n + " (" + tamanoLegible(totalEntrada) + ")");
                        }
                    }
                    zin.closeEntry();
                }
            } finally {
                try { zin.close(); } catch (Exception ignored) { }
                try { in.close(); } catch (Exception ignored) { }
            }

            sb.append("Entradas ZIP leídas: ").append(entradas.size()).append('\n');
            String app = "";
            for (EntradaZip e : entradas) {
                Matcher m = Pattern.compile("(?i)^Payload/([^/]+\\.app)/").matcher(seguro(e.nombre));
                if (m.find()) { app = m.group(1); break; }
            }
            sb.append("Aplicación Payload/*.app: ").append(app.length() == 0 ? "no consta" : app).append('\n');

            if (infoPlist == null) {
                sb.append("Info.plist: no consta en Payload/*.app/Info.plist.\n");
                registrarHallazgo("Media", "IPA/ZIP sin Info.plist localizable: " + nombre,
                        "SHA-256 " + d.sha256 + ", " + entradas.size() + " entradas",
                        "Confirma que es un IPA válido y completo antes de confiar en él.",
                        origen);
            } else if (empiezaCon(infoPlist, 'b', 'p', 'l', 'i', 's', 't')) {
                sb.append("Info.plist: binario (bplist), no legible como texto en este módulo.\n");
                List<String> cadenas = cadenasImprimibles(infoPlist, 4, 120);
                sb.append("Cadenas legibles de Info.plist (muestra):\n");
                for (String s : cadenas) sb.append("  ").append(truncar(s, 160)).append('\n');
            } else {
                String xml = new String(infoPlist, StandardCharsets.UTF_8);
                sb.append("Info.plist: XML legible.\n");
                String[] claves = {"CFBundleIdentifier", "CFBundleName", "CFBundleDisplayName",
                        "CFBundleShortVersionString", "CFBundleVersion", "MinimumOSVersion",
                        "CFBundleExecutable", "DTPlatformVersion", "DTSDKName"};
                for (String clave : claves) {
                    String v = valorPlistXml(xml, clave);
                    if (v.length() > 0) sb.append("  ").append(clave).append(": ").append(v).append('\n');
                }
                if (xml.contains("NSAppTransportSecurity") && xml.contains("NSAllowsArbitraryLoads")) {
                    sb.append("  NSAllowsArbitraryLoads presente en Info.plist: revisar si permite HTTP sin cifrar.\n");
                    registrarHallazgo("Media", "ATS permisivo en Info.plist: " + nombre,
                            "NSAppTransportSecurity con NSAllowsArbitraryLoads en Info.plist",
                            "Limita las excepciones ATS a dominios concretos y usa HTTPS.",
                            origen);
                }
            }

            sb.append("\nMach-O detectados por magia: ").append(macho.size()).append('\n');
            for (String m : macho) sb.append("  ").append(m).append('\n');
            sb.append("dylib detectadas: ").append(dylibs.size()).append('\n');
            for (String dy : dylibs) sb.append("  ").append(dy).append('\n');
            sb.append("Archivos de entitlements sueltos: ")
                    .append(entitlementsArchivos.isEmpty() ? "ninguno consta" : unir(entitlementsArchivos, ", ")).append('\n');
            sb.append("Claves de entitlement detectadas en binario/provisión: ")
                    .append(clavesEntitlement.isEmpty() ? "ninguna detectada como texto"
                            : unir(new ArrayList<String>(clavesEntitlement), ", ")).append('\n');
            sb.append("embedded.mobileprovision: ").append(provision == null ? "no consta" : "presente").append('\n');
            if (provision != null) {
                List<String> cadenas = cadenasImprimibles(provision, 6, 200);
                for (String s : cadenas) {
                    String bajo = s.toLowerCase(Locale.ROOT);
                    if (bajo.contains("expirationdate") || bajo.contains("teamname")
                            || bajo.contains("appidname") || bajo.contains("application-identifier")) {
                        sb.append("  provisión: ").append(truncar(s, 200)).append('\n');
                    }
                }
            }
            if (getTaskAllow) {
                sb.append("get-task-allow detectado: posible compilación de depuración.\n");
                registrarHallazgo("Alta", "get-task-allow en IPA: " + nombre,
                        "Cadena get-task-allow detectada en ejecutable/provisión; SHA-256 " + d.sha256,
                        "No distribuyas compilaciones con get-task-allow; usa firma de producción/App Store.",
                        origen);
            }
            sb.append("\nCVE: sin versión confirmada de iOS/app en un dispositivo queda UNKNOWN en GLOBAL CVE; no se inventa CVE.\n");
            sb.append("\nPrimeras entradas:\n");
            for (int i = 0; i < entradas.size() && i < 80; i++) {
                sb.append("  ").append(entradas.get(i).nombre).append('\n');
            }
            if (entradas.size() > 80) sb.append("  … y ").append(entradas.size() - 80).append(" más\n");
            return sb.toString();
        } catch (Exception e) {
            return "No se pudo analizar el IPA/ZIP: " + mensajeError(e);
        }
    }

    private static boolean esMagiaMachO(byte[] h) {
        return empiezaCon(h, 0xfe, 0xed, 0xfa, 0xce) || empiezaCon(h, 0xfe, 0xed, 0xfa, 0xcf)
                || empiezaCon(h, 0xce, 0xfa, 0xed, 0xfe) || empiezaCon(h, 0xcf, 0xfa, 0xed, 0xfe)
                || empiezaCon(h, 0xca, 0xfe, 0xba, 0xbe) || empiezaCon(h, 0xbe, 0xba, 0xfe, 0xca);
    }

    private static void buscarClavesEntitlement(String texto, Set<String> destino) {
        String[] claves = {
                "application-identifier", "com.apple.developer.team-identifier",
                "com.apple.developer.associated-domains", "aps-environment",
                "com.apple.security.application-groups", "keychain-access-groups",
                "com.apple.developer.networking.wifi-info", "com.apple.developer.healthkit",
                "com.apple.developer.homekit", "com.apple.developer.siri",
                "get-task-allow", "com.apple.private", "platform-application"
        };
        for (String clave : claves) {
            if (texto.contains(clave)) destino.add(clave);
        }
    }

    private static String valorPlistXml(String xml, String clave) {
        try {
            Pattern p = Pattern.compile("<key>\\s*" + Pattern.quote(clave)
                    + "\\s*</key>\\s*<(?:string|integer|real)>([^<]*)</(?:string|integer|real)>");
            Matcher m = p.matcher(xml);
            return m.find() ? m.group(1).trim() : "";
        } catch (Exception e) {
            return "";
        }
    }

    private static List<String> cadenasImprimibles(byte[] datos, int minimo, int maximo) {
        List<String> lista = new ArrayList<String>();
        StringBuilder actual = new StringBuilder();
        for (byte b : datos) {
            int v = b & 0xff;
            if (v >= 32 && v < 127) {
                actual.append((char) v);
            } else {
                if (actual.length() >= minimo && lista.size() < maximo) lista.add(actual.toString());
                actual.setLength(0);
                if (lista.size() >= maximo) break;
            }
        }
        if (actual.length() >= minimo && lista.size() < maximo) lista.add(actual.toString());
        return lista;
    }

    private static void abrirJailbreakClon(final MainActivity a) {
        a.mostrar(envolverConVolver(a, "Jailbreak", vistaJailbreakClon(a),
                new Runnable() {
                    public void run() {
                        a.mostrar(envolver(a, "Ecosistema iOS",
                                vistaEcosistemaIos(a)), "Ecosistema iOS");
                    }
                }, true, "← Volver a Ecosistema iOS"), "Jailbreak");
    }

    /** 064 Jailbreak clonada: hero + 5 filas + botón exactos sobre la
     *  información real conservada debajo. Sin iPhone conectado no se
     *  afirma «Listo/Actualizadas/Riesgo medio» de la imagen ni se
     *  ejecuta ningún jailbreak. */
    private static View vistaJailbreakClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Jailbreak", "Jailbreak"));
        root.addView(heroClon(c, "asset_ajail_hero", "Estado del jailbreak",
                "Consulta si tu iPhone/iOS admite jailbreak y su estado actual",
                "Sin iPhone conectado: no comprobable · iOS no identificado"));
        String motivoJail = "sin un iPhone/iPad conectado e identificado (chip y versión exacta de iOS) no es comprobable; no se ejecuta ningún jailbreak ni explotación";
        root.addView(filaClonLista(c, "asset_ajail_compatibilidad", "Compatibilidad",
                "Versiones de iOS y dispositivos compatibles", true, null,
                proxEco(c, motivoJail)));
        root.addView(filaClonLista(c, "asset_ajail_herramientas", "Herramientas conocidas",
                "checkra1n, palera1n, unc0ver y más", true, null,
                proxEco(c, "herramientas solo informativas abajo; su disponibilidad depende del chip y la versión exacta, no comprobables aquí")));
        root.addView(filaClonLista(c, "asset_ajail_ajustes", "Ajustes y tweaks",
                "Gestión de paquetes, fuentes y tweaks", true, null,
                proxEco(c, "sin jailbreak comprobado ni catálogo de fuentes verificado no se gestionan paquetes ni tweaks")));
        root.addView(filaClonLista(c, "asset_ajail_seguridad", "Seguridad y riesgos",
                "Garantía, vulnerabilidades y precauciones", false, null,
                new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        root.addView(filaClonLista(c, "asset_ajail_diagnostico", "Diagnóstico",
                "Detecta si el jailbreak está activo o no", true, null,
                proxEco(c, motivoJail)));
        root.addView(botonGrandeClon(c, "Auditar jailbreak",
                proxEco(c, motivoJail)));
        root.addView(tenue(c, "Análisis local · sin modificar tu dispositivo"));
        root.addView(tarjetaTextoProximamente(c, "Jailbreak",
                "La disponibilidad depende del chip, la versión exacta de iOS y el tipo de jailbreak (rootless/rootful). Estado aquí: no comprobable sin dispositivo. Antes de cualquier paso: copia completa, versión exacta y fuente oficial del proyecto (checkra1n, palera1n, Dopamine, unc0ver…). No se ejecuta ningún jailbreak."
                        + "\nEstado: informativo / no comprobado. Ejecución jailbreak/restauración aún no conectada."));
        return a.envolverViejo(root, 9, "Detalle Jailbreak", "Estado honesto sin modificar el dispositivo", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Jailbreak  ›  Detalle");
    }

    /** Tile vertical 065-068: asset grande, nombre, PRÓXIMAMENTE rojo
     *  bajo el nombre si falta capacidad, subtítulo real y chip/botón
     *  inferior tal cual la imagen. */
    private static View tileIos2(Context c, String asset, String nombre,
            String sub, String chip, boolean prox,
            View.OnClickListener accion) {
        LinearLayout col = Ui.col(c);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setBackground(Clon.cristal(c, Clon.CIAN, 18f, false));
        col.setPadding(Ui.dp(c, 8), Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 10));
        if (Clon.hayAsset(c, asset)) col.addView(Clon.asset(c, asset, 88));
        TextView n = Ui.uniforme(Ui.tv(c, nombre, 16, Tema.texto, true), 2);
        n.setGravity(Gravity.CENTER);
        n.setPadding(0, Ui.dp(c, 8), 0, 0);
        col.addView(n);
        if (prox) col.addView(Omega.proximamente(c));
        if (sub != null) {
            TextView d = Ui.uniforme(Ui.tv(c, sub, 12, Tema.tenue, false), 2);
            d.setGravity(Gravity.CENTER);
            col.addView(d);
        }
        if (chip != null) {
            TextView ch = Ui.tv(c, chip, 12, Omega.CIAN, true);
            ch.setGravity(Gravity.CENTER);
            ch.setBackground(Clon.chipContorno(c, Clon.CIAN));
            ch.setPadding(Ui.dp(c, 12), Ui.dp(c, 6), Ui.dp(c, 12), Ui.dp(c, 6));
            LinearLayout.LayoutParams lpCh = Ui.lp(WRAP, WRAP);
            lpCh.setMargins(0, Ui.dp(c, 8), 0, 0);
            ch.setLayoutParams(lpCh);
            col.addView(ch);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, Ui.dp(c, prox ? 252 : 232), 1f);
        lp.setMargins(Ui.dp(c, 4), Ui.dp(c, 5), Ui.dp(c, 4), Ui.dp(c, 5));
        col.setLayoutParams(lp);
        col.setOnClickListener(accion);
        Clon.animarPresion(col);
        return col;
    }

    private static void abrirIosClon(final MainActivity a, String titulo,
            View vista) {
        a.mostrar(envolverConVolver(a, titulo, vista,
                new Runnable() {
                    public void run() {
                        a.mostrar(envolver(a, "Ecosistema iOS",
                                vistaEcosistemaIos(a)), "Ecosistema iOS");
                    }
                }, true, "← Volver a Ecosistema iOS"), titulo);
    }

    private static void abrirVulnerabilidadesIosClon(final MainActivity a) {
        abrirIosClon(a, "Vulnerabilidades", vistaVulnerabilidadesIosClon(a));
    }

    private static void abrirFirmwareIpswClon(final MainActivity a) {
        abrirIosClon(a, "Firmware IPSW", vistaFirmwareIpswClon(a));
    }

    private static void abrirHerramientasIosClon(final MainActivity a) {
        abrirIosClon(a, "Herramientas iOS", vistaHerramientasIosClon(a));
    }

    private static void abrirRepositoriosIosClon(final MainActivity a) {
        abrirIosClon(a, "Repositorios iOS", vistaRepositoriosIosClon(a));
    }

    /** 065 Vulnerabilidades iOS clonada: rejilla 2x3 + Riesgo general +
     *  Analizar/Ver hallazgos exactos sobre GLOBAL CVE y los hallazgos
     *  reales conservados debajo. Sin iPhone conectado no se afirma
     *  versión, parche, «ALTO» ni porcentaje de la imagen. */
    private static View vistaVulnerabilidadesIosClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Vulnerabilidades", "Vulnerabilidades"));
        List<JSONObject> hallazgosIos = hallazgosDeOrigen("iPhone/iOS");
        int criticas = 0, altas = 0, medias = 0;
        for (JSONObject o : hallazgosIos) {
            String sev = normalizarSeveridad(o.optString("severidad"));
            if ("Crítica".equals(sev)) criticas++;
            else if ("Alta".equals(sev)) altas++;
            else if ("Media".equals(sev)) medias++;
        }
        int enCache = 0;
        try { enCache = CveDb.get(c).contar(); } catch (Exception ignored) { }
        String motivoIos = "sin un iPhone/iPad conectado e identificado no es comprobable; no se afirma versión ni parche";
        root.addView(filaEco2(c,
                tileIos2(c, "asset_avulnios_cve", "CVE conocidas",
                        enCache > 0 ? enCache + " registros en caché GLOBAL CVE"
                                : "Sin sincronizar aún (GLOBAL CVE)",
                        hallazgosIos.size() + " hallazgos iOS guardados", false,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                        }),
                tileIos2(c, "asset_avulnios_version", "Versión de iOS expuesta",
                        "Sin iPhone conectado: no identificada",
                        "No comprobable", true, proxEco(c, motivoIos))));
        root.addView(filaEco2(c,
                tileIos2(c, "asset_avulnios_servicios", "Servicios expuestos",
                        "Puertos del objetivo propio o autorizado",
                        "Revisar puertos", false,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirSeccion(a, "Red"); }
                        }),
                tileIos2(c, "asset_avulnios_permisos", "Permisos sensibles",
                        "Acceso a datos y hardware en el IPA",
                        "Al analizar el IPA", false,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                a.mostrar(envolver(a, "IPA", vistaIpa(a)), "IPA");
                            }
                        })));
        root.addView(filaEco2(c,
                tileIos2(c, "asset_avulnios_severidad", "Riesgo por severidad",
                        "Crítica " + criticas + " · Alta " + altas
                                + " · Media " + medias + " (guardados)",
                        hallazgosIos.size() + " en total", false,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                        }),
                tileIos2(c, "asset_avulnios_actualizaciones",
                        "Actualizaciones de seguridad",
                        "Último parche: sin iPhone no comprobable",
                        "No comprobable", true, proxEco(c, motivoIos))));
        root.addView(heroClon(c, "asset_avulnios_semaforo", "Riesgo general",
                "Ecosistema iOS · sin iPhone conectado: no comprobable",
                criticas + " crítica(s) · " + altas + " alta(s) guardada(s)"));
        root.addView(botonesEco2(c, "Analizar",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        a.mostrar(envolver(a, "IPA", vistaIpa(a)), "IPA");
                    }
                },
                "Ver hallazgos (" + hallazgosIos.size() + ")",
                new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        // Módulo real conservado debajo íntegro.
        root.addView(tarjetaTexto(c, "Vulnerabilidades",
                "Sin producto y versión confirmados en un dispositivo real queda UNKNOWN en GLOBAL CVE. No se inventa ninguna CVE de iOS."));
        root.addView(tarjetaCve(c, "Para iOS sin dispositivo identificado."));
        LinearLayout hallazgos = Ui.col(c);
        hallazgos.addView(Omega.seccion(c, "Hallazgos iOS guardados", "Ver detalle ›",
                new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        anadirHallazgosOrigen(a, hallazgos, "iPhone/iOS", 3);
        root.addView(Ui.tarjeta(c, hallazgos));
        return a.envolverViejo(root, 6, "Detalle Vulnerabilidades", "Texto, GLOBAL CVE y hallazgos iOS", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Vulnerabilidades  ›  Detalle");
    }

    /** 066 Firmware IPSW clonada: rejilla 2x2 + Descargar/Restaurar +
     *  tarjeta de descarga 0% + Comprobar firma/Descargar exactos sobre
     *  el identificador de archivo real conservado debajo. Sin iPhone
     *  conectado ni servicio de firma consultado no se afirma versión,
     *  modelo, «Firmado» ni hash de la imagen; no se descarga ni se
     *  restaura nada. */
    private static View vistaFirmwareIpswClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Firmware IPSW", "Firmware IPSW"));
        String motivoFirma = "sin un iPhone/iPad conectado ni consultar el servicio de firmas de Apple para el modelo y compilación exactos no es comprobable; no se descarga ni se restaura nada";
        final CheckBox authIpsw = checkAutorizacion(c,
                "El archivo es mío o tengo autorización para analizarlo.");
        final TextView salidaIpsw = resultado(c, "Sin archivo elegido todavía.");
        final View.OnClickListener identificarIpsw = new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, authIpsw)) return;
                a.pedirArchivo(new MainActivity.ArchivoCb() {
                    public void ok(final Uri uri, final String nombre) {
                        salidaIpsw.setText("Identificando " + valor(nombre) + "…");
                        enHilo(new Runnable() {
                            public void run() {
                                ponerTexto(salidaIpsw, analizarRom(c, uri, nombre));
                            }
                        });
                    }
                });
            }
        };
        root.addView(filaEco2(c,
                tileIos2(c, "asset_afirmios_version", "Versión instalada",
                        "Sin iPhone conectado: no identificada",
                        "No comprobable", true, proxEco(c, motivoFirma)),
                tileIos2(c, "asset_afirmios_firmado", "IPSW firmado",
                        "Ventana de firma no consultada",
                        "No comprobable", true, proxEco(c, motivoFirma))));
        root.addView(filaEco2(c,
                tileIos2(c, "asset_afirmios_compatibilidad",
                        "Compatibilidad del dispositivo",
                        "Modelo no identificado",
                        "No comprobable", true, proxEco(c, motivoFirma)),
                tileIos2(c, "asset_afirmios_hash", "Hash SHA-256",
                        "Del archivo IPSW que elijas abajo",
                        "Identificar archivo", false,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                Ui.toast(c, "SHA-256 real abajo: confirma autorización y elige el IPSW; sin archivo no se afirma ningún hash");
                            }
                        })));
        root.addView(filaClonLista(c, "asset_afirmios_descargar",
                "Descargar firmware",
                "Sin catálogo verificado ni modelo identificado", true, null,
                proxEco(c, "descarga de IPSW no conectada: falta catálogo oficial verificado para el modelo exacto y ventana de firma consultada; no se descarga nada")));
        root.addView(filaClonLista(c, "asset_afirmios_restaurar",
                "Restaurar con IPSW",
                "Requiere cable USB-C y PC / Mac", true, null,
                proxEco(c, "restauración no conectada: exige iPhone en modo recuperación, IPSW firmado para el modelo exacto y PC/Mac; no se restaura nada")));
        LinearLayout descarga = Ui.col(c);
        LinearLayout filaDescarga = Ui.row(c);
        filaDescarga.addView(Ui.tv(c, "Descarga del firmware", 16, Tema.texto, true),
                new LinearLayout.LayoutParams(0, WRAP, 1f));
        filaDescarga.addView(Ui.tv(c, "0%  ", 18, Omega.CIAN, true));
        filaDescarga.addView(Ui.tv(c, "Sin descarga en curso", 12, Tema.tenue, false));
        descarga.addView(filaDescarga);
        TextView proxDescarga = Omega.proximamente(c);
        proxDescarga.setGravity(Gravity.START);
        descarga.addView(proxDescarga);
        View barraFondo = new View(c);
        barraFondo.setBackground(Clon.cristal(c, Clon.CIAN, 8f, false));
        LinearLayout.LayoutParams lpBarra = Ui.lp(MATCH, Ui.dp(c, 14));
        lpBarra.setMargins(0, Ui.dp(c, 8), 0, Ui.dp(c, 4));
        barraFondo.setLayoutParams(lpBarra);
        descarga.addView(barraFondo);
        descarga.addView(Ui.tv(c, "0 MB · sin tamaño: ningún IPSW elegido ni descargando",
                12, Tema.tenue, false));
        root.addView(Ui.tarjeta(c, descarga));
        root.addView(botonesEco2(c, "Comprobar firma",
                proxEco(c, motivoFirma),
                "Descargar",
                proxEco(c, "descarga de IPSW no conectada: falta catálogo oficial verificado para el modelo exacto; no se descarga nada")));
        // Módulo real conservado debajo íntegro: identificar el archivo.
        root.addView(tarjetaTextoProximamente(c, "Firmware IPSW",
                "Apple firma firmware durante ventanas limitadas; un IPSW no firmado normalmente no se puede restaurar. Estado aquí: no comprobable sin consultar el servicio de firmas para el modelo y compilación exactos. No se descarga ni se restaura nada."
                        + "\nEstado: informativo / no comprobado. Ejecución jailbreak/restauración aún no conectada."));
        root.addView(authIpsw);
        root.addView(boton(c, "Elegir IPSW / ZIP e identificarlo (SHA-256)", identificarIpsw));
        root.addView(Omega.seccion(c, "Evidencia", "Informe real", null));
        root.addView(Ui.tarjeta(c, salidaIpsw));
        root.addView(botonCopiar(c, salidaIpsw, "Copiar informe IPSW"));
        return a.envolverViejo(root, 7, "Identificar IPSW", "Autorización, elegir IPSW, evidencia e informe", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Firmware IPSW  ›  Identificar");
    }

    /** 067 Herramientas iOS clonada: encabezado + rejilla 2x3 con
     *  «Abrir herramienta» + Ver todas + Auditoría iOS exactos sobre
     *  las herramientas reales existentes. Copia de seguridad sin
     *  iPhone/iCloud conectado: PRÓXIMAMENTE rojo, sin afirmar copia. */
    private static View vistaHerramientasIosClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Herramientas", "Herramientas"));
        root.addView(tenue(c, "Herramientas iOS · 6 herramientas · Ecosistema iOS"));
        root.addView(filaEco2(c,
                tileIos2(c, "asset_aherramientasios_ipa", "Analizador IPA",
                        "Inspección · Desempaquetado · Permisos",
                        "Abrir herramienta →", false,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                a.mostrar(envolver(a, "IPA", vistaIpa(a)), "IPA");
                            }
                        }),
                tileIos2(c, "asset_aherramientasios_red", "Escáner de red",
                        "Puertos · Servicios · Dispositivos",
                        "Abrir herramienta →", false,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirSeccion(a, "Red"); }
                        })));
        root.addView(filaEco2(c,
                tileIos2(c, "asset_aherramientasios_certificados",
                        "Inspector de certificados",
                        "SSL · Cadena · Validez (firma del IPA)",
                        "Abrir herramienta →", false,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                a.mostrar(envolver(a, "IPA", vistaIpa(a)), "IPA");
                            }
                        }),
                tileIos2(c, "asset_aherramientasios_registro",
                        "Registro del sistema",
                        "Logs · Procesos · Consola",
                        "Abrir herramienta →", false,
                        new View.OnClickListener() {
                            public void onClick(View v) { a.irA("registros"); }
                        })));
        root.addView(filaEco2(c,
                tileIos2(c, "asset_aherramientasios_copia", "Copia de seguridad",
                        "iCloud · Local · Cifrado",
                        "Abrir herramienta →", true,
                        proxEco(c, "copia de un iPhone no conectada: falta iPhone/iCloud conectado y autorizado; no se afirma ninguna copia")),
                tileIos2(c, "asset_aherramientasios_usb", "Diagnóstico USB",
                        "Conexión · Transferencia · Estado",
                        "Abrir herramienta →", false,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                abrirSeccion(a, "Conexión USB universal");
                            }
                        })));
        root.addView(botonGrandeClon(c, "Ver todas",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        a.mostrar(envolver(a, "Ecosistema iOS",
                                vistaEcosistemaIos(a)), "Ecosistema iOS");
                    }
                }));
        root.addView(heroClon(c, "asset_aherramientasios_auditoria",
                "Auditoría iOS", "Análisis local · Sin conexión · Seguro",
                hallazgosDeOrigen("iPhone/iOS").size()
                        + " hallazgos iOS guardados"));
        // Módulo real conservado debajo íntegro.
        root.addView(tarjetaTexto(c, "Herramientas",
                "Sileo/Zebra son los gestores habituales en jailbreaks modernos; Cydia es histórico. Estado aquí: informativo; no se instalan tweaks desde esta app. Las herramientas de arriba abren los módulos reales existentes."));
        return a.envolverViejo(root, 7, "Detalle Herramientas", "Alcance real de las herramientas iOS", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Herramientas  ›  Detalle");
    }

    /** 068 Repositorios iOS clonada: hero Ecosistema iOS + rejilla 2x3
     *  + Actualizar/Añadir fuente + Última actualización exactos sobre
     *  el módulo real conservado debajo. Sin catálogo verificado no se
     *  afirma «Sincronizado», paquetes ni fuentes guardadas. */
    private static View vistaRepositoriosIosClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Repositorios", "Repositorios"));
        root.addView(heroClon(c, "asset_areposios_hero", "Ecosistema iOS",
                "Repositorios · Paquetes · Firmas",
                "Sin catálogo verificado · no sincronizado"));
        String motivoRepos = "sin catálogo de repositorios verificado en la app no es comprobable; no se afirma ninguna fuente, paquete ni tweak";
        root.addView(filaEco2(c,
                tileIos2(c, "asset_areposios_fuentes", "Fuentes oficiales",
                        "Apple · GitHub · Cydia",
                        "No verificadas aquí", true, proxEco(c, motivoRepos)),
                tileIos2(c, "asset_areposios_anadir", "Añadir repositorio",
                        "URL · Git · HTTPS",
                        "Sin catálogo", true, proxEco(c, motivoRepos))));
        root.addView(filaEco2(c,
                tileIos2(c, "asset_areposios_paquetes", "Paquetes disponibles",
                        "Sin catálogo verificado",
                        "No comprobable", true, proxEco(c, motivoRepos)),
                tileIos2(c, "asset_areposios_indices", "Actualizar índices",
                        "Índices · Metadatos",
                        "Sin sincronizar", true, proxEco(c, motivoRepos))));
        root.addView(filaEco2(c,
                tileIos2(c, "asset_areposios_firma", "Verificar firma",
                        "PGP · SHA-256 · Certificados",
                        "Hash real en Firmware IPSW", false,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirFirmwareIpswClon(a); }
                        }),
                tileIos2(c, "asset_areposios_guardados", "Repositorios guardados",
                        "0 guardados en la app",
                        "Gestionar", true, proxEco(c, motivoRepos))));
        root.addView(botonesEco2(c, "Actualizar", proxEco(c, motivoRepos),
                "Añadir fuente", proxEco(c, motivoRepos)));
        root.addView(filaClonLista(c, "asset_areposios_ultima",
                "Última actualización",
                "Sin sincronización registrada", true, null,
                proxEco(c, motivoRepos)));
        // Módulo real conservado debajo íntegro.
        root.addView(tarjetaTextoProximamente(c, "Repositorios",
                "Sin catálogo de repositorios verificado en la app: no se afirma ninguna fuente ni tweak."
                        + "\nEstado: informativo / no comprobado. Ejecución jailbreak/restauración aún no conectada."));
        return a.envolverViejo(root, 7, "Detalle Repositorios", "Estado honesto de repositorios iOS", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Repositorios  ›  Detalle");
    }

    private static void abrirCompatibilidadIosClon(final MainActivity a) {
        abrirIosClon(a, "Compatibilidad iOS", vistaCompatibilidadIosClon(a));
    }

    private static void abrirDiagnosticoIosClon(final MainActivity a) {
        abrirIosClon(a, "Diagnóstico iOS", vistaDiagnosticoIosClon(a));
    }

    private static void abrirInstalacionIosClon(final MainActivity a) {
        abrirIosClon(a, "Instalación iOS", vistaInstalacionIosClon(a));
    }

    private static void abrirRestauracionIosClon(final MainActivity a) {
        abrirIosClon(a, "Restauración iOS", vistaRestauracionIosClon(a));
    }

    private static void abrirFirmaAppsIosClon(final MainActivity a) {
        abrirIosClon(a, "Firma de apps", vistaFirmaAppsIosClon(a));
    }

    /** Tarjeta de progreso 070-072 tal cual la imagen: 0% real, sin
     *  proceso en curso; PRÓXIMAMENTE rojo bajo el título. */
    private static View progresoClonIos(Context c, String asset,
            String titulo, String estado) {
        LinearLayout col = Ui.col(c);
        LinearLayout fila = Ui.row(c);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        if (Clon.hayAsset(c, asset)) fila.addView(Clon.asset(c, asset, 44));
        LinearLayout textos = Ui.col(c);
        textos.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0);
        textos.addView(Ui.tv(c, titulo, 16, Tema.texto, true));
        TextView p = Omega.proximamente(c);
        p.setGravity(Gravity.START);
        textos.addView(p);
        fila.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
        fila.addView(Ui.tv(c, "0%", 20, Omega.CIAN, true));
        col.addView(fila);
        View barraFondo = new View(c);
        barraFondo.setBackground(Clon.cristal(c, Clon.CIAN, 8f, false));
        LinearLayout.LayoutParams lpBarra = Ui.lp(MATCH, Ui.dp(c, 14));
        lpBarra.setMargins(0, Ui.dp(c, 8), 0, Ui.dp(c, 4));
        barraFondo.setLayoutParams(lpBarra);
        col.addView(barraFondo);
        col.addView(Ui.tv(c, estado, 12, Tema.tenue, false));
        return Ui.tarjeta(c, col);
    }

    /** 069 Compatibilidad iOS clonada: hero + 5 filas + botón exactos
     *  sobre el módulo real conservado debajo. Sin iPhone conectado no
     *  se afirma versión ni modelo; arquitectura y espacio son los
     *  reales de este teléfono. */
    private static View vistaCompatibilidadIosClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Compatibilidad", "Compatibilidad"));
        String motivoCompat = "sin un iPhone/iPad conectado e identificado (modelo, chip y versión exacta de iOS) no es comprobable; no se afirma compatibilidad";
        root.addView(heroClon(c, "asset_acompatios_hero", "Compatibilidad",
                "Sin verificar · pendiente",
                "Se verificará al conectar el dispositivo · "
                        + dispositivosUsb(c).size()
                        + " dispositivo(s) USB visibles en este teléfono"));
        root.addView(filaClonLista(c, "asset_acompatios_version",
                "Versión de iOS",
                "Pendiente · comprobar en el iPhone conectado", true, null,
                proxEco(c, motivoCompat)));
        root.addView(filaClonLista(c, "asset_acompatios_modelo",
                "Modelo del dispositivo",
                "Pendiente · comprobar en el iPhone conectado", true, null,
                proxEco(c, motivoCompat)));
        String abi = Build.SUPPORTED_ABIS != null
                && Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "no comprobable";
        root.addView(filaClonLista(c, "asset_acompatios_arquitectura",
                "Arquitectura",
                abi + " · de este teléfono (Android), no del iPhone",
                false, "● LISTO",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        a.mostrar(envolver(a, "Dispositivo",
                                vistaDispositivo(a)), "Dispositivo");
                    }
                }));
        root.addView(filaClonLista(c, "asset_acompatios_firma",
                "Firma y certificados",
                "Revisar en el IPA elegido (provisión y entitlements)",
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) { abrirFirmaAppsIosClon(a); }
                }));
        int pct = almacenamientoUsadoPct();
        root.addView(filaClonLista(c, "asset_acompatios_espacio",
                "Espacio disponible",
                textoAlmacenamiento() + " · el del iPhone no comprobable",
                false, pct < 0 ? null : pct + "% usado",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        a.mostrar(envolver(a, "Dispositivo",
                                vistaDispositivo(a)), "Dispositivo");
                    }
                }));
        root.addView(botonGrandeClon(c, "COMPROBAR COMPATIBILIDAD",
                "asset_acompatios_comprobar", proxEco(c, motivoCompat)));
        root.addView(tenue(c, "Sin datos inventados: se lee del dispositivo conectado."));
        // Módulo real conservado debajo íntegro.
        root.addView(tarjetaTextoProximamente(c, "Compatibilidad",
                "Compatibilidad no comprobable sin identificar el dispositivo, chip y versión exacta de iOS. checkm8/BootROM solo aplica a chips antiguos concretos; no se ejecuta ninguna explotación."
                        + "\nEstado: informativo / no comprobado. Ejecución jailbreak/restauración aún no conectada."));
        return a.envolverViejo(root, 9, "Detalle Compatibilidad", "Sin datos inventados del dispositivo", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Compatibilidad  ›  Detalle");
    }

    /** 070 Diagnóstico iOS clonada: hero + progreso 0% + 5 filas +
     *  Ejecutar/Ver registros exactos sobre los hallazgos reales
     *  conservados debajo. Sin iPhone conectado no se ejecuta ningún
     *  diagnóstico del iPhone ni se afirma «REVISAR» de la imagen. */
    private static View vistaDiagnosticoIosClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Diagnóstico", "Diagnóstico"));
        String motivoDiag = "sin un iPhone/iPad conectado y autorizado no hay diagnóstico del dispositivo iOS; no se ejecuta nada sobre él";
        List<JSONObject> hallazgosIos = hallazgosDeOrigen("iPhone/iOS");
        int criticas = 0, altas = 0;
        for (JSONObject o : hallazgosIos) {
            String sev = normalizarSeveridad(o.optString("severidad"));
            if ("Crítica".equals(sev)) criticas++;
            else if ("Alta".equals(sev)) altas++;
        }
        root.addView(heroClon(c, "asset_adiagios_hero",
                "Diagnóstico del dispositivo",
                "Ecosistema iOS · iPhone/iOS · módulo iOS",
                "Sin ejecutar · sin iPhone conectado"));
        root.addView(progresoClonIos(c, "asset_adiagios_hero", "Progreso",
                "0 · sin ejecutar · 100 al completar un diagnóstico real"));
        root.addView(filaClonLista(c, "asset_adiagios_conexion",
                "Conexión con el dispositivo",
                "USB · Confianza · Sincronización · "
                        + dispositivosUsb(c).size()
                        + " USB visibles en este teléfono", true, null,
                proxEco(c, motivoDiag)));
        root.addView(filaClonLista(c, "asset_adiagios_sistema",
                "Sistema y versión",
                "iOS · Build · Compatibilidad · pendiente", true, null,
                proxEco(c, motivoDiag)));
        root.addView(filaClonLista(c, "asset_adiagios_bateria",
                "Batería y almacenamiento",
                "De este teléfono: " + textoBateriaReal(c) + " · "
                        + textoAlmacenamiento()
                        + " · salud del iPhone no comprobable",
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        a.mostrar(envolver(a, "Dispositivo",
                                vistaDispositivo(a)), "Dispositivo");
                    }
                }));
        root.addView(filaClonLista(c, "asset_adiagios_registros",
                "Registros del sistema",
                "Logs · Procesos · Servicios · registros de la app",
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) { a.irA("registros"); }
                }));
        root.addView(filaClonLista(c, "asset_adiagios_errores",
                "Errores recientes",
                "Fallos · Cierres · Alertas · " + criticas
                        + " crítica(s) y " + altas
                        + " alta(s) iOS guardada(s)", false, null,
                new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        root.addView(botonesEco2(c, "EJECUTAR DIAGNÓSTICO",
                proxEco(c, motivoDiag),
                "VER REGISTROS",
                new View.OnClickListener() {
                    public void onClick(View v) { a.irA("registros"); }
                }));
        root.addView(tenue(c, "Resultados reales del dispositivo conectado."));
        // Módulo real conservado debajo íntegro.
        root.addView(tarjetaTextoProximamente(c, "Diagnóstico",
                "Sin iPhone conectado no hay diagnóstico del dispositivo: jailbreak, versión y SEP quedan no comprobables. Sí puedes analizar un IPA en iPhone/iOS."
                        + "\nEstado: informativo / no comprobado. Ejecución jailbreak/restauración aún no conectada."));
        LinearLayout hallazgos = Ui.col(c);
        hallazgos.addView(Omega.seccion(c, "Hallazgos iOS guardados", "Ver detalle ›",
                new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        anadirHallazgosOrigen(a, hallazgos, "iPhone/iOS", 3);
        root.addView(Ui.tarjeta(c, hallazgos));
        return a.envolverViejo(root, 10, "Detalle Diagnóstico", "Estado honesto y hallazgos iOS", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Diagnóstico  ›  Detalle");
    }

    /** 071 Instalación iOS clonada: hero + 4 pasos + progreso 0% +
     *  Elegir/Instalar exactos sobre el analizador IPA real. Elegir y
     *  comprobar firma son reales; instalar en un iPhone no está
     *  conectado y no se instala nada. */
    private static View vistaInstalacionIosClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Instalación", "Instalación"));
        String motivoInstalar = "instalar un IPA en un iPhone no está conectado: falta iPhone conectado y autorizado, firma válida para ese dispositivo y canal de instalación verificado; no se instala nada";
        View.OnClickListener abrirIpa = new View.OnClickListener() {
            public void onClick(View v) {
                a.mostrar(envolver(a, "IPA", vistaIpa(a)), "IPA");
            }
        };
        root.addView(heroClon(c, "asset_ainstios_hero",
                "Instalación de apps iPhone / iOS",
                "Ecosistema iOS · archivos IPA, análisis local verificado",
                "Firma y soporte IPA al analizar · sin iPhone conectado"));
        root.addView(filaClonLista(c, "asset_ainstios_elegir",
                "1. Elegir archivo IPA",
                "Selecciona el paquete .ipa a analizar", false, null,
                abrirIpa));
        root.addView(filaClonLista(c, "asset_ainstios_firma",
                "2. Comprobar firma",
                "Certificado, perfil y entitlements del IPA elegido",
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) { abrirFirmaAppsIosClon(a); }
                }));
        root.addView(filaClonLista(c, "asset_ainstios_conectar",
                "3. Conectar dispositivo",
                "iPhone conectado por USB o Wi-Fi · pendiente", true, null,
                proxEco(c, motivoInstalar)));
        root.addView(filaClonLista(c, "asset_ainstios_instalar",
                "4. Instalar y verificar",
                "Instala la app y confirma el estado · pendiente",
                true, null, proxEco(c, motivoInstalar)));
        root.addView(progresoClonIos(c, "asset_ainstios_progreso",
                "Progreso de instalación",
                "Inicio · en espera · sin instalación en curso"));
        root.addView(botonGrandeClon(c, "ELEGIR ARCHIVO IPA",
                "asset_ainstios_boton", abrirIpa));
        root.addView(boton(c, "INSTALAR", proxEco(c, motivoInstalar)));
        root.addView(tarjetaTexto(c, "⚠ Solo instala archivos de origen confiable.",
                "Analiza antes el IPA: estructura, provisión, entitlements y hash reales, sin subir el archivo."));
        // Módulo real conservado debajo íntegro.
        root.addView(tarjetaTextoProximamente(c, "Instalación",
                "Guía general: copia completa, versión exacta, fuente oficial y confirmación antes de pasos destructivos. La instalación guiada aún no está conectada."
                        + "\nEstado: informativo / no comprobado. Ejecución jailbreak/restauración aún no conectada."));
        root.addView(boton(c, "Analizar IPA (real)", abrirIpa));
        return a.envolverViejo(root, 10, "Detalle Instalación", "Origen confiable, motivo y analizar IPA real", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Instalación  ›  Detalle");
    }

    /** 072 Restauración iOS clonada: hero + 4 filas + progreso 0% +
     *  aviso + Preparar/Cancelar exactos sobre el módulo real
     *  conservado debajo. Sin iPhone ni copia no se afirma «Listo» de
     *  la imagen y no se restaura nada. */
    private static View vistaRestauracionIosClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Restauración", "Restauración"));
        String motivoRest = "restauración no conectada: exige iPhone en modo recuperación, copia verificada, IPSW firmado para el modelo exacto y PC/Mac; no se restaura nada";
        root.addView(heroClon(c, "asset_arestios_hero", "Ecosistema iOS",
                "Restauración segura a través de IPSW y copia verificada",
                "Sin preparar · sin iPhone conectado"));
        root.addView(filaClonLista(c, "asset_arestios_copia",
                "Copia de seguridad",
                "iCloud o local · no seleccionada", true, null,
                proxEco(c, "copia de un iPhone no conectada: falta iPhone/iCloud conectado y autorizado; no se afirma ninguna copia")));
        root.addView(filaClonLista(c, "asset_arestios_firmware",
                "Firmware IPSW",
                "Archivo .ipsw para este iPhone · identificar y SHA-256 reales",
                false, null,
                new View.OnClickListener() {
                    public void onClick(View v) { abrirFirmwareIpswClon(a); }
                }));
        root.addView(filaClonLista(c, "asset_arestios_recuperacion",
                "Modo de recuperación",
                "DFU · Recovery · Cable USB · no comprobado · "
                        + dispositivosUsb(c).size()
                        + " USB visibles en este teléfono", false, null,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        abrirSeccion(a, "Conexión USB universal");
                    }
                }));
        root.addView(filaClonLista(c, "asset_arestios_verificar",
                "Verificar copia",
                "Integridad y compatibilidad · pendiente", true, null,
                proxEco(c, motivoRest)));
        root.addView(progresoClonIos(c, "asset_arestios_progreso",
                "Progreso de preparación",
                "Preparación · firma · restauración · sin preparar"));
        root.addView(tarjetaTexto(c, "⚠ La restauración puede borrar datos.",
                "Haz una copia antes. Aquí no se ejecuta ninguna restauración."));
        root.addView(botonGrandeClon(c, "PREPARAR RESTAURACIÓN",
                proxEco(c, motivoRest)));
        root.addView(boton(c, "CANCELAR", new View.OnClickListener() {
            public void onClick(View v) {
                a.mostrar(envolver(a, "Ecosistema iOS",
                        vistaEcosistemaIos(a)), "Ecosistema iOS");
            }
        }));
        // Módulo real conservado debajo íntegro.
        root.addView(tarjetaTextoProximamente(c, "Restauración",
                "En dispositivos con SEP, bajar de versión puede fallar o perder funciones (Face ID/Touch ID, señal) si el SEP/baseband no es compatible. No se promete ningún downgrade ni se restaura nada."
                        + "\nEstado: informativo / no comprobado. Ejecución jailbreak/restauración aún no conectada."));
        return a.envolverViejo(root, 9, "Detalle Restauración", "Motivo exacto sin restaurar nada", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Restauración  ›  Detalle");
    }

    /** 073 Firma de apps clonada: 5 filas + estado + Verificar ahora
     *  exactos sobre el analizador IPA real conservado debajo. Sin
     *  «iOS 17 · Xcode 15» fijos de la imagen: certificado, perfil,
     *  entitlements y caducidad se leen del IPA elegido; sin archivo
     *  no se afirma identidad ni vigencia. */
    private static View vistaFirmaAppsIosClon(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Firma de apps", "Firma de apps"));
        View.OnClickListener abrirIpa = new View.OnClickListener() {
            public void onClick(View v) {
                a.mostrar(envolver(a, "IPA", vistaIpa(a)), "IPA");
            }
        };
        root.addView(filaClonLista(c, "asset_afirmaapps_certificado",
                "Certificado",
                "Identidad de firma en la provisión del IPA elegido",
                false, null, abrirIpa));
        root.addView(filaClonLista(c, "asset_afirmaapps_perfil",
                "Perfil de aprovisionamiento",
                "embedded.mobileprovision si consta en el IPA",
                false, null, abrirIpa));
        root.addView(filaClonLista(c, "asset_afirmaapps_entitlements",
                "Entitlements",
                "Capacidades declaradas detectables en el IPA",
                false, null, abrirIpa));
        root.addView(filaClonLista(c, "asset_afirmaapps_caducidad",
                "Fecha de caducidad",
                "ExpirationDate si consta en la provisión; sin archivo no se afirma vigencia",
                false, null, abrirIpa));
        root.addView(filaClonLista(c, "asset_afirmaapps_verificar",
                "Verificar firma",
                "Integridad y origen: hash y estructura reales del IPA",
                false, null, abrirIpa));
        root.addView(filaClonLista(c, "asset_afirmaapps_estado",
                "Verificación local · sin jailbreak",
                "Analizador IPA en el dispositivo · "
                        + hallazgosDeOrigen("iPhone/iOS").size()
                        + " hallazgos iOS guardados", false, "● Listo",
                abrirIpa));
        root.addView(botonGrandeClon(c, "Verificar ahora", abrirIpa));
        root.addView(tenue(c, "Verifica certificado, perfil y entitlements del IPA elegido, sin subirlo."));
        // Módulo real conservado debajo íntegro.
        root.addView(tarjetaTexto(c, "Firma de apps",
                "Un IPA puede venir de App Store, TestFlight, empresa o firma personal con caducidad. Analiza el IPA para ver provisión y entitlements detectables. Firmar o re-firmar apps no está conectado: aquí solo se verifica."));
        root.addView(boton(c, "Analizar IPA (real)", abrirIpa));
        return a.envolverViejo(root, 9, "Detalle Firma de apps", "Alcance y analizar IPA real", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Firma de apps  ›  Detalle");
    }

    private static View vistaEcosistemaIos(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        // 063 Ecosistema iOS clonada: migas + rejilla 2x5 exacta sobre
        // los módulos reales conservados debajo. Sin iPhone conectado
        // no se afirma jailbreak, versión ni compatibilidad.
        root.addView(tituloClonMigas(c, "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS", "Ecosistema iOS"));
        root.addView(filaEco2(c,
                tileEco2(c, "asset_aecoios_jailbreak", "Jailbreak",
                        "Herramientas y métodos", true,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirJailbreakClon(a); }
                        }),
                tileEco2(c, "asset_aecoios_vulnerabilidades", "Vulnerabilidades",
                        "CVEs y exploits iOS", false,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirVulnerabilidadesIosClon(a); }
                        })));
        root.addView(filaEco2(c,
                tileEco2(c, "asset_aecoios_firmware", "Firmware IPSW",
                        "Descargas y versiones", true,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirFirmwareIpswClon(a); }
                        }),
                tileEco2(c, "asset_aecoios_herramientas", "Herramientas",
                        "Utilidades esenciales", true,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirHerramientasIosClon(a); }
                        })));
        root.addView(filaEco2(c,
                tileEco2(c, "asset_aecoios_repositorios", "Repositorios",
                        "Fuentes y paquetes", true,
                        new View.OnClickListener() {
                            public void onClick(View v) { abrirRepositoriosIosClon(a); }
                        }),
                tileEco2(c, "asset_aecoios_compatibilidad", "Compatibilidad",
                        "Modelos y versiones iOS", true,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                abrirCompatibilidadIosClon(a);
                            }
                        })));
        root.addView(filaEco2(c,
                tileEco2(c, "asset_aecoios_diagnostico", "Diagnóstico",
                        "Análisis del dispositivo", true,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                abrirDiagnosticoIosClon(a);
                            }
                        }),
                tileEco2(c, "asset_aecoios_instalacion", "Instalación",
                        "Guía paso a paso", true,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                abrirInstalacionIosClon(a);
                            }
                        })));
        root.addView(filaEco2(c,
                tileEco2(c, "asset_aecoios_restauracion", "Restauración",
                        "Recuperar y restaurar", true,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                abrirRestauracionIosClon(a);
                            }
                        }),
                tileEco2(c, "asset_aecoios_firma", "Firma de apps",
                        "Certificados y sideload", false,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                abrirFirmaAppsIosClon(a);
                            }
                        })));
        root.addView(cabecera(c, "🍎", "ECOSISTEMA", "IPHONE / iOS",
                "Herramientas, firmwares y exploits para iPhone y iPad. Solo iOS, informativo.",
                "Solo iOS", true));
        root.addView(tarjetaTexto(c, "Estado honesto",
                "Sin un iPhone/iPad conectado y sin consultar servicios de firma, aquí no se comprueba jailbreak, " +
                "versión de iOS, SEP ni si un IPSW sigue firmado. Todo lo siguiente es informativo y no se ejecuta nada."));
        final String[][] modulosIos = {
                {"🔓", "Jailbreak", "checkra1n, palera1n, Dopamine…", "HOT", "prox",
                        "La disponibilidad depende del chip, la versión exacta de iOS y el tipo de jailbreak (rootless/rootful). Estado aquí: no comprobable sin dispositivo. Antes de cualquier paso: copia completa, versión exacta y fuente oficial del proyecto. No se ejecuta ningún jailbreak."},
                {"🛡", "Vulnerabilidades", "Exploits, CVEs y parches", "SEGURIDAD", "",
                        "Sin producto y versión confirmados en un dispositivo real queda UNKNOWN en GLOBAL CVE. No se inventa ninguna CVE de iOS."},
                {"⬢", "Firmware IPSW", "Descarga oficial Apple", "FIRMWARE", "prox",
                        "Apple firma firmware durante ventanas limitadas; un IPSW no firmado normalmente no se puede restaurar. Estado aquí: no comprobable sin consultar el servicio de firmas para el modelo y compilación exactos. No se descarga ni se restaura nada."},
                {"🧰", "Herramientas", "Utilidades esenciales", "UTILIDADES", "prox",
                        "Sileo/Zebra son los gestores habituales en jailbreaks modernos; Cydia es histórico. Estado aquí: informativo; no se instalan tweaks desde esta app."},
                {"🗄", "Repositorios", "Fuentes y tweaks", "DESARROLLO", "prox",
                        "Sin catálogo de repositorios verificado en la app: no se afirma ninguna fuente ni tweak."},
                {"☑", "Compatibilidad", "iPhone / iPad / iOS", "SISTEMA", "prox",
                        "Compatibilidad no comprobable sin identificar el dispositivo, chip y versión exacta de iOS. checkm8/BootROM solo aplica a chips antiguos concretos; no se ejecuta ninguna explotación."},
                {"📈", "Diagnóstico", "Estado y análisis", "UTILIDADES", "prox",
                        "Sin iPhone conectado no hay diagnóstico del dispositivo: jailbreak, versión y SEP quedan no comprobables. Sí puedes analizar un IPA en iPhone/iOS."},
                {"⬇", "Instalación", "Guías paso a paso", "GUÍAS", "prox",
                        "Guía general: copia completa, versión exacta, fuente oficial y confirmación antes de pasos destructivos. La instalación guiada aún no está conectada."},
                {"↺", "Restauración", "Restore y downgrade", "SISTEMA", "prox",
                        "En dispositivos con SEP, bajar de versión puede fallar o perder funciones (Face ID/Touch ID, señal) si el SEP/baseband no es compatible. No se promete ningún downgrade ni se restaura nada."},
                {"🔑", "Firma de apps", "Certificados y perfiles", "SISTEMA", "",
                        "Un IPA puede venir de App Store, TestFlight, empresa o firma personal con caducidad. Analiza el IPA en la sección anterior para ver provisión y entitlements detectables."}
        };
        root.addView(estadisticas(c, new String[][]{
                {String.valueOf(modulosIos.length), "Módulos"},
                {"—", "iOS: no identificado"},
                {"🛡", "Sin ejecutar nada"}}));
        final EditText buscador = Ui.input(c, "🔍  Buscar herramientas, exploits, IPSW…", false);
        buscador.setSingleLine(true);
        root.addView(buscador);
        final LinearLayout zonaModulos = Ui.col(c);
        final LinearLayout detalle = Ui.col(c);
        final String[] filtroIos = new String[]{""};
        final Runnable pintarModulos = new Runnable() {
            public void run() {
                zonaModulos.removeAllViews();
                String q = normalizarBusqueda(buscador.getText().toString());
                List<String[]> visibles = new ArrayList<String[]>();
                List<View.OnClickListener> listeners = new ArrayList<View.OnClickListener>();
                for (final String[] m : modulosIos) {
                    String texto = normalizarBusqueda(m[1] + " " + m[2] + " " + m[3]);
                    if (q.length() > 0 && !texto.contains(q)) continue;
                    if (filtroIos[0].length() > 0 && !texto.contains(normalizarBusqueda(filtroIos[0]))) continue;
                    visibles.add(new String[]{m[0], m[1], m[2], m[3], m[4]});
                    listeners.add(new View.OnClickListener() {
                        public void onClick(View v) {
                            if ("Jailbreak".equals(m[1])) {
                                abrirJailbreakClon(a);
                                return;
                            }
                            if ("Firma de apps".equals(m[1])) {
                                abrirFirmaAppsIosClon(a);
                                return;
                            }
                            if ("Compatibilidad".equals(m[1])) {
                                abrirCompatibilidadIosClon(a);
                                return;
                            }
                            if ("Diagnóstico".equals(m[1])) {
                                abrirDiagnosticoIosClon(a);
                                return;
                            }
                            if ("Instalación".equals(m[1])) {
                                abrirInstalacionIosClon(a);
                                return;
                            }
                            if ("Restauración".equals(m[1])) {
                                abrirRestauracionIosClon(a);
                                return;
                            }
                            if ("Vulnerabilidades".equals(m[1])) {
                                abrirVulnerabilidadesIosClon(a);
                                return;
                            }
                            if ("Firmware IPSW".equals(m[1])) {
                                abrirFirmwareIpswClon(a);
                                return;
                            }
                            if ("Herramientas".equals(m[1])) {
                                abrirHerramientasIosClon(a);
                                return;
                            }
                            if ("Repositorios".equals(m[1])) {
                                abrirRepositoriosIosClon(a);
                                return;
                            }
                            detalle.removeAllViews();
                            detalle.addView(tarjetaTextoProximamente(c, m[1],
                                    m[5] + "\nEstado: informativo / no comprobado. Ejecución jailbreak/restauración aún no conectada."));
                        }
                    });
                }
                if (visibles.isEmpty()) {
                    zonaModulos.addView(tarjetaTexto(c, "Sin resultados",
                            "Ningún módulo coincide con la búsqueda o el filtro."));
                } else {
                    zonaModulos.addView(modulos(c, 3,
                            visibles.toArray(new String[0][]),
                            listeners.toArray(new View.OnClickListener[0])));
                }
            }
        };
        String[] filtrosIos = {"▦ Todos", "🔓 Jailbreak", "⬢ Firmware", "🧰 Herramientas"};
        final String[] clavesIos = {"", "jailbreak", "firmware", "herramientas"};
        View.OnClickListener[] listenersIos = new View.OnClickListener[filtrosIos.length];
        for (int i = 0; i < filtrosIos.length; i++) {
            final String clave = clavesIos[i];
            listenersIos[i] = new View.OnClickListener() {
                public void onClick(View v) {
                    filtroIos[0] = clave;
                    pintarModulos.run();
                }
            };
        }
        root.addView(chipsFiltro(c, filtrosIos, listenersIos));
        root.addView(Omega.seccion(c, "Módulos principales", "Ver todo ›",
                new View.OnClickListener() {
                    public void onClick(View v) { filtroIos[0] = ""; pintarModulos.run(); }
                }));
        root.addView(zonaModulos);
        root.addView(detalle);
        pintarModulos.run();
        buscador.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { }
            public void afterTextChanged(Editable s) { pintarModulos.run(); }
        });

        LinearLayout ia = Ui.col(c);
        ia.addView(Ui.tv(c, "🧠 IA · FreeLLMAPI", 16, Tema.texto, true));
        ia.addView(Ui.tv(c, "Asistente inteligente para jailbreak, errores y compatibilidad", 13, Tema.tenue, false));
        ia.addView(boton(c, "✦ Consultar ahora →", new View.OnClickListener() {
            public void onClick(View v) { a.irA("chat"); }
        }));
        root.addView(Ui.tarjeta(c, ia));

        int planes = 0;
        try {
            JSONArray arrPlanes = Prefs.getArr(Prefs.K_PLANES);
            planes = arrPlanes == null ? 0 : arrPlanes.length();
        } catch (Exception ignored) { }
        LinearLayout historial = Ui.col(c);
        historial.addView(filaSemaforo(c, Omega.CIAN, "Historial",
                "Tus consultas y descargas en la app (sin entradas inventadas)",
                hallazgosGuardados().length() + " hallazgos · " + planes + " planes ›",
                new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        root.addView(Ui.tarjeta(c, historial));
        root.addView(tarjetaCve(c, "Para iOS sin dispositivo identificado."));
        return a.envolverViejo(root, 6, "Módulos Ecosistema iOS", "Estado, buscar, módulos, IA, historial y CVE", "Más  ›  Auditoría  ›  iPhone/iOS  ›  Ecosistema iOS  ›  Módulos");
    }

    // ------------------------------------------------------------------
    // Red
    // ------------------------------------------------------------------

    private static final int[] PUERTOS_COMUNES = {
            21, 22, 23, 25, 53, 80, 110, 111, 135, 139, 143, 443, 445, 465, 587,
            993, 995, 1723, 3306, 3389, 5432, 5900, 6379, 8080, 8443, 27017
    };


    /** Escáner de puertos real desde el tile de la imagen 029: host y
     *  puertos editables, autorización expresa y resultado Puerto/Estado
     *  en el mismo diálogo cristal. Sin filas extra en la pantalla. */
    private static void dialogoEscanearPuertos(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        col.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
        final EditText host = Ui.input(c, "Host o IP autorizada", false);
        host.setText("127.0.0.1");
        host.setSingleLine(true);
        final EditText puertos = Ui.input(c, "Puertos separados por comas", false);
        puertos.setText("18080, 5555, 3001, 80, 443");
        puertos.setSingleLine(true);
        final CheckBox auth = checkAutorizacion(c,
                "Confirmo que el objetivo es mío o tengo autorización expresa para escanearlo.");
        final TextView salida = resultado(c, "Sin escaneo todavía.");
        col.addView(Ui.tv(c, "Host o IP autorizada", 12, Tema.tenue, true));
        col.addView(host);
        col.addView(Ui.tv(c, "Puertos TCP a comprobar", 12, Tema.tenue, true));
        col.addView(puertos);
        col.addView(auth);
        col.addView(boton(c, "▶ Escanear puertos", new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, auth)) return;
                final String h = host.getText().toString().trim();
                final int[] lista = parsearPuertos(puertos.getText().toString());
                if (h.isEmpty() || lista.length == 0) {
                    salida.setText("Escribe host y puertos válidos (1-65535).");
                    return;
                }
                salida.setText("Escaneando " + h + "…");
                final StringBuilder sb = new StringBuilder();
                UsbRed.escanearPuertos(h, lista, new UsbRed.ScanCb() {
                    public void resultado(int puerto, boolean abierto,
                                          String servicio, String banner) {
                        sb.append(puerto).append("/tcp ")
                                .append(abierto ? "Abierto" : "Cerrado/filtrado")
                                .append(" · ").append(servicio);
                        if (banner != null && !banner.isEmpty())
                            sb.append(" · ").append(banner);
                        sb.append("\n");
                        salida.setText(sb.toString().trim());
                    }
                    public void fin() {
                        sb.append("Escaneo terminado: ").append(h);
                        salida.setText(sb.toString().trim());
                    }
                });
            }
        }));
        col.addView(salida);
        Ui.dialogo(c).setTitle("Escanear puertos").setView(col)
                .setNegativeButton("Cerrar", null).show();
    }

    private static View vistaRed(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        // 029 Red clonada: rejilla 3x3 exacta sobre el escáner real de abajo.
        root.addView(cabeceraRejilla(a, "Red", new String[][]{
                {"asset_ared_escanear", "Escanear red", ""},
                {"asset_ared_dispositivos", "Dispositivos", ""},
                {"asset_ared_puertos", "Puertos", ""},
                {"asset_ared_wifi", "Wi-Fi", "prox"},
                {"asset_ared_dns", "DNS", ""},
                {"asset_ared_ping", "Ping", "prox"},
                {"asset_ared_traceroute", "Traceroute", "prox"},
                {"asset_ared_latencia", "Latencia", "prox"},
                {"asset_ared_hallazgos", "Hallazgos", ""}},
                new View.OnClickListener[]{
                v -> dialogoEscanearPuertos(a),
                v -> Ui.toast(c, "Interfaces, rutas, DNS y puerta de enlace reales abajo en Dispositivos; no se inventan dispositivos de la LAN"),
                v -> dialogoEscanearPuertos(a),
                v -> Ui.toast(c, "PRÓXIMAMENTE: SSID/banda/cifrado Wi-Fi no comprobables sin permiso de ubicación; lo observable está en Dispositivos"),
                v -> Ui.toast(c, "DNS real abajo: escribe el host y pulsa Resolver host (DNS)"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: ping ICMP no disponible sin privilegios de red cruda; la alcanzabilidad TCP se comprueba escaneando puertos"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: traceroute exige sockets crudos/TTL no disponibles sin privilegios"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: sin medición de latencia dedicada; no se inventa una cifra"),
                v -> abrirSeccion(a, "Hallazgos")}));
        root.addView(tenue(c, "Escáner ético: solo objetivos propios o autorizados. Los módulos reales siguen debajo."));
        List<JSONObject> hallazgosRed = hallazgosDeOrigen("Red");
        root.addView(estadisticas(c, new String[][]{
                {"0", "Objetivos escaneados"},
                {"—", "Dispositivos en LAN: no comprobable"},
                {String.valueOf(hallazgosRed.size()), "Hallazgos de red"},
                {String.valueOf(PUERTOS_COMUNES.length), "Puertos a analizar"}}));

        // Controles reales (mismos que antes, reorganizados como la referencia)
        final EditText host = Ui.input(c, "Host o IP autorizada (ej. 192.168.1.1)", false);
        host.setSingleLine(true);
        host.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        StringBuilder puertosDefecto = new StringBuilder();
        for (int i = 0; i < PUERTOS_COMUNES.length; i++) {
            if (i > 0) puertosDefecto.append(", ");
            puertosDefecto.append(PUERTOS_COMUNES[i]);
        }
        final EditText puertos = Ui.input(c, "Puertos separados por comas", false);
        puertos.setText(puertosDefecto.toString());
        final CheckBox auth = checkAutorizacion(c,
                "Confirmo que el objetivo es mío o tengo autorización expresa para escanearlo.");
        final TextView salida = resultado(c, "Sin escaneo todavía.");
        final LinearLayout tabla = Ui.col(c);
        final TextView objetivoEstado = Ui.tv(c, "no indicado todavía", 13, Tema.texto, true);
        final View.OnClickListener escanearListener = new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, auth)) return;
                final String h = host.getText().toString().trim();
                if (h.length() == 0) { Ui.toast(c, "Escribe un host o IP autorizada."); return; }
                final int[] listaPuertos = parsearPuertos(puertos.getText().toString());
                if (listaPuertos.length == 0) {
                    Ui.toast(c, "Puertos no válidos. Usa números 1-65535 separados por comas.");
                    return;
                }
                objetivoEstado.setText(h);
                escanearPuertos(a, h, listaPuertos, tabla, salida,
                        v instanceof Button ? (Button) v : null);
            }
        };

        // Identificación objetivo
        LinearLayout identificacion = Ui.col(c);
        LinearLayout cabId = Ui.row(c);
        cabId.addView(Omega.icono(c, "◎", Omega.CIAN, 44));
        LinearLayout textosId = Ui.col(c);
        textosId.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0);
        textosId.addView(Ui.tv(c, "Identificación objetivo", 17, Tema.texto, true));
        textosId.addView(Ui.tv(c, "Solo tu equipo, tu red o un objetivo con autorización expresa", 12, Tema.tenue, false));
        cabId.addView(textosId, new LinearLayout.LayoutParams(0, WRAP, 1f));
        cabId.addView(Omega.chipEstado(c, "Activo", true));
        identificacion.addView(cabId);
        LinearLayout filaObjetivo = Ui.row(c);
        filaObjetivo.addView(Ui.tv(c, "IP / Host objetivo", 13, Tema.tenue, false),
                new LinearLayout.LayoutParams(0, WRAP, 1f));
        filaObjetivo.addView(objetivoEstado);
        identificacion.addView(filaObjetivo);
        identificacion.addView(host);
        identificacion.addView(filaDato(c, "Dominio / Hostname", "se resuelve con «Resolver host (DNS)»"));
        identificacion.addView(filaDato(c, "MAC Address", "no comprobable desde esta app"));
        identificacion.addView(filaDato(c, "Sistema operativo", "no identificado sin banner/evidencia"));
        identificacion.addView(Ui.tv(c, "Puertos TCP a comprobar (separados por comas o rangos):",
                13, Tema.tenue, false));
        identificacion.addView(puertos);
        identificacion.addView(auth);
        LinearLayout filaBotonesId = Ui.row(c);
        filaBotonesId.addView(botonFila(c, "▶ Iniciar / re-escanear", escanearListener));
        identificacion.addView(filaBotonesId);
        identificacion.addView(boton(c, "Resolver host (DNS)", new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, auth)) return;
                final String h = host.getText().toString().trim();
                if (h.length() == 0) { Ui.toast(c, "Escribe un host o IP."); return; }
                objetivoEstado.setText(h);
                salida.setText("Resolviendo " + h + "…");
                enHilo(new Runnable() {
                    public void run() { ponerTexto(salida, resolverHost(h)); }
                });
            }
        }));
        root.addView(Ui.tarjeta(c, identificacion));

        // Dispositivos / red local real de este equipo
        final TextView local = resultado(c, "Leyendo interfaces y rutas…");
        LinearLayout dispositivos = Ui.col(c);
        dispositivos.addView(Omega.seccion(c, "Dispositivos", "Interfaces reales", null));
        dispositivos.addView(Ui.tv(c, "Red local de este dispositivo (interfaces, rutas, DNS y puerta de enlace reales). "
                + "No se inventan dispositivos de la LAN: descubrirlos exige escaneo autorizado del rango.",
                12, Tema.tenue, false));
        dispositivos.addView(local);
        dispositivos.addView(boton(c, "Actualizar red local", new View.OnClickListener() {
            public void onClick(View v) {
                local.setText("Leyendo interfaces y rutas…");
                enHilo(new Runnable() {
                    public void run() { ponerTexto(local, textoRedLocal(c)); }
                });
            }
        }));
        root.addView(Ui.tarjeta(c, dispositivos));
        enHilo(new Runnable() {
            public void run() { ponerTexto(local, textoRedLocal(c)); }
        });

        // Puertos: tabla real Puerto | Estado | Servicio | Versión/banner
        LinearLayout puertosCol = Ui.col(c);
        puertosCol.addView(Omega.seccion(c, "Puertos", "Resultado del escaneo", null));
        LinearLayout leyenda = Ui.row(c);
        leyenda.addView(Ui.tv(c, "● Abierto   ", 12, Tema.exito, true));
        leyenda.addView(Ui.tv(c, "● Cerrado/filtrado   ", 12, Tema.peligro, true));
        leyenda.addView(Ui.tv(c, "● Sin banner = versión no confirmada", 12, Tema.aviso, true));
        puertosCol.addView(leyenda);
        puertosCol.addView(tabla);
        llenarCabeceraTabla(c, tabla);
        puertosCol.addView(salida);
        puertosCol.addView(botonCopiar(c, salida, "Copiar resultado de red"));
        root.addView(Ui.tarjeta(c, puertosCol));

        // Wi-Fi / LAN con lo comprobable
        LinearLayout filaWifiLan = Ui.row(c);
        filaWifiLan.setGravity(Gravity.TOP);
        LinearLayout wifi = Ui.tarjeta(c,
                Ui.tv(c, "📶 Wi-Fi", 15, Tema.texto, true),
                filaDato(c, "SSID", "no comprobable sin permiso de ubicación"),
                filaDato(c, "Banda / Canal", "no comprobable aquí"),
                filaDato(c, "Cifrado / Señal", "no comprobable aquí"));
        LinearLayout lan = Ui.tarjeta(c,
                Ui.tv(c, "⬡ LAN", 15, Tema.texto, true),
                filaDato(c, "Puerta de enlace", "en «Dispositivos» arriba"),
                filaDato(c, "DNS", "en «Dispositivos» arriba"),
                filaDato(c, "Dispositivos", "no comprobable sin escaneo del rango"));
        LinearLayout.LayoutParams lpW = Ui.lp(0, WRAP);
        lpW.weight = 1f;
        lpW.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        wifi.setLayoutParams(lpW);
        LinearLayout.LayoutParams lpL = Ui.lp(0, WRAP);
        lpL.weight = 1f;
        lpL.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        lan.setLayoutParams(lpL);
        filaWifiLan.addView(wifi);
        filaWifiLan.addView(lan);
        root.addView(filaWifiLan);

        root.addView(tarjetaCve(c, "Para el objetivo escaneado: producto/versión solo si el banner los confirma."));
        LinearLayout hallazgos = Ui.col(c);
        hallazgos.addView(Omega.seccion(c, "Hallazgos de red guardados",
                hallazgosRed.size() + " guardados ›",
                new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        anadirHallazgosOrigen(a, hallazgos, "Red", 4);
        root.addView(Ui.tarjeta(c, hallazgos));
        root.addView(boton(c, "✦ Analizar con FreeLLMAPI", new View.OnClickListener() {
            public void onClick(View v) { a.irA("chat"); }
        }));
        root.addView(tenue(c, "IA · Informe inteligente: pega en el chat el resultado copiado; la IA no escanea por ti."));
        return a.envolverViejo(root, 1, "Escáner de red", "Objetivo, dispositivos, puertos, CVE y hallazgos", "Más  ›  Auditoría  ›  Red  ›  Escáner");
    }

    private static String textoRedLocal(Context c) {
        StringBuilder sb = new StringBuilder();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            boolean alguna = false;
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                Enumeration<InetAddress> direcciones = ni.getInetAddresses();
                List<String> ips = new ArrayList<String>();
                while (direcciones.hasMoreElements()) {
                    InetAddress ia = direcciones.nextElement();
                    ips.add(ia.getHostAddress() + (ia.isLoopbackAddress() ? " (loopback)" : ""));
                }
                if (!ips.isEmpty()) {
                    alguna = true;
                    sb.append(ni.getName()).append(" · ").append(valor(ni.getDisplayName()))
                            .append("\n  IP: ").append(unir(ips, ", ")).append('\n');
                }
            }
            if (!alguna) sb.append("Sin interfaces con IP visibles.\n");
        } catch (Exception e) {
            sb.append("Interfaces: no comprobable (").append(mensajeError(e)).append(")\n");
        }
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
                Network red = cm == null ? null : cm.getActiveNetwork();
                if (cm != null && red != null) {
                    NetworkCapabilities cap = cm.getNetworkCapabilities(red);
                    if (cap != null) {
                        List<String> transportes = new ArrayList<String>();
                        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) transportes.add("Wi-Fi");
                        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) transportes.add("móvil");
                        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) transportes.add("Ethernet");
                        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) transportes.add("VPN");
                        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_USB)) transportes.add("USB");
                        sb.append("Red activa: ").append(transportes.isEmpty() ? "tipo no consta" : unir(transportes, ", ")).append('\n');
                    }
                    LinkProperties lp = cm.getLinkProperties(red);
                    if (lp != null) {
                        sb.append("Interfaz activa: ").append(valor(lp.getInterfaceName())).append('\n');
                        List<String> direcciones = new ArrayList<String>();
                        for (LinkAddress la : lp.getLinkAddresses()) {
                            direcciones.add(la.getAddress().getHostAddress() + "/" + la.getPrefixLength());
                        }
                        sb.append("Direcciones: ").append(direcciones.isEmpty() ? "no constan" : unir(direcciones, ", ")).append('\n');
                        List<String> dns = new ArrayList<String>();
                        for (InetAddress d : lp.getDnsServers()) dns.add(d.getHostAddress());
                        sb.append("DNS: ").append(dns.isEmpty() ? "no consta" : unir(dns, ", ")).append('\n');
                        boolean puerta = false;
                        for (RouteInfo ruta : lp.getRoutes()) {
                            if (ruta.isDefaultRoute() && ruta.getGateway() != null) {
                                sb.append("Puerta de enlace: ").append(ruta.getGateway().getHostAddress()).append('\n');
                                puerta = true;
                            }
                        }
                        if (!puerta) sb.append("Puerta de enlace: no comprobable en las rutas visibles.\n");
                        if (lp.getHttpProxy() != null) {
                            sb.append("Proxy HTTP configurado: ").append(lp.getHttpProxy().getHost())
                                    .append(':').append(lp.getHttpProxy().getPort()).append('\n');
                        }
                    }
                } else {
                    sb.append("Red activa: ninguna consta.\n");
                }
            } catch (Exception e) {
                sb.append("Red activa/puerta de enlace: no comprobable (").append(mensajeError(e)).append(")\n");
            }
        } else {
            sb.append("Puerta de enlace: no comprobable en API < 23 con este método.\n");
        }
        sb.append("IP pública: no se consulta ningún servicio externo desde esta pantalla.\n");
        sb.append("SSID Wi-Fi: no se pide ubicación; no comprobable aquí sin ese permiso.\n");
        return sb.toString();
    }

    private static String resolverHost(String host) {
        StringBuilder sb = new StringBuilder();
        try {
            InetAddress[] direcciones = InetAddress.getAllByName(host);
            sb.append("Host: ").append(host).append('\n');
            sb.append("Direcciones resueltas: ").append(direcciones.length).append('\n');
            for (InetAddress ia : direcciones) {
                sb.append("  ").append(ia.getHostAddress())
                        .append(ia.isLoopbackAddress() ? " (loopback)" : "")
                        .append(ia.isSiteLocalAddress() ? " (privada/local)" : "")
                        .append('\n');
            }
            if (direcciones.length > 0) {
                sb.append("Nombre canónico (puede tardar o no constar): ")
                        .append(valor(direcciones[0].getCanonicalHostName())).append('\n');
            }
        } catch (Exception e) {
            sb.append("No se pudo resolver ").append(host).append(": ").append(mensajeError(e)).append('\n');
        }
        return sb.toString();
    }

    private static int[] parsearPuertos(String texto) {
        LinkedHashSet<Integer> conjunto = new LinkedHashSet<Integer>();
        String limpio = seguro(texto).replace(';', ',').replace(' ', ',');
        for (String parte : limpio.split(",")) {
            String p = parte.trim();
            if (p.length() == 0) continue;
            try {
                if (p.contains("-")) {
                    String[] extremos = p.split("-");
                    if (extremos.length != 2) continue;
                    int desde = Integer.parseInt(extremos[0].trim());
                    int hasta = Integer.parseInt(extremos[1].trim());
                    if (desde < 1 || hasta > 65535 || hasta < desde || hasta - desde > 1023) continue;
                    for (int puerto = desde; puerto <= hasta; puerto++) conjunto.add(puerto);
                } else {
                    int puerto = Integer.parseInt(p);
                    if (puerto >= 1 && puerto <= 65535) conjunto.add(puerto);
                }
            } catch (Exception ignored) { }
            if (conjunto.size() >= 1024) break;
        }
        int[] resultado = new int[conjunto.size()];
        int i = 0;
        for (Integer puerto : conjunto) resultado[i++] = puerto;
        return resultado;
    }

    private static void llenarCabeceraTabla(Context c, LinearLayout tabla) {
        tabla.removeAllViews();
        tabla.addView(filaTabla(c, "Puerto", "Estado", "Servicio", "Versión / banner", true));
    }

    private static LinearLayout filaTabla(Context c, String puerto, String estado,
                                          String servicio, String banner, boolean cabecera) {
        LinearLayout fila = Ui.row(c);
        fila.addView(celdaTabla(c, puerto, 1f, cabecera));
        fila.addView(celdaTabla(c, estado, 1.1f, cabecera));
        fila.addView(celdaTabla(c, servicio, 1.4f, cabecera));
        fila.addView(celdaTabla(c, banner, 2.6f, cabecera));
        return fila;
    }

    private static TextView celdaTabla(Context c, String texto, float peso, boolean negrita) {
        TextView t = Ui.tv(c, texto, 12, negrita ? Tema.texto : Tema.tenue, negrita);
        LinearLayout.LayoutParams lp = Ui.lp(0, WRAP);
        lp.weight = peso;
        lp.setMargins(Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3));
        t.setLayoutParams(lp);
        t.setTextIsSelectable(true);
        return t;
    }

    private static String servicioPorPuerto(int puerto) {
        switch (puerto) {
            case 21: return "FTP";
            case 22: return "SSH";
            case 23: return "Telnet";
            case 25: return "SMTP";
            case 53: return "DNS";
            case 80: return "HTTP";
            case 110: return "POP3";
            case 111: return "RPCbind";
            case 135: return "MS-RPC";
            case 139: return "NetBIOS";
            case 143: return "IMAP";
            case 443: return "HTTPS";
            case 445: return "SMB";
            case 465: return "SMTPS";
            case 587: return "SMTP envío";
            case 993: return "IMAPS";
            case 995: return "POP3S";
            case 1723: return "PPTP";
            case 3306: return "MySQL";
            case 3389: return "RDP";
            case 5432: return "PostgreSQL";
            case 5900: return "VNC";
            case 6379: return "Redis";
            case 8080: return "HTTP alternativo";
            case 8443: return "HTTPS alternativo";
            case 27017: return "MongoDB";
            default: return "desconocido";
        }
    }

    private static void escanearPuertos(final MainActivity a, final String host, int[] puertos,
                                        final LinearLayout tabla, final TextView salida,
                                        final Button boton) {
        final Context c = a.ctx();
        llenarCabeceraTabla(c, tabla);
        if (boton != null) boton.setEnabled(false);
        salida.setText("Escaneando " + host + " (" + puertos.length + " puertos TCP)…");
        final List<String[]> abiertos = Collections.synchronizedList(new ArrayList<String[]>());
        final int[] contados = new int[]{0};
        try {
            UsbRed.escanearPuertos(host, puertos, new UsbRed.ScanCb() {
                public void resultado(final int puerto, final boolean abierto,
                                      final String servicio, final String banner) {
                    contados[0]++;
                    final String serv = servicio != null && servicio.length() > 0
                            ? servicio : servicioPorPuerto(puerto);
                    final String ban = banner == null ? "" : truncar(banner.replace('\n', ' ').trim(), 300);
                    if (abierto) abiertos.add(new String[]{String.valueOf(puerto), serv, ban});
                    ui(new Runnable() {
                        public void run() {
                            tabla.addView(filaTabla(c, String.valueOf(puerto),
                                    abierto ? "ABIERTO" : "cerrado/filtrado",
                                    serv,
                                    ban.length() == 0 ? "sin banner" : ban,
                                    false));
                        }
                    });
                }

                public void fin() {
                    ui(new Runnable() {
                        public void run() {
                            if (boton != null) boton.setEnabled(true);
                            StringBuilder sb = new StringBuilder();
                            sb.append("Objetivo autorizado: ").append(host).append('\n');
                            sb.append("Puertos comprobados: ").append(contados[0]).append('\n');
                            sb.append("Abiertos: ").append(abiertos.size()).append("\n\n");
                            sb.append("Identificación del objetivo:\n");
                            if (abiertos.isEmpty()) {
                                sb.append("- Sin puertos abiertos en la lista: no se puede identificar producto ni versión.\n");
                                sb.append("- Confianza: baja. CVE: no comprobable.\n");
                            }
                            synchronized (abiertos) {
                                for (String[] abierto : abiertos) {
                                    int puerto = Integer.parseInt(abierto[0]);
                                    String servicio = abierto[1];
                                    String banner = abierto[2];
                                    sb.append("- ").append(puerto).append('/').append(servicio).append(": ");
                                    sb.append(identificacionBanner(puerto, servicio, banner)).append('\n');
                                    registrarPuertoAbierto(host, puerto, servicio, banner);
                                }
                            }
                            sb.append("\nLos hallazgos de puertos sensibles quedaron en Hallazgos, sin duplicar.\n");
                            salida.setText(sb.toString());
                        }
                    });
                }
            });
        } catch (Exception e) {
            if (boton != null) boton.setEnabled(true);
            salida.setText("No se pudo iniciar el escaneo: " + mensajeError(e));
        }
    }

    private static String identificacionBanner(int puerto, String servicio, String banner) {
        String b = seguro(banner);
        if (b.length() == 0) {
            return "servicio supuesto por puerto (" + servicioPorPuerto(puerto)
                    + "), sin banner; confianza baja; versión no confirmada; CVE GLOBAL en Hallazgos";
        }
        Matcher ssh = Pattern.compile("(?i)SSH-[0-9.]+-([^\\s]+)").matcher(b);
        if (ssh.find()) {
            return "SSH, producto/versión en banner: " + ssh.group(1)
                    + "; confianza alta; CVE: GLOBAL CVE en Hallazgos";
        }
        Matcher server = Pattern.compile("(?i)Server:\\s*([^\\r\\n;]+)").matcher(b);
        if (server.find()) {
            return "HTTP, Server: " + server.group(1).trim()
                    + "; confianza alta; CVE: GLOBAL CVE en Hallazgos";
        }
        String[] productos = {"OpenSSH", "Apache", "nginx", "Microsoft-IIS", "lighttpd",
                "vsFTPd", "ProFTPD", "MySQL", "MariaDB", "PostgreSQL", "Redis", "MongoDB", "Dropbear"};
        for (String producto : productos) {
            if (b.toLowerCase(Locale.ROOT).contains(producto.toLowerCase(Locale.ROOT))) {
                Matcher version = Pattern.compile(Pattern.quote(producto) + "[ /_-]?([0-9][0-9A-Za-z._-]*)",
                        Pattern.CASE_INSENSITIVE).matcher(b);
                String v = version.find() ? " " + version.group(1) : " (versión no clara)";
                return producto + v + " según banner; confianza media-alta; CVE: GLOBAL CVE en Hallazgos";
            }
        }
        return "banner presente pero producto no identificado con seguridad; confianza media; "
                + "banner: " + truncar(b, 160) + "; CVE no comprobable";
    }

    private static void registrarPuertoAbierto(String host, int puerto, String servicio, String banner) {
        String severidad;
        String correccion;
        if (puerto == 23) {
            severidad = "Alta";
            correccion = "Cierra Telnet y usa SSH; Telnet envía credenciales sin cifrar.";
        } else if (puerto == 21 || puerto == 5900 || puerto == 6379 || puerto == 27017) {
            severidad = "Alta";
            correccion = "Restringe ese servicio a la red interna/VPN, exige autenticación fuerte y cifra el transporte.";
        } else if (puerto == 445 || puerto == 3389 || puerto == 3306 || puerto == 5432
                || puerto == 135 || puerto == 139 || puerto == 111 || puerto == 1723) {
            severidad = "Media";
            correccion = "No expongas ese servicio fuera de tu red de confianza; usa VPN y cortafuegos.";
        } else if (puerto == 80 || puerto == 8080) {
            severidad = "Baja";
            correccion = "Si hay datos o acceso, sirve por HTTPS y redirige HTTP a HTTPS.";
        } else {
            return; // Puertos habituales sin riesgo claro: quedan en la tabla, no como hallazgo.
        }
        registrarHallazgo(severidad,
                "Puerto abierto " + puerto + " (" + servicio + ") en " + host,
                "TCP " + puerto + " abierto en " + host
                        + (banner == null || banner.length() == 0 ? ", sin banner" : ", banner: " + truncar(banner, 300)),
                correccion,
                "Red");
    }

    // ------------------------------------------------------------------
    // Web / API
    // ------------------------------------------------------------------

    private static View vistaWeb(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        // 030 Web/API clonada: rejilla 3x3 exacta con subtítulos de la
        // imagen sobre la petición real de abajo.
        root.addView(cabeceraRejilla(a, "Web/API", new String[][]{
                {"asset_aweb_escanear", "Escanear URL", "", "Objetivo · Cobertura"},
                {"asset_aweb_endpoints", "Endpoints", "prox", "Rutas · Métodos"},
                {"asset_aweb_cabeceras", "Cabeceras", "", "HTTP · Seguridad"},
                {"asset_aweb_tls", "TLS/SSL", "", "Certificado · Cifrado"},
                {"asset_aweb_cors", "CORS", "", "Orígenes · Políticas"},
                {"asset_aweb_autenticacion", "Autenticación", "prox", "Tokens · Sesiones"},
                {"asset_aweb_vulnerabilidades", "Vulnerabilidades", "", "Fallos · Riesgos"},
                {"asset_aweb_respuestas", "Respuestas", "", "Códigos · Cuerpo"},
                {"asset_aweb_hallazgos", "Hallazgos", "", "Informe · CVSS"}},
                new View.OnClickListener[]{
                v -> Ui.toast(c, "Petición real abajo: escribe tu URL autorizada, confirma autorización e Iniciar auditoría"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: sin inventario ni descubrimiento de endpoints; solo se prueba la URL que escribas"),
                v -> Ui.toast(c, "Cabeceras de seguridad reales en el informe de abajo tras la petición"),
                v -> Ui.toast(c, "TLS real en el informe si la URL es HTTPS: certificado, emisor y caducidad"),
                v -> Ui.toast(c, "CORS real en el informe: Access-Control-Allow-Origin/Credentials de la respuesta"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: falta módulo de autenticación/IDOR con cuentas de prueba autorizadas; no se prueba acceso ajeno"),
                v -> abrirSeccion(a, "Hallazgos"),
                v -> Ui.toast(c, "Respuesta real en el informe de abajo: código, cabeceras y evidencia"),
                v -> abrirSeccion(a, "Hallazgos")}));
        root.addView(tenue(c, "Petición real solo a tu URL autorizada. El panel completo sigue debajo."));

        final EditText url = Ui.input(c, "🔗  URL autorizada (https://ejemplo.tuyo/ruta)", false);
        url.setSingleLine(true);
        url.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        final EditText metodo = Ui.input(c, "Método (GET)", false);
        metodo.setText("GET");
        metodo.setSingleLine(true);
        final CheckBox seguir = Ui.check(c, "Seguir redirecciones", true);
        final EditText cabeceras = Ui.input(c, "Cabeceras opcionales, una por línea: Nombre: valor", false);
        cabeceras.setSingleLine(false);
        cabeceras.setMinLines(2);
        final EditText cuerpo = Ui.input(c, "Cuerpo opcional para POST/PUT/PATCH", false);
        cuerpo.setSingleLine(false);
        cuerpo.setMinLines(2);
        final CheckBox auth = checkAutorizacion(c,
                "Confirmo que la URL es mía o tengo autorización expresa para probarla.");
        final TextView salida = resultado(c, "Sin petición todavía.");
        final View.OnClickListener enviarListener = new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, auth)) return;
                final String u = url.getText().toString().trim();
                if (u.length() == 0) { Ui.toast(c, "Escribe una URL autorizada."); return; }
                final String m = metodo.getText().toString().trim().toUpperCase(Locale.ROOT);
                final String h = cabeceras.getText().toString();
                final String b = cuerpo.getText().toString();
                final boolean seg = seguir.isChecked();
                final Button boton = v instanceof Button ? (Button) v : null;
                if (boton != null) boton.setEnabled(false);
                salida.setText("Enviando petición…");
                enHilo(new Runnable() {
                    public void run() {
                        String informe = peticionWeb(u, m.length() == 0 ? "GET" : m, h, b, seg);
                        ui(new Runnable() {
                            public void run() {
                                salida.setText(informe);
                                if (boton != null) boton.setEnabled(true);
                            }
                        });
                    }
                });
            }
        };

        // Sitio objetivo
        LinearLayout sitio = Ui.col(c);
        LinearLayout cabSitio = Ui.row(c);
        cabSitio.addView(Ui.tv(c, "🌐 SITIO OBJETIVO", 13, Omega.CIAN, true),
                new LinearLayout.LayoutParams(0, WRAP, 1f));
        cabSitio.addView(Omega.chipEstado(c, "🔒 HTTPS recomendado", true));
        sitio.addView(cabSitio);
        sitio.addView(url);
        sitio.addView(chipsFiltro(c, new String[]{"✓ Escaneo completo", "Solo API", "⚙ Opciones"},
                new View.OnClickListener[]{
                        new View.OnClickListener() { public void onClick(View v) {
                            metodo.setText("GET");
                            Ui.toast(c, "Escaneo completo: petición real con cabeceras, cookies y TLS.");
                        } },
                        new View.OnClickListener() { public void onClick(View v) {
                            metodo.setText("GET");
                            cabeceras.setText("Accept: application/json");
                            Ui.toast(c, "Solo API: Accept: application/json. Ajusta método y cuerpo si hace falta.");
                        } },
                        new View.OnClickListener() { public void onClick(View v) {
                            Ui.toast(c, "Opciones abajo: método, redirecciones, cabeceras y cuerpo.");
                        } }}));
        LinearLayout filaMetodo = Ui.row(c);
        LinearLayout.LayoutParams lpMetodo = Ui.lp(0, WRAP);
        lpMetodo.weight = 1f;
        metodo.setLayoutParams(lpMetodo);
        filaMetodo.addView(metodo);
        LinearLayout.LayoutParams lpSeguir = Ui.lp(0, WRAP);
        lpSeguir.weight = 1.4f;
        seguir.setLayoutParams(lpSeguir);
        filaMetodo.addView(seguir);
        sitio.addView(filaMetodo);
        sitio.addView(cabeceras);
        sitio.addView(cuerpo);
        sitio.addView(tenue(c, "No pegues tokens de producción si no hace falta: las cabeceras que escribas se envían solo a la URL indicada y no se guardan en Hallazgos."));
        sitio.addView(auth);
        sitio.addView(boton(c, "◎  Iniciar auditoría  →", enviarListener));
        sitio.addView(tenue(c, "Petición real · análisis de evidencia en el informe de abajo"));
        root.addView(Ui.tarjeta(c, sitio));

        // Resumen sin puntuación inventada + semáforo real de hallazgos Web/API
        List<JSONObject> hallazgosWeb = hallazgosDeOrigen("Web/API");
        int[] n = new int[4];
        for (JSONObject o : hallazgosWeb) {
            String sev = normalizarSeveridad(o.optString("severidad"));
            if ("Crítica".equals(sev)) n[0]++;
            else if ("Alta".equals(sev)) n[1]++;
            else if ("Media".equals(sev)) n[2]++;
            else n[3]++;
        }
        LinearLayout resumen = Ui.col(c);
        LinearLayout filaResumen = Ui.row(c);
        filaResumen.setGravity(Gravity.TOP);
        Omega.Medidor medidor = new Omega.Medidor(c, 0, "RIESGO", "Sin analizar");
        medidor.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 110), Ui.dp(c, 110)));
        filaResumen.addView(medidor);
        LinearLayout textosResumen = Ui.col(c);
        textosResumen.setPadding(Ui.dp(c, 12), 0, 0, 0);
        textosResumen.addView(Ui.tv(c, "Puntuación de riesgo: sin analizar", 15, Tema.texto, true));
        textosResumen.addView(filaDato(c, "Hallazgos Web/API guardados", String.valueOf(hallazgosWeb.size())));
        textosResumen.addView(filaDato(c, "Endpoints API", "no comprobable sin inventario"));
        textosResumen.addView(filaDato(c, "Tecnologías", "solo si Server/X-Powered-By constan"));
        textosResumen.addView(filaDato(c, "Críticos / Altos", (n[0] + n[1]) + " guardados"));
        filaResumen.addView(textosResumen, new LinearLayout.LayoutParams(0, WRAP, 1f));
        resumen.addView(filaResumen);
        LinearLayout semaforo = Ui.row(c);
        semaforo.addView(Ui.tv(c, "● " + n[0] + " Crítica   ", 12, colorSeveridad("Crítica"), true));
        semaforo.addView(Ui.tv(c, "● " + n[1] + " Alta   ", 12, colorSeveridad("Alta"), true));
        semaforo.addView(Ui.tv(c, "● " + n[2] + " Media   ", 12, colorSeveridad("Media"), true));
        semaforo.addView(Ui.tv(c, "● " + n[3] + " Baja", 12, colorSeveridad("Baja"), true));
        resumen.addView(semaforo);
        root.addView(Ui.tarjeta(c, resumen));

        // Módulos numerados de la referencia
        LinearLayout modulosCol = Ui.col(c);
        modulosCol.addView(filaSemaforo(c, Omega.CIAN, "1. Identificación del sitio",
                "Tecnologías y huella solo si las cabeceras las declaran; certificado TLS si es HTTPS",
                "en el informe", null));
        modulosCol.addView(filaSemaforo(c, Tema.aviso, "2. Autenticación, sesiones y acceso",
                "Login · JWT · control de acceso", "Revisar", null));
        TextView prox2 = Omega.proximamente(c);
        prox2.setGravity(Gravity.START);
        modulosCol.addView(prox2);
        modulosCol.addView(Ui.tv(c, "Falta módulo de pruebas de autenticación/IDOR con cuentas de prueba autorizadas; no se prueba acceso ajeno.",
                12, Tema.tenue, false));
        modulosCol.addView(filaSemaforo(c, Tema.peligro, "3. Inyección, XSS y SSRF",
                "Payloads · DOM · servidor", "no ejecutado", null));
        TextView prox3 = Omega.proximamente(c);
        prox3.setGravity(Gravity.START);
        modulosCol.addView(prox3);
        modulosCol.addView(Ui.tv(c, "No se envían payloads de inyección/XSS/SSRF desde esta pantalla.",
                12, Tema.tenue, false));
        modulosCol.addView(filaSemaforo(c, Tema.aviso, "4. Subida de archivos",
                "Tipo · extensión · almacenamiento", "Riesgo", null));
        TextView prox4 = Omega.proximamente(c);
        prox4.setGravity(Gravity.START);
        modulosCol.addView(prox4);
        modulosCol.addView(Ui.tv(c, "Falta prueba de subida con archivo de prueba autorizado; no se sube nada.",
                12, Tema.tenue, false));
        root.addView(Ui.tarjeta(c, modulosCol));

        LinearLayout filaCabTls = Ui.row(c);
        filaCabTls.setGravity(Gravity.TOP);
        LinearLayout cabSeg = Ui.tarjeta(c,
                Ui.tv(c, "5. Cabeceras de seguridad", 15, Tema.texto, true),
                Ui.tv(c, "CSP, X-Frame-Options, HSTS, X-Content-Type-Options, Referrer/Permissions-Policy y anti-framing: presentes o AUSENTES en el informe real.",
                        12, Tema.tenue, false));
        LinearLayout tls = Ui.tarjeta(c,
                Ui.tv(c, "🔒 TLS", 15, Tema.texto, true),
                Ui.tv(c, "Cifrado, titular, emisor, validez y días hasta caducar si la URL es HTTPS. Sin petición: no comprobable.",
                        12, Tema.tenue, false));
        LinearLayout.LayoutParams lpC = Ui.lp(0, WRAP);
        lpC.weight = 1f;
        lpC.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        cabSeg.setLayoutParams(lpC);
        LinearLayout.LayoutParams lpT = Ui.lp(0, WRAP);
        lpT.weight = 1f;
        lpT.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        tls.setLayoutParams(lpT);
        filaCabTls.addView(cabSeg);
        filaCabTls.addView(tls);
        root.addView(filaCabTls);

        LinearLayout apiCol = Ui.col(c);
        apiCol.addView(filaSemaforo(c, Tema.aviso, "6. Vulnerabilidades API",
                "OWASP API Top 10: CORS y cookies sí se comprueban en la petición real; rate limiting e IDOR no",
                "parcial", null));
        TextView prox6 = Omega.proximamente(c);
        prox6.setGravity(Gravity.START);
        apiCol.addView(prox6);
        anadirHallazgosOrigen(a, apiCol, "Web/API", 3);
        root.addView(Ui.tarjeta(c, apiCol));
        root.addView(tarjetaCve(c, "7. CVE detectados: para la tecnología que declare el sitio."));

        root.addView(Omega.seccion(c, "EVIDENCIA", "Informe real", null));
        root.addView(Ui.tarjeta(c, salida));
        root.addView(botonCopiar(c, salida, "Copiar informe web"));
        LinearLayout correccion = Ui.col(c);
        correccion.addView(Ui.tv(c, "🔧 CORRECCIÓN RECOMENDADA", 15, Tema.texto, true));
        correccion.addView(Ui.tv(c, "Cada hallazgo guardado lleva su corrección (cabeceras, cookies, CORS, TLS). "
                + "Aplicarla en tu servidor es manual: esta app no modifica tu sitio.", 13, Tema.tenue, false));
        correccion.addView(botonProximamente(c, "Aplicar corrección",
                accionProximamente(c, "Aplicar corrección",
                        "Falta acceso autorizado a tu servidor/repositorio para aplicar cambios; no se modifica nada desde aquí.")));
        correccion.addView(boton(c, "Ver hallazgos y correcciones", new View.OnClickListener() {
            public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
        }));
        root.addView(Ui.tarjeta(c, correccion));
        return a.envolverViejo(root, 1, "Panel Web/API", "URL, cabeceras, TLS, CVE, evidencia y corrección", "Más  ›  Auditoría  ›  Web/API  ›  Panel");
    }

    private static String peticionWeb(String urlTexto, String metodo, String cabecerasTexto,
                                      String cuerpo, boolean seguirRedirecciones) {
        String origen = "Web/API";
        HttpURLConnection conn = null;
        String urlFinal = urlTexto;
        if (!urlFinal.startsWith("http://") && !urlFinal.startsWith("https://")) {
            urlFinal = "https://" + urlFinal;
        }
        StringBuilder sb = new StringBuilder();
        try {
            URL url = new URL(urlFinal);
            if (!"http".equals(url.getProtocol()) && !"https".equals(url.getProtocol())) {
                return "Solo se admiten URL http/https.";
            }
            conn = Red.abrir(urlFinal, 10000, 15000, "FreeLLMAPI-Auditoria");
            conn.setInstanceFollowRedirects(seguirRedirecciones);
            conn.setRequestMethod(metodo);
            conn.setRequestProperty("Accept", "*/*");
            if (cabecerasTexto != null) {
                for (String linea : cabecerasTexto.split("\n")) {
                    int p = linea.indexOf(':');
                    if (p > 0) {
                        String nombre = linea.substring(0, p).trim();
                        String valorCab = linea.substring(p + 1).trim();
                        if (nombre.length() > 0) conn.setRequestProperty(nombre, valorCab);
                    }
                }
            }
            if (cuerpo != null && cuerpo.length() > 0
                    && ("POST".equals(metodo) || "PUT".equals(metodo) || "PATCH".equals(metodo))) {
                byte[] datos = cuerpo.getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Length", String.valueOf(datos.length));
                OutputStream out = conn.getOutputStream();
                out.write(datos);
                out.close();
            }
            long inicio = System.currentTimeMillis();
            int codigo = conn.getResponseCode();
            long ms = System.currentTimeMillis() - inicio;
            sb.append("URL: ").append(urlFinal).append('\n');
            if (!urlFinal.equals(urlTexto)) sb.append("(se añadió https:// porque faltaba el esquema)\n");
            sb.append("Método: ").append(metodo).append(" · Código: ").append(codigo)
                    .append(' ').append(valor(conn.getResponseMessage()))
                    .append(" · ").append(ms).append(" ms\n");
            sb.append("URL final: ").append(conn.getURL().toString()).append('\n');

            Map<String, List<String>> cabeceras = conn.getHeaderFields();
            Map<String, List<String>> minusculas = new HashMap<String, List<String>>();
            if (cabeceras != null) {
                for (Map.Entry<String, List<String>> e : cabeceras.entrySet()) {
                    if (e.getKey() != null) minusculas.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue());
                }
            }
            sb.append("\nCabeceras recibidas:\n");
            if (cabeceras != null) {
                for (Map.Entry<String, List<String>> e : cabeceras.entrySet()) {
                    if (e.getKey() == null) continue;
                    sb.append("  ").append(e.getKey()).append(": ")
                            .append(unir(e.getValue(), ", ")).append('\n');
                }
            }

            boolean https = "https".equals(conn.getURL().getProtocol());
            if (!https) {
                registrarHallazgo("Alta", "Web sin HTTPS: " + conn.getURL().getHost(),
                        urlFinal + " respondió por HTTP, código " + codigo,
                        "Sirve el sitio por HTTPS con certificado válido y redirige HTTP a HTTPS.",
                        origen);
            }
            sb.append("\nCabeceras de seguridad:\n");
            String[][] seguridad = {
                    {"strict-transport-security", "HSTS", "Media", "Añade Strict-Transport-Security en HTTPS."},
                    {"content-security-policy", "Content-Security-Policy", "Media", "Define una CSP restrictiva y pruébala en modo report-only antes de imponerla."},
                    {"x-content-type-options", "X-Content-Type-Options", "Baja", "Añade X-Content-Type-Options: nosniff."},
                    {"referrer-policy", "Referrer-Policy", "Baja", "Añade una Referrer-Policy restrictiva, por ejemplo strict-origin-when-cross-origin."},
                    {"permissions-policy", "Permissions-Policy", "Baja", "Limita cámara, micrófono, geolocalización y demás funciones con Permissions-Policy."},
                    {"cross-origin-opener-policy", "Cross-Origin-Opener-Policy", "Baja", "Valora Cross-Origin-Opener-Policy: same-origin si tu sitio lo admite."}
            };
            for (String[] item : seguridad) {
                boolean presente = minusculas.containsKey(item[0]);
                if ("strict-transport-security".equals(item[0]) && !https) {
                    sb.append("  [no aplica en HTTP] ").append(item[1]).append('\n');
                    continue;
                }
                sb.append(presente ? "  [presente] " : "  [AUSENTE] ").append(item[1]);
                if (presente) sb.append(": ").append(unir(minusculas.get(item[0]), ", "));
                sb.append('\n');
                if (!presente) {
                    registrarHallazgo(item[2], "Falta " + item[1] + " en " + conn.getURL().getHost(),
                            urlFinal + " · código " + codigo + " · cabecera " + item[0] + " ausente",
                            item[3], origen);
                }
            }
            boolean frame = minusculas.containsKey("x-frame-options")
                    || (minusculas.containsKey("content-security-policy")
                    && unir(minusculas.get("content-security-policy"), " ").contains("frame-ancestors"));
            sb.append(frame ? "  [presente] Protección anti-framing (X-Frame-Options o frame-ancestors)\n"
                    : "  [AUSENTE] Protección anti-framing (X-Frame-Options o frame-ancestors)\n");
            if (!frame) {
                registrarHallazgo("Baja", "Sin protección anti-framing en " + conn.getURL().getHost(),
                        urlFinal + " sin X-Frame-Options ni frame-ancestors",
                        "Añade X-Frame-Options o frame-ancestors en la CSP para evitar clickjacking.",
                        origen);
            }
            if (minusculas.containsKey("server") || minusculas.containsKey("x-powered-by")) {
                String evidencia = "";
                if (minusculas.containsKey("server")) evidencia += "Server: " + unir(minusculas.get("server"), ", ");
                if (minusculas.containsKey("x-powered-by")) evidencia += " X-Powered-By: " + unir(minusculas.get("x-powered-by"), ", ");
                sb.append("Divulgación de tecnología: ").append(evidencia.trim()).append('\n');
                registrarHallazgo("Baja", "Divulgación de tecnología en " + conn.getURL().getHost(),
                        urlFinal + " · " + evidencia.trim(),
                        "Oculta o generaliza Server/X-Powered-By y mantén el software actualizado.",
                        origen);
                sb.append("Identificación: ").append(evidencia.trim())
                        .append("; confianza alta por cabecera; CVE: GLOBAL CVE (OSV/NVD/KEV/EPSS) en Hallazgos.\n");
            }
            if (minusculas.containsKey("access-control-allow-origin")) {
                String acao = unir(minusculas.get("access-control-allow-origin"), ", ");
                boolean credenciales = minusculas.containsKey("access-control-allow-credentials")
                        && unir(minusculas.get("access-control-allow-credentials"), " ")
                        .toLowerCase(Locale.ROOT).contains("true");
                sb.append("CORS Access-Control-Allow-Origin: ").append(acao)
                        .append(credenciales ? " con credenciales" : "").append('\n');
                if ("*".equals(acao.trim()) && credenciales) {
                    registrarHallazgo("Alta", "CORS amplio con credenciales en " + conn.getURL().getHost(),
                            urlFinal + " · ACAO=* y Allow-Credentials=true",
                            "Refleja solo orígenes de confianza cuando permitas credenciales.",
                            origen);
                } else if ("*".equals(acao.trim())) {
                    registrarHallazgo("Baja", "CORS abierto (*) en " + conn.getURL().getHost(),
                            urlFinal + " · Access-Control-Allow-Origin: *",
                            "Si la API no es pública, limita los orígenes permitidos.",
                            origen);
                }
            }
            List<String> cookies = minusculas.get("set-cookie");
            if (cookies != null && !cookies.isEmpty()) {
                sb.append("\nCookies (Set-Cookie):\n");
                for (String cookie : cookies) {
                    String nombreCookie = cookie.split("=", 2)[0].trim();
                    String bajo = cookie.toLowerCase(Locale.ROOT);
                    boolean secure = bajo.contains("; secure");
                    boolean httpOnly = bajo.contains("httponly");
                    boolean sameSite = bajo.contains("samesite");
                    sb.append("  ").append(nombreCookie)
                            .append(" · Secure: ").append(secure ? "sí" : "no")
                            .append(" · HttpOnly: ").append(httpOnly ? "sí" : "no")
                            .append(" · SameSite: ").append(sameSite ? "sí" : "no").append('\n');
                    if (https && !secure) {
                        registrarHallazgo("Media", "Cookie sin Secure en " + conn.getURL().getHost(),
                                "Cookie " + nombreCookie + " en " + urlFinal,
                                "Marca las cookies de sesión con Secure, HttpOnly y SameSite.",
                                origen);
                    }
                    if (!httpOnly) {
                        registrarHallazgo("Baja", "Cookie sin HttpOnly en " + conn.getURL().getHost(),
                                "Cookie " + nombreCookie + " en " + urlFinal,
                                "Marca HttpOnly las cookies que no necesite leer JavaScript.",
                                origen);
                    }
                }
            }
            if (conn instanceof HttpsURLConnection) {
                HttpsURLConnection httpsConn = (HttpsURLConnection) conn;
                sb.append("\nTLS:\n");
                try {
                    sb.append("  Cifrado: ").append(valor(httpsConn.getCipherSuite())).append('\n');
                    Certificate[] certificados = httpsConn.getServerCertificates();
                    if (certificados.length > 0 && certificados[0] instanceof X509Certificate) {
                        X509Certificate x = (X509Certificate) certificados[0];
                        sb.append("  Titular: ").append(x.getSubjectDN().getName()).append('\n');
                        sb.append("  Emisor: ").append(x.getIssuerDN().getName()).append('\n');
                        sb.append("  Válido: ").append(x.getNotBefore()).append(" → ").append(x.getNotAfter()).append('\n');
                        long dias = (x.getNotAfter().getTime() - System.currentTimeMillis()) / 86400000L;
                        sb.append("  Días hasta caducar: ").append(dias).append('\n');
                        if (dias < 0) {
                            registrarHallazgo("Crítica", "Certificado TLS caducado en " + conn.getURL().getHost(),
                                    urlFinal + " · caducó el " + x.getNotAfter(),
                                    "Renueva el certificado y automatiza la renovación.",
                                    origen);
                        } else if (dias < 30) {
                            registrarHallazgo("Media", "Certificado TLS a punto de caducar en " + conn.getURL().getHost(),
                                    urlFinal + " · caduca el " + x.getNotAfter() + " (" + dias + " días)",
                                    "Renueva el certificado y automatiza la renovación.",
                                    origen);
                        }
                    }
                } catch (Exception e) {
                    sb.append("  Certificado: no comprobable (").append(mensajeError(e)).append(")\n");
                }
            }

            String cuerpoRespuesta = leerCuerpoRespuesta(conn, codigo);
            sb.append("\nTipo de contenido: ").append(valor(conn.getContentType())).append('\n');
            sb.append("Longitud declarada: ").append(conn.getContentLength()).append('\n');
            if (cuerpoRespuesta.length() > 0) {
                sb.append("\nCuerpo (muestra):\n").append(truncar(cuerpoRespuesta, 4000)).append('\n');
            }
            return sb.toString();
        } catch (Exception e) {
            return "URL: " + urlFinal + "\nLa petición falló: " + mensajeError(e)
                    + "\nComprueba la URL, la red y que el objetivo es tuyo o autorizado.";
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String leerCuerpoRespuesta(HttpURLConnection conn, int codigo) {
        InputStream in = null;
        try {
            in = codigo >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (in == null) return "";
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0 && out.size() < 65536) {
                out.write(buf, 0, Math.min(n, 65536 - out.size()));
            }
            String texto = new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
            if (texto.startsWith("{")) {
                try { return new JSONObject(texto).toString(2); } catch (Exception ignored) { }
            }
            if (texto.startsWith("[")) {
                try { return new JSONArray(texto).toString(2); } catch (Exception ignored) { }
            }
            return texto;
        } catch (Exception e) {
            return "(cuerpo no legible: " + mensajeError(e) + ")";
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) { }
        }
    }

    // ------------------------------------------------------------------
    // Linux / Windows EXE / Código / Nube-IoT
    // ------------------------------------------------------------------

    private static View vistaArchivo(final MainActivity a, final String modo,
                                     final String titulo, String descripcion) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        boolean linux = "linux".equals(modo);
        boolean windows = "windows".equals(modo);
        boolean codigo = "codigo".equals(modo);
        boolean nube = "nube".equals(modo);
        String icono = linux ? "🐧" : windows ? "🪟" : codigo ? "</>" : "☁";
        String titulo1 = linux ? "Auditoría" : windows ? "Auditoría" : codigo ? "CÓDIGO" : "NUBE IOT";
        String titulo2 = linux ? "Linux" : windows ? "WINDOWS EXE" : codigo ? "REPOSITORIO" : "Auditoría FreeLLMAPI";
        String subtitulo = linux ? "Identificación, hardening y vulnerabilidades del archivo elegido"
                : windows ? "Análisis estático y evidencia forense · sin ejecutar"
                : codigo ? "Auditoría de seguridad del archivo elegido"
                : "Infraestructura Nube + IoT · configuración/firmware elegido";
        if (linux) {
            // 031 Linux clonada: rejilla 3x3 exacta sobre el analizador
            // de archivo real de abajo (sin sistema Linux conectado).
            root.addView(cabeceraRejilla(a, "Linux", new String[][]{
                    {"asset_alinux_sistema", "Sistema", "prox"},
                    {"asset_alinux_kernel", "Kernel", "prox"},
                    {"asset_alinux_paquetes", "Paquetes", "prox"},
                    {"asset_alinux_servicios", "Servicios", "prox"},
                    {"asset_alinux_permisos", "Permisos", ""},
                    {"asset_alinux_puertos", "Puertos", ""},
                    {"asset_alinux_registros", "Registros", ""},
                    {"asset_alinux_vulnerabilidades", "Vulnerabilidades", ""},
                    {"asset_alinux_herramientas", "Herramientas", ""}},
                    new View.OnClickListener[]{
                    v -> Ui.toast(c, "PRÓXIMAMENTE: sin un sistema Linux conectado no se identifica distro/host; abajo se analiza el archivo elegido (ELF, hash, bibliotecas)"),
                    v -> Ui.toast(c, "PRÓXIMAMENTE: kernel no comprobable sin sistema Linux conectado"),
                    v -> Ui.toast(c, "PRÓXIMAMENTE: falta conexión autorizada a un sistema Linux para consultar su gestor de paquetes"),
                    v -> Ui.toast(c, "PRÓXIMAMENTE: falta conexión autorizada a un sistema Linux (SSH/agente) para listar servicios reales"),
                    v -> Ui.toast(c, "Permisos parciales en el análisis de abajo si eliges configuración/texto (SUID, world-writable, SSH)"),
                    v -> abrirSeccion(a, "Red"),
                    v -> Ui.toast(c, "Evidencia e informe copiable con SHA-256 abajo tras analizar el archivo"),
                    v -> abrirSeccion(a, "Hallazgos"),
                    v -> abrirSeccion(a, "Terminal")}));
        } else if (windows) {
            // 032 Windows EXE clonada: rejilla 3x3 exacta sobre el
            // analizador PE real de abajo (sin ejecutar el binario).
            root.addView(cabeceraRejilla(a, "Windows EXE", new String[][]{
                    {"asset_awinexe_analizar", "Analizar EXE", ""},
                    {"asset_awinexe_firmas", "Firmas", ""},
                    {"asset_awinexe_dll", "DLL", ""},
                    {"asset_awinexe_permisos", "Permisos", "prox"},
                    {"asset_awinexe_servicios", "Servicios", "prox"},
                    {"asset_awinexe_registro", "Registro", "prox"},
                    {"asset_awinexe_red", "Red", ""},
                    {"asset_awinexe_vulnerabilidades", "Vulnerabilidades", ""},
                    {"asset_awinexe_hallazgos", "Hallazgos", ""}},
                    new View.OnClickListener[]{
                    v -> Ui.toast(c, "Análisis PE real abajo: confirma autorización y Seleccionar EXE / DLL (nunca se ejecuta)"),
                    v -> Ui.toast(c, "Tabla de firma PE en el informe de abajo si consta en el archivo"),
                    v -> Ui.toast(c, "DLL referenciadas (importaciones/cadenas) en el informe de abajo tras analizar"),
                    v -> Ui.toast(c, "PRÓXIMAMENTE: permisos NTFS/ACL no comprobables desde el archivo en Android"),
                    v -> Ui.toast(c, "PRÓXIMAMENTE: servicios no comprobables sin un Windows conectado"),
                    v -> Ui.toast(c, "PRÓXIMAMENTE: registro de Windows no analizado; falta hive autorizado y parser"),
                    v -> abrirSeccion(a, "Red"),
                    v -> abrirSeccion(a, "Hallazgos"),
                    v -> abrirSeccion(a, "Hallazgos")}));
        } else if (codigo) {
            // 033 Código clonada: 6 filas exactas + botón grande sobre el
            // analizador real de abajo (archivo local, sin subir código).
            root.addView(cabeceraLista(a, "Código", null, new String[][]{
                    {"asset_acodigo_analizar", "Analizar código fuente", "Revisa archivos y proyectos", ""},
                    {"asset_acodigo_secretos", "Secretos y claves", "Detecta credenciales expuestas", ""},
                    {"asset_acodigo_dependencias", "Dependencias", "Comprueba paquetes y versiones", ""},
                    {"asset_acodigo_vulnerabilidades", "Vulnerabilidades", "Busca fallos conocidos", ""},
                    {"asset_acodigo_calidad", "Calidad y estilo", "Errores, duplicados y riesgos", "prox"},
                    {"asset_acodigo_informe", "Informe de código", "Resumen con hallazgos", ""}},
                    new View.OnClickListener[]{
                    v -> Ui.toast(c, "Análisis real abajo: confirma autorización y Elegir archivo de código (local, sin subir)"),
                    v -> Ui.toast(c, "Secretos enmascarados en el informe de abajo tras analizar; nunca se muestra el valor"),
                    v -> Ui.toast(c, "Dependencias de manifiestos en el informe de abajo; CVE en Hallazgos (GLOBAL CVE)"),
                    v -> abrirSeccion(a, "Hallazgos"),
                    v -> Ui.toast(c, "PRÓXIMAMENTE: falta linter/analizador de estilo y duplicados; patrones de riesgo sí se buscan abajo"),
                    v -> abrirSeccion(a, "Hallazgos")},
                    "Iniciar auditoría de código  ›",
                    v -> Ui.toast(c, "Confirma autorización abajo y elige el archivo: análisis local, sin subir código")));
        } else {
            // 034 Nube/IoT clonada: 6 filas exactas + botón grande sobre
            // el analizador de configuración/firmware real de abajo.
            root.addView(cabeceraLista(a, "Nube/IoT",
                    "Auditoría de infraestructura en la nube y dispositivos conectados",
                    new String[][]{
                    {"asset_anube_servicios", "Servicios en la nube", "Revisa cuentas y recursos", "prox"},
                    {"asset_anube_dispositivos", "Dispositivos IoT", "Detecta equipos conectados", "prox"},
                    {"asset_anube_permisos", "Permisos y accesos", "Comprueba roles expuestos", ""},
                    {"asset_anube_almacenamiento", "Almacenamiento", "Cubos y archivos públicos", "prox"},
                    {"asset_anube_red", "Red y puertos", "Servicios accesibles desde fuera", ""},
                    {"asset_anube_informe", "Informe Nube/IoT", "Resumen con hallazgos", ""}},
                    new View.OnClickListener[]{
                    v -> Ui.toast(c, "PRÓXIMAMENTE: sin cuenta de nube conectada no se revisan cuentas ni recursos; abajo se analiza la configuración elegida"),
                    v -> Ui.toast(c, "PRÓXIMAMENTE: identificación IoT solo con evidencia del archivo o escaneo autorizado en Red; no se inventan equipos"),
                    v -> Ui.toast(c, "Permisos/accesos y ajustes inseguros se buscan en el archivo de abajo tras analizar"),
                    v -> Ui.toast(c, "PRÓXIMAMENTE: falta conexión a tu nube para listar cubos/archivos públicos"),
                    v -> abrirSeccion(a, "Red"),
                    v -> abrirSeccion(a, "Hallazgos")},
                    "Iniciar auditoría Nube/IoT  ›",
                    v -> Ui.toast(c, "Confirma autorización abajo y elige configuración/firmware: seguro, sin salir del dispositivo")));
        }
        root.addView(tenue(c, descripcion));

        final CheckBox auth = checkAutorizacion(c, "El archivo es mío o tengo autorización para analizarlo.");
        final TextView salida = resultado(c, "Sin archivo elegido todavía.");
        final TextView archivoEstado = Ui.tv(c, "no identificado (sin archivo elegido)",
                15, Tema.texto, true);
        final View.OnClickListener elegirListener = new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, auth)) return;
                a.pedirArchivo(new MainActivity.ArchivoCb() {
                    public void ok(final Uri uri, final String nombre) {
                        archivoEstado.setText(valor(nombre));
                        salida.setText("Analizando " + valor(nombre) + "…");
                        enHilo(new Runnable() {
                            public void run() {
                                ponerTexto(salida, analizarArchivoGenerico(c, uri, nombre, modo, titulo));
                            }
                        });
                    }
                });
            }
        };

        if (windows) {
            root.addView(chipsFiltro(c, new String[]{"MSI"},
                    new View.OnClickListener[]{
                            accionProximamente(c, "MSI",
                                    "El análisis de instaladores MSI (tablas internas) aún no está conectado; EXE/DLL sí, por cabecera PE.")}));
            TextView proxMsi = Omega.proximamente(c);
            proxMsi.setGravity(Gravity.START);
            root.addView(proxMsi);
        }

        // Identificación del objetivo/archivo (real o no identificado)
        LinearLayout identificacion = Ui.col(c);
        LinearLayout cabId = Ui.row(c);
        cabId.addView(Omega.icono(c, icono, Omega.CIAN, 48));
        LinearLayout textosId = Ui.col(c);
        textosId.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0);
        textosId.addView(Ui.tv(c, linux ? "IDENTIFICACIÓN DEL SISTEMA"
                : windows ? "Archivo Windows" : codigo ? "Repositorio / archivo" : "Infraestructura Nube + IoT",
                13, Omega.CIAN, true));
        textosId.addView(archivoEstado);
        textosId.addView(Ui.tv(c, linux ? "Distro/kernel/host: no identificados sin un sistema Linux conectado; se analiza el archivo elegido (ELF, hash, bibliotecas)."
                : windows ? "Tipo, tamaño, PE32/PE32+, secciones, DLL y firma: al analizar el archivo."
                : codigo ? "Repositorio remoto no identificado: se analiza el archivo local elegido (secretos, dependencias, patrones)."
                : "Contenedores y dispositivos IoT: no identificados sin conexión; se analiza la configuración/firmware elegido.",
                12, Tema.tenue, false));
        cabId.addView(textosId, new LinearLayout.LayoutParams(0, WRAP, 1f));
        Omega.Medidor medidor = new Omega.Medidor(c, 0, "RIESGO", "Sin analizar");
        medidor.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 96), Ui.dp(c, 96)));
        cabId.addView(medidor);
        identificacion.addView(cabId);
        identificacion.addView(auth);
        identificacion.addView(boton(c, linux ? "▶ EJECUTAR AUDITORÍA (elegir archivo)"
                : windows ? "📁 Seleccionar EXE / DLL" : codigo ? "📁 Elegir archivo de código"
                : "📁 Elegir configuración / firmware", elegirListener));
        root.addView(Ui.tarjeta(c, identificacion));
        root.addView(tarjetaTexto(c, "Sin ejecución",
                "El archivo elegido solo se lee: hash, cabecera, entradas si es ZIP y escaneo de texto. " +
                "Los secretos se muestran enmascarados: solo tipo, línea y columna, nunca el valor."));

        List<JSONObject> hallazgosModo = hallazgosDeOrigen(titulo);
        if (linux) {
            root.addView(estadisticas(c, new String[][]{
                    {"—", "Puntuación: sin analizar"},
                    {"—", "CVE: GLOBAL CVE"},
                    {String.valueOf(hallazgosModo.size()), "Hallazgos Linux"},
                    {"—", "Puertos: sin sistema conectado"}}));
            root.addView(Omega.seccion(c, "Módulos Linux", "Archivo local", null));
            root.addView(modulos(c, 3, new String[][]{
                    {"⬢", "Identificación ELF", "Clase, máquina, tipo e intérprete", "al analizar", ""},
                    {"👆", "Hash SHA-256", "Evidencia del archivo", "al analizar", ""},
                    {"⚙", "Servicios", "ssh, nginx, docker, fail2ban, cron", "sin sistema", "prox"},
                    {"🌐", "Puertos abiertos", "Servicios en escucha del sistema", "abre Red", ""},
                    {"⬢", "Paquetes", "Actualizables y gestor (apt/dpkg…)", "sin sistema", "prox"},
                    {"🔑", "Permisos", "SUID, world-writable, root sin clave", "parcial en texto", ""},
                    {"🔒", "Configuración SSH", "PermitRootLogin, PasswordAuthentication…", "si eliges sshd_config", ""},
                    {"📄", "Evidencia", "Informe copiable con SHA-256", "abajo", ""}
            }, new View.OnClickListener[]{null, null,
                    accionProximamente(c, "Servicios", "Falta conexión autorizada a un sistema Linux (SSH/agente) para listar servicios reales."),
                    new View.OnClickListener() { public void onClick(View v) { abrirSeccion(a, "Red"); } },
                    accionProximamente(c, "Paquetes", "Falta conexión autorizada a un sistema Linux para consultar su gestor de paquetes."),
                    null, null, null}));
        } else if (windows) {
            root.addView(estadisticas(c, new String[][]{
                    {"—", "Importaciones: al analizar"},
                    {"—", "Cadenas/DLL: al analizar"},
                    {"—", "CVE: GLOBAL CVE"},
                    {"—", "Sandbox: no ejecutado"}}));
            root.addView(Omega.seccion(c, "Análisis estático", "6 chequeos", null));
            root.addView(modulos(c, 3, new String[][]{
                    {"🛡", "Firma digital", "Tabla de firma PE si consta", "al analizar", ""},
                    {"👆", "SHA-256", "Hash real, copiable en el informe", "al analizar", ""},
                    {"☰", "Importaciones", "DLL referenciadas (cadenas)", "al analizar", ""},
                    {"🔗", "Cadenas", "URL y rutas detectadas", "al analizar", ""},
                    {"⚗", "Sandbox", "Comportamiento dinámico", "no ejecutado", "prox"},
                    {"📄", "Evidencia", "Informe, hash y artefactos", "abajo", ""}
            }, new View.OnClickListener[]{null, null, null, null,
                    accionProximamente(c, "Sandbox", "Falta sandbox aislado para ejecutar el binario sin riesgo; aquí nunca se ejecuta."),
                    null}));
        } else if (codigo) {
            int[] n = contarSeveridades(hallazgosGuardados());
            root.addView(estadisticas(c, new String[][]{
                    {String.valueOf(n[0]), "Críticas guardadas"},
                    {String.valueOf(n[1]), "Altas guardadas"},
                    {String.valueOf(n[2]), "Medias guardadas"},
                    {String.valueOf(n[3]), "Bajas guardadas"}}));
            root.addView(modulos(c, 3, new String[][]{
                    {"🛡", "Vulnerabilidades", "Inyección y control de acceso (patrones)", "al analizar", ""},
                    {"🔑", "Secretos enmascarados", "Claves API expuestas, nunca el valor", "al analizar", ""},
                    {"⬢", "Dependencias CVE", "Dependencias detectadas en manifiestos", "GLOBAL CVE", ""},
                    {"⚙", "Configuración insegura", "CORS abierto y patrones de riesgo", "al analizar", ""}
            }, new View.OnClickListener[]{null, null,
                    new View.OnClickListener() { public void onClick(View v) { abrirSeccion(a, "Hallazgos"); } },
                    null}));
            LinearLayout correccion = Ui.col(c);
            correccion.addView(Ui.tv(c, "✦ Corrección", 15, Tema.texto, true));
            correccion.addView(Ui.tv(c, "Cada hallazgo lleva corrección recomendada. Aplicarla en tu repositorio es manual.", 13, Tema.tenue, false));
            LinearLayout filaCorr = Ui.row(c);
            filaCorr.addView(botonFilaProximamente(c, "🔧 Aplicar corrección",
                    accionProximamente(c, "Aplicar corrección",
                            "Falta acceso autorizado a tu repositorio para editar archivos; no se modifica nada.")));
            correccion.addView(filaCorr);
            root.addView(Ui.tarjeta(c, correccion));
        } else if (nube) {
            root.addView(estadisticas(c, new String[][]{
                    {"—", "Contenedores: no identificados"},
                    {"—", "Dispositivos IoT: no identificados"},
                    {"—", "CVE: GLOBAL CVE"},
                    {String.valueOf(hallazgosModo.size()), "Hallazgos Nube/IoT"}}));
            root.addView(Omega.seccion(c, "Contenedores en la nube", "Ver todos ›", null));
            LinearLayout contenedores = Ui.col(c);
            contenedores.addView(filaSemaforo(c, Tema.tenue, "Sin contenedores identificados",
                    "Sin conexión a tu nube/orquestador no se inventan contenedores ni CPU/RAM.",
                    "no comprobable", null));
            TextView proxCont = Omega.proximamente(c);
            proxCont.setGravity(Gravity.START);
            contenedores.addView(proxCont);
            root.addView(Ui.tarjeta(c, contenedores));
            root.addView(Omega.seccion(c, "Dispositivos IoT", null, null));
            root.addView(modulos(c, 3, new String[][]{
                    {"📷", "Cámara IP", "Marca/modelo/firmware solo con evidencia", "no identificada", "prox"},
                    {"🌡", "Sensor", "Marca/modelo/firmware solo con evidencia", "no identificado", "prox"},
                    {"👆", "Identificación del dispositivo", "Del archivo de configuración/firmware elegido", "al analizar", ""},
                    {"🌐", "Servicios y puertos", "Escaneo TCP autorizado del objetivo", "en Red", ""},
                    {"⚙", "Configuración", "Acceso remoto, autenticación, TLS en el archivo", "al analizar", ""},
                    {"📄", "Evidencia", "Informe copiable; sin galería inventada", "abajo", ""}
            }, new View.OnClickListener[]{
                    accionProximamente(c, "Cámara IP", "Falta identificación real del dispositivo en tu red (escaneo autorizado y banner); no se inventa marca ni modelo."),
                    accionProximamente(c, "Sensor", "Falta identificación real del dispositivo en tu red; no se inventa marca ni modelo."),
                    null,
                    new View.OnClickListener() { public void onClick(View v) { abrirSeccion(a, "Red"); } },
                    null, null}));
            LinearLayout config = Ui.col(c);
            config.addView(Ui.tv(c, "⚙ Configuración (del archivo elegido)", 15, Tema.texto, true));
            config.addView(filaDato(c, "Acceso remoto", "se busca en el archivo; sin archivo: no comprobable"));
            config.addView(filaDato(c, "Autenticación fuerte", "se busca en el archivo; sin archivo: no comprobable"));
            config.addView(filaDato(c, "Actualización automática", "no comprobable sin dispositivo"));
            config.addView(filaDato(c, "Cifrado TLS", "se busca en el archivo; sin archivo: no comprobable"));
            root.addView(Ui.tarjeta(c, config));
        }

        root.addView(tarjetaCve(c, "Para " + titulo + " sin producto/versión confirmados con evidencia."));
        LinearLayout hallazgos = Ui.col(c);
        hallazgos.addView(Omega.seccion(c, "Hallazgos guardados", codigo ? null : "Ver detalle ›",
                codigo ? null : new View.OnClickListener() {
                    public void onClick(View v) { abrirSeccion(a, "Hallazgos"); }
                }));
        anadirHallazgosOrigen(a, hallazgos, titulo, 3);
        root.addView(Ui.tarjeta(c, hallazgos));

        root.addView(Omega.seccion(c, "EVIDENCIA", "SHA-256 en el informe", null));
        root.addView(Ui.tarjeta(c, salida));
        LinearLayout filaExportar = Ui.row(c);
        filaExportar.addView(botonFila(c, nube ? "✦ Generar informe con FreeLLMAPI" : "⬇ Exportar evidencia (copiar)",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        copiar(c, salida.getText() == null ? "" : salida.getText().toString());
                        if (nube) a.irA("chat");
                    }
                }));
        if (nube) {
            filaExportar.addView(botonFilaProximamente(c, "⬇ Exportar PDF",
                    accionProximamente(c, "Exportar PDF",
                            "Falta generador PDF en la app; el informe sí se puede copiar/compartir como texto.")));
        }
        root.addView(filaExportar);
        if (linux) {
            root.addView(boton(c, "✦ Analizar con FreeLLMAPI", new View.OnClickListener() {
                public void onClick(View v) { a.irA("chat"); }
            }));
            root.addView(tenue(c, "IA local · sin enviar datos automáticamente: pega el informe copiado si quieres."));
        }
        return a.envolverViejo(root, 1, "Análisis de archivo", "Identificación, módulos, CVE, evidencia y exportación", "Más  ›  Auditoría  ›  Archivo  ›  Análisis");
    }

    private static String analizarArchivoGenerico(Context c, Uri uri, String nombreDado,
                                                  String modo, String titulo) {
        String origen = titulo;
        try {
            DatosArchivo d = leerArchivo(c, uri);
            String nombre = nombreDado != null && nombreDado.length() > 0 ? nombreDado : d.nombre;
            String tipo = tipoPorCabecera(d.cabecera, nombre);
            StringBuilder sb = new StringBuilder();
            sb.append("Archivo: ").append(nombre).append('\n');
            sb.append("Tamaño: ").append(tamanoLegible(d.tamanoReal)).append('\n');
            sb.append("SHA-256: ").append(d.sha256).append('\n');
            sb.append("Tipo por cabecera: ").append(tipo).append('\n');
            sb.append("Extensión: ").append(extensionDe(nombre).length() == 0 ? "sin extensión" : "." + extensionDe(nombre)).append('\n');
            sb.append("Cabecera (hex): ").append(hex(Arrays.copyOf(d.cabecera, Math.min(16, d.cabecera.length)))).append('\n');

            String ext = extensionDe(nombre);
            if (("exe".equals(ext) || "dll".equals(ext)) && !tipo.startsWith("PE")) {
                sb.append("Aviso: la extensión sugiere Windows pero la cabecera no es PE.\n");
                registrarHallazgo("Media", "Extensión Windows sin cabecera PE: " + nombre,
                        "SHA-256 " + d.sha256 + ", tipo real: " + tipo,
                        "No ejecutes el archivo hasta confirmar su origen; puede estar renombrado o dañado.",
                        origen);
            }
            if ("linux".equals(modo) && !tipo.startsWith("ELF") && !esTexto(d.muestraTexto)) {
                sb.append("Aviso: no es ELF ni texto; puede ser otro formato o estar comprimido/cifrado.\n");
            }

            if (tipo.startsWith("ELF")) sb.append('\n').append(detalleElf(d.muestra));
            if (tipo.startsWith("PE")) sb.append('\n').append(detallePe(d.muestra, nombre, d.sha256, origen));
            if (tipo.startsWith("Mach-O")) {
                sb.append("\nMach-O: magia Apple detectada. Detalle de arquitecturas no desglosado en este módulo.\n");
            }
            if (tipo.startsWith("ZIP")) {
                List<EntradaZip> entradas = listarZip(c, uri, 5000);
                sb.append("\nEntradas ZIP: ").append(entradas.size()).append('\n');
                for (int i = 0; i < entradas.size() && i < 80; i++) {
                    sb.append("  ").append(entradas.get(i).nombre)
                            .append(entradas.get(i).tamano >= 0 ? " (" + tamanoLegible(entradas.get(i).tamano) + ")" : "")
                            .append('\n');
                }
                if (entradas.size() > 80) sb.append("  … y ").append(entradas.size() - 80).append(" más\n");
                boolean hayEjecutable = false;
                for (EntradaZip e : entradas) {
                    String n = normalizarBusqueda(e.nombre);
                    if (n.endsWith(".exe") || n.endsWith(".dll") || n.endsWith(".sh")
                            || n.endsWith(".so") || n.endsWith(".dylib")) hayEjecutable = true;
                }
                if (hayEjecutable) {
                    sb.append("El ZIP contiene ejecutables/bibliotecas: revísalos antes de extraer o ejecutar.\n");
                }
            }

            boolean texto = esTexto(d.muestraTexto);
            sb.append("\nContenido de texto legible: ").append(texto ? "sí" : "no (binario)").append('\n');
            String contenido = texto ? new String(d.muestraTexto, StandardCharsets.UTF_8) : "";
            if (texto && d.tamanoReal > d.muestraTexto.length) {
                sb.append("Nota: el escaneo de texto cubre los primeros ")
                        .append(tamanoLegible(d.muestraTexto.length)).append(" del archivo.\n");
            }

            // Secretos: en texto por líneas; en binario, patrones fuertes sobre cadenas.
            List<String> secretos = texto
                    ? escanearSecretosTexto(contenido)
                    : escanearSecretosBinario(d.muestraTexto);
            sb.append("\nSecretos detectados (enmascarados): ").append(secretos.size()).append('\n');
            for (String s : secretos) sb.append("  ").append(s).append('\n');
            if (!secretos.isEmpty()) {
                registrarHallazgo("Crítica", "Posibles secretos en " + nombre,
                        unir(secretos, "; ") + " · SHA-256 " + d.sha256,
                        "Rota/revoca esos secretos, sácalos del archivo y usa un gestor de secretos o variables de entorno.",
                        origen);
            }

            if (texto) {
                List<String> dependencias = extraerDependencias(nombre, contenido);
                if (!dependencias.isEmpty()) {
                    sb.append("\nDependencias detectadas: ").append(dependencias.size()).append('\n');
                    for (String dep : dependencias) sb.append("  ").append(dep).append('\n');
                    sb.append("CVE de dependencias: GLOBAL CVE (OSV) en Hallazgos; no se inventan CVE.\n");
                }
            }

            if ("linux".equals(modo)) {
                List<String> libs = cadenasQueTerminanEn(d.muestraTexto, ".so", 40);
                if (!libs.isEmpty()) {
                    sb.append("\nBibliotecas .so referenciadas (cadenas):\n");
                    for (String lib : libs) sb.append("  ").append(lib).append('\n');
                }
                List<String> interpretes = cadenasQueContienen(d.muestraTexto, "/lib", 10);
                for (String i : interpretes) {
                    if (i.contains("ld-") || i.contains("ld.so")) {
                        sb.append("Intérprete dinámico probable: ").append(i).append('\n');
                    }
                }
                if (texto && contenido.contains("chmod 777")) {
                    registrarHallazgo("Media", "chmod 777 en " + nombre,
                            "Patrón chmod 777 en el texto",
                            "Usa permisos mínimos (por ejemplo 750/640) en vez de 777.",
                            origen);
                    sb.append("Patrón de riesgo: chmod 777.\n");
                }
            }

            if ("windows".equals(modo)) {
                List<String> dlls = cadenasQueTerminanEn(d.muestraTexto, ".dll", 60);
                if (!dlls.isEmpty()) {
                    sb.append("\nDLL referenciadas (cadenas):\n");
                    for (String dll : dlls) sb.append("  ").append(dll).append('\n');
                }
                List<String> urls = extraerUrls(texto ? contenido : new String(d.muestraTexto, StandardCharsets.ISO_8859_1), 20);
                if (!urls.isEmpty()) {
                    sb.append("\nURL en el archivo:\n");
                    for (String u : urls) sb.append("  ").append(u).append('\n');
                }
            }

            if ("codigo".equals(modo) && texto) {
                sb.append("\nLíneas en la muestra: ").append(contenido.split("\n", -1).length).append('\n');
                List<String> riesgos = patronesCodigoRiesgo(contenido);
                sb.append("Patrones de riesgo: ").append(riesgos.size()).append('\n');
                for (String r : riesgos) sb.append("  ").append(r).append('\n');
                if (!riesgos.isEmpty()) {
                    registrarHallazgo("Media", "Patrones de riesgo en código: " + nombre,
                            unir(riesgos, "; "),
                            "Revisa cada patrón: valida entradas, evita ejecución dinámica y usa APIs seguras.",
                            origen);
                }
                List<String> urls = extraerUrls(contenido, 20);
                if (!urls.isEmpty()) {
                    sb.append("\nURL en el código:\n");
                    for (String u : urls) sb.append("  ").append(u).append('\n');
                }
            }

            if ("nube".equals(modo)) {
                String textoCompleto = texto ? contenido
                        : new String(d.muestraTexto, StandardCharsets.ISO_8859_1);
                sb.append('\n').append(analizarNubeIot(nombre, textoCompleto, d.sha256, origen));
            }

            sb.append("\nCVE: GLOBAL CVE en Hallazgos (sin evidencia queda UNKNOWN) solo con nombre/hash. No se inventa CVE.\n");
            return sb.toString();
        } catch (Exception e) {
            return "No se pudo analizar el archivo: " + mensajeError(e);
        }
    }

    private static int u16le(byte[] d, int off) {
        if (off + 1 >= d.length) return 0;
        return (d[off] & 0xff) | ((d[off + 1] & 0xff) << 8);
    }

    private static int u16be(byte[] d, int off) {
        if (off + 1 >= d.length) return 0;
        return ((d[off] & 0xff) << 8) | (d[off + 1] & 0xff);
    }

    private static long u32le(byte[] d, int off) {
        if (off + 3 >= d.length) return 0;
        return (d[off] & 0xffL) | ((d[off + 1] & 0xffL) << 8)
                | ((d[off + 2] & 0xffL) << 16) | ((d[off + 3] & 0xffL) << 24);
    }

    private static String detalleElf(byte[] d) {
        StringBuilder sb = new StringBuilder();
        sb.append("ELF:\n");
        if (d.length < 20) return sb.append("  cabecera truncada\n").toString();
        int clase = d[4] & 0xff;
        int datos = d[5] & 0xff;
        boolean little = datos != 2;
        sb.append("  Clase: ").append(clase == 2 ? "64 bits" : clase == 1 ? "32 bits" : "desconocida (" + clase + ")").append('\n');
        sb.append("  Orden de bytes: ").append(little ? "little-endian" : "big-endian").append('\n');
        sb.append("  OS/ABI: ").append(d[7] & 0xff).append('\n');
        int tipo = little ? u16le(d, 16) : u16be(d, 16);
        int maquina = little ? u16le(d, 18) : u16be(d, 18);
        String tipoTexto;
        switch (tipo) {
            case 1: tipoTexto = "relocalizable (.o)"; break;
            case 2: tipoTexto = "ejecutable"; break;
            case 3: tipoTexto = "compartido/PIE (.so o ejecutable PIE)"; break;
            case 4: tipoTexto = "core dump"; break;
            default: tipoTexto = "tipo " + tipo; break;
        }
        sb.append("  Tipo: ").append(tipoTexto).append('\n');
        sb.append("  Máquina: ").append(nombreMaquinaElf(maquina)).append(" (").append(maquina).append(")\n");
        return sb.toString();
    }

    private static String nombreMaquinaElf(int maquina) {
        switch (maquina) {
            case 3: return "x86";
            case 8: return "MIPS";
            case 20: return "PowerPC";
            case 21: return "PowerPC64";
            case 40: return "ARM";
            case 62: return "x86-64";
            case 183: return "AArch64";
            case 243: return "RISC-V";
            default: return "desconocida";
        }
    }

    private static String detallePe(byte[] d, String nombre, String sha, String origen) {
        StringBuilder sb = new StringBuilder();
        sb.append("PE (Windows):\n");
        if (d.length < 64) return sb.append("  cabecera DOS truncada\n").toString();
        long peOff = u32le(d, 0x3c);
        sb.append("  Desplazamiento PE: ").append(peOff).append('\n');
        if (peOff + 24 > d.length) {
            sb.append("  La cabecera PE queda fuera de la muestra leída; no se desglosa.\n");
            return sb.toString();
        }
        int off = (int) peOff;
        if (!(d[off] == 'P' && d[off + 1] == 'E' && d[off + 2] == 0 && d[off + 3] == 0)) {
            sb.append("  Firma PE no encontrada en el desplazamiento indicado: puede ser solo un DOS MZ o estar dañado.\n");
            registrarHallazgo("Media", "MZ sin firma PE válida: " + nombre,
                    "SHA-256 " + sha + ", desplazamiento PE " + peOff,
                    "No lo ejecutes hasta confirmar origen e integridad.",
                    origen);
            return sb.toString();
        }
        int maquina = u16le(d, off + 4);
        int secciones = u16le(d, off + 6);
        long marcaTiempo = u32le(d, off + 8);
        int tamOpcional = u16le(d, off + 20);
        int caracteristicas = u16le(d, off + 22);
        sb.append("  Máquina: ").append(nombreMaquinaPe(maquina))
                .append(" (0x").append(Integer.toHexString(maquina)).append(")\n");
        sb.append("  Secciones: ").append(secciones).append('\n');
        sb.append("  Marca de tiempo PE: ").append(fechaDe(marcaTiempo * 1000L))
                .append(" (puede no ser fiable)\n");
        sb.append("  Es DLL: ").append((caracteristicas & 0x2000) != 0 ? "sí" : "no").append('\n');
        int opcional = off + 24;
        int magia = u16le(d, opcional);
        sb.append("  Formato opcional: ")
                .append(magia == 0x20b ? "PE32+ (64 bits)" : magia == 0x10b ? "PE32 (32 bits)" : "magia 0x" + Integer.toHexString(magia))
                .append('\n');
        if (opcional + 70 <= d.length) {
            int subsistema = u16le(d, opcional + 68);
            sb.append("  Subsistema: ").append(nombreSubsistemaPe(subsistema)).append('\n');
        }
        int directorios = opcional + (magia == 0x20b ? 112 : 96);
        int certDir = directorios + 4 * 8;
        if (certDir + 8 <= d.length) {
            long certOff = u32le(d, certDir);
            long certTam = u32le(d, certDir + 4);
            if (certOff > 0 && certTam > 0) {
                sb.append("  Tabla de certificado Authenticode: presente (desplazamiento ")
                        .append(certOff).append(", ").append(tamanoLegible(certTam)).append("). ")
                        .append("Presencia no equivale a firma válida: la cadena no se verifica aquí.\n");
            } else {
                sb.append("  Tabla de certificado Authenticode: no consta (sin firmar o firma no incrustada).\n");
                registrarHallazgo("Baja", "EXE/DLL sin tabla Authenticode: " + nombre,
                        "SHA-256 " + sha,
                        "Prefiere binarios firmados por el editor y verifica el hash publicado.",
                        origen);
            }
        }
        int tablaSecciones = opcional + tamOpcional;
        List<String> nombresSecciones = new ArrayList<String>();
        for (int i = 0; i < secciones && i < 32; i++) {
            int sOff = tablaSecciones + i * 40;
            if (sOff + 40 > d.length) break;
            String nombreSeccion = new String(d, sOff, 8, StandardCharsets.ISO_8859_1)
                    .replace("\u0000", "").trim();
            long tamVirtual = u32le(d, sOff + 8);
            long tamCrudo = u32le(d, sOff + 16);
            nombresSecciones.add(nombreSeccion + " (virtual " + tamanoLegible(tamVirtual)
                    + ", en archivo " + tamanoLegible(tamCrudo) + ")");
        }
        if (!nombresSecciones.isEmpty()) {
            sb.append("  Secciones:\n");
            for (String s : nombresSecciones) sb.append("    ").append(s).append('\n');
        }
        return sb.toString();
    }

    private static String nombreMaquinaPe(int maquina) {
        switch (maquina) {
            case 0x014c: return "x86";
            case 0x8664: return "x86-64";
            case 0x01c0: return "ARM";
            case 0xaa64: return "ARM64";
            case 0x0200: return "IA-64";
            default: return "desconocida";
        }
    }

    private static String nombreSubsistemaPe(int subsistema) {
        switch (subsistema) {
            case 1: return "nativo/driver";
            case 2: return "GUI Windows";
            case 3: return "consola";
            case 9: return "Windows CE GUI";
            case 10: return "EFI";
            default: return "subsistema " + subsistema;
        }
    }

    // Secretos: solo tipo y posición, nunca el valor.
    private static List<String> escanearSecretosTexto(String contenido) {
        List<String> hallados = new ArrayList<String>();
        String[] lineas = contenido.split("\n", -1);
        Object[][] patrones = {
                {"Clave privada PEM", Pattern.compile("-----BEGIN (?:RSA |EC |OPENSSH |PGP )?PRIVATE KEY-----")},
                {"Access Key AWS", Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b")},
                {"Token GitHub", Pattern.compile("\\b(?:ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9_]{20,}\\b")},
                {"Token GitHub fine-grained", Pattern.compile("\\bgithub_pat_[A-Za-z0-9_]{20,}\\b")},
                {"Token Slack", Pattern.compile("\\bxox[baprs]-[A-Za-z0-9-]{10,}\\b")},
                {"Clave API Google", Pattern.compile("\\bAIza[0-9A-Za-z_-]{20,}\\b")},
                {"JWT", Pattern.compile("\\beyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{5,}\\b")},
                {"Bearer token", Pattern.compile("(?i)\\bbearer\\s+[A-Za-z0-9._-]{16,}")},
                {"URL con contraseña", Pattern.compile("(?i)\\b[a-z][a-z0-9+.-]*://[^\\s/:@]+:[^\\s/@]+@")}
        };
        Pattern asignacion = Pattern.compile(
                "(?i)\\b(api[_-]?key|apikey|secret|token|password|passwd|pwd|private[_-]?key|access[_-]?key|client[_-]?secret)\\b\\s*[:=]\\s*[\"']([^\"'\\s]{8,})[\"']");
        for (int i = 0; i < lineas.length && hallados.size() < 100; i++) {
            String linea = lineas[i];
            for (Object[] p : patrones) {
                Matcher m = ((Pattern) p[1]).matcher(linea);
                while (m.find() && hallados.size() < 100) {
                    hallados.add(p[0] + " en línea " + (i + 1) + ", columna " + (m.start() + 1)
                            + " (valor enmascarado, longitud " + (m.end() - m.start()) + ")");
                }
            }
            Matcher m = asignacion.matcher(linea);
            while (m.find() && hallados.size() < 100) {
                String valorSecreto = m.group(2);
                String bajo = valorSecreto.toLowerCase(Locale.ROOT);
                if (bajo.contains("example") || bajo.contains("placeholder") || bajo.contains("changeme")
                        || bajo.contains("your_") || bajo.contains("xxxx") || bajo.startsWith("${")
                        || bajo.startsWith("{{") || bajo.equals("null") || bajo.equals("undefined")) {
                    continue;
                }
                hallados.add("Asignación de " + m.group(1) + " en línea " + (i + 1)
                        + ", columna " + (m.start() + 1)
                        + " (valor enmascarado, longitud " + valorSecreto.length() + ")");
            }
        }
        return hallados;
    }

    private static List<String> escanearSecretosBinario(byte[] datos) {
        String texto = new String(datos, StandardCharsets.ISO_8859_1);
        List<String> hallados = new ArrayList<String>();
        Object[][] patrones = {
                {"Clave privada PEM", Pattern.compile("-----BEGIN (?:RSA |EC |OPENSSH |PGP )?PRIVATE KEY-----")},
                {"Access Key AWS", Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b")},
                {"Token GitHub", Pattern.compile("\\b(?:ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9_]{20,}\\b")},
                {"Clave API Google", Pattern.compile("\\bAIza[0-9A-Za-z_-]{20,}\\b")}
        };
        for (Object[] p : patrones) {
            Matcher m = ((Pattern) p[1]).matcher(texto);
            while (m.find() && hallados.size() < 50) {
                hallados.add(p[0] + " en desplazamiento " + m.start()
                        + " (valor enmascarado, longitud " + (m.end() - m.start()) + ")");
            }
        }
        return hallados;
    }

    private static List<String> extraerDependencias(String nombre, String contenido) {
        List<String> deps = new ArrayList<String>();
        String bajo = normalizarBusqueda(nombre);
        try {
            if (bajo.endsWith("package.json") || bajo.endsWith("composer.json")) {
                JSONObject json = new JSONObject(contenido);
                String[] claves = {"dependencies", "devDependencies", "require", "require-dev"};
                for (String clave : claves) {
                    JSONObject obj = json.optJSONObject(clave);
                    if (obj == null) continue;
                    Iterator<String> it = obj.keys();
                    while (it.hasNext() && deps.size() < 100) {
                        String dep = it.next();
                        deps.add(dep + " " + obj.optString(dep) + " (" + clave + ")");
                    }
                }
            } else if (bajo.contains("requirements") && bajo.endsWith(".txt")) {
                for (String linea : contenido.split("\n")) {
                    String l = linea.trim();
                    if (l.length() > 0 && !l.startsWith("#") && deps.size() < 100) deps.add(l);
                }
            } else if (bajo.endsWith("go.mod")) {
                boolean bloque = false;
                for (String linea : contenido.split("\n")) {
                    String l = linea.trim();
                    if (l.startsWith("require (")) { bloque = true; continue; }
                    if (bloque && l.equals(")")) { bloque = false; continue; }
                    if (l.startsWith("require ") && deps.size() < 100) deps.add(l.substring(8).trim());
                    else if (bloque && l.length() > 0 && deps.size() < 100) deps.add(l);
                }
            } else if (bajo.endsWith("cargo.toml")) {
                boolean enDeps = false;
                for (String linea : contenido.split("\n")) {
                    String l = linea.trim();
                    if (l.startsWith("[")) enDeps = l.toLowerCase(Locale.ROOT).contains("dependencies");
                    else if (enDeps && l.contains("=") && deps.size() < 100) deps.add(l);
                }
            } else if (bajo.endsWith("pom.xml")) {
                Matcher m = Pattern.compile("<artifactId>([^<]+)</artifactId>\\s*<version>([^<]+)</version>")
                        .matcher(contenido);
                while (m.find() && deps.size() < 100) deps.add(m.group(1) + " " + m.group(2));
            } else if (bajo.contains("build.gradle")) {
                Matcher m = Pattern.compile("(?m)^\\s*(?:implementation|api|compileOnly|runtimeOnly|testImplementation)\\s*\\(?\\s*[\"']([^\"']+)[\"']")
                        .matcher(contenido);
                while (m.find() && deps.size() < 100) deps.add(m.group(1));
            } else if (bajo.endsWith("pyproject.toml") || bajo.endsWith("pipfile")) {
                boolean enDeps = false;
                for (String linea : contenido.split("\n")) {
                    String l = linea.trim();
                    String ll = l.toLowerCase(Locale.ROOT);
                    if (ll.startsWith("[") || ll.contains("dependencies")) {
                        enDeps = ll.contains("dependencies") || ll.contains("packages");
                        continue;
                    }
                    if (enDeps && l.length() > 0 && deps.size() < 100) deps.add(l);
                }
            }
        } catch (Exception e) {
            deps.add("(dependencias no legibles: " + mensajeError(e) + ")");
        }
        return deps;
    }

    private static List<String> patronesCodigoRiesgo(String contenido) {
        List<String> riesgos = new ArrayList<String>();
        Object[][] patrones = {
                {"eval()", Pattern.compile("\\beval\\s*\\(")},
                {"exec()/system() de shell", Pattern.compile("\\b(?:exec|system|popen|shell_exec)\\s*\\(")},
                {"Runtime.exec / ProcessBuilder", Pattern.compile("\\b(?:Runtime\\.getRuntime\\(\\)\\.exec|ProcessBuilder)\\b")},
                {"strcpy/strcat/sprintf inseguro", Pattern.compile("\\b(?:strcpy|strcat|sprintf|gets)\\s*\\(")},
                {"innerHTML", Pattern.compile("\\.innerHTML\\s*=")},
                {"document.write", Pattern.compile("\\bdocument\\.write\\s*\\(")},
                {"SQL concatenado probable", Pattern.compile("(?i)\\b(?:select|insert|update|delete)\\b[^\\n]{0,120}(?:\\+|\\$\\{|%s)")},
                {"Verificación TLS desactivada", Pattern.compile("(?i)(?:verify\\s*=\\s*False|rejectUnauthorized\\s*:\\s*false|InsecureSkipVerify\\s*:\\s*true|CURLOPT_SSL_VERIFYPEER\\s*,\\s*false)")},
                {"MD5/SHA1 para seguridad", Pattern.compile("(?i)\\b(?:md5|sha1)\\s*\\(")},
                {"Aleatoriedad débil", Pattern.compile("\\b(?:Math\\.random|rand\\s*\\(\\s*\\))")}
        };
        String[] lineas = contenido.split("\n", -1);
        for (int i = 0; i < lineas.length && riesgos.size() < 100; i++) {
            for (Object[] p : patrones) {
                if (((Pattern) p[1]).matcher(lineas[i]).find()) {
                    riesgos.add(p[0] + " en línea " + (i + 1));
                }
            }
        }
        return riesgos;
    }

    private static List<String> extraerUrls(String texto, int maximo) {
        LinkedHashSet<String> urls = new LinkedHashSet<String>();
        Matcher m = Pattern.compile("https?://[^\\s\"'<>\\\\)\\]]+").matcher(seguro(texto));
        while (m.find() && urls.size() < maximo) {
            String u = m.group();
            // No mostrar credenciales si la URL las llevara.
            u = u.replaceAll("://[^/@\\s]+@", "://***@");
            urls.add(truncar(u, 200));
        }
        return new ArrayList<String>(urls);
    }

    private static List<String> cadenasQueTerminanEn(byte[] datos, String sufijo, int maximo) {
        LinkedHashSet<String> encontradas = new LinkedHashSet<String>();
        for (String cadena : cadenasImprimibles(datos, 4, 20000)) {
            String limpia = cadena.trim();
            String bajo = limpia.toLowerCase(Locale.ROOT);
            int idx = bajo.indexOf(sufijo);
            if (idx > 0) {
                String candidata = limpia.substring(0, idx + sufijo.length());
                int corte = Math.max(candidata.lastIndexOf(' '), candidata.lastIndexOf('"'));
                if (corte >= 0) candidata = candidata.substring(corte + 1);
                if (candidata.length() <= 160) encontradas.add(candidata);
                if (encontradas.size() >= maximo) break;
            }
        }
        return new ArrayList<String>(encontradas);
    }

    private static List<String> cadenasQueContienen(byte[] datos, String fragmento, int maximo) {
        List<String> encontradas = new ArrayList<String>();
        for (String cadena : cadenasImprimibles(datos, 4, 20000)) {
            if (cadena.contains(fragmento) && cadena.length() <= 200) {
                encontradas.add(cadena.trim());
                if (encontradas.size() >= maximo) break;
            }
        }
        return encontradas;
    }

    private static String analizarNubeIot(String nombre, String texto, String sha, String origen) {
        StringBuilder sb = new StringBuilder();
        String bajo = texto.toLowerCase(Locale.ROOT);
        sb.append("Indicadores Nube/IoT:\n");
        String[][] indicadores = {
                {"AWS", "amazonaws.com"}, {"AWS S3", "s3.amazonaws"}, {"Google Cloud", "googleapis.com"},
                {"Firebase", "firebase"}, {"Azure", "azure"}, {"MQTT", "mqtt"},
                {"Modbus", "modbus"}, {"BACnet", "bacnet"}, {"CoAP", "coap://"},
                {"Telnet", "telnet"}, {"FTP", "ftp://"}, {"SNMP", "snmp"},
                {"Docker", "docker"}, {"Kubernetes", "kubernetes"}, {"Terraform", "terraform"}
        };
        List<String> presentes = new ArrayList<String>();
        for (String[] indicador : indicadores) {
            if (bajo.contains(indicador[1])) presentes.add(indicador[0]);
        }
        sb.append("  Tecnologías mencionadas: ")
                .append(presentes.isEmpty() ? "ninguna de la lista" : unir(presentes, ", ")).append('\n');
        List<String> urls = extraerUrls(texto, 30);
        if (!urls.isEmpty()) {
            sb.append("  Endpoints URL:\n");
            for (String u : urls) sb.append("    ").append(u).append('\n');
            int http = 0;
            for (String u : urls) if (u.startsWith("http://")) http++;
            if (http > 0) {
                sb.append("  URL HTTP sin cifrar: ").append(http).append('\n');
                registrarHallazgo("Media", "Endpoints HTTP sin cifrar en " + nombre,
                        http + " URL http:// en el archivo; SHA-256 " + sha,
                        "Usa HTTPS/WSS y valida certificados en el dispositivo o servicio.",
                        origen);
            }
        }
        Set<String> ips = new LinkedHashSet<String>();
        Matcher mIp = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b").matcher(texto);
        while (mIp.find() && ips.size() < 30) ips.add(mIp.group());
        if (!ips.isEmpty()) sb.append("  IP mencionadas: ").append(unir(new ArrayList<String>(ips), ", ")).append('\n');

        Object[][] riesgos = {
                {"debug activado", Pattern.compile("(?i)\\bdebug\\s*[:=]\\s*(?:true|1|yes)"), "Media",
                        "Desactiva el modo debug en producción."},
                {"CORS abierto", Pattern.compile("(?i)allow_origins\\s*[:=]\\s*\\[?\\s*[\"']\\*[\"']"), "Media",
                        "Limita los orígenes CORS a los de confianza."},
                {"Escucha en 0.0.0.0", Pattern.compile("\\b0\\.0\\.0\\.0\\b"), "Baja",
                        "Comprueba que escuchar en todas las interfaces es intencionado y hay cortafuegos."},
                {"Bucket público probable", Pattern.compile("(?i)public-read|public-read-write|acl\\s*[:=]\\s*[\"']?public"), "Alta",
                        "Haz privado el almacenamiento y sirve con URL firmadas o CDN."},
                {"Verificación TLS desactivada", Pattern.compile("(?i)verify\\s*[:=]\\s*false|insecure\\s*[:=]\\s*true"), "Alta",
                        "Activa la verificación de certificados TLS."},
                {"Contraseña por defecto mencionada", Pattern.compile("(?i)default[_ -]?(?:password|credentials)"), "Alta",
                        "Cambia credenciales por defecto y fuerza cambio en el primer uso."}
        };
        String[] lineas = texto.split("\n", -1);
        for (Object[] riesgo : riesgos) {
            for (int i = 0; i < lineas.length; i++) {
                if (((Pattern) riesgo[1]).matcher(lineas[i]).find()) {
                    sb.append("  Riesgo: ").append(riesgo[0]).append(" en línea ").append(i + 1).append('\n');
                    registrarHallazgo((String) riesgo[2], "Nube/IoT: " + riesgo[0] + " en " + nombre,
                            "Línea " + (i + 1) + " del archivo; SHA-256 " + sha,
                            (String) riesgo[3], origen);
                    break;
                }
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // USB universal y Terminal
    // ------------------------------------------------------------------

    /** 29 Depuración USB: organización de la referencia alrededor de UsbRed (sin tocarlo). */
    private static View vistaDepuracionUsb(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        LinearLayout cabeceraCol = Ui.col(c);
        int adb = 0;
        try {
            adb = Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0);
        } catch (Exception ignored) { }
        final int adbEstado = adb;
        // 035 Depuración USB clonada: 6 filas exactas + botón grande
        // sobre OTG/autorización/UsbRed reales de abajo.
        cabeceraCol.addView(cabeceraLista(a, "Depuración USB", null, new String[][]{
                {"asset_adepusb_estado", "Estado de depuración", "Comprueba si está activada", ""},
                {"asset_adepusb_autorizados", "Dispositivos autorizados", "Equipos con acceso ADB", "prox"},
                {"asset_adepusb_conexion", "Conexión USB", "Detecta el cable y el puerto", ""},
                {"asset_adepusb_autorizar", "Autorizar dispositivo", "Confirma la huella del equipo", "prox"},
                {"asset_adepusb_revocar", "Revocar autorizaciones", "Retira accesos anteriores", "prox"},
                {"asset_adepusb_informe", "Informe USB", "Resumen con hallazgos", ""}},
                new View.OnClickListener[]{
                v -> Ui.toast(c, "Depuración USB en este equipo: " + (adbEstado == 1 ? "ajuste global activado" : "desactivada/no consta")),
                v -> Ui.toast(c, "PRÓXIMAMENTE: falta cliente ADB dentro de la app para listar equipos autorizados"),
                v -> Ui.toast(c, dispositivosUsb(c).isEmpty() ? "Sin dispositivo OTG visible por UsbManager ahora" : dispositivosUsb(c).size() + " dispositivo(s) USB visible(s); descriptores abajo"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: huella RSA no comprobable sin cliente ADB y autorización del otro aparato"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: revoca en Ajustes del otro aparato; la app no gestiona claves ADB"),
                v -> copiar(c, textoDispositivo(c))},
                "Comprobar depuración USB  ›",
                v -> abrirSeccion(a, "Depuración USB")));
        LinearLayout filaOtgAuth = Ui.row(c);
        filaOtgAuth.setGravity(Gravity.TOP);
        LinearLayout otg = Ui.tarjeta(c,
                Ui.tv(c, "🔌 OTG", 15, Tema.texto, true),
                filaDato(c, "Dispositivo", dispositivosUsb(c).isEmpty()
                        ? "ninguno visible por UsbManager" : dispositivosUsb(c).size() + " visible(s)"),
                filaDato(c, "Modo", "Host (este equipo)"),
                filaDato(c, "Velocidad", "no comprobable sin descriptor completo"),
                filaDato(c, "Alimentación", "no comprobable aquí"));
        LinearLayout autorizacion = Ui.tarjeta(c,
                Ui.tv(c, "👆 AUTORIZACIÓN", 15, Tema.texto, true),
                Omega.proximamente(c),
                Ui.tv(c, "Huella RSA: no comprobable sin cliente ADB y sin autorización del otro aparato. "
                        + "Depuración USB en este equipo: " + (adb == 1 ? "ajuste global activado" : "desactivada/no consta") + ".",
                        12, Tema.tenue, false),
                botonProximamente(c, "↺ Revocar autorización",
                        accionProximamente(c, "Revocar autorización",
                                "Falta cliente ADB y claves de autorización gestionadas por la app; revoca en Ajustes del otro aparato.")));
        LinearLayout.LayoutParams lpO = Ui.lp(0, WRAP);
        lpO.weight = 1f;
        lpO.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        otg.setLayoutParams(lpO);
        LinearLayout.LayoutParams lpA = Ui.lp(0, WRAP);
        lpA.weight = 1f;
        lpA.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        autorizacion.setLayoutParams(lpA);
        filaOtgAuth.addView(otg);
        filaOtgAuth.addView(autorizacion);
        cabeceraCol.addView(filaOtgAuth);
        cabeceraCol.addView(tarjetaDatos(c, "IDENTIFICACIÓN", "Este dispositivo (el conectado se identifica abajo si consta)",
                "LOCAL", true, new String[][]{
                        {"Marca", valor(Build.MANUFACTURER) + " / " + valor(Build.BRAND)},
                        {"Modelo", valor(Build.MODEL)},
                        {"Firmware", valor(Build.DISPLAY) + " · Android " + valor(Build.VERSION.RELEASE)},
                        {"Build", valor(Build.ID)}}));
        LinearLayout filaId = Ui.row(c);
        filaId.addView(botonFila(c, "↻ Actualizar datos", new View.OnClickListener() {
            public void onClick(View v) { abrirSeccion(a, "Depuración USB"); }
        }));
        filaId.addView(botonFila(c, "📄 Exportar info (copiar)", new View.OnClickListener() {
            public void onClick(View v) { copiar(c, textoDispositivo(c)); }
        }));
        cabeceraCol.addView(filaId);
        cabeceraCol.addView(Omega.seccion(c, "HERRAMIENTAS ADB", "SIN ROOT", null));
        cabeceraCol.addView(modulos(c, 3, new String[][]{
                {"🔍", "Inspeccionar", "Listar paquetes, permisos y procesos", "del otro aparato", "prox"},
                {"✏", "Modificar", "Ajustar ajustes del sistema vía ADB", "del otro aparato", "prox"},
                {"-_", "Shell", "Acceso a shell remota segura", "SIN ROOT", "prox"}
        }, new View.OnClickListener[]{
                accionProximamente(c, "Inspeccionar", "Falta cliente ADB dentro de la app y autorización del otro aparato."),
                accionProximamente(c, "Modificar", "Falta cliente ADB y autorización; no se modifica ningún ajuste."),
                accionProximamente(c, "Shell ADB", "Falta cliente ADB; la terminal local sí está en Auditoría → Terminal.")}));
        cabeceraCol.addView(modulos(c, 3, new String[][]{
                {"🧠", "IA", "Asistente inteligente FreeLLMAPI", MotorService.estado, ""},
                {">_", "Terminal", "Consola local (no ADB remoto)", "$ local", ""}
        }, new View.OnClickListener[]{
                new View.OnClickListener() { public void onClick(View v) { a.irA("chat"); } },
                new View.OnClickListener() { public void onClick(View v) { abrirSeccion(a, "Terminal"); } }}));
        a.envolverViejo(cabeceraCol, 1, "Herramientas ADB", "Identificación y módulos ADB sin root", "Más  ›  Auditoría  ›  Depuración USB  ›  Herramientas");
        root.addView(Ui.scroll(c, cabeceraCol),
                new LinearLayout.LayoutParams(MATCH, 0, 1.2f));
        View usb = UsbRed.vistaUsb(a);
        root.addView(usb, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        return root;
    }

    /** 30 Depuración inalámbrica: organización alrededor de UsbRed (sin tocarlo). */
    private static View vistaDepuracionInalambrica(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        LinearLayout cabeceraCol = Ui.col(c);
        boolean vpn = false;
        String ipLocal = "no identificada";
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null && Build.VERSION.SDK_INT >= 23) {
                Network red = cm.getActiveNetwork();
                NetworkCapabilities cap = red == null ? null : cm.getNetworkCapabilities(red);
                vpn = cap != null && cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
            }
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()
                    && "no identificada".equals(ipLocal)) {
                Enumeration<InetAddress> direcciones = interfaces.nextElement().getInetAddresses();
                while (direcciones.hasMoreElements()) {
                    InetAddress ia = direcciones.nextElement();
                    if (!ia.isLoopbackAddress() && ia.getHostAddress() != null
                            && ia.getHostAddress().contains(".")) {
                        ipLocal = ia.getHostAddress();
                        break;
                    }
                }
            }
        } catch (Exception ignored) { }
        final String ipEstado = ipLocal;
        final boolean vpnEstado = vpn;
        // 036 Depuración inalámbrica clonada: 6 filas exactas + botón
        // grande sobre emparejamiento/descubrimiento mDNS reales de abajo.
        // No se afirma «Activada» ni «2 vinculados» sin cliente ADB.
        cabeceraCol.addView(cabeceraLista(a, "Depuración inalámbrica", null, new String[][]{
                {"asset_adepinal_estado", "Estado inalámbrico", "Comprueba si está activada", ""},
                {"asset_adepinal_codigo", "Vincular con código", "Empareja con código de 6 dígitos", ""},
                {"asset_adepinal_qr", "Vincular con QR", "Escanea el código del equipo", "prox"},
                {"asset_adepinal_vinculados", "Dispositivos vinculados", "Equipos con acceso por Wi-Fi", ""},
                {"asset_adepinal_direccion", "Dirección y puerto", "Datos de conexión local", ""},
                {"asset_adepinal_informe", "Informe inalámbrico", "Resumen con hallazgos", ""}},
                new View.OnClickListener[]{
                v -> Ui.toast(c, "IP este equipo: " + ipEstado + " · VPN: " + (vpnEstado ? "conectada" : "no consta") + " · depuración inalámbrica no comprobable sin descubrimiento mDNS"),
                v -> dialogoVincularCodigo(a),
                v -> Ui.toast(c, "PRÓXIMAMENTE: falta cliente ADB de emparejamiento por QR"),
                v -> dialogoVincularCodigo(a),
                v -> copiar(c, "IP este equipo: " + ipEstado + "\nPuerto: no comprobable hasta descubrir el servicio mDNS"),
                v -> abrirSeccion(a, "Hallazgos")},
                "Comprobar depuración inalámbrica  ›",
                v -> abrirSeccion(a, "Depuración inalámbrica")));
        LinearLayout emparejamiento = Ui.col(c);
        emparejamiento.addView(Ui.tv(c, "Emparejamiento", 17, Tema.texto, true));
        emparejamiento.addView(Ui.tv(c, "Código y conexión inalámbrica", 12, Tema.tenue, false));
        TextView proxEmp = Omega.proximamente(c);
        proxEmp.setGravity(Gravity.START);
        emparejamiento.addView(proxEmp);
        emparejamiento.addView(Ui.tv(c, "CÓDIGO DE EMPAREJAMIENTO", 12, Omega.CIAN, true));
        emparejamiento.addView(Ui.tv(c, "— — — — — —", 30, Tema.texto, true));
        emparejamiento.addView(Ui.tv(c, "Código de 6 dígitos: lo muestra el otro aparato al vincular; "
                + "aquí no se genera ninguno inventado. QR: aún no, falta cliente ADB de emparejamiento.",
                12, Tema.tenue, false));
        emparejamiento.addView(filaDato(c, "DIRECCIÓN IP (este equipo)", ipLocal));
        emparejamiento.addView(filaDato(c, "PUERTO", "no comprobable hasta descubrir el servicio mDNS"));
        emparejamiento.addView(filaDato(c, "RED WI-FI (SSID)", "no comprobable sin permiso de ubicación"));
        emparejamiento.addView(filaDato(c, "VPN", vpn ? "Conectada" : "no consta conectada"));
        final String datosCopiar = "IP este equipo: " + ipLocal
                + "\nPuerto: no comprobable hasta descubrir el servicio mDNS"
                + "\nVPN: " + (vpn ? "conectada" : "no consta");
        LinearLayout filaEmp = Ui.row(c);
        filaEmp.addView(botonFilaProximamente(c, "🔗 Vincular dispositivo",
                accionProximamente(c, "Vincular dispositivo",
                        "Falta cliente ADB dentro de la app y el código/QR del otro aparato; el descubrimiento mDNS de abajo sí funciona.")));
        filaEmp.addView(botonFila(c, "Copiar datos", new View.OnClickListener() {
            public void onClick(View v) { copiar(c, datosCopiar); }
        }));
        emparejamiento.addView(filaEmp);
        cabeceraCol.addView(Ui.tarjeta(c, emparejamiento));
        cabeceraCol.addView(tarjetaDatos(c, "Dispositivo detectado", "Información del dispositivo",
                "sin identificar", false, new String[][]{
                        {"MARCA", "no identificada sin descubrimiento/resolución"},
                        {"MODELO", "no identificado"},
                        {"FIRMWARE", "no comprobable"},
                        {"SISTEMA", "no comprobable"},
                        {"PARCHE DE SEGURIDAD", "no comprobable"}}));
        cabeceraCol.addView(Omega.seccion(c, "HERRAMIENTAS DE IA", null, null));
        cabeceraCol.addView(modulos(c, 3, new String[][]{
                {"📖", "IA Manual", "Guía guiada con IA", "", ""},
                {">_", "Terminal", "Comandos ADB y shell (local)", "", ""}
        }, new View.OnClickListener[]{
                new View.OnClickListener() { public void onClick(View v) { a.irA("chat"); } },
                new View.OnClickListener() { public void onClick(View v) { abrirSeccion(a, "Terminal"); } }}));
        a.envolverViejo(cabeceraCol, 1, "Emparejamiento y herramientas", "Emparejar, dispositivo detectado y módulos", "Más  ›  Auditoría  ›  Depuración inalámbrica  ›  Herramientas");
        root.addView(Ui.scroll(c, cabeceraCol),
                new LinearLayout.LayoutParams(MATCH, 0, 1.2f));
        View inalambrica = UsbRed.vistaInalambrica(a);
        root.addView(inalambrica, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        return root;
    }


    /** Vincular con código real (cliente ADB LibADB SPAKE2/TLS) desde la
     *  fila de la imagen 036: emparejar, conectar, probar shell ida/vuelta
     *  y desconectar, todo en el diálogo cristal sin filas extra. */
    private static void dialogoVincularCodigo(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        col.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
        final EditText host = Ui.input(c, "IP del otro dispositivo", false);
        host.setSingleLine(true);
        final EditText puertoPair = Ui.input(c, "Puerto de emparejamiento", false);
        puertoPair.setSingleLine(true);
        puertoPair.setInputType(InputType.TYPE_CLASS_NUMBER);
        final EditText codigo = Ui.input(c, "Código de 6 dígitos", false);
        codigo.setSingleLine(true);
        codigo.setInputType(InputType.TYPE_CLASS_NUMBER);
        final EditText puertoConn = Ui.input(c, "Puerto de conexión", false);
        puertoConn.setSingleLine(true);
        puertoConn.setInputType(InputType.TYPE_CLASS_NUMBER);
        final TextView salida = resultado(c,
                "Escribe IP, puerto y código que muestra el otro dispositivo al vincular.");
        col.addView(Ui.tv(c, "IP del otro dispositivo", 12, Tema.tenue, true));
        col.addView(host);
        col.addView(Ui.tv(c, "Puerto de emparejamiento", 12, Tema.tenue, true));
        col.addView(puertoPair);
        col.addView(Ui.tv(c, "Código de 6 dígitos", 12, Tema.tenue, true));
        col.addView(codigo);
        col.addView(Ui.tv(c, "Puerto de conexión", 12, Tema.tenue, true));
        col.addView(puertoConn);
        col.addView(boton(c, "🔗 Emparejar con código", new View.OnClickListener() {
            public void onClick(View v) {
                final String h = host.getText().toString().trim();
                final String cod = codigo.getText().toString().trim();
                final int pp = entero(puertoPair.getText().toString());
                if (h.isEmpty() || pp <= 0 || cod.length() != 6) {
                    salida.setText("Falta IP, puerto de emparejamiento o código de 6 dígitos.");
                    return;
                }
                salida.setText("Emparejando con " + h + ":" + pp + "…");
                enHilo(new Runnable() {
                    public void run() {
                        try {
                            boolean ok = AdbCliente.get(c).emparejar(h, pp, cod);
                            ponerTexto(salida, ok
                                    ? "Emparejado con " + h + " · ahora pulsa Conectar"
                                    : "Emparejamiento rechazado por " + h
                                            + " (código o puerto no válidos)");
                        } catch (Exception e) {
                            ponerTexto(salida, "Emparejamiento falló: " + e.getMessage());
                        }
                    }
                });
            }
        }));
        col.addView(boton(c, "Conectar", new View.OnClickListener() {
            public void onClick(View v) {
                final String h = host.getText().toString().trim();
                final int pc = entero(puertoConn.getText().toString());
                if (h.isEmpty() || pc <= 0) {
                    salida.setText("Falta IP o puerto de conexión.");
                    return;
                }
                salida.setText("Conectando con " + h + ":" + pc + "…");
                enHilo(new Runnable() {
                    public void run() {
                        try {
                            boolean ok = AdbCliente.get(c).conectar(h, pc);
                            ponerTexto(salida, ok
                                    ? "Conectado a " + h + ":" + pc + " · pulsa Probar"
                                    : "Conexión rechazada por " + h + ":" + pc);
                        } catch (Exception e) {
                            ponerTexto(salida, "Conexión falló: " + e.getMessage());
                        }
                    }
                });
            }
        }));
        col.addView(boton(c, "Probar ida y vuelta", new View.OnClickListener() {
            public void onClick(View v) {
                salida.setText("Probando shell en el otro dispositivo…");
                enHilo(new Runnable() {
                    public void run() {
                        try {
                            AdbCliente adb = AdbCliente.get(c);
                            if (!adb.conectado()) {
                                ponerTexto(salida, "Sin conexión: empareja y conecta primero.");
                                return;
                            }
                            String modelo = adb.shell("getprop ro.product.model");
                            String eco = adb.shell("echo freellmapi-ida-vuelta");
                            ponerTexto(salida, "Ida y vuelta OK · modelo: " + modelo
                                    + " · eco: " + eco);
                        } catch (Exception e) {
                            ponerTexto(salida, "Prueba falló: " + e.getMessage());
                        }
                    }
                });
            }
        }));
        col.addView(boton(c, "Desconectar", new View.OnClickListener() {
            public void onClick(View v) {
                enHilo(new Runnable() {
                    public void run() {
                        try {
                            AdbCliente.get(c).desconectar();
                            ponerTexto(salida, "Desconectado. Puedes volver a Conectar.");
                        } catch (Exception e) {
                            ponerTexto(salida, "Desconectar falló: " + e.getMessage());
                        }
                    }
                });
            }
        }));
        col.addView(salida);
        Ui.dialogo(c).setTitle("Vincular con código").setView(col)
                .setNegativeButton("Cerrar", null).show();
    }

    private static int entero(String texto) {
        try { return Integer.parseInt(texto.trim()); }
        catch (Exception e) { return -1; }
    }

    private static View vistaUsbUniversal(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        LinearLayout cabeceraCol = Ui.col(c);
        List<UsbDevice> dispositivos = dispositivosUsb(c);
        UsbDevice primero = dispositivos.isEmpty() ? null : dispositivos.get(0);
        // 037 Conexión USB universal clonada: hero + Detectar + rejilla
        // 3x2 exacta + filas, sobre descriptores/UsbRed reales de abajo.
        cabeceraCol.addView(tituloClon(c, "Conexión USB universal", null));
        cabeceraCol.addView(heroClon(c, "asset_ausbuni_hero", "USB universal",
                "BadUSB · Ducky · HID",
                dispositivos.isEmpty() ? "● Sin dispositivo conectado"
                        : "● " + dispositivos.size() + " dispositivo(s) visible(s)"));
        cabeceraCol.addView(botonGrandeClon(c, "Detectar dispositivos  ›",
                v -> abrirSeccion(a, "Conexión USB universal")));
        String[][] tilesUsb = {
                {"asset_ausbuni_adb", "ADB", "Depuración Android"},
                {"asset_ausbuni_fastboot", "Fastboot", "Modo bootloader"},
                {"asset_ausbuni_mtp", "MTP", "Transferencia de archivos"},
                {"asset_ausbuni_hid", "HID", "Teclado y ratón"},
                {"asset_ausbuni_badusb", "BadUSB", "Pruebas controladas"},
                {"asset_ausbuni_ducky", "Ducky", "Scripts HID"}};
        View.OnClickListener[] accUsb = {
                v -> abrirSeccion(a, "Depuración USB"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: fastboot no conectado; no se entra en bootloader ni se flashea nada"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: transferencia MTP no conectada; descriptores reales abajo"),
                v -> Ui.toast(c, "Clase HID en el descriptor real de abajo si el dispositivo la declara"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: pruebas BadUSB no ejecutadas; solo descriptores y auditoría de este dispositivo"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: scripts HID/Ducky no ejecutados desde la app")};
        boolean[] proxUsb = {false, true, true, false, true, true};
        int[] acentosUsb = {Clon.CIAN, Clon.VIOLETA, Clon.AZUL};
        for (int f = 0; f < 2; f++) {
            LinearLayout fila = a.filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                fila.addView(a.tileClon(tilesUsb[i][0], tilesUsb[i][1],
                        tilesUsb[i][2], acentosUsb[colI], false, accUsb[i],
                        196, 80, proxUsb[i]));
            }
            cabeceraCol.addView(fila);
        }
        cabeceraCol.addView(filaClonLista(c, "asset_ausbuni_permisos",
                "Permisos USB", "Lo concede Android al conectar (OTG)", false, null,
                v -> Ui.toast(c, "Permiso OTG: lo concede Android al conectar; sin permiso, descriptores parciales abajo")));
        cabeceraCol.addView(filaClonLista(c, "asset_ausbuni_autorizados",
                "Dispositivos autorizados", null, true, null,
                v -> Ui.toast(c, "PRÓXIMAMENTE: falta cliente ADB/USB host completo para listar autorizados")));
        cabeceraCol.addView(filaClonLista(c, "asset_ausbuni_registro",
                "Registro de conexión", "Descriptor real abajo", false, null,
                v -> Ui.toast(c, dispositivos.isEmpty()
                        ? "Sin descriptor: UsbManager no ve ningún dispositivo OTG ahora"
                        : "Descriptor leído de " + dispositivos.size() + " dispositivo(s); detalle abajo")));
        String nombreDisp = primero == null ? "Dispositivo no detectado"
                : (primero.getProductName() != null && primero.getProductName().length() > 0
                        ? primero.getProductName() : "Dispositivo USB sin nombre de producto");
        cabeceraCol.addView(tarjetaDatos(c, nombreDisp,
                primero == null ? "Conecta por USB el dispositivo propio o autorizado (OTG) y refresca abajo."
                        : "Fabricante: " + valor(primero.getManufacturerName()),
                primero == null ? "DESCONOCIDO" : "DETECTADO", primero != null, new String[][]{
                        {"Alimentación", "no comprobable aquí"},
                        {"Velocidad", "no comprobable sin descriptor completo"},
                        {"Permiso OTG", "lo concede Android al conectar; sin permiso, descriptores parciales"}}));
        final CheckBox auth = checkAutorizacion(c,
                "El dispositivo conectado y este equipo son míos o tengo autorización expresa.");
        cabeceraCol.addView(auth);
        final TextView salida = resultado(c, "");
        cabeceraCol.addView(boton(c, "◎  Auditar este dispositivo", new View.OnClickListener() {
            public void onClick(View v) {
                if (!exigirAutorizacion(c, auth)) return;
                salida.setText("Auditando este dispositivo…");
                enHilo(new Runnable() {
                    public void run() {
                        String informe = auditarDispositivo(c)
                                + "\nSiguiente paso: completa la conexión y la auditoría del equipo por USB "
                                + "en la vista inferior, y revisa Hallazgos al terminar.\n";
                        ponerTexto(salida, informe);
                    }
                });
            }
        }));
        cabeceraCol.addView(Ui.tv(c, "Análisis completo del dispositivo USB: la parte del equipo conectado "
                + "se hace en la vista USB inferior; «Todo auditar» revisa además este dispositivo.",
                12, Tema.tenue, false));
        cabeceraCol.addView(Ui.tarjeta(c, salida));

        // Información USB real del primer dispositivo (o no identificado)
        String vid = primero == null ? "no identificado"
                : String.format(Locale.ROOT, "%04X", primero.getVendorId());
        String pid = primero == null ? "no identificado"
                : String.format(Locale.ROOT, "%04X", primero.getProductId());
        String clase = primero == null ? "no identificada"
                : String.format(Locale.ROOT, "0x%02X / 0x%02X / 0x%02X",
                        primero.getDeviceClass(), primero.getDeviceSubclass(), primero.getDeviceProtocol());
        String interfaces = "no comprobable";
        boolean hayMemoria = false;
        boolean hayCamara = false;
        boolean hayHid = false;
        boolean hayRed = false;
        if (primero != null) {
            interfaces = primero.getInterfaceCount() + " interfaz(es)";
            for (int i = 0; i < primero.getInterfaceCount(); i++) {
                UsbInterface itf = primero.getInterface(i);
                if (itf == null) continue;
                int cl = itf.getInterfaceClass();
                if (cl == 8) hayMemoria = true;
                if (cl == 14) hayCamara = true;
                if (cl == 3) hayHid = true;
                if (cl == 2 || cl == 10) hayRed = true;
            }
            if (primero.getDeviceClass() == 8) hayMemoria = true;
            if (primero.getDeviceClass() == 14) hayCamara = true;
            if (primero.getDeviceClass() == 3) hayHid = true;
            if (primero.getDeviceClass() == 2 || primero.getDeviceClass() == 10) hayRed = true;
        }
        cabeceraCol.addView(Omega.seccion(c, "INFORMACIÓN USB", "Descriptor real", null));
        cabeceraCol.addView(tarjetaDatos(c, "Descriptor", "Datos reales de UsbManager",
                primero == null ? "sin dispositivo" : "leído", primero != null, new String[][]{
                        {"VID", vid},
                        {"PID", pid},
                        {"CLASE / SUBCLASE / PROTOCOLO", clase},
                        {"INTERFAZ", interfaces},
                        {"FABRICANTE", primero == null ? "no identificado" : valor(primero.getManufacturerName())},
                        {"PRODUCTO", primero == null ? "no identificado" : valor(primero.getProductName())},
                        {"SERIE (ENMASCARADA)", "no se lee ni se muestra el número de serie"},
                        {"PROTOCOLOS", primero == null ? "no comprobables"
                                : "clases de interfaz en la vista inferior"}}));
        cabeceraCol.addView(Omega.seccion(c, "AUDITORÍA POR CATEGORÍAS",
                dispositivos.size() + " dispositivo(s)", null));
        cabeceraCol.addView(modulos(c, 3, new String[][]{
                {"⬢", "Memoria", "Mass Storage · LUN", hayMemoria ? "✓ Detectado" : "— No detectada", ""},
                {"📷", "Cámara", "UVC · Vídeo", hayCamara ? "✓ Detectada" : "— No detectada", ""},
                {"🖱", "HID", "Teclado · Ratón", hayHid ? "⚠ Revisar" : "— No detectado", ""},
                {"🌐", "Red", "Ethernet · RNDIS", hayRed ? "✓ Detectada" : "— No detectada", ""}
        }, null));
        LinearLayout desconocido = Ui.col(c);
        desconocido.addView(filaSemaforo(c, Tema.aviso, "? Aparato desconocido",
                "Identificación y análisis de firmas: descriptores reales abajo; firma del firmware no comprobable",
                "abajo", null));
        cabeceraCol.addView(Ui.tarjeta(c, desconocido));
        cabeceraCol.addView(modulos(c, 3, new String[][]{
                {"🧠", "Búsqueda profunda IA", "Firmware, descriptores y comportamiento con LLM", "", ""},
                {"⬢", "Puertos", "Escaneo · Servicios", "en Red", ""},
                {"🐛", "CVE", "Vulnerabilidades", "GLOBAL CVE", ""}
        }, new View.OnClickListener[]{
                new View.OnClickListener() { public void onClick(View v) { a.irA("chat"); } },
                new View.OnClickListener() { public void onClick(View v) { abrirSeccion(a, "Red"); } },
                new View.OnClickListener() { public void onClick(View v) { abrirSeccion(a, "Hallazgos"); } }}));
        cabeceraCol.addView(tarjetaTexto(c, "Registro en vivo",
                dispositivos.isEmpty()
                        ? "Sin descriptor que analizar: UsbManager no ve ningún dispositivo OTG ahora mismo."
                        : "Descriptor leído de " + dispositivos.size() + " dispositivo(s); detalle completo en la vista inferior."));
        a.envolverViejo(cabeceraCol, 1, "Auditoría USB", "Dispositivo, descriptor, categorías y registro", "Más  ›  Auditoría  ›  USB universal  ›  Auditoría");
        root.addView(Ui.scroll(c, cabeceraCol),
                new LinearLayout.LayoutParams(MATCH, 0, 1.2f));
        View usb = UsbRed.vistaUsb(a);
        root.addView(usb, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        return root;
    }

    private static View vistaTerminal(final MainActivity a) {
        // Una sola Terminal con su diseño (Sesiones, módulos 3 columnas,
        // Distribución, 3. MODO + IA y consola única): sin selector de
        // modo duplicado encima.
        return Terminal.crear(a, "ia");
    }

    // ------------------------------------------------------------------
    // Hallazgos (vista)
    // ------------------------------------------------------------------

    private static View vistaHallazgos(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        // 038 Hallazgos clonada: hero informe + riesgo real + 4 conteos
        // reales + filas por severidad + Exportar/Compartir, sobre la
        // lista real de hallazgos de abajo (sin cifras de la imagen).
        int[] nCab = contarSeveridades(hallazgosGuardados());
        int totalCab = hallazgosGuardados().length();
        int riesgoCab = totalCab == 0 ? 0
                : Math.min(100, (nCab[0] * 100 + nCab[1] * 70 + nCab[2] * 40 + nCab[3] * 15) / totalCab);
        root.addView(tituloClon(c, "Hallazgos", null));
        root.addView(heroClon(c, "asset_ahall_informe", "Informe de auditoría",
                "CVSS · Reporte · " + totalCab + " hallazgo(s) guardado(s)",
                "Riesgo " + riesgoCab + " / 100 según severidades guardadas"));
        root.addView(new Omega.Barra(c, riesgoCab));
        String[][] statsHall = {
                {"asset_ahall_criticos", String.valueOf(nCab[0]), "Críticos"},
                {"asset_ahall_altos", String.valueOf(nCab[1]), "Altos"},
                {"asset_ahall_medios", String.valueOf(nCab[2]), "Medios"},
                {"asset_ahall_bajos", String.valueOf(nCab[3]), "Bajos"}};
        LinearLayout filaStats = a.filaTiles();
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            filaStats.addView(a.tileClon(statsHall[i][0], statsHall[i][1],
                    statsHall[i][2], Clon.MAGENTA, false,
                    v -> Ui.toast(c, statsHall[idx][2] + ": " + statsHall[idx][1]
                            + " guardado(s); lista y filtros abajo"),
                    150, 64, false));
        }
        root.addView(filaStats);
        root.addView(filaClonLista(c, "asset_ahall_critica",
                "Vulnerabilidad crítica", "Revisar evidencia", false, "CRÍTICO",
                v -> Ui.toast(c, nCab[0] + " crítica(s) guardada(s); evidencia abajo")));
        root.addView(filaClonLista(c, "asset_ahall_alta",
                "Configuración insegura", "Permisos y ajustes", false, "ALTO",
                v -> Ui.toast(c, nCab[1] + " alta(s) guardada(s); evidencia abajo")));
        root.addView(filaClonLista(c, "asset_ahall_media",
                "Componente expuesto", "Superficie de ataque", false, "MEDIO",
                v -> Ui.toast(c, nCab[2] + " media(s) guardada(s); evidencia abajo")));
        root.addView(filaClonLista(c, "asset_ahall_baja",
                "Buena práctica", "Recomendación", false, "BAJO",
                v -> Ui.toast(c, nCab[3] + " baja(s) guardada(s); evidencia abajo")));
        LinearLayout filaExportarHall = Ui.row(c);
        filaExportarHall.addView(botonFila(c, "Exportar informe",
                v -> copiar(c, textoInformeHallazgos())));
        filaExportarHall.addView(botonFila(c, "Compartir",
                v -> copiar(c, textoInformeHallazgos())));
        root.addView(filaExportarHall);
        final EditText buscador = Ui.input(c, "🔍  Buscar hallazgo, CVE, endpoint…", false);
        buscador.setSingleLine(true);
        root.addView(buscador);
        final TextView resumen = texto(c, resumenHallazgosCorto());
        int[] n = contarSeveridades(hallazgosGuardados());
        int total = hallazgosGuardados().length();
        LinearLayout resumenCol = Ui.col(c);
        LinearLayout filaResumen = Ui.row(c);
        filaResumen.setGravity(Gravity.TOP);
        LinearLayout colTotal = Ui.col(c);
        colTotal.addView(Ui.tv(c, String.valueOf(total), 34, Tema.texto, true));
        colTotal.addView(Ui.tv(c, "Hallazgos", 13, Tema.tenue, false));
        filaResumen.addView(colTotal, new LinearLayout.LayoutParams(0, WRAP, 1f));
        LinearLayout colSev = Ui.col(c);
        colSev.addView(filaDato(c, "● Crítica", String.valueOf(n[0])));
        colSev.addView(filaDato(c, "● Alta", String.valueOf(n[1])));
        colSev.addView(filaDato(c, "● Media", String.valueOf(n[2])));
        colSev.addView(filaDato(c, "● Baja", String.valueOf(n[3])));
        filaResumen.addView(colSev, new LinearLayout.LayoutParams(0, WRAP, 1f));
        resumenCol.addView(filaResumen);
        resumenCol.addView(new Omega.Barra(c, total == 0 ? 0
                : Math.min(100, (n[0] * 100 + n[1] * 70 + n[2] * 40 + n[3] * 15) / total)));
        resumenCol.addView(resumen);
        root.addView(Ui.tarjeta(c, resumenCol));
        root.addView(tenue(c, "Semáforo GLOBAL CVE: rojo = confirmado crítico/KEV, naranja = confirmado alto, amarillo = potencial, verde = no afectado/corregido, gris = sin información. Cada hallazgo guarda evidencia y corrección."));

        final String[] filtro = new String[]{"Todas"};
        final LinearLayout lista = Ui.col(c);
        final Runnable refrescar = new Runnable() {
            public void run() {
                llenarHallazgos(a, lista, filtro[0], buscador.getText().toString());
            }
        };
        String[] filtros = {"Todas " + total, "● Críticas " + n[0], "● Altas " + n[1],
                "● Medias " + n[2], "● Bajas " + n[3]};
        final String[] claves = {"Todas", "Crítica", "Alta", "Media", "Baja"};
        View.OnClickListener[] listeners = new View.OnClickListener[filtros.length];
        for (int i = 0; i < filtros.length; i++) {
            final String clave = claves[i];
            listeners[i] = new View.OnClickListener() {
                public void onClick(View v) { filtro[0] = clave; refrescar.run(); }
            };
        }
        root.addView(chipsFiltro(c, filtros, listeners));
        root.addView(tarjetaDatos(c, "Semáforo", "Rangos CVSS de referencia (no se asigna CVSS sin fuente)",
                "sin CVSS inventado", false, new String[][]{
                        {"● Crítica", "9.0 – 10.0"},
                        {"● Alta", "7.0 – 8.9"},
                        {"● Media", "4.0 – 6.9"},
                        {"● Baja", "0.1 – 3.9"}}));
        buscador.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { }
            public void afterTextChanged(Editable s) { refrescar.run(); }
        });
        final TextView informe = resultado(c, "");
        root.addView(boton(c, "Copiar informe de hallazgos", new View.OnClickListener() {
            public void onClick(View v) { copiar(c, textoInformeHallazgos()); }
        }));
        root.addView(boton(c, "Borrar todos los hallazgos", new View.OnClickListener() {
            public void onClick(View v) {
                confirmar(c, "Borrar hallazgos",
                        "Se borrarán todos los hallazgos guardados (" + hallazgosGuardados().length()
                                + "). Esta acción no se puede deshacer.",
                        new Runnable() {
                            public void run() {
                                synchronized (LOCK_HALLAZGOS) {
                                    Prefs.putArr(Prefs.K_HALLAZGOS, new JSONArray());
                                }
                                resumen.setText(resumenHallazgosCorto());
                                refrescar.run();
                                Ui.toast(c, "Hallazgos borrados.");
                            }
                        });
            }
        }));
        root.addView(lista);
        root.addView(informe);
        refrescar.run();
        return a.envolverViejo(root, 9, "Detalle de hallazgos", "Buscar, filtrar, semáforo CVE, lista e informe", "Más  ›  Auditoría  ›  Hallazgos  ›  Detalle");
    }

    private static void llenarHallazgos(final MainActivity a, LinearLayout lista,
                                        String filtro, String consulta) {
        final Context c = a.ctx();
        lista.removeAllViews();
        JSONArray arr = hallazgosGuardados();
        String q = normalizarBusqueda(consulta);
        int mostrados = 0;
        for (int i = arr.length() - 1; i >= 0; i--) {
            final JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String severidad = normalizarSeveridad(o.optString("severidad"));
            if (!"Todas".equals(filtro) && !filtro.equals(severidad)) continue;
            String textoBusqueda = normalizarBusqueda(o.optString("titulo") + " "
                    + o.optString("evidencia") + " " + o.optString("origen"));
            if (q.length() > 0 && !textoBusqueda.contains(q)) continue;
            mostrados++;
            int color = colorSeveridad(severidad);
            LinearLayout col = Ui.col(c);
            LinearLayout cab = Ui.row(c);
            cab.setGravity(Gravity.TOP);
            cab.addView(Omega.icono(c, "🛡", Omega.MAGENTA, 42));
            LinearLayout textos = Ui.col(c);
            textos.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0);
            textos.addView(Ui.tv(c, o.optString("titulo"), 15, Tema.texto, true));
            textos.addView(Ui.tv(c, "● " + o.optString("origen") + " · " + o.optString("fecha"),
                    12, Tema.tenue, false));
            cab.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
            LinearLayout colSev = Ui.col(c);
            colSev.addView(Ui.tv(c, severidad.toUpperCase(Locale.ROOT), 13, color, true));
            final String[] evalCve = CveDb.get(c).evaluacion(CveDb.sha256(
                    o.optString("titulo") + "|" + o.optString("evidencia") + "|" + o.optString("origen")));
            String cvssTxt = "CVSS: sin asignar";
            if (evalCve != null && evalCve[3] != null && !evalCve[3].isEmpty()) {
                CveCore.Vulnerabilidad vc = CveDb.get(c).buscar(evalCve[3]);
                if (vc != null && vc.cvss >= 0) cvssTxt = String.format(Locale.US, "CVSS %.1f", vc.cvss);
            }
            colSev.addView(Ui.tv(c, cvssTxt, 11, Tema.tenue, false));
            cab.addView(colSev);
            col.addView(cab);
            Matcher cve = Pattern.compile("CVE-\\d{4}-\\d+").matcher(
                    o.optString("titulo") + " " + o.optString("evidencia"));
            boolean hayCve = cve.find();
            String lineaCve;
            int colorCve = Omega.CIAN;
            if (evalCve != null) {
                try { colorCve = CveCore.colorSemaforo(CveCore.Semaforo.valueOf(evalCve[0])); }
                catch (Exception ignored) { }
                lineaCve = "● Semáforo " + evalCve[0] + " · " + evalCve[1]
                        + (evalCve[3] != null && !evalCve[3].isEmpty() ? " · " + evalCve[3] : " · sin CVE correlacionado");
            } else {
                lineaCve = hayCve ? "● Semáforo GRIS · UNKNOWN · " + cve.group() + " (sincroniza CVE)"
                        : "● Semáforo GRIS · UNKNOWN · sin CVE correlacionado (sincroniza CVE)";
                colorCve = CveCore.colorSemaforo(CveCore.Semaforo.GRIS);
            }
            col.addView(Ui.tv(c, lineaCve, 12, colorCve, true));
            col.addView(Ui.tv(c, "EVIDENCIA", 11, Omega.CIAN, true));
            TextView evidencia = Ui.tv(c, o.optString("evidencia"), 13, Tema.tenue, false);
            evidencia.setTypeface(Typeface.MONOSPACE);
            evidencia.setTextIsSelectable(true);
            col.addView(evidencia);
            col.addView(Ui.tv(c, "🔧 CORRECCIÓN", 11, Omega.CIAN, true));
            col.addView(Ui.tv(c, o.optString("correccion"), 13, Tema.texto, false));
            LinearLayout filaBotones = Ui.row(c);
            filaBotones.addView(botonFila(c, "Ver detalle →", new View.OnClickListener() {
                public void onClick(View v) {
                    String detalleCve = evalCve != null && evalCve[2] != null
                            ? "\n\nGLOBAL CVE:\n" + evalCve[2]
                            : "\n\nGLOBAL CVE: aún sin evaluar; pulsa Sincronizar CVE en la tarjeta Vulnerabilidades CVE.";
                    confirmar(c, o.optString("titulo"),
                            "Severidad: " + normalizarSeveridad(o.optString("severidad"))
                                    + "\nFecha: " + o.optString("fecha")
                                    + "\nOrigen: " + o.optString("origen")
                                    + "\n\nEvidencia:\n" + o.optString("evidencia")
                                    + "\n\nCorrección:\n" + o.optString("correccion")
                                    + detalleCve,
                            new Runnable() {
                                public void run() {
                                    copiar(c, o.optString("titulo") + "\n"
                                            + o.optString("evidencia") + "\n"
                                            + o.optString("correccion"));
                                }
                            });
                }
            }));
            filaBotones.addView(botonFila(c, "↻ Re-test", new View.OnClickListener() {
                public void onClick(View v) {
                    String origen = normalizarBusqueda(o.optString("origen"));
                    if (origen.contains("web")) abrirSeccion(a, "Web/API");
                    else if (origen.contains("red")) abrirSeccion(a, "Red");
                    else if (origen.contains("android")) abrirSeccion(a, "Android");
                    else if (origen.contains("ios") || origen.contains("iphone")) abrirSeccion(a, "iPhone/iOS");
                    else if (origen.contains("linux")) abrirSeccion(a, "Linux");
                    else if (origen.contains("windows")) abrirSeccion(a, "Windows EXE");
                    else if (origen.contains("codigo")) abrirSeccion(a, "Código");
                    else if (origen.contains("nube")) abrirSeccion(a, "Nube/IoT");
                    else Ui.toast(c, "Repite la auditoría de origen «" + o.optString("origen")
                            + "» para re-comprobar; no se re-ejecuta automáticamente.");
                }
            }));
            col.addView(filaBotones);
            LinearLayout tarjeta = Ui.tarjeta(c, col);
            LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
            lp.setMargins(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
            tarjeta.setLayoutParams(lp);
            lista.addView(tarjeta);
        }
        if (mostrados == 0) {
            lista.addView(tarjetaTexto(c, "Sin hallazgos",
                    "Todavía no hay hallazgos" + ("Todas".equals(filtro) ? "." : " de severidad " + filtro + ".")
                            + (q.length() > 0 ? " Ninguno coincide con «" + consulta + "»." : "")
                            + " Ejecuta una auditoría de Android, Red, Web/API o archivos y lo que se encuentre quedará aquí."));
        }
    }

    private static String textoInformeHallazgos() {
        JSONArray arr = hallazgosGuardados();
        int[] n = contarSeveridades(arr);
        StringBuilder sb = new StringBuilder();
        sb.append("INFORME DE HALLAZGOS — FreeLLMAPI Auditoría\n");
        sb.append("Generado: ").append(fechaAhora()).append('\n');
        sb.append("Total: ").append(arr.length())
                .append(" · Crítica ").append(n[0])
                .append(" · Alta ").append(n[1])
                .append(" · Media ").append(n[2])
                .append(" · Baja ").append(n[3]).append("\n\n");
        for (int i = arr.length() - 1; i >= 0; i--) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            sb.append('[').append(normalizarSeveridad(o.optString("severidad")).toUpperCase(Locale.ROOT))
                    .append("] ").append(o.optString("titulo")).append('\n');
            sb.append("  Fecha: ").append(o.optString("fecha"))
                    .append(" · Origen: ").append(o.optString("origen")).append('\n');
            sb.append("  Evidencia: ").append(o.optString("evidencia")).append('\n');
            sb.append("  Corrección: ").append(o.optString("correccion")).append("\n\n");
        }
        sb.append("Nota: GLOBAL CVE (OSV/NVD/KEV/EPSS/GitHub/CIRCL/EUVD + caché offline); cada hallazgo se basa en la evidencia indicada.\n");
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Plan
    // ------------------------------------------------------------------

    private static View vistaPlan(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        // 039 Plan clonada: hero Metodología + progreso real (planes
        // guardados) + 5 pasos exactos + Crear plan/Plantillas, sobre
        // el generador real de abajo (sin «1 de 5 · 20%» inventado).
        int planesCab = 0;
        try {
            JSONArray arrPlanesCab = Prefs.getArr(Prefs.K_PLANES);
            planesCab = arrPlanesCab == null ? 0 : arrPlanesCab.length();
        } catch (Exception ignored) { }
        final int planesGuardados = planesCab;
        root.addView(tituloClon(c, "Plan", null));
        root.addView(heroClon(c, "asset_aplan_metodologia", "Metodología",
                "Plan paso a paso",
                planesGuardados == 0 ? "Sin plan generado todavía"
                        : planesGuardados + " plan(es) guardado(s) en la app"));
        root.addView(new Omega.Barra(c, planesGuardados == 0 ? 0 : 20));
        root.addView(tenue(c, "Progreso del plan: " + (planesGuardados == 0
                ? "0 de 5 · 0% (sin plan generado; completa Alcance abajo)"
                : "1 de 5 · 20% (plan generado y guardado)")));
        String[][] pasosCab = {
                {"asset_aplan_alcance", "1 · Alcance", "Objetivos y límites"},
                {"asset_aplan_reconocimiento", "2 · Reconocimiento", "Información del objetivo"},
                {"asset_aplan_escaneo", "3 · Escaneo", "Puertos y servicios"},
                {"asset_aplan_analisis", "4 · Análisis", "Vulnerabilidades"},
                {"asset_aplan_informe", "5 · Informe", "Hallazgos y recomendaciones"}};
        String[] estadosCab = planesGuardados == 0
                ? new String[]{"En curso", "Pendiente", "Pendiente", "Pendiente", "Pendiente"}
                : new String[]{"Listo", "En curso", "Pendiente", "Pendiente", "Pendiente"};
        String[] destinosCab = {"Plan", "Android", "Red", "Hallazgos", "Hallazgos"};
        for (int i = 0; i < pasosCab.length; i++) {
            final String destino = destinosCab[i];
            root.addView(filaClonLista(c, pasosCab[i][0], pasosCab[i][1],
                    pasosCab[i][2], false, estadosCab[i],
                    v -> abrirSeccion(a, destino)));
        }
        LinearLayout filaCrearPlan = Ui.row(c);
        filaCrearPlan.addView(botonFila(c, "+ Crear plan",
                v -> Ui.toast(c, "Completa objetivo, autorización y alcance abajo y pulsa GENERAR PLAN")));
        filaCrearPlan.addView(botonFilaProximamente(c, "Plantillas",
                accionProximamente(c, "Plantillas",
                        "Falta catálogo de plantillas de plan; el generador de abajo sí crea planes copiables.")));
        root.addView(filaCrearPlan);
        root.addView(estadisticas(c, new String[][]{
                {"7", "Secciones"},
                {"IA", "Asistente en el chat"},
                {"PDF", "Exportable: PRÓXIMAMENTE"}}));
        root.addView(tenue(c, "Genera un plan copiable. Exige objetivo y autorización; sin eso no se genera. "
                + "Exportar a PDF aún no: el plan se copia como texto."));

        final EditText objetivo = Ui.input(c, "Objetivo (obligatorio): equipo, red, URL o app propia/autorizada", false);
        final EditText alcance = Ui.input(c, "Alcance: qué entra y qué queda fuera", false);
        final EditText tipo = Ui.input(c, "Tipo: Android / Red / Web-API / iOS / Código / Nube-IoT", false);
        final EditText ventana = Ui.input(c, "Ventana de tiempo y límites (opcional)", false);
        final CheckBox auth = checkAutorizacion(c,
                "Tengo autorización del propietario: acceso legal al sistema y a los datos.");
        final CheckBox aceptaAlcance = checkAutorizacion(c,
                "Acepto el alcance definido: límites, entorno y profundidad del análisis.");
        final CheckBox confirmacion = checkAutorizacion(c,
                "He revisado la información y autorizo generar el plan de auditoría.");
        final CheckBox herrEscaner = Ui.check(c, "Escáner de vulnerabilidades (puertos, dependencias)", true);
        final CheckBox herrCodigo = Ui.check(c, "Análisis de código (buenas prácticas y riesgos)", true);
        final CheckBox herrRendimiento = Ui.check(c, "Pruebas de rendimiento (carga, latencia, endpoints)", false);
        final CheckBox herrLogs = Ui.check(c, "Revisión de logs (accesos, errores y actividad)", true);
        final TextView salida = resultado(c, "Sin plan generado todavía.");

        // 01 Objetivo
        LinearLayout paso1 = Ui.col(c);
        paso1.addView(Ui.tv(c, "01  Objetivo  ◎", 17, Tema.texto, true));
        paso1.addView(objetivo);
        paso1.addView(chipsFiltro(c, new String[]{"🛡 Seguridad de la API", "📈 Rendimiento y costos", "📄 Cumplimiento"},
                new View.OnClickListener[]{
                        new View.OnClickListener() { public void onClick(View v) {
                            tipo.setText("Web/API");
                            if (objetivo.getText().toString().trim().length() == 0) {
                                objetivo.setText("Auditar la seguridad de la API propia/autorizada: ");
                            }
                        } },
                        new View.OnClickListener() { public void onClick(View v) {
                            herrRendimiento.setChecked(true);
                            Ui.toast(c, "Rendimiento: se incluirá en Herramientas del plan.");
                        } },
                        new View.OnClickListener() { public void onClick(View v) {
                            alcance.setText("Cumplimiento: " + alcance.getText().toString());
                        } }}));
        root.addView(Ui.tarjeta(c, paso1));

        // 02 Autorización
        LinearLayout paso2 = Ui.col(c);
        paso2.addView(Ui.tv(c, "02  Autorización  🔑", 17, Tema.texto, true));
        paso2.addView(Ui.tv(c, "Confirmo que tengo permiso para realizar esta auditoría.", 13, Tema.tenue, false));
        paso2.addView(auth);
        paso2.addView(aceptaAlcance);
        paso2.addView(Ui.tv(c, "🛡 Sin autorización no se podrá generar el plan.", 13, Tema.exito, true));
        root.addView(Ui.tarjeta(c, paso2));

        // 03 Alcance
        LinearLayout paso3 = Ui.col(c);
        paso3.addView(Ui.tv(c, "03  Alcance  ◎", 17, Tema.texto, true));
        paso3.addView(alcance);
        paso3.addView(tipo);
        String[] alcances = {"✓ API / Backend", "Frontend / App", "Infraestructura", "Base de datos"};
        final String[] tiposAlcance = {"Web/API", "Android", "Red", "Nube/IoT"};
        View.OnClickListener[] listenersAlcance = new View.OnClickListener[alcances.length];
        for (int i = 0; i < alcances.length; i++) {
            final String t = tiposAlcance[i];
            listenersAlcance[i] = new View.OnClickListener() {
                public void onClick(View v) { tipo.setText(t); }
            };
        }
        paso3.addView(chipsFiltro(c, alcances, listenersAlcance));
        paso3.addView(Ui.tv(c, "Entorno:", 13, Tema.tenue, false));
        String[] entornos = {"Producción", "Staging", "Local"};
        View.OnClickListener[] listenersEntorno = new View.OnClickListener[entornos.length];
        for (int i = 0; i < entornos.length; i++) {
            final String entorno = entornos[i];
            listenersEntorno[i] = new View.OnClickListener() {
                public void onClick(View v) {
                    ventana.setText("Entorno: " + entorno + ". " + ventana.getText().toString());
                }
            };
        }
        paso3.addView(chipsFiltro(c, entornos, listenersEntorno));
        paso3.addView(ventana);
        root.addView(Ui.tarjeta(c, paso3));

        // 04 Herramientas
        LinearLayout paso4 = Ui.col(c);
        paso4.addView(Ui.tv(c, "04  Herramientas  🔧", 17, Tema.texto, true));
        paso4.addView(herrEscaner);
        paso4.addView(herrCodigo);
        paso4.addView(herrRendimiento);
        paso4.addView(herrLogs);
        root.addView(Ui.tarjeta(c, paso4));

        // 05 Pasos del plan
        LinearLayout paso5 = Ui.col(c);
        paso5.addView(Ui.tv(c, "05  Pasos del plan", 17, Tema.texto, true));
        paso5.addView(Ui.tv(c, "Se generarán automáticamente", 12, Tema.tenue, false));
        String[][] pasosPlan = {
                {"1", "Recolección de información", "Inventario y mapa del sistema"},
                {"2", "Análisis y evaluación", "Detectar hallazgos y riesgos"},
                {"3", "Priorización", "Impacto vs. esfuerzo"},
                {"4", "Informe y recomendaciones", "Acciones y próximos pasos"}};
        for (String[] paso : pasosPlan) {
            paso5.addView(filaSemaforo(c, Omega.VIOLETA, paso[0] + ". " + paso[1], paso[2], "›", null));
        }
        root.addView(Ui.tarjeta(c, paso5));

        // 06 Riesgos
        LinearLayout paso6 = Ui.col(c);
        paso6.addView(Ui.tv(c, "06  Riesgos  ⚠", 17, Tema.texto, true));
        paso6.addView(filaSemaforo(c, colorSeveridad("Alta"), "Accesos no autorizados", "", "ALTO", null));
        paso6.addView(filaSemaforo(c, colorSeveridad("Media"), "Filtración de datos", "", "MEDIO", null));
        paso6.addView(filaSemaforo(c, Omega.CIAN, "Caída del servicio", "", "BAJO", null));
        paso6.addView(Ui.tv(c, "🛡 El plan incluirá medidas de mitigación.", 13, Tema.tenue, false));
        root.addView(Ui.tarjeta(c, paso6));

        // 07 Confirmación + generar
        LinearLayout paso7 = Ui.col(c);
        paso7.addView(Ui.tv(c, "07  Confirmación  ✓", 17, Tema.texto, true));
        paso7.addView(confirmacion);
        paso7.addView(Ui.tv(c, "🔒 Datos en la app   👁 Uso responsable   ◷ Sin cambios en producción",
                12, Tema.tenue, false));
        root.addView(Ui.tarjeta(c, paso7));

        root.addView(boton(c, "✦  GENERAR PLAN  →", new View.OnClickListener() {
            public void onClick(View v) {
                String obj = objetivo.getText().toString().trim();
                if (obj.length() == 0) {
                    Ui.toast(c, "El objetivo es obligatorio.");
                    return;
                }
                if (!exigirAutorizacion(c, auth)) return;
                if (!aceptaAlcance.isChecked()) {
                    Ui.toast(c, "Acepta el alcance definido (paso 02) para generar el plan.");
                    return;
                }
                if (!confirmacion.isChecked()) {
                    Ui.toast(c, "Confirma en el paso 07 que has revisado la información.");
                    return;
                }
                List<String> herramientas = new ArrayList<String>();
                if (herrEscaner.isChecked()) herramientas.add("escáner de vulnerabilidades");
                if (herrCodigo.isChecked()) herramientas.add("análisis de código");
                if (herrRendimiento.isChecked()) herramientas.add("pruebas de rendimiento");
                if (herrLogs.isChecked()) herramientas.add("revisión de logs");
                String plan = generarPlan(obj,
                        alcance.getText().toString().trim(),
                        tipo.getText().toString().trim(),
                        ventana.getText().toString().trim())
                        + "\nHerramientas elegidas: "
                        + (herramientas.isEmpty() ? "ninguna marcada" : unir(herramientas, ", "))
                        + ".\nRiesgos a mitigar: accesos no autorizados (alto), filtración de datos (medio), caída del servicio (bajo).\n";
                salida.setText(plan);
                guardarPlan(obj, plan);
            }
        }));
        root.addView(tenue(c, "Al generar, FreeLLMAPI creará un plan detallado y copiable (PDF: PRÓXIMAMENTE, falta generador PDF)."));
        root.addView(Ui.tarjeta(c, salida));
        root.addView(botonCopiar(c, salida, "Copiar plan"));
        return a.envolverViejo(root, 10, "Crear plan", "Objetivo, autorización, pasos, generar y copiar", "Más  ›  Auditoría  ›  Plan  ›  Crear");
    }

    private static String generarPlan(String objetivo, String alcance, String tipo, String ventana) {
        StringBuilder sb = new StringBuilder();
        sb.append("PLAN DE AUDITORÍA — FreeLLMAPI\n");
        sb.append("Fecha: ").append(fechaAhora()).append('\n');
        sb.append("Objetivo: ").append(objetivo).append('\n');
        sb.append("Tipo: ").append(tipo.length() == 0 ? "general" : tipo).append('\n');
        sb.append("Alcance: ").append(alcance.length() == 0
                ? "solo el objetivo indicado; todo lo demás queda fuera" : alcance).append('\n');
        sb.append("Ventana/límites: ").append(ventana.length() == 0
                ? "sin ventana indicada; trabajar sin interrumpir el servicio" : ventana).append('\n');
        sb.append("Autorización: confirmada por el usuario en la app antes de generar el plan.\n\n");

        sb.append("1. Alcance\n");
        sb.append("   - Confirmar propietario/autorización, objetivo exacto y exclusiones.\n");
        sb.append("   - Acordar ventana, contactos y qué hacer si algo falla.\n");
        sb.append("   - Copia de seguridad previa si se tocará un dispositivo.\n\n");

        sb.append("2. Descubrimiento\n");
        sb.append("   - Android: identificación del dispositivo y lista de aplicaciones.\n");
        sb.append("   - Red: IP local, puerta de enlace y resolución del objetivo autorizado.\n");
        sb.append("   - Web/API: URL, tecnología visible y certificado TLS.\n");
        sb.append("   - Archivos: inventario con SHA-256 antes de analizar.\n\n");

        sb.append("3. Escaneo\n");
        sb.append("   - Red: puertos TCP del objetivo con tabla Puerto|Estado|Servicio|Versión/banner.\n");
        sb.append("   - Web/API: petición real, cabeceras de seguridad, cookies y CORS.\n");
        sb.append("   - Android: permisos peligrosos, accesibilidad, notificaciones y administradores.\n");
        sb.append("   - APK/IPA/código/nube: hash, entradas, secretos enmascarados y dependencias.\n\n");

        sb.append("4. Análisis\n");
        sb.append("   - Identificar producto y versión solo con evidencia (banner, cabecera, manifiesto).\n");
        sb.append("   - CVE: GLOBAL CVE con evidencia; sin evidencia UNKNOWN; no inventar CVE.\n");
        sb.append("   - Priorizar por severidad: crítica, alta, media, baja.\n\n");

        sb.append("5. Validación\n");
        sb.append("   - Repetir la comprobación que generó cada hallazgo y guardar la evidencia.\n");
        sb.append("   - Descartar falsos positivos antes de recomendar cambios.\n");
        sb.append("   - No ejecutar root, flasheo, jailbreak ni explotación desde esta app.\n\n");

        sb.append("6. Informe\n");
        sb.append("   - Revisar Hallazgos: severidad, evidencia y corrección de cada punto.\n");
        sb.append("   - Copiar el informe y acordar responsables y fechas de corrección.\n");
        sb.append("   - Re-auditar tras corregir y cerrar los hallazgos resueltos.\n\n");

        sb.append("Reglas: solo objetivos propios/autorizados; secretos siempre enmascarados; ");
        sb.append("ningún dato inventado; lo no comprobable se dice como tal.\n");
        return sb.toString();
    }

    private static void guardarPlan(String objetivo, String plan) {
        try {
            JSONArray arr = Prefs.getArr(Prefs.K_PLANES);
            if (arr == null) arr = new JSONArray();
            JSONObject o = new JSONObject();
            o.put("fecha", fechaAhora());
            o.put("objetivo", objetivo);
            o.put("plan", truncar(plan, 20000));
            arr.put(o);
            if (arr.length() > 50) {
                JSONArray recortado = new JSONArray();
                for (int i = arr.length() - 50; i < arr.length(); i++) recortado.put(arr.opt(i));
                arr = recortado;
            }
            Prefs.putArr(Prefs.K_PLANES, arr);
        } catch (Exception ignored) { }
    }

    // ------------------------------------------------------------------
    // Flujo
    // ------------------------------------------------------------------

    private static View vistaFlujo(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout root = Ui.col(c);
        // 040 Flujo clonada: hero Automatización con 5 nodos exactos +
        // 2x2 + Ejecutar ahora + Automatización, sobre el progreso por
        // evidencia real de abajo. Programar/Editar/automatizar sin
        // motor de reglas: PRÓXIMAMENTE rojo con motivo.
        root.addView(tituloClon(c, "Flujo", null));
        root.addView(heroClon(c, "asset_aflujo_inicio", "Automatización",
                "Flujo de auditoría · 5 nodos",
                "Motor " + MotorService.estado));
        String[][] nodosCab = {
                {"asset_aflujo_inicio", "Inicio", "Punto de partida", "Plan"},
                {"asset_aflujo_escaneo", "Escaneo", "Red · Web · Sistemas", "Red"},
                {"asset_aflujo_analisis", "Análisis", "Vulnerabilidades · IA", "Hallazgos"},
                {"asset_aflujo_hallazgos", "Hallazgos", "CVSS · Evidencia", "Hallazgos"},
                {"asset_aflujo_informe", "Informe", "Reporte final", "Hallazgos"}};
        for (String[] nodo : nodosCab) {
            final String destino = nodo[3];
            root.addView(filaClonLista(c, nodo[0], nodo[1], nodo[2], false, null,
                    v -> abrirSeccion(a, destino)));
        }
        String[][] tilesFlujo = {
                {"asset_aflujo_ejecutar", "Ejecutar flujo", "Inicia ahora"},
                {"asset_aflujo_programar", "Programar", "Horario y repetición"},
                {"asset_aflujo_historial", "Historial", "Ejecuciones recientes"},
                {"asset_aflujo_editar", "Editar nodos", "Añadir · Reordenar"}};
        View.OnClickListener[] accFlujo = {
                v -> abrirSeccion(a, "Plan"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: falta programador de ejecuciones; cada escaneo se lanza en su pantalla"),
                v -> abrirSeccion(a, "Hallazgos"),
                v -> Ui.toast(c, "PRÓXIMAMENTE: editor de nodos no conectado; el flujo de 7 fases de abajo sí guía por evidencia")};
        boolean[] proxFlujo = {false, true, false, true};
        for (int f = 0; f < 2; f++) {
            LinearLayout fila = Ui.row(c);
            for (int colI = 0; colI < 2; colI++) {
                int i = f * 2 + colI;
                LinearLayout celda = Ui.col(c);
                celda.addView(filaClonLista(c, tilesFlujo[i][0], tilesFlujo[i][1],
                        tilesFlujo[i][2], proxFlujo[i], null, accFlujo[i]));
                fila.addView(celda, new LinearLayout.LayoutParams(0, WRAP, 1f));
            }
            root.addView(fila);
        }
        root.addView(botonGrandeClon(c, "▶  Ejecutar ahora  ›",
                v -> abrirSeccion(a, "Plan")));
        root.addView(filaClonLista(c, "asset_aflujo_automatizacion",
                "Automatización", "Ejecutar según reglas", true, null,
                v -> Ui.toast(c, "PRÓXIMAMENTE: sin motor de reglas no se automatiza ni se afirma «Activada»")));

        int planes = 0;
        try {
            JSONArray arrPlanes = Prefs.getArr(Prefs.K_PLANES);
            planes = arrPlanes == null ? 0 : arrPlanes.length();
        } catch (Exception ignored) { }
        boolean hayPlan = planes > 0;
        boolean hayAndroid = !hallazgosDeOrigen("Android").isEmpty();
        boolean hayRedWeb = !hallazgosDeOrigen("Red").isEmpty()
                || !hallazgosDeOrigen("Web/API").isEmpty();
        boolean hayArchivos = !hallazgosDeOrigen("Código").isEmpty()
                || !hallazgosDeOrigen("Linux").isEmpty()
                || !hallazgosDeOrigen("Windows EXE").isEmpty()
                || !hallazgosDeOrigen("Nube/IoT").isEmpty();
        int totalHallazgos = hallazgosGuardados().length();
        // Progreso real: fases con evidencia guardada, sin porcentajes inventados.
        boolean[] completadas = new boolean[]{
                hayPlan, hayAndroid, hayRedWeb, hayRedWeb || hayArchivos,
                hayArchivos, totalHallazgos > 0, totalHallazgos > 0};
        int numCompletadas = 0;
        for (boolean b : completadas) if (b) numCompletadas++;
        int pct = numCompletadas * 100 / 7;

        LinearLayout progreso = Ui.col(c);
        LinearLayout filaProgreso = Ui.row(c);
        filaProgreso.setGravity(Gravity.TOP);
        Omega.Medidor medidor = new Omega.Medidor(c, pct, "COMPLETADO", "de 7 fases");
        medidor.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 120), Ui.dp(c, 120)));
        filaProgreso.addView(medidor);
        LinearLayout textosProgreso = Ui.col(c);
        textosProgreso.setPadding(Ui.dp(c, 12), 0, 0, 0);
        textosProgreso.addView(Ui.tv(c, "Progreso según evidencia guardada", 16, Tema.texto, true));
        textosProgreso.addView(Ui.tv(c, numCompletadas == 0
                ? "Sin fases con evidencia todavía: empieza por Alcance y autorización."
                : numCompletadas + " de 7 fases con plan/hallazgos guardados en la app.",
                13, Tema.tenue, false));
        textosProgreso.addView(new Omega.Barra(c, pct));
        textosProgreso.addView(Ui.tv(c, "0        25        50        75        100", 11, Tema.tenue, false));
        filaProgreso.addView(textosProgreso, new LinearLayout.LayoutParams(0, WRAP, 1f));
        progreso.addView(filaProgreso);
        progreso.addView(estadisticas(c, new String[][]{
                {"7", "Fases totales"},
                {String.valueOf(totalHallazgos), "Hallazgos"},
                {"—", "Tiempo: no medido"}}));
        root.addView(Ui.tarjeta(c, progreso));

        String[][] pasos = {
                {"01", "Alcance y autorización", "Límites y permisos definidos", "Plan"},
                {"02", "Identificación", "Activos y endpoints verificados", "Android"},
                {"03", "Descubrimiento", "Servicios y modelos localizados", "Red"},
                {"04", "Escaneo", "Analizando vulnerabilidades con evidencia", "Web/API"},
                {"05", "Análisis", "Clasificación de riesgos y severidad", "Código"},
                {"06", "Validación", "Verificación de hallazgos", "Terminal"},
                {"07", "Informe", "Generación del reporte final", "Hallazgos"}
        };
        int primeraPendiente = -1;
        for (int i = 0; i < completadas.length; i++) {
            if (!completadas[i]) { primeraPendiente = i; break; }
        }
        for (int i = 0; i < pasos.length; i++) {
            final String destino = pasos[i][3];
            String estadoPaso = completadas[i] ? "✓ Completado"
                    : i == primeraPendiente ? "◉ En curso" : "◷ Pendiente";
            int colorEstado = completadas[i] ? Tema.exito
                    : i == primeraPendiente ? Omega.VIOLETA : Tema.tenue;
            LinearLayout col = Ui.col(c);
            LinearLayout fila = Ui.row(c);
            fila.setGravity(Gravity.TOP);
            fila.addView(Omega.icono(c, completadas[i] ? "✓" : String.valueOf(i + 1),
                    completadas[i] ? Omega.CIAN : Omega.VIOLETA, 48));
            LinearLayout textos = Ui.col(c);
            textos.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0);
            textos.addView(Ui.tv(c, pasos[i][0], 12, Omega.CIAN, true));
            textos.addView(Ui.tv(c, pasos[i][1], 16, Tema.texto, true));
            textos.addView(Ui.tv(c, pasos[i][2], 13, Tema.tenue, false));
            fila.addView(textos, new LinearLayout.LayoutParams(0, WRAP, 1f));
            fila.addView(Ui.tv(c, estadoPaso, 13, colorEstado, true));
            col.addView(fila);
            if (i == primeraPendiente) col.addView(new Omega.Barra(c, pct));
            col.addView(boton(c, "Ir a " + destino, new View.OnClickListener() {
                public void onClick(View v) { abrirSeccion(a, destino); }
            }));
            LinearLayout tarjeta = Ui.tarjeta(c, col);
            LinearLayout.LayoutParams lp = Ui.lp(MATCH, WRAP);
            lp.setMargins(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
            tarjeta.setLayoutParams(lp);
            root.addView(tarjeta);
            if (i < pasos.length - 1) {
                TextView flecha = Ui.tv(c, "↓", 18, Tema.acento, true);
                flecha.setGravity(Gravity.CENTER);
                root.addView(flecha);
            }
        }

        LinearLayout sincronizacion = Ui.col(c);
        sincronizacion.addView(filaSemaforo(c, "ACTIVO".equals(MotorService.estado) ? Tema.exito : Tema.tenue,
                "Sincronización en tiempo real",
                "Motor local: " + MotorService.estado + " · nodo/latencia: no comprobables aquí",
                "ACTIVO".equals(MotorService.estado) ? "ACTIVA" : MotorService.estado, null));
        root.addView(Ui.tarjeta(c, sincronizacion));
        root.addView(botonProximamente(c, "⏸  Pausar auditoría",
                accionProximamente(c, "Pausar auditoría",
                        "No hay una auditoría en curso gestionada por el flujo que pausar; cada escaneo se detiene en su pantalla.")));
        root.addView(tarjetaTexto(c, "Regla de oro",
                "Solo objetivos propios o autorizados, evidencia real y nada inventado: lo que no se puede comprobar se marca «no comprobable»."));
        return a.envolverViejo(root, 11, "Progreso por evidencia", "Fases, sincronización y regla de oro", "Más  ›  Auditoría  ›  Flujo  ›  Progreso");
    }
}
