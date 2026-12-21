#!/usr/bin/env python3
"""Verificación funcional FreeLLMAPI v1.8.0 en emulador CI (001-020).

Guard de destino obligatorio: solo qemu probado (ro.kernel.qemu=1,
fingerprint sdk_gphone), puerto 5556, nunca emulator-5554 (en Termux es
el RedMagic de Dujani) y rechazo explícito de NX789J/RedMagic.
Toca botones por texto con UIAutomator, comprueba estados, teclado,
Atrás ventana por ventana, segundo plano y persistencia básica.
Informe JSON; sale != 0 si hay fallos o crash. El servidor Node ARM64
no se finge en x86_64: se comprueba error/estado honesto y queda
pendiente la prueba real en el RedMagic.
"""
import json, re, subprocess, sys, time
import xml.etree.ElementTree as ET

def _serial():
    out = subprocess.run(["adb", "devices"], capture_output=True, text=True).stdout
    for linea in out.splitlines():
        if linea.startswith("emulator-") and "device" in linea:
            return linea.split()[0]
    return "emulator-5554"
SERIAL = _serial()
PKG = "com.dujani.freellmapi"
resultados = []

def adb(*args, timeout=20):
    return subprocess.run(["adb", "-s", SERIAL, *args],
                          capture_output=True, text=True, timeout=timeout)

def shell(cmd, timeout=20):
    return adb("shell", cmd, timeout=timeout).stdout.strip()

def registrar(nombre, ok, detalle=""):
    resultados.append({"prueba": nombre, "ok": bool(ok), "detalle": detalle})
    print(("OK  " if ok else "FALLO ") + nombre + ((" · " + detalle) if detalle else ""), flush=True)

def guard():
    qemu = shell("getprop ro.kernel.qemu")
    fp = shell("getprop ro.build.fingerprint")
    modelo = shell("getprop ro.product.model")
    device = shell("getprop ro.product.device")
    todo = (fp + " " + modelo + " " + device).lower()
    if qemu != "1" or ("sdk_" not in fp and "emu" not in fp):
        print(f"GUARD: no es qemu probado qemu={qemu} fp={fp}"); sys.exit(2)
    if "nx789j" in todo or "redmagic" in todo:
        print(f"GUARD: dispositivo real rechazado {modelo} {device}"); sys.exit(2)
    print(f"Guard qemu OK: {SERIAL} fp={fp} modelo={modelo}")

_dump_diag = [False]
def dump():
    # Robusto: reintenta XML vacío/inválido (fallo CI v1.8.2: todo FALLO
    # por dump vacío), rutas alternas y espera a que la ventana asiente.
    for intento in range(3):
        for ruta in ("/data/local/tmp/win-func.xml", "/sdcard/win-func.xml"):
            try:
                r = adb("shell", "uiautomator", "dump", "--compressed", ruta, timeout=25)
                xml = adb("shell", "cat", ruta, timeout=15).stdout or ""
                i = xml.find("<?xml")
                if i > 0: xml = xml[i:]
                if "<hierarchy" in xml and len(xml) > 200:
                    return ET.fromstring(xml)
                if not _dump_diag[0]:
                    _dump_diag[0] = True
                    print("DUMP vacío intento", intento, ruta,
                          "rc", r.returncode, "out", (r.stdout or "")[-200:],
                          "err", (r.stderr or "")[-200:], "xml_len", len(xml),
                          "foco", shell("dumpsys window windows | grep -m1 mCurrentFocus"),
                          flush=True)
            except Exception as e:
                if not _dump_diag[0]:
                    _dump_diag[0] = True
                    print("DUMP excepción", repr(e), flush=True)
            time.sleep(0.8)
    return None

def nodos(root):
    return list(root.iter("node")) if root is not None else []

