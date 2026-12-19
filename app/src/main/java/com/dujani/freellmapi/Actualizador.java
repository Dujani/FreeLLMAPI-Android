/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detección de actualización desde GitHub Releases, como SoundStickerStudio:
 * comprueba al abrir, al volver a primer plano y cada 60 s; nunca descarga
 * ni instala sin aceptación; «Ahora no» solo silencia esa versión durante
 * esta apertura del proceso. Sin repositorio configurado no inventa nada.
 */
public final class Actualizador {
    public interface EstadoCb { void aplicar(String estado); }

    public static final String PREF_REPO = "repositorioActualizaciones";
    public static final String REPO_PREDETERMINADO = "Dujani/FreeLLMAPI-Android";
    private static final String PREF_ESTADO = "estadoActualizaciones";
    private static final String PREF_INSTALAR_PENDIENTE = "instalarActualizacionPendiente";
    private static final long INTERVALO_MS = 60_000L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final AtomicBoolean COMPROBANDO = new AtomicBoolean(false);
    private static final AtomicBoolean DESCARGANDO = new AtomicBoolean(false);
    private static volatile String versionSilenciadaEstaApertura = "";
    private static volatile long ultimaComprobacionMs = 0;
    private static Runnable periodico;
    private static Activity actividadActual;

    private Actualizador() {}

    public static final class Candidata {
        public String version = "";
        public String tag = "";
        public String titulo = "";
        public String notas = "";
        public String assetNombre = "";
        public String assetUrl = "";
        public long assetBytes = 0;
        public String digestSha256 = "";
        public String releaseUrl = "";
    }

    // ---------- Ciclo de vida ----------
    public static void iniciar(Activity a) {
        actividadActual = a;
        MAIN.postDelayed(() -> comprobar(a, false, null), 1800);
        if (periodico != null) MAIN.removeCallbacks(periodico);
        periodico = new Runnable() {
            @Override public void run() {
                Activity act = actividadActual;
                if (act != null && !act.isFinishing()) comprobar(act, false, null);
                MAIN.postDelayed(this, INTERVALO_MS);
            }
        };
        MAIN.postDelayed(periodico, INTERVALO_MS);
    }

    public static void alVolverAPrimerPlano(Activity a) {
        actividadActual = a;
        // Si venimos de conceder «instalar apps desconocidas», lanzar instalador.
        if (Prefs.getBool(PREF_INSTALAR_PENDIENTE, false)
                && puedeInstalar(a) && archivoDescargado(a).isFile()) {
            Prefs.putBool(PREF_INSTALAR_PENDIENTE, false);
            MAIN.postDelayed(() -> lanzarInstalador(a), 400);
            return;
        }
        comprobar(a, false, null);
    }

    public static void detener() {
        if (periodico != null) MAIN.removeCallbacks(periodico);
        periodico = null;
        actividadActual = null;
    }

    private static boolean puedeInstalar(Activity a) {
        return Build.VERSION.SDK_INT < 26
                || a.getPackageManager().canRequestPackageInstalls();
    }

    private static File archivoDescargado(Activity a) {
        return new File(new File(a.getCacheDir(), "actualizaciones"), "actualizacion.apk");
    }

    // ---------- Repositorio ----------
    /** Normaliza URL u owner/repo a "owner/repo"; null si no es válido. */
    public static String normalizarRepo(String entrada) {
        if (entrada == null) return null;
        String s = entrada.trim();
        if (s.isEmpty()) return null;
        s = s.replaceFirst("(?i)^git@github\\.com:", "");
        s = s.replaceFirst("(?i)^https?://(www\\.)?github\\.com/", "");
        s = s.replaceFirst("(?i)^github\\.com/", "");
        s = s.replaceAll("[?#].*$", "");
        String[] partes = s.split("/");
        if (partes.length < 2) return null;
        String owner = partes[0].trim();
        String repo = partes[1].trim().replaceFirst("(?i)\\.git$", "");
        Pattern ok = Pattern.compile("^[A-Za-z0-9_.-]+$");
        if (!ok.matcher(owner).matches() || !ok.matcher(repo).matches()) return null;
        if (owner.startsWith(".") || repo.startsWith(".")) return null;
        return owner + "/" + repo;
    }

