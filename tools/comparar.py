#!/usr/bin/env python3
"""Comparación captura ADB vs referencia SIN reescalar (nunca resize/deformar).

Uso: comparar.py <refdir> <capdir> <salida> [--strict] [--modo pad|crop]
                 [--crop-ref N] [--crop-captura N] [--solo a,b,c]

Resolución de referencia (v1.5.3): 976x2192 px. capturar.sh fija el emulador
a 976x2192 @ 380 dpi (976*160/380 = 410,9 dp de ancho; 2192*160/380 =
922,9 dp de alto), así captura y referencia 001-005 nacen al mismo tamaño.

Barra de estado: medida en las referencias 001-005 (976x2192,
imagenes-futuristas-reales-v1.5.0): los iconos de estado ocupan las filas
~20-57 y la cabecera de la app empieza entre las filas 70 y 91 según la
pantalla; el hueco común sin contenido es 58-69. Por eso el recorte por
defecto es 64 px (= 26,9 dp a 380 dpi, barra de estado típica), NO ~90 px
(= 37,9 dp, que cortaría la parte alta de la cabecera). La app oculta la
barra de estado (MainActivity: hide(WindowInsets.Type.statusBars())), así
que la captura NO trae esa franja: --crop-captura vale 0 por defecto; si
algún día la captura la incluyera, pasar --crop-captura 64.

Alineación: recortada la barra, la referencia se compara desde arriba
(top-left) contra la captura. Como la referencia queda 64 px más baja que
la captura, el lienzo común se completa SIN escalar:
  --modo pad  (defecto): se rellena con negro a la derecha/abajo la imagen
              más pequeña hasta el tamaño mayor; la franja rellenada cuenta
              en las métricas (penaliza la diferencia de tamaño, no la
              esconde) y se reporta en "pad_ref"/"pad_cap".
  --modo crop: se compara solo la intersección top-left; "cobertura_pct"
              dice qué % del lienzo mayor se comparó.
Ningún modo reescala: un píxel de captura se compara con un píxel de
referencia en la misma posición (tras el recorte de barra).

strict: cada par lleva "strict": true solo si captura y referencia tienen
EXACTAMENTE el mismo tamaño original (antes del recorte de barra). Con
--strict, un par no estricto no genera métricas, se lista en
sin-referencia.json como invalido y el proceso sale con código 2. Sin
--strict se compara igualmente con crop/pad y strict:false en el JSON.
Si no se compara ningún par, salida 3 (antes salía 0 con {} en silencio).

Mapeo captura -> referencia: 01-Inicio->001-*, 02-Modelos->002-*,
03-Chat->003-*, 04-Claves->004-*, 05-Mas->005-* (prioritario si existen en
<refdir>); el resto, y esas cinco si aún no están las 001-005, caen al
glob histórico "<nombre>*" (referencias 01-... del repo). Extensiones
aceptadas: .webp y .png.

Métricas: SSIM por bloques 8x8 (media de canales, recorte a múltiplo de 8
solo dentro del cálculo SSIM), PSNR, DeltaE76 CIE Lab real (sRGB->XYZ
D65->Lab), MAE, RMSE, % píxeles con diferencia máxima >16 y mapa de calor
<nombre>-diferencia.png al tamaño del lienzo común.
"""
import argparse, glob, json, math, os, sys
from PIL import Image
import numpy as np

