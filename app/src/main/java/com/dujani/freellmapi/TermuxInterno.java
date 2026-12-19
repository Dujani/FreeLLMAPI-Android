/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.system.Os;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Termux completo DENTRO de FreeLLMAPI (com.dujani.freellmapi), sin depender
 * del Termux instalado ni de apps extra (api/styling/boot/tasker/float/widget
 * son módulos internos de esta app).
 *
 * Bootstrap oficial aarch64 de termux/termux-packages (GPLv3 el conjunto;
 * cada paquete conserva su licencia):
 *   versión  bootstrap-2026.12.13-r1+apt.android-7
 *   URL      https://github.com/termux/termux-packages/releases/download/
 *            bootstrap-2026.12.13-r1%2Bapt.android-7/bootstrap-aarch64.zip
 *   tamaño   33.134.919 bytes (descarga bajo demanda verificada; si el
 *            coordinador lo incluye como asset bootstrap-aarch64.zip se usa
 *            ese, con la misma verificación SHA-256)
 *   SHA-256  0a8e54d74183e906585d81e00fb12366b0ded42deb1ff19d43ca3250cb5d1639
 * Verificado descargándolo y ejecutándolo en prefijo simulado con proot en
 * el Termux de Dujani (bash 5.3.20, apt update, apt install hello tree).
 *
 * El problema de fondo: los binarios/paquetes Termux llevan el prefijo
 * /data/data/com.termux/files/usr grabado (shebangs, RUNPATH, rutas apt/dpkg
 * y rutas dentro de cada .deb). Además esta app apunta a targetSdk 36 y
 * Android impide ejecutar (execve) archivos en directorios escribibles de la
 * app (W^X/SELinux desde Android 10 para targetSdk >= 29).
 *
 * Solución aplicada, en orden de preferencia (sonda real con marcador):
 *  1. proot nativo: libproot.so + libproot-loader.so en nativeLibraryDir
 *     (jniLibs, ejecutables por ser librerías nativas empaquetadas) enlaza
 *     files/termux/usr -> /data/data/com.termux/files/usr y
 *     files/termux/home -> /data/data/com.termux/files/home. El loader de
 *     proot carga los ELF invitados en espacio de usuario, sin execve sobre
 *     datos escribibles. Con esto shebangs/RUNPATH/apt/dpkg funcionan sin
 *     parchear nada: apt/pkg reales contra termux-packages main (+x11/root
 *     opcionales), postinst incluidos.
 *  2. proot en el prefijo (si existe usr/bin/proot) lanzado vía
 *     /system/bin/linker64 o directo, según lo que la sonda demuestre.
 *  3. bash del bootstrap vía linker64 o directo con PREFIX/HOME/
 *     LD_LIBRARY_PATH reales: shell y binarios del bootstrap; los scripts
 *     con shebang /data/data/com.termux/... hay que invocarlos con
 *     «bash script» y apt/pkg NO se fingen (PRÓXIMAMENTE sin proot).
 *  4. Sin bootstrap: la terminal sigue con /system/bin/sh (Terminal.java).
 *
 * Lo que NO se puede prometer sin probarlo en el dispositivo con esta APK:
 * que la estrategia 1/2/3 pase en Android 16 con targetSdk 36. La sonda lo
 * comprueba en tiempo real y el diagnóstico dice cuál funcionó; nunca se
 * declara éxito sin el marcador FLAPI_OK de un bash real.
 */
public final class TermuxInterno {

    private TermuxInterno() {}

    public static final String BOOTSTRAP_VERSION = "bootstrap-2026.12.13-r1+apt.android-7";
    public static final String BOOTSTRAP_URL =
            "https://github.com/termux/termux-packages/releases/download/"
                    + "bootstrap-2026.12.13-r1%2Bapt.android-7/bootstrap-aarch64.zip";
    public static final String BOOTSTRAP_SHA256 =
            "0a8e54d74183e906585d81e00fb12366b0ded42deb1ff19d43ca3250cb5d1639";
    public static final long BOOTSTRAP_BYTES = 33134919L;

    public static final String GUEST_PREFIX = "/data/data/com.termux/files/usr";
    public static final String GUEST_HOME = "/data/data/com.termux/files/home";

    public static final String E_PROOT_NATIVO = "proot-nativo";
    public static final String E_PROOT_PREFIJO_LINKER = "proot-prefijo-linker";
    public static final String E_PROOT_PREFIJO = "proot-prefijo";
    public static final String E_BASH_LINKER = "bash-linker";
    public static final String E_BASH_DIRECTO = "bash-directo";
    public static final String E_NINGUNA = "ninguna";

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile String estrategiaCache;
    private static volatile boolean instalando = false;

    public interface Progreso {
        /** pct 0-100, bytes hechos/total de la fase y nombre de la fase. */
        void avance(int pct, long hechos, long total, String fase);
    }

    public static final class Resultado {
        public final int exit;
        public final String salida;
        Resultado(int exit, String salida) { this.exit = exit; this.salida = salida; }
    }

    // ------------------------------------------------------------------ rutas

    public static File base(Context ctx) {
        return new File(ctx.getFilesDir(), "termux");
    }

    public static File prefix(Context ctx) {
        return new File(base(ctx), "usr");
    }

    public static File home(Context ctx) {
        return new File(base(ctx), "home");
    }

    public static boolean instalado(Context ctx) {
        return new File(prefix(ctx), "bin/bash").isFile()
                && new File(prefix(ctx), "bin/apt").isFile();
    }

    public static boolean usarInterno(Context ctx) {
        return instalado(ctx) && Prefs.getBool("termux_usar_interno", true);
    }

    private static File prootNativo(Context ctx) {
        String dir = ctx.getApplicationInfo().nativeLibraryDir;
        if (dir == null) return null;
        File f = new File(dir, "libproot.so");
        return f.isFile() ? f : null;
    }

    private static File loaderNativo(Context ctx) {
        String dir = ctx.getApplicationInfo().nativeLibraryDir;
        if (dir == null) return null;
        File f = new File(dir, "libproot-loader.so");
        return f.isFile() ? f : null;
    }

    public static boolean hayProotNativo(Context ctx) {
        return prootNativo(ctx) != null && loaderNativo(ctx) != null;
    }

    // ------------------------------------------------------------- procesos

    private static void entornoGuest(Map<String, String> env, boolean proot,
                                     Context ctx) {
        String prefijo = proot ? GUEST_PREFIX : prefix(ctx).getAbsolutePath();
        String casa = proot ? GUEST_HOME : home(ctx).getAbsolutePath();
        env.put("PREFIX", prefijo);
        env.put("HOME", casa);
        env.put("PATH", prefijo + "/bin:/system/bin");
        env.put("LD_LIBRARY_PATH", prefijo + "/lib");
        env.put("TMPDIR", prefijo + "/tmp");
        env.put("TERM", "xterm-256color");
        env.put("LANG", "C.UTF-8");
        env.put("ANDROID_DATA", "/data");
        env.put("ANDROID_ROOT", "/system");
        env.put("EXTERNAL_STORAGE", "/sdcard");
        env.put("FREELLMAPI_TERMUX", "1");
        env.put("SSL_CERT_FILE", prefijo + "/etc/tls/cert.pem");
        env.put("TERMUX_VERSION", "interno-freellmapi");
        env.remove("LD_PRELOAD");
    }