    public static String repoConfigurado() {
        String guardado = Prefs.get(PREF_REPO, "");
        if (guardado == null || guardado.trim().isEmpty()) return REPO_PREDETERMINADO;
        String r = normalizarRepo(guardado);
        return r == null ? "" : r;
    }

    public static String estadoGuardado() {
        String repo = repoConfigurado();
        if (repo.isEmpty()) return "Sin repositorio configurado";
        String e = Prefs.get(PREF_ESTADO, "");
        return e.isEmpty() ? "Repositorio: " + repo + " · sin comprobar todavía" : e;
    }

    private static void guardarEstado(String estado, EstadoCb cb) {
        Prefs.put(PREF_ESTADO, estado);
        if (cb != null) MAIN.post(() -> cb.aplicar(estado));
    }

    /** Tarjeta persistente para Ajustes/Acerca de. */
    public static View crearTarjetaRepo(Activity a) {
        LinearLayout col = Ui.col(a);
        col.addView(Ui.tv(a, "Repositorio de actualizaciones", 17, Tema.texto, true));
        col.addView(Ui.tv(a, "Repositorio precargado: Dujani/FreeLLMAPI-Android. Puedes cambiarlo pegando "
                + "la URL de GitHub u owner/repo donde se publiquen las releases. "
                + "y no se inventa ninguna actualización.", 13, Tema.tenue, false));
        EditText campo = Ui.input(a, "https://github.com/owner/repo  o  owner/repo", false);
        campo.setText(repoConfigurado());
        campo.setSingleLine(true);
        col.addView(campo);
        TextView estado = Ui.tv(a, estadoGuardado(), 13, Omega.CIAN, false);
        col.addView(Ui.filaBotones(a,
                Ui.btn(a, "Guardar", true, v -> {
                    String repo = normalizarRepo(campo.getText().toString());
                    if (repo == null) {
                        estado.setText("Repositorio no válido: usa https://github.com/owner/repo u owner/repo");
                        Ui.toast(a, "Repositorio no válido");
                        return;
                    }
                    Prefs.put(PREF_REPO, repo);
                    campo.setText(repo);
                    guardarEstado("Repositorio: " + repo + " · guardado, comprobando…",
                            estado::setText);
                    comprobar(a, true, estado::setText);
                }),
                Ui.btn(a, "Comprobar ahora", false, v -> {
                    String repo = normalizarRepo(campo.getText().toString());
                    if (repo != null) { Prefs.put(PREF_REPO, repo); campo.setText(repo); }
                    comprobar(a, true, estado::setText);
                })));
        col.addView(estado);
        return Ui.tarjeta(a, col);
    }

    // ---------- Versiones (lógica pura, probada) ----------
    private static final Pattern PAT_VERSION =
            Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?");

    /** Extrae "1.3.0" de v1.3.0, v1.3.0-Alfa o «FreeLLMAPI v1.3.3 Alfa.apk». */
    public static String extraerVersion(String texto) {
        if (texto == null) return "";
        Matcher m = PAT_VERSION.matcher(texto);
        if (!m.find()) return "";
        String parche = m.group(3) == null ? "0" : m.group(3);
        return m.group(1) + "." + m.group(2) + "." + parche;
    }

    private static boolean esPrevia(String texto) {
        if (texto == null) return false;
        String s = texto.toLowerCase(Locale.US);
        return s.contains("alfa") || s.contains("alpha") || s.contains("beta")
                || s.contains("-rc") || s.contains("preview");
    }

    /**
     * Compara versiones: numérica primero; a igual número, una previa
     * (Alfa/Beta) es menor que la estable. Devuelve &lt;0, 0 o &gt;0.
     */
    public static int compararVersiones(String a, String b) {
        String va = extraerVersion(a), vb = extraerVersion(b);
        if (va.isEmpty() && vb.isEmpty()) return 0;
        if (va.isEmpty()) return -1;
        if (vb.isEmpty()) return 1;
        String[] pa = va.split("\\."), pb = vb.split("\\.");
        for (int i = 0; i < 3; i++) {
            int d = Integer.compare(Integer.parseInt(pa[i]), Integer.parseInt(pb[i]));
            if (d != 0) return d;
        }
        boolean previaA = esPrevia(a), previaB = esPrevia(b);
        if (previaA == previaB) return 0;
        return previaA ? -1 : 1;
    }

