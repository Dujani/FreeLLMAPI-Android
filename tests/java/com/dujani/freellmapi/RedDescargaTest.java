package com.dujani.freellmapi;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;
/** Descarga real 0-100: cancelar (pausa) conserva parcial, reanudar con
 *  Range 206 completa, progreso monótono y 416 aceptado. Servidor local. */
public final class RedDescargaTest {
    public static void main(String[] a) throws Exception {
        byte[] datos = new byte[300_000];
        new Random(42).nextBytes(datos);
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.createContext("/f.bin", ex -> {
            String range = ex.getRequestHeaders().getFirst("Range");
            int desde = 0;
            if (range != null && range.startsWith("bytes="))
                desde = Integer.parseInt(range.substring(6).split("-")[0]);
            if (desde >= datos.length) {
                ex.getResponseHeaders().set("Content-Range", "bytes */" + datos.length);
                ex.sendResponseHeaders(416, -1); ex.close(); return;
            }
            if (desde > 0) {
                ex.getResponseHeaders().set("Content-Range",
                    "bytes " + desde + "-" + (datos.length - 1) + "/" + datos.length);
                ex.sendResponseHeaders(206, datos.length - desde);
            } else ex.sendResponseHeaders(200, datos.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(datos, desde, datos.length - desde);
            }
        });
        srv.start();
        String url = "http://127.0.0.1:" + srv.getAddress().getPort() + "/f.bin";
        File parcial = Files.createTempFile("descarga", ".part").toFile();
        parcial.delete();
        // 1) Pausar/cancelar a mitad: parcial conservado, progreso <100
        AtomicBoolean cancelar = new AtomicBoolean(false);
        List<Long> prog = Collections.synchronizedList(new ArrayList<>());
        Red.Opciones op = new Red.Opciones();
        op.cancelacion = cancelar::get;
        op.mensajeCancelacion = "pausada";
        op.progreso = (h, t) -> { prog.add(h); if (h > 50_000) cancelar.set(true); };
        boolean pausada = false;
        try { Red.descargarReanudable(url, parcial, op); }
        catch (Exception e) { pausada = "pausada".equals(e.getMessage()); }
        assertTrue(pausada, "cancelar/pausar");
        long guardado = parcial.length();
        assertTrue(guardado > 0 && guardado < datos.length, "parcial conservado " + guardado);
        // 2) Reanudar: Range 206, completa, progreso monótono hasta total
        prog.clear();
        Red.Opciones op2 = new Red.Opciones();
        op2.progreso = (h, t) -> prog.add(h);
        Red.Resultado r = Red.descargarReanudable(url, parcial, op2);
        assertTrue(r.hechos == datos.length && r.total == datos.length, "reanudada completa");
        assertTrue(Arrays.equals(Files.readAllBytes(parcial.toPath()), datos), "bytes íntegros");
        for (int i = 1; i < prog.size(); i++)
            assertTrue(prog.get(i) >= prog.get(i - 1), "progreso monótono 0-100");
        assertTrue(prog.get(prog.size() - 1) == datos.length, "100 solo al completar");
        // 3) Ya completo: 416 aceptado sin redescargar
        Red.Resultado r3 = Red.descargarReanudable(url, parcial, new Red.Opciones());
        assertTrue(r3.hechos == datos.length, "416 completo aceptado");
        srv.stop(0); parcial.delete();
        System.out.println("RedDescargaTest OK pausar/reanudar/416 progreso 0-100");
    }
    static void assertTrue(boolean c, String m) {
        if (!c) throw new AssertionError("FALLO " + m);
        System.out.println("OK " + m);
    }
}
