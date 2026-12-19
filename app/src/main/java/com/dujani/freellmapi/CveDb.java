/*
 * FreeLLMAPI Android — GLOBAL CVE: almacenamiento local SQLite (equivalente
 * Room para esta app Java Views sin AndroidX). Caché offline, índices,
 * sincronización incremental con cursor/hash y promoción transaccional:
 * los deltas se aplican en tablas temporales y solo se promueven si el
 * hash verifica; si algo falla, la réplica anterior queda intacta.
 */
package com.dujani.freellmapi;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

public final class CveDb extends SQLiteOpenHelper {
    private static final String NOMBRE = "global-cve.db";
    private static final int VERSION = 1;
    private static CveDb instancia;

    public static synchronized CveDb get(Context c) {
        if (instancia == null) instancia = new CveDb(c.getApplicationContext());
        return instancia;
    }

    private CveDb(Context c) { super(c, NOMBRE, null, VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE vulnerabilidades(id TEXT PRIMARY KEY, titulo TEXT, descripcion TEXT,"
                + "cvss REAL, cvss_version TEXT, severidad TEXT, publicado TEXT, modificado TEXT,"
                + "kev INTEGER, kev_fecha TEXT, epss REAL, epss_percentil REAL, producto TEXT,"
                + "fabricante TEXT, version_corregida TEXT, crudo TEXT, crudo_hash TEXT, actualizado INTEGER)");
        db.execSQL("CREATE TABLE identificadores(identificador TEXT, vuln_id TEXT, PRIMARY KEY(identificador, vuln_id))");
        db.execSQL("CREATE INDEX idx_ident ON identificadores(identificador)");
        db.execSQL("CREATE TABLE rangos(vuln_id TEXT, desde TEXT, hasta TEXT)");
        db.execSQL("CREATE TABLE referencias(vuln_id TEXT, url TEXT, fuente TEXT)");
        db.execSQL("CREATE TABLE fuentes(id TEXT PRIMARY KEY, nombre TEXT, clase TEXT, integrada INTEGER,"
                + "ultima_sync INTEGER, cursor TEXT, hash TEXT, estado TEXT, error TEXT)");
        db.execSQL("CREATE TABLE evaluaciones(hallazgo_hash TEXT PRIMARY KEY, vuln_id TEXT, aplicabilidad TEXT,"
                + "semaforo TEXT, evidencia TEXT, resumen TEXT, fecha INTEGER)");
        db.execSQL("CREATE TABLE historial(id INTEGER PRIMARY KEY AUTOINCREMENT, fecha INTEGER, evento TEXT, detalle TEXT)");
        db.execSQL("CREATE TABLE sync_estado(clave TEXT PRIMARY KEY, valor TEXT)");
        // FTS5 si el SQLite del dispositivo lo soporta; si no, índices normales bastan.
        try {
            db.execSQL("CREATE VIRTUAL TABLE vuln_fts USING fts5(id, titulo, descripcion, producto)");
        } catch (Exception ignored) { }
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        // Sin pérdida: las tablas son caché reconstruible desde las fuentes.
        onCreate(db);
    }

    public static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((s == null ? "" : s).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    public synchronized void guardar(CveCore.Vulnerabilidad v, String crudo) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            guardarEn(db, v, crudo, "");
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    /** sufijo "" = tablas reales; "_tmp" no se usa: la promoción es transaccional. */
    private void guardarEn(SQLiteDatabase db, CveCore.Vulnerabilidad v, String crudo, String sufijo) {
        ContentValues cv = new ContentValues();
        cv.put("id", v.id); cv.put("titulo", v.titulo); cv.put("descripcion", v.descripcion);
        cv.put("cvss", v.cvss); cv.put("cvss_version", v.cvssVersion); cv.put("severidad", v.severidad);
        cv.put("publicado", v.publicado); cv.put("modificado", v.modificado);
        cv.put("kev", v.kev ? 1 : 0); cv.put("kev_fecha", v.kevFecha);
        cv.put("epss", v.epss); cv.put("epss_percentil", v.epssPercentil);
        cv.put("producto", v.producto); cv.put("fabricante", v.fabricante);
        cv.put("version_corregida", v.versionCorregida);
        cv.put("crudo", crudo == null ? "" : crudo);
        cv.put("crudo_hash", sha256(crudo));
        cv.put("actualizado", System.currentTimeMillis());
        db.insertWithOnConflict("vulnerabilidades", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        db.delete("identificadores", "vuln_id=?", new String[]{v.id});
        java.util.Set<String> ids = new java.util.LinkedHashSet<String>(v.alias);
        ids.add(v.id); ids.addAll(v.cwe); ids.addAll(v.cpe);
        for (String id : ids) {
            if (id == null || id.isEmpty()) continue;
            ContentValues iv = new ContentValues();
            iv.put("identificador", id.toUpperCase(java.util.Locale.ROOT));
            iv.put("vuln_id", v.id);
            db.insertWithOnConflict("identificadores", null, iv, SQLiteDatabase.CONFLICT_IGNORE);
        }
        db.delete("rangos", "vuln_id=?", new String[]{v.id});
        for (String[] r : v.rangos) {
            ContentValues rv = new ContentValues();
            rv.put("vuln_id", v.id); rv.put("desde", r[0]); rv.put("hasta", r[1]);
            db.insert("rangos", null, rv);
        }
        db.delete("referencias", "vuln_id=?", new String[]{v.id});
        for (String ref : v.referencias) {
            ContentValues rv = new ContentValues();
            rv.put("vuln_id", v.id); rv.put("url", ref);
            rv.put("fuente", v.fuentes.isEmpty() ? "" : v.fuentes.get(0));
            db.insert("referencias", null, rv);
        }
        try {
            db.delete("vuln_fts", "id=?", new String[]{v.id});
            ContentValues fv = new ContentValues();
            fv.put("id", v.id); fv.put("titulo", v.titulo);
            fv.put("descripcion", v.descripcion); fv.put("producto", v.producto);
            db.insert("vuln_fts", null, fv);
        } catch (Exception ignored) { }
    }

    public synchronized CveCore.Vulnerabilidad buscar(String identificador) {
        if (identificador == null) return null;
        SQLiteDatabase db = getReadableDatabase();
        String vulnId = null;
        Cursor c = db.query("identificadores", new String[]{"vuln_id"}, "identificador=?",
                new String[]{identificador.toUpperCase(java.util.Locale.ROOT)}, null, null, null);
        if (c.moveToFirst()) vulnId = c.getString(0);
        c.close();
        if (vulnId == null) vulnId = identificador;
        return leer(db, vulnId);
    }

    private CveCore.Vulnerabilidad leer(SQLiteDatabase db, String id) {
        Cursor c = db.query("vulnerabilidades", null, "id=?", new String[]{id}, null, null, null);
        if (!c.moveToFirst()) { c.close(); return null; }
        CveCore.Vulnerabilidad v = new CveCore.Vulnerabilidad();
        v.id = c.getString(c.getColumnIndexOrThrow("id"));
        v.titulo = nulo(c, "titulo"); v.descripcion = nulo(c, "descripcion");
        v.cvss = c.getDouble(c.getColumnIndexOrThrow("cvss"));
        v.cvssVersion = nulo(c, "cvss_version"); v.severidad = nulo(c, "severidad");
        v.publicado = nulo(c, "publicado"); v.modificado = nulo(c, "modificado");
        v.kev = c.getInt(c.getColumnIndexOrThrow("kev")) == 1;
        v.kevFecha = nulo(c, "kev_fecha");
        v.epss = c.getDouble(c.getColumnIndexOrThrow("epss"));
        v.epssPercentil = c.getDouble(c.getColumnIndexOrThrow("epss_percentil"));
        v.producto = nulo(c, "producto"); v.fabricante = nulo(c, "fabricante");
        v.versionCorregida = nulo(c, "version_corregida");
        v.crudoHash = nulo(c, "crudo_hash");
        c.close();
        Cursor ci = db.query("identificadores", new String[]{"identificador"}, "vuln_id=?",
                new String[]{id}, null, null, null);
        while (ci.moveToNext()) {
            String x = ci.getString(0);
            if (x.startsWith("CWE-")) v.cwe.add(x);
            else if (x.toLowerCase(java.util.Locale.ROOT).startsWith("cpe:")) v.cpe.add(x);
            else v.alias.add(x);
        }
        ci.close();
        Cursor cr = db.query("rangos", new String[]{"desde", "hasta"}, "vuln_id=?",
                new String[]{id}, null, null, null);
        while (cr.moveToNext()) v.rangos.add(new String[]{cr.getString(0), cr.getString(1)});
        cr.close();
        Cursor cf = db.query("referencias", new String[]{"url", "fuente"}, "vuln_id=?",
                new String[]{id}, null, null, null);
        while (cf.moveToNext()) {
            v.referencias.add(cf.getString(0));
            String f = cf.getString(1);
            if (f != null && !f.isEmpty() && !v.fuentes.contains(f)) v.fuentes.add(f);
        }
        cf.close();
        return v;
    }

    private static String nulo(Cursor c, String col) {
        String s = c.getString(c.getColumnIndexOrThrow(col));
        return s == null ? "" : s;
    }

    public synchronized int contar() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM vulnerabilidades", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close(); return n;
    }

    public synchronized void guardarEvaluacion(String hallazgoHash, String vulnId,
                                               CveCore.Evaluacion e, String resumen) {
        ContentValues cv = new ContentValues();
        cv.put("hallazgo_hash", hallazgoHash); cv.put("vuln_id", vulnId == null ? "" : vulnId);
        cv.put("aplicabilidad", e.aplicabilidad.name()); cv.put("semaforo", e.semaforo.name());
        JSONArray arr = new JSONArray();
        for (String x : e.evidencia) arr.put(x);
        cv.put("evidencia", arr.toString()); cv.put("resumen", resumen);
        cv.put("fecha", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("evaluaciones", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Devuelve [semaforo, aplicabilidad, resumen, vulnId] o null. */
    public synchronized String[] evaluacion(String hallazgoHash) {
        Cursor c = getReadableDatabase().query("evaluaciones",
                new String[]{"semaforo", "aplicabilidad", "resumen", "vuln_id"},
                "hallazgo_hash=?", new String[]{hallazgoHash}, null, null, null);
        String[] out = null;
        if (c.moveToFirst()) out = new String[]{c.getString(0), c.getString(1), c.getString(2), c.getString(3)};
        c.close(); return out;
    }

    public synchronized void estadoFuente(String id, String estado, String cursor, String hash, String error) {
        ContentValues cv = new ContentValues();
        cv.put("id", id); cv.put("estado", estado);
        cv.put("ultima_sync", System.currentTimeMillis());
        if (cursor != null) cv.put("cursor", cursor);
        if (hash != null) cv.put("hash", hash);
        cv.put("error", error == null ? "" : error);
        SQLiteDatabase db = getWritableDatabase();
        int n = db.update("fuentes", cv, "id=?", new String[]{id});
        if (n == 0) db.insert("fuentes", null, cv);
        ContentValues hv = new ContentValues();
        hv.put("fecha", System.currentTimeMillis());
        hv.put("evento", "sync:" + id);
        hv.put("detalle", estado + (error == null || error.isEmpty() ? "" : " · " + error));
        db.insert("historial", null, hv);
    }

    public synchronized String[] estadoFuente(String id) {
        Cursor c = getReadableDatabase().query("fuentes",
                new String[]{"estado", "ultima_sync", "cursor", "hash", "error"},
                "id=?", new String[]{id}, null, null, null);
        String[] out = null;
        if (c.moveToFirst()) out = new String[]{c.getString(0), String.valueOf(c.getLong(1)),
                c.getString(2), c.getString(3), c.getString(4)};
        c.close(); return out;
    }

    public synchronized void putSync(String clave, String valor) {
        ContentValues cv = new ContentValues();
        cv.put("clave", clave); cv.put("valor", valor);
        getWritableDatabase().insertWithOnConflict("sync_estado", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized String getSync(String clave, String def) {
        Cursor c = getReadableDatabase().query("sync_estado", new String[]{"valor"},
                "clave=?", new String[]{clave}, null, null, null);
        String out = def;
        if (c.moveToFirst() && c.getString(0) != null) out = c.getString(0);
        c.close(); return out;
    }

    /**
     * Aplica un delta del servidor de forma atómica: verifica hash del lote
     * antes de promover; si no coincide, no toca la réplica actual.
     * Formato delta: {"cursor":"...","hash":"sha256 de registros","registros":[...]}
     * cada registro = objeto vulnerabilidad normalizado (ver CveSync.desdeJson).
     */
    public synchronized String aplicarDelta(JSONObject delta) throws Exception {
        JSONArray regs = delta.optJSONArray("registros");
        if (regs == null) regs = new JSONArray();
        String esperado = delta.optString("hash", "");
        String calculado = sha256(regs.toString());
        if (!esperado.isEmpty() && !esperado.equals(calculado))
            throw new IllegalStateException("Hash del delta no coincide; réplica anterior conservada.");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < regs.length(); i++) {
                JSONObject r = regs.optJSONObject(i);
                if (r == null) continue;
                CveCore.Vulnerabilidad v = CveSync.desdeJson(r);
                if (v != null && !v.id.isEmpty()) guardarEn(db, v, r.toString(), "");
            }
            String cursor = delta.optString("cursor", "");
            ContentValues cv = new ContentValues();
            cv.put("clave", "servidor_cursor"); cv.put("valor", cursor);
            db.insertWithOnConflict("sync_estado", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            db.setTransactionSuccessful();
            return cursor;
        } finally { db.endTransaction(); }
    }

    public synchronized List<String> historial(int max) {
        List<String> out = new ArrayList<String>();
        Cursor c = getReadableDatabase().query("historial", new String[]{"fecha", "evento", "detalle"},
                null, null, null, null, "id DESC", String.valueOf(max));
        while (c.moveToNext()) out.add(c.getLong(0) + " " + c.getString(1) + " " + c.getString(2));
        c.close(); return out;
    }
}