    /** Elige la release con APK más reciente y mayor que la instalada. */
    public static Candidata seleccionar(JSONArray releases, String versionActual) {
        Candidata mejor = null;
        if (releases == null) return null;
        for (int i = 0; i < releases.length(); i++) {
            JSONObject r = releases.optJSONObject(i);
            if (r == null || r.optBoolean("draft", false)) continue;
            String tag = r.optString("tag_name", "");
            String nombre = r.optString("name", "");
            JSONArray assets = r.optJSONArray("assets");
            if (assets == null) continue;
            for (int j = 0; j < assets.length(); j++) {
                JSONObject as = assets.optJSONObject(j);
                if (as == null) continue;
                String assetNombre = as.optString("name", "");
                if (!assetNombre.toLowerCase(Locale.US).endsWith(".apk")) continue;
                String url = as.optString("browser_download_url", "");
                if (url.isEmpty()) continue;
                // La versión puede venir en tag, título o nombre del asset.
                String fuenteVersion = !extraerVersion(tag).isEmpty() ? tag
                        : (!extraerVersion(nombre).isEmpty() ? nombre : assetNombre);
                if (extraerVersion(fuenteVersion).isEmpty()) continue;
                if (compararVersiones(fuenteVersion, versionActual) <= 0) continue;
                Candidata c = new Candidata();
                c.version = extraerVersion(fuenteVersion)
                        + (esPrevia(fuenteVersion) ? " Alfa" : "");
                c.tag = tag;
                c.titulo = nombre.isEmpty() ? tag : nombre;
                c.notas = r.optString("body", "");
                c.assetNombre = assetNombre;
                c.assetUrl = url;
                c.assetBytes = as.optLong("size", 0);
                String digest = as.optString("digest", "");
                if (digest.toLowerCase(Locale.US).startsWith("sha256:"))
                    c.digestSha256 = digest.substring(7).trim().toLowerCase(Locale.US);
                c.releaseUrl = r.optString("html_url", "");
                if (mejor == null
                        || compararVersiones(c.version, mejor.version) > 0
                        || (compararVersiones(c.version, mejor.version) == 0
                            && puntuarAsset(c.assetNombre) > puntuarAsset(mejor.assetNombre))) {
                    mejor = c;
                }
            }
        }
        return mejor;
    }

    private static int puntuarAsset(String nombre) {
        String n = nombre.toLowerCase(Locale.US);
        int p = 0;
        if (n.contains("freellmapi")) p += 4;
        if (n.contains("arm64") || n.contains("aarch64")) p += 2;
        if (n.contains("alfa") || n.contains("alpha")) p += 1;
        return p;
    }

