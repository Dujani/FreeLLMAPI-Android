#!/usr/bin/env python3
"""Dos emuladores qemu: app en A empareja con código / conecta / prueba
shell ida-vuelta / desconecta / reconecta contra adbd real de B.
Puertos de B reenviados al runner (adb forward); la app llega por
10.0.2.2. Guard qemu en ambos; nunca RedMagic/emulator-5554 de Termux
(en CI los seriales son emulator-5560/5562 del runner)."""
import argparse, json, re, subprocess, sys, time
import xml.etree.ElementTree as ET

ap = argparse.ArgumentParser()
ap.add_argument("--serial-a", default="emulator-5560")
ap.add_argument("--serial-b", default="emulator-5562")
ap.add_argument("--pair-port", type=int, default=0)
ap.add_argument("--conn-port", type=int, default=0)
ap.add_argument("--code", default="")
ap.add_argument("--apk", default="")
args = ap.parse_args()
PKG = "com.dujani.freellmapi"
resultados = []

def adb(serial, *a, timeout=30):
    return subprocess.run(["adb", "-s", serial, *a],
                          capture_output=True, text=True, timeout=timeout)

def shell(serial, cmd, timeout=30):
    return adb(serial, "shell", cmd, timeout=timeout).stdout.strip()

def registrar(nombre, ok, detalle=""):
    resultados.append({"prueba": nombre, "ok": bool(ok), "detalle": detalle})
    print(("OK  " if ok else "FALLO ") + nombre + ((" · " + detalle) if detalle else ""), flush=True)

def guard(serial):
    qemu = shell(serial, "getprop ro.kernel.qemu")
    fp = shell(serial, "getprop ro.build.fingerprint")
    modelo = shell(serial, "getprop ro.product.model")
    ok = qemu == "1" and ("sdk_" in fp or "emu" in fp) \
        and "redmagic" not in (fp + modelo).lower()
    registrar(f"Guard qemu {serial}", ok, f"fp={fp} modelo={modelo}")
    return ok

def dump(serial):
    for _ in range(6):
        adb(serial, "shell", "uiautomator", "dump", "--compressed",
            "/data/local/tmp/win2.xml", timeout=25)
        xml = adb(serial, "shell", "cat", "/data/local/tmp/win2.xml").stdout or ""
        i = xml.find("<?xml")
        if i > 0: xml = xml[i:]
        if "<hierarchy" in xml and len(xml) > 200:
            return ET.fromstring(xml)
        time.sleep(0.8)
    return None

def nodos(root):
    return list(root.iter("node")) if root is not None else []

