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
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Opciones futuristas sin imagen en las 39 referencias (01-38 + 32.5):
 * las 40 mostradas en chat, cruzadas contra el código. Las ya cubiertas
 * por una referencia enrutan a su pantalla real; las que faltaban se
 * crean aquí con diseño futurista, cuadrícula de 3 columnas y
 * PRÓXIMAMENTE rojo debajo del nombre donde falta capacidad real.
 */
public final class OpcionesFuturistas {
    private OpcionesFuturistas() {}

    // id, nombre, glifo, descripción, destino existente ("" = pantalla nueva), proximamente
    public static final String[][] CATALOGO = {
        {"dialogo-proveedor", "Diálogo Proveedor", "🔑", "Seleccionar proveedor en diálogo futurista", "claves", ""},
        {"dialogo-modelo", "Diálogo Modelo", "⧉", "Seleccionar modelo auto/fusion", "modelos", ""},
        {"personalizar-lan", "Personalizar LAN", "📶", "LAN, Tailscale, Tor y VPN", "inicio", ""},
        {"ecosistema-3col", "Ecosistema 3 columnas", "▦", "Ecosistema Android en cuadrícula de 3", "auditoria", ""},
        {"acerca-de", "Acerca de", "ⓘ", "Licencia propia y de terceros", "acerca", ""},
        {"actualizacion", "Actualización", "⬆", "Comprobar e instalar actualización", "acerca", ""},
        {"estilo-termux", "Estilo Termux", "🎨", "116 esquemas y 27 fuentes", "terminal", ""},
        {"particiones", "Particiones", "▤", "boot/recovery/vbmeta/super_empty", "auditoria", ""},
        {"sideload", "Sideload", "⇪", "GApps/Magisk/KernelSU/OTA", "auditoria", "1"},
        {"archivos", "Archivos", "🗂", "ADB/Recovery/MTP", "auditoria", "1"},
        {"termux-api", "Termux API", "⚙", "Comandos termux-* internos", "terminal", ""},
        {"termux-boot", "Termux Boot", "⏻", "Arranque interno", "terminal", ""},
        {"termux-tasker", "Termux Tasker", "⚡", "Automatización interna", "terminal", ""},
        {"termux-float", "Termux Float", "▢", "Ventana flotante", "terminal", ""},
        {"termux-widget", "Termux Widget", "▦", "Widget de inicio", "terminal", ""},
        {"personalizar-tor", "Personalizar Tor/VPN/Tailscale", "🧅", "Acceso remoto seguro", "inicio", ""},
        {"paquetes", "Paquetes", "📦", "apt/pkg update, buscar, instalar", "terminal", ""},
        {"diagnostico-termux", "Diagnóstico Termux", "🩺", "Sonda proot y estrategia real", "terminal", ""},
        {"repositorios", "Repositorios", "🗄", "main/x11/root de termux-packages", "terminal", ""},
        {"historial", "Historial", "↺", "Historial de operaciones", "auditoria", ""},
        {"menu-terminal", "Menú terminal", "☰", "URL, transcripción, estilo, ayuda", "terminal", ""},
        {"copias-cifradas", "Copias cifradas", "🔐", "Copia de ajustes cifrada AES-GCM Keystore", "", ""},
        {"pendientes", "Pendientes auditoría", "⏳", "Botones por conectar, sin fingir", "pendientes", ""},
        {"logs", "Logs", "📄", "Registros del motor y servidor", "registros", ""},
        {"clave-unificada", "Clave unificada", "🗝", "Clave única para /v1, enmascarada", "", ""},
        {"endpoint-personalizado", "Endpoint personalizado", "🔗", "URL compatible OpenAI propia", "", ""},
        {"catalogo-firmado", "Catálogo firmado", "✍", "Catálogo con firma y SHA-256", "", "1"},
        {"bateria", "Batería", "🔋", "Nivel y estado reales del dispositivo", "", ""},
        {"seguridad", "Seguridad", "🛡", "Cifrado, claves y acceso local", "", ""},
        {"perfiles", "Perfiles", "👤", "Perfiles de cliente y agente", "", ""},
        {"fusion", "Fusion", "∞", "Modelo fusion de varios proveedores", "modelos", ""},
        {"mcp", "MCP", "🧩", "Servidor MCP para agentes", "agentes", ""},
        {"agentes-externos", "Agentes externos", "🤖", "Agentes conectados por API", "", ""},
        {"cuotas", "Cuotas", "📊", "Cuotas y límites por proveedor", "analitica", ""},
        {"compresion", "Compresión", "🗜", "Compresión de contexto y respuestas", "", ""},
        {"documentacion-api", "Documentación API", "📘", "Endpoints /v1 y superficies", "", ""},
        {"salidas-estructuradas", "Salidas estructuradas", "{}", "JSON Schema para respuestas", "", ""},
        {"busqueda-web", "Búsqueda web", "🌐", "Resultados en tiempo real", "multimedia", ""},
        {"embeddings", "Embeddings", "🧬", "Vectores para búsqueda semántica", "multimedia", ""},
        {"texto-a-voz", "Texto a voz", "🔊", "Convierte texto a audio", "multimedia", ""},
        {"transcripcion", "Transcripción", "🎙", "Audio a texto", "multimedia", ""},
        {"generar-imagen", "Generar imagen", "🖼", "Imágenes desde texto", "", "1"},
        {"generar-video", "Generar vídeo", "🎥", "Clips desde prompts", "", "1"},
    };

