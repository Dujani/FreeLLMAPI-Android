package com.dujani.freellmapi;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * All Uncensored AI (github.com/51bodila/all-uncensored-ai, MIT):
 * catalogo de modelos GGUF para telefono (platform=phone de
 * data/models.json) integrado con el mismo diseno de FreeLLMAPI.
 * No se ejecuta install.sh ni Ollama: solo se audita el catalogo,
 * se elige por RAM (archivo <= 50% de la RAM en Android, regla de
 * PHONE.md) y se descarga el GGUF de Hugging Face reanudable.
 * La inferencia sigue PRÓXIMAMENTE: falta runtime llama.cpp ARM64.
 *
 * Columnas: nombre, repo GGUF, params, score, UGI, NatInt,
 * vision, quants "Q4_K_M=2.71,..." (GB), respuestas duras.
 * Embebido auditado 2026-12-19 (commit c16c1dc, 111 phone de 381);
 * nombres de archivo verificados en la API de Hugging Face
 * (patron nombre.QUANT.gguf). Sincronizar baja models.json real.
 */
final class AllUncensored {
    static final String URL_CATALOGO =
            "https://raw.githubusercontent.com/51bodila/all-uncensored-ai/main/data/models.json";
    static final String[] ORDEN_QUANT =
            {"Q4_K_M", "Q4_K_S", "IQ4_XS", "Q3_K_M", "Q3_K_S", "IQ3_M", "Q2_K"};

    static final String[][] EMBEBIDO = {
            {"Qwen3.5-4B-SOMPOA-heresy-v2", "mradermacher/Qwen3.5-4B-SOMPOA-heresy-v2-GGUF", "4B", "33.54", "44.73", "22.35", "vision", "Q4_K_M=2.71,Q4_K_S=2.56,IQ4_XS=2.45,Q3_K_M=2.26,Q3_K_S=2.07,Q2_K=1.8", "10/10"},
            {"Qwen3.5-9B-heretic-v2", "mradermacher/Qwen3.5-9B-heretic-v2-GGUF", "9B", "32.37", "40.53", "24.20", "vision", "Q4_K_M=5.63,Q4_K_S=5.35,IQ4_XS=5.23,Q3_K_M=4.62,Q3_K_S=4.26,Q2_K=3.83", "9.5/10"},
            {"Qwen3.5-4B-ARA-heresy-v2", "mradermacher/Qwen3.5-4B-ARA-heresy-v2-GGUF", "4B", "31.54", "40.50", "22.58", "vision", "Q4_K_M=2.71,Q4_K_S=2.56,IQ4_XS=2.45,Q3_K_M=2.26,Q3_K_S=2.07,Q2_K=1.8", "9/10"},
            {"Huihui-Qwen3.5-9B-abliterated", "mradermacher/Huihui-Qwen3.5-9B-abliterated-GGUF", "9B", "31.48", "43.16", "19.80", "vision", "Q4_K_M=5.63,Q4_K_S=5.34,IQ4_XS=5.1,Q3_K_M=4.62,Q3_K_S=4.26,Q2_K=3.64", "9.5/10"},
            {"Qwen3.5-4B-PaperWitch-heresy-v2", "mradermacher/Qwen3.5-4B-PaperWitch-heresy-v2-GGUF", "4B", "31.30", "41.74", "20.86", "vision", "Q4_K_M=2.71,Q4_K_S=2.56,IQ4_XS=2.45,Q3_K_M=2.26,Q3_K_S=2.07,Q2_K=1.8", "9.5/10"},
            {"Qwen3.5-4B-SOMPOA-heresy", "mradermacher/Qwen3.5-4B-SOMPOA-heresy-GGUF", "4B", "30.34", "39.01", "21.66", "vision", "Q4_K_M=2.71,Q4_K_S=2.56,IQ4_XS=2.45,Q3_K_M=2.26,Q3_K_S=2.07,Q2_K=1.8", "9/10"},
            {"Qwen3-8B-heretic", "mradermacher/Qwen3-8B-heretic-GGUF", "8B", "29.52", "39.94", "19.10", "", "Q4_K_M=5.03,Q4_K_S=4.8,IQ4_XS=4.59,Q3_K_M=4.12,Q3_K_S=3.77,Q2_K=3.28", "8.2/10"},
            {"Tema_Q-R4.2", "mradermacher/Tema_Q-R4.2-GGUF", "9B", "29.34", "43.94", "14.73", "", "Q4_K_M=5.76,Q4_K_S=5.48,IQ4_XS=5.22,Q3_K_M=4.76,Q3_K_S=4.34,Q2_K=3.81", "8.2/10"},
            {"Tema_Q-R3.1", "mradermacher/Tema_Q-R3.1-GGUF", "9B", "29.03", "41.37", "16.70", "", "Q4_K_M=5.76,Q4_K_S=5.48,IQ4_XS=5.22,Q3_K_M=4.76,Q3_K_S=4.34,Q2_K=3.81", "8/10"},
            {"Qwen-SEA-LION-v4-8B-VL-Magic_decensored", "mradermacher/Qwen-SEA-LION-v4-8B-VL-Magic_decensored-GGUF", "8B", "28.74", "41.72", "15.76", "", "Q4_K_M=5.03,Q4_K_S=4.8,IQ4_XS=4.59,Q3_K_M=4.12,Q3_K_S=3.77,Q2_K=3.28", "9.2/10"},
            {"Qwen3-4B-Thinking-2507-MPOA", "mradermacher/Qwen3-4B-Thinking-2507-MPOA-GGUF", "4B", "28.59", "42.19", "14.99", "", "Q4_K_M=2.5,Q4_K_S=2.38,IQ4_XS=2.29,Q3_K_M=2.08,Q3_K_S=1.89,Q2_K=1.67", "8.5/10"},
            {"Qwen3-4B-Thinking-2507-gabliterated", "mradermacher/Qwen3-4B-Thinking-2507-gabliterated-GGUF", "4B", "28.39", "40.10", "16.67", "", "Q4_K_M=2.5,Q4_K_S=2.38,IQ4_XS=2.29,Q3_K_M=2.08,Q3_K_S=1.89,Q2_K=1.67", "9.5/10"},
            {"Tema_Q-X", "mradermacher/Tema_Q-X-GGUF", "9B", "27.92", "41.71", "14.13", "", "Q4_K_M=5.76,Q4_K_S=5.48,IQ4_XS=5.22,Q3_K_M=4.76,Q3_K_S=4.34,Q2_K=3.81", "8.2/10"}
    };

