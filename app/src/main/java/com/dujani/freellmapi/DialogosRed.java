package com.dujani.freellmapi;

import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.ComponentInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.content.pm.Signature;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.RouteInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.net.ssl.HttpsURLConnection;

/** Diálogos de red de Auditoría: escaneo de puertos y vinculación ADB con código.
 *  Extraídos de Auditoria.java al organizar el código; mismo diseño cristal,
 *  mismos datos reales y mismas acciones, sin cambio visible. */
final class DialogosRed {
    private DialogosRed() {}

    static void dialogoEscanearPuertos(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        col.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
        final EditText host = Ui.input(c, "Host o IP autorizada", false);
        host.setText("127.0.0.1");
        host.setSingleLine(true);
        final EditText puertos = Ui.input(c, "Puertos separados por comas", false);
        puertos.setText("18080, 5555, 3001, 80, 443");
        puertos.setSingleLine(true);
        final CheckBox auth = Auditoria.checkAutorizacion(c,
                "Confirmo que el objetivo es mío o tengo autorización expresa para escanearlo.");
        final TextView salida = Auditoria.resultado(c, "Sin escaneo todavía.");
        col.addView(Ui.tv(c, "Host o IP autorizada", 12, Tema.tenue, true));
        col.addView(host);
        col.addView(Ui.tv(c, "Puertos TCP a comprobar", 12, Tema.tenue, true));
        col.addView(puertos);
        col.addView(auth);
        col.addView(Auditoria.boton(c, "▶ Escanear puertos", new View.OnClickListener() {
            public void onClick(View v) {
                if (!Auditoria.exigirAutorizacion(c, auth)) return;
                final String h = host.getText().toString().trim();
                final int[] lista = Auditoria.parsearPuertos(puertos.getText().toString());
                if (h.isEmpty() || lista.length == 0) {
                    salida.setText("Escribe host y puertos válidos (1-65535).");
                    return;
                }
                salida.setText("Escaneando " + h + "…");
                final StringBuilder sb = new StringBuilder();
                UsbRed.escanearPuertos(h, lista, new UsbRed.ScanCb() {
                    public void resultado(int puerto, boolean abierto,
                                          String servicio, String banner) {
                        sb.append(puerto).append("/tcp ")
                                .append(abierto ? "Abierto" : "Cerrado/filtrado")
                                .append(" · ").append(servicio);
                        if (banner != null && !banner.isEmpty())
                            sb.append(" · ").append(banner);
                        sb.append("\n");
                        salida.setText(sb.toString().trim());
                    }
                    public void fin() {
                        sb.append("Escaneo terminado: ").append(h);
                        salida.setText(sb.toString().trim());
                    }
                });
            }
        }));
        col.addView(salida);
        Ui.dialogo(c).setTitle("Escanear puertos").setView(col)
                .setNegativeButton("Cerrar", null).show();
    }

