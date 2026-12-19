/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Cliente HTTP del motor FreeLLMAPI que corre dentro de la APK en
 * http://127.0.0.1:3001.
 *
 * Autenticación automática: al primer uso consulta /api/auth/status; si el
 * motor pide configuración inicial crea la cuenta local con una contraseña
 * aleatoria guardada cifrada con {@link Cripto}; si ya está configurado,
 * inicia sesión con esas credenciales. El token de sesión y la clave
 * unificada viven solo en memoria: nunca se guardan en claro ni se
 * registran en logs (esta clase no escribe logs).
 *
 * Todo es asíncrono (ExecutorService) y los callbacks llegan en el hilo
 * principal. La única excepción es {@link #motorActivo()}, síncrono y
 * pensado para llamarse desde un hilo de fondo.
 */
public final class Api {

    public interface Cb {
        void ok(String cuerpo, int status);
        void err(String mensaje);
    }

    public interface JCb {
        void ok(JSONObject o);
        void err(String m);
    }

    public interface ACb {
        void ok(JSONArray a);
        void err(String m);
    }

    /** Ids de plataforma que acepta el servidor al añadir claves. */
    public static final String[] PROVEEDORES = {
            "google", "groq", "openrouter", "anthropic", "openai",
            "deepseek", "mistral", "cerebras", "sambanova", "together",
            "fireworks", "cohere", "huggingface", "xai", "perplexity",
            "nvidia", "cloudflare", "github", "ollama", "custom"
    };

    /** Nombres visibles alineados con {@link #PROVEEDORES}. */
    public static final String[] PROVEEDOR_NOMBRES = {
            "Google (Gemini)", "Groq", "OpenRouter", "Anthropic", "OpenAI",
            "DeepSeek", "Mistral", "Cerebras", "SambaNova", "Together",
            "Fireworks", "Cohere", "Hugging Face", "xAI", "Perplexity",
            "NVIDIA", "Cloudflare", "GitHub Models", "Ollama", "Personalizado"
    };

    private static final String BASE = "http://127.0.0.1:3001";
    private static final String EMAIL_LOCAL = "dujani@example.com";
    private static final String PREF_EMAIL_CIF = "auth_email_cif";
    private static final String PREF_PASS_CIF = "auth_pass_cif";

    private static final int TIMEOUT_CONEXION_MS = 5000;
    private static final int TIMEOUT_LECTURA_MS = 15000;
    private static final int TIMEOUT_CHAT_MS = 120000;

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(
            new ThreadFactory() {
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "freellmapi-api");
                    t.setDaemon(true);
                    return t;
                }
            });

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Object AUTH_LOCK = new Object();

    /** Token de sesión (solo memoria). */
    private static volatile String tokenSesion;
    /** Cookie de sesión si el motor la usa en vez de / además del token. */
    private static volatile String cookieSesion;
    /** Clave unificada para /v1 (solo memoria, nunca en logs). */
    private static volatile String claveUnificadaCache;

    private Api() {
    }

    /** Prepara Prefs. Llamar al arrancar; idempotente. */
    public static void init(Context context) {
        if (context != null) Prefs.init(context);
    }

    // ------------------------------------------------------------------
    // Estado del motor
    // ------------------------------------------------------------------

    /**
     * GET /api/ping con timeout corto. SÍNCRONO: llamar solo desde un hilo
     * de fondo. Devuelve true si el motor responde con éxito.
     */
    public static boolean motorActivo() {
        try {
            Resultado r = peticion("GET", "/api/ping", null, null, null, 1500, 1500);
            return r.status >= 200 && r.status < 300;
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------------
    // Peticiones genéricas autenticadas
    // ------------------------------------------------------------------

    /** GET autenticado. ok recibe cuerpo y status HTTP tal cual. */
    public static void get(String ruta, Cb cb) {
        ejecutar(() -> peticionAutenticada("GET", ruta, null), cb);
    }

    /** POST autenticado con cuerpo JSON (null se envía como {}). */
    public static void post(String ruta, JSONObject body, Cb cb) {
        ejecutar(() -> peticionAutenticada("POST", ruta, body), cb);
    }

    /** DELETE autenticado. */
    public static void delete(String ruta, Cb cb) {
        ejecutar(() -> peticionAutenticada("DELETE", ruta, null), cb);
    }

    /**
     * POST a rutas /v1/... con Bearer de la clave unificada (obtenida
     * internamente). ok recibe cuerpo y status HTTP tal cual.
     */
    public static void postV1(String ruta, JSONObject body, Cb cb) {
        ejecutar(() -> peticionV1("POST", ruta, body, TIMEOUT_LECTURA_MS), cb);
    }

    // ------------------------------------------------------------------
    // Endpoints del panel
    // ------------------------------------------------------------------

    public static void modelos(ACb cb) {
        arrayDe("/api/models", new String[]{"models", "data", "items"}, cb);
    }

    public static void claves(ACb cb) {
        arrayDe("/api/keys", new String[]{"keys", "data", "items"}, cb);
    }

    /** Añade una clave de proveedor. La clave nunca se registra en logs. */
    public static void anadirClave(String plataforma, String clave, String etiqueta, JCb cb) {
        final String plat = plataforma == null ? "" : plataforma.trim();
        final String key = clave == null ? "" : clave.trim();
        final String label = etiqueta == null ? "" : etiqueta.trim();
        if (plat.isEmpty()) {
            errEnMain(cb, "Falta la plataforma");
            return;
        }
        if (key.isEmpty()) {
            errEnMain(cb, "Falta la clave API");
            return;
        }
        ejecutarJson(() -> {
            JSONObject body = new JSONObject();
            body.put("platform", plat);
            body.put("apiKey", key);
            body.put("label", label);
            Resultado r = peticionAutenticada("POST", "/api/keys", body);
            exigirExito(r, key);
            return objetoDe(r.cuerpo, "key");
        }, cb, key);
    }

    public static void borrarClave(int id, Cb cb) {
        ejecutar(() -> peticionAutenticada("DELETE", "/api/keys/" + id, null), cb);
    }

    public static void probarClave(int id, Cb cb) {
        ejecutar(() -> peticionAutenticada("POST", "/api/keys/" + id + "/test",
                new JSONObject()), cb);
    }

    public static void salud(JCb cb) {
        objetoDeRuta("/api/health", cb);
    }

    public static void analitica(JCb cb) {
        objetoDeRuta("/api/analytics/summary", cb);
    }

    public static void registros(JCb cb) {
        objetoDeRuta("/api/logs", cb);
    }

    public static void perfiles(ACb cb) {
        arrayDe("/api/profiles", new String[]{"profiles", "data", "items"}, cb);
    }

    public static void perfilesCliente(ACb cb) {
        arrayDe("/api/client-profiles",
                new String[]{"clientProfiles", "profiles", "data", "items"}, cb);
    }

    /**
     * GET /api/settings/api-key: devuelve el objeto del servidor, que trae
     * {apiKey}. La clave no se registra en logs en ningún caso.
     */
    public static void claveUnificada(JCb cb) {
        ejecutarJson(() -> {
            String clave = obtenerClaveUnificada(true);
            JSONObject o = new JSONObject();
            o.put("apiKey", clave);
            return o;
        }, cb, null);
    }

    // ------------------------------------------------------------------
    // API compatible con OpenAI (/v1)
    // ------------------------------------------------------------------

    /**
     * POST /v1/chat/completions con la clave unificada.
     * mensajes: array [{role, content}, ...]. modelo vacío => "auto".
     * Timeout de lectura de 120 s.
     */
    public static void chat(JSONArray mensajes, String modelo, JCb cb) {
        final JSONArray msgs = mensajes == null ? new JSONArray() : mensajes;
        final String model = (modelo == null || modelo.trim().isEmpty())
                ? "auto" : modelo.trim();
        ejecutarJson(() -> {
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("messages", msgs);
            Resultado r = peticionV1("POST", "/v1/chat/completions", body, TIMEOUT_CHAT_MS);
            exigirExito(r, claveUnificadaCache);
            return objetoDe(r.cuerpo, null);
        }, cb, null);
    }

    public static void modelosV1(JCb cb) {
        ejecutarJson(() -> {
            Resultado r = peticionV1("GET", "/v1/models", null, TIMEOUT_LECTURA_MS);
            exigirExito(r, claveUnificadaCache);
            return objetoDe(r.cuerpo, "data");
        }, cb, null);
    }

    // ------------------------------------------------------------------
    // Detección de proveedor por prefijo de clave
    // ------------------------------------------------------------------

    /**
     * Devuelve el id de plataforma (de {@link #PROVEEDORES}) que sugiere el
     * prefijo de la clave, o "" si no se puede saber (p. ej. "sk-" a secas,
     * que usan varios proveedores).
     */
    public static String detectarProveedor(String clave) {
        if (clave == null) return "";
        String k = clave.trim();
        if (k.isEmpty()) return "";
        if (k.startsWith("sk-ant-")) return "anthropic";
        if (k.startsWith("sk-or-")) return "openrouter";
        if (k.startsWith("sk-proj-")) return "openai";
        if (k.startsWith("gsk_")) return "groq";
        if (k.startsWith("AIza")) return "google";
        if (k.startsWith("hf_")) return "huggingface";
        if (k.startsWith("xai-")) return "xai";
        if (k.startsWith("pplx-")) return "perplexity";
        if (k.startsWith("nvapi-")) return "nvidia";
        if (k.startsWith("csk-")) return "cerebras";
        if (k.startsWith("fw_")) return "fireworks";
        if (k.startsWith("ghp_") || k.startsWith("github_pat_")) return "github";
        // "sk-" genérico y cualquier otro formato: ambiguo, que elija el usuario.
        return "";
    }

    // ------------------------------------------------------------------
    // Autenticación automática
    // ------------------------------------------------------------------

    /**
     * Garantiza una sesión válida (token y/o cookie en memoria).
     * Solo se llama desde hilos de fondo; serializado con AUTH_LOCK.
     */
    private static void asegurarSesion() throws Exception {
        if (tokenSesion != null || cookieSesion != null) return;
        synchronized (AUTH_LOCK) {
            if (tokenSesion != null || cookieSesion != null) return;

            Resultado estado = peticion("GET", "/api/auth/status", null, null, null,
                    TIMEOUT_CONEXION_MS, TIMEOUT_LECTURA_MS);
            if (estado.status < 200 || estado.status >= 300) {
                throw new Exception("El motor no respondió al estado de autenticación (HTTP "
                        + estado.status + "). ¿Está el motor en marcha?");
            }
            JSONObject o = objetoSeguro(estado.cuerpo);
            boolean needsSetup = o.optBoolean("needsSetup", o.optBoolean("needs_setup", false));

            if (needsSetup) {
                configurarCuentaLocal();
            } else {
                iniciarSesionConGuardadas();
            }
        }
    }

    /** Primera vez: genera contraseña, la guarda cifrada y crea la cuenta. */
    private static void configurarCuentaLocal() throws Exception {
        String password = generarPassword();
        // Guardar ANTES de crear la cuenta: si la app muere entre crearla y
        // guardarla, la contraseña se perdería y no habría forma de entrar.
        Prefs.put(PREF_EMAIL_CIF, Cripto.cifrar(EMAIL_LOCAL));
        Prefs.put(PREF_PASS_CIF, Cripto.cifrar(password));

        JSONObject body = new JSONObject();
        body.put("email", EMAIL_LOCAL);
        body.put("password", password);
        Resultado r = peticion("POST", "/api/auth/setup", body, null, null,
                TIMEOUT_CONEXION_MS, TIMEOUT_LECTURA_MS);
        if (r.status < 200 || r.status >= 300) {
            throw new Exception("No se pudo crear la cuenta local del motor: "
                    + mensajeError(r, password));
        }
        guardarSesion(r);
        if (tokenSesion == null && cookieSesion == null) {
            // La creación no devolvió sesión: entrar con las credenciales nuevas.
            login(EMAIL_LOCAL, password);
        }
    }

    /** Motor ya configurado: entrar con las credenciales guardadas cifradas. */
    private static void iniciarSesionConGuardadas() throws Exception {
        String emailCif = Prefs.get(PREF_EMAIL_CIF, null);
        String passCif = Prefs.get(PREF_PASS_CIF, null);
        if (emailCif == null || passCif == null) {
            throw new Exception("El motor ya está configurado pero esta app no tiene "
                    + "credenciales guardadas. Borra los datos del motor o de la app "
                    + "para volver a configurarlo.");
        }
        String email;
        String password;
        try {
            email = Cripto.descifrar(emailCif);
            password = Cripto.descifrar(passCif);
        } catch (Exception e) {
            throw new Exception("No se pudieron descifrar las credenciales guardadas. "
                    + "Borra los datos de la app para volver a configurar el motor.");
        }
        login(email, password);
    }

    private static void login(String email, String password) throws Exception {
        JSONObject body = new JSONObject();
        body.put("email", email);
        body.put("password", password);
        Resultado r = peticion("POST", "/api/auth/login", body, null, null,
                TIMEOUT_CONEXION_MS, TIMEOUT_LECTURA_MS);
        if (r.status < 200 || r.status >= 300) {
            throw new Exception("No se pudo iniciar sesión en el motor local: "
                    + mensajeError(r, password)
                    + " Las credenciales guardadas pueden no coincidir con las del motor.");
        }
        guardarSesion(r);
        if (tokenSesion == null && cookieSesion == null) {
            throw new Exception("El motor aceptó el inicio de sesión pero no devolvió "
                    + "token ni cookie de sesión.");
        }
    }

    /** Extrae token (varios nombres posibles) y/o cookie de una respuesta auth. */
    private static void guardarSesion(Resultado r) {
        String token = buscarToken(objetoSeguro(r.cuerpo), 0);
        if (token != null && !token.isEmpty()) tokenSesion = token;
        if (r.cookie != null && !r.cookie.isEmpty()) cookieSesion = r.cookie;
    }

    private static String buscarToken(JSONObject o, int profundidad) {
        if (o == null || profundidad > 2) return null;
        String[] claves = {"token", "sessionToken", "accessToken", "access_token",
                "authToken", "jwt"};
        for (String c : claves) {
            String v = o.optString(c, null);
            if (v != null && !v.isEmpty()) return v;
        }
        String[] contenedores = {"data", "auth", "session"};
        for (String c : contenedores) {
            JSONObject hijo = o.optJSONObject(c);
            if (hijo != null) {
                String v = buscarToken(hijo, profundidad + 1);
                if (v != null) return v;
            }
        }
        return null;
    }

    private static void invalidarSesion(String tokenUsado, String cookieUsada) {
        synchronized (AUTH_LOCK) {
            if (tokenUsado != null && tokenUsado.equals(tokenSesion)) tokenSesion = null;
            if (cookieUsada != null && cookieUsada.equals(cookieSesion)) cookieSesion = null;
            // Si la sesión cayó, la clave unificada cacheada puede estar caducada.
            claveUnificadaCache = null;
        }
    }

    private static String generarPassword() {
        String mayus = "ABCDEFGHJKLMNPQRSTUVWXYZ";
        String minus = "abcdefghijkmnpqrstuvwxyz";
        String digitos = "23456789";
        String simbolos = "!#$%&*+-=?";
        String todo = mayus + minus + digitos + simbolos;
        SecureRandom rnd = new SecureRandom();
        int longitud = 32;
        char[] chars = new char[longitud];
        chars[0] = mayus.charAt(rnd.nextInt(mayus.length()));
        chars[1] = minus.charAt(rnd.nextInt(minus.length()));
        chars[2] = digitos.charAt(rnd.nextInt(digitos.length()));
        chars[3] = simbolos.charAt(rnd.nextInt(simbolos.length()));
        for (int i = 4; i < longitud; i++) {
            chars[i] = todo.charAt(rnd.nextInt(todo.length()));
        }
        for (int i = longitud - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        return new String(chars);
    }

    // ------------------------------------------------------------------
    // Clave unificada y /v1
    // ------------------------------------------------------------------

    /** Obtiene (y cachea en memoria) la clave unificada. Hilo de fondo. */
    private static String obtenerClaveUnificada(boolean forzar) throws Exception {
        String cache = claveUnificadaCache;
        if (!forzar && cache != null && !cache.isEmpty()) return cache;
        Resultado r = peticionAutenticada("GET", "/api/settings/api-key", null);
        exigirExito(r, null);
        JSONObject o = objetoSeguro(r.cuerpo);
        String clave = o.optString("apiKey", null);
        if (clave == null || clave.isEmpty()) clave = o.optString("api_key", null);
        if (clave == null || clave.isEmpty()) clave = o.optString("key", null);
        if (clave == null || clave.isEmpty()) {
            JSONObject data = o.optJSONObject("data");
            if (data != null) clave = data.optString("apiKey", null);
        }
        if (clave == null || clave.isEmpty()) {
            throw new Exception("El motor no devolvió la clave unificada.");
        }
        claveUnificadaCache = clave;
        return clave;
    }

    /** Petición /v1 con clave unificada; si da 401 la renueva y reintenta una vez. */
    private static Resultado peticionV1(String metodo, String ruta, JSONObject body,
                                        int timeoutLecturaMs) throws Exception {
        String clave = obtenerClaveUnificada(false);
        Resultado r = peticion(metodo, ruta, body, clave, null,
                TIMEOUT_CONEXION_MS, timeoutLecturaMs);
        if (r.status == 401) {
            claveUnificadaCache = null;
            clave = obtenerClaveUnificada(true);
            r = peticion(metodo, ruta, body, clave, null,
                    TIMEOUT_CONEXION_MS, timeoutLecturaMs);
        }
        return r;
    }

    // ------------------------------------------------------------------
    // Núcleo HTTP (síncrono, hilos de fondo)
    // ------------------------------------------------------------------

    private static final class Resultado {
        final int status;
        final String cuerpo;
        final String cookie;

        Resultado(int status, String cuerpo, String cookie) {
            this.status = status;
            this.cuerpo = cuerpo == null ? "" : cuerpo;
            this.cookie = cookie;
        }
    }

    private interface Trabajo {
        Resultado hacer() throws Exception;
    }

    private interface TrabajoJson {
        JSONObject hacer() throws Exception;
    }

    private interface TrabajoArray {
        JSONArray hacer() throws Exception;
    }

    /** Petición con sesión; si da 401 reautentica y reintenta una sola vez. */
    private static Resultado peticionAutenticada(String metodo, String ruta,
                                                 JSONObject body) throws Exception {
        asegurarSesion();
        String token = tokenSesion;
        String cookie = cookieSesion;
        Resultado r = peticion(metodo, ruta, body, token, cookie,
                TIMEOUT_CONEXION_MS, TIMEOUT_LECTURA_MS);
        if (r.status == 401) {
            invalidarSesion(token, cookie);
            asegurarSesion();
            r = peticion(metodo, ruta, body, tokenSesion, cookieSesion,
                    TIMEOUT_CONEXION_MS, TIMEOUT_LECTURA_MS);
        }
        return r;
    }

    private static Resultado peticion(String metodo, String ruta, JSONObject body,
                                      String bearer, String cookie,
                                      int timeoutConexionMs, int timeoutLecturaMs)
            throws Exception {
        String path = ruta == null ? "/" : (ruta.startsWith("/") ? ruta : "/" + ruta);
        HttpURLConnection conn = (HttpURLConnection) new URL(BASE + path).openConnection();
        try {
            conn.setRequestMethod(metodo);
            conn.setConnectTimeout(timeoutConexionMs);
            conn.setReadTimeout(timeoutLecturaMs);
            conn.setRequestProperty("Accept", "application/json");
            if (bearer != null && !bearer.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + bearer);
            }
            if (cookie != null && !cookie.isEmpty()) {
                conn.setRequestProperty("Cookie", cookie);
            }
            if ("POST".equals(metodo) || "PUT".equals(metodo) || "PATCH".equals(metodo)) {
                byte[] datos = (body == null ? "{}" : body.toString())
                        .getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setFixedLengthStreamingMode(datos.length);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(datos);
                }
            }
            int status = conn.getResponseCode();
            InputStream in = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String cuerpo = leer(in);
            return new Resultado(status, cuerpo, extraerCookie(conn));
        } finally {
            conn.disconnect();
        }
    }

    private static String leer(InputStream in) throws Exception {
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

    private static String extraerCookie(HttpURLConnection conn) {
        Map<String, List<String>> cabeceras = conn.getHeaderFields();
        if (cabeceras == null) return null;
        for (Map.Entry<String, List<String>> e : cabeceras.entrySet()) {
            if (e.getKey() != null && "Set-Cookie".equalsIgnoreCase(e.getKey())
                    && e.getValue() != null) {
                StringBuilder sb = new StringBuilder();
                for (String v : e.getValue()) {
                    if (v == null) continue;
                    String par = v.split(";", 2)[0].trim();
                    if (par.isEmpty()) continue;
                    if (sb.length() > 0) sb.append("; ");
                    sb.append(par);
                }
                if (sb.length() > 0) return sb.toString();
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Ayudantes de respuesta
    // ------------------------------------------------------------------

    private static void objetoDeRuta(String ruta, JCb cb) {
        ejecutarJson(() -> {
            Resultado r = peticionAutenticada("GET", ruta, null);
            exigirExito(r, null);
            return objetoDe(r.cuerpo, "items");
        }, cb, null);
    }

    private static void arrayDe(String ruta, String[] clavesArray, ACb cb) {
        ejecutarArray(() -> {
            Resultado r = peticionAutenticada("GET", ruta, null);
            exigirExito(r, null);
            return arrayDeCuerpo(r.cuerpo, clavesArray);
        }, cb);
    }

    /** Objeto JSON del cuerpo; si es un array lo envuelve bajo claveEnvoltura. */
    private static JSONObject objetoDe(String cuerpo, String claveEnvoltura) throws Exception {
        String s = cuerpo == null ? "" : cuerpo.trim();
        if (s.isEmpty()) return new JSONObject();
        if (s.startsWith("{")) return new JSONObject(s);
        if (s.startsWith("[")) {
            JSONObject o = new JSONObject();
            o.put(claveEnvoltura == null ? "items" : claveEnvoltura, new JSONArray(s));
            return o;
        }
        JSONObject o = new JSONObject();
        o.put("raw", s);
        return o;
    }

    private static JSONArray arrayDeCuerpo(String cuerpo, String[] clavesArray)
            throws Exception {
        String s = cuerpo == null ? "" : cuerpo.trim();
        if (s.isEmpty()) return new JSONArray();
        if (s.startsWith("[")) return new JSONArray(s);
        JSONObject o = new JSONObject(s);
        for (String clave : clavesArray) {
            JSONArray a = o.optJSONArray(clave);
            if (a != null) return a;
        }
        JSONObject data = o.optJSONObject("data");
        if (data != null) {
            for (String clave : clavesArray) {
                JSONArray a = data.optJSONArray(clave);
                if (a != null) return a;
            }
        }
        return new JSONArray();
    }

    private static JSONObject objetoSeguro(String cuerpo) {
        try {
            String s = cuerpo == null ? "" : cuerpo.trim();
            if (s.startsWith("{")) return new JSONObject(s);
        } catch (Exception ignored) {
            // Cuerpo no JSON: se trata como objeto vacío.
        }
        return new JSONObject();
    }

    /** Lanza excepción con mensaje claro si el status no es 2xx. */
    private static void exigirExito(Resultado r, String secreto) throws Exception {
        if (r.status < 200 || r.status >= 300) {
            throw new Exception(mensajeError(r, secreto));
        }
    }

    /** Mensaje de error del servidor, saneado para no filtrar secretos. */
    private static String mensajeError(Resultado r, String secreto) {
        String mensaje = null;
        JSONObject o = objetoSeguro(r.cuerpo);
        String[] campos = {"error", "message", "detail", "mensaje"};
        for (String campo : campos) {
            Object v = o.opt(campo);
            if (v instanceof String && !((String) v).trim().isEmpty()) {
                mensaje = ((String) v).trim();
                break;
            }
            if (v instanceof JSONObject) {
                String m = ((JSONObject) v).optString("message", null);
                if (m != null && !m.trim().isEmpty()) {
                    mensaje = m.trim();
                    break;
                }
            }
        }
        if (mensaje == null) mensaje = "Error HTTP " + r.status;
        else mensaje = mensaje + " (HTTP " + r.status + ")";
        return sanear(mensaje, secreto);
    }

    private static String sanear(String mensaje, String secreto) {
        String m = mensaje == null ? "Error desconocido" : mensaje;
        if (secreto != null && !secreto.isEmpty()) {
            m = m.replace(secreto, "***");
        }
        if (claveUnificadaCache != null && !claveUnificadaCache.isEmpty()) {
            m = m.replace(claveUnificadaCache, "***");
        }
        if (tokenSesion != null && !tokenSesion.isEmpty()) {
            m = m.replace(tokenSesion, "***");
        }
        if (m.length() > 300) m = m.substring(0, 300) + "…";
        return m;
    }

    private static String mensajeExcepcion(Exception e, String secreto) {
        String m = e.getMessage();
        if (m == null || m.trim().isEmpty()) {
            m = "No se pudo contactar con el motor local (127.0.0.1:3001). "
                    + "Comprueba que el motor está en marcha.";
        }
        return sanear(m, secreto);
    }

    // ------------------------------------------------------------------
    // Ejecución asíncrona y callbacks en el hilo principal
    // ------------------------------------------------------------------

    private static void ejecutar(Trabajo trabajo, Cb cb) {
        if (cb == null) return;
        EXECUTOR.execute(() -> {
            try {
                Resultado r = trabajo.hacer();
                MAIN.post(() -> cb.ok(r.cuerpo, r.status));
            } catch (Exception e) {
                String m = mensajeExcepcion(e, null);
                MAIN.post(() -> cb.err(m));
            }
        });
    }

    private static void ejecutarJson(TrabajoJson trabajo, JCb cb, String secreto) {
        if (cb == null) return;
        EXECUTOR.execute(() -> {
            try {
                JSONObject o = trabajo.hacer();
                MAIN.post(() -> cb.ok(o == null ? new JSONObject() : o));
            } catch (Exception e) {
                String m = mensajeExcepcion(e, secreto);
                MAIN.post(() -> cb.err(m));
            }
        });
    }

    private static void ejecutarArray(TrabajoArray trabajo, ACb cb) {
        if (cb == null) return;
        EXECUTOR.execute(() -> {
            try {
                JSONArray a = trabajo.hacer();
                MAIN.post(() -> cb.ok(a == null ? new JSONArray() : a));
            } catch (Exception e) {
                String m = mensajeExcepcion(e, null);
                MAIN.post(() -> cb.err(m));
            }
        });
    }

    private static void errEnMain(JCb cb, String mensaje) {
        if (cb == null) return;
        MAIN.post(() -> cb.err(mensaje));
    }
}
