/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Mapeo forense completo de TODA la app (v1.4.3): estructura, funciones,
 * navegación, estados, datos, permisos, motores y diseño completo, sin
 * dejar apartado sin mapear. El catálogo estático enumera cada apartado;
 * la parte dinámica lee en vivo permisos/componentes del manifiesto,
 * claves de preferencias (solo nombres, nunca valores), estado de los
 * motores, tokens de diseño vigentes y el árbol de vistas real de la
 * pantalla actual (clase, texto, posición y tamaño en dp, rellenos,
 * pulsable/visible/activado, tipografía y color de texto).
 */
public final class MapeoForense {

    private MapeoForense() {
    }

    // id, nombre, tipo, navegación, función, estados/datos, permisos/motor
    public static final String[][] APARTADOS = {
            {"inicio", "Inicio", "ruta", "barra inferior", "Panel: servidor local/Android, acceso rápido, estado del motor", "MotorService.estado, hibrido, accesoRapido", "Motor Node 3001"},
            {"modelos", "Modelos", "ruta", "barra inferior", "Catálogo de modelos del motor, ordenar, usar en Chat", "modelosCache, orden", "API /api/models"},
            {"chat", "Chat", "ruta", "barra inferior", "Chat IA con modelo, modos Auditoría/Terminal", "mensajesChat, modeloChat", "API /v1/chat/completions"},
            {"claves", "Claves y proveedores", "ruta", "barra inferior", "Claves API por proveedor, IA local", "clavesCache cifradas en motor", "API /api/keys"},
            {"mas", "Más", "ruta", "barra inferior", "Índice único: 15 apartados en 5 grupos de 3 (IA y creación, Servidor y datos, Seguridad y terminal, Acceso y apariencia, Sistema), rejilla 3 columnas", "—", "—"},
            {"multimedia", "Multimedia", "ruta", "Más · IA y creación", "Imagen, Vídeo, Texto a voz, Transcripción, Embeddings", "herramientaMulti, modeloMulti, vozMulti", "API /v1 multimedia"},
            {"agentes", "Agentes", "ruta", "Más · IA y creación", "Agentes y flujos, endpoint, claves", "—", "API agentes"},
            {"analitica", "Analítica", "ruta", "Más · Servidor y datos", "Uso, latencia y costos por modelo/proveedor", "—", "API /api/analytics"},
            {"registros", "Registros", "ruta", "Más · Servidor y datos", "Logs del motor en vivo, copiar/exportar", "pausado, rango", "API /api/logs"},
            {"ajustes", "Ajustes", "ruta", "Más · Sistema", "Motor, seguridad, batería, copias, permisos, repositorio/actualizador (sin repetir enlaces de Más)", "repo, estado actualización", "Actualizador GitHub"},
            {"acerca", "Acerca de", "ruta", "Más · Sistema", "Versión, licencias, repositorio", "—", "Licencias"},
            {"temas", "Temas", "ruta", "Más · Acceso y apariencia", "7 temas, acento/fondo, relieve, esquinas, texto, densidad, barra", "tema, acento, fondo, relieve, esquinas, texto, densidad, barra, fondoPantalla", "Tema/Omega"},
            {"acceso-sistema", "Acceso del sistema", "ruta", "Más · Acceso y apariencia", "Root, Shizuku, identidad UID, paquetes por acceso", "accesoSistema, rutaAcceso, pkgsTor/Tailscale/Vpn", "Paquetes instalados"},
            {"hibrido", "Servidor híbrido", "ruta", "Más · Servidor y datos / Inicio", "Combinación FreeLLMAPI/online/Android, familias", "hibrido, pestanaHibrido", "Motor + proveedores"},
            {"acceso-rapido", "Acceso rápido", "ruta", "Más · Acceso y apariencia / Inicio", "Hasta 8 accesos de Inicio, ordenar/restablecer", "accesoRapido", "—"},
            {"ia-local", "IA local", "ruta", "Más · IA y creación / Claves", "Descargar modelos GGUF, activar servidor local Android", "modelosLocales, servidorLocalAndroidActivo, descarga 0-100", "Hugging Face; inferencia PRÓXIMAMENTE sin llama.cpp"},
            {"auditoria", "Auditoría / Pentesting", "ruta", "Más · Seguridad y terminal", "15 módulos de auditoría + GLOBAL CVE", "hallazgos, cve_servidor", "CveSync OSV/KEV/EPSS/NVD/GitHub/CIRCL/EUVD"},
            {"terminal", "Terminal", "ruta", "Más · Seguridad y terminal", "Consola IA+Terminal, IA+Manual, Manual; distros, apt, estilo", "terminal_*, termux_*", "proot/Termux interno, Api chat"},
            {"agente-pantalla", "Agente de pantalla y mapeo forense", "ruta", "Más · Seguridad y terminal", "Describe y actúa sobre la pantalla, mapea toda la app, IA seleccionable", "ia_mapeo", "Árbol de vistas; IA FreeLLMAPI/online/local"},
            {"editor-diseno", "Editor de diseño", "ruta", "Más · Sistema", "Editar tokens de diseño global/por apartado, exportar/importar JSON, aplicar en vivo", "diseno_overrides", "Diseno/Tema/Omega/Ui"},
            {"auditoria:Android", "Auditoría · Android", "modulo-auditoria", "Auditoría", "APK, apps instaladas, ecosistema Android, identificación", "hallazgos", "PackageManager, análisis APK"},
            {"auditoria:iPhone/iOS", "Auditoría · iPhone/iOS", "modulo-auditoria", "Auditoría", "IPA, entitlements, ecosistema iOS", "hallazgos", "Análisis IPA"},
            {"auditoria:Red", "Auditoría · Red", "modulo-auditoria", "Auditoría", "Escaneo TCP, dispositivos, puertos", "hallazgos", "Sockets, interfaces"},
            {"auditoria:Web/API", "Auditoría · Web/API", "modulo-auditoria", "Auditoría", "TLS, cabeceras, CORS, cookies, petición manual", "hallazgos", "Red.abrir HTTP"},
            {"auditoria:Linux", "Auditoría · Linux", "modulo-auditoria", "Auditoría", "ELF, hash, puertos, permisos", "hallazgos", "Análisis de archivo"},
            {"auditoria:Windows EXE", "Auditoría · Windows EXE", "modulo-auditoria", "Auditoría", "PE, DLL, firma", "hallazgos", "Análisis de archivo"},
            {"auditoria:Código", "Auditoría · Código", "modulo-auditoria", "Auditoría", "Secretos, SAST", "hallazgos", "Análisis de archivo"},
            {"auditoria:Nube/IoT", "Auditoría · Nube/IoT", "modulo-auditoria", "Auditoría", "Firmware, IoT, nube", "hallazgos", "Análisis de archivo"},
            {"auditoria:Depuración USB", "Auditoría · Depuración USB", "modulo-auditoria", "Auditoría", "ADB, fastboot", "hallazgos", "PRÓXIMAMENTE ADB sin capacidad real"},
            {"auditoria:Depuración inalámbrica", "Auditoría · Depuración inalámbrica", "modulo-auditoria", "Auditoría", "Wi-Fi ADB, emparejar", "hallazgos", "PRÓXIMAMENTE emparejamiento"},
            {"auditoria:Conexión USB universal", "Auditoría · USB universal", "modulo-auditoria", "Auditoría", "Todo auditar, dispositivos USB", "hallazgos", "UsbManager"},
            {"auditoria:Terminal", "Auditoría · Terminal", "modulo-auditoria", "Auditoría", "Shell segura de auditoría", "hallazgos", "Terminal"},
            {"auditoria:Hallazgos", "Auditoría · Hallazgos", "modulo-auditoria", "Auditoría", "Hallazgos, GLOBAL CVE, exportar informe", "hallazgos", "CveDb/CveSync"},
            {"auditoria:Plan", "Auditoría · Plan", "modulo-auditoria", "Auditoría", "Metodología", "—", "—"},
            {"auditoria:Flujo", "Auditoría · Flujo", "modulo-auditoria", "Auditoría", "Automatización", "—", "—"},
            {"terminal:ia_terminal", "Terminal · IA+Terminal", "modo-terminal", "Terminal", "La IA ejecuta comandos con confirmación según flujo", "terminal_historial, terminal_cwd", "Api chat + proot"},
            {"terminal:ia_manual", "Terminal · IA+Manual", "modo-terminal", "Terminal", "La IA sugiere, el usuario confirma", "terminal_historial", "Api chat"},
            {"terminal:manual", "Terminal · Manual", "modo-terminal", "Terminal", "Control total manual", "terminal_historial, terminal_cwd", "proot/Termux interno"},
            {"terminal:distros", "Terminal · Distros", "subapartado", "Terminal", "Descargar rootfs con progreso 0-100, ejecutar PRÓXIMAMENTE sin lanzador", "distro_<id>, terminal_distro", "Red.descargar; proot"},
            {"terminal:paquetes", "Terminal · Paquetes/apt", "subapartado", "Terminal", "apt/pkg del Termux interno, selección de paquetes/comandos", "terminal_paquetes_sel, terminal_comandos_sel/custom", "Bootstrap Termux"},
            {"terminal:estilo", "Terminal · Estilo", "subapartado", "Terminal", "Colores/fuentes/teclas extra descargables con progreso", "termux_estilo_*", "Red.descargarBytes"},
            {"terminal:sesiones", "Terminal · Sesiones", "subapartado", "Terminal", "Sesiones de consola, historial, cwd", "terminal_historial, terminal_cwd", "TermuxSesionService"},
            {"multimedia:Imagen", "Multimedia · Imagen", "subapartado", "Multimedia", "Generar imágenes", "modeloMulti", "API /v1/images"},
            {"multimedia:Vídeo", "Multimedia · Vídeo", "subapartado", "Multimedia", "Generar vídeo", "modeloMulti", "API multimedia"},
            {"multimedia:Texto a voz", "Multimedia · Texto a voz", "subapartado", "Multimedia", "TTS con voz elegida", "vozMulti", "API /v1/audio"},
            {"multimedia:Transcripción", "Multimedia · Transcripción", "subapartado", "Multimedia", "Transcribir audio elegido", "—", "API /v1/audio"},
            {"multimedia:Embeddings", "Multimedia · Embeddings", "subapartado", "Multimedia", "Vectorizar texto", "—", "API /v1/embeddings"},
            {"servicio:motor", "Servicio motor Node", "motor", "Inicio/Ajustes", "Servidor FreeLLMAPI interno, notificación, salud /api/ping", "MotorService.estado/fase", "Node ARM64 puerto " + Red.PUERTO_MOTOR},
            {"servicio:cve", "Servicio GLOBAL CVE", "motor", "Auditoría", "Sincronización CVE programada y manual", "cve_servidor, consentimiento", "CveSyncService"},
            {"servicio:termux", "Termux interno", "motor", "Terminal", "Bootstrap, proot, API/boot/widget/flotante/Tasker", "termux_*", "jniLibs proot, TermuxApi"},
            {"motor:filament", "Motor 3D Filament", "motor", "Inicio/Temas", "Escena 3D real dentro de la APK", "—", "Filament 1.71.6"},
            {"sistema:actualizador", "Actualizador", "sistema", "Ajustes/Acerca", "Comprobar GitHub, descargar APK 0-100, instalar si acepta", "repo, estado, instalar pendiente", "Red, instalador Android"},
            {"sistema:widget-flotante", "Widget y flotante", "sistema", "Launcher", "Widget Termux, ventana flotante, boot, Tasker", "termux_boot_activo", "Permiso superposición"},
    };