    // ---------- Comprobación ----------
    public static void comprobar(Activity a, boolean manual, EstadoCb cb) {
        String repo = repoConfigurado();
        if (repo.isEmpty()) {
            guardarEstado("Sin repositorio configurado", cb);
            if (manual) Ui.toast(a, "Sin repositorio configurado: pégalo en Ajustes → Acerca de");
            return;
        }
        long ahora = System.currentTimeMillis();
        if (!manual && ahora - ultimaComprobacionMs < 5000) return;
        if (!COMPROBANDO.compareAndSet(false, true)) return;
        ultimaComprobacionMs = ahora;
        String versionActual;
        try {
            versionActual = a.getPackageManager()
                    .getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (Exception e) { versionActual = "1.3.1-Alfa"; }
        final String actual = versionActual == null ? "1.3.1-Alfa" : versionActual;
        guardarEstado("Comprobando actualizaciones en " + repo + "…", cb);
        new Thread(() -> {
            HttpURLConnection con = null;
            try {
                URL url = new URL("https://api.github.com/repos/" + repo
                        + "/releases?per_page=20");
                con = (HttpURLConnection) url.openConnection();
                con.setConnectTimeout(12000);
                con.setReadTimeout(20000);
                con.setRequestProperty("Accept", "application/vnd.github+json");
                con.setRequestProperty("User-Agent", "FreeLLMAPI-Android");
                int codigo = con.getResponseCode();
                if (codigo == 403 || codigo == 429) {
                    guardarEstado("GitHub limitó las comprobaciones (HTTP " + codigo
                            + "); se reintentará solo. Sin actualización fingida.", cb);
                    if (manual) MAIN.post(() -> Ui.toast(a,
                            "GitHub limitó las comprobaciones; inténtalo en unos minutos"));
                    return;
                }
                if (codigo == 404) {
                    guardarEstado("Repositorio no encontrado o sin releases públicas: " + repo, cb);
                    if (manual) MAIN.post(() -> Ui.toast(a, "Repositorio no encontrado: " + repo));
                    return;
                }
                if (codigo != 200) throw new IllegalStateException("HTTP " + codigo);
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(
                        con.getInputStream(), StandardCharsets.UTF_8))) {
                    String linea;
                    while ((linea = br.readLine()) != null) sb.append(linea);
                }
                Candidata c = seleccionar(new JSONArray(sb.toString()), actual);
                if (c == null) {
                    guardarEstado("Sin actualización: ya tienes la versión más reciente ("
                            + actual + ") según " + repo, cb);
                    if (manual) MAIN.post(() -> Ui.toast(a, "Ya tienes la versión más reciente"));
                    return;
                }
                guardarEstado("Actualización disponible: v" + c.version
                        + " en " + repo, cb);
                MAIN.post(() -> mostrarDialogo(a, c, actual, manual));
            } catch (Exception e) {
                guardarEstado("No se pudo comprobar (sin red o error): "
                        + e.getMessage(), cb);
                if (manual) MAIN.post(() -> Ui.toast(a,
                        "No se pudo comprobar: " + e.getMessage()));
            } finally {
                if (con != null) con.disconnect();
                COMPROBANDO.set(false);
            }
        }, "comprobar-actualizacion").start();
    }

    private static void mostrarDialogo(Activity a, Candidata c, String actual, boolean manual) {
        if (a.isFinishing()) return;
        if (!manual && c.version.equals(versionSilenciadaEstaApertura)) return;
        String notas = c.notas == null ? "" : c.notas.trim();
        if (notas.length() > 1200) notas = notas.substring(0, 1200) + "…";
        String mensaje = "Versión instalada: " + actual + "\n"
                + "Nueva versión: v" + c.version + "\n"
                + "Archivo: " + c.assetNombre
                + (c.assetBytes > 0 ? " · " + formatearBytes(c.assetBytes) : "")
                + (notas.isEmpty() ? "" : "\n\nNotas de la versión:\n" + notas)
                + "\n\nNo se descargará nada hasta que pulses Actualizar.";
        new AlertDialog.Builder(a, R.style.DialogoFuturista)
                .setTitle("Actualización disponible")
                .setMessage(mensaje)
                .setPositiveButton("Actualizar", (d, w) -> descargar(a, c))
                .setNegativeButton("Ahora no", (d, w) ->
                        versionSilenciadaEstaApertura = c.version)
                .setOnCancelListener(d -> versionSilenciadaEstaApertura = c.version)
                .show();
    }

    // ---------- Descarga 0-100 sincronizada e instalador ----------
    private static void descargar(Activity a, Candidata c) {
        if (!DESCARGANDO.compareAndSet(false, true)) return;
        LinearLayout col = Ui.col(a);
        int pad = Ui.dp(a, 18);
        col.setPadding(pad, pad, pad, pad);
        TextView titulo = Ui.tv(a, "Descargando v" + c.version, 17, Tema.texto, true);
        ProgressBar barra = new ProgressBar(a, null,
                android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        barra.setProgress(0);
        TextView detalle = Ui.tv(a, "0 % · 0 B / "
                + (c.assetBytes > 0 ? formatearBytes(c.assetBytes) : "—")
                + " · Preparando…", 14, Tema.tenue, false);
        col.addView(titulo);
        col.addView(barra, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 18)));
        col.addView(detalle);
        AlertDialog dialogo = new AlertDialog.Builder(a, R.style.DialogoFuturista)
                .setView(col).setCancelable(false).create();
        dialogo.show();
        new Thread(() -> {
            HttpURLConnection con = null;
            try {
                File destino = archivoDescargado(a);
                File dir = destino.getParentFile();
                if (dir != null && !dir.exists()) dir.mkdirs();
                File parcial = new File(dir, "actualizacion.apk.parcial");
                con = (HttpURLConnection) new URL(c.assetUrl).openConnection();
                con.setConnectTimeout(15000);
                con.setReadTimeout(30000);
                con.setInstanceFollowRedirects(true);
                con.setRequestProperty("User-Agent", "FreeLLMAPI-Android");
                int codigo = con.getResponseCode();
                if (codigo != 200) throw new IllegalStateException("HTTP " + codigo);
                long total = con.getContentLengthLong();
                if (total <= 0) total = c.assetBytes;
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                long descargado = 0;
                byte[] buf = new byte[65536];
                try (InputStream in = con.getInputStream();
                     FileOutputStream out = new FileOutputStream(parcial)) {
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        md.update(buf, 0, n);
                        descargado += n;
                        final long d = descargado, t = total;
                        // 100 solo tras verificar: durante la descarga, máx. 99.
                        final int pct = t > 0
                                ? (int) Math.min(99, d * 100 / t) : 0;
                        MAIN.post(() -> {
                            barra.setProgress(pct);
                            detalle.setText(pct + " % · " + formatearBytes(d) + " / "
                                    + (t > 0 ? formatearBytes(t) : "—")
                                    + " · Descargando…");
                        });
                    }
                }
                final long descargadoVerif = descargado, totalVerif = total;
                MAIN.post(() -> detalle.setText("99 % · "
                        + formatearBytes(descargadoVerif) + " / "
                        + (totalVerif > 0 ? formatearBytes(totalVerif) : "—")
                        + " · Verificando tamaño y SHA-256…"));
                if (c.assetBytes > 0 && descargado != c.assetBytes)
                    throw new IllegalStateException("Tamaño no coincide: "
                            + descargado + " de " + c.assetBytes + " bytes");
                String sha = aHex(md.digest());
                if (!c.digestSha256.isEmpty() && !c.digestSha256.equals(sha))
                    throw new IllegalStateException("SHA-256 no coincide con el de la release");
                if (destino.exists()) destino.delete();
                if (!parcial.renameTo(destino))
                    throw new IllegalStateException("No se pudo guardar la APK descargada");
                final long descargadoFinal = descargado;
                MAIN.post(() -> {
                    barra.setProgress(100);
                    detalle.setText("100 % · " + formatearBytes(descargadoFinal) + " / "
                            + formatearBytes(descargadoFinal)
                            + " · Verificado. Abriendo instalador…");
                });
                Thread.sleep(500);
                MAIN.post(() -> { dialogo.dismiss(); pedirInstalar(a); });
            } catch (Exception e) {
                MAIN.post(() -> {
                    dialogo.dismiss();
                    new AlertDialog.Builder(a, R.style.DialogoFuturista)
                            .setTitle("No se pudo descargar la actualización")
                            .setMessage(String.valueOf(e.getMessage())
                                    + "\n\nNo se instaló nada.")
                            .setPositiveButton("Aceptar", null).show();
                });
            } finally {
                if (con != null) con.disconnect();
                DESCARGANDO.set(false);
            }
        }, "descargar-actualizacion").start();
    }

    private static void pedirInstalar(Activity a) {
        if (!puedeInstalar(a)) {
            Prefs.putBool(PREF_INSTALAR_PENDIENTE, true);
            new AlertDialog.Builder(a, R.style.DialogoFuturista)
                    .setTitle("Permiso para instalar")
                    .setMessage("Android necesita que permitas a FreeLLMAPI instalar "
                            + "aplicaciones. Al volver, se abrirá el instalador y tú "
                            + "confirmarás la instalación; no es silenciosa.")
                    .setPositiveButton("Abrir ajustes", (d, w) -> {
                        try {
                            a.startActivity(new Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + a.getPackageName())));
                        } catch (Exception e) {
                            Ui.toast(a, "No se pudo abrir ajustes: " + e.getMessage());
                        }
                    })
                    .setNegativeButton("Ahora no", (d, w) ->
                            Prefs.putBool(PREF_INSTALAR_PENDIENTE, false))
                    .show();
            return;
        }
        lanzarInstalador(a);
    }

    private static void lanzarInstalador(Activity a) {
        try {
            Uri uri = Uri.parse("content://com.dujani.freellmapi.apk/actualizacion.apk");
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Exception e) {
            Ui.toast(a, "No se pudo abrir el instalador: " + e.getMessage());
        }
    }

    public static String formatearBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        String[] u = {"KB", "MB", "GB"};
        double v = bytes;
        int i = -1;
        while (v >= 1024 && i < u.length - 1) { v /= 1024; i++; }
        return String.format(Locale.US, "%.1f %s", v, u[i]);
    }

    private static String aHex(byte[] datos) {
        StringBuilder sb = new StringBuilder();
        for (byte b : datos) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }
}