    /**
     * Construye el argv para una estrategia. comando == null → bash
     * interactivo por stdin (sesiones); si no, bash -lc comando.
     */
    private static List<String> argv(Context ctx, String estrategia,
                                     String comando, String cwdGuest) {
        List<String> a = new ArrayList<>();
        boolean proot = estrategia.startsWith("proot");
        String prefijo = proot ? GUEST_PREFIX : prefix(ctx).getAbsolutePath();
        String bash = prefijo + "/bin/bash";
        if (proot) {
            File binario;
            if (E_PROOT_NATIVO.equals(estrategia)) {
                binario = prootNativo(ctx);
                a.add(binario.getAbsolutePath());
            } else if (E_PROOT_PREFIJO_LINKER.equals(estrategia)) {
                a.add("/system/bin/linker64");
                a.add(new File(prefix(ctx), "bin/proot").getAbsolutePath());
            } else {
                a.add(new File(prefix(ctx), "bin/proot").getAbsolutePath());
            }
            a.add("--link2symlink");
            // Raíz falsa: apt/dpkg no intentan bajar a usuario _apt (que no
            // existe en el prefijo) ni chown fuera del sandbox de la app.
            a.add("-0");
            a.add("-b"); a.add(prefix(ctx).getAbsolutePath() + ":" + GUEST_PREFIX);
            a.add("-b"); a.add(home(ctx).getAbsolutePath() + ":" + GUEST_HOME);
            // El bootstrap trae rutas /data/data/com.termux/... y Android
            // también resuelve /data/user/0/...: enlazar ambas al prefijo
            // interno com.dujani.freellmapi para que el método https de apt
            // (y shebangs/certificados) se ejecute dentro de la app.
            a.add("-b"); a.add(prefix(ctx).getAbsolutePath()
                    + ":/data/user/0/com.termux/files/usr");
            a.add("-b"); a.add(home(ctx).getAbsolutePath()
                    + ":/data/user/0/com.termux/files/home");
            a.add("-b"); a.add("/system:/system");
            a.add("-b"); a.add("/dev:/dev");
            a.add("-b"); a.add("/proc:/proc");
            if (new File("/sdcard").canRead()) { a.add("-b"); a.add("/sdcard:/sdcard"); }
            a.add("-w"); a.add(cwdGuest == null ? GUEST_HOME : cwdGuest);
            // env -i dentro del invitado: el entorno del anfitrión (proot)
            // necesita TMPDIR/LD_LIBRARY_PATH reales y el invitado los suyos.
            a.add(GUEST_PREFIX + "/bin/env");
            a.add("-i");
            java.util.Map<String, String> env = new java.util.LinkedHashMap<>();
            entornoGuest(env, true, ctx);
            for (Map.Entry<String, String> e : env.entrySet()) {
                a.add(e.getKey() + "=" + e.getValue());
            }
            a.add(bash);
        } else if (E_BASH_LINKER.equals(estrategia)) {
            a.add("/system/bin/linker64");
            a.add(bash);
        } else {
            a.add(bash);
        }
        if (comando == null) {
            a.add("-l");
        } else {
            a.add("-lc");
            a.add(comando);
        }
        return a;
    }

    private static ProcessBuilder constructor(Context ctx, String estrategia,
                                              String comando, String cwdGuest) {
        // proot necesita TMPDIR real existente; sin él la sonda caía a bash
        // sin proot y apt moría por el shebang com.termux (visto en captura).
        //noinspection ResultOfMethodCallIgnored
        new File(prefix(ctx), "tmp").mkdirs();
        //noinspection ResultOfMethodCallIgnored
        home(ctx).mkdirs();
        ProcessBuilder pb = new ProcessBuilder(argv(ctx, estrategia, comando, cwdGuest));
        Map<String, String> env = pb.environment();
        env.clear();
        env.put("PATH", "/system/bin");
        env.put("HOME", home(ctx).getAbsolutePath());
        env.put("TMPDIR", new File(prefix(ctx), "tmp").getAbsolutePath());
        env.put("TERM", "xterm-256color");
        env.put("LANG", "C.UTF-8");
        if (estrategia.startsWith("proot")) {
            File loader = E_PROOT_NATIVO.equals(estrategia)
                    ? loaderNativo(ctx)
                    : new File(prefix(ctx), "libexec/proot/loader");
            if (loader != null) env.put("PROOT_LOADER", loader.getAbsolutePath());
            String nativo = ctx.getApplicationInfo().nativeLibraryDir;
            env.put("LD_LIBRARY_PATH",
                    (nativo == null ? "" : nativo + ":")
                            + prefix(ctx).getAbsolutePath() + "/lib");
            pb.directory(home(ctx));
        } else {
            entornoGuest(env, false, ctx);
            File cwdReal = realDesdeGuest(ctx, cwdGuest);
            pb.directory(cwdReal.isDirectory() ? cwdReal : home(ctx));
        }
        pb.redirectErrorStream(true);
        return pb;
    }

    /** Ruta real equivalente a una ruta invitada (para cwd sin proot). */
    public static File realDesdeGuest(Context ctx, String cwdGuest) {
        if (cwdGuest == null) return home(ctx);
        if (cwdGuest.equals(GUEST_HOME) || cwdGuest.startsWith(GUEST_HOME + "/")) {
            return new File(home(ctx), cwdGuest.substring(GUEST_HOME.length()));
        }
        if (cwdGuest.equals(GUEST_PREFIX) || cwdGuest.startsWith(GUEST_PREFIX + "/")) {
            return new File(prefix(ctx), cwdGuest.substring(GUEST_PREFIX.length()));
        }
        return home(ctx);
    }

    /** Ruta invitada equivalente a una ruta real dentro de home/prefix. */
    public static String guestDesdeReal(Context ctx, File real) {
        if (real == null) return GUEST_HOME;
        String p = real.getAbsolutePath();
        String casa = home(ctx).getAbsolutePath();
        String prefijo = prefix(ctx).getAbsolutePath();
        if (p.equals(casa) || p.startsWith(casa + "/")) {
            return GUEST_HOME + p.substring(casa.length());
        }
        if (p.equals(prefijo) || p.startsWith(prefijo + "/")) {
            return GUEST_PREFIX + p.substring(prefijo.length());
        }
        return GUEST_HOME;
    }

    /**
     * Sonda real de estrategias (hilo de fondo): ejecuta un bash del
     * bootstrap y exige el marcador. Cachea el resultado por versión.
     */
    /** Repara prefijos ya extraídos sin bit x en métodos apt/builtins. */
    private static void repararPermisos(Context ctx) {
        for (String d : new String[]{"bin", "sbin", "libexec", "lib/apt", "lib/bash"}) {
            repararDir(new File(prefix(ctx), d));
        }
    }

    private static void repararDir(File f) {
        File[] hijos = f.listFiles();
        if (hijos == null) return;
        for (File h : hijos) {
            if (h.isDirectory()) repararDir(h);
            else try { Os.chmod(h.getAbsolutePath(), 0700); }
            catch (Exception ignored) {}
        }
    }

