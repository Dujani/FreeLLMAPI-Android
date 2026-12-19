/*
 * FreeLLMAPI Android — GLOBAL CVE: sincronización periódica en segundo plano.
 * Equivalente WorkManager sin AndroidX: JobScheduler con red requerida.
 * No bloquea la UI; si falla, la caché offline sigue disponible.
 */
package com.dujani.freellmapi;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.LinkedHashSet;
import java.util.Set;

public class CveSyncService extends JobService {
    private static final int JOB_ID = 73137;
    private volatile boolean cancelado = false;

    public static void programar(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            JobInfo job = new JobInfo.Builder(JOB_ID,
                    new ComponentName(c, CveSyncService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(12L * 60L * 60L * 1000L)
                    .setPersisted(true)
                    .build();
            js.schedule(job);
        } catch (Exception ignored) { }
    }

    @Override public boolean onStartJob(final JobParameters params) {
        cancelado = false;
        new Thread(new Runnable() {
            public void run() {
                boolean reintentar = false;
                try {
                    Prefs.init(getApplicationContext());
                    Set<String> cves = new LinkedHashSet<String>();
                    JSONArray arr = Prefs.getArr(Prefs.K_HALLAZGOS);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        for (String id : CveCore.extraerIdentificadores(
                                o.optString("titulo") + " " + o.optString("evidencia")))
                            if (id.startsWith("CVE-")) cves.add(id);
                    }
                    CveSync.Resultado r = CveSync.sincronizar(getApplicationContext(), cves);
                    reintentar = r.errores > 0 && r.actualizadas == 0;
                } catch (Exception e) {
                    reintentar = true;
                }
                if (!cancelado) jobFinished(params, reintentar);
            }
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        cancelado = true;
        return true;
    }
}