MAPA = {"01-Inicio": "001", "02-Modelos": "002", "03-Chat": "003",
        "04-Claves": "004", "05-Mas": "005", "06-Multimedia": "006",
        "07-Agentes": "007", "08-Analitica": "008",
        "09-Registros": "009", "10-Ajustes": "010",
        "11-Temas": "012", "09b-Acerca": "011",
        "12-Acceso-del-sistema": "013", "13-Servidor-hibrido": "014",
        "14-Acceso-rapido": "015", "15-IA-local": "016",
        "16-Auditoria": "017", "32-Terminal": "018",
        "39-Agente-de-pantalla": "019", "40-Editor-de-diseno": "020",
        "41-Multimedia-Imagen": "021", "42-Multimedia-Video": "022",
        "43-Multimedia-Texto-a-voz": "023", "44-Multimedia-Transcripcion": "024",
        "45-Multimedia-Embeddings": "025", "46-Multimedia-Busqueda-web": "026",
        "47-Auditoria-Android": "027", "48-Auditoria-iPhone-iOS": "028",
        "49-Auditoria-Red": "029", "50-Auditoria-Web-API": "030",
        "51-Auditoria-Linux": "031", "52-Auditoria-Windows-EXE": "032",
        "53-Auditoria-Codigo": "033", "54-Auditoria-Nube-IoT": "034",
        "55-Auditoria-Depuracion-USB": "035",
        "56-Auditoria-Depuracion-inalambrica": "036",
        "57-Auditoria-Conexion-USB-universal": "037",
        "58-Auditoria-Hallazgos": "038", "59-Auditoria-Plan": "039",
        "60-Auditoria-Flujo": "040",
        "61-Auditoria-Android-Aplicaciones": "041",
        "62-Auditoria-Android-APK": "042",
        "63-Auditoria-Android-Ecosistema": "043",
        "64-Auditoria-Android-Dispositivo": "044",
        "65-Auditoria-Android-Ecosistema-Root": "045",
        "66-Auditoria-Android-Ecosistema-Bootloader": "046",
        "67-Auditoria-Android-Ecosistema-Vulnerabilidades": "047",
        "68-Auditoria-Android-Ecosistema-CustomROM": "048",
        "69-Auditoria-Android-Ecosistema-Recovery": "049",
        "70-Auditoria-Android-Ecosistema-Firmware": "050",
        "71-Auditoria-Android-Ecosistema-Kernel": "051",
        "72-Auditoria-Android-Ecosistema-Herramientas": "052",
        "73-Auditoria-Android-Ecosistema-Particiones": "053",
        "74-Auditoria-Android-Ecosistema-Sideload": "054",
        "75-Auditoria-Android-Ecosistema-Archivos": "055",
        "76-Auditoria-Android-Ecosistema-Repositorios": "056",
        "77-Auditoria-Android-Ecosistema-Compatibilidad": "057",
        "78-Auditoria-Android-Ecosistema-Diagnostico": "058",
        "79-Auditoria-Android-Ecosistema-Instalacion": "059",
        "80-Auditoria-Android-Ecosistema-Restauracion": "060",
        "81-Auditoria-Android-Ecosistema-IA": "061",
        "82-Auditoria-iPhone-IPA": "062",
        "83-Auditoria-iPhone-Ecosistema-iOS": "063",
        "84-Auditoria-iPhone-Ecosistema-Jailbreak": "064",
        "85-Auditoria-iPhone-Ecosistema-Vulnerabilidades": "065",
        "86-Auditoria-iPhone-Ecosistema-Firmware-IPSW": "066",
        "87-Auditoria-iPhone-Ecosistema-Herramientas": "067",
        "88-Auditoria-iPhone-Ecosistema-Repositorios": "068",
        "89-Auditoria-iPhone-Ecosistema-Compatibilidad": "069",
        "90-Auditoria-iPhone-Ecosistema-Diagnostico": "070",
        "91-Auditoria-iPhone-Ecosistema-Instalacion": "071",
        "92-Auditoria-iPhone-Ecosistema-Restauracion": "072",
        "93-Auditoria-iPhone-Ecosistema-Firma-de-apps": "073",
        "94-Terminal-Estilo": "074",
        "95-Terminal-API": "075",
        "96-Terminal-Boot": "076",
        "97-Terminal-Tasker": "077",
        "98-Terminal-Float": "078",
        "99-Terminal-Widget": "079",
        "100-Terminal-Estilo-Colores": "080",
        "101-Terminal-Estilo-Fuentes": "081",
        "102-Terminal-Distribucion-Termux": "082",
        "103-Terminal-Distribucion-Kali": "083",
        "104-Terminal-Distribucion-Parrot": "084",
        "105-Terminal-Distribucion-Debian": "085",
        "106-Terminal-Distribucion-Ubuntu": "086",
        "107-Terminal-Distribucion-Arch": "087",
        "108-Terminal-Distribucion-Fedora": "088",
        "109-Terminal-Distribucion-Alpine": "089",
        "110-Terminal-Distribucion-NetHunter": "090",
        "111-Terminal-Distribucion-BlackArch": "091",
        "112-Terminal-Distribucion-BackBox": "092",
        "113-Terminal-Distribucion-Pentoo": "093",
        "114-Terminal-Distribucion-openSUSE": "094",
        "115-Terminal-Distribucion-Void": "095",
        "116-Terminal-Distribucion-Gentoo": "096",
        "117-Terminal-Distribucion-Manjaro": "097",
        "118-Terminal-Distribucion-Artix": "098",
        "119-Terminal-Distribucion-NixOS": "099",
        "120-Dialogos-Descargar-distribucion": "100",
        "121-Dialogos-Ordenar-catalogo-local": "101",
        "122-Dialogos-Cambiar-modelo-Chat": "102",
        "123-Dialogos-Confirmar-detener-servidor": "103",
        "124-Dialogos-Compartir-endpoint": "104",
        "125-Dialogos-Puerto-ocupado": "105",
        "126-Dialogos-Sin-conexion": "106",
        "127-Dialogos-Primera-configuracion": "107",
        "128-Dialogos-Actualizar-aplicacion": "108"}