    public static String detectarEstrategia(Context ctx) {
        if (!instalado(ctx)) return E_NINGUNA;
        repararPermisos(ctx);
        aplicarConfigApt(ctx);
        if (estrategiaCache != null) return estrategiaCache;
        String guardada = Prefs.get("termux_estrategia", "");
        String versionGuardada = Prefs.get("termux_estrategia_version", "");
        // Una estrategia sin proot cacheada (bash-linker/bash-directo) ya no
        // se acepta a ciegas si hay proot nativo: apt/pkg morirían por el
        // shebang /data/data/com.termux/... (error visto en el RedMagic).
        if (guardada != null && !guardada.isEmpty()
                && BOOTSTRAP_VERSION.equals(versionGuardada)
                && !E_NINGUNA.equals(guardada)
                && (esProot(guardada) || !hayProotNativo(ctx))) {
            estrategiaCache = guardada;
            return guardada;
        }
        List<String> candidatas = new ArrayList<>();
        if (hayProotNativo(ctx)) candidatas.add(E_PROOT_NATIVO);
        if (new File(prefix(ctx), "bin/proot").isFile()) {
            candidatas.add(E_PROOT_PREFIJO_LINKER);
            candidatas.add(E_PROOT_PREFIJO);
        }
        candidatas.add(E_BASH_LINKER);
        candidatas.add(E_BASH_DIRECTO);
        StringBuilder sonda = new StringBuilder();
        for (String estrategia : candidatas) {
            try {
                // Sonda estricta: bash Y apt ejecutables. Antes bastaba
                // FLAPI_OK y una estrategia sin proot dejaba apt roto.
                Resultado r = ejecutarCon(ctx, estrategia,
                        "echo FLAPI_OK; echo \"bash=$BASH_VERSION\"; "
                                + "apt --version 2>&1 | head -1; "
                                + "command -v apt pkg dpkg | wc -l; "
                                + "test -x $PREFIX/lib/apt/methods/https "
                                + "&& test -x $PREFIX/lib/apt/methods/gpgv "
                                + "&& echo METODOS_OK",
                        GUEST_HOME, 20000);
                boolean aptOk = r.salida.contains("apt ") || r.salida.contains("apt\n");
                sonda.append("[").append(estrategia).append(" exit ")
                        .append(r.exit).append("] ")
                        .append(r.salida.trim().replace("\n", " | ")).append("\n");
                if (r.salida.contains("FLAPI_OK") && (aptOk || !esProot(estrategia))) {
                    // Sin proot solo se acepta como último recurso para la
                    // consola; apt/pkg se declaran PRÓXIMAMENTE con motivo.
                    if (esProot(estrategia) && !aptOk) continue;
                    estrategiaCache = estrategia;
                    Prefs.put("termux_estrategia", estrategia);
                    Prefs.put("termux_estrategia_version", BOOTSTRAP_VERSION);
                    Prefs.put("termux_sonda_log", sonda.toString());
                    return estrategia;
                }
            } catch (Exception e) {
                sonda.append("[").append(estrategia).append("] error: ")
                        .append(e.getMessage()).append("\n");
            }
        }
        Prefs.put("termux_sonda_log", sonda.toString());
        estrategiaCache = E_NINGUNA;
        return E_NINGUNA;
    }

    public static void invalidarEstrategia() {
        estrategiaCache = null;
        Prefs.put("termux_estrategia", "");
    }

