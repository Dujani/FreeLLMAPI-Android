package com.dujani.freellmapi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Pruebas JVM sin Android: java CveCoreTest (exit != 0 si falla). */
public class CveCoreTest {
    static int fallos = 0;
    static void ok(boolean cond, String nombre) {
        System.out.println((cond ? "OK  " : "FAIL") + " " + nombre);
        if (!cond) fallos++;
    }
    static CveCore.Vulnerabilidad vuln(String id, double cvss, boolean kev, double epss) {
        CveCore.Vulnerabilidad v = new CveCore.Vulnerabilidad();
        v.id = id; v.cvss = cvss; v.cvssVersion = "3.1"; v.kev = kev; v.epss = epss;
        v.producto = "log4j-core"; v.versionCorregida = "2.17.0";
        v.rangos.add(new String[]{"2.0.0", "2.17.0"});
        return v;
    }
    public static void main(String[] args) {
        // Identificadores
        Set<String> ids = CveCore.extraerIdentificadores(
                "falla CVE-2021-44228 y GHSA-jfh8-c2jp-5v3q CWE-502 cpe:2.3:a:apache:log4j:2.14.1");
        ok(ids.contains("CVE-2021-44228"), "extrae CVE");
        ok(ids.toString().toLowerCase().contains("ghsa-jfh8"), "extrae GHSA");
        ok(ids.contains("CWE-502"), "extrae CWE");
        ok(CveCore.extraerIdentificadores("sin nada").isEmpty(), "sin identificadores");

        // Versiones
        ok(CveCore.compararVersiones("2.14.1", "2.17.0") < 0, "version menor");
        ok(CveCore.compararVersiones("2.17.0", "2.17.0") == 0, "version igual");
        ok(CveCore.compararVersiones("1.0.0-rc1", "1.0.0") < 0, "prerelease menor");
        ok(CveCore.compararVersiones("10.0", "9.9") > 0, "numerico no lexicografico");
        ok(CveCore.enRango("2.14.1", "2.0.0", "2.17.0"), "en rango");
        ok(!CveCore.enRango("2.17.0", "2.0.0", "2.17.0"), "fuera de rango (exclusivo)");

        // Aplicabilidad + semáforo 5 estados
        CveCore.Vulnerabilidad critica = vuln("CVE-2021-44228", 10.0, true, 0.97);
        CveCore.Evaluacion e = CveCore.evaluar(critica, true, "2.14.1", "2026-08-01", true);
        ok(e.aplicabilidad == CveCore.Aplicabilidad.CONFIRMED, "confirmada");
        ok(e.semaforo == CveCore.Semaforo.ROJO, "rojo critico KEV confirmado");

        CveCore.Vulnerabilidad alta = vuln("CVE-2024-0001", 8.1, false, 0.1);
        e = CveCore.evaluar(alta, true, "2.14.1", "", true);
        ok(e.semaforo == CveCore.Semaforo.NARANJA, "naranja alto confirmado");

        e = CveCore.evaluar(critica, false, "", "", true);
        ok(e.aplicabilidad == CveCore.Aplicabilidad.POTENTIAL, "potencial sin producto");
        ok(e.semaforo == CveCore.Semaforo.AMARILLO, "amarillo potencial aunque CVSS 10");

        e = CveCore.evaluar(critica, true, "2.17.0", "", true);
        ok(e.aplicabilidad == CveCore.Aplicabilidad.PATCHED, "corregida");
        ok(e.semaforo == CveCore.Semaforo.VERDE, "verde corregida");

        CveCore.Vulnerabilidad rango = vuln("CVE-2024-0002", 9.8, true, 0.9);
        rango.versionCorregida = "";
        e = CveCore.evaluar(rango, true, "1.2.3", "", true);
        ok(e.aplicabilidad == CveCore.Aplicabilidad.NOT_APPLICABLE, "no aplicable fuera de rango");
        ok(e.semaforo == CveCore.Semaforo.VERDE, "verde no aplicable aunque KEV");

        e = CveCore.evaluar(null, false, "", "", false);
        ok(e.aplicabilidad == CveCore.Aplicabilidad.UNKNOWN, "unknown sin registro");
        ok(e.semaforo == CveCore.Semaforo.GRIS, "gris sin informacion");

        e = CveCore.evaluar(critica, false, "", "", false);
        ok(e.semaforo == CveCore.Semaforo.GRIS, "gris sin evidencia de producto");

        // Correlación por alias, no por texto
        CveCore.Vulnerabilidad a = vuln("GHSA-jfh8-c2jp-5v3q", -1, false, -1);
        a.alias.add("CVE-2021-44228"); a.titulo = "Log4Shell";
        CveCore.Vulnerabilidad b = vuln("CVE-2021-44228", 10.0, true, 0.97);
        CveCore.Vulnerabilidad c = vuln("CVE-2024-9999", 5.0, false, -1);
        c.titulo = "Log4Shell parecido pero distinto";
        List<CveCore.Vulnerabilidad> fusion = CveCore.correlacionar(
                new ArrayList<CveCore.Vulnerabilidad>(Arrays.asList(a, b, c)));
        ok(fusion.size() == 2, "correlacion fusiona alias y no texto similar");
        ok(fusion.get(0).cvss == 10.0 && fusion.get(0).kev, "fusion conserva CVSS/KEV");

        // Catálogo de fuentes
        List<CveCore.Fuente> fuentes = CveCore.catalogoFuentes();
        long integradas = fuentes.stream().filter(f -> f.integrada).count();
        ok(integradas == 7, "7 fuentes integradas declaradas");
        ok(fuentes.size() >= 80, "catalogo mundial amplio: " + fuentes.size());
        ok(fuentes.stream().anyMatch(f -> f.clase == CveCore.ClaseFuente.CREDENTIAL_REQUIRED),
                "hay fuentes con credencial clasificadas");
        ok(fuentes.stream().anyMatch(f -> f.clase == CveCore.ClaseFuente.LICENSED),
                "hay fuentes licenciadas clasificadas");

        System.out.println(fallos == 0 ? "TODAS OK" : fallos + " FALLOS");
        if (fallos > 0) System.exit(1);
    }
}