    static void dialogoVincularCodigo(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        col.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
        final EditText host = Ui.input(c, "IP del otro dispositivo", false);
        host.setSingleLine(true);
        final EditText puertoPair = Ui.input(c, "Puerto de emparejamiento", false);
        puertoPair.setSingleLine(true);
        puertoPair.setInputType(InputType.TYPE_CLASS_NUMBER);
        final EditText codigo = Ui.input(c, "Código de 6 dígitos", false);
        codigo.setSingleLine(true);
        codigo.setInputType(InputType.TYPE_CLASS_NUMBER);
        final EditText puertoConn = Ui.input(c, "Puerto de conexión", false);
        puertoConn.setSingleLine(true);
        puertoConn.setInputType(InputType.TYPE_CLASS_NUMBER);
        final TextView salida = Auditoria.resultado(c,
                "Escribe IP, puerto y código que muestra el otro dispositivo al vincular.");
        col.addView(Ui.tv(c, "IP del otro dispositivo", 12, Tema.tenue, true));
        col.addView(host);
        col.addView(Ui.tv(c, "Puerto de emparejamiento", 12, Tema.tenue, true));
        col.addView(puertoPair);
        col.addView(Ui.tv(c, "Código de 6 dígitos", 12, Tema.tenue, true));
        col.addView(codigo);
        col.addView(Ui.tv(c, "Puerto de conexión", 12, Tema.tenue, true));
        col.addView(puertoConn);
        col.addView(Auditoria.boton(c, "🔗 Emparejar con código", new View.OnClickListener() {
            public void onClick(View v) {
                final String h = host.getText().toString().trim();
                final String cod = codigo.getText().toString().trim();
                final int pp = Auditoria.entero(puertoPair.getText().toString());
                if (h.isEmpty() || pp <= 0 || cod.length() != 6) {
                    salida.setText("Falta IP, puerto de emparejamiento o código de 6 dígitos.");
                    return;
                }
                salida.setText("Emparejando con " + h + ":" + pp + "…");
                Auditoria.enHilo(new Runnable() {
                    public void run() {
                        try {
                            boolean ok = AdbCliente.get(c).emparejar(h, pp, cod);
                            Auditoria.ponerTexto(salida, ok
                                    ? "Emparejado con " + h + " · ahora pulsa Conectar"
                                    : "Emparejamiento rechazado por " + h
                                            + " (código o puerto no válidos)");
                        } catch (Exception e) {
                            Auditoria.ponerTexto(salida, "Emparejamiento falló: " + e.getMessage());
                        }
                    }
                });
            }
        }));
        col.addView(Auditoria.boton(c, "Conectar", new View.OnClickListener() {
            public void onClick(View v) {
                final String h = host.getText().toString().trim();
                final int pc = Auditoria.entero(puertoConn.getText().toString());
                if (h.isEmpty() || pc <= 0) {
                    salida.setText("Falta IP o puerto de conexión.");
                    return;
                }
                salida.setText("Conectando con " + h + ":" + pc + "…");
                Auditoria.enHilo(new Runnable() {
                    public void run() {
                        try {
                            boolean ok = AdbCliente.get(c).conectar(h, pc);
                            Auditoria.ponerTexto(salida, ok
                                    ? "Conectado a " + h + ":" + pc + " · pulsa Probar"
                                    : "Conexión rechazada por " + h + ":" + pc);
                        } catch (Exception e) {
                            Auditoria.ponerTexto(salida, "Conexión falló: " + e.getMessage());
                        }
                    }
                });
            }
        }));
        col.addView(Auditoria.boton(c, "Probar ida y vuelta", new View.OnClickListener() {
            public void onClick(View v) {
                salida.setText("Probando shell en el otro dispositivo…");
                Auditoria.enHilo(new Runnable() {
                    public void run() {
                        try {
                            AdbCliente adb = AdbCliente.get(c);
                            if (!adb.conectado()) {
                                Auditoria.ponerTexto(salida, "Sin conexión: empareja y conecta primero.");
                                return;
                            }
                            String modelo = adb.shell("getprop ro.product.model");
                            String eco = adb.shell("echo freellmapi-ida-vuelta");
                            Auditoria.ponerTexto(salida, "Ida y vuelta OK · modelo: " + modelo
                                    + " · eco: " + eco);
                        } catch (Exception e) {
                            Auditoria.ponerTexto(salida, "Prueba falló: " + e.getMessage());
                        }
                    }
                });
            }
        }));
        col.addView(Auditoria.boton(c, "Desconectar", new View.OnClickListener() {
            public void onClick(View v) {
                Auditoria.enHilo(new Runnable() {
                    public void run() {
                        try {
                            AdbCliente.get(c).desconectar();
                            Auditoria.ponerTexto(salida, "Desconectado. Puedes volver a Conectar.");
                        } catch (Exception e) {
                            Auditoria.ponerTexto(salida, "Desconectar falló: " + e.getMessage());
                        }
                    }
                });
            }
        }));
        col.addView(salida);
        Ui.dialogo(c).setTitle("Vincular con código").setView(col)
                .setNegativeButton("Cerrar", null).show();
    }