    private static Resultado ejecutarCon(Context ctx, String estrategia,
                                         String comando, String cwdGuest,
                                         long timeoutMs) throws Exception {
        Process p = constructor(ctx, estrategia, comando, cwdGuest).start();
        StringBuilder salida = new StringBuilder();
        Thread lector = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(
                    p.getInputStream(), StandardCharsets.UTF_8))) {
                char[] buf = new char[4096];
                int n;
                while ((n = br.read(buf)) != -1) {
                    synchronized (salida) {
                        salida.append(buf, 0, n);
                        if (salida.length() > 200_000) {
                            salida.delete(0, salida.length() - 200_000);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }, "termux-lector");
        lector.setDaemon(true);
        lector.start();
        long limite = SystemClock.elapsedRealtime() + timeoutMs;
        while (p.isAlive() && SystemClock.elapsedRealtime() < limite) {
            Thread.sleep(50);
        }
        if (p.isAlive()) {
            p.destroyForcibly();
            lector.join(1000);
            synchronized (salida) {
                return new Resultado(-2, salida + "\n[tiempo de espera agotado]");
            }
        }
        lector.join(2000);
        synchronized (salida) {
            return new Resultado(p.exitValue(), salida.toString());
        }
    }

    /** Ejecuta un comando capturando salida (hilo de fondo). */
    public static Resultado ejecutarCapturando(Context ctx, String comando,
                                               String cwdGuest, long timeoutMs)
            throws Exception {
        String estrategia = detectarEstrategia(ctx);
        if (E_NINGUNA.equals(estrategia)) {
            return new Resultado(-1,
                    "Termux interno no ejecutable: ninguna estrategia pasó la sonda "
                            + "(ver diagnóstico).");
        }
        return ejecutarCon(ctx, estrategia, comando, cwdGuest, timeoutMs);
    }

    /**
     * Proceso para Terminal.java (modos IA/Manual): bash del bootstrap con el
     * comando dado. Lanza excepción si no hay estrategia válida; quien llama
     * decide el respaldo a /system/bin/sh y lo dice, sin fingir.
     */
    public static Process crearProceso(Context ctx, String comando, File cwdReal)
            throws Exception {
        String estrategia = detectarEstrategia(ctx);
        if (E_NINGUNA.equals(estrategia)) {
            throw new IllegalStateException(
                    "ninguna estrategia de ejecución pasó la sonda");
        }
        return constructor(ctx, estrategia, comando,
                guestDesdeReal(ctx, cwdReal)).start();
    }

    /** Bash persistente por stdin para sesiones/pestañas. */
    public static Process crearSesion(Context ctx, String cwdGuest) throws Exception {
        String estrategia = detectarEstrategia(ctx);
        if (E_NINGUNA.equals(estrategia)) {
            throw new IllegalStateException(
                    "ninguna estrategia de ejecución pasó la sonda");
        }
        return constructor(ctx, estrategia, null, cwdGuest).start();
    }

    public static boolean esProot(String estrategia) {
        return estrategia != null && estrategia.startsWith("proot");
    }

    // ------------------------------------------------------------ instalación

    /**
     * Instala/actualiza el bootstrap (hilo de fondo). Progreso unificado
     * 0-100 sincronizado: descarga 0-55, verificación 55-60, extracción
     * 60-92, enlaces/scripts 92-97, segunda etapa 97-100. Cada avance lleva
     * porcentaje + bytes de la fase + nombre de fase en la misma llamada.
     */
    public static void instalar(Context ctx, Progreso progreso) throws Exception {
        if (instalando) throw new IllegalStateException("ya hay una instalación en curso");
        instalando = true;
        try {
            File base = base(ctx);
            //noinspection ResultOfMethodCallIgnored
            base.mkdirs();
            //noinspection ResultOfMethodCallIgnored
            home(ctx).mkdirs();
            File zip = new File(base, "bootstrap-aarch64.zip");
            boolean desdeAsset = false;
            try (InputStream asset = ctx.getAssets().open("bootstrap-aarch64.zip")) {
                desdeAsset = true;
                copiar(asset, zip, BOOTSTRAP_BYTES, progreso, 0, 55,
                        "Copiando bootstrap incluido en la APK");
            } catch (Exception sinAsset) {
                desdeAsset = false;
            }
            if (!desdeAsset) {
                descargar(zip, progreso);
            }
            progreso.avance(57, zip.length(), BOOTSTRAP_BYTES,
                    "Verificando SHA-256");
            String sha = sha256(zip);
            if (!BOOTSTRAP_SHA256.equals(sha)) {
                //noinspection ResultOfMethodCallIgnored
                zip.delete();
                throw new IllegalStateException("SHA-256 no coincide: " + sha
                        + " (esperado " + BOOTSTRAP_SHA256 + "); no se instala");
            }
            progreso.avance(60, zip.length(), BOOTSTRAP_BYTES, "SHA-256 correcto");

            File nuevo = new File(base, "usr.nuevo");
            borrarRecursivo(nuevo);
            //noinspection ResultOfMethodCallIgnored
            nuevo.mkdirs();
            extraer(ctx, zip, nuevo, progreso);

            File actual = prefix(ctx);
            File viejo = new File(base, "usr.viejo");
            borrarRecursivo(viejo);
            if (actual.exists() && !actual.renameTo(viejo)) {
                throw new IllegalStateException("no se pudo apartar el prefijo anterior");
            }
            if (!nuevo.renameTo(actual)) {
                if (viejo.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    viejo.renameTo(actual);
                }
                throw new IllegalStateException("no se pudo activar el prefijo nuevo");
            }
            borrarRecursivo(viejo);
            //noinspection ResultOfMethodCallIgnored
            zip.delete();

            progreso.avance(95, 0, 0, "Scripts termux-* y perfil");
            //noinspection ResultOfMethodCallIgnored
            new File(actual, "tmp").mkdirs();
            TermuxApi.generarScripts(ctx);
            TermuxEstilo.escribirArchivos(ctx);
            escribirPerfil(ctx);
            aplicarRepos(ctx);
            invalidarEstrategia();

            progreso.avance(97, 0, 0, "Segunda etapa del bootstrap (postinst)");
            String estrategia = detectarEstrategia(ctx);
            if (E_NINGUNA.equals(estrategia)) {
                progreso.avance(100, 0, 0,
                        "Bootstrap extraído, pero ninguna estrategia ejecutó bash: "
                                + "revisa el diagnóstico (W^X/proot nativo)");
            } else {
                progreso.avance(100, 0, 0,
                        "Listo · estrategia: " + estrategia);
            }
            Prefs.put("termux_bootstrap_version", BOOTSTRAP_VERSION);
        } finally {
            instalando = false;
        }
    }

    private static void descargar(File destino, Progreso progreso) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(BOOTSTRAP_URL).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setRequestProperty("User-Agent", "FreeLLMAPI-Android");
        int codigo = conn.getResponseCode();
        if (codigo != 200) throw new IllegalStateException("HTTP " + codigo
                + " al descargar el bootstrap oficial");
        long total = conn.getContentLengthLong();
        if (total <= 0) total = BOOTSTRAP_BYTES;
        try (InputStream in = conn.getInputStream()) {
            copiar(in, destino, total, progreso, 0, 55,
                    "Descargando bootstrap oficial aarch64");
        }
    }

    private static void copiar(InputStream in, File destino, long total,
                               Progreso progreso, int pctDesde, int pctHasta,
                               String fase) throws Exception {
        long hechos = 0;
        long ultimoAviso = 0;
        try (FileOutputStream out = new FileOutputStream(destino)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                hechos += n;
                long ahora = SystemClock.elapsedRealtime();
                if (ahora - ultimoAviso >= 150 || hechos == total) {
                    ultimoAviso = ahora;
                    int pct = pctDesde + (int) ((pctHasta - pctDesde)
                            * Math.min(1.0, (double) hechos / Math.max(1, total)));
                    progreso.avance(pct, hechos, total, fase);
                }
            }
        }
        if (total > 0 && hechos != total) {
            throw new IllegalStateException("descarga incompleta: " + hechos
                    + " de " + total + " bytes");
        }
    }

    private static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format(Locale.ROOT, "%02x", b));
        return sb.toString();
    }

    private static void extraer(Context ctx, File zip, File destino,
                                Progreso progreso) throws Exception {
        String baseCanon = destino.getCanonicalPath();
        try (ZipFile zf = new ZipFile(zip)) {
            int total = zf.size();
            int hechos = 0;
            String symlinks = null;
            Enumeration<? extends ZipEntry> entradas = zf.entries();
            while (entradas.hasMoreElements()) {
                ZipEntry e = entradas.nextElement();
                hechos++;
                String nombre = e.getName();
                if ("SYMLINKS.txt".equals(nombre)) {
                    try (InputStream in = zf.getInputStream(e)) {
                        symlinks = new String(leerTodo(in), StandardCharsets.UTF_8);
                    }
                    continue;
                }
                File salida = new File(destino, nombre);
                if (!salida.getCanonicalPath().startsWith(baseCanon)) {
                    throw new IllegalStateException("entrada fuera del prefijo: " + nombre);
                }
                if (e.isDirectory()) {
                    //noinspection ResultOfMethodCallIgnored
                    salida.mkdirs();
                } else {
                    File padre = salida.getParentFile();
                    if (padre != null) {
                        //noinspection ResultOfMethodCallIgnored
                        padre.mkdirs();
                    }
                    boolean shebang = false;
                    boolean elf = false;
                    try (InputStream in = zf.getInputStream(e);
                         FileOutputStream out = new FileOutputStream(salida)) {
                        byte[] buf = new byte[65536];
                        int n;
                        boolean primero = true;
                        while ((n = in.read(buf)) != -1) {
                            if (primero && n >= 2) {
                                shebang = buf[0] == '#' && buf[1] == '!';
                                // ELF fuera de bin/ (lib/apt/methods/http,
                                // apt-helper, builtins bash): sin bit x apt
                                // moría «Failed to exec method https».
                                elf = n >= 4 && buf[0] == 0x7F && buf[1] == 'E'
                                        && buf[2] == 'L' && buf[3] == 'F';
                                primero = false;
                            }
                            out.write(buf, 0, n);
                        }
                    }
                    boolean ejecutable = shebang || elf
                            || nombre.startsWith("bin/")
                            || nombre.startsWith("sbin/")
                            || nombre.startsWith("libexec/")
                            || nombre.contains(".so");
                    try {
                        Os.chmod(salida.getAbsolutePath(), ejecutable ? 0700 : 0600);
                    } catch (Exception ignored) {
                        //noinspection ResultOfMethodCallIgnored
                        salida.setExecutable(ejecutable, true);
                    }
                }
                if (hechos % 100 == 0 || hechos == total) {
                    int pct = 60 + (int) (32.0 * hechos / Math.max(1, total));
                    progreso.avance(pct, hechos, total,
                            "Extrayendo bootstrap (" + hechos + "/" + total + " archivos)");
                }
            }
            progreso.avance(93, total, total, "Creando enlaces simbólicos");
            if (symlinks != null) {
                for (String linea : symlinks.split("\n")) {
                    int sep = linea.indexOf('←');
                    if (sep <= 0) continue;
                    String objetivo = linea.substring(0, sep);
                    String enlace = linea.substring(sep + 1).trim();
                    if (enlace.startsWith("./")) enlace = enlace.substring(2);
                    File destinoEnlace = new File(destino, enlace);
                    if (!destinoEnlace.getCanonicalPath().startsWith(baseCanon)
                            && !enlace.contains("..")) {
                        continue;
                    }
                    File padre = destinoEnlace.getParentFile();
                    if (padre != null) {
                        //noinspection ResultOfMethodCallIgnored
                        padre.mkdirs();
                    }
                    try {
                        if (destinoEnlace.exists()
                                || new File(padre, destinoEnlace.getName()).exists()) {
                            //noinspection ResultOfMethodCallIgnored
                            destinoEnlace.delete();
                        }
                        Os.symlink(objetivo, destinoEnlace.getAbsolutePath());
                    } catch (Exception ignored) {
                        // Un enlace que falle se ve en el diagnóstico (command -v).
                    }
                }
            }
        }
    }

    private static byte[] leerTodo(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static void borrarRecursivo(File f) {
        if (f == null || !f.exists()) return;
        File[] hijos = f.listFiles();
        if (hijos != null) {
            for (File h : hijos) borrarRecursivo(h);
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    public static void desinstalar(Context ctx) {
        borrarRecursivo(prefix(ctx));
        invalidarEstrategia();
        Prefs.put("termux_bootstrap_version", "");
        // El home se conserva: es del usuario.
    }

    private static void escribirPerfil(Context ctx) {
        try {
            File profileD = new File(prefix(ctx), "etc/profile.d");
            //noinspection ResultOfMethodCallIgnored
            profileD.mkdirs();
            String perfil = "# FreeLLMAPI: Termux interno\n"
                    + "export PS1='\\[\\e[36m\\]freellmapi\\[\\e[0m\\]:\\w\\$ '\n"
                    + "alias ll='ls -la'\n"
                    + "alias ..='cd ..'\n";
            try (FileOutputStream out = new FileOutputStream(
                    new File(profileD, "99-freellmapi.sh"))) {
                out.write(perfil.getBytes(StandardCharsets.UTF_8));
            }
            File bashrc = new File(home(ctx), ".bashrc");
            if (!bashrc.exists()) {
                try (FileOutputStream out = new FileOutputStream(bashrc)) {
                    out.write(("# FreeLLMAPI Termux interno\n"
                            + "export PS1='freellmapi:\\w\\$ '\n"
                            + "alias ll='ls -la'\n").getBytes(StandardCharsets.UTF_8));
                }
            }
        } catch (Exception ignored) {}
    }

    // ------------------------------------------------------------------ repos

    /**
     * main viene en el bootstrap. x11 y root son opcionales y verificados
     * (InRelease de packages-cf.termux.dev: suite x11 comp. main; suite root
     * comp. stable). Root solo tiene sentido con root real en el dispositivo;
     * se ofrece el catálogo, sin fingir privilegios.
     */

    /** Configuración apt del prefijo interno: métodos, estado, caché,
     *  certificados y sandbox apuntando al guest enlazado por proot, no al
     *  Termux instalado. Sin esto el método https moría al ejecutarse. */
    public static void aplicarConfigApt(Context ctx) {
        try {
            if (!instalado(ctx)) return;
            File confDir = new File(prefix(ctx), "etc/apt/apt.conf.d");
            confDir.mkdirs();
            String conf = "// FreeLLMAPI v1.3.3: apt dentro de com.dujani.freellmapi\n"
                    + "Dir::Bin::Methods \"" + GUEST_PREFIX + "/lib/apt/methods\";\n"
                    + "Dir::Bin::dpkg \"" + GUEST_PREFIX + "/bin/dpkg\";\n"
                    + "Dir::Etc \"" + GUEST_PREFIX + "/etc/apt\";\n"
                    + "Dir::State \"" + GUEST_PREFIX + "/var/lib/apt\";\n"
                    + "Dir::Cache \"" + GUEST_PREFIX + "/var/cache/apt\";\n"
                    + "Dir::Log \"" + GUEST_PREFIX + "/var/log/apt\";\n"
                    + "APT::Sandbox::User \"root\";\n"
                    + "Acquire::https::CaInfo \"" + GUEST_PREFIX + "/etc/tls/cert.pem\";\n"
                    + "Acquire::AllowInsecureRepositories \"false\";\n";
            try (FileOutputStream out = new FileOutputStream(
                    new File(confDir, "99-freellmapi"))) {
                out.write(conf.getBytes(StandardCharsets.UTF_8));
            }
            new File(prefix(ctx), "var/lib/apt/lists/partial").mkdirs();
            new File(prefix(ctx), "var/cache/apt/archives/partial").mkdirs();
            new File(prefix(ctx), "var/log/apt").mkdirs();
            new File(prefix(ctx), "etc/apt/trusted.gpg.d").mkdirs();
            File metodos = new File(prefix(ctx), "lib/apt/methods");
            File[] hijos = metodos.listFiles();
            if (hijos != null) for (File h : hijos) h.setExecutable(true, false);
        } catch (Exception ignored) {}
    }

    public static void aplicarRepos(Context ctx) {
        aplicarConfigApt(ctx);
        try {
            File dir = new File(prefix(ctx), "etc/apt/sources.list.d");
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            escribirRepo(new File(dir, "freellmapi-x11.list"),
                    Prefs.getBool("termux_repo_x11", false)
                            ? "deb https://packages-cf.termux.dev/apt/termux-x11 x11 main\n"
                            : null);
            escribirRepo(new File(dir, "freellmapi-root.list"),
                    Prefs.getBool("termux_repo_root", false)
                            ? "deb https://packages-cf.termux.dev/apt/termux-root root stable\n"
                            : null);
        } catch (Exception ignored) {}
    }

    private static void escribirRepo(File f, String contenido) throws Exception {
        if (contenido == null) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
            return;
        }
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(contenido.getBytes(StandardCharsets.UTF_8));
        }
    }

    // ------------------------------------------------------------- diagnóstico

    public static String diagnostico(Context ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("Termux interno — diagnóstico\n");
        sb.append("Bootstrap: ").append(BOOTSTRAP_VERSION).append("\n");
        sb.append("URL: ").append(BOOTSTRAP_URL).append("\n");
        sb.append("SHA-256 esperado: ").append(BOOTSTRAP_SHA256).append("\n");
        sb.append("Tamaño: ").append(BOOTSTRAP_BYTES).append(" bytes\n");
        sb.append("Instalado: ").append(instalado(ctx) ? "sí" : "no")
                .append(" en ").append(prefix(ctx).getAbsolutePath()).append("\n");
        sb.append("Home: ").append(home(ctx).getAbsolutePath()).append("\n");
        sb.append("proot nativo (jniLibs): ")
                .append(hayProotNativo(ctx) ? "presente" : "AUSENTE — compila con "
                        + "termux/preparar-proot.sh para apt/pkg completos")
                .append("\n");
        sb.append("targetSdk: ").append(ctx.getApplicationInfo().targetSdkVersion)
                .append(" (W^X: execve en datos escribibles bloqueado si >= 29)\n");
        sb.append("API interna: ").append(TermuxApi.activo() ? "activa" : "inactiva")
                .append("\n");
        if (!instalado(ctx)) {
            sb.append("\nInstala el bootstrap para ejecutar la sonda de estrategias.\n");
            return sb.toString();
        }
        String estrategia = detectarEstrategia(ctx);
        sb.append("Estrategia que pasó la sonda: ").append(estrategia).append("\n");
        String sondaLog = Prefs.get("termux_sonda_log", "");
        if (sondaLog != null && !sondaLog.isEmpty()) {
            sb.append("Sonda por estrategia:\n").append(sondaLog);
        }
        if (E_NINGUNA.equals(estrategia)) {
            sb.append("\nNinguna estrategia ejecutó el bash del bootstrap. "
                    + "Causas probables: falta libproot.so/libproot-loader.so en "
                    + "jniLibs y Android bloquea execve/linker sobre datos "
                    + "escribibles (W^X/SELinux). La terminal sigue con "
                    + "/system/bin/sh; no se finge Termux.\n");
            return sb.toString();
        }
        try {
            Resultado r = ejecutarCapturando(ctx,
                    "echo bash=$BASH_VERSION; id; echo PREFIX=$PREFIX; "
                            + "ls $PREFIX/bin | wc -l; command -v apt pkg dpkg curl; "
                            + "apt-cache policy hello 2>/dev/null | head -3",
                    GUEST_HOME, 30000);
            sb.append("\n--- bash real (exit ").append(r.exit).append(") ---\n");
            sb.append(r.salida);
            if (!esProot(estrategia)) {
                sb.append("\nSin proot verificado: apt/pkg no pueden ejecutarse "
                        + "porque sus scripts llevan shebang "
                        + "/data/data/com.termux/files/usr/bin/... y ese prefijo "
                        + "solo existe enlazado por proot. Motivo exacto en la "
                        + "sonda de arriba; no se finge apt.\n");
            }
        } catch (Exception e) {
            sb.append("\nError en la comprobación: ").append(e.getMessage()).append("\n");
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ UI 32b
    // Fusión referencia 32b Terminal Termux + 32 original: cabecera con chip
    // ACTIVO, 1 DISTRIBUCIÓN (en Terminal.java), 2 COMPLEMENTOS 3x2,
    // 3 MODO (en Terminal.java), consola con teclas extra y botones
    // Nueva sesión/Paquetes/Detener; de la 32 se conservan nivel, paquetes,
    // comandos personalizados, progreso 0-100 e INICIAR INSTALACIÓN.

    private static String formatoBytesUi(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb);
        return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0);
    }

    /** Cabecera 32b: «Terminal Termux» + chip de estado real + subtítulo. */
    public static View crearCabecera(Context ctx) {
        LinearLayout col = Ui.col(ctx);
        LinearLayout fila = Ui.row(ctx);
        TextView titulo = Ui.tv(ctx, "Terminal ", 26, Tema.texto, true);
        fila.addView(titulo);
        fila.addView(Ui.tv(ctx, "Termux", 26, 0xFF00E5FF, true));
        View espacio = new View(ctx);
        fila.addView(espacio, new LinearLayout.LayoutParams(0, -2, 1f));
        boolean activo = instalado(ctx);
        TextView chip = Omega.chipEstado(ctx,
                activo ? "ACTIVO" : "NO INSTALADO", activo);
        if (activo) chip.setTextColor(0xFF3FB950);
        fila.addView(chip);
        col.addView(fila);
        col.addView(Ui.tv(ctx,
                "Termux completo dentro de FreeLLMAPI · Sin aplicaciones extras",
                13, Tema.tenue, false));
        col.addView(Ui.tv(ctx, activo
                        ? "Bootstrap " + BOOTSTRAP_VERSION + " en files/termux/usr · "
                                + "home propio · apt/pkg reales con proot"
                        : "Bootstrap oficial aarch64 (" + formatoBytesUi(BOOTSTRAP_BYTES)
                                + ") descargable y verificado SHA-256, o incluido en la APK",
                11, Tema.tenue, false));
        return col;
    }

    /**
     * 2. COMPLEMENTOS (32b): API, Styling, Boot, Tasker, Float, Widget en
     * rejilla 3x2 con ✓ cuando el módulo interno está activo. Pulsar lleva a
     * su apartado real dentro de la sección Termux interno.
     */
    public static View crearComplementos(Context ctx, Runnable irASeccion) {
        LinearLayout col = Ui.col(ctx);
        col.addView(Omega.seccion(ctx, "2. COMPLEMENTOS", "Extras opcionales", null));
        LinearLayout tarjeta = Ui.col(ctx);
        tarjeta.setBackground(Tema.tarjeta());
        int pad = Ui.dp(ctx, 12);
        tarjeta.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2);
        lp.setMargins(0, Ui.dp(ctx, 4), 0, Ui.dp(ctx, 8));
        tarjeta.setLayoutParams(lp);

        Object[][] complementos = {
                {"</>", "API", TermuxApi.activo()},
                {"🎨", "Styling", true},
                {"⚡", "Boot", Prefs.getBool("termux_boot_activo", true)},
                {"⚙", "Tasker", true},
                {"▭", "Float", Settings.canDrawOverlays(ctx)},
                {"▦", "Widget", true},
        };
        for (int i = 0; i < complementos.length; i += 3) {
            LinearLayout fila = Ui.row(ctx);
            for (int j = i; j < Math.min(i + 3, complementos.length); j++) {
                String icono = (String) complementos[j][0];
                String nombre = (String) complementos[j][1];
                boolean activo = (Boolean) complementos[j][2];
                Button b = Ui.btn(ctx,
                        icono + " " + nombre + (activo ? "  ✓" : "  ○"), activo, v -> {
                            if ("API".equals(nombre)) TermuxApi.iniciar(ctx);
                            if (irASeccion != null) irASeccion.run();
                        });
                b.setTextSize(13);
                b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
                fila.addView(b);
            }
            tarjeta.addView(fila);
        }
        tarjeta.addView(Ui.tv(ctx,
                "Módulos internos de FreeLLMAPI (equivalentes a termux-api, "
                        + "termux-styling, termux-boot, termux-tasker, termux-float "
                        + "y termux-widget), sin instalar apps extra. ✓ = activo; "
                        + "Float necesita tu permiso de superposición.",
                11, Tema.tenue, false));
        col.addView(tarjeta);
        return col;
    }

    private static LinearLayout tarjetaUi(Context ctx) {
        LinearLayout col = Ui.col(ctx);
        col.setBackground(Tema.tarjeta());
        int pad = Ui.dp(ctx, 12);
        col.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2);
        lp.setMargins(0, Ui.dp(ctx, 4), 0, Ui.dp(ctx, 8));
        col.setLayoutParams(lp);
        return col;
    }

    /**
     * Sección completa Termux interno: instalación con progreso 0-100
     * sincronizado (porcentaje + bytes + fase + velocidad/tiempo), sesiones,
     * apt/pkg, repos, Styling, API, Boot, Tasker, Float, Widget y diagnóstico.
     */
    public static View crearSeccion(MainActivity act, Runnable alCambiar) {
        Context ctx = act.ctx();
        LinearLayout col = Ui.col(ctx);
        col.setTag("termux-interno");
        col.addView(Omega.seccion(ctx, "TERMUX INTERNO", "bootstrap + proot", null));

        LinearLayout tarjeta = tarjetaUi(ctx);
        TextView estado = Ui.tv(ctx, "", 13, Tema.texto, false);
        tarjeta.addView(estado);
        ProgressBar barra = new ProgressBar(ctx, null,
                android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        barra.setProgress(instalado(ctx) ? 100 : 0);
        tarjeta.addView(barra);
        TextView progresoTexto = Ui.tv(ctx, "", 12, Tema.tenue, false);
        tarjeta.addView(progresoTexto);
        TextView registro = Ui.tv(ctx, "", 11, Tema.tenue, false);
        registro.setTypeface(android.graphics.Typeface.MONOSPACE);
        registro.setTextIsSelectable(true);
        ScrollView scrollRegistro = Ui.scroll(ctx, registro);
        scrollRegistro.setLayoutParams(Ui.lp(-1, Ui.dp(ctx, 150)));
        tarjeta.addView(scrollRegistro);

        Runnable refrescarEstado = () -> {
            boolean inst = instalado(ctx);
            estado.setText(inst
                    ? "✓ Instalado: " + BOOTSTRAP_VERSION + "\n"
                            + prefix(ctx).getAbsolutePath() + "\n"
                            + "proot nativo: " + (hayProotNativo(ctx)
                                    ? "presente; apt/pkg solo si la sonda proot "
                                            + "verifica apt (ver Diagnóstico)"
                                    : "ausente (ver diagnóstico)")
                    : "No instalado. Descarga oficial verificada: "
                            + formatoBytesUi(BOOTSTRAP_BYTES) + " · SHA-256 "
                            + BOOTSTRAP_SHA256.substring(0, 12) + "…");
            barra.setProgress(inst ? 100 : barra.getProgress());
        };
        refrescarEstado.run();

        LinearLayout fila1 = Ui.row(ctx);
        Button[] btnInstalarRef = new Button[1];
        Button btnInstalar = Ui.btn(ctx,
                instalado(ctx) ? "Reinstalar / actualizar bootstrap"
                        : "▶ Instalar Termux interno", true, v -> {
                    btnInstalarRef[0].setEnabled(false);
                    long[] inicio = {SystemClock.elapsedRealtime()};
                    new Thread(() -> {
                        try {
                            instalar(ctx, (pct, hechos, total, fase) -> MAIN.post(() -> {
                                barra.setProgress(pct);
                                double seg = Math.max(0.1,
                                        (SystemClock.elapsedRealtime() - inicio[0]) / 1000.0);
                                String bytes = total > 0
                                        ? formatoBytesUi(hechos) + " / " + formatoBytesUi(total)
                                        : "";
                                String velocidad = hechos > 0 && total > 0
                                        ? " · " + formatoBytesUi((long) (hechos / seg)) + "/s"
                                        : "";
                                progresoTexto.setText(pct + " % · " + fase
                                        + (bytes.isEmpty() ? "" : " · " + bytes) + velocidad);
                            }));
                            MAIN.post(() -> {
                                registro.setText(diagnosticoEnUi(ctx));
                                refrescarEstado.run();
                                btnInstalarRef[0].setEnabled(true);
                                if (alCambiar != null) alCambiar.run();
                            });
                        } catch (Exception e) {
                            MAIN.post(() -> {
                                progresoTexto.setText("Error: " + e.getMessage());
                                registro.setText("Instalación fallida: " + e.getMessage()
                                        + "\nNo se finge éxito: el bootstrap anterior, "
                                        + "si existía, sigue intacto.");
                                btnInstalarRef[0].setEnabled(true);
                            });
                        }
                    }, "termux-instalar").start();
                });
        btnInstalarRef[0] = btnInstalar;
        btnInstalar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila1.addView(btnInstalar);
        Button btnDiag = Ui.btn(ctx, "Diagnóstico", false, v -> {
            registro.setText("Comprobando estrategias de ejecución…");
            new Thread(() -> {
                String d = diagnostico(ctx);
                MAIN.post(() -> registro.setText(d));
            }, "termux-diagnostico").start();
        });
        fila1.addView(btnDiag);
        tarjeta.addView(fila1);

        LinearLayout fila2 = Ui.row(ctx);
        boolean usar = Prefs.getBool("termux_usar_interno", true);
        Button btnUsar = Ui.btn(ctx,
                usar ? "Usar en terminal: sí ✓" : "Usar en terminal: no", usar, v -> {
                    Prefs.putBool("termux_usar_interno", !usar);
                    if (alCambiar != null) alCambiar.run();
                });
        btnUsar.setTextSize(12);
        btnUsar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila2.addView(btnUsar);
        Button btnDesinstalar = Ui.btn(ctx, "Desinstalar prefijo", false, v ->
                new android.app.AlertDialog.Builder(ctx)
                        .setTitle("Desinstalar Termux interno")
                        .setMessage("Se borra files/termux/usr (bootstrap y paquetes). "
                                + "Tu home interno se conserva.")
                        .setPositiveButton("Desinstalar", (d, w) -> {
                            new Thread(() -> {
                                desinstalar(ctx);
                                MAIN.post(() -> {
                                    refrescarEstado.run();
                                    barra.setProgress(0);
                                    progresoTexto.setText("Prefijo desinstalado; home conservado.");
                                    if (alCambiar != null) alCambiar.run();
                                });
                            }, "termux-desinstalar").start();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show());
        btnDesinstalar.setTextSize(12);
        btnDesinstalar.setTextColor(0xFFF85149);
        btnDesinstalar.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        fila2.addView(btnDesinstalar);
        tarjeta.addView(fila2);
        col.addView(tarjeta);

        // Una sola Terminal y una sola consola visible (la compartida de
        // Terminal.java). Las sesiones persistentes quedan como motor
        // interno para Float/Tasker, sin segunda consola en pantalla.

        // apt / pkg reales.
        col.addView(crearApt(ctx, registro));

        // Repos opcionales.
        LinearLayout tarjetaRepos = tarjetaUi(ctx);
        tarjetaRepos.addView(Ui.tv(ctx, "Repositorios termux-packages", 15, Tema.texto, true));
        tarjetaRepos.addView(Ui.tv(ctx,
                "main: incluido en el bootstrap (packages-cf.termux.dev/apt/termux-main). "
                        + "x11 y root verificados por su InRelease; root solo sirve con "
                        + "root real en el dispositivo, no se fingen privilegios.",
                12, Tema.tenue, false));
        LinearLayout filaRepos = Ui.row(ctx);
        boolean x11 = Prefs.getBool("termux_repo_x11", false);
        Button btnX11 = Ui.btn(ctx, "x11 " + (x11 ? "✓" : "○"), x11, v -> {
            Prefs.putBool("termux_repo_x11", !x11);
            aplicarRepos(ctx);
            Ui.toast(ctx, "Repo x11 " + (!x11 ? "activado" : "desactivado")
                    + "; ejecuta apt update");
            if (alCambiar != null) alCambiar.run();
        });
        btnX11.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaRepos.addView(btnX11);
        boolean root = Prefs.getBool("termux_repo_root", false);
        Button btnRoot = Ui.btn(ctx, "root " + (root ? "✓" : "○"), root, v -> {
            Prefs.putBool("termux_repo_root", !root);
            aplicarRepos(ctx);
            Ui.toast(ctx, "Repo root " + (!root ? "activado" : "desactivado")
                    + "; ejecuta apt update");
            if (alCambiar != null) alCambiar.run();
        });
        btnRoot.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        filaRepos.addView(btnRoot);
        tarjetaRepos.addView(filaRepos);
        col.addView(tarjetaRepos);

        // Styling.
        LinearLayout tarjetaEstilo = tarjetaUi(ctx);
        tarjetaEstilo.setTag("termux-styling");
        tarjetaEstilo.addView(TermuxEstilo.crearSelector(ctx, alCambiar));
        col.addView(tarjetaEstilo);

        // API interna.
        LinearLayout tarjetaApi = tarjetaUi(ctx);
        tarjetaApi.setTag("termux-api");
        tarjetaApi.addView(Ui.tv(ctx, "API interna (termux-api)", 15, Tema.texto, true));
        tarjetaApi.addView(Ui.tv(ctx,
                "Comandos reales en $PREFIX/bin: " + String.join(", ", TermuxApi.COMANDOS)
                        + ". Transporte local 127.0.0.1 con token en ~/.freellmapi/api.json.",
                12, Tema.tenue, false));
        for (String[] p : TermuxApi.PROXIMAMENTE) {
            LinearLayout filaP = Ui.col(ctx);
            TextView nombre = Ui.tv(ctx, p[0], 12, Tema.texto, false);
            nombre.setTypeface(android.graphics.Typeface.MONOSPACE);
            filaP.addView(nombre);
            TextView prox = Omega.proximamente(ctx);
            prox.setGravity(android.view.Gravity.START);
            filaP.addView(prox);
            filaP.addView(Ui.tv(ctx, p[1], 11, Tema.tenue, false));
            tarjetaApi.addView(filaP);
        }
        Button btnApi = Ui.btn(ctx, "Activar API interna", false, v -> {
            TermuxApi.iniciar(ctx);
            if (instalado(ctx)) TermuxApi.generarScripts(ctx);
            Ui.toast(ctx, "API interna activada; prueba: termux-battery-status");
        });
        tarjetaApi.addView(btnApi);
        col.addView(tarjetaApi);

        // Boot / Tasker / Float / Widget.
        col.addView(crearModulos(ctx, alCambiar));
        return col;
    }

    private static String diagnosticoEnUi(Context ctx) {
        // Ya estamos tras instalar en hilo de fondo cuando se llama desde ahí;
        // desde UI solo se usa el texto corto para no bloquear.
        return "Instalación terminada. Pulsa «Diagnóstico» para la sonda completa "
                + "de estrategias y la comprobación de bash/apt reales.";
    }

    private static View crearApt(Context ctx, TextView registro) {
        LinearLayout tarjeta = tarjetaUi(ctx);
        tarjeta.setTag("termux-paquetes");
        tarjeta.addView(Ui.tv(ctx, "Paquetes · apt / pkg reales", 15, Tema.texto, true));
        tarjeta.addView(Ui.tv(ctx,
                "Catálogo termux-packages main (+x11/root si los activas). "
                        + "Progreso 0-100 desde APT::Status-Fd y salida real de apt/dpkg. "
                        + "Sin proot, apt/pkg no se fingen: ver diagnóstico.",
                12, Tema.tenue, false));
        EditText entrada = Ui.input(ctx, "Paquete (ej.: git, python, nmap)…", false);
        entrada.setTypeface(android.graphics.Typeface.MONOSPACE);
        tarjeta.addView(entrada);
        ProgressBar barra = new ProgressBar(ctx, null,
                android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        tarjeta.addView(barra);
        TextView progreso = Ui.tv(ctx, "", 12, Tema.tenue, false);
        tarjeta.addView(progreso);

        LinearLayout fila = Ui.row(ctx);
        String[][] acciones = {
                {"apt update", "update"}, {"Buscar", "search"},
                {"Instalar", "install"}, {"Quitar", "remove"},
        };
        for (String[] accion : acciones) {
            Button b = Ui.btn(ctx, accion[0], "install".equals(accion[1]), v -> {
                String paquete = entrada.getText() == null ? ""
                        : entrada.getText().toString().trim().toLowerCase(Locale.ROOT);
                ejecutarApt(ctx, accion[1], paquete, barra, progreso, registro);
            });
            b.setTextSize(12);
            b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            fila.addView(b);
        }
        tarjeta.addView(fila);
        Button btnUpgrade = Ui.btn(ctx, "apt upgrade (actualizar todo)", false, v ->
                ejecutarApt(ctx, "upgrade", "", barra, progreso, registro));
        btnUpgrade.setTextSize(12);
        tarjeta.addView(btnUpgrade);
        return tarjeta;
    }

    private static void ejecutarApt(Context ctx, String accion, String paquete,
                                    ProgressBar barra, TextView progreso,
                                    TextView registro) {
        if (!instalado(ctx)) {
            Ui.toast(ctx, "Instala primero el Termux interno");
            return;
        }
        if (paquete.startsWith("apt ") || paquete.startsWith("apt-get ")
                || paquete.startsWith("pkg ")) {
            String[] partes = paquete.split("\\s+");
            if (partes.length >= 2) { accion = partes[1]; paquete = partes.length >= 3 ? partes[2] : ""; }
        }
        if (!paquete.isEmpty() && !paquete.matches("[a-z0-9][a-z0-9.+-]*")) {
            Ui.toast(ctx, "Nombre de paquete no válido: solo el paquete (git) o comando completo (apt update)");
            return;
        }
        String comando;
        switch (accion) {
            case "update":
                comando = "apt-get update";
                break;
            case "search":
                if (paquete.isEmpty()) { Ui.toast(ctx, "Escribe qué buscar"); return; }
                comando = "apt-cache search " + paquete + " | head -40";
                break;
            case "install":
                if (paquete.isEmpty()) { Ui.toast(ctx, "Escribe el paquete"); return; }
                comando = "DEBIAN_FRONTEND=noninteractive apt-get install -y " + paquete;
                break;
            case "remove":
                if (paquete.isEmpty()) { Ui.toast(ctx, "Escribe el paquete"); return; }
                comando = "DEBIAN_FRONTEND=noninteractive apt-get remove -y " + paquete;
                break;
            default:
                comando = "DEBIAN_FRONTEND=noninteractive apt-get upgrade -y";
        }
        // APT::Status-Fd=3 → archivo de estado que sondeamos para el 0-100.
        aplicarConfigApt(ctx);
        // Capturar el código real de apt: antes el exit era el del echo y
        // el progreso decía «100 % terminado» aunque apt hubiera fallado.
        String envuelto = "set -o pipefail; mkdir -p $HOME/.freellmapi; "
                + ": > $HOME/.freellmapi/apt-status; "
                + "exec 3>>$HOME/.freellmapi/apt-status; "
                + comando.replace("apt-get", "apt-get -o APT::Status-Fd=3")
                + "; rc=$?; echo \"[apt exit $rc]\"; exit $rc";
        barra.setProgress(0);
        progreso.setText("0 % · " + comando);
        registro.setText("$ " + comando + "\n");
        new Thread(() -> {
            String estrategia = detectarEstrategia(ctx);
            if (!esProot(estrategia)) {
                MAIN.post(() -> {
                    progreso.setText("PRÓXIMAMENTE sin proot: apt/pkg necesitan el "
                            + "prefijo /data/data/com.termux enlazado por proot.");
                    registro.setText("PRÓXIMAMENTE\napt/pkg reales requieren proot "
                            + "(libproot.so en jniLibs). Estrategia actual: "
                            + estrategia + ". No se finge la instalación.");
                });
                return;
            }
            File estado = new File(home(ctx), ".freellmapi/apt-status");
            boolean[] fin = {false};
            Thread sondeo = new Thread(() -> {
                while (!fin[0]) {
                    try {
                        Thread.sleep(300);
                        if (!estado.isFile()) continue;
                        String texto = new String(java.nio.file.Files.readAllBytes(
                                estado.toPath()), StandardCharsets.UTF_8);
                        int pct = -1;
                        String fase = "";
                        for (String linea : texto.split("\n")) {
                            // pmstatus:<etapa>:<pct>:<descripcion>
                            String[] partes = linea.split(":", 4);
                            if (partes.length >= 3 && "pmstatus".equals(partes[0])) {
                                try {
                                    pct = (int) Double.parseDouble(partes[2]);
                                    fase = partes.length > 3 ? partes[3] : partes[1];
                                } catch (Exception ignored) {}
                            }
                        }
                        if (pct >= 0) {
                            int p = Math.max(0, Math.min(100, pct));
                            String f = fase;
                            MAIN.post(() -> {
                                barra.setProgress(p);
                                progreso.setText(p + " % · " + f);
                            });
                        }
                    } catch (Exception ignored) {}
                }
            }, "apt-progreso");
            sondeo.setDaemon(true);
            sondeo.start();
            try {
                Resultado r = ejecutarCapturando(ctx, envuelto, GUEST_HOME, 600000);
                fin[0] = true;
                MAIN.post(() -> {
                    // 100 solo si apt terminó bien; si falló, error real.
                    barra.setProgress(r.exit == 0 ? 100
                            : Math.min(99, barra.getProgress()));
                    progreso.setText((r.exit == 0 ? "100 % · terminado"
                            : "Error · apt exit " + r.exit) + " · " + comando);
                    registro.setText("$ " + comando + "\n" + r.salida);
                });
            } catch (Exception e) {
                fin[0] = true;
                MAIN.post(() -> registro.setText("Error apt: " + e.getMessage()));
            }
        }, "termux-apt").start();
    }

    private static View crearModulos(Context ctx, Runnable alCambiar) {
        LinearLayout tarjeta = tarjetaUi(ctx);
        tarjeta.addView(Ui.tv(ctx, "Boot · Tasker · Float · Widget", 15, Tema.texto, true));

        boolean boot = Prefs.getBool("termux_boot_activo", true);
        tarjeta.addView(Ui.tv(ctx,
                "Boot: scripts ejecutables en ~/.termux/boot/ al arrancar el "
                        + "dispositivo (BOOT_COMPLETED), con servicio en primer plano.",
                12, Tema.tenue, false));
        Button btnBoot = Ui.btn(ctx, boot ? "Boot: activado ✓" : "Boot: desactivado",
                boot, v -> {
                    Prefs.putBool("termux_boot_activo", !boot);
                    if (alCambiar != null) alCambiar.run();
                });
        tarjeta.addView(btnBoot);

        tarjeta.addView(Ui.tv(ctx,
                "Tasker: plugin Locale (acción «FreeLLMAPI: ejecutar comando») y "
                        + "permiso propio com.dujani.freellmapi.permission.RUN_COMMAND "
                        + "para intents RUN_COMMAND, como termux-tasker.",
                12, Tema.tenue, false));

        tarjeta.addView(Ui.tv(ctx,
                "Float: ventana flotante con mini-terminal sobre otras apps "
                        + "(permiso de superposición que concedas tú).",
                12, Tema.tenue, false));
        Button btnFloat = Ui.btn(ctx, "Abrir terminal flotante", false, v -> {
            if (!Settings.canDrawOverlays(ctx)) {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + ctx.getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                Ui.toast(ctx, "Concede «mostrar sobre otras apps» y vuelve a pulsar");
            } else {
                ctx.startService(new Intent(ctx, TermuxFloatService.class));
            }
        });
        tarjeta.addView(btnFloat);

        tarjeta.addView(Ui.tv(ctx,
                "Widget: widget de pantalla de inicio con accesos a Terminal, "
                        + "nueva sesión y estado del bootstrap.",
                12, Tema.tenue, false));
        Button btnWidget = Ui.btn(ctx, "Añadir widget", false, v -> {
            android.appwidget.AppWidgetManager mgr =
                    android.appwidget.AppWidgetManager.getInstance(ctx);
            android.content.ComponentName proveedor = new android.content.ComponentName(
                    ctx, TermuxWidgetProvider.class);
            if (mgr.isRequestPinAppWidgetSupported()) {
                mgr.requestPinAppWidget(proveedor, null, null);
            } else {
                Ui.toast(ctx, "Tu lanzador no permite fijar widgets desde la app; "
                        + "añádelo desde el selector de widgets");
            }
        });
        tarjeta.addView(btnWidget);

        LinearLayout filaProx = Ui.col(ctx);
        filaProx.addView(Ui.tv(ctx, "proot-distro (Debian/Kali/… dentro de Termux)",
                12, Tema.texto, false));
        TextView prox = Omega.proximamente(ctx);
        prox.setGravity(android.view.Gravity.START);
        filaProx.addView(prox);
        filaProx.addView(Ui.tv(ctx,
                "Con proot nativo se puede instalar el paquete proot-distro vía apt, "
                        + "pero sus rootfs y login aún no están verificados dentro de "
                        + "FreeLLMAPI; no se finge «Debian listo».",
                11, Tema.tenue, false));
        tarjeta.addView(filaProx);
        return tarjeta;
    }
}