def buscar(serial, texto, root=None):
    cands = []
    for n in nodos(root if root is not None else dump(serial)):
        t = n.get("text", "") or ""; d = n.get("content-desc", "") or ""
        if texto in t or texto in d:
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                cands.append((len(t or d), y2 - y1, (x1 + x2) // 2, (y1 + y2) // 2))
    if not cands: return None
    cands.sort()
    return (cands[0][2], cands[0][3])

def presente(serial, texto, espera=20):
    fin = time.time() + espera
    while time.time() < fin:
        if buscar(serial, texto) is not None: return True
        time.sleep(1.5)
    return False

def tocar(serial, texto):
    for _ in range(7):
        pos = buscar(serial, texto)
        if pos and 0 < pos[1] < 2100:
            shell(serial, f"input tap {pos[0]} {pos[1]}"); time.sleep(1.4)
            return True
        shell(serial, "input swipe 488 1700 488 700 300"); time.sleep(0.5)
    return False

def escribir_campos(serial, valores):
    """Toca cada EditText en orden y escribe su valor."""
    root = dump(serial)
    campos = []
    for n in nodos(root):
        if n.get("class", "").endswith("EditText"):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                campos.append((y1, (x1 + x2) // 2, (y1 + y2) // 2))
    campos.sort()
    if len(campos) < len(valores):
        return False
    for indice, valor in enumerate(valores):
        root = dump(serial); campos = []
        for n in nodos(root):
            if n.get("class", "").endswith("EditText"):
                m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
                if m:
                    x1, y1, x2, y2 = map(int, m.groups())
                    campos.append((y1, (x1 + x2) // 2, (y1 + y2) // 2))
        campos.sort()
        if indice >= len(campos): return False
        _, x, y = campos[indice]
        shell(serial, f"input tap {x} {y}"); time.sleep(0.8)
        shell(serial, "input keyevent 123"); time.sleep(0.3)
        for _ in range(24):
            shell(serial, "input keyevent 67")
        shell(serial, f"input text {valor}"); time.sleep(0.5)
    return True

def autorizar_b():
    root = dump(args.serial_b)
    for n in nodos(root):
        if (n.get("text","") or "") in ("Allow", "OK", "Permitir"):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds",""))
            if m:
                x1,y1,x2,y2 = map(int, m.groups())
                shell(args.serial_b, f"input tap {(x1+x2)//2} {(y1+y2)//2}")
                time.sleep(1.5); return True
    return False

def main():
    if not (guard(args.serial_a) and guard(args.serial_b)):
        sys.exit(2)
    modelo_b = shell(args.serial_b, "getprop ro.product.model")
    registrar("Segundo emulador identificado", bool(modelo_b), modelo_b)
    if args.apk:
        shell(args.serial_a, "settings put global hide_error_dialogs 1")
        shell(args.serial_a, "wm size 976x2192"); shell(args.serial_a, "wm density 380")
        r = adb(args.serial_a, "install", "-r", args.apk, timeout=180)
        registrar("Instalar APK en emulador A", r.returncode == 0,
                  (r.stdout + r.stderr).strip()[-120:])
    shell(args.serial_a, f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    shell(args.serial_a, f"am force-stop {PKG}")
    shell(args.serial_a,
          f"am start -n {PKG}/.MainActivity --es seccion 'auditoria:Depuración inalámbrica'")
    time.sleep(5)
    ok_dlg = tocar(args.serial_a, "Vincular con código") and \
        presente(args.serial_a, "Emparejar con código")
    if not ok_dlg:
        shell(args.serial_a, f"am force-stop {PKG}")
        shell(args.serial_a,
              f"am start -n {PKG}/.MainActivity --es seccion 'auditoria:Depuración inalámbrica'")
        time.sleep(6)
        ok_dlg = tocar(args.serial_a, "Vincular con código") and \
            presente(args.serial_a, "Emparejar con código")
    textos = [n.get("text","") for n in nodos(dump(args.serial_a)) if n.get("text")]
    registrar("Diálogo vincular con código en A", ok_dlg, " | ".join(textos[:25]))
    if not ok_dlg:
        cerrar(1)
    host = "10.0.2.2"
    ok_campos = escribir_campos(args.serial_a,
        [host, str(args.pair_port or args.conn_port), args.code or "000000",
         str(args.conn_port)])
    registrar("Campos IP/puertos/código escritos", ok_campos,
              f"host={host} pair={args.pair_port} conn={args.conn_port} campos=" + repr([n.get("text","") for n in nodos(dump(args.serial_a)) if n.get("class","").endswith("EditText")]))
    emparejado = False
    if args.code and args.pair_port:
        tocar(args.serial_a, "Emparejar con código")
        emparejado = presente(args.serial_a, "Emparejado con", espera=30)
        textos = [n.get("text","") for n in nodos(dump(args.serial_a)) if n.get("text")]
        registrar("Emparejamiento con código A->B (SPAKE2/TLS)", emparejado, " | ".join(textos[-8:]))
    else:
        registrar("Emparejamiento con código A->B (SPAKE2/TLS)", False,
                  "sin código/puerto de pairing del emulador B en esta corrida")
    tocar(args.serial_a, "Conectar")
    for _ in range(6):
        autorizar_b(); time.sleep(2)
        if presente(args.serial_a, "Conectado a", espera=3): break
    conectado = presente(args.serial_a, "Conectado a", espera=15)
    registrar("Conexión ADB A->B", conectado)
    ida = False
    if conectado:
        tocar(args.serial_a, "Probar ida y vuelta")
        for _ in range(8):
            autorizar_b(); time.sleep(2)
            if presente(args.serial_a, "Ida y vuelta OK", espera=3): break
        ida = presente(args.serial_a, "Ida y vuelta OK", espera=15)
    textos = [n.get("text","") for n in nodos(dump(args.serial_a)) if n.get("text")]
    registrar("Shell ida y vuelta en B (modelo+eco)", ida, " | ".join(textos[-8:]))
    desconectado = False; reconectado = False
    if conectado:
        tocar(args.serial_a, "Desconectar")
        desconectado = presente(args.serial_a, "Desconectado", espera=15)
        tocar(args.serial_a, "Conectar")
        reconectado = presente(args.serial_a, "Conectado a", espera=30)
        if reconectado:
            tocar(args.serial_a, "Probar ida y vuelta")
            reconectado = presente(args.serial_a, "Ida y vuelta OK", espera=30)
    registrar("Desconexión detectada", desconectado)
    registrar("Reconexión + ida y vuelta", reconectado)
    # OTG/USB: sin dispositivo físico; estado honesto en A
    shell(args.serial_a, f"am force-stop {PKG}")
    shell(args.serial_a,
          f"am start -n {PKG}/.MainActivity --es seccion 'auditoria:Conexión USB universal'")
    time.sleep(5)
    registrar("OTG/USB universal estado honesto en emulador",
              presente(args.serial_a, "USB universal") or
              presente(args.serial_a, "Sin dispositivo"))
    cerrar(0 if (conectado and ida and desconectado and reconectado) else 1)

def cerrar(codigo):
    ok = sum(1 for r in resultados if r["ok"])
    informe = {"probados": ok, "total": len(resultados),
               "resultados": resultados}
    with open("dos-emuladores.json", "w", encoding="utf-8") as f:
        json.dump(informe, f, ensure_ascii=False, indent=2)
    print(f"Dos emuladores: {ok}/{len(resultados)}")
    sys.exit(codigo)

if __name__ == "__main__":
    main()
