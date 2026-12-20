# FreeLLMAPI v1.7.7 Alfa — clonación 097–100

1.7.7-Alfa, versionCode 179, instalable encima de v1.7.6 deteniendo
antes el servidor del puerto 3001. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono (ADB solo emulador CI).

21 assets recortados de las referencias 097–100 (240×240, hoja
`contacto-097-100-assets.png`, verificada visualmente sin etiquetas
ni textos fijos del generador), referencias 097–100 en
`ci/referencias/` y capturas CI 117–120 + mapeo en
`ci/tools/comparar.py` / `ci/tools/capturar.sh`. Organización tal
cual imagen sobre el módulo real existente, conservado debajo
íntegro (opción 2 de la skill, honesto: no reconstrucción desde
cero ni 1:1). Atrás ventana por ventana a Terminal, pantalla
completa. Entradas: celdas Manjaro/Artix/NixOS de Distribución,
claves `terminal:manjaro|artix|nixos|descargar` y el diálogo real
de cualquier distribución (100).

- **097 Terminal Distribución Manjaro**: hero Manjaro
  «Distribución Linux · Terminal» + consola `pacman -Syu` +
  tarjeta Descargar Manjaro con Mínima/Normal/Completa, nota de
  descarga reanudable, progreso y Cancelar/Descargar. Sin «listo
  para instalar» fijo. PRÓXIMAMENTE rojo bajo el nombre, en
  niveles y en Descargar con motivo exacto: Manjaro ARM no
  publica rootfs genérico estable verificable. Progreso a 0 sin
  fingir descarga; tamaños orientativos marcados.
- **098 Terminal Distribución Artix**: hero Artix «Basada en Arch ·
  sin systemd» con Descargar/Detalles + rejilla 2×2
  Tamaño/Paquetes pacman/Inicio proot·OpenRC/Compatibilidad
  ARM64 + consola `pacman -Syu` con progreso + Instalar Artix.
  PRÓXIMAMENTE rojo con motivo exacto: Artix no publica rootfs
  ARM64 oficial. Detalles abre diálogo real con estado, ABI y
  tamaños orientativos. Progreso a 0.
- **099 Terminal Distribución NixOS**: hero NixOS «Declarativa ·
  reproducible» con Descargar/Detalles + rejilla 2×2
  Tamaño/Paquetes nix·flakes/Inicio proot·sin root/
  Compatibilidad ARM64 + consola `nix profile install` con
  progreso + Instalar NixOS + nota de conexión con tamaños
  orientativos (sin «~180 MB» fijo). PRÓXIMAMENTE rojo con motivo
  exacto: NixOS no publica rootfs tar ARM64 genérico para proot.
- **100 Diálogos Descargar distribución**: el diálogo real de
  distribución reconstruido tal cual imagen —orbe, título,
  Mínima/Normal/Completa con radio, Progreso %/MB, barra 0–100 y
  Cancelar/Descargar—. Con rootfs ARM64 verificado la Mínima se
  descarga de verdad con progreso sincronizado y reanudable
  (Cancelar conserva el parcial); Normal/Completa PRÓXIMAMENTE
  rojo (paquetes tras el primer login); sin rootfs oficial todo
  el diálogo dice PRÓXIMAMENTE rojo con el motivo exacto y el
  progreso queda a 0. Ejecutar (login) PRÓXIMAMENTE y Eliminar
  reales si está descargada. También como pantalla
  `terminal:descargar` para captura CI.

Verificación local: 21/21 assets 240×240, referencias 097–100
presentes, capturas 117–120 mapeadas, `comparar.py` compila y
`capturar.sh` sintaxis OK. Honesto: clase E esperada, no 1:1 ni
perfecto. Siguiente pantalla del bucle: 101 Ordenar catálogo local.

## Entrega (cierre 2026-12-20)
Push main 6e3f246 (incluye informe v1.7.6 cerrado), CI verde
50623699454 (compilar, pruebas CVE y emulador ADB), capturas
117–120 limpias (117 revisada visualmente, sin diálogo del
emulador). Firmada Termux CN=Dujani v3 (certificado
49348fd3…fc8a), 101.420.581 bytes, SHA-256
5d313db4ba78d9b6818487fc3cb072c6dc836ad4cd295bf030c83201745bb2d0.
APK your_files/FreeLLMAPI v1.7.7 Alfa.apk + captura real 097.
Instalable encima de v1.7.6 deteniendo servidor 3001. Sin
release/instalar/Shizuku. Snapshot v1.7.7-snapshot-local.tgz.
SSIM/PSNR/DeltaE (pad, crop_ref 64; captura 976×2192): 097
0,3405/12,32/25,75 (ref 1008×2240, no strict) · 098
0,3080/11,81/27,79 (strict) · 099 0,3229/12,03/25,98 (strict) ·
100 0,3318/12,45/25,01 (ref 1088×2320, no strict). Clase E, no 1:1.
