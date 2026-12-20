/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Ajustes → Acerca de la aplicación: licencia propia de Dujani y licencias
 * de terceros por función/componente, con textos completos en
 * assets/licenses/ accesibles sin conexión.
 */
public final class Licencias {
    private Licencias() {}

    // título, descripción, archivo en assets/licenses, URL de fuente (o "")
    private static final String[][] ENTRADAS = {
        {"Licencia propia de Dujani",
         "Código, interfaz, diseño y funciones propias de FreeLLMAPI Android. "
         + "© 2026 Dujani · Todos los derechos reservados, mismos términos que "
         + "SoundStickerStudio: sin uso, copia, modificación ni distribución "
         + "sin permiso previo y por escrito.",
         "LICENSE-DUJANI.txt", ""},
        {"Servidor FreeLLMAPI original · MIT",
         "Motor/router local adaptado dentro de la APK (assets/server.mjs). "
         + "Copyright (c) 2026 Tashfeen Ahmed. Esta aplicación es una app "
         + "Android derivada/adaptada de ese proyecto, no una bifurcación "
         + "(fork) de GitHub. Licencia MIT: conserva aviso de copyright y licencia.",
         "MIT-FreeLLMAPI.txt", "https://github.com/tashfeenahmed/freellmapi"},
        {"Node.js 24.24.0 ARM64 · MIT",
         "Runtime que ejecuta el servidor dentro de la app "
         + "(lib/arm64-v8a/libnode_exec.so). MIT y avisos de sus dependencias "
         + "incluidas, que conservan sus licencias.",
         "MIT-Node.txt", "https://github.com/nodejs/node"},
        {"OpenSSL · Apache License 2.0",
         "TLS/criptografía del runtime (libcryptofl.so, libsslfl.so).",
         "Apache-2.0.txt", "https://github.com/openssl/openssl"},
        {"ICU 79.1 · Unicode License",
         "Internacionalización del runtime (libicudatafl.so, libicui18nfl.so, libicuucfl.so).",
         "Unicode.txt", "https://github.com/unicode-org/icu"},
        {"c-ares · MIT",
         "DNS asíncrono del runtime (libcares.so).",
         "MIT-c-ares.txt", "https://github.com/c-ares/c-ares"},
        {"SQLite · Dominio público",
         "Base de datos local del servidor (libsqlite3.so). Sus autores lo "
         + "dedicaron al dominio público.",
         "SQLite.txt", "https://sqlite.org/copyright.html"},
        {"zlib · zlib License",
         "Compresión del runtime (libzfl.so).",
         "zlib.txt", "https://github.com/madler/zlib"},
        {"libc++ · Apache 2.0 con excepción LLVM",
         "Biblioteca C++ del runtime (libc++_shared.so).",
         "Apache-2.0-LLVM.txt", "https://github.com/llvm/llvm-project"},
        {"Certificados CA · Mozilla Public License 2.0",
         "Paquete de certificados raíz (assets/cert.pem), datos vía "
         + "ca-certificates de Termux.",
         "MPL-2.0.txt", "https://github.com/mozilla/pkipolicy"},
        {"proot 5.1.107.105 · GPLv3",
         "Terminal interna: enlaza el prefijo Termux sin root "
         + "(libproot.so, libproot-loader.so). GPLv3: al distribuirlo debe "
         + "ofrecerse el código fuente correspondiente; fuente en el enlace.",
         "GPL-3.0.txt", "https://github.com/termux/termux-packages"},
        {"libtalloc 2.5.0 · LGPLv3+",
         "Dependencia de proot (libtalloc.so). LGPLv3 o posterior; fuente en "
         + "termux-packages.",
         "LGPL-3.0.txt", "https://github.com/termux/termux-packages"},
        {"libandroid-shmem 0.7 · Apache License 2.0",
         "Memoria compartida para proot en Android (libandroid-shmem.so).",
         "Apache-2.0.txt", "https://github.com/termux/termux-packages"},
        {"Bootstrap y paquetes Termux · GPLv3 y licencias por paquete",
         "Descarga bajo demanda verificada por SHA-256 desde termux-packages "
         + "(bootstrap aarch64, apt/pkg y catálogo main; x11/root opcionales). "
         + "El conjunto se declara GPLv3 y cada paquete conserva su licencia; "
         + "los paquetes descargados incluyen su documentación de licencia en "
         + "el prefijo. Fuente y scripts de compilación en el enlace.",
         "GPL-3.0.txt", "https://github.com/termux/termux-packages"},
        {"Termux y complementos originales · GPLv3",
         "Proyectos de referencia de la Terminal interna: termux-app, "
         + "termux-api, termux-styling, termux-boot, termux-tasker, "
         + "termux-float y termux-widget, todos GPL-3.0 (termux-app contiene "
         + "además código de Terminal Emulator for Android bajo Apache 2.0). "
         + "Los módulos API/Styling/Boot/Tasker/Float/Widget de esta app son "
         + "implementaciones propias dentro de FreeLLMAPI; no se reclaman "
         + "derechos sobre el código original de Termux.",
         "GPL-3.0.txt", "https://github.com/termux/termux-app"},
        {"LeafFlasher (devvsid / sid_imp) · Apache License 2.0",
         "Opciones de flasheo Android-a-Android por USB OTG (Fastboot/"
         + "FastbootD, payload.bin, ADB Sideload, particiones, archivos y "
         + "herramientas) adaptadas como botones en Ecosistema Android. "
         + "Implementación propia en FreeLLMAPI a partir de las opciones "
         + "de ese proyecto; no se incluye su código. Apache License 2.0.",
         "Apache-2.0.txt", "https://github.com/devvsid/LeafFlasher"},
        {"Filament 1.71.6 + gltfio · Apache License 2.0",
         "Motor de renderizado 3D PBR (el motor de SceneView) usado de verdad "
         + "en el núcleo 3D de Inicio y Auditoría, con modelo glTF propio "
         + "(assets/models/omega-core.glb). Apache License 2.0.",
         "Apache-2.0.txt", "https://github.com/google/filament"},
        {"All Uncensored AI · MIT",
         "Catálogo de modelos GGUF para teléfono (data/models.json y "
         + "regla de RAM de PHONE.md) de 51bodila/all-uncensored-ai, "
         + "integrado en Inicio e IA local. No se ejecuta su install.sh "
         + "ni Ollama; los modelos se descargan de Hugging Face y "
         + "conservan la licencia de cada autor. Licencia MIT.",
         "MIT-AllUncensoredAI.txt", "https://github.com/51bodila/all-uncensored-ai"},
        {"Índice de avisos (NOTICES)",
         "Resumen de componentes y licencias incluido en la APK.",
         "NOTICES.txt", ""},
    };