    /** Buscar dispositivos de depuración inalámbrica por mDNS (diálogo
     *  cristal; sustituye la vista vieja debajo del diseño 036). */
    static void dialogoBuscarMdns(final MainActivity a) {
        final Context c = a.ctx();
        LinearLayout col = Ui.col(c);
        col.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
        final TextView salida = Auditoria.resultado(c,
                "Pulsa Buscar: escucha anuncios _adb-tls-connect y _adb-tls-pairing en esta red. Solo descubre; vincular exige el código del otro aparato.");
        final NsdManager nsd = (NsdManager) c.getSystemService(Context.NSD_SERVICE);
        final List<NsdManager.DiscoveryListener> listeners = new ArrayList<>();
        final StringBuilder sb = new StringBuilder();
        col.addView(Auditoria.boton(c, "Buscar dispositivos", new View.OnClickListener() {
            public void onClick(View v) {
                if (nsd == null) { salida.setText("mDNS no disponible en este dispositivo."); return; }
                sb.setLength(0);
                salida.setText("Buscando dispositivos en esta red…");
                for (final String tipo : new String[]{"_adb-tls-connect._tcp", "_adb-tls-pairing._tcp"}) {
                    NsdManager.DiscoveryListener l = new NsdManager.DiscoveryListener() {
                        public void onDiscoveryStarted(String t) {}
                        public void onDiscoveryStopped(String t) {}
                        public void onStartDiscoveryFailed(String t, int e) {
                            Auditoria.ponerTexto(salida, "No se pudo buscar (" + t + "): error " + e);
                        }
                        public void onStopDiscoveryFailed(String t, int e) {}
                        public void onServiceLost(NsdServiceInfo i) {}
                        public void onServiceFound(final NsdServiceInfo i) {
                            nsd.resolveService(i, new NsdManager.ResolveListener() {
                                public void onResolveFailed(NsdServiceInfo x, int e) {}
                                public void onServiceResolved(NsdServiceInfo x) {
                                    sb.append(x.getServiceName()).append(" · ")
                                      .append(x.getHost() == null ? "?" : x.getHost().getHostAddress())
                                      .append(":").append(x.getPort())
                                      .append(" · ").append(tipo).append("\n");
                                    Auditoria.ponerTexto(salida, sb.toString().trim());
                                }
                            });
                        }
                    };
                    listeners.add(l);
                    try { nsd.discoverServices(tipo, NsdManager.PROTOCOL_DNS_SD, l); }
                    catch (Exception e) { salida.setText("No se pudo buscar: " + e.getMessage()); }
                }
            }
        }));
        col.addView(Auditoria.boton(c, "Detener búsqueda", new View.OnClickListener() {
            public void onClick(View v) {
                if (nsd != null) for (NsdManager.DiscoveryListener l : listeners)
                    try { nsd.stopServiceDiscovery(l); } catch (Exception ignored) {}
                listeners.clear();
                if (sb.length() == 0) salida.setText("Búsqueda detenida: ningún dispositivo encontrado en esta red.");
            }
        }));
        col.addView(salida);
        Ui.dialogo(c).setTitle("Buscar dispositivos").setView(col)
                .setNegativeButton("Cerrar", null).show();
    }

    /** Descriptores USB reales en diálogo cristal (sustituye la vista
     *  vieja debajo de los diseños 035/037). */
    static void dialogoUsb(final MainActivity a) {
        final Context c = a.ctx();
        StringBuilder sb = new StringBuilder();
        try {
            UsbManager um = (UsbManager) c.getSystemService(Context.USB_SERVICE);
            if (um == null || um.getDeviceList().isEmpty()) {
                sb.append("Sin dispositivo OTG visible por UsbManager ahora.\n")
                  .append("Conecta un aparato por cable OTG y vuelve a Detectar.");
            } else {
                for (UsbDevice d : um.getDeviceList().values()) {
                    sb.append(d.getDeviceName())
                      .append(" · VID ").append(String.format(Locale.US, "%04x", d.getVendorId()))
                      .append(" PID ").append(String.format(Locale.US, "%04x", d.getProductId()));
                    if (Build.VERSION.SDK_INT >= 21) {
                        if (d.getManufacturerName() != null) sb.append(" · ").append(d.getManufacturerName());
                        if (d.getProductName() != null) sb.append(" ").append(d.getProductName());
                    }
                    sb.append(" · interfaces ").append(d.getInterfaceCount()).append("\n");
                }
            }
        } catch (Exception e) {
            sb.append("No se pudo leer USB: ").append(e.getMessage());
        }
        LinearLayout col = Ui.col(c);
        col.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
        col.addView(Auditoria.resultado(c, sb.toString().trim()));
        Ui.dialogo(c).setTitle("Dispositivos USB").setView(col)
                .setNegativeButton("Cerrar", null).show();
    }
}