    /** Apartados mapeados frente al total del catálogo. */
    public static int totalApartados() {
        return APARTADOS.length;
    }

    /** JSON forense completo de la app en este momento. */
    public static JSONObject mapear(MainActivity a) throws Exception {
        Context c = a.ctx();
        JSONObject raiz = new JSONObject();
        raiz.put("formato", "freellmapi-mapeo-forense-v1");
        raiz.put("generadoMs", System.currentTimeMillis());
        raiz.put("pantallaActual", a.seccionActualPublica());

        JSONObject app = new JSONObject();
        PackageManager pm = c.getPackageManager();
        PackageInfo pi = pm.getPackageInfo(c.getPackageName(),
                PackageManager.GET_PERMISSIONS | PackageManager.GET_ACTIVITIES
                        | PackageManager.GET_SERVICES | PackageManager.GET_RECEIVERS
                        | PackageManager.GET_PROVIDERS);
        app.put("paquete", c.getPackageName());
        app.put("version", pi.versionName);
        app.put("versionCode", Build.VERSION.SDK_INT >= 28
                ? pi.getLongVersionCode() : pi.versionCode);
        app.put("androidSdk", Build.VERSION.SDK_INT);
        app.put("dispositivo", Build.MANUFACTURER + " " + Build.MODEL);
        raiz.put("app", app);

        JSONArray permisos = new JSONArray();
        if (pi.requestedPermissions != null) {
            for (int i = 0; i < pi.requestedPermissions.length; i++) {
                JSONObject p = new JSONObject();
                p.put("permiso", pi.requestedPermissions[i]);
                p.put("concedido", c.checkSelfPermission(pi.requestedPermissions[i])
                        == PackageManager.PERMISSION_GRANTED);
                permisos.put(p);
            }
        }
        raiz.put("permisos", permisos);

        JSONObject componentes = new JSONObject();
        componentes.put("actividades", nombres(pi.activities));
        componentes.put("servicios", nombres(pi.services));
        componentes.put("receptores", nombres(pi.receivers));
        componentes.put("proveedores", nombres(pi.providers));
        raiz.put("componentesManifiesto", componentes);

        JSONArray apartados = new JSONArray();
        for (String[] ap : APARTADOS) {
            JSONObject o = new JSONObject();
            o.put("id", ap[0]);
            o.put("nombre", ap[1]);
            o.put("tipo", ap[2]);
            o.put("navegacion", ap[3]);
            o.put("funcion", ap[4]);
            o.put("estadosDatos", ap[5]);
            o.put("permisosMotor", ap[6]);
            apartados.put(o);
        }
        raiz.put("apartados", apartados);
        raiz.put("apartadosMapeados", APARTADOS.length);
        raiz.put("apartadosTotal", APARTADOS.length);

        JSONObject motores = new JSONObject();
        motores.put("motorNode", MotorService.estado + " · " + MotorService.fase
                + " · " + Red.BASE_MOTOR);
        motores.put("filament3d", "1.71.6 dentro de la APK");
        motores.put("proot", new File(c.getApplicationInfo().nativeLibraryDir,
                "libproot.so").exists() ? "libproot.so presente" : "sin libproot.so");
        motores.put("termuxInterno", Prefs.get(Prefs.K_TERMUX_ESTRATEGIA, "sin estrategia")
                + " · bootstrap " + Prefs.get(Prefs.K_TERMUX_BOOTSTRAP_VERSION, "sin instalar"));
        motores.put("globalCve", "OSV/CISA KEV/FIRST EPSS/NVD/GitHub Advisory/CIRCL/EUVD");
        motores.put("iaLocal", "modelos GGUF descargables; inferencia PRÓXIMAMENTE (falta llama.cpp)");
        raiz.put("motores", motores);

        JSONArray claves = new JSONArray();
        for (Field f : Prefs.class.getFields()) {
            if (f.getName().startsWith("K_")) {
                claves.put(f.getName() + "=" + f.get(null));
            }
        }
        raiz.put("clavesPreferenciasSoloNombres", claves);

        raiz.put("diseno", Diseno.exportar());
        raiz.put("arbolPantallaActual", arbol(a, a.vistaActualPublica(), 0));
        return raiz;
    }

