/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.Consumer;

/**
 * Utilidades de red compartidas (v1.4.1, fusión de repetidos de riesgo).
 *
 * Antes había cinco descargas con progreso, tres clientes HTTP de texto y
 * tres ping al motor copiados en distintas clases; ahora todos pasan por
 * aquí. Cada llamante conserva sus timeouts, su User-Agent, sus mensajes
 * de error y su forma de pintar el progreso 0-100: esta clase solo mueve
 * bytes y avisa de los hechos/total reales, nunca inventa el 100 (el 100
 * lo pone cada llamante tras verificar su archivo).
 */
public final class Red {

    /** Puerto del motor local FreeLLMAPI dentro de la APK (única definición). */
    public static final int PUERTO_MOTOR = 3001;
    /** Host:puerto del motor, para textos de estado. */
    public static final String HOST_MOTOR = "127.0.0.1:" + PUERTO_MOTOR;
    /** Base HTTP del motor local. */
    public static final String BASE_MOTOR = "http://" + HOST_MOTOR;
    /** Endpoint compatible OpenAI del motor local. */
    public static final String ENDPOINT_V1 = BASE_MOTOR + "/v1";

    private Red() {
    }

    /** Aviso de progreso real: bytes escritos y total declarado (o alternativo). */
    public interface Progreso {
        void avance(long hechos, long total);
    }

    /** Cancelación cooperativa pedida por el usuario. */
    public interface Cancelacion {
        boolean cancelada();
    }

    /** Opciones de una descarga; los valores por defecto no cambian nada visible. */
    public static final class Opciones {
        public int timeoutConexionMs = 15000;
        public int timeoutLecturaMs = 30000;
        /** Null = no enviar User-Agent propio (como hacía la descarga de IA local). */
        public String userAgent = "FreeLLMAPI-Android";
        /** True = exigir HTTP 200; false = dejar que getInputStream() lance. */
        public boolean exigir200 = true;
        /** Sufijo del mensaje si no es 200: «HTTP 404» + sufijo. */
        public String sufijoErrorHttp = "";
        /** Total a usar si el servidor no declara Content-Length (<=0: ninguno). */
        public long totalAlternativo = 0;
        /** Si no es null, se actualiza con cada bloque escrito (verificación SHA). */
        public MessageDigest digest;
        public Cancelacion cancelacion;
        public String mensajeCancelacion = "descarga cancelada";
        public Progreso progreso;
        /** 0 = avisar en cada bloque; >0 = como mucho un aviso cada N ms. */
        public long intervaloAvisoMs = 0;
        /** Recibe la conexión al abrirla (p. ej. para poder desconectarla al cancelar). */
        public Consumer<HttpURLConnection> alAbrir;
    }

    /** Resultado de una descarga: bytes escritos, total usado y código HTTP. */
    public static final class Resultado {
        public final long hechos;
        public final long total;
        public final int codigo;

        Resultado(long hechos, long total, int codigo) {
            this.hechos = hechos;
            this.total = total;
            this.codigo = codigo;
        }
    }

    /**
     * Abre una conexión HTTP con timeouts y User-Agent. El llamante pone el
     * método, las cabeceras extra y es dueño de desconectarla.
     */
    public static HttpURLConnection abrir(String url, int timeoutConexionMs,
                                          int timeoutLecturaMs, String userAgent)
            throws IOException {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(timeoutConexionMs);
        con.setReadTimeout(timeoutLecturaMs);
        if (userAgent != null) con.setRequestProperty("User-Agent", userAgent);
        return con;
    }

    /**
     * GET /api/ping al motor local. SÍNCRONO: solo desde un hilo de fondo.
     * Devuelve el código HTTP; lanza si no hay respuesta.
     */
    public static int pingMotor(int timeoutMs) throws IOException {
        HttpURLConnection con = abrir(BASE_MOTOR + "/api/ping",
                timeoutMs, timeoutMs, null);
        try {
            return con.getResponseCode();
        } finally {
            con.disconnect();
        }
    }

    /** Lee un flujo de texto UTF-8 completo conservando su contenido tal cual. */
    public static String leerTexto(InputStream in) throws IOException {
        if (in == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buf = new char[4096];
            int n;
            while ((n = br.read(buf)) != -1) {
                sb.append(buf, 0, n);
            }
        }
        return sb.toString();
    }

    /** Lee un flujo de texto UTF-8 línea a línea y lo concatena sin saltos (JSON). */
    public static String leerLineas(InputStream in) throws IOException {
        if (in == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String linea;
            while ((linea = br.readLine()) != null) sb.append(linea);
        }
        return sb.toString();
    }