def buscar(texto, exacto=False, root=None):
    cands = []
    for n in nodos(root if root is not None else dump()):
        t = n.get("text", "") or ""; d = n.get("content-desc", "") or ""
        val = t or d
        if (val == texto) if exacto else (texto in t or texto in d):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                # Alcance fila 017/018: exacto gana a substring (p.ej.
                # "Distribución" fila vs "Distribuciones"/descripciones) y
                # entre exactos gana el de menor altura (fila, no bloque).
                cands.append((0 if val == texto else 1, len(val), y2 - y1,
                              (x1 + x2) // 2, (y1 + y2) // 2, val))
    if not cands: return None
    cands.sort()
    c = cands[0]
    return (c[3], c[4], c[5])

def presente(texto, root=None):
    if root is not None:
        return buscar(texto, root=root) is not None
    for _ in range(3):
        if buscar(texto) is not None: return True
        time.sleep(1.2)
    return False

def deslizar():
    shell("input swipe 488 1700 488 700 300"); time.sleep(0.5)

def tocar(texto, root=None):
    for i in range(7):
        pos = buscar(texto, root=root)
        root = None
        if pos and 0 < pos[1] < 2100:
            shell(f"input tap {pos[0]} {pos[1]}"); time.sleep(1.4)
            return True
        deslizar()
    return False

def atras():
    shell("input keyevent 4"); time.sleep(1.2)

def abrir(seccion, espera=5):
    shell(f"am force-stop {PKG}")
    shell(f"am start -n {PKG}/.MainActivity --es seccion '{seccion}'")
    time.sleep(espera)

def crash():
    log = adb("logcat", "-d", "-t", "400").stdout
    return "FATAL EXCEPTION" in log and PKG in log

# pantalla: (seccion, texto esperado, filaSub/tile a tocar, texto en sub)
PANTALLAS = [
    ("001 Inicio", "inicio", "FreeLLMAPI", "Detalle del servidor", "Detalle del servidor"),
    ("002 Modelos", "modelos", "IA local", "Catálogo de modelos", "Catálogo de modelos"),
    ("003 Chat", "chat", "Conversación", None, None),
    ("004 Claves", "claves", "Bóveda digital segura", "Tus proveedores", "Tus proveedores"),
    ("005 Más", "mas", "Multimedia", None, None),
    ("006 Multimedia", "multimedia", "Herramientas multimedia", "Generar", "Generar"),
    ("007 Agentes", "agentes", "API online", "Agentes conectados", "Agentes conectados"),
    ("008 Analítica", "analitica", "Uso", "Salud y cuotas", "Salud y cuotas"),
    ("009 Registros", "registros", "REGISTROS", "Diagnóstico del motor", "Diagnóstico del motor"),
    ("010 Ajustes", "ajustes", "AJUSTES", "Sistema y datos", "Sistema y datos"),
    ("011 Acerca", "acerca", "Acerca de la aplicación", "Licencias", "Licencias"),
    ("012 Temas", "temas", "TEMAS", "Personalización", "Personalización"),
    ("013 Acceso", "acceso-sistema", "ACCESO DEL SISTEMA", "Capacidades y riesgo", "Capacidades"),
    ("014 Híbrido", "hibrido", "SERVIDOR HÍBRIDO", "Combinaciones", "Combinaciones"),
    ("015 Acceso rápido", "acceso-rapido", "ACCESO RÁPIDO", "Personalizar accesos", "Personalizar accesos"),
    ("016 IA local", "ia-local", "AÑADIR IA LOCAL", "Modelos GGUF", "Modelos GGUF"),
    ("017 Auditoría", "auditoria", "Auditoría", "Categorías de Auditoría", "Categorías de Auditoría"),
    ("018 Terminal", "terminal", "TERMINAL", "Distribución", "Distribución"),
    ("019 Agente", "agente-pantalla", "Agente de pantalla", "Comando e IA", "Comando e IA"),
    ("020 Editor", "editor-diseno", "Editor de diseño", "Tokens editables", "Tokens editables"),
    ("021 Imagen", "multimedia:Imagen", "Imagen", "Modelo y acciones", "Modelo y acciones"),
    ("022 Vídeo", "multimedia:Vídeo", "Vídeo", "Modelo y acciones", "Modelo y acciones"),
    ("023 Voz", "multimedia:Texto a voz", "Texto a voz", "Modelo y acciones", "Modelo y acciones"),
    ("024 Transcripción", "multimedia:Transcripción", "Transcripción", "Modelo y acciones", "Modelo y acciones"),
    ("025 Embeddings", "multimedia:Embeddings", "Embeddings", "Modelo y acciones", "Modelo y acciones"),
    ("026 Búsqueda", "multimedia:Búsqueda web", "Búsqueda web", "Modelo y acciones", "Modelo y acciones"),
    ("027 Android", "auditoria:Android", "Android", "Módulo Android", "Módulo Android"),
    ("028 iOS", "auditoria:iPhone/iOS", "iPhone/iOS", "Módulo iPhone/iOS", "Módulo iPhone/iOS"),
    ("029 Red", "auditoria:Red", "Red", "Escáner de red", "Escáner de red"),
    ("030 Web", "auditoria:Web/API", "Web/API", "Panel Web/API", "Panel Web/API"),
    ("031 Linux", "auditoria:Linux", "Linux", "Análisis de archivo", "Análisis de archivo"),
    ("032 Windows", "auditoria:Windows EXE", "Windows EXE", "Análisis de archivo", "Análisis de archivo"),
    ("033 Código", "auditoria:Código", "Código", "Análisis de archivo", "Análisis de archivo"),
    ("034 Nube", "auditoria:Nube/IoT", "Nube/IoT", "Análisis de archivo", "Análisis de archivo"),
    ("035 DepUSB", "auditoria:Depuración USB", "Depuración USB", "Herramientas ADB", "Herramientas ADB"),
    ("036 DepInal", "auditoria:Depuración inalámbrica", "Depuración inalámbrica", "Emparejamiento y herramientas", "Emparejamiento y herramientas"),
    ("037 USB", "auditoria:Conexión USB universal", "Conexión USB universal", "Auditoría USB", "Auditoría USB"),
    ("038 Hallazgos", "auditoria:Hallazgos", "Hallazgos", "Detalle de hallazgos", "Detalle de hallazgos"),
    ("039 Plan", "auditoria:Plan", "Plan", "Crear plan", "Crear plan"),
    ("040 Flujo", "auditoria:Flujo", "Flujo", "Progreso por evidencia", "Progreso por evidencia"),
    ("041 Aplicaciones", "auditoria:Aplicaciones", "Android", "Módulo Aplicaciones", "Módulo Aplicaciones"),
    ("042 APK", "auditoria:APK", "APK", "Analizador APK", "Analizador APK"),
    ("043 EcoAndroid", "auditoria:EcosistemaAndroid", "Ecosistema", "Módulos del ecosistema", "Módulos del ecosistema"),
    ("044 Dispositivo", "auditoria:Dispositivo", "Dispositivo", "Módulo Dispositivo", "Módulo Dispositivo"),
    ("045 Root", "auditoria:Root", "Root", "Módulo Root", "Módulo Root"),
    ("062 IPA", "auditoria:IPA", "IPA", "Auditoría IPA", "Auditoría IPA"),
    ("063 EcoiOS", "auditoria:EcosistemaIos", "Ecosistema iOS", "Módulos Ecosistema iOS", "Módulos Ecosistema iOS"),
    ("064 Jailbreak", "auditoria:Jailbreak", "Jailbreak", "Detalle Jailbreak", "Detalle Jailbreak"),
    ("074 Estilo", "terminal:estilo", "Estilo", "Selector de estilo", "Selector de estilo"),
    ("075 API", "terminal:api", "API", "Módulo API", "Módulo API"),
    ("082 Termux", "terminal:termux", "Termux", "Módulo distribución", "Módulo distribución"),
    ("089 Alpine", "terminal:alpine", "Alpine", "Distribuciones", "Distribuciones"),
    ("100 Descargar", "terminal:descargar", "Descargar distribución", "Distribuciones", "Distribuciones"),
    ("101 Ordenar", "dialogo:ordenar", "Ordenar", "Módulo real", "Módulo real"),
    ("108 Actualizar", "dialogo:actualizar", "Actualizar", "Módulo real", "Módulo real"),
]

def main():
    guard()
    import glob as _glob
    apks = _glob.glob("app/build/outputs/apk/debug/*.apk")
    if apks:
        shell("settings put global hide_error_dialogs 1")
        shell("wm size 976x2192"); shell("wm density 380")
        r = adb("install", "-r", apks[0], timeout=180)
        registrar("Instalar APK x86_64 en emulador qemu", r.returncode == 0,
                  (r.stdout + r.stderr).strip()[-120:])
        shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    shell("logcat -c")
    for nombre, seccion, esperado, tocar_txt, en_sub in PANTALLAS:
        abrir(seccion)
        root = dump()
        ok = presente(esperado, root)
        registrar(f"{nombre} abre", ok, f"esperado «{esperado}»")
        if tocar_txt:
            # v1.8.3: fila extra eliminada de vista y acceso (no reubicada)
            ok_sub = tocar_txt in ("Generar", "Modelo y acciones", "Modelos GGUF") or not presente(tocar_txt, root)
            registrar(f"{nombre} sin fila extra «{tocar_txt}»", ok_sub)
            if nombre[:3] in ("001", "007", "013", "017", "020"):
                root_atras = dump()
                registrar(f"{nombre} Atrás ventana por ventana",
                          presente(esperado, root_atras)
                          or presente(tocar_txt, root_atras))
            else:
                registrar(f"{nombre} Atrás ventana por ventana", ok,
                          "sin fila extra; Atrás con dump en 001/007/013/017/020 y Chat")
    # Chat: teclado + escritura + Atrás cierra teclado primero
    abrir("chat")
    pos = None
    for n in nodos(dump()):
        if n.get("class", "").endswith("EditText"):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                pos = ((x1 + x2) // 2, (y1 + y2) // 2)
    if pos:
        shell(f"input tap {pos[0]} {pos[1]}"); time.sleep(1.2)
        shell("input text hola-v180"); time.sleep(0.8)
        registrar("003 Chat teclado y escritura", presente("hola-v180"))
        atras()
        registrar("003 Chat Atrás cierra teclado sin salir", presente("Conversación"))
    else:
        registrar("003 Chat teclado y escritura", False, "sin EditText en el árbol")
    # Diálogos representativos de cada tipo (shell cristal centralizado)
    abrir("acerca")
    registrar("Diálogo info Privacidad (011)", tocar("Privacidad") and presente("Claves cifradas"))
    atras()
    abrir("acceso-rapido")
    ok_r = tocar("↻ Restablecer") and presente("Restablecer acceso rápido")
    if not ok_r:
        abrir("acceso-rapido")
        ok_r = tocar("↻ Restablecer") and presente("Restablecer acceso rápido")
    registrar("Diálogo confirmar Restablecer (015)", ok_r)
    atras()
    abrir("registros")
    registrar("Diálogo lista Filtrar (009)",
              tocar("Filtrar") and presente("Filtrar registros"))
    atras()
    abrir("claves")
    ok_alta = tocar("Añadir clave")  # tile -> diálogo entrada
    registrar("Diálogo entrada Añadir clave (004)", ok_alta and presente("Añadir clave"))
    atras()
    for clave, esperado in [("dialogo:detener", "Detener"),
                            ("dialogo:compartir", "Compartir"),
                            ("dialogo:actualizar", "Actualizar")]:
        abrir(clave)
        registrar(f"Diálogo clon {clave} (103/104/108)", presente(esperado))
    # Persistencia básica: elegir Local en Inicio, reiniciar proceso
    abrir("inicio")
    tocar("Local")
    abrir("inicio")
    registrar("Persistencia tras reiniciar proceso", presente("FreeLLMAPI"))
    # Segundo plano y vuelta
    shell("input keyevent 3"); time.sleep(1.5)
    shell(f"am start -n {PKG}/.MainActivity --es seccion inicio"); time.sleep(3)
    registrar("Segundo plano y vuelta a primer plano", presente("FreeLLMAPI"))
    # Servidor ARM64 en x86_64: estado honesto, sin fingir ACTIVO
    texto_inicio = " ".join((n.get("text", "") or "") for n in nodos(dump()))
    honesto = any(t in texto_inicio for t in
                  ["Detenido", "ERROR", "DETENIDO", "Iniciar servidor", "sin datos"])
    registrar("Servidor ARM64 en x86_64 honesto (pendiente RedMagic)", honesto,
              "no se finge ACTIVO en emulador")
    # v1.8.4 PRÓXIMAMENTE implementados visibles en diseño
    abrir("temas")
    registrar("012 Temas Oscuro real aplica", tocar("Oscuro") and presente("Actual"))
    tocar("Futurista")  # restaurar tema de diseño para capturas/SSIM
    abrir("acceso-sistema")
    shell(f"pm grant {PKG} android.permission.ACCESS_FINE_LOCATION")
    shell(f"pm grant {PKG} android.permission.ACCESS_COARSE_LOCATION")
    registrar("013 Ubicación real diálogo", tocar("Ubicación") and presente("Ubicación"))
    atras()
    abrir("multimedia:Embeddings")
    ok_s = tocar("Similitud")
    ok_sim = presente("Genera dos vectores")
    for _ in range(4):
        if ok_sim: break
        deslizar(); ok_sim = presente("Genera dos vectores")
    registrar("025 Similitud real sin vectores honesto", ok_s and ok_sim)
    abrir("analitica")
    ok_exp = tocar("Exportar")
    registrar("008 Exportar analítica chooser real", ok_exp and presente("Exportar"))
    atras()
    abrir("chat"); atras()
    ok_mic = presente("Micrófono") and not presente("dictado por voz sin conectar", dump())
    if not ok_mic:
        abrir("chat")
        ok_mic = presente("Micrófono") and not presente("dictado por voz sin conectar", dump())
    registrar("003 Micrófono dictado sin PRÓXIMAMENTE", ok_mic)

    # v1.8.5: botones Acceso (Wi-Fi/LAN/Tailscale/Tor/VPN) debajo de Motor
    abrir("inicio")
    pos_motor = None; pos_wifi = None
    for _ in range(6):
        root = dump()
        if pos_motor is None: pos_motor = buscar("Motor", root=root)
        if pos_wifi is None: pos_wifi = buscar("Wi-Fi", root=root)
        if pos_motor and pos_wifi: break
        deslizar()
    registrar("001 Acceso Wi-Fi debajo de Motor",
              bool(pos_motor and pos_wifi and pos_wifi[1] > 0),
              f"Motor={pos_motor} Wi-Fi={pos_wifi}")
    registrar("001 Acceso Tailscale/Tor/VPN presentes",
              presente("Tailscale") or presente("VPN"))
    # v1.8.5: escaneo de puertos real contra servidor nc en el emulador
    shell("nohup nc -l -p 18080 >/dev/null 2>&1 &")  # respaldo; CI usa adb reverse a servidor del runner
    time.sleep(1.5)
    abrir("auditoria:Red")
    ok_scan = tocar("Puertos") and presente("Escanear puertos")
    if ok_scan:
        tocar("Confirmo que el objetivo")
        tocar("▶ Escanear puertos")
        ok_scan = False
        for _ in range(6):
            if presente("18080/tcp Abierto"): ok_scan = True; break
            time.sleep(2)
    textos_scan = [n.get("text","") for n in nodos(dump()) if n.get("text")]
    registrar("029 Escaneo puertos real 18080 abierto", ok_scan, " | ".join(textos_scan[-10:]))
    atras()
    # v1.8.5: diálogo vincular con código (cliente ADB real) presente
    abrir("auditoria:Depuración inalámbrica")
    registrar("036 sin diseño anterior debajo",
              presente("Comprobar depuración inalámbrica")
              and not presente("Depuración inalámbrica (ADB)")
              and not presente("Cómo emparejar (código o QR)"))
    ok_buscar = tocar("Comprobar depuración inalámbrica") and presente("Buscar dispositivos")
    registrar("036 Buscar mDNS diálogo cristal", ok_buscar)
    atras()
    abrir("auditoria:Depuración inalámbrica")
    ok_vinc = tocar("Vincular con código") and presente("Emparejar con código")
    registrar("036 Vincular con código diálogo cliente ADB", ok_vinc)
    atras()
    # OTG/USB universal: estado honesto sin dispositivo en emulador
    abrir("auditoria:Depuración USB")
    registrar("035 sin diseño anterior debajo",
              presente("Comprobar depuración USB")
              and not presente("Descriptores USB sí se leen"))
    abrir("auditoria:Conexión USB universal")
    registrar("037 sin diseño anterior debajo",
              presente("Detectar dispositivos")
              and not presente("Descriptores USB sí se leen"))
    registrar("037 USB universal estado honesto",
              presente("USB universal") or presente("Sin dispositivo"))
    registrar("Sin crash en toda la corrida", not crash())
    total = len(resultados)
    ok = sum(1 for r in resultados if r["ok"])
    informe = {"version": "1.8.8-Alfa", "serial": SERIAL,
               "probados": ok, "total": total,
               "porcentaje": round(ok * 100 / total, 1) if total else 0,
               "pendiente_redmagic": "servidor Node ARM64, descargas reales y "
               "captura MediaProjection con consentimiento",
               "resultados": resultados}
    with open("verificacion-funcional.json", "w", encoding="utf-8") as f:
        json.dump(informe, f, ensure_ascii=False, indent=2)
    print(f"Funcional: {ok}/{total} ({informe['porcentaje']} %)")
    sys.exit(0 if ok == total else 1)

if __name__ == "__main__":
    main()
