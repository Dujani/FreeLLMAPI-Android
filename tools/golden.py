#!/usr/bin/env python3
"""Golden images / screenshot tests: compara capturas CI contra las
108 referencias y falla si SSIM baja del umbral por pantalla.
Uso: golden.py <refdir> <capdir> <salida> [umbral]
Reutiliza comparar.py (SSIM/PSNR/DeltaE76/MAE/RMSE/mapa de calor)."""
import json, os, subprocess, sys

refdir, capdir, out = sys.argv[1], sys.argv[2], sys.argv[3]
umbral = float(sys.argv[4]) if len(sys.argv) > 4 else 0.30
subprocess.check_call([sys.executable,
                       os.path.join(os.path.dirname(__file__), 'comparar.py'),
                       refdir, capdir, out])
res = json.load(open(os.path.join(out, 'metricas-adb.json')))
fallos = {k: v for k, v in res.items() if v['ssim'] < umbral}
print(f"golden: {len(res)} pantallas, umbral SSIM {umbral}, "
      f"bajo umbral: {len(fallos)}")
for k, v in sorted(fallos.items()):
    print(f"  {k}: SSIM {v['ssim']} PSNR {v['psnr']} DeltaE {v.get('deltae76')}")
sys.exit(1 if fallos else 0)
