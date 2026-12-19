/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class MotorService extends Service {
    public static final String ACTION_START = "com.dujani.freellmapi.START";
    public static final String ACTION_STOP = "com.dujani.freellmapi.STOP";
    public static final String EXTRA_ORIGEN = "origen";
    public static volatile String estado = "DETENIDO";
    public static volatile String fase = "Sin iniciar";
    public static volatile String ultimoError = "";
    public static volatile String ultimoCodigoSalida = "—";
    public static volatile String ultimasLineas = "";
    private static final ArrayDeque<String> LINEAS = new ArrayDeque<>();
    private static final String CHANNEL = "motor";
    private static final int NOTIF_ID = 3001;
    private static final String[] NATIVAS = {
            "libnode_exec.so", "libzfl.so", "libcares.so", "libsqlite3.so",
            "libcryptofl.so", "libsslfl.so", "libicui18nfl.so", "libicuucfl.so",
            "libicudatafl.so", "libc++_shared.so"
    };
    private Process proceso;
    private OutputStream stdinNode;
    private Thread supervisor;
    private volatile boolean detener = false;
    private volatile boolean activoAlgunaVez = false;
    private volatile String origenDetencion = "";
    private volatile long inicioProcesoMs = 0;
    private volatile int generacion = 0;
    private static volatile int arranques = 0;
    private PowerManager.WakeLock wakeLock;

    @Override public IBinder onBind(Intent intent) { return null; }

    public static String diagnostico() {
        return "Estado: " + estado + "\nFase: " + fase +
                "\nArranques en esta sesión: " + arranques + " (reinicios automáticos: 0)" +
                "\nCódigo de salida: " + ultimoCodigoSalida +
                (ultimoError.isEmpty() ? "" : "\nÚltimo error: " + ultimoError) +
                "\nEndpoint: http://127.0.0.1:3001/v1" +
                (ultimasLineas.isEmpty() ? "" : "\nÚltimas líneas:\n" + ultimasLineas);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            String origen = intent == null ? null : intent.getStringExtra(EXTRA_ORIGEN);
            detenerMotor(origen == null ? "acción STOP sin origen" : origen);
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        estado = "INICIANDO";
        fase = "Servicio solicitado";
        ultimoError = "";
        try {
            crearCanal();
            Notification n = notificacion("Iniciando servidor local…");
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIF_ID, n);
            }
            registrar("Foreground Service iniciado");
        } catch (Exception e) {
            estado = "ERROR";
            fase = "No se pudo iniciar el Foreground Service";
            ultimoError = describir(e);
            registrar("ERROR Foreground Service: " + ultimoError);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (supervisor == null || !supervisor.isAlive()) {
            detener = false;
            origenDetencion = "";
            activoAlgunaVez = false;
            ultimoCodigoSalida = "—";
            supervisor = new Thread(this::supervisar, "motor-supervisor");
            supervisor.start();
        } else {
            registrar("INICIAR ignorado: ya hay un único proceso/supervisor en marcha; no se duplica ni se reinicia");
            if (proceso != null && proceso.isAlive() && activoAlgunaVez) {
                estado = "ACTIVO";
                fase = "Servidor respondiendo en 127.0.0.1:3001";
            }
        }
        // NOT_STICKY: si Android mata el servicio no debe relanzar Node solo en bucle.
        return START_NOT_STICKY;
    }

    private void supervisar() {
        // Un solo arranque por pulsación de INICIAR. Sin reinicio automático:
        // si Node sale, queda ERROR/DETENIDO claro y espera INICIAR manual.
        try {
            estado = "INICIANDO";
            fase = "Preparando archivos";
            File motorDir = prepararArchivos();
            fase = "Verificando librerías nativas";
            verificarNativas();
            fase = "Comprobando que el puerto 3001 esté libre";
            if (puertoYaResponde()) {
                throw new IllegalStateException("El puerto 127.0.0.1:3001 ya responde /api/ping antes de lanzar Node: "
                        + "hay una instancia anterior viva (posible huérfana de la 0.1.1). No se lanza un segundo Node. "
                        + "Pulsa DETENER SERVIDOR; si sigue respondiendo, fuerza la detención de la app en Ajustes o reinicia el teléfono y vuelve a INICIAR.");
            }
            registrar("Puerto 3001 libre; lanzando un único Node");
            fase = "Lanzando Node dentro de la APK";
            generacion++;
            int miGeneracion = generacion;
            arranques++;
            proceso = lanzar(motorDir);
            inicioProcesoMs = System.currentTimeMillis();
            registrar("Proceso Node lanzado (arranque " + arranques + ", generación " + miGeneracion + "); stdin mantenido abierto");
            leerSalida(proceso);
            Process p = proceso;
            Thread salud = new Thread(() -> vigilarSalud(p, miGeneracion), "motor-salud");
            salud.setDaemon(true);
            salud.start();
            int codigo = p.waitFor();
            long vivoMs = System.currentTimeMillis() - inicioProcesoMs;
            ultimoCodigoSalida = String.valueOf(codigo);
            boolean paradaPedida = detener;
            registrar("Proceso Node terminó: código=" + codigo + ", tiempo vivo=" + (vivoMs / 1000) + " s"
                    + ", parada pedida por la app=" + paradaPedida
                    + (origenDetencion.isEmpty() ? "" : ", origen=" + origenDetencion));
            if (!paradaPedida && codigo == 0) {
                registrar("Salida 0 sin petición de parada de la app: en server.mjs la única salida 0 es el apagado ordenado por SIGTERM/SIGINT; busca arriba «[server] SIGTERM received». No se reinicia solo.");
            }
            if (proceso == p) proceso = null;
            cerrarStdin();
            if (paradaPedida) {
                estado = "DETENIDO";
                fase = "Detenido (" + (origenDetencion.isEmpty() ? "sin origen registrado" : origenDetencion) + ")";
            } else {
                estado = "ERROR";
                fase = activoAlgunaVez
                        ? "Node salió tras estar ACTIVO; sin reinicio automático, pulsa INICIAR"
                        : "Node terminó antes de responder /api/ping; pulsa INICIAR para reintentar";
                ultimoError = "El servidor terminó con código " + codigo + " tras " + (vivoMs / 1000)
                        + " s. No se reinició solo. Revisa las últimas líneas y COPIAR LOGS.";
            }
        } catch (Exception e) {
            if (detener) {
                estado = "DETENIDO";
                fase = "Detenido (" + (origenDetencion.isEmpty() ? "sin origen registrado" : origenDetencion) + ")";
            } else {
                estado = "ERROR";
                ultimoError = describir(e);
                registrar("ERROR en fase «" + fase + "»: " + ultimoError);
            }
        }
        liberarWakeLock();
        try { stopForeground(STOP_FOREGROUND_REMOVE); } catch (Exception ignored) { }
        stopSelf();
    }

    private boolean puertoYaResponde() {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("http://127.0.0.1:3001/api/ping").openConnection();
            c.setConnectTimeout(1200); c.setReadTimeout(1200);
            int code = c.getResponseCode();
            c.disconnect();
            return code == 200;
        } catch (Exception e) {
            return false;
        }
    }

    private void cerrarStdin() {
        try { if (stdinNode != null) stdinNode.close(); } catch (Exception ignored) { }
        stdinNode = null;
    }

    private File prepararArchivos() throws Exception {
        File dir = new File(getFilesDir(), "motor");
        File data = new File(dir, "data");
        File logs = new File(dir, "logs");
        File tmp = new File(getCacheDir(), "motor-tmp");
        data.mkdirs(); logs.mkdirs(); tmp.mkdirs();
        File marca = new File(dir, ".version-1.0.0");
        if (!marca.exists()) {
            registrar("Actualizando archivos internos a 1.0.0");
            copiarAsset("server.mjs", new File(dir, "server.mjs"));
            copiarAsset("cert.pem", new File(dir, "cert.pem"));
            borrarRecursivo(new File(dir, "runtime"));
            new File(dir, ".version-0.1.0-motor").delete();
            new File(dir, ".version-0.1.1-motor").delete();
            try (FileOutputStream out = new FileOutputStream(marca)) { out.write(2); }
        }
        File server = new File(dir, "server.mjs");
        File cert = new File(dir, "cert.pem");
        if (!server.isFile() || server.length() == 0) throw new IllegalStateException("server.mjs no quedó extraído en " + server);
        if (!cert.isFile() || cert.length() == 0) throw new IllegalStateException("cert.pem no quedó extraído en " + cert);
        registrar("server.mjs listo (" + server.length() + " bytes); datos en " + data.getAbsolutePath());
        return dir;
    }

    private void borrarRecursivo(File f) {
        if (f == null || !f.exists()) return;
        File[] hijos = f.listFiles();
        if (hijos != null) for (File h : hijos) borrarRecursivo(h);
        f.delete();
    }

    private void verificarNativas() {
        File dir = new File(getApplicationInfo().nativeLibraryDir);
        registrar("nativeLibraryDir: " + dir.getAbsolutePath());
        StringBuilder faltan = new StringBuilder();
        for (String nombre : NATIVAS) {
            File f = new File(dir, nombre);
            registrar(nombre + ": " + (f.isFile() ? f.length() + " bytes, ejecutable=" + f.canExecute() : "NO EXISTE"));
            if (!f.isFile() || f.length() == 0) {
                if (faltan.length() > 0) faltan.append(", ");
                faltan.append(nombre);
            }
        }
        if (faltan.length() > 0) {
            throw new IllegalStateException("Faltan librerías nativas extraídas: " + faltan +
                    ". Revisa extractNativeLibs/useLegacyPackaging.");
        }
    }

    private void copiarAsset(String nombre, File salida) throws Exception {
        File temporal = new File(salida.getParentFile(), salida.getName() + ".tmp");
        try (InputStream in = getAssets().open(nombre); FileOutputStream out = new FileOutputStream(temporal)) {
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.getFD().sync();
        }
        if (salida.exists()) salida.delete();
        if (!temporal.renameTo(salida)) throw new IllegalStateException("No se pudo guardar " + salida.getName());
    }

    private Process lanzar(File dir) throws Exception {
        File node = new File(getApplicationInfo().nativeLibraryDir, "libnode_exec.so");
        ProcessBuilder pb = new ProcessBuilder(node.getAbsolutePath(), new File(dir, "server.mjs").getAbsolutePath());
        pb.directory(dir);
        pb.redirectErrorStream(true);
        pb.environment().put("LD_LIBRARY_PATH", getApplicationInfo().nativeLibraryDir);
        pb.environment().put("HOME", dir.getAbsolutePath());
        pb.environment().put("TMPDIR", new File(getCacheDir(), "motor-tmp").getAbsolutePath());
        pb.environment().put("HOST", "127.0.0.1");
        pb.environment().put("PORT", "3001");
        pb.environment().put("NODE_ENV", "production");
        pb.environment().put("ENCRYPTION_KEY", claveCifrado());
        pb.environment().put("FREEAPI_DB_PATH", new File(dir, "data/freeapi.db").getAbsolutePath());
        pb.environment().put("FREEAPI_ENV_PATH", new File(dir, "no.env").getAbsolutePath());
        pb.environment().put("IMAGE_NORMALIZE", "off");
        pb.environment().put("FREEAPI_VERSION", "0.16.77");
        pb.environment().put("SSL_CERT_FILE", new File(dir, "cert.pem").getAbsolutePath());
        pb.environment().put("NODE_EXTRA_CA_CERTS", new File(dir, "cert.pem").getAbsolutePath());
        pb.environment().put("PATH", getApplicationInfo().nativeLibraryDir + ":/system/bin");
        registrar("Comando: " + node.getAbsolutePath() + " " + new File(dir, "server.mjs").getAbsolutePath());
        registrar("LD_LIBRARY_PATH=" + getApplicationInfo().nativeLibraryDir + " HOST=127.0.0.1 PORT=3001");
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (wakeLock == null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FreeLLMAPI:MotorPrueba");
            wakeLock.setReferenceCounted(false);
        }
        if (!wakeLock.isHeld()) wakeLock.acquire(12L * 60L * 60L * 1000L);
        Process p = pb.start();
        // Mantener stdin abierto y referenciado: un EOF en stdin no debe apagar Node.
        stdinNode = p.getOutputStream();
        return p;
    }

    private void leerSalida(Process p) {
        Thread t = new Thread(() -> {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String linea;
                while ((linea = r.readLine()) != null) registrar("Node: " + linea);
            } catch (Exception e) {
                if (!detener) registrar("No se pudo seguir leyendo la salida de Node: " + describir(e));
            }
        }, "motor-logs");
        t.setDaemon(true);
        t.start();
    }

    private void vigilarSalud(Process p, int miGeneracion) {
        long inicio = System.currentTimeMillis();
        while (!detener && miGeneracion == generacion && p.isAlive()) {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("http://127.0.0.1:3001/api/ping").openConnection();
                c.setConnectTimeout(1500); c.setReadTimeout(1500);
                int code = c.getResponseCode();
                c.disconnect();
                if (code == 200 && p.isAlive() && miGeneracion == generacion && !detener) {
                    if (!activoAlgunaVez) registrar("/api/ping respondió HTTP 200: servidor ACTIVO");
                    activoAlgunaVez = true;
                    estado = "ACTIVO";
                    fase = "Servidor respondiendo en 127.0.0.1:3001";
                    ultimoError = "";
                    actualizarNotificacion("Servidor activo en 127.0.0.1:3001");
                } else if (!activoAlgunaVez) {
                    fase = "Esperando /api/ping (HTTP " + code + ")";
                }
            } catch (Exception e) {
                if (!activoAlgunaVez && System.currentTimeMillis() - inicio > 10000) {
                    fase = "Esperando /api/ping: " + describir(e);
                }
            }
            try { Thread.sleep(2000); } catch (InterruptedException ignored) { return; }
        }
    }

    private void detenerMotor(String origen) {
        if (detener && proceso == null) {
            registrar("Parada ya registrada (" + origenDetencion + "); nueva petición ignorada: " + origen);
            return;
        }
        detener = true;
        origenDetencion = origen;
        generacion++;
        estado = "DETENIENDO";
        fase = "Deteniendo proceso Node (" + origen + ")";
        registrar("Parada pedida por: " + origen);
        if (proceso != null) {
            Process p = proceso;
            if (p.isAlive()) {
                registrar("Enviando SIGTERM a Node (Process.destroy) por: " + origen);
                p.destroy();
            }
            try {
                if (!p.waitFor(5, TimeUnit.SECONDS)) {
                    registrar("Node no salió en 5 s; destroyForcibly (SIGKILL)");
                    p.destroyForcibly();
                    p.waitFor(5, TimeUnit.SECONDS);
                }
                ultimoCodigoSalida = String.valueOf(p.exitValue());
                registrar("Node detenido: código=" + ultimoCodigoSalida + ", origen=" + origen);
            } catch (Exception e) {
                registrar("Error esperando la parada de Node: " + describir(e));
            }
            if (proceso == p) proceso = null;
        } else {
            registrar("Parada pedida sin proceso Node vivo; origen=" + origen);
        }
        cerrarStdin();
        liberarWakeLock();
        estado = "DETENIDO";
        fase = "Detenido (" + origen + ")";
    }

    private void liberarWakeLock() {
        try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); } catch (Exception ignored) { }
    }

    @Override public void onDestroy() {
        registrar("onDestroy del servicio (estado=" + estado + ")");
        if (proceso != null && proceso.isAlive()) {
            detenerMotor("onDestroy del servicio Android");
        }
        super.onDestroy();
    }

    public void registrar(String linea) {
        String segura = sanitizar(linea);
        String hora = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        String completa = hora + " " + segura;
        synchronized (LINEAS) {
            LINEAS.addLast(completa);
            while (LINEAS.size() > 40) LINEAS.removeFirst();
            ultimasLineas = String.join("\n", LINEAS);
        }
        try {
            File logs = new File(getFilesDir(), "motor/logs");
            logs.mkdirs();
            File log = new File(logs, "server.log");
            if (log.length() > 1024 * 1024) {
                File viejo = new File(logs, "server.log.1");
                viejo.delete();
                log.renameTo(viejo);
            }
            try (FileOutputStream out = new FileOutputStream(log, true)) {
                out.write((completa + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) { }
    }

    public static String sanitizar(String linea) {
        if (linea == null) return "";
        return linea
                .replaceAll("(?i)(api[_-]?key|authorization|bearer|encryption_key|clave)\\s*[:=]?\\s*\\S+", "$1 [oculto]")
                .replaceAll("(?i)First-run setup code:\\s*\\S+", "First-run setup code: [oculto en esta pantalla]");
    }

    private static String describir(Exception e) {
        String m = e.getMessage();
        return e.getClass().getSimpleName() + (m == null || m.isEmpty() ? "" : ": " + sanitizar(m));
    }

    private String claveCifrado() throws Exception {
        File archivo = new File(getFilesDir(), "motor/clave-cifrado.bin");
        archivo.getParentFile().mkdirs();
        SecretKey clave = claveKeystore();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        if (archivo.exists()) {
            byte[] todo;
            try (FileInputStream in = new FileInputStream(archivo)) { todo = in.readAllBytes(); }
            byte[] iv = new byte[12];
            System.arraycopy(todo, 0, iv, 0, 12);
            cipher.init(Cipher.DECRYPT_MODE, clave, new GCMParameterSpec(128, iv));
            byte[] plano = cipher.doFinal(todo, 12, todo.length - 12);
            return new String(plano, StandardCharsets.UTF_8);
        }
        byte[] aleatorio = new byte[32];
        new SecureRandom().nextBytes(aleatorio);
        StringBuilder hex = new StringBuilder();
        for (byte b : aleatorio) hex.append(String.format("%02x", b));
        cipher.init(Cipher.ENCRYPT_MODE, clave);
        byte[] cifrado = cipher.doFinal(hex.toString().getBytes(StandardCharsets.UTF_8));
        try (FileOutputStream out = new FileOutputStream(archivo)) {
            out.write(cipher.getIV()); out.write(cifrado);
        }
        archivo.setReadable(false, false); archivo.setReadable(true, true);
        return hex.toString();
    }

    private SecretKey claveKeystore() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        String alias = "freellmapi-app-motor";
        if (ks.containsAlias(alias)) return ((KeyStore.SecretKeyEntry) ks.getEntry(alias, null)).getSecretKey();
        KeyGenerator gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return gen.generateKey();
    }

    private void crearCanal() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Motor FreeLLMAPI", NotificationManager.IMPORTANCE_LOW));
    }

    private Notification notificacion(String texto) {
        Intent abrir = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, abrir, PendingIntent.FLAG_IMMUTABLE);
        Intent parar = new Intent(this, MotorService.class).setAction(ACTION_STOP).putExtra(EXTRA_ORIGEN, "botón Detener de la notificación");
        PendingIntent ps = PendingIntent.getService(this, 1, parar, PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("FreeLLMAPI")
                .setContentText(texto)
                .setContentIntent(pi)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Detener", ps).build())
                .build();
    }

    private void actualizarNotificacion(String texto) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.notify(NOTIF_ID, notificacion(texto));
        } catch (Exception ignored) { }
    }
}