    /**
     * Descarga {@code url} escribiendo en {@code destino} (no lo cierra: es
     * del llamante, salvo en {@link #descargarAArchivo}). Avisa del progreso
     * real tras cada bloque escrito y respeta la cancelación cooperativa
     * antes de escribir el bloque siguiente.
     */
    public static Resultado descargar(String url, OutputStream destino, Opciones op)
            throws Exception {
        HttpURLConnection con = abrir(url, op.timeoutConexionMs,
                op.timeoutLecturaMs, op.userAgent);
        try {
            if (op.alAbrir != null) op.alAbrir.accept(con);
            int codigo = -1;
            if (op.exigir200) {
                codigo = con.getResponseCode();
                if (codigo != 200) {
                    throw new IllegalStateException("HTTP " + codigo + op.sufijoErrorHttp);
                }
            }
            long total = con.getContentLengthLong();
            if (total <= 0 && op.totalAlternativo > 0) total = op.totalAlternativo;
            long hechos = 0;
            long ultimoAviso = 0;
            try (InputStream in = con.getInputStream()) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (op.cancelacion != null && op.cancelacion.cancelada()) {
                        throw new Exception(op.mensajeCancelacion);
                    }
                    destino.write(buf, 0, n);
                    if (op.digest != null) op.digest.update(buf, 0, n);
                    hechos += n;
                    if (op.progreso != null) {
                        long ahora = System.currentTimeMillis();
                        if (op.intervaloAvisoMs <= 0
                                || ahora - ultimoAviso >= op.intervaloAvisoMs
                                || hechos == total) {
                            ultimoAviso = ahora;
                            op.progreso.avance(hechos, total);
                        }
                    }
                }
            }
            return new Resultado(hechos, total, codigo);
        } finally {
            con.disconnect();
        }
    }

    /** Descarga a un archivo (lo crea/trunca y lo cierra al terminar o fallar). */
    public static Resultado descargarAArchivo(String url, File destino, Opciones op)
            throws Exception {
        try (FileOutputStream out = new FileOutputStream(destino)) {
            return descargar(url, out, op);
        }
    }

    /** Descarga a memoria y devuelve los bytes tal cual. */
    public static byte[] descargarBytes(String url, Opciones op) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        descargar(url, bos, op);
        return bos.toByteArray();
    }

    /**
     * Descarga reanudable a {@code parcial}: si ya hay bytes, pide
     * «Range: bytes=N-» y añade al final solo si el servidor responde
     * 206; si responde 200 (ignora Range) empieza de cero truncando.
     * 416 con parcial completo se acepta como terminado. Errores HTTP
     * con mensaje claro en español. Nunca borra el parcial: conservarlo
     * o borrarlo es decisión del llamante. El progreso avisa bytes
     * totales en disco (incluido lo reanudado) y total real.
     */
    public static Resultado descargarReanudable(String url, File parcial, Opciones op)
            throws Exception {
        long ya = parcial.isFile() ? parcial.length() : 0;
        HttpURLConnection con = abrir(url, op.timeoutConexionMs,
                op.timeoutLecturaMs, op.userAgent);
        try {
            if (op.alAbrir != null) op.alAbrir.accept(con);
            if (ya > 0) con.setRequestProperty("Range", "bytes=" + ya + "-");
            int codigo = con.getResponseCode();
            if (codigo == 416 && ya > 0) {
                long total = totalDeContentRange(con.getHeaderField("Content-Range"));
                if (total > 0 && ya >= total) return new Resultado(ya, total, codigo);
                throw new IOException("HTTP 416: el parcial guardado ("
                        + ya + " bytes) no encaja con el archivo del servidor");
            }
            if (codigo != 200 && codigo != 206) {
                throw new IOException("HTTP " + codigo + ": "
                        + (codigo == 404 ? "archivo no encontrado en el servidor"
                                : codigo == 403 ? "acceso denegado por el servidor"
                                : "el servidor rechazó la descarga"));
            }
            boolean reanuda = codigo == 206 && ya > 0;
            long hechos = reanuda ? ya : 0;
            long total;
            if (reanuda) {
                total = totalDeContentRange(con.getHeaderField("Content-Range"));
                if (total <= 0) {
                    long resto = con.getContentLengthLong();
                    total = resto > 0 ? ya + resto : 0;
                }
            } else {
                total = con.getContentLengthLong();
            }
            if (total <= 0 && op.totalAlternativo > 0) total = op.totalAlternativo;
            if (op.progreso != null) op.progreso.avance(hechos, total);
            try (InputStream in = con.getInputStream();
                 FileOutputStream out = new FileOutputStream(parcial, reanuda)) {
                byte[] buf = new byte[65536];
                int n;
                long ultimoAviso = 0;
                while ((n = in.read(buf)) > 0) {
                    if (op.cancelacion != null && op.cancelacion.cancelada()) {
                        out.flush();
                        throw new Exception(op.mensajeCancelacion);
                    }
                    out.write(buf, 0, n);
                    if (op.digest != null) op.digest.update(buf, 0, n);
                    hechos += n;
                    if (op.progreso != null) {
                        long ahora = System.currentTimeMillis();
                        if (op.intervaloAvisoMs <= 0
                                || ahora - ultimoAviso >= op.intervaloAvisoMs
                                || hechos == total) {
                            ultimoAviso = ahora;
                            op.progreso.avance(hechos, total);
                        }
                    }
                }
                out.flush();
            }
            return new Resultado(hechos, total, codigo);
        } finally {
            con.disconnect();
        }
    }

    /** Total de «Content-Range: bytes N-M/TOTAL» (o «bytes *&#47;TOTAL»). */
    private static long totalDeContentRange(String cr) {
        if (cr == null) return 0;
        int barra = cr.lastIndexOf('/');
        if (barra < 0) return 0;
        try {
            return Long.parseLong(cr.substring(barra + 1).trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