    public static View crearAcerca(MainActivity a) {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.titulo(a, "Acerca de la aplicación"));
        c.addView(Ui.subtitulo(a, "FreeLLMAPI · " + Ui.version(a)));
        // 011 Acerca de: rejilla 3x3 exacta; versión real, sin v2.4.1 inventada.
        String[][] tilesAce = {
                {"asset_ace_version", "Versión", Ui.version(a)},
                {"asset_ace_desarrollador", "Desarrollador", "Dujani"},
                {"asset_ace_licencia", "Licencia", "Ver licencias"},
                {"asset_ace_repositorio", "Repositorio", "Código fuente"},
                {"asset_ace_creditos", "Créditos", "Comunidad"},
                {"asset_ace_actualizaciones", "Actualizaciones", "Buscar ahora"},
                {"asset_ace_privacidad", "Privacidad", "Tus datos"},
                {"asset_ace_terminos", "Términos", "Condiciones"},
                {"asset_ace_soporte", "Soporte", "Ayuda y contacto"}};
        for (int f = 0; f < 3; f++) {
            LinearLayout fila = a.filaTiles();
            for (int colI = 0; colI < 3; colI++) {
                int i = f * 3 + colI;
                View.OnClickListener accion;
                switch (i) {
                    case 0: accion = v -> Ui.toast(a, "FreeLLMAPI " + Ui.version(a)); break;
                    case 1: accion = v -> Ui.toast(a, "Desarrollador: Dujani"); break;
                    case 2: accion = v -> abrirLicencias(a); break;
                    case 3: accion = v -> {
                        try { a.startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/Dujani/FreeLLMAPI-Android"))); }
                        catch (Exception e) { Ui.toast(a, "No se pudo abrir: " + e.getMessage()); }
                    }; break;
                    case 4: accion = v -> abrirLicencias(a); break;
                    case 5: accion = v -> Actualizador.comprobar(a, true, null); break;
                    case 6: accion = v -> Ui.dialogo(a).setTitle("Privacidad")
                            .setMessage("Claves cifradas en el teléfono; el motor escucha solo "
                                    + "en 127.0.0.1. Nada se envía sin tu acción.")
                            .setPositiveButton("Cerrar", null).show(); break;
                    case 7: accion = v -> Ui.dialogo(a).setTitle("Términos")
                            .setMessage("Uso personal. Componentes de terceros con sus "
                                    + "licencias, listadas abajo.")
                            .setPositiveButton("Cerrar", null).show(); break;
                    default: accion = v -> Ui.toast(a,
                            "PRÓXIMAMENTE: soporte dentro de la app aún no existe");
                }
                fila.addView(a.tileClon(tilesAce[i][0], tilesAce[i][1], tilesAce[i][2],
                        Omega.CIAN, false, accion, 178, 84, i == 8));
            }
            c.addView(fila);
        }

        LinearLayout propia = Ui.col(a);
        propia.addView(Ui.tv(a, "FreeLLMAPI", 20, Tema.texto, true));
        propia.addView(Ui.tv(a, "Versión " + Ui.version(a) + " · motor local, modelos, chat, "
                + "claves, auditoría y Terminal Termux dentro de la aplicación.",
                14, Tema.tenue, false));
        propia.addView(Ui.tv(a, "© 2026 Dujani · Todos los derechos reservados",
                15, Omega.CIAN, true));
        propia.addView(Ui.tv(a, "El código, la interfaz, el diseño y las funciones "
                + "propias se rigen por los mismos términos que SoundStickerStudio. "
                + "Los componentes de terceros conservan sus propias licencias y "
                + "no se reclaman derechos reservados sobre ellos. Esta app es una "
                + "aplicación Android derivada/adaptada del servidor FreeLLMAPI "
                + "(MIT), no una bifurcación de GitHub.", 13, Tema.tenue, false));
        c.addView(Ui.tarjeta(a, propia));
        c.addView(a.filaSub("Licencias", "Componentes de terceros y obligaciones GPL/LGPL",
                "Acerca de  ›  Licencias", () -> bloqueLicencias(a)));
        return Ui.scroll(a, c);
    }

