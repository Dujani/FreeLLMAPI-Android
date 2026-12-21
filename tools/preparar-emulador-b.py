#!/usr/bin/env python3
"""Prepara emulador B: activa depuración inalámbrica y abre
'Pair device with pairing code' en Ajustes; parsea código 6 dígitos y
IP:puerto de emparejamiento y de conexión desde la UI real.
Escribe pair.env con PAIR_PORT/CONN_PORT/CODE (vacío si la UI no lo da)."""
import re, subprocess, sys, time
import xml.etree.ElementTree as ET

SERIAL = sys.argv[1] if len(sys.argv) > 1 else "emulator-5562"

def adb(*a, timeout=30):
    return subprocess.run(["adb", "-s", SERIAL, *a],
                          capture_output=True, text=True, timeout=timeout)

def shell(cmd, timeout=30):
    return adb("shell", cmd, timeout=timeout).stdout.strip()

def dump():
    for _ in range(5):
        adb("shell", "uiautomator", "dump", "--compressed",
            "/data/local/tmp/winb.xml", timeout=25)
        xml = adb("shell", "cat", "/data/local/tmp/winb.xml").stdout or ""
        i = xml.find("<?xml")
        if i > 0: xml = xml[i:]
        if "<hierarchy" in xml and len(xml) > 200:
            return ET.fromstring(xml)
        time.sleep(1)
    return None

def textos(root):
    return [(n.get("text", "") or "") for n in root.iter("node")] if root is not None else []

def tocar(texto, root=None):
    nodos = list(root.iter("node")) if root is not None else []
    nodos.sort(key=lambda n: 0 if (n.get("text","") or "").lower() == texto.lower() else 1)
    for n in nodos:
        t = n.get("text", "") or ""
        if texto.lower() in t.lower():
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                shell(f"input tap {(x1+x2)//2} {(y1+y2)//2}")
                time.sleep(2)
                return True
    return False

def buscar_tocar(opciones, intentos=8):
    for _ in range(intentos):
        root = dump()
        for op in opciones:
            if tocar(op, root):
                return op
        shell("input swipe 540 1800 540 700 300"); time.sleep(1)
    return None

shell("settings put global development_settings_enabled 1")
shell("settings put global adb_wifi_enabled 1")
time.sleep(3)
print("adb_wifi_enabled=", shell("settings get global adb_wifi_enabled"))
# Pantalla depuración inalámbrica directa si existe; si no, opciones desarrollo
shell("am start -n com.android.settings/com.android.settings.Settings\\$WirelessDebuggingActivity")
time.sleep(4)
root = dump()
print("UI1:", [t for t in textos(root) if t][:30], flush=True)
open("b-ui.txt","a").write("UI1 "+repr([t for t in textos(root) if t][:40])+"\n")
if not any("wireless" in t.lower() or "inalámbrica" in t.lower()
           for t in textos(root)):
    shell("am start -n com.android.settings/com.android.settings.Settings\\$DevelopmentSettingsActivity")
    time.sleep(4)
    buscar_tocar(["Wireless debugging", "Depuración inalámbrica"])
    time.sleep(3)
root = dump()
print("UI2:", [t for t in textos(root) if t][:40], flush=True)
open("b-ui.txt","a").write("UI2 "+repr([t for t in textos(root) if t][:40])+"\n")
# Puerto de conexión: texto IP:puerto en pantalla principal
conn_port = ""
for t in textos(root):
    m = re.search(r"(\d+\.\d+\.\d+\.\d+):(\d{4,5})", t)
    if m:
        conn_port = m.group(2)
# Activar toggle si aparece apagado (tocar "Use wireless debugging")
buscar_tocar(["Use wireless debugging", "Usar depuración inalámbrica"], intentos=2)
time.sleep(2)
for _ in range(4):
    if tocar("Allow", dump()): break
    time.sleep(2)
time.sleep(3)
root = dump()
open("b-ui.txt","a").write("UI2b "+repr([t for t in textos(root) if t][:40])+"\n")
for t in textos(root):
    m = re.search(r"(\d+\.\d+\.\d+\.\d+):(\d{4,5})", t)
    if m: conn_port = m.group(2)
buscar_tocar(["Pair device with pairing code",
              "Vincular dispositivo con código de vinculación",
              "Pair with pairing code"])
time.sleep(4)
root = dump()
ts = [t for t in textos(root) if t]
print("UI3:", ts[:40], flush=True)
open("b-ui.txt","a").write("UI3 "+repr(ts[:40])+"\n")
code = ""; pair_port = ""
for t in ts:
    m = re.fullmatch(r"(\d{6})", t.strip())
    if m: code = m.group(1)
    m = re.search(r"(\d+\.\d+\.\d+\.\d+):(\d{4,5})", t)
    if m: pair_port = m.group(2)
if not conn_port:
    # mDNS en el runner no; el puerto de conexión suele diferir: se deja
    # vacío y el job cae a TCP ADB para probar el cliente.
    pass
with open("pair.env", "w") as f:
    f.write(f"PAIR_PORT={pair_port}\nCONN_PORT={conn_port}\nCODE={code}\n")
print(f"PAIR_PORT={pair_port} CONN_PORT={conn_port} CODE={'sí' if code else 'no'}")
