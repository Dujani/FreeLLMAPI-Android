/*
 * FreeLLMAPI Android — GLOBAL CVE & Vulnerability Intelligence (núcleo puro).
 * Sin dependencias Android: testeable en JVM. No inventa datos: lo que no
 * consta queda UNKNOWN/GRIS con la evidencia que lo justifica.
 */
package com.dujani.freellmapi;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CveCore {
    private CveCore() {}

    public enum Aplicabilidad { CONFIRMED, POTENTIAL, NOT_APPLICABLE, PATCHED, UNKNOWN }
    public enum Semaforo { ROJO, NARANJA, AMARILLO, VERDE, GRIS }
    public enum ClaseFuente { PUBLIC, CREDENTIAL_REQUIRED, LICENSED, MANUAL_ONLY, UNAVAILABLE, DEPRECATED }

    public static final class Vulnerabilidad {
        public String id = "";                 // CVE/GHSA/OSV principal
        public Set<String> alias = new LinkedHashSet<String>();
        public String titulo = "";
        public String descripcion = "";
        public double cvss = -1;               // -1 = sin asignar
        public String cvssVersion = "";
        public String severidad = "";
        public Set<String> cwe = new LinkedHashSet<String>();
        public Set<String> cpe = new LinkedHashSet<String>();
        public List<String> referencias = new ArrayList<String>();
        public List<String> fuentes = new ArrayList<String>();
        public String publicado = "";
        public String modificado = "";
        public boolean kev = false;
        public String kevFecha = "";
        public double epss = -1;
        public double epssPercentil = -1;
        public String producto = "";
        public String fabricante = "";
        public String versionCorregida = "";
        public List<String[]> rangos = new ArrayList<String[]>(); // [desdeIncl, hastaExcl]
        public String crudoHash = "";

        public void fusionar(Vulnerabilidad o) {
            if (o == null) return;
            if (id.isEmpty()) id = o.id;
            alias.addAll(o.alias); if (!o.id.isEmpty()) alias.add(o.id);
            if (titulo.isEmpty()) titulo = o.titulo;
            if (descripcion.length() < o.descripcion.length()) descripcion = o.descripcion;
            if (o.cvss > cvss) { cvss = o.cvss; cvssVersion = o.cvssVersion; }
            if (severidad.isEmpty()) severidad = o.severidad;
            cwe.addAll(o.cwe); cpe.addAll(o.cpe);
            for (String r : o.referencias) if (!referencias.contains(r)) referencias.add(r);
            for (String f : o.fuentes) if (!fuentes.contains(f)) fuentes.add(f);
            if (publicado.isEmpty()) publicado = o.publicado;
            if (o.modificado.compareTo(modificado) > 0) modificado = o.modificado;
            kev = kev || o.kev; if (kevFecha.isEmpty()) kevFecha = o.kevFecha;
            if (o.epss >= 0) { epss = o.epss; epssPercentil = o.epssPercentil; }
            if (producto.isEmpty()) producto = o.producto;
            if (fabricante.isEmpty()) fabricante = o.fabricante;
            if (versionCorregida.isEmpty()) versionCorregida = o.versionCorregida;
            rangos.addAll(o.rangos);
        }
    }

    public static final class Evaluacion {
        public Aplicabilidad aplicabilidad = Aplicabilidad.UNKNOWN;
        public Semaforo semaforo = Semaforo.GRIS;
        public List<String> evidencia = new ArrayList<String>();
        public String resumen() {
            StringBuilder sb = new StringBuilder();
            sb.append("Semáforo ").append(semaforo.name())
              .append(" · Aplicabilidad ").append(aplicabilidad.name());
            for (String e : evidencia) sb.append("\n- ").append(e);
            return sb.toString();
        }
    }

    public static final class Fuente {
        public final String id, nombre, url;
        public final ClaseFuente clase;
        public final boolean integrada;
        public Fuente(String id, String nombre, String url, ClaseFuente clase, boolean integrada) {
            this.id = id; this.nombre = nombre; this.url = url; this.clase = clase; this.integrada = integrada;
        }
    }

    /** Catálogo mundial: integrada=true solo si hay conector probado en la app/backend. */
    public static List<Fuente> catalogoFuentes() {
        List<Fuente> l = new ArrayList<Fuente>();
        // Integradas y verificadas (conector real)
        l.add(new Fuente("osv", "OSV (Google)", "https://api.osv.dev/v1", ClaseFuente.PUBLIC, true));
        l.add(new Fuente("cisa-kev", "CISA Known Exploited Vulnerabilities", "https://www.cisa.gov/known-exploited-vulnerabilities-catalog", ClaseFuente.PUBLIC, true));
        l.add(new Fuente("first-epss", "FIRST EPSS", "https://api.first.org/data/v1/epss", ClaseFuente.PUBLIC, true));
        l.add(new Fuente("nvd", "NIST National Vulnerability Database", "https://services.nvd.nist.gov/rest/json/cves/2.0", ClaseFuente.PUBLIC, true));
        l.add(new Fuente("github-advisory", "GitHub Advisory Database", "https://api.github.com/advisories", ClaseFuente.PUBLIC, true));
        l.add(new Fuente("circl", "CIRCL Vulnerability Lookup", "https://vulnerability.circl.lu/api", ClaseFuente.PUBLIC, true));
        l.add(new Fuente("euvd", "European Vulnerability Database (ENISA)", "https://euvdservices.enisa.europa.eu/api", ClaseFuente.PUBLIC, true));
        // Públicas sin conector completo todavía: no se afirma integración
        String[][] pub = {
            {"cve-list","CVE Program / CVE List v5","https://www.cve.org"},
            {"cert-cc","CERT/CC Vulnerability Notes","https://www.kb.cert.org/vuls/"},
            {"first","FIRST (CVSS/EPSS)","https://www.first.org"},
            {"opencve","OpenCVE","https://www.opencve.io"},
            {"jvn","JVN / JVN iPedia","https://jvn.jp"},
            {"bsi","BSI (Alemania)","https://www.bsi.bund.de"},
            {"cert-fr","CERT-FR","https://www.cert.ssi.gouv.fr"},
            {"incibe","INCIBE-CERT","https://www.incibe.es/incibe-cert"},
            {"ccn-cert","CCN-CERT","https://www.ccn-cert.cni.es"},
            {"ncsc-uk","NCSC UK","https://www.ncsc.gov.uk"},
            {"ncsc-nl","NCSC-NL","https://www.ncsc.nl"},
            {"ccb-be","CCB Belgium","https://ccb.belgium.be"},
            {"ncsc-ch","NCSC Switzerland","https://www.ncsc.admin.ch"},
            {"cert-at","CERT.at","https://cert.at"},
            {"ncsc-fi","NCSC-FI","https://www.kyberturvallisuuskeskus.fi"},
            {"cert-se","CERT-SE","https://www.cert.se"},
            {"cert-polska","CERT Polska","https://cert.pl"},
            {"csirt-italia","CSIRT Italia","https://www.csirt.gov.it"},
            {"cert-in","CERT-In","https://www.cert-in.org.in"},
            {"krcert","KrCERT","https://www.krcert.or.kr"},
            {"cert-br","CERT.br","https://cert.br"},
            {"unam-cert","UNAM-CERT","https://www.cert.unam.mx"},
            {"cert-eu","CERT-EU","https://cert.europa.eu"},
            {"cisa-adv","CISA Advisories","https://www.cisa.gov/news-events/cybersecurity-advisories"},
            {"android-bulletin","Android Security Bulletins","https://source.android.com/docs/security/bulletin"},
            {"aosp","Android Open Source Project","https://source.android.com"},
            {"pixel-bulletin","Google Pixel Security Bulletins","https://source.android.com/docs/security/bulletin/pixel"},
            {"qualcomm","Qualcomm Security Bulletins","https://docs.qualcomm.com/product/publicresources/securitybulletin"},
            {"mediatek","MediaTek Security Bulletins","https://corp.mediatek.com/product-security-bulletin"},
            {"arm","ARM Security Updates","https://developer.arm.com/documentation/107760"},
            {"samsung","Samsung Security Updates","https://security.samsungmobile.com"},
            {"nvidia","NVIDIA Security Bulletins","https://www.nvidia.com/en-us/security/"},
            {"intel","Intel Security Advisories","https://www.intel.com/content/www/us/en/security-center/default.html"},
            {"amd","AMD Security Advisories","https://www.amd.com/en/resources/product-security.html"},
            {"apple","Apple Security Releases","https://support.apple.com/en-us/100100"},
            {"microsoft","Microsoft Security Response Center","https://msrc.microsoft.com/update-guide"},
            {"mozilla","Mozilla Security Advisories","https://www.mozilla.org/en-US/security/known-vulnerabilities/"},
            {"cisco","Cisco Security Advisories","https://sec.cloudapps.cisco.com/security/center/publicationListing.x"},
            {"fortinet","Fortinet PSIRT","https://www.fortiguard.com/psirt"},
            {"paloalto","Palo Alto Networks Security Advisories","https://security.paloaltonetworks.com"},
            {"juniper","Juniper Security Advisories","https://supportportal.juniper.net"},
            {"ibm","IBM Security Bulletins","https://www.ibm.com/support/pages/bulletin/"},
            {"oracle","Oracle Critical Patch Updates","https://www.oracle.com/security-alerts/"},
            {"sap","SAP Security Notes","https://support.sap.com/en/my-support/knowledge-base/security-notes-news.html"},
            {"broadcom","Broadcom Security Advisories","https://support.broadcom.com/security-advisory"},
            {"adobe","Adobe Security Bulletins","https://helpx.adobe.com/security.html"},
            {"dell","Dell Security Advisories","https://www.dell.com/support/security/en-us"},
            {"hp","HP Security Bulletins","https://support.hp.com/us-en/security-bulletins"},
            {"lenovo","Lenovo Security Advisories","https://support.lenovo.com/us/en/product_security/home"},
            {"asus","ASUS Security Advisories","https://www.asus.com/content/asus-product-security-advisory/"},
            {"xiaomi","Xiaomi Security Center","https://trust.mi.com/misrc"},
            {"motorola","Motorola Security Updates","https://en-us.support.motorola.com/app/software-security-update"},
            {"oneplus","OnePlus Security Updates","https://www.oneplus.com/global/security"},
            {"debian","Debian Security Tracker","https://security-tracker.debian.org"},
            {"ubuntu","Ubuntu Security Notices","https://ubuntu.com/security/notices"},
            {"redhat","Red Hat Security Data","https://access.redhat.com/security/data"},
            {"fedora","Fedora Security Advisories","https://bodhi.fedoraproject.org/updates/?type=security"},
            {"suse","SUSE Security","https://www.suse.com/support/security/"},
            {"alpine","Alpine Security","https://security.alpinelinux.org"},
            {"arch","Arch Linux Security","https://security.archlinux.org"},
            {"freebsd","FreeBSD Security Advisories","https://www.freebsd.org/security/advisories.html"},
            {"openbsd","OpenBSD Security Advisories","https://www.openbsd.org/security.html"},
            {"oracle-linux","Oracle Linux Security","https://linux.oracle.com/errata/"},
            {"amazon-linux","Amazon Linux Security Center","https://alas.aws.amazon.com"},
            {"pypa","PyPA Advisory Database","https://github.com/pypa/advisory-database"},
            {"rustsec","RustSec Advisory Database","https://rustsec.org"},
            {"go-vuln","Go Vulnerability Database","https://pkg.go.dev/vuln/"},
            {"friendsofphp","FriendsOfPHP Security Advisories","https://github.com/FriendsOfPHP/security-advisories"},
            {"rubysec","RubySec","https://rubysec.com"},
            {"maven","Maven Central / OSS Index","https://central.sonatype.com"},
            {"gradle","Gradle Security Advisories","https://gradle.org/security/"},
            {"npm","npm Advisory Database","https://github.com/advisories?query=type%3Areviewed+ecosystem%3Anpm"},
            {"exploitdb","Exploit Database","https://www.exploit-db.com"},
            {"rapid7","Rapid7 Vulnerability Database","https://www.rapid7.com/db/"},
            {"packetstorm","Packet Storm","https://packetstormsecurity.com"},
            {"attackerkb","AttackerKB","https://attackerkb.com"},
            {"mitre-cwe","MITRE CWE","https://cwe.mitre.org"},
            {"mitre-capec","MITRE CAPEC","https://capec.mitre.org"},
            {"mitre-attack","MITRE ATT&CK","https://attack.mitre.org"},
        };
        for (String[] p : pub) l.add(new Fuente(p[0], p[1], p[2], ClaseFuente.PUBLIC, false));
        l.add(new Fuente("vulncheck", "VulnCheck", "https://vulncheck.com", ClaseFuente.CREDENTIAL_REQUIRED, false));
        l.add(new Fuente("vuldb", "VulDB", "https://vuldb.com", ClaseFuente.LICENSED, false));
        return l;
    }

    private static final Pattern P_CVE = Pattern.compile("CVE-\\d{4}-\\d{4,}", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_GHSA = Pattern.compile("GHSA-[a-z0-9]{4}-[a-z0-9]{4}-[a-z0-9]{4}", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_CWE = Pattern.compile("CWE-\\d+", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_CPE = Pattern.compile("cpe:2\\.3:[^\\s\"']+", Pattern.CASE_INSENSITIVE);

    public static Set<String> extraerIdentificadores(String texto) {
        Set<String> out = new LinkedHashSet<String>();
        if (texto == null) return out;
        Matcher m = P_CVE.matcher(texto);
        while (m.find()) out.add(m.group().toUpperCase(Locale.ROOT));
        m = P_GHSA.matcher(texto);
        while (m.find()) out.add(m.group().toLowerCase(Locale.ROOT).replace("ghsa", "GHSA"));
        m = P_CWE.matcher(texto);
        while (m.find()) out.add(m.group().toUpperCase(Locale.ROOT));
        m = P_CPE.matcher(texto);
        while (m.find()) out.add(m.group());
        return out;
    }

    /** Correlación por identificadores compartidos (nunca por similitud textual). */
    public static List<Vulnerabilidad> correlacionar(List<Vulnerabilidad> lista) {
        Map<String, Vulnerabilidad> porId = new LinkedHashMap<String, Vulnerabilidad>();
        List<Vulnerabilidad> out = new ArrayList<Vulnerabilidad>();
        for (Vulnerabilidad v : lista) {
            Set<String> ids = new LinkedHashSet<String>(v.alias);
            if (!v.id.isEmpty()) ids.add(v.id);
            Vulnerabilidad destino = null;
            for (String id : ids) {
                Vulnerabilidad e = porId.get(id.toUpperCase(Locale.ROOT));
                if (e != null) { destino = e; break; }
            }
            if (destino == null) { destino = v; out.add(v); }
            else destino.fusionar(v);
            for (String id : ids) porId.put(id.toUpperCase(Locale.ROOT), destino);
            if (!destino.id.isEmpty()) porId.put(destino.id.toUpperCase(Locale.ROOT), destino);
        }
        return out;
    }

    /** Comparador de versiones por segmentos numéricos/alfanuméricos (semver y variantes). */
    public static int compararVersiones(String a, String b) {
        if (a == null) a = ""; if (b == null) b = "";
        String[] pa = a.trim().split("[.\\-_+]");
        String[] pb = b.trim().split("[.\\-_+]");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            String x = i < pa.length ? pa[i] : "0";
            String y = i < pb.length ? pb[i] : "0";
            int c = compararSegmento(x, y);
            if (c != 0) return c;
        }
        return 0;
    }
    private static int compararSegmento(String x, String y) {
        // separa prefijo numérico y sufijo (p.ej. 1rc2, 4a)
        String[] sx = partirSegmento(x), sy = partirSegmento(y);
        long nx = sx[0].isEmpty() ? 0 : Long.parseLong(sx[0]);
        long ny = sy[0].isEmpty() ? 0 : Long.parseLong(sy[0]);
        if (nx != ny) return nx < ny ? -1 : 1;
        // sin sufijo (release) > con sufijo pre-release
        if (sx[1].isEmpty() && !sy[1].isEmpty()) return 1;
        if (!sx[1].isEmpty() && sy[1].isEmpty()) return -1;
        return sx[1].compareToIgnoreCase(sy[1]);
    }
    private static String[] partirSegmento(String s) {
        int i = 0;
        while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
        return new String[]{s.substring(0, i), s.substring(i)};
    }

    public static boolean enRango(String version, String desdeIncl, String hastaExcl) {
        if (version == null || version.isEmpty()) return false;
        if (desdeIncl != null && !desdeIncl.isEmpty() && compararVersiones(version, desdeIncl) < 0) return false;
        if (hastaExcl != null && !hastaExcl.isEmpty() && compararVersiones(version, hastaExcl) >= 0) return false;
        return true;
    }

    /**
     * Aplicabilidad con evidencia. productoCoincide/versionDetectada vienen del
     * hallazgo real; parcheSeguridad = nivel de parche Android (yyyy-MM-dd) si consta.
     */
    public static Evaluacion evaluar(Vulnerabilidad v, boolean productoCoincide,
                                     String versionDetectada, String parcheSeguridad,
                                     boolean identificadorEnHallazgo) {
        Evaluacion e = new Evaluacion();
        if (v == null) {
            e.aplicabilidad = Aplicabilidad.UNKNOWN;
            e.evidencia.add("Sin registro CVE correlacionado: no se inventa identificador.");
            e.semaforo = Semaforo.GRIS;
            return e;
        }
        boolean versionEnRango = false, versionFuera = false;
        if (versionDetectada != null && !versionDetectada.isEmpty() && !v.rangos.isEmpty()) {
            for (String[] r : v.rangos) {
                if (enRango(versionDetectada, r[0], r[1])) versionEnRango = true;
            }
            versionFuera = !versionEnRango;
        }
        boolean corregida = versionDetectada != null && !v.versionCorregida.isEmpty()
                && compararVersiones(versionDetectada, v.versionCorregida) >= 0;
        if (productoCoincide && corregida) {
            e.aplicabilidad = Aplicabilidad.PATCHED;
            e.evidencia.add("Versión detectada " + versionDetectada + " ≥ corregida " + v.versionCorregida + ".");
        } else if (productoCoincide && versionEnRango) {
            e.aplicabilidad = Aplicabilidad.CONFIRMED;
            e.evidencia.add("Producto coincide y versión " + versionDetectada + " dentro de rango vulnerable.");
        } else if (productoCoincide && versionFuera) {
            e.aplicabilidad = Aplicabilidad.NOT_APPLICABLE;
            e.evidencia.add("Producto coincide pero versión " + versionDetectada + " fuera de rangos vulnerables.");
        } else if (identificadorEnHallazgo || productoCoincide) {
            e.aplicabilidad = Aplicabilidad.POTENTIAL;
            e.evidencia.add(identificadorEnHallazgo
                    ? "Identificador presente en la evidencia del hallazgo; falta confirmar producto/versión afectados."
                    : "Producto coincide; falta versión o rango para confirmar.");
        } else {
            e.aplicabilidad = Aplicabilidad.UNKNOWN;
            e.evidencia.add("Información insuficiente para determinar aplicabilidad.");
        }
        if (parcheSeguridad != null && !parcheSeguridad.isEmpty())
            e.evidencia.add("Nivel de parche de seguridad del dispositivo: " + parcheSeguridad + ".");
        if (v.kev) e.evidencia.add("CISA KEV: explotación conocida" + (v.kevFecha.isEmpty() ? "" : " desde " + v.kevFecha) + ".");
        if (v.epss >= 0) e.evidencia.add(String.format(Locale.US, "FIRST EPSS %.4f (percentil %.3f).", v.epss, v.epssPercentil));
        if (v.cvss >= 0) e.evidencia.add(String.format(Locale.US, "CVSS %.1f (%s).", v.cvss, v.cvssVersion.isEmpty() ? "sin versión declarada" : v.cvssVersion));
        e.semaforo = semaforo(v, e.aplicabilidad);
        return e;
    }

    /** Semáforo determinista: gravedad + explotación + aplicabilidad real. */
    public static Semaforo semaforo(Vulnerabilidad v, Aplicabilidad ap) {
        if (ap == Aplicabilidad.NOT_APPLICABLE || ap == Aplicabilidad.PATCHED) return Semaforo.VERDE;
        if (ap == Aplicabilidad.UNKNOWN) return Semaforo.GRIS;
        if (ap == Aplicabilidad.POTENTIAL) return Semaforo.AMARILLO;
        // CONFIRMED
        if (v != null && (v.kev || v.cvss >= 9.0 || (v.epss >= 0.5 && v.cvss >= 7.0))) return Semaforo.ROJO;
        if (v != null && (v.cvss >= 7.0 || v.epss >= 0.5)) return Semaforo.NARANJA;
        if (v != null && v.cvss >= 4.0) return Semaforo.AMARILLO;
        return Semaforo.AMARILLO;
    }

    public static int colorSemaforo(Semaforo s) {
        switch (s) {
            case ROJO: return 0xFFD32F2F;
            case NARANJA: return 0xFFF57C00;
            case AMARILLO: return 0xFFF9A825;
            case VERDE: return 0xFF388E3C;
            default: return 0xFF757575;
        }
    }
}