EXTS = (".webp", ".png")


def buscar_ref(refdir, name):
    """Referencia para una captura: mapeo 001-005 primero, glob histórico después."""
    prefijos = []
    if name in MAPA:
        prefijos.append(MAPA[name] + "-")
    prefijos.append(name)
    for pref in prefijos:
        cands = sorted(p for p in glob.glob(os.path.join(refdir, pref + "*"))
                       if p.lower().endswith(EXTS))
        if cands:
            return cands[0], pref == MAPA.get(name, "") + "-"
    return None, False


def ssim_canal(a, b):
    h, w = a.shape
    h8, w8 = h // 8 * 8, w // 8 * 8
    A = a[:h8, :w8].reshape(h8 // 8, 8, w8 // 8, 8)
    B = b[:h8, :w8].reshape(h8 // 8, 8, w8 // 8, 8)
    ma, mb = A.mean((1, 3)), B.mean((1, 3))
    va, vb = A.var((1, 3)), B.var((1, 3))
    cov = ((A - ma[:, None, :, None]) * (B - mb[:, None, :, None])).mean((1, 3))
    C1, C2 = (0.01 * 255) ** 2, (0.03 * 255) ** 2
    return float((((2 * ma * mb + C1) * (2 * cov + C2)) /
                  ((ma ** 2 + mb ** 2 + C1) * (va + vb + C2))).mean())


def a_lab(rgb):
    """sRGB (0-255 float) -> CIE Lab D65, vectorizado."""
    c = rgb / 255.0
    c = np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)
    m = np.array([[0.4124564, 0.3575761, 0.1804375],
                  [0.2126729, 0.7151522, 0.0721750],
                  [0.0193339, 0.1191920, 0.9503041]])
    xyz = c @ m.T / np.array([0.95047, 1.0, 1.08883])
    f = np.where(xyz > 0.008856, np.cbrt(xyz), 7.787 * xyz + 16 / 116)
    return np.stack([116 * f[:, :, 1] - 16,
                     500 * (f[:, :, 0] - f[:, :, 1]),
                     200 * (f[:, :, 1] - f[:, :, 2])], 2)


def lienzo(img, w, h, modo):
    """Sin escalar: pad negro derecha/abajo, o crop a la intersección."""
    if modo == "crop":
        return img[:h, :w]
    out = np.zeros((h, w, 3), dtype=img.dtype)
    out[:img.shape[0], :img.shape[1]] = img
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("refdir"); ap.add_argument("capdir"); ap.add_argument("out")
    ap.add_argument("--strict", action="store_true",
                    help="falla (salida 2) si algún par no tiene el mismo tamaño exacto")
    ap.add_argument("--modo", choices=("pad", "crop"), default="pad")
    ap.add_argument("--crop-ref", type=int, default=64,
                    help="px de barra de estado a recortar de la referencia (medido: 64)")
    ap.add_argument("--crop-captura", type=int, default=0,
                    help="px a recortar de la captura (0: la app oculta la barra)")
    ap.add_argument("--solo", default="",
                    help="lista de capturas separadas por comas, sin extensión")
    a = ap.parse_args()
    solo = {s.strip() for s in a.solo.split(",") if s.strip()}
    os.makedirs(a.out, exist_ok=True)
    res, sin_ref, invalidos = {}, [], []

    for cap in sorted(glob.glob(os.path.join(a.capdir, "*.png"))):
        name = os.path.splitext(os.path.basename(cap))[0]
        if solo and name not in solo:
            continue
        ref_path, mapeada = buscar_ref(a.refdir, name)
        if not ref_path:
            sin_ref.append(name); continue
        r_img, c_img = Image.open(ref_path).convert("RGB"), Image.open(cap).convert("RGB")
        tam_ref, tam_cap = r_img.size, c_img.size
        strict = tam_ref == tam_cap
        if a.strict and not strict:
            invalidos.append({"captura": name, "referencia": os.path.basename(ref_path),
                              "tam_ref": list(tam_ref), "tam_cap": list(tam_cap),
                              "motivo": "tamaños distintos en modo --strict (sin reescalar)"})
            continue
        ra = np.asarray(r_img).astype(float)[a.crop_ref:]
        ca = np.asarray(c_img).astype(float)[a.crop_captura:]
        if a.modo == "pad":
            w, h = max(ra.shape[1], ca.shape[1]), max(ra.shape[0], ca.shape[0])
        else:
            w, h = min(ra.shape[1], ca.shape[1]), min(ra.shape[0], ca.shape[0])
        pad_ref = [w - ra.shape[1], h - ra.shape[0]] if a.modo == "pad" else [0, 0]
        pad_cap = [w - ca.shape[1], h - ca.shape[0]] if a.modo == "pad" else [0, 0]
        ra, ca = lienzo(ra, w, h, a.modo), lienzo(ca, w, h, a.modo)
        dif = np.abs(ra - ca)
        mse = float((dif ** 2).mean())
        de = float(np.sqrt(((a_lab(ra) - a_lab(ca)) ** 2).sum(2)).mean())
        res[name] = {
            "referencia": os.path.basename(ref_path), "mapeada_001_005": mapeada,
            "tam_ref": list(tam_ref), "tam_cap": list(tam_cap),
            "crop_ref": a.crop_ref, "crop_cap": a.crop_captura,
            "lienzo": [w, h], "modo": a.modo, "pad_ref": pad_ref, "pad_cap": pad_cap,
            "cobertura_pct": round(100.0 * w * h /
                                   (max(tam_ref[0], tam_cap[0]) *
                                    max(tam_ref[1] - a.crop_ref,
                                        tam_cap[1] - a.crop_captura)), 2),
            "deltae76": round(de, 2),
            "ssim": round(float(np.mean([ssim_canal(ra[:, :, i], ca[:, :, i])
                                         for i in range(3)])), 4),
            "psnr": round(10 * math.log10(255 ** 2 / mse), 2) if mse else 99,
            "mae": round(float(dif.mean()), 2), "rmse": round(math.sqrt(mse), 2),
            "pixeles_distintos_pct": round(float((dif.max(2) > 16).mean() * 100), 2),
            "strict": strict}
        mag = np.clip(dif.max(2) / 255, 0, 1)
        heat = np.zeros((*mag.shape, 3), dtype=np.uint8)
        heat[:, :, 0] = (mag * 255).astype(np.uint8)
        heat[:, :, 1] = (np.clip(mag * 2 - .5, 0, 1) * 255).astype(np.uint8)
        Image.fromarray(heat).save(os.path.join(a.out, name + "-diferencia.png"))

    json.dump(res, open(os.path.join(a.out, "metricas-adb.json"), "w"), indent=1)
    json.dump({"sin_referencia": sin_ref, "invalidos_strict": invalidos},
              open(os.path.join(a.out, "sin-referencia.json"), "w"), indent=1)
    print(json.dumps(res, indent=1))
    if sin_ref:
        print(f"AVISO sin referencia: {sin_ref}", file=sys.stderr)
    if invalidos:
        print(f"ERROR --strict, pares con tamaño distinto: "
              f"{[i['captura'] for i in invalidos]}", file=sys.stderr)
        return 2
    if not res:
        print("ERROR: ningún par comparado (¿faltan referencias o capturas?)",
              file=sys.stderr)
        return 3
    print(f"comparadas {len(res)} pantallas, strict "
          f"{sum(1 for v in res.values() if v['strict'])}/{len(res)}, "
          f"mapeadas 001-005 {sum(1 for v in res.values() if v['mapeada_001_005'])}",
          file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
