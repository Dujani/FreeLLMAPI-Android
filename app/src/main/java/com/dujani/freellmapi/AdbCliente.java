package com.dujani.freellmapi;

import android.content.Context;
import android.os.Build;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Date;

import io.github.muntashirakon.adb.AbsAdbConnectionManager;
import io.github.muntashirakon.adb.AdbStream;

/**
 * Cliente ADB real dentro de la app (LibADB, Apache-2.0): emparejamiento
 * inalámbrico con código (SPAKE2/TLS) y conexión ADB (TLS o TCP) con
 * shell ida/vuelta. La identidad RSA-2048 + certificado autofirmado se
 * genera una vez y vive solo en el almacenamiento privado de la app.
 */
public final class AdbCliente extends AbsAdbConnectionManager {
    private final PrivateKey clave;
    private final Certificate certificado;

    static {
        try {
            java.security.Security.insertProviderAt(
                    org.conscrypt.Conscrypt.newProvider(), 1);
        } catch (Throwable ignored) { }
    }

    private AdbCliente(Context ctx) throws Exception {
        File dir = new File(ctx.getFilesDir(), "adb");
        if (!dir.exists()) dir.mkdirs();
        File fClave = new File(dir, "clave.pkcs8");
        File fCert = new File(dir, "cert.der");
        if (fClave.exists() && fCert.exists()) {
            byte[] kb = leer(fClave);
            clave = KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(kb));
            try (InputStream in = new FileInputStream(fCert)) {
                certificado = CertificateFactory.getInstance("X.509")
                        .generateCertificate(in);
            }
        } else {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            KeyPair par = gen.generateKeyPair();
            clave = par.getPrivate();
            X500Name nombre = new X500Name("CN=FreeLLMAPI");
            long ahora = System.currentTimeMillis();
            JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                    nombre, BigInteger.valueOf(ahora),
                    new Date(ahora - 86400000L),
                    new Date(ahora + 10L * 365 * 86400000L),
                    nombre, par.getPublic());
            ContentSigner firmante = new JcaContentSignerBuilder("SHA256withRSA")
                    .build(clave);
            X509CertificateHolder holder = builder.build(firmante);
            certificado = new JcaX509CertificateConverter()
                    .getCertificate(holder);
            escribir(fClave, clave.getEncoded());
            escribir(fCert, certificado.getEncoded());
        }
        setApi(Build.VERSION.SDK_INT);
        setThrowOnUnauthorised(true);
        setTimeout(20, java.util.concurrent.TimeUnit.SECONDS);
    }

    private static byte[] leer(File f) throws Exception {
        try (InputStream in = new FileInputStream(f)) {
            byte[] datos = new byte[(int) f.length()];
            int leidos = 0;
            while (leidos < datos.length) {
                int n = in.read(datos, leidos, datos.length - leidos);
                if (n < 0) break;
                leidos += n;
            }
            return datos;
        }
    }

    private static void escribir(File f, byte[] datos) throws Exception {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(datos);
        }
    }

    @Override
    protected PrivateKey getPrivateKey() { return clave; }

    @Override
    protected Certificate getCertificate() { return certificado; }

    @Override
    protected String getDeviceName() { return "FreeLLMAPI"; }

    private static AdbCliente instancia;

    public static synchronized AdbCliente get(Context ctx) throws Exception {
        if (instancia == null) instancia = new AdbCliente(ctx.getApplicationContext());
        return instancia;
    }

    /** Empareja con código de 6 dígitos (SPAKE2/TLS real). Hilo de fondo. */
    public boolean emparejar(String host, int puerto, String codigo) throws Exception {
        setHostAddress(host);
        return pair(host, puerto, codigo);
    }

    /** Conecta (TLS si el puerto es de depuración inalámbrica, TCP si no). */
    public boolean conectar(String host, int puerto) throws Exception {
        setHostAddress(host);
        return connect(host, puerto);
    }

    public boolean conectado() {
        try { return isConnected(); } catch (Exception e) { return false; }
    }

    public void desconectar() {
        try { disconnect(); } catch (Exception ignored) { }
    }

    /** Ejecuta shell en el otro dispositivo y devuelve su salida real. */
    public String shell(String comando) throws Exception {
        AdbStream stream = openStream("shell:" + comando);
        try {
            final StringBuilder sb = new StringBuilder();
            final Exception[] error = new Exception[1];
            Thread lector = new Thread(new Runnable() {
                public void run() {
                    try {
                        InputStream in = stream.openInputStream();
                        byte[] buf = new byte[4096];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                            if (sb.length() > 20000) break;
                        }
                    } catch (Exception e) { error[0] = e; }
                }
            });
            lector.start();
            long fin = System.currentTimeMillis() + 15000;
            int ultimo = 0; long desde = System.currentTimeMillis();
            while (lector.isAlive() && System.currentTimeMillis() < fin) {
                Thread.sleep(250);
                if (sb.length() != ultimo) { ultimo = sb.length(); desde = System.currentTimeMillis(); }
                else if (ultimo > 0 && System.currentTimeMillis() - desde > 2000) break;
            }
            if (lector.isAlive() && sb.length() == 0) {
                throw new Exception("shell sin respuesta en 15 s"
                        + (sb.length() > 0 ? ": " + sb : ""));
            }
            if (error[0] != null && sb.length() == 0) throw error[0];
            return sb.toString().trim();
        } finally {
            try { stream.close(); } catch (Exception ignored) { }
        }
    }
}
