/*
 * FreeLLMAPI Android — GLOBAL CVE: conectores de fuentes públicas reales.
 * OSV, CISA KEV, FIRST EPSS, NVD, GitHub Advisory, CIRCL y EUVD sin claves
 * en la APK. Cada conector valida la respuesta, respeta timeouts/reintentos
 * y registra estado/error en la base local. Sin conexión se usa la caché.
 * Nunca se envía inventario del dispositivo: solo identificadores CVE/GHSA
 * o paquete+versión que el propio hallazgo ya contiene, y al servidor
 * configurable solo con consentimiento explícito del usuario.
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CveSync {
    private CveSync() {}

    public static final class Resultado {
        public final List<String> lineas = new ArrayList<String>();
        public int actualizadas = 0;
        public int errores = 0;
        public String texto() {
            StringBuilder sb = new StringBuilder();
            for (String l : lineas) sb.append(l).append('\n');
            return sb.toString().trim();
        }
    }

    // ---------- HTTP ----------
    static String http(String metodo, String url, String cuerpoJson) throws Exception {
        Exception ultimo = null;
        for (int intento = 0; intento < 3; intento++) {
            HttpURLConnection con = null;
            try {
                con = (HttpURLConnection) new URL(url).openConnection();
                con.setConnectTimeout(12000);
                con.setReadTimeout(20000);
                con.setRequestMethod(metodo);
                con.setRequestProperty("User-Agent", "FreeLLMAPI-GlobalCVE/1.3.7");
                con.setRequestProperty("Accept", "application/json");
                if (cuerpoJson != null) {
                    con.setDoOutput(true);
                    con.setRequestProperty("Content-Type", "application/json");
                    OutputStream os = con.getOutputStream();
                    os.write(cuerpoJson.getBytes(StandardCharsets.UTF_8));
                    os.close();
                }
                int code = con.getResponseCode();
                InputStream in = code >= 200 && code < 300 ? con.getInputStream() : con.getErrorStream();
                StringBuilder sb = new StringBuilder();
                if (in != null) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                    String linea;
                    while ((linea = br.readLine()) != null) sb.append(linea);
                    br.close();
                }
                if (code == 429 || code >= 500) {
                    ultimo = new IllegalStateException("HTTP " + code + " en " + url);
                    Thread.sleep(800L * (intento + 1));
                    continue;
                }
                if (code < 200 || code >= 300)
                    throw new IllegalStateException("HTTP " + code + " en " + url);
                return sb.toString();
            } catch (Exception e) {
                ultimo = e;
                if (e instanceof IllegalStateException && e.getMessage() != null
                        && e.getMessage().startsWith("HTTP 4")) throw e;
                Thread.sleep(600L * (intento + 1));
            } finally {
                if (con != null) con.disconnect();
            }
        }
        throw ultimo == null ? new IllegalStateException("Sin respuesta de " + url) : ultimo;
    }

    // ---------- Normalización ----------
    /** Objeto normalizado compartido con el backend (server/). */
    public static CveCore.Vulnerabilidad desdeJson(JSONObject r) {
        if (r == null) return null;
        CveCore.Vulnerabilidad v = new CveCore.Vulnerabilidad();
        v.id = r.optString("id", "");
        JSONArray alias = r.optJSONArray("alias");
        if (alias != null) for (int i = 0; i < alias.length(); i++) v.alias.add(alias.optString(i));
        v.titulo = r.optString("titulo", r.optString("title", ""));
        v.descripcion = r.optString("descripcion", r.optString("description", ""));
        v.cvss = r.has("cvss") && !r.isNull("cvss") ? r.optDouble("cvss", -1) : -1;
        v.cvssVersion = r.optString("cvss_version", "");
        v.severidad = r.optString("severidad", r.optString("severity", ""));
        JSONArray cwe = r.optJSONArray("cwe");
        if (cwe != null) for (int i = 0; i < cwe.length(); i++) v.cwe.add(cwe.optString(i));
        JSONArray cpe = r.optJSONArray("cpe");
        if (cpe != null) for (int i = 0; i < cpe.length(); i++) v.cpe.add(cpe.optString(i));
        JSONArray refs = r.optJSONArray("referencias");
        if (refs != null) for (int i = 0; i < refs.length(); i++) v.referencias.add(refs.optString(i));
        JSONArray fuentes = r.optJSONArray("fuentes");
        if (fuentes != null) for (int i = 0; i < fuentes.length(); i++) v.fuentes.add(fuentes.optString(i));
        v.publicado = r.optString("publicado", "");
        v.modificado = r.optString("modificado", "");
        v.kev = r.optBoolean("kev", false);
        v.kevFecha = r.optString("kev_fecha", "");
        v.epss = r.has("epss") && !r.isNull("epss") ? r.optDouble("epss", -1) : -1;
        v.epssPercentil = r.has("epss_percentil") && !r.isNull("epss_percentil")
                ? r.optDouble("epss_percentil", -1) : -1;
        v.producto = r.optString("producto", "");
        v.fabricante = r.optString("fabricante", "");
        v.versionCorregida = r.optString("version_corregida", "");
        JSONArray rangos = r.optJSONArray("rangos");
        if (rangos != null) for (int i = 0; i < rangos.length(); i++) {
            JSONObject x = rangos.optJSONObject(i);
            if (x != null) v.rangos.add(new String[]{x.optString("desde", ""), x.optString("hasta", "")});
        }
        return v;
    }

    public static JSONObject aJson(CveCore.Vulnerabilidad v) throws Exception {
        JSONObject r = new JSONObject();
        r.put("id", v.id);
        r.put("alias", new JSONArray(v.alias));
        r.put("titulo", v.titulo); r.put("descripcion", v.descripcion);
        if (v.cvss >= 0) r.put("cvss", v.cvss);
        r.put("cvss_version", v.cvssVersion); r.put("severidad", v.severidad);
        r.put("cwe", new JSONArray(v.cwe)); r.put("cpe", new JSONArray(v.cpe));
        r.put("referencias", new JSONArray(v.referencias));
        r.put("fuentes", new JSONArray(v.fuentes));
        r.put("publicado", v.publicado); r.put("modificado", v.modificado);
        r.put("kev", v.kev); r.put("kev_fecha", v.kevFecha);
        if (v.epss >= 0) { r.put("epss", v.epss); r.put("epss_percentil", v.epssPercentil); }
        r.put("producto", v.producto); r.put("fabricante", v.fabricante);
        r.put("version_corregida", v.versionCorregida);
        JSONArray rangos = new JSONArray();
        for (String[] x : v.rangos) {
            JSONObject o = new JSONObject(); o.put("desde", x[0]); o.put("hasta", x[1]); rangos.put(o);
        }
        r.put("rangos", rangos);
        return r;
    }

    private static double cvssDeVector(String vector) {
        // OSV/GHSA dan vector; la puntuación la aporta NVD/CIRCL. No se calcula
        // a mano para no inventar: se guarda la versión del vector.
        return -1;
    }

    // ---------- Conectores ----------
    public static CveCore.Vulnerabilidad consultarOsv(String id) throws Exception {
        String txt = http("GET", "https://api.osv.dev/v1/vulns/"
                + URLEncoder.encode(id, "UTF-8"), null);
        return desdeOsv(new JSONObject(txt));
    }

    static CveCore.Vulnerabilidad desdeOsv(JSONObject o) {
        CveCore.Vulnerabilidad v = new CveCore.Vulnerabilidad();
        v.id = o.optString("id", "");
        JSONArray alias = o.optJSONArray("aliases");
        if (alias != null) for (int i = 0; i < alias.length(); i++) v.alias.add(alias.optString(i));
        v.titulo = o.optString("summary", "");
        v.descripcion = o.optString("details", "");
        v.publicado = o.optString("published", "");
        v.modificado = o.optString("modified", "");
        v.fuentes.add("osv");
        JSONArray sev = o.optJSONArray("severity");
        if (sev != null) for (int i = 0; i < sev.length(); i++) {
            JSONObject s = sev.optJSONObject(i);
            if (s == null) continue;
            String tipo = s.optString("type", "");
            String score = s.optString("score", "");
            if (tipo.startsWith("CVSS")) {
                v.cvssVersion = tipo.replace("CVSS_V", "").replace("_", ".");
                try { v.cvss = Double.parseDouble(score); }
                catch (Exception ignored) { v.cvss = cvssDeVector(score); }
            }
        }
        JSONObject db = o.optJSONObject("database_specific");
        if (db != null) {
            v.severidad = db.optString("severity", "");
            JSONArray cwes = db.optJSONArray("cwe_ids");
            if (cwes != null) for (int i = 0; i < cwes.length(); i++) v.cwe.add(cwes.optString(i));
        }
        JSONArray refs = o.optJSONArray("references");
        if (refs != null) for (int i = 0; i < refs.length(); i++) {
            JSONObject r = refs.optJSONObject(i);
            if (r != null && !r.optString("url", "").isEmpty()) v.referencias.add(r.optString("url"));
        }
        JSONArray affected = o.optJSONArray("affected");
        if (affected != null) for (int i = 0; i < affected.length(); i++) {
            JSONObject a = affected.optJSONObject(i);
            if (a == null) continue;
            JSONObject pkg = a.optJSONObject("package");
            if (pkg != null && v.producto.isEmpty()) v.producto = pkg.optString("name", "");
            JSONArray ranges = a.optJSONArray("ranges");
            if (ranges != null) for (int j = 0; j < ranges.length(); j++) {
                JSONObject rg = ranges.optJSONObject(j);
                if (rg == null) continue;
                JSONArray ev = rg.optJSONArray("events");
                String desde = "";
                if (ev != null) for (int k = 0; k < ev.length(); k++) {
                    JSONObject e = ev.optJSONObject(k);
                    if (e == null) continue;
                    if (e.has("introduced")) desde = e.optString("introduced", "");
                    if (e.has("fixed")) {
                        v.rangos.add(new String[]{"0".equals(desde) ? "" : desde, e.optString("fixed", "")});
                        if (v.versionCorregida.isEmpty()) v.versionCorregida = e.optString("fixed", "");
                    }
                    if (e.has("last_affected"))
                        v.rangos.add(new String[]{"0".equals(desde) ? "" : desde, e.optString("last_affected", "") + ".999999"});
                }
            }
        }
        return v;
    }

    public static List<CveCore.Vulnerabilidad> consultarOsvPaquete(String ecosistema, String paquete,
                                                                    String version) throws Exception {
        JSONObject q = new JSONObject();
        JSONObject pkg = new JSONObject();
        pkg.put("name", paquete); pkg.put("ecosystem", ecosistema);
        q.put("package", pkg);
        if (version != null && !version.isEmpty()) q.put("version", version);
        String txt = http("POST", "https://api.osv.dev/v1/query", q.toString());
        JSONObject o = new JSONObject(txt);
        List<CveCore.Vulnerabilidad> out = new ArrayList<CveCore.Vulnerabilidad>();
        JSONArray vulns = o.optJSONArray("vulns");
        if (vulns != null) for (int i = 0; i < vulns.length(); i++) {
            JSONObject x = vulns.optJSONObject(i);
            if (x != null) out.add(desdeOsv(x));
        }
        return out;
    }

    public static CveCore.Vulnerabilidad consultarNvd(String cve) throws Exception {
        String txt = http("GET", "https://services.nvd.nist.gov/rest/json/cves/2.0?cveId="
                + URLEncoder.encode(cve, "UTF-8"), null);
        JSONObject o = new JSONObject(txt);
        JSONArray arr = o.optJSONArray("vulnerabilities");
        if (arr == null || arr.length() == 0) return null;
        JSONObject c = arr.optJSONObject(0).optJSONObject("cve");
        if (c == null) return null;
        CveCore.Vulnerabilidad v = new CveCore.Vulnerabilidad();
        v.id = c.optString("id", cve);
        v.publicado = c.optString("published", "");
        v.modificado = c.optString("lastModified", "");
        v.fuentes.add("nvd");
        JSONArray desc = c.optJSONArray("descriptions");
        if (desc != null) for (int i = 0; i < desc.length(); i++) {
            JSONObject d = desc.optJSONObject(i);
            if (d != null && "en".equals(d.optString("lang"))) v.descripcion = d.optString("value", "");
        }
        JSONObject metrics = c.optJSONObject("metrics");
        if (metrics != null) {
            String[] claves = {"cvssMetricV40", "cvssMetricV31", "cvssMetricV30", "cvssMetricV2"};
            for (String k : claves) {
                JSONArray m = metrics.optJSONArray(k);
                if (m == null || m.length() == 0) continue;
                JSONObject data = m.optJSONObject(0).optJSONObject("cvssData");
                if (data == null) continue;
                v.cvss = data.optDouble("baseScore", -1);
                v.cvssVersion = data.optString("version", "");
                v.severidad = data.optString("baseSeverity",
                        m.optJSONObject(0).optString("baseSeverity", ""));
                break;
            }
        }
        JSONArray weak = c.optJSONArray("weaknesses");
        if (weak != null) for (int i = 0; i < weak.length(); i++) {
            JSONArray d = weak.optJSONObject(i) == null ? null
                    : weak.optJSONObject(i).optJSONArray("description");
            if (d != null) for (int j = 0; j < d.length(); j++) {
                String val = d.optJSONObject(j) == null ? "" : d.optJSONObject(j).optString("value", "");
                if (val.startsWith("CWE-")) v.cwe.add(val);
            }
        }
        JSONArray configs = c.optJSONArray("configurations");
        if (configs != null) for (int i = 0; i < configs.length(); i++) {
            JSONArray nodes = configs.optJSONObject(i) == null ? null
                    : configs.optJSONObject(i).optJSONArray("nodes");
            if (nodes == null) continue;
            for (int j = 0; j < nodes.length(); j++) {
                JSONArray matches = nodes.optJSONObject(j) == null ? null
                        : nodes.optJSONObject(j).optJSONArray("cpeMatch");
                if (matches == null) continue;
                for (int k = 0; k < matches.length(); k++) {
                    JSONObject m = matches.optJSONObject(k);
                    if (m == null) continue;
                    String criteria = m.optString("criteria", "");
                    if (!criteria.isEmpty()) v.cpe.add(criteria);
                    String desde = m.optString("versionStartIncluding", "");
                    String hasta = m.optString("versionEndExcluding", "");
                    if (!desde.isEmpty() || !hasta.isEmpty()) {
                        v.rangos.add(new String[]{desde, hasta});
                        if (v.versionCorregida.isEmpty() && !hasta.isEmpty()) v.versionCorregida = hasta;
                    }
                    // producto desde CPE: cpe:2.3:a:fabricante:producto:...
                    String[] partes = criteria.split(":");
                    if (partes.length > 4) {
                        if (v.fabricante.isEmpty()) v.fabricante = partes[3];
                        if (v.producto.isEmpty()) v.producto = partes[4];
                    }
                }
            }
        }
        JSONArray refs = c.optJSONArray("references");
        if (refs != null) for (int i = 0; i < refs.length(); i++) {
            JSONObject r = refs.optJSONObject(i);
            if (r != null && !r.optString("url", "").isEmpty()) v.referencias.add(r.optString("url"));
        }
        return v;
    }

    public static void aplicarEpss(CveCore.Vulnerabilidad v) throws Exception {
        String cve = cveDe(v);
        if (cve == null) return;
        String txt = http("GET", "https://api.first.org/data/v1/epss?cve="
                + URLEncoder.encode(cve, "UTF-8"), null);
        JSONObject o = new JSONObject(txt);
        JSONArray data = o.optJSONArray("data");
        if (data != null && data.length() > 0) {
            JSONObject d = data.optJSONObject(0);
            if (d != null) {
                v.epss = d.optDouble("epss", -1);
                v.epssPercentil = d.optDouble("percentile", -1);
                if (!v.fuentes.contains("first-epss")) v.fuentes.add("first-epss");
            }
        }
    }

    static String cveDe(CveCore.Vulnerabilidad v) {
        if (v.id != null && v.id.toUpperCase(Locale.ROOT).startsWith("CVE-")) return v.id.toUpperCase(Locale.ROOT);
        for (String a : v.alias) if (a.toUpperCase(Locale.ROOT).startsWith("CVE-")) return a.toUpperCase(Locale.ROOT);
        return null;
    }

    /** Descarga KEV y marca coincidencias; guarda hash/cursor para incremental. */
    public static int sincronizarKev(Context ctx, Set<String> cvesInteres) throws Exception {
        CveDb db = CveDb.get(ctx);
        String txt = http("GET",
                "https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json", null);
        String hash = CveDb.sha256(txt);
        String[] estado = db.estadoFuente("cisa-kev");
        JSONObject o = new JSONObject(txt);
        String versionCatalogo = o.optString("catalogVersion", "");
        if (estado != null && hash.equals(estado[3])) {
            db.estadoFuente("cisa-kev", "sin cambios (hash igual)", versionCatalogo, hash, "");
            return 0;
        }
        JSONArray vulns = o.optJSONArray("vulnerabilities");
        int marcadas = 0;
        if (vulns != null) for (int i = 0; i < vulns.length(); i++) {
            JSONObject k = vulns.optJSONObject(i);
            if (k == null) continue;
            String cve = k.optString("cveID", "");
            if (cvesInteres != null && !cvesInteres.isEmpty()
                    && !cvesInteres.contains(cve.toUpperCase(Locale.ROOT))) continue;
            CveCore.Vulnerabilidad v = db.buscar(cve);
            if (v == null) {
                v = new CveCore.Vulnerabilidad();
                v.id = cve;
                v.titulo = k.optString("vulnerabilityName", "");
                v.descripcion = k.optString("shortDescription", "");
                v.fabricante = k.optString("vendorProject", "");
                v.producto = k.optString("product", "");
                v.publicado = k.optString("dateAdded", "");
            }
            v.kev = true;
            v.kevFecha = k.optString("dateAdded", "");
            if (!v.fuentes.contains("cisa-kev")) v.fuentes.add("cisa-kev");
            db.guardar(v, k.toString());
            marcadas++;
        }
        db.estadoFuente("cisa-kev", "ok · " + marcadas + " marcadas", versionCatalogo, hash, "");
        return marcadas;
    }

    public static CveCore.Vulnerabilidad consultarGithub(String ghsa) throws Exception {
        String txt = http("GET", "https://api.github.com/advisories/"
                + URLEncoder.encode(ghsa, "UTF-8"), null);
        JSONObject o = new JSONObject(txt);
        CveCore.Vulnerabilidad v = new CveCore.Vulnerabilidad();
        v.id = o.optString("ghsa_id", ghsa);
        String cve = o.optString("cve_id", "");
        if (!cve.isEmpty() && !"null".equals(cve)) v.alias.add(cve);
        v.titulo = o.optString("summary", "");
        v.descripcion = o.optString("description", "");
        v.severidad = o.optString("severity", "");
        v.publicado = o.optString("published_at", "");
        v.modificado = o.optString("updated_at", "");
        v.fuentes.add("github-advisory");
        JSONObject cvss = o.optJSONObject("cvss");
        if (cvss != null) {
            v.cvss = cvss.optDouble("score", -1);
            String vector = cvss.optString("vector_string", "");
            if (vector.startsWith("CVSS:4")) v.cvssVersion = "4.0";
            else if (vector.startsWith("CVSS:3.1")) v.cvssVersion = "3.1";
            else if (vector.startsWith("CVSS:3")) v.cvssVersion = "3.0";
        }
        JSONArray cwes = o.optJSONArray("cwes");
        if (cwes != null) for (int i = 0; i < cwes.length(); i++) {
            JSONObject x = cwes.optJSONObject(i);
            if (x != null) v.cwe.add(x.optString("cwe_id", ""));
        }
        JSONArray refs = o.optJSONArray("references");
        if (refs != null) for (int i = 0; i < refs.length(); i++) v.referencias.add(refs.optString(i));
        JSONArray vulns = o.optJSONArray("vulnerabilities");
        if (vulns != null) for (int i = 0; i < vulns.length(); i++) {
            JSONObject x = vulns.optJSONObject(i);
            if (x == null) continue;
            JSONObject pkg = x.optJSONObject("package");
            if (pkg != null && v.producto.isEmpty()) v.producto = pkg.optString("name", "");
            String parche = x.optString("patched_versions", "");
            if (!parche.isEmpty() && !"null".equals(parche) && v.versionCorregida.isEmpty())
                v.versionCorregida = parche.replace(">=", "").trim();
        }
        return v;
    }

    public static CveCore.Vulnerabilidad consultarCircl(String id) throws Exception {
        String txt = http("GET", "https://vulnerability.circl.lu/api/vulnerability/"
                + URLEncoder.encode(id, "UTF-8"), null);
        JSONObject o = new JSONObject(txt);
        // CIRCL devuelve el registro CVE 5.0 (containers.cna) o formato propio.
        CveCore.Vulnerabilidad v = new CveCore.Vulnerabilidad();
        JSONObject meta = o.optJSONObject("cveMetadata");
        v.id = meta != null ? meta.optString("cveId", id) : o.optString("id", id);
        v.publicado = meta != null ? meta.optString("datePublished", "") : "";
        v.modificado = meta != null ? meta.optString("dateUpdated", "") : "";
        v.fuentes.add("circl");
        JSONObject containers = o.optJSONObject("containers");
        JSONObject cna = containers == null ? null : containers.optJSONObject("cna");
        if (cna != null) {
            v.titulo = cna.optString("title", "");
            JSONArray desc = cna.optJSONArray("descriptions");
            if (desc != null && desc.length() > 0)
                v.descripcion = desc.optJSONObject(0) == null ? "" : desc.optJSONObject(0).optString("value", "");
            JSONArray metrics = cna.optJSONArray("metrics");
            if (metrics != null) for (int i = 0; i < metrics.length(); i++) {
                JSONObject m = metrics.optJSONObject(i);
                if (m == null) continue;
                String[] claves = {"cvssV4_0", "cvssV3_1", "cvssV3_0"};
                for (String k : claves) {
                    JSONObject d = m.optJSONObject(k);
                    if (d != null) {
                        v.cvss = d.optDouble("baseScore", -1);
                        v.cvssVersion = d.optString("version", "");
                        v.severidad = d.optString("baseSeverity", "");
                        break;
                    }
                }
                if (v.cvss >= 0) break;
            }
            JSONArray affected = cna.optJSONArray("affected");
            if (affected != null && affected.length() > 0) {
                JSONObject a = affected.optJSONObject(0);
                if (a != null) {
                    v.fabricante = a.optString("vendor", "");
                    v.producto = a.optString("product", "");
                    JSONArray versions = a.optJSONArray("versions");
                    if (versions != null) for (int i = 0; i < versions.length(); i++) {
                        JSONObject x = versions.optJSONObject(i);
                        if (x != null && "affected".equals(x.optString("status"))) {
                            String hasta = x.optString("lessThan", "");
                            v.rangos.add(new String[]{x.optString("version", ""), hasta});
                            if (v.versionCorregida.isEmpty() && !hasta.isEmpty()) v.versionCorregida = hasta;
                        }
                    }
                }
            }
            JSONArray refs = cna.optJSONArray("references");
            if (refs != null) for (int i = 0; i < refs.length(); i++) {
                JSONObject r = refs.optJSONObject(i);
                if (r != null) v.referencias.add(r.optString("url", ""));
            }
        }
        if (v.descripcion.isEmpty()) v.descripcion = o.optString("summary", o.optString("description", ""));
        return v.id.isEmpty() ? null : v;
    }

    public static CveCore.Vulnerabilidad consultarEuvd(String id) throws Exception {
        String txt = http("GET", "https://euvdservices.enisa.europa.eu/api/search?text="
                + URLEncoder.encode(id, "UTF-8") + "&size=5", null);
        JSONObject o = new JSONObject(txt);
        JSONArray items = o.optJSONArray("items");
        if (items == null) items = o.optJSONArray("content");
        if (items == null || items.length() == 0) return null;
        for (int i = 0; i < items.length(); i++) {
            JSONObject x = items.optJSONObject(i);
            if (x == null) continue;
            String eid = x.optString("id", "");
            String aliasTxt = x.optString("aliases", "");
            if (!eid.equalsIgnoreCase(id) && !aliasTxt.toUpperCase(Locale.ROOT)
                    .contains(id.toUpperCase(Locale.ROOT))) continue;
            CveCore.Vulnerabilidad v = new CveCore.Vulnerabilidad();
            v.id = id.toUpperCase(Locale.ROOT).startsWith("CVE-") ? id.toUpperCase(Locale.ROOT) : eid;
            if (!eid.isEmpty()) v.alias.add(eid);
            for (String a : CveCore.extraerIdentificadores(aliasTxt)) v.alias.add(a);
            v.descripcion = x.optString("description", "");
            v.cvss = x.has("baseScore") && !x.isNull("baseScore") ? x.optDouble("baseScore", -1) : -1;
            v.cvssVersion = x.optString("baseScoreVersion", "");
            v.publicado = x.optString("datePublished", "");
            v.modificado = x.optString("dateUpdated", "");
            v.fuentes.add("euvd");
            String refs = x.optString("references", "");
            for (String r : refs.split("\\s+")) if (r.startsWith("http")) v.referencias.add(r);
            return v;
        }
        return null;
    }

    /**
     * Enriquece un identificador consultando fuentes en orden y fusionando por
     * alias. Guarda en caché local. Lanza solo si ninguna fuente responde y
     * no hay caché.
     */
    public static CveCore.Vulnerabilidad enriquecer(Context ctx, String identificador) throws Exception {
        CveDb db = CveDb.get(ctx);
        List<CveCore.Vulnerabilidad> partes = new ArrayList<CveCore.Vulnerabilidad>();
        List<String> errores = new ArrayList<String>();
        boolean esGhsa = identificador.toUpperCase(Locale.ROOT).startsWith("GHSA-");
        boolean esCve = identificador.toUpperCase(Locale.ROOT).startsWith("CVE-");
        try { CveCore.Vulnerabilidad v = consultarOsv(identificador); if (v != null) partes.add(v); }
        catch (Exception e) { errores.add("osv: " + e.getMessage()); }
        if (esGhsa) {
            try { partes.add(consultarGithub(identificador)); }
            catch (Exception e) { errores.add("github: " + e.getMessage()); }
        }
        // CVE asociado descubierto por OSV/GHSA
        String cve = esCve ? identificador.toUpperCase(Locale.ROOT) : null;
        if (cve == null) for (CveCore.Vulnerabilidad p : partes) {
            cve = cveDe(p); if (cve != null) break;
        }
        if (cve != null) {
            try { CveCore.Vulnerabilidad v = consultarNvd(cve); if (v != null) partes.add(v); }
            catch (Exception e) { errores.add("nvd: " + e.getMessage()); }
            try { CveCore.Vulnerabilidad v = consultarCircl(cve); if (v != null) partes.add(v); }
            catch (Exception e) { errores.add("circl: " + e.getMessage()); }
            try { CveCore.Vulnerabilidad v = consultarEuvd(cve); if (v != null) partes.add(v); }
            catch (Exception e) { errores.add("euvd: " + e.getMessage()); }
        }
        if (partes.isEmpty()) {
            CveCore.Vulnerabilidad cache = db.buscar(identificador);
            if (cache != null) return cache;
            throw new IllegalStateException("Ninguna fuente respondió para " + identificador
                    + " (" + errores + ") y no hay caché local.");
        }
        List<CveCore.Vulnerabilidad> fusion = CveCore.correlacionar(partes);
        CveCore.Vulnerabilidad v = fusion.get(0);
        // El id principal preferido es el CVE si existe.
        String cveFinal = cveDe(v);
        if (cveFinal != null && !cveFinal.equals(v.id)) { v.alias.add(v.id); v.id = cveFinal; }
        try { aplicarEpss(v); } catch (Exception e) { errores.add("epss: " + e.getMessage()); }
        // KEV desde caché local si ya se sincronizó
        CveCore.Vulnerabilidad previo = db.buscar(v.id);
        if (previo != null && previo.kev) { v.kev = true; v.kevFecha = previo.kevFecha; }
        db.guardar(v, aJson(v).toString());
        for (String f : v.fuentes) db.estadoFuente(f, "ok", "", "", "");
        return v;
    }

    private static final Pattern P_PAQUETE = Pattern.compile("\\b([a-z][a-z0-9_]*(?:\\.[a-z0-9_]+){2,})\\b");
    private static final Pattern P_VERSION = Pattern.compile("\\b(\\d+\\.\\d+(?:\\.\\d+){0,3})\\b");

    /** Extrae producto/versión candidatos del texto del hallazgo (conservador). */
    public static String[] productoVersion(String texto) {
        String producto = "", version = "";
        if (texto != null) {
            Matcher m = P_PAQUETE.matcher(texto);
            while (m.find()) {
                String p = m.group(1);
                if (!p.startsWith("android.permission") && !p.contains("freellmapi")) { producto = p; break; }
            }
            Matcher mv = P_VERSION.matcher(texto);
            if (mv.find()) version = mv.group(1);
        }
        return new String[]{producto, version};
    }

    /**
     * Evalúa un hallazgo: identificadores explícitos -> fuentes; si no hay,
     * paquete Android detectado -> OSV ecosistema Android; si nada, UNKNOWN.
     * Guarda la evaluación para mostrarla offline en la tarjeta existente.
     */
    public static String evaluarHallazgo(Context ctx, String titulo, String evidencia, String origen) {
        CveDb db = CveDb.get(ctx);
        String hash = CveDb.sha256(titulo + "|" + evidencia + "|" + origen);
        Set<String> ids = CveCore.extraerIdentificadores(titulo + " " + evidencia);
        String[] pv = productoVersion(titulo + " " + evidencia);
        String parche = Build.VERSION.SECURITY_PATCH == null ? "" : Build.VERSION.SECURITY_PATCH;
        try {
            CveCore.Vulnerabilidad mejor = null;
            CveCore.Evaluacion mejorEval = null;
            for (String id : ids) {
                if (id.startsWith("CWE-") || id.startsWith("cpe:")) continue;
                CveCore.Vulnerabilidad v = enriquecer(ctx, id);
                boolean productoCoincide = !pv[0].isEmpty() && !v.producto.isEmpty()
                        && (pv[0].toLowerCase(Locale.ROOT).contains(v.producto.toLowerCase(Locale.ROOT))
                        || v.producto.toLowerCase(Locale.ROOT).contains(pv[0].toLowerCase(Locale.ROOT)));
                CveCore.Evaluacion e = CveCore.evaluar(v, productoCoincide, pv[1], parche, true);
                if (mejorEval == null || e.semaforo.ordinal() < mejorEval.semaforo.ordinal()) {
                    mejor = v; mejorEval = e;
                }
            }
            if (mejor == null && !pv[0].isEmpty()) {
                List<CveCore.Vulnerabilidad> lista = consultarOsvPaquete("Android", pv[0], pv[1]);
                for (CveCore.Vulnerabilidad v : lista) {
                    db.guardar(v, aJson(v).toString());
                    CveCore.Evaluacion e = CveCore.evaluar(v, true, pv[1], parche, false);
                    if (mejorEval == null || e.semaforo.ordinal() < mejorEval.semaforo.ordinal()) {
                        mejor = v; mejorEval = e;
                    }
                }
                if (mejor == null) {
                    CveCore.Evaluacion e = new CveCore.Evaluacion();
                    e.aplicabilidad = CveCore.Aplicabilidad.UNKNOWN;
                    e.semaforo = CveCore.Semaforo.GRIS;
                    e.evidencia.add("OSV no devolvió vulnerabilidades para " + pv[0]
                            + (pv[1].isEmpty() ? "" : " " + pv[1])
                            + ". La ausencia de CVE no significa que sea seguro.");
                    String resumen = resumen(null, e);
                    db.guardarEvaluacion(hash, "", e, resumen);
                    return resumen;
                }
            }
            if (mejor == null) {
                CveCore.Evaluacion e = CveCore.evaluar(null, false, "", parche, false);
                String resumen = resumen(null, e);
                db.guardarEvaluacion(hash, "", e, resumen);
                return resumen;
            }
            String resumen = resumen(mejor, mejorEval);
            db.guardarEvaluacion(hash, mejor.id, mejorEval, resumen);
            return resumen;
        } catch (Exception ex) {
            // Offline: evaluación desde caché si existe
            for (String id : ids) {
                CveCore.Vulnerabilidad v = db.buscar(id);
                if (v != null) {
                    CveCore.Evaluacion e = CveCore.evaluar(v, false, pv[1], parche, true);
                    e.evidencia.add("Sin conexión: resultado desde caché local. Error: " + ex.getMessage());
                    String resumen = resumen(v, e);
                    db.guardarEvaluacion(hash, v.id, e, resumen);
                    return resumen;
                }
            }
            CveCore.Evaluacion e = new CveCore.Evaluacion();
            e.aplicabilidad = CveCore.Aplicabilidad.UNKNOWN;
            e.semaforo = CveCore.Semaforo.GRIS;
            e.evidencia.add("Fuentes no disponibles y sin caché: " + ex.getMessage());
            String resumen = resumen(null, e);
            db.guardarEvaluacion(hash, "", e, resumen);
            return resumen;
        }
    }

    public static String resumen(CveCore.Vulnerabilidad v, CveCore.Evaluacion e) {
        StringBuilder sb = new StringBuilder();
        sb.append("● Semáforo ").append(e.semaforo.name())
          .append(" · ").append(e.aplicabilidad.name());
        if (v != null) {
            sb.append("\n").append(v.id);
            if (!v.alias.isEmpty()) sb.append(" · alias ").append(v.alias);
            if (!v.titulo.isEmpty()) sb.append("\n").append(v.titulo);
            if (v.cvss >= 0) sb.append(String.format(Locale.US, "\nCVSS %.1f (%s)", v.cvss, v.cvssVersion));
            if (v.epss >= 0) sb.append(String.format(Locale.US, " · EPSS %.4f", v.epss));
            if (v.kev) sb.append(" · CISA KEV explotación conocida");
            if (!v.cwe.isEmpty()) sb.append("\n").append(v.cwe);
            if (!v.producto.isEmpty()) sb.append("\nProducto: ")
                    .append(v.fabricante.isEmpty() ? "" : v.fabricante + " ").append(v.producto);
            if (!v.versionCorregida.isEmpty()) sb.append("\nVersión corregida: ").append(v.versionCorregida);
            if (!v.fuentes.isEmpty()) sb.append("\nFuentes: ").append(v.fuentes);
            if (!v.publicado.isEmpty()) sb.append("\nPublicado: ").append(v.publicado);
            if (!v.modificado.isEmpty()) sb.append(" · Modificado: ").append(v.modificado);
            if (!v.descripcion.isEmpty()) sb.append("\n").append(
                    v.descripcion.length() > 600 ? v.descripcion.substring(0, 600) + "…" : v.descripcion);
            for (int i = 0; i < Math.min(5, v.referencias.size()); i++)
                sb.append("\n").append(v.referencias.get(i));
        }
        for (String ev : e.evidencia) sb.append("\n- ").append(ev);
        return sb.toString();
    }

    /** Sincronización completa: KEV + refresco de CVE en caché + servidor si hay consentimiento. */
    public static Resultado sincronizar(Context ctx, Set<String> cvesHallazgos) {
        Resultado r = new Resultado();
        CveDb db = CveDb.get(ctx);
        try {
            int n = sincronizarKev(ctx, cvesHallazgos);
            r.actualizadas += n;
            r.lineas.add("CISA KEV: ok (" + n + " coincidencias marcadas)");
        } catch (Exception e) {
            r.errores++;
            db.estadoFuente("cisa-kev", "error", null, null, String.valueOf(e.getMessage()));
            r.lineas.add("CISA KEV: error — " + e.getMessage() + " (se conserva la caché)");
        }
        if (cvesHallazgos != null) for (String cve : cvesHallazgos) {
            try {
                enriquecer(ctx, cve);
                r.actualizadas++;
                r.lineas.add(cve + ": actualizado (OSV/NVD/CIRCL/EUVD/EPSS)");
            } catch (Exception e) {
                r.errores++;
                r.lineas.add(cve + ": " + e.getMessage());
            }
        }
        // Servidor configurable: solo si el usuario lo configuró y consintió.
        String servidor = Prefs.get("cve_servidor", "");
        boolean consentimiento = Prefs.getBool("cve_servidor_consentimiento", false);
        if (!servidor.isEmpty() && consentimiento) {
            try {
                String cursor = db.getSync("servidor_cursor", "");
                String url = servidor.replaceAll("/+$", "") + "/api/v1/sync/delta?cursor="
                        + URLEncoder.encode(cursor, "UTF-8");
                String txt = http("GET", url, null);
                String nuevo = db.aplicarDelta(new JSONObject(txt));
                db.estadoFuente("servidor", "ok", nuevo, "", "");
                r.lineas.add("Servidor CVE: delta aplicado, cursor " + nuevo);
                r.actualizadas++;
            } catch (Exception e) {
                r.errores++;
                db.estadoFuente("servidor", "error", null, null, String.valueOf(e.getMessage()));
                r.lineas.add("Servidor CVE: error — " + e.getMessage() + " (réplica anterior conservada)");
            }
        } else if (!servidor.isEmpty()) {
            r.lineas.add("Servidor CVE configurado pero sin consentimiento: no se contacta.");
        }
        db.putSync("ultima_sync", String.valueOf(System.currentTimeMillis()));
        return r;
    }
}
