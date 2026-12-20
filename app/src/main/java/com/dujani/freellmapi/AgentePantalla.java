/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/**
 * Agente de pantalla + mapeo forense (v1.4.3).
 *
 * El agente trabaja sobre el árbol de vistas real de la propia app:
 * describe la pantalla actual, lista lo pulsable, navega a apartados y
 * pulsa controles por su texto. El mapeo forense exporta TODA la app en
 * JSON (estructura, funciones, navegación, estados, datos, permisos,
 * motores y diseño). La IA que analiza el mapeo es seleccionable:
 * FreeLLMAPI (motor local, real vía Api.chat), IA online e IA local,
 * estas dos con PRÓXIMAMENTE en rojo y motivo exacto hasta tener
 * capacidad real; nunca se finge una respuesta.
 */
public final class AgentePantalla {

    private AgentePantalla() {
    }

    public static View crear(final MainActivity a) {
        Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        col.addView(Ui.titulo(c, "Agente de pantalla"));
        col.addView(Ui.subtitulo(c, "Describe y actúa sobre la pantalla real · "
                + "mapeo forense de toda la app: " + MapeoForense.totalApartados()
                + "/" + MapeoForense.totalApartados() + " apartados catalogados"));

        final TextView salida = Ui.tv(c, "Pantalla actual: " + a.seccionActualPublica()
                + "\nComandos: describe · pulsables · ir a <apartado> · pulsa <texto>"
                + " · mapea · diseño", 13, Tema.texto, false);
        salida.setTextIsSelectable(true);

        // 019 Agente de pantalla: rejilla 3x3 alta exacta de la
        // imagen, solo nombre; acciones reales ya existentes debajo
        // (accesibilidad, captura MediaProjection, pruebas internas,
        // micrófono, cámara y sensores). Visión OCR, Shizuku y ADB
        // PRÓXIMAMENTE rojo: sin motor OCR ni SDK Shizuku/ADB en la APK.
        String[][] tilesAge = {
                {"asset_age_accesibilidad", "Accesibilidad"},
                {"asset_age_captura", "Captura\npantalla"},
                {"asset_age_vision_ocr", "Visión\nOCR"},
                {"asset_age_shizuku", "Shizuku"},
                {"asset_age_adb", "ADB"},
                {"asset_age_pruebas", "Pruebas\ninternas"},
                {"asset_age_microfono", "Micrófono"},
                {"asset_age_camara", "Cámara"},
                {"asset_age_sensores", "Sensores"}};
        int[] acentosAge = {Omega.CIAN, Omega.CIAN, Omega.VIOLETA,
                Omega.VIOLETA, Omega.CIAN, Omega.CIAN,
                Omega.CIAN, Omega.CIAN, Omega.VIOLETA};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = a.filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                View.OnClickListener accion;
                switch (i) {
                    case 0: accion = v -> {
                        try {
                            c.startActivity(new android.content.Intent(
                                    android.provider.Settings
                                            .ACTION_ACCESSIBILITY_SETTINGS));
                        } catch (Exception ex) {
                            Ui.toast(c, "No se pudo abrir Ajustes: "
                                    + ex.getMessage());
                        }
                    }; break;
                    case 1: accion = v -> a.pedirCaptura(
                            new CapturaService.Resultado() {
                                public void ok(String ruta, long bytes) {
                                    salida.setText("Captura guardada: " + ruta
                                            + " (" + bytes + " bytes)");
                                }
                                public void err(String mensaje) {
                                    salida.setText("Captura no realizada: "
                                            + mensaje);
                                }
                            }); break;
                    case 2: accion = v -> Ui.toast(c,
                            "PRÓXIMAMENTE: falta motor OCR y envío "
                                    + "multimodal verificado en la APK; "
                                    + "la captura PNG sí es real"); break;
                    case 3: accion = v -> Ui.toast(c,
                            "PRÓXIMAMENTE: integración Shizuku del agente "
                                    + "sin SDK en la APK"); break;
                    case 4: accion = v -> Ui.toast(c,
                            "PRÓXIMAMENTE: integración ADB del agente "
                                    + "sin SDK en la APK"); break;
                    case 5: accion = v -> estadoPermisos(a, salida); break;
                    case 6: accion = v -> probarMicrofono(a, salida); break;
                    case 7: accion = v -> salida.setText(textoCamara(a)); break;
                    default: accion = v -> probarSensores(a, salida);
                }
                fila.addView(a.tileClon(tilesAge[i][0], tilesAge[i][1], null,
                        acentosAge[i], i == 0 && AgenteAccesibilidad.activo(),
                        accion, 210, 110, i >= 2 && i <= 4));
            }
            col.addView(fila);
        }

        LinearLayout tarjetaComando = Ui.col(c);
        final EditText entrada = Ui.input(c, "Comando del agente…", false);
        tarjetaComando.addView(entrada);
        tarjetaComando.addView(Ui.filaBotones(c,
                Ui.btn(c, "Ejecutar", true, v -> ejecutar(a, entrada.getText().toString(), salida)),
                Ui.btn(c, "Describir pantalla", false, v -> describir(a, salida)),
                Ui.btn(c, "Mapear toda la app", false, v -> mapear(a, salida))));
        View vistaComando = Ui.tarjeta(c, tarjetaComando);

        // IA seleccionable para analizar el mapeo
        LinearLayout tarjetaIa = Ui.col(c);
        tarjetaIa.addView(Ui.tv(c, "IA para analizar el mapeo", 16, Tema.texto, true));
        final String[] ia = {Prefs.get(Prefs.K_IA_MAPEO, "freellmapi")};
        final TextView estadoIa = Ui.tv(c, textoIa(ia[0]), 12.5f, Tema.tenue, false);
        tarjetaIa.addView(Ui.filaBotones(c,
                Ui.btn(c, "FreeLLMAPI", true, v -> {
                    ia[0] = "freellmapi";
                    Prefs.put(Prefs.K_IA_MAPEO, ia[0]);
                    estadoIa.setText(textoIa(ia[0]));
                }),
                Ui.btnProximamente(c, "IA online", false, v -> {
                    ia[0] = "online";
                    Prefs.put(Prefs.K_IA_MAPEO, ia[0]);
                    estadoIa.setText(textoIa(ia[0]));
                }),
                Ui.btnProximamente(c, "IA local", false, v -> {
                    ia[0] = "local";
                    Prefs.put(Prefs.K_IA_MAPEO, ia[0]);
                    estadoIa.setText(textoIa(ia[0]));
                })));
        tarjetaIa.addView(estadoIa);
        tarjetaIa.addView(Ui.filaBotones(c,
                Ui.btn(c, "Analizar mapeo con IA", true, v -> analizar(a, ia[0], salida)),
                Ui.btn(c, "Copiar mapeo JSON", false, v -> {
                    try {
                        copiar(c, MapeoForense.mapear(a).toString(2));
                        Ui.toast(c, "Mapeo forense copiado (JSON completo)");
                    } catch (Exception e) {
                        Ui.toast(c, "No se pudo mapear: " + e.getMessage());
                    }
                }),
                Ui.btn(c, "Editor de diseño", false, v -> a.irA("editor-diseno"))));
        View vistaIa = Ui.tarjeta(c, tarjetaIa);
        col.addView(a.filaSub("Comando e IA", "Ejecutar, describir, mapear y analizar",
                "Agente de pantalla  ›  Comando e IA",
                () -> a.colSub(vistaComando, vistaIa)));

        // Accesibilidad + captura (permisos que activa Dujani)
        LinearLayout tarjetaAcceso = Ui.col(c);
        tarjetaAcceso.addView(Ui.tv(c, "Accesibilidad y captura", 16, Tema.texto, true));
        tarjetaAcceso.addView(Ui.tv(c, "Accesibilidad: "
                + (AgenteAccesibilidad.activo() ? "ACTIVA" : "sin activar")
                + " · Captura: consentimiento de Android en cada sesión."
                + " Sin root, Android limita contraseñas, huella, pagos y datos"
                + " privados; «sin limitaciones» absoluto no existe.", 12.5f, Tema.tenue, false));
        tarjetaAcceso.addView(Ui.filaBotones(c,
                Ui.btn(c, "Activar accesibilidad", true, v -> {
                    try {
                        c.startActivity(new android.content.Intent(
                                android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    } catch (Exception e) {
                        Ui.toast(c, "No se pudo abrir Ajustes: " + e.getMessage());
                    }
                }),
                Ui.btn(c, "Leer ventana activa", false, v -> {
                    if (!AgenteAccesibilidad.activo()) {
                        salida.setText("Accesibilidad sin activar: actívala en Ajustes "
                                + "→ Accesibilidad → Agente de pantalla FreeLLMAPI.");
                        return;
                    }
                    java.util.List<String> textos =
                            AgenteAccesibilidad.instancia.textosVentana(false);
                    salida.setText("Ventana activa (" + textos.size() + " textos):\n· "
                            + String.join("\n· ", textos.subList(0, Math.min(60, textos.size()))));
                }),
                Ui.btn(c, "Capturar pantalla", false, v -> a.pedirCaptura(
                        new CapturaService.Resultado() {
                            public void ok(String ruta, long bytes) {
                                salida.setText("Captura guardada: " + ruta
                                        + " (" + bytes + " bytes)");
                            }
                            public void err(String mensaje) {
                                salida.setText("Captura no realizada: " + mensaje);
                            }
                        }))));
        tarjetaAcceso.addView(Ui.filaBotones(c,
                Ui.btnProximamente(c, "OCR de la captura", false, v -> Ui.toast(c,
                        "PRÓXIMAMENTE: falta motor OCR en la APK; la captura PNG sí es real")),
                Ui.btnProximamente(c, "Visión IA de la captura", false, v -> Ui.toast(c,
                        "PRÓXIMAMENTE: falta envío multimodal verificado al proveedor")),
                Ui.btnProximamente(c, "Shizuku/ADB", false, v -> Ui.toast(c,
                        "PRÓXIMAMENTE: integración Shizuku/ADB del agente sin SDK en la APK"))));
        View vistaAcceso = Ui.tarjeta(c, tarjetaAcceso);
        col.addView(a.filaSub("Accesibilidad y captura", "Permisos, ventana activa y captura real",
                "Agente de pantalla  ›  Accesibilidad y captura", () -> vistaAcceso));

        // Pruebas internas automáticas
        LinearLayout tarjetaPruebas = Ui.col(c);
        tarjetaPruebas.addView(Ui.tv(c, "Pruebas internas", 16, Tema.texto, true));
        tarjetaPruebas.addView(Ui.filaBotones(c,
                Ui.btn(c, "Probar micrófono", true, v -> probarMicrofono(a, salida)),
                Ui.btn(c, "Probar cámara/sensores", false, v -> probarSensores(a, salida)),
                Ui.btn(c, "Estado de permisos", false, v -> estadoPermisos(a, salida))));
        View vistaPruebas = Ui.tarjeta(c, tarjetaPruebas);
        col.addView(a.filaSub("Pruebas internas", "Micrófono, cámara, sensores y permisos",
                "Agente de pantalla  ›  Pruebas internas", () -> vistaPruebas));

        LinearLayout tarjetaSalida = Ui.col(c);
        tarjetaSalida.addView(Ui.tv(c, "Resultado", 16, Tema.texto, true));
        tarjetaSalida.addView(salida);
        col.addView(Ui.tarjeta(c, tarjetaSalida));
        return Ui.scroll(c, col);
    }

    private static String textoIa(String ia) {
        switch (ia) {
            case "online":
                return "IA online seleccionada · PRÓXIMAMENTE: falta cliente directo "
                        + "con tu clave del proveedor; hoy las claves las usa el motor "
                        + "FreeLLMAPI. No se finge el análisis.";
            case "local":
                return "IA local seleccionada · PRÓXIMAMENTE: falta runtime llama.cpp "
                        + "ARM64 para inferencia GGUF en el teléfono. No se finge el análisis.";
            default:
                return "IA mediante FreeLLMAPI seleccionada · análisis real con el "
                        + "motor local (" + Red.ENDPOINT_V1 + ") si está activo.";
        }
    }

    private static void ejecutar(MainActivity a, String comando, TextView salida) {
        String cmd = comando == null ? "" : comando.trim();
        String bajo = cmd.toLowerCase();
        if (bajo.isEmpty() || bajo.startsWith("describe")) {
            describir(a, salida);
        } else if (bajo.startsWith("pulsables")) {
            List<String> lista = MapeoForense.textosPantalla(a.vistaActualPublica(), true);
            salida.setText("Pulsables en " + a.seccionActualPublica() + " (" + lista.size()
                    + "):\n· " + String.join("\n· ", lista));
        } else if (bajo.startsWith("ir a ")) {
            String destino = bajo.substring(5).trim().replace(' ', '-');
            for (String[] ap : MapeoForense.APARTADOS) {
                if (ap[0].equals(destino) || ap[1].toLowerCase().equals(bajo.substring(5).trim())) {
                    if ("ruta".equals(ap[2])) {
                        salida.setText("Navegando a " + ap[1] + "…");
                        a.irA(ap[0]);
                        return;
                    }
                    salida.setText(ap[1] + " es " + ap[2] + ": se abre desde " + ap[3]
                            + ". Función: " + ap[4]);
                    return;
                }
            }
            salida.setText("Apartado no encontrado: " + destino
                    + "\nApartados: " + nombresApartados());
        } else if (bajo.startsWith("pulsa ")) {
            String fragmento = cmd.substring(6).trim();
            View v = MapeoForense.buscarPulsable(a.vistaActualPublica(), fragmento);
            if (v == null) {
                salida.setText("No hay control pulsable con «" + fragmento
                        + "» en esta pantalla.");
            } else {
                salida.setText("Pulsando «" + fragmento + "»…");
                v.performClick();
            }
        } else if (bajo.startsWith("mapea")) {
            mapear(a, salida);
        } else if (bajo.startsWith("diseño") || bajo.startsWith("diseno")) {
            a.irA("editor-diseno");
        } else {
            salida.setText("Comando no reconocido: " + cmd
                    + "\nComandos: describe · pulsables · ir a <apartado>"
                    + " · pulsa <texto> · mapea · diseño");
        }
    }

    private static String nombresApartados() {
        StringBuilder sb = new StringBuilder();
        for (String[] ap : MapeoForense.APARTADOS) {
            if ("ruta".equals(ap[2])) sb.append(ap[0]).append(' ');
        }
        return sb.toString().trim();
    }

    private static void describir(MainActivity a, TextView salida) {
        List<String> textos = MapeoForense.textosPantalla(a.vistaActualPublica(), false);
        List<String> pulsables = MapeoForense.textosPantalla(a.vistaActualPublica(), true);
        StringBuilder sb = new StringBuilder();
        sb.append("Pantalla: ").append(a.seccionActualPublica())
                .append(" · motor ").append(MotorService.estado)
                .append("\nTextos visibles (").append(textos.size()).append("):\n");
        int max = Math.min(textos.size(), 60);
        for (int i = 0; i < max; i++) sb.append("· ").append(textos.get(i)).append('\n');
        if (textos.size() > max) sb.append("… y ").append(textos.size() - max).append(" más\n");
        sb.append("Pulsables (").append(pulsables.size()).append("): ")
                .append(String.join(" | ", pulsables));
        salida.setText(sb.toString());
    }

    private static void mapear(MainActivity a, TextView salida) {
        try {
            JSONObject m = MapeoForense.mapear(a);
            String json = m.toString(2);
            copiar(a.ctx(), json);
            salida.setText("Mapeo forense completo generado y copiado al portapapeles.\n"
                    + "Apartados: " + m.optInt("apartadosMapeados") + "/"
                    + m.optInt("apartadosTotal")
                    + " · permisos: " + m.optJSONArray("permisos").length()
                    + " · claves prefs (solo nombres): "
                    + m.optJSONArray("clavesPreferenciasSoloNombres").length()
                    + " · tokens diseño: " + Diseno.TOKENS.length
                    + "\nJSON: " + json.length() + " caracteres. "
                    + "Incluye estructura, funciones, navegación, estados, datos, "
                    + "permisos, motores, diseño y árbol de la pantalla actual.");
        } catch (Exception e) {
            salida.setText("No se pudo mapear: " + e.getMessage());
        }
    }

    private static void analizar(MainActivity a, String ia, TextView salida) {
        if ("online".equals(ia) || "local".equals(ia)) {
            salida.setText(textoIa(ia));
            return;
        }
        salida.setText("Analizando el mapeo con FreeLLMAPI…");
        String resumen;
        try {
            JSONObject m = MapeoForense.mapear(a);
            resumen = "Apartados " + m.optInt("apartadosMapeados") + "/"
                    + m.optInt("apartadosTotal") + ", pantalla "
                    + m.optString("pantallaActual") + ", motores "
                    + m.optJSONObject("motores") + ", permisos "
                    + m.optJSONArray("permisos").length()
                    + ", tokens de diseño " + Diseno.TOKENS.length + ".";
        } catch (Exception e) {
            salida.setText("No se pudo mapear: " + e.getMessage());
            return;
        }
        JSONArray mensajes = new JSONArray();
        try {
            mensajes.put(new JSONObject().put("role", "system").put("content",
                    "Eres el agente de pantalla de FreeLLMAPI. Analiza en español el "
                            + "mapeo forense de la app: qué apartados hay, qué motores y "
                            + "permisos, y qué revisarías primero. No inventes datos."));
            mensajes.put(new JSONObject().put("role", "user").put("content",
                    "Mapeo resumido: " + resumen));
        } catch (Exception ignored) {
        }
        Api.chat(mensajes, "auto", new Api.JCb() {
            public void ok(JSONObject o) {
                String resp;
                try {
                    resp = o.getJSONArray("choices").getJSONObject(0)
                            .getJSONObject("message").optString("content");
                } catch (Exception e) {
                    resp = o.toString();
                }
                salida.setText("Análisis FreeLLMAPI:\n" + resp);
            }

            public void err(String m) {
                salida.setText("Error real del motor FreeLLMAPI: " + m
                        + "\nInicia el servidor en Inicio y reintenta.");
            }
        });
    }

    private static void probarMicrofono(MainActivity a, TextView salida) {
        if (a.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 44);
            salida.setText("Permiso de micrófono solicitado: acéptalo y pulsa de nuevo "
                    + "«Probar micrófono».");
            return;
        }
        salida.setText("Grabando 1 segundo para medir nivel…");
        new Thread(() -> {
            try {
                int rate = 16000;
                int min = android.media.AudioRecord.getMinBufferSize(rate,
                        android.media.AudioFormat.CHANNEL_IN_MONO,
                        android.media.AudioFormat.ENCODING_PCM_16BIT);
                android.media.AudioRecord rec = new android.media.AudioRecord(
                        android.media.MediaRecorder.AudioSource.MIC, rate,
                        android.media.AudioFormat.CHANNEL_IN_MONO,
                        android.media.AudioFormat.ENCODING_PCM_16BIT,
                        Math.max(min, rate * 2));
                short[] buf = new short[rate];
                rec.startRecording();
                int n = rec.read(buf, 0, buf.length);
                rec.stop();
                rec.release();
                double suma = 0;
                int pico = 0;
                for (int i = 0; i < n; i++) {
                    suma += (double) buf[i] * buf[i];
                    pico = Math.max(pico, Math.abs(buf[i]));
                }
                double rms = n > 0 ? Math.sqrt(suma / n) : 0;
                String msg = "Micrófono: " + n + " muestras · RMS "
                        + String.format(java.util.Locale.US, "%.0f", rms)
                        + " · pico " + pico + "/32767 · "
                        + (rms > 50 ? "se detecta sonido" : "silencio o nivel muy bajo");
                a.runOnUiThread(() -> salida.setText(msg));
            } catch (Exception e) {
                a.runOnUiThread(() -> salida.setText("Prueba de micrófono falló: "
                        + e.getMessage()));
            }
        }, "prueba-microfono").start();
    }

    /** Cámaras reales del dispositivo y permiso (tile Cámara 019). */
    private static String textoCamara(MainActivity a) {
        try {
            android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager)
                    a.getSystemService(Context.CAMERA_SERVICE);
            return "Cámaras: " + cm.getCameraIdList().length
                    + " " + java.util.Arrays.toString(cm.getCameraIdList())
                    + " · permiso cámara: "
                    + (a.checkSelfPermission(android.Manifest.permission.CAMERA)
                            == android.content.pm.PackageManager.PERMISSION_GRANTED
                            ? "concedido" : "sin conceder") + "\n";
        } catch (Exception e) {
            return "Cámara no comprobable: " + e.getMessage() + "\n";
        }
    }

    private static void probarSensores(MainActivity a, TextView salida) {
        StringBuilder sb = new StringBuilder();
        sb.append(textoCamara(a));
        android.hardware.SensorManager sm = (android.hardware.SensorManager)
                a.getSystemService(Context.SENSOR_SERVICE);
        java.util.List<android.hardware.Sensor> sensores =
                sm.getSensorList(android.hardware.Sensor.TYPE_ALL);
        sb.append("Sensores: ").append(sensores.size()).append('\n');
        for (int i = 0; i < Math.min(20, sensores.size()); i++) {
            sb.append("· ").append(sensores.get(i).getName()).append('\n');
        }
        salida.setText(sb.toString());
    }

    private static void estadoPermisos(MainActivity a, TextView salida) {
        String[] permisos = {
                android.Manifest.permission.RECORD_AUDIO,
                android.Manifest.permission.CAMERA,
                android.Manifest.permission.POST_NOTIFICATIONS,
                android.Manifest.permission.INTERNET};
        StringBuilder sb = new StringBuilder("Permisos:\n");
        for (String p : permisos) {
            sb.append("· ").append(p.replace("android.permission.", "")).append(": ")
                    .append(a.checkSelfPermission(p)
                            == android.content.pm.PackageManager.PERMISSION_GRANTED
                            ? "concedido" : "sin conceder").append('\n');
        }
        sb.append("· Accesibilidad agente: ")
                .append(AgenteAccesibilidad.activo() ? "ACTIVA" : "sin activar").append('\n');
        sb.append("· Superposición: ")
                .append(android.provider.Settings.canDrawOverlays(a) ? "sí" : "no").append('\n');
        boolean shizuku = false;
        try {
            a.getPackageManager().getPackageInfo("moe.shizuku.privileged.api", 0);
            shizuku = true;
        } catch (Exception ignored) {
        }
        sb.append("· Shizuku instalado: ").append(shizuku ? "sí" : "no")
                .append(" (integración del agente PRÓXIMAMENTE)");
        salida.setText(sb.toString());
    }

    static void copiar(Context c, String texto) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("FreeLLMAPI", texto));
    }
}
