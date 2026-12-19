/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Editor de diseño de toda la app (v1.4.4): cada token del registro
 * {@link Diseno} es editable sin límites, globalmente o por apartado,
 * con aplicación en vivo (se reconstruye la interfaz al guardar),
 * exportación e importación del diseño completo en JSON/código y
 * restablecimiento. Sin apartado sin mapear: el selector incluye
 * global + todas las rutas; los módulos de Auditoría y modos de
 * Terminal heredan el diseño de su ruta y de global.
 */
public final class EditorDiseno {

    private EditorDiseno() {
    }

    private static String apartadoSel = "global";

    public static View crear(final MainActivity a) {
        Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        col.addView(Ui.titulo(c, "Editor de diseño"));
        col.addView(Ui.subtitulo(c, Diseno.TOKENS.length + " tokens editables · "
                + MapeoForense.totalApartados() + "/" + MapeoForense.totalApartados()
                + " apartados mapeados · aplicar en vivo al guardar"));

        final TextView estado = Ui.tv(c, "Ámbito: " + apartadoSel
                + " · sobrescrituras guardadas: " + contarOverrides(), 13, Tema.tenue, false);

        // Selector de ámbito: global + rutas
        LinearLayout tarjetaAmbito = Ui.col(c);
        tarjetaAmbito.addView(Ui.tv(c, "Ámbito del diseño", 16, Tema.texto, true));
        LinearLayout fila = null;
        int i = 0;
        for (String[] ap : MapeoForense.APARTADOS) {
            if (!"ruta".equals(ap[2]) && !"global".equals(ap[0])) continue;
            if (i % 3 == 0) {
                fila = Ui.row(c);
                tarjetaAmbito.addView(fila);
            }
            final String id = ap[0];
            fila.addView(Ui.btn(c, ap[1], id.equals(apartadoSel), v -> {
                apartadoSel = id;
                a.irA("editor-diseno");
            }));
            i++;
        }
        LinearLayout filaGlobal = Ui.row(c);
        filaGlobal.addView(Ui.btn(c, "Global (toda la app)", "global".equals(apartadoSel), v -> {
            apartadoSel = "global";
            a.irA("editor-diseno");
        }));
        tarjetaAmbito.addView(filaGlobal);
        tarjetaAmbito.addView(estado);
        col.addView(Ui.tarjeta(c, tarjetaAmbito));

        // Tokens editables
        for (String[] t : Diseno.TOKENS) {
            final String token = t[0];
            LinearLayout tarjeta = Ui.col(c);
            tarjeta.addView(Ui.tv(c, token + " · " + t[2] + " (" + t[1] + ")",
                    14, Tema.texto, true));
            final EditText campo = Ui.input(c, "Valor: " + Diseno.valorActual(token), false);
            campo.setText(Diseno.valorActual(token));
            tarjeta.addView(campo);
            tarjeta.addView(Ui.filaBotones(c,
                    Ui.btn(c, "Guardar y aplicar", true, v -> {
                        String valor = campo.getText().toString().trim();
                        if (!Diseno.aplicarToken(token, valor)) {
                            Ui.toast(c, "Valor no válido para " + token + ": " + valor);
                            return;
                        }
                        Diseno.guardarToken(apartadoSel, token, valor);
                        Ui.toast(c, token + " = " + valor + " en " + apartadoSel);
                        a.refrescar();
                    }),
                    Ui.btn(c, "Quitar sobrescritura", false, v -> {
                        Diseno.guardarToken(apartadoSel, token, "");
                        Ui.toast(c, "Sobrescritura de " + token + " retirada en " + apartadoSel);
                        a.refrescar();
                    })));
            col.addView(Ui.tarjeta(c, tarjeta));
        }

        // Exportar / importar / restablecer
        LinearLayout tarjetaJson = Ui.col(c);
        tarjetaJson.addView(Ui.tv(c, "Código/JSON del diseño completo", 16, Tema.texto, true));
        final EditText json = Ui.input(c, "Pega aquí el JSON a importar…\n", false);
        tarjetaJson.addView(json);
        tarjetaJson.addView(Ui.filaBotones(c,
                Ui.btn(c, "Exportar (copiar)", true, v -> {
                    try {
                        String s = Diseno.exportar().toString(2);
                        AgentePantalla.copiar(c, s);
                        json.setText(s);
                        Ui.toast(c, "Diseño exportado y copiado (" + s.length() + " caracteres)");
                    } catch (Exception e) {
                        Ui.toast(c, "No se pudo exportar: " + e.getMessage());
                    }
                }),
                Ui.btn(c, "Importar y aplicar", false, v -> {
                    try {
                        int n = Diseno.importar(json.getText().toString());
                        Ui.toast(c, "Diseño importado: " + n + " tokens sobrescritos");
                        a.refrescar();
                    } catch (Exception e) {
                        Ui.toast(c, "JSON no válido: " + e.getMessage());
                    }
                }),
                Ui.btn(c, "Restablecer todo", false, v -> {
                    Diseno.guardarOverrides(null);
                    apartadoSel = "global";
                    Ui.toast(c, "Diseño restablecido al del tema");
                    a.refrescar();
                })));
        col.addView(Ui.tarjeta(c, tarjetaJson));
        return Ui.scroll(c, col);
    }

    private static int contarOverrides() {
        try {
            org.json.JSONObject o = Diseno.overrides();
            int n = 0;
            org.json.JSONObject g = o.optJSONObject("global");
            if (g != null) n += g.length();
            org.json.JSONObject ap = o.optJSONObject("apartados");
            if (ap != null) {
                java.util.Iterator<String> it = ap.keys();
                while (it.hasNext()) {
                    org.json.JSONObject b = ap.optJSONObject(it.next());
                    if (b != null) n += b.length();
                }
            }
            return n;
        } catch (Exception e) {
            return 0;
        }
    }
}
