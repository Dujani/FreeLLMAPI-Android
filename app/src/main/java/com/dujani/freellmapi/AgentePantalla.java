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

        LinearLayout tarjetaComando = Ui.col(c);
        final EditText entrada = Ui.input(c, "Comando del agente…", false);
        tarjetaComando.addView(entrada);
        tarjetaComando.addView(Ui.filaBotones(c,
                Ui.btn(c, "Ejecutar", true, v -> ejecutar(a, entrada.getText().toString(), salida)),
                Ui.btn(c, "Describir pantalla", false, v -> describir(a, salida)),
                Ui.btn(c, "Mapear toda la app", false, v -> mapear(a, salida))));
        col.addView(Ui.tarjeta(c, tarjetaComando));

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
        col.addView(Ui.tarjeta(c, tarjetaIa));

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

    static void copiar(Context c, String texto) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("FreeLLMAPI", texto));
    }
}