    private static void abrirLicencias(MainActivity a) {
        a.abrirSub("Licencias", "Acerca de  ›  Licencias", () -> bloqueLicencias(a));
    }

    private static View bloqueLicencias(MainActivity a) {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.titulo(a, "Licencias"));
        c.addView(Ui.subtitulo(a, "Toca cada componente para leer su licencia completa "
                + "dentro de la aplicación, sin conexión."));
        for (String[] e : ENTRADAS) {
            LinearLayout col = Ui.col(a);
            col.addView(Ui.tv(a, e[0], 16, Tema.texto, true));
            col.addView(Ui.tv(a, e[1], 13, Tema.tenue, false));
            col.addView(Ui.tv(a, "Leer licencia completa ›", 13, Omega.CIAN, true));
            View tarjeta = Ui.tarjeta(a, col);
            tarjeta.setOnClickListener(v -> a.mostrar(crearDetalle(a, e), "Licencias"));
            c.addView(tarjeta);
        }
        LinearLayout gpl = Ui.col(a);
        gpl.addView(Ui.tv(a, "Obligaciones GPL/LGPL", 16, Tema.texto, true));
        gpl.addView(Ui.tv(a, "proot, el bootstrap/paquetes de Termux y los proyectos "
                + "Termux originales se rigen por GPLv3 (libtalloc por LGPLv3+). Al "
                + "distribuir la APK con esos binarios debe acompañarse el texto de "
                + "la licencia —incluido aquí— y ofrecerse el código fuente "
                + "correspondiente: los enlaces de cada entrada llevan a los "
                + "repositorios oficiales donde está ese código y los scripts de "
                + "compilación. Si se publica esta APK fuera de uso personal, "
                + "conviene publicar también el código fuente correspondiente de "
                + "los componentes GPL/LGPL tal como se compilaron; esta pantalla "
                + "no finge que eso ya esté hecho.", 13, Tema.tenue, false));
        c.addView(Ui.tarjeta(a, gpl));
        return c;
    }

    private static View crearDetalle(MainActivity a, String[] e) {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.titulo(a, e[0]));
        c.addView(Ui.subtitulo(a, e[1]));
        if (!e[3].isEmpty()) {
            c.addView(Ui.btn(a, "Abrir código fuente / proyecto", true, v -> {
                try {
                    a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(e[3])));
                } catch (Exception ex) {
                    Ui.toast(a, "No se pudo abrir: " + ex.getMessage());
                }
            }));
        }
        LinearLayout col = Ui.col(a);
        android.widget.TextView texto = Ui.tv(a, leerAsset(a, "licenses/" + e[2]),
                12.5f, Tema.texto, false);
        texto.setTypeface(android.graphics.Typeface.MONOSPACE);
        texto.setTextIsSelectable(true);
        col.addView(texto);
        c.addView(Ui.tarjeta(a, col));
        return Ui.scroll(a, c);
    }

    public static String leerAsset(Activity a, String ruta) {
        try (InputStream in = a.getAssets().open(ruta);
             BufferedReader br = new BufferedReader(
                     new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String linea;
            while ((linea = br.readLine()) != null) sb.append(linea).append('\n');
            return sb.toString();
        } catch (Exception ex) {
            return "No se pudo leer " + ruta + " dentro de la APK: " + ex.getMessage();
        }
    }
}