    private static JSONArray nombres(Object[] infos) {
        JSONArray arr = new JSONArray();
        if (infos == null) return arr;
        for (Object o : infos) {
            if (o instanceof ActivityInfo) arr.put(((ActivityInfo) o).name);
            else if (o instanceof ServiceInfo) arr.put(((ServiceInfo) o).name);
            else if (o instanceof ProviderInfo) arr.put(((ProviderInfo) o).name);
        }
        return arr;
    }

    /** Árbol de vistas real: jerarquía, medidas, posición, estados, tipografía. */
    public static JSONObject arbol(Context c, View v, int profundidad) throws Exception {
        JSONObject o = new JSONObject();
        if (v == null) return o;
        float densidad = c.getResources().getDisplayMetrics().density;
        o.put("clase", v.getClass().getSimpleName());
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        o.put("xDp", Math.round(loc[0] / densidad));
        o.put("yDp", Math.round(loc[1] / densidad));
        o.put("anchoDp", Math.round(v.getWidth() / densidad));
        o.put("altoDp", Math.round(v.getHeight() / densidad));
        o.put("rellenoDp", Math.round(v.getPaddingLeft() / densidad) + ","
                + Math.round(v.getPaddingTop() / densidad) + ","
                + Math.round(v.getPaddingRight() / densidad) + ","
                + Math.round(v.getPaddingBottom() / densidad));
        o.put("visible", v.getVisibility() == View.VISIBLE);
        o.put("activado", v.isEnabled());
        o.put("pulsable", v.isClickable());
        o.put("enfocado", v.isFocused());
        o.put("alfa", v.getAlpha());
        o.put("elevacionDp", Math.round(v.getElevation() / densidad));
        if (v.getBackground() != null) {
            o.put("fondo", v.getBackground().getClass().getSimpleName());
        }
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            CharSequence texto = t.getText();
            o.put("texto", texto == null ? "" : texto.toString());
            o.put("tamanoTextoSp", Math.round(t.getTextSize()
                    / c.getResources().getDisplayMetrics().scaledDensity * 10) / 10.0);
            o.put("colorTexto", Diseno.hex(t.getCurrentTextColor()));
            o.put("negrita", t.getTypeface() != null && t.getTypeface().isBold());
        }
        if (v instanceof ViewGroup && profundidad < 14) {
            ViewGroup g = (ViewGroup) v;
            JSONArray hijos = new JSONArray();
            for (int i = 0; i < g.getChildCount(); i++) {
                hijos.put(arbol(c, g.getChildAt(i), profundidad + 1));
            }
            o.put("hijos", hijos);
        }
        return o;
    }

    /** Resumen legible del árbol: textos y pulsables de la pantalla actual. */
    public static List<String> textosPantalla(View v, boolean soloPulsables) {
        List<String> out = new ArrayList<>();
        recoger(v, soloPulsables, out);
        return out;
    }

    private static void recoger(View v, boolean soloPulsables, List<String> out) {
        if (v == null || v.getVisibility() != View.VISIBLE) return;
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.toString().trim().length() > 0
                    && (!soloPulsables || v.isClickable())) {
                out.add(t.toString().trim());
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                recoger(g.getChildAt(i), soloPulsables, out);
            }
        }
    }

    /** Busca una vista pulsable cuyo texto contenga el fragmento. */
    public static View buscarPulsable(View v, String fragmento) {
        if (v == null || v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof TextView && v.isClickable()) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.toString().toLowerCase().contains(fragmento.toLowerCase())) {
                return v;
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = buscarPulsable(g.getChildAt(i), fragmento);
                if (r != null) return r;
            }
        }
        return null;
    }
}