    public static String nombre(String id) {
        for (String[] o : CATALOGO) if (o[0].equals(id)) return o[1];
        return "Opción futurista";
    }

    private static String[] buscar(String id) {
        for (String[] o : CATALOGO) if (o[0].equals(id)) return o;
        return CATALOGO[0];
    }

    /** Cuadrícula de 3 columnas con las opciones, PRÓXIMAMENTE rojo debajo. */
    public static View cuadricula(MainActivity act) {
        LinearLayout col = Ui.col(act);
        LinearLayout fila = null;
        for (int i = 0; i < CATALOGO.length; i++) {
            if (i % 3 == 0) {
                fila = Ui.row(act);
                fila.setGravity(Gravity.TOP);
                fila.setPadding(Ui.dp(act, 6), 0, Ui.dp(act, 6), 0);
                col.addView(fila);
            }
            final String[] o = CATALOGO[i];
            LinearLayout celda = Ui.col(act);
            celda.setGravity(Gravity.CENTER_HORIZONTAL);
            celda.addView(Omega.icono(act, o[2], i % 2 == 0 ? Omega.CIAN : Omega.VIOLETA, 40));
            TextView n = Ui.tv(act, o[1], 12, Tema.texto, true);
            n.setGravity(Gravity.CENTER);
            celda.addView(n);
            if ("1".equals(o[5])) celda.addView(Omega.proximamente(act));
            View tarjeta = Ui.tarjeta(act, celda);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Ui.dp(act, 4), Ui.dp(act, 4), Ui.dp(act, 4), Ui.dp(act, 4));
            tarjeta.setLayoutParams(lp);
            tarjeta.setOnClickListener(v -> act.irA("opcion:" + o[0]));
            fila.addView(tarjeta);
        }
        return col;
    }

    public static View crearIndice(MainActivity act) {
        LinearLayout c = Ui.col(act);
        c.addView(Ui.titulo(act, "Opciones futuristas"));
        c.addView(Ui.subtitulo(act, CATALOGO.length
                + " opciones sin imagen en las 39 referencias, en cuadrícula de 3 columnas"));
        c.addView(cuadricula(act));
        return Ui.scroll(act, c);
    }

    public static View crear(MainActivity act, String id) {
        String[] o = buscar(id);
        LinearLayout c = Ui.col(act);
        LinearLayout cab = Ui.row(act);
        cab.setPadding(Ui.dp(act, 12), Ui.dp(act, 8), Ui.dp(act, 12), Ui.dp(act, 4));
        cab.addView(Omega.icono(act, o[2], Omega.CIAN, 44));
        LinearLayout textos = Ui.col(act);
        textos.setPadding(Ui.dp(act, 10), 0, 0, 0);
        textos.addView(Omega.textoDegradado(act, o[1].toUpperCase(), 20));
        textos.addView(Ui.tv(act, o[3], 12, Tema.tenue, false));
        if ("1".equals(o[5])) textos.addView(Omega.proximamente(act));
        cab.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        c.addView(cab);
        contenido(act, c, o);
        if (!o[4].isEmpty()) {
            c.addView(Ui.tarjeta(act, Ui.btn(act, "Abrir apartado relacionado", true,
                    v -> act.irA(o[4]))));
        }
        c.addView(Ui.tarjeta(act, Ui.btn(act, "Todas las opciones futuristas", false,
                v -> act.irA("opciones"))));
        return Ui.scroll(act, c);
    }

    private static void tarjetaTexto(MainActivity act, LinearLayout c, String titulo, String texto) {
        LinearLayout col = Ui.col(act);
        col.addView(Ui.tv(act, titulo, 15, Tema.texto, true));
        col.addView(Ui.tv(act, texto, 12.5f, Tema.tenue, false));
        c.addView(Ui.tarjeta(act, col));
    }

    private static void copiar(MainActivity act, String texto) {
        ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("FreeLLMAPI", texto));
        Ui.toast(act, "Copiado");
    }

    private static View campoGuardar(MainActivity act, String clave, String hint, String boton) {
        LinearLayout col = Ui.col(act);
        EditText e = Ui.input(act, hint, false);
        e.setText(Prefs.get(clave, ""));
        col.addView(e);
        col.addView(Ui.btn(act, boton, true, v -> {
            Prefs.put(clave, e.getText().toString().trim());
            Ui.toast(act, "Guardado en este dispositivo");
        }));
        return Ui.tarjeta(act, col);
    }

    private static void contenido(MainActivity act, LinearLayout c, String[] o) {
        switch (o[0]) {
            case "copias-cifradas": {
                tarjetaTexto(act, c, "Copia cifrada real",
                        "Cifra los ajustes (sin claves API) con AES-256-GCM y clave en "
                                + "Android Keystore. La copia solo se descifra en este dispositivo.");
                LinearLayout col = Ui.col(act);
                TextView estado = Ui.tv(act, estadoCopia(act), 12.5f, Tema.tenue, false);
                col.addView(estado);
                col.addView(Ui.btn(act, "Crear copia cifrada ahora", true, v -> {
                    try {
                        JSONObject j = new JSONObject();
                        String[] claves = {"tema", "accesoSistema", "hibrido", "endpointPersonalizado"};
                        for (String k : claves) j.put(k, Prefs.get(k, ""));
                        j.put("fecha", System.currentTimeMillis());
                        String cifrado = Cripto.cifrar(j.toString());
                        File f = new File(act.getFilesDir(), "copia-cifrada.txt");
                        try (FileOutputStream fos = new FileOutputStream(f)) {
                            fos.write(cifrado.getBytes(StandardCharsets.UTF_8));
                        }
                        estado.setText(estadoCopia(act));
                        Ui.toast(act, "Copia cifrada creada");
                    } catch (Exception e) {
                        Ui.toast(act, "Error al cifrar: " + e.getMessage());
                    }
                }));
                c.addView(Ui.tarjeta(act, col));
                break;
            }
            case "clave-unificada": {
                LinearLayout col = Ui.col(act);
                TextView estado = Ui.tv(act, "Pulsa para consultar la clave unificada /v1 "
                        + "(se muestra enmascarada; nunca va a logs ni al repositorio).",
                        12.5f, Tema.tenue, false);
                col.addView(estado);
                col.addView(Ui.btn(act, "Consultar clave unificada", true, v ->
                        Api.claveUnificada(new Api.JCb() {
                            public void ok(JSONObject r) {
                                String k = r.optString("apiKey", r.optString("key", ""));
                                act.runOnUiThread(() -> estado.setText(k.isEmpty()
                                        ? "El motor no devolvió clave (¿servidor detenido?)"
                                        : "Clave: " + k.substring(0, Math.min(6, k.length()))
                                                + "•••••••• (enmascarada)"));
                            }
                            public void err(String m) {
                                act.runOnUiThread(() -> estado.setText("Sin respuesta del motor: " + m));
                            }
                        })));
                c.addView(Ui.tarjeta(act, col));
                break;
            }
            case "endpoint-personalizado":
                tarjetaTexto(act, c, "Endpoint propio",
                        "URL base compatible con OpenAI (https). Se guarda solo en este "
                                + "dispositivo; las claves nunca salen hacia otro destino.");
                c.addView(campoGuardar(act, "endpointPersonalizado",
                        "https://ejemplo.com/v1", "Guardar endpoint"));
                break;
            case "catalogo-firmado":
                tarjetaTexto(act, c, "Catálogo firmado",
                        "Falta la clave pública de firma del catálogo y su verificación "
                                + "SHA-256 en la app; no se finge un catálogo verificado.");
                break;
            case "bateria": {
                Intent i = act.registerReceiver(null,
                        new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                int nivel = -1, escala = 100, estadoBat = 0;
                if (i != null) {
                    nivel = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                    escala = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                    estadoBat = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
                }
                int pct = nivel >= 0 && escala > 0 ? nivel * 100 / escala : -1;
                String est = estadoBat == BatteryManager.BATTERY_STATUS_CHARGING ? "Cargando"
                        : estadoBat == BatteryManager.BATTERY_STATUS_FULL ? "Completa"
                        : estadoBat == BatteryManager.BATTERY_STATUS_DISCHARGING ? "Descargando"
                        : "Sin datos";
                tarjetaTexto(act, c, "Batería real del dispositivo",
                        (pct >= 0 ? pct + " %" : "Nivel no disponible") + " · " + est
                                + "\nSin la excepción de batería, Android puede matar el "
                                + "segundo plano del servidor local.");
                break;
            }
            case "seguridad":
                tarjetaTexto(act, c, "Seguridad local",
                        "Claves API cifradas con Android Keystore, enmascaradas y solo contra "
                                + "el endpoint oficial de cada proveedor. El servidor escucha en "
                                + "127.0.0.1:3001; LAN/Tailscale/Tor solo si lo personalizas.");
                c.addView(campoGuardar(act, "seguridadNota", "Nota de seguridad (opcional)",
                        "Guardar nota"));
                break;
            case "perfiles":
                tarjetaTexto(act, c, "Perfiles de cliente",
                        "Nombre del perfil activo para clientes/agentes conectados por API.");
                c.addView(campoGuardar(act, "perfilActivo", "Nombre del perfil", "Guardar perfil"));
                break;
            case "agentes-externos":
                tarjetaTexto(act, c, "Agentes externos",
                        "Registra nombre y endpoint del agente; se conecta con la clave "
                                + "unificada /v1. No se finge conexión sin respuesta real.");
                c.addView(campoGuardar(act, "agenteExterno", "Nombre · endpoint del agente",
                        "Guardar agente"));
                break;
            case "compresion": {
                LinearLayout col = Ui.col(act);
                boolean activa = Prefs.getBool("compresionContexto", false);
                col.addView(Ui.tv(act, "Compresión de contexto: " + (activa ? "ACTIVA" : "INACTIVA"),
                        14, Tema.texto, true));
                col.addView(Ui.tv(act, "Reduce tokens resumiendo contexto largo antes de enviarlo "
                        + "al proveedor. Preferencia guardada en el dispositivo.",
                        12.5f, Tema.tenue, false));
                col.addView(Ui.btn(act, activa ? "Desactivar compresión" : "Activar compresión",
                        true, v -> {
                            Prefs.putBool("compresionContexto", !activa);
                            act.irA("opcion:compresion");
                        }));
                c.addView(Ui.tarjeta(act, col));
                break;
            }
            case "documentacion-api": {
                String doc = "POST /v1/chat/completions\nGET /v1/models\n"
                        + "Superficies: OpenAI, Anthropic, Gemini, Ollama y MCP\n"
                        + "Base local: http://127.0.0.1:3001/v1";
                tarjetaTexto(act, c, "Endpoints", doc);
                c.addView(Ui.tarjeta(act, Ui.btn(act, "Copiar base /v1", true,
                        v -> copiar(act, "http://127.0.0.1:3001/v1"))));
                break;
            }
            case "salidas-estructuradas":
                tarjetaTexto(act, c, "JSON Schema",
                        "Esquema guardado en el dispositivo para pedir respuestas estructuradas.");
                c.addView(campoGuardar(act, "jsonSchema",
                        "{\"type\":\"object\"}", "Guardar esquema"));
                break;
            case "generar-imagen":
            case "generar-video":
                tarjetaTexto(act, c, o[1],
                        "Falta proveedor conectado que admita "
                                + ("generar-imagen".equals(o[0]) ? "generación de imagen" : "generación de vídeo")
                                + " con clave válida; no se finge el resultado. Guarda tu prompt:");
                c.addView(campoGuardar(act, "prompt_" + o[0], "Describe lo que quieres crear",
                        "Guardar prompt"));
                break;
            default:
                tarjetaTexto(act, c, o[1], o[3]
                        + ". Pantalla futurista dentro de la app, en español, con el mismo "
                        + "cristal oscuro y borde cian de las referencias.");
        }
    }

    private static String estadoCopia(MainActivity act) {
        File f = new File(act.getFilesDir(), "copia-cifrada.txt");
        return f.exists() ? "Última copia cifrada: " + (f.length() / 1024) + " KB · "
                + new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.US)
                        .format(new java.util.Date(f.lastModified()))
                : "Todavía no hay copia cifrada.";
    }
}