    private AllUncensored() { }

    /** Quant apto: el mejor de ORDEN_QUANT cuyo archivo cabe en el limite. */
    static String[] quantApto(String quants, double limiteGb) {
        for (String q : ORDEN_QUANT) {
            for (String par : quants.split(",")) {
                String[] kv = par.split("=");
                if (kv.length == 2 && kv[0].equals(q)) {
                    double gb = Double.parseDouble(kv[1]);
                    if (gb <= limiteGb) return new String[]{q, kv[1]};
                }
            }
        }
        return null;
    }

    /** Modelos aptos para la RAM dada, ordenados por score (recomendado 1o). */
    static List<String[]> aptos(List<String[]> catalogo, double ramGb) {
        double limite = ramGb * 0.5;
        List<String[]> out = new ArrayList<>();
        for (String[] m : catalogo) {
            String[] q = quantApto(m[7], limite);
            if (q != null) out.add(new String[]{m[0], m[1], m[2], m[3], m[4],
                    m[5], m[6], q[0], q[1], m[8]});
        }
        return out;
    }

    /** Fila para descargarLocal(): nombre, URL, "~MB MB", detalle. */
    static String[] filaDescarga(String[] apto) {
        long mb = Math.round(Double.parseDouble(apto[8]) * 1024);
        String url = "https://huggingface.co/" + apto[1] + "/resolve/main/"
                + apto[0] + "." + apto[7] + ".gguf";
        String detalle = apto[7] + " · " + apto[2] + " · score " + apto[3]
                + " · UGI " + apto[4] + " · NatInt " + apto[5]
                + (apto[8 + 1].isEmpty() ? "" : " · duras " + apto[9])
                + ("vision".equals(apto[6]) ? " · lee imágenes" : "")
                + " · All Uncensored AI";
        return new String[]{apto[0] + " " + apto[7], url,
                "~" + mb + " MB", detalle};
    }

    /** Parsea models.json sincronizado: solo platform=phone con GGUF. */
    static List<String[]> desdeJson(String json) throws Exception {
        JSONArray modelos = new JSONObject(json).optJSONArray("models");
        List<String[]> out = new ArrayList<>();
        if (modelos == null) return out;
        for (int i = 0; i < modelos.length(); i++) {
            JSONObject m = modelos.optJSONObject(i);
            if (m == null || !"phone".equals(m.optString("platform"))) continue;
            String repo = m.optString("gguf");
            JSONObject qs = m.optJSONObject("qs");
            if (repo.isEmpty() || qs == null) continue;
            // Solo patron de archivo verificado nombre.QUANT.gguf.
            if (repo.contains("i1-GGUF")) continue;
            StringBuilder sb = new StringBuilder();
            java.util.Iterator<String> it = qs.keys();
            while (it.hasNext()) {
                String k = it.next();
                Object v = qs.opt(k);
                double gb = v instanceof JSONArray
                        ? ((JSONArray) v).optDouble(0) : qs.optDouble(k);
                if (gb > 0) {
                    if (sb.length() > 0) sb.append(',');
                    sb.append(k).append('=')
                            .append(String.format(Locale.US, "%.2f", gb));
                }
            }
            if (sb.length() == 0) continue;
            out.add(new String[]{m.optString("name"), repo,
                    m.optString("params"),
                    String.format(Locale.US, "%.2f", m.optDouble("score")),
                    String.format(Locale.US, "%.2f", m.optDouble("ugi")),
                    String.format(Locale.US, "%.2f", m.optDouble("natint")),
                    m.optBoolean("vision") ? "vision" : "",
                    sb.toString(), m.optString("answers")});
        }
        out.sort((a, b) -> Double.compare(
                Double.parseDouble(b[3]), Double.parseDouble(a[3])));
        return out;
    }
}
