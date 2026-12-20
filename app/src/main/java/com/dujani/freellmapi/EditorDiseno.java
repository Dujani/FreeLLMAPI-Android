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

        // 020 Editor de diseño: rejilla 3x3 alta exacta de la imagen,
        // solo nombre; cada tile abre los tokens reales de su grupo
        // en el ámbito elegido (mismo guardar/aplicar de abajo).
        // Iconos PRÓXIMAMENTE rojo: no existe token de juego de
        // iconos (su brillo cian/violeta se edita en Colores).
        String[][] tilesEdi = {
                {"asset_edi_colores", "Colores"},
                {"asset_edi_tipografia", "Tipografía"},
                {"asset_edi_relieve", "Relieve"},
                {"asset_edi_bordes", "Bordes"},
                {"asset_edi_iconos", "Iconos"},
                {"asset_edi_fondo", "Fondo"},
                {"asset_edi_barra_inferior", "Barra\ninferior"},
                {"asset_edi_vista_previa", "Vista previa"},
                {"asset_edi_guardar", "Guardar\ndiseño"}};
        int[] acentosEdi = {Omega.VIOLETA, Omega.CIAN, Omega.VIOLETA,
                Omega.CIAN, Omega.VIOLETA, Omega.CIAN,
                Omega.CIAN, Omega.CIAN, Omega.VIOLETA};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = a.filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                View.OnClickListener accion;
                switch (i) {
                    case 0: accion = v -> dialogoTokens(a, "Colores",
                            new String[]{"fondo", "superficie", "superficie2",
                                    "texto", "tenue", "acento", "sobreAcento",
                                    "exito", "aviso", "peligro", "cian",
                                    "violeta", "magenta"}); break;
                    case 1: accion = v -> dialogoTokens(a, "Tipografía",
                            new String[]{"escalaTexto", "tamanoBotonSp",
                                    "densidad"}); break;
                    case 2: accion = v -> dialogoTokens(a, "Relieve",
                            new String[]{"relieve", "luz3d", "exposicion3d",
                                    "profundidad3d"}); break;
                    case 3: accion = v -> dialogoTokens(a, "Bordes",
                            new String[]{"borde", "grosorBordeDp", "radioDp",
                                    "padTarjetaDp", "margenTarjetaDp"}); break;
                    case 4: accion = v -> Ui.toast(c,
                            "PRÓXIMAMENTE: no existe token de juego de "
                                    + "iconos; el brillo cian/violeta de los "
                                    + "iconos se edita en Colores"); break;
                    case 5: accion = v -> dialogoTokens(a, "Fondo",
                            new String[]{"fondo", "modoFondoPantalla"}); break;
                    case 6: accion = v -> dialogoTokens(a, "Barra inferior",
                            new String[]{"barra"}); break;
                    case 7: accion = v -> dialogoPrevia(a); break;
                    default: accion = v -> guardarDiseno(a);
                }
                fila.addView(a.tileClon(tilesEdi[i][0], tilesEdi[i][1], null,
                        acentosEdi[i], false, accion, 210, 110, i == 4));
            }
            col.addView(fila);
        }

        // Selector de ámbito: global + rutas
        LinearLayout tarjetaAmbito = Ui.col(c);
        tarjetaAmbito.addView(Ui.tv(c, "Ámbito del diseño", 16, Tema.texto, true));
        LinearLayout fila = null;
        int i = 0;
        for (String[] ap : MapeoForense.APARTADOS) {
            // Todos los apartados mapeados son ámbito editable.
            if (i % 3 == 0) {
                fila = Ui.row(c);
                tarjetaAmbito.addView(fila);
            }
            final String id = ap[0];
            android.widget.Button btnAmbito = Ui.btn(c, ap[1], id.equals(apartadoSel), v -> {
                apartadoSel = id;
                a.irA("editor-diseno");
            });
            btnAmbito.setTextSize(11.5f * Tema.escalaTexto);
            btnAmbito.setMinLines(2);
            btnAmbito.setMaxLines(2);
            btnAmbito.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lpAmbito = Ui.lp(0,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            lpAmbito.weight = 1f;
            lpAmbito.setMargins(Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3));
            btnAmbito.setLayoutParams(lpAmbito);
            fila.addView(btnAmbito);
            i++;
        }
        if (i % 3 != 0 && fila != null) {
            for (int h = i % 3; h < 3; h++) fila.addView(Ui.hueco(c));
        }
        LinearLayout filaGlobal = Ui.row(c);
        filaGlobal.addView(Ui.btn(c, "Global (toda la app)", "global".equals(apartadoSel), v -> {
            apartadoSel = "global";
            a.irA("editor-diseno");
        }));
        tarjetaAmbito.addView(filaGlobal);
        tarjetaAmbito.addView(estado);
        tarjetaAmbito.addView(Ui.filaBotones(c,
                Ui.btn(c, "Restablecer este ámbito", false, v -> {
                    try {
                        org.json.JSONObject raiz = Diseno.overrides();
                        if ("global".equals(apartadoSel)) raiz.remove("global");
                        else {
                            org.json.JSONObject ap = raiz.optJSONObject("apartados");
                            if (ap != null) ap.remove(apartadoSel);
                        }
                        Diseno.guardarOverrides(raiz);
                        Ui.toast(c, "Ámbito " + apartadoSel + " restablecido");
                        a.refrescar();
                    } catch (Exception e) {
                        Ui.toast(c, "No se pudo restablecer: " + e.getMessage());
                    }
                })));
        tarjetaAmbito.addView(Ui.filaBotones(c,
                Ui.btn(c, "Aplicar diseño futurista", true, v -> {
                    Diseno.aplicarPresetFuturista();
                    Ui.toast(c, "Diseño futurista aplicado en toda la app");
                    a.refrescar();
                })));
        View vistaAmbito = Ui.tarjeta(c, tarjetaAmbito);

        // Vista previa con los tokens vigentes del ámbito
        LinearLayout previa = Ui.col(c);
        previa.addView(Ui.tv(c, "Vista previa · " + apartadoSel, 16, Tema.texto, true));
        previa.addView(Ui.tv(c, "Texto principal y texto secundario con la tipografía "
                + "y densidad vigentes.", 13, Tema.tenue, false));
        previa.addView(Ui.filaBotones(c,
                Ui.btn(c, "Botón primario", true, v -> Ui.toast(c, "Vista previa")),
                Ui.btn(c, "Botón secundario", false, v -> Ui.toast(c, "Vista previa")),
                Omega.chipEstado(c, "Estado", true)));
        View vistaPrevia = Ui.tarjeta(c, previa);
        col.addView(a.filaSub("Ámbito y vista previa", "Global o por apartado, con previa real",
                "Editor de diseño  ›  Ámbito y vista previa",
                () -> a.colSub(vistaAmbito, vistaPrevia)));

        // Ejemplo 3D realista: Filament PBR con tokens luz/exposición/
        // profundidad editables abajo; el resto de la UI es 2D con relieve
        // y no se finge 3D donde no lo hay.
        LinearLayout ejemplo3d = Ui.col(c);
        ejemplo3d.addView(Ui.tv(c, "Ejemplo 3D realista · Filament PBR", 16, Tema.texto, true));
        ejemplo3d.addView(Ui.tv(c, "Materiales del GLB con luces direccionales "
                + "cian/violeta, sombras según relieve y cámara con profundidad; "
                + "ajusta luz3d, exposicion3d y profundidad3d en los tokens.", 12.5f, Tema.tenue, false));
        ejemplo3d.addView(Motor3D.crear(c, 200));
        View vista3d = Ui.tarjeta(c, ejemplo3d);
        col.addView(a.filaSub("Ejemplo 3D", "Filament PBR real",
                "Editor de diseño  ›  Ejemplo 3D", () -> vista3d));

        // Tokens editables (v1.8.0: en subpantalla del diseño nuevo)
        LinearLayout bloqueTokens = Ui.col(c);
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
            bloqueTokens.addView(Ui.tarjeta(c, tarjeta));
        }
        col.addView(a.filaSub("Tokens editables",
                Diseno.TOKENS.length + " tokens con guardar y quitar sobrescritura",
                "Editor de diseño  ›  Tokens editables", () -> bloqueTokens));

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
                Ui.btn(c, "Importar desde archivo", false, v -> a.pedirArchivo((uri, nombre) -> {
                    try (java.io.InputStream in = c.getContentResolver().openInputStream(uri)) {
                        String s = Red.leerTexto(in);
                        int n = Diseno.importar(s);
                        Ui.toast(c, "Diseño importado de " + nombre + ": " + n + " tokens");
                        a.refrescar();
                    } catch (Exception e) {
                        Ui.toast(c, "No se pudo importar: " + e.getMessage());
                    }
                })),
                Ui.btn(c, "Compartir diseño", false, v -> {
                    try {
                        android.content.Intent intent = new android.content.Intent(
                                android.content.Intent.ACTION_SEND);
                        intent.setType("application/json");
                        intent.putExtra(android.content.Intent.EXTRA_TEXT,
                                Diseno.exportar().toString(2));
                        c.startActivity(android.content.Intent.createChooser(
                                intent, "Compartir diseño FreeLLMAPI"));
                    } catch (Exception e) {
                        Ui.toast(c, "No se pudo compartir: " + e.getMessage());
                    }
                }),
                Ui.btn(c, "Restablecer todo", false, v -> {
                    Diseno.guardarOverrides(null);
                    apartadoSel = "global";
                    Ui.toast(c, "Diseño restablecido al del tema");
                    a.refrescar();
                })));
        View vistaJson = Ui.tarjeta(c, tarjetaJson);
        col.addView(a.filaSub("Código / JSON", "Exportar, importar, compartir y restablecer",
                "Editor de diseño  ›  Código / JSON", () -> vistaJson));
        return Ui.scroll(c, col);
    }


    /** Diálogo de tokens de un grupo (020): mismo aplicar/guardar
     *  por ámbito que las tarjetas de tokens de abajo. */
    private static void dialogoTokens(final MainActivity a, String titulo,
                                      final String[] tokens) {
        Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        col.addView(Ui.tv(c, titulo + " · ámbito " + apartadoSel,
                16, Tema.texto, true));
        final EditText[] campos = new EditText[tokens.length];
        for (int i = 0; i < tokens.length; i++) {
            String desc = tokens[i];
            for (String[] t : Diseno.TOKENS)
                if (t[0].equals(tokens[i])) desc = t[0] + " · " + t[2]
                        + " (" + t[1] + ")";
            col.addView(Ui.tv(c, desc, 13, Tema.texto, true));
            campos[i] = Ui.input(c, "Valor: " + Diseno.valorActual(tokens[i]),
                    false);
            campos[i].setText(Diseno.valorActual(tokens[i]));
            col.addView(campos[i]);
        }
        android.widget.ScrollView scroll = new android.widget.ScrollView(c);
        scroll.addView(col);
        Ui.dialogo(c).setTitle(titulo).setView(scroll)
                .setPositiveButton("Guardar y aplicar", (d, w) -> {
                    int guardados = 0;
                    String invalidos = "";
                    for (int i = 0; i < tokens.length; i++) {
                        String valor = campos[i].getText().toString().trim();
                        if (valor.equals(Diseno.valorActual(tokens[i])))
                            continue;
                        if (!Diseno.aplicarToken(tokens[i], valor)) {
                            invalidos += " " + tokens[i];
                            continue;
                        }
                        Diseno.guardarToken(apartadoSel, tokens[i], valor);
                        guardados++;
                    }
                    Ui.toast(c, guardados + " token(s) guardados en "
                            + apartadoSel + (invalidos.isEmpty() ? ""
                            : " · no válidos:" + invalidos));
                    if (guardados > 0) a.refrescar();
                })
                .setNegativeButton("Cancelar", null).show();
    }

    /** Vista previa real con los tokens vigentes (020). */
    private static void dialogoPrevia(final MainActivity a) {
        Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        col.addView(Ui.tv(c, "Vista previa · " + apartadoSel,
                16, Tema.texto, true));
        col.addView(Ui.tv(c, "Texto principal y texto secundario con la "
                + "tipografía y densidad vigentes. Sobrescrituras "
                + "guardadas: " + contarOverrides() + ".",
                13, Tema.tenue, false));
        col.addView(Ui.filaBotones(c,
                Ui.btn(c, "Botón primario", true,
                        v -> Ui.toast(c, "Vista previa")),
                Ui.btn(c, "Botón secundario", false,
                        v -> Ui.toast(c, "Vista previa")),
                Omega.chipEstado(c, "Estado", true)));
        Ui.dialogo(c).setTitle("Vista previa").setView(col)
                .setPositiveButton("Cerrar", null).show();
    }

    /** Guardar diseño (020): exporta el JSON completo al portapapeles,
     *  igual que «Exportar (copiar)» de abajo. */
    private static void guardarDiseno(final MainActivity a) {
        Context c = a.ctx();
        try {
            String s = Diseno.exportar().toString(2);
            AgentePantalla.copiar(c, s);
            Ui.toast(c, "Diseño guardado y copiado (" + s.length()
                    + " caracteres · " + contarOverrides()
                    + " sobrescrituras)");
        } catch (Exception e) {
            Ui.toast(c, "No se pudo guardar: " + e.getMessage());
        }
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
