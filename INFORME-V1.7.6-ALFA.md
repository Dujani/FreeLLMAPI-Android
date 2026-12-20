# FreeLLMAPI v1.7.6 Alfa — clonación 093–096

1.7.6-Alfa, versionCode 178, instalable encima de v1.7.5 deteniendo
antes el servidor del puerto 3001. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono (ADB solo emulador CI).

36 assets recortados de las referencias 093–096 (240×240, hoja
`contacto-093-096-assets.png`, verificada visualmente: hero, 3
tiles, 4 iconos de Detalles y terminal por pantalla, sin etiquetas
ni textos fijos del generador), referencias 093–096 en
`ci/referencias/` y capturas CI 113–116 + mapeo en
`ci/tools/comparar.py` / `ci/tools/capturar.sh`. Organización tal
cual imagen sobre el módulo real existente, conservado debajo
íntegro (opción 2 de la skill, honesto: no reconstrucción desde
cero ni 1:1): hero con insignia + 3 tiles exactos + Detalles
(4 filas) + progreso + Descargar/Abrir terminal + consola con
estado real. Atrás ventana por ventana a Terminal, pantalla
completa. Entradas: celdas Pentoo/openSUSE/Void/Gentoo de
Distribución y claves `terminal:pentoo|opensuse|void|gentoo`.

- **093 Terminal Distribución Pentoo**: hero Pentoo
  «Distribución de pentesting basada en Gentoo» + Base Gentoo/
  Paquetes Portage/ARM64 Compatible + Detalles emerge/
  Auditoría y seguridad/Estado/Tamaño + Descargar/Abrir terminal
  + consola `emerge --sync`. Sin «v1.5.0» fijo. PRÓXIMAMENTE rojo
  bajo el nombre, en Descargar y en tiles (salvo ARM64 con ABI
  real) con motivo exacto: Pentoo no publica rootfs ARM64 oficial
  estable. Progreso a 0 sin fingir descarga.
- **094 Terminal Distribución openSUSE**: hero openSUSE
  «Sistema estable y potente con YaST» + Edición Tumbleweed/
  Paquetes Zypper/ARM64 Compatible + Detalles zypper·RPM/YaST/
  Estado/Tamaño + Descargar/Abrir terminal + consola
  `zypper refresh`. PRÓXIMAMENTE rojo con motivo exacto: rootfs
  aarch64 sin peso verificable en la comprobación. Progreso a 0.
- **095 Terminal Distribución Void**: hero Void Linux
  «Ligera y rápida, sin systemd» + Init runit/Paquetes XBPS/
  ARM64 Compatible + Detalles xbps-install/glibc·musl/Estado/
  Tamaño real + Descargar/Abrir terminal + consola
  `xbps-install -Su`. Descarga el rootfs aarch64 verificado
  (45.789.416 bytes) con progreso 0–100 sincronizado (bytes,
  velocidad), reanudable con parcial conservado; tar.xz
  verificado por cabecera, sin fingir instalado ni login
  (PRÓXIMAMENTE rojo: lanzador proot sin verificar). ACTIVO solo
  descargada/instalada + seleccionada.
- **096 Terminal Distribución Gentoo**: hero Gentoo
  «Compilada desde código fuente, a tu medida» + Sistema Portage/
  Paquetes emerge/ARM64 Compatible + Detalles emerge·Portage/
  USE flags/Estado/Tamaño real + Descargar/Abrir terminal +
  consola `emerge --sync`. Descarga el stage3 arm64 verificado
  (259.234.400 bytes) con progreso 0–100 sincronizado,
  reanudable; tar.xz verificado, login PRÓXIMAMENTE rojo
  (proot sin verificar).

Verificación local: 36/36 assets 240×240 referenciados existen,
referencias 093–096 presentes, capturas 113–116 mapeadas,
`comparar.py` compila y `capturar.sh` sintaxis OK. Honesto: clase
E esperada, no 1:1 ni perfecto.
Siguiente pantalla del bucle: 097 Manjaro.

## Entrega (cierre 2026-12-20)
Push main 61a52dd (incluye informe v1.7.5 cerrado), CI verde
50619489336 (pruebas CVE 29 s, compilar 2m6s y emulador ADB
33m5s), capturas 113–116 limpias (113 revisada visualmente, sin
diálogo del emulador). Firmada Termux CN=Dujani v3 (certificado
49348fd3…fc8a), 99.973.515 bytes, SHA-256
70712f6046e17ced66e4df238750020aacf9566e8ec392bbf637c1cc429e4cb0.
APK your_files/FreeLLMAPI v1.7.6 Alfa.apk + captura real 093.
Instalable encima de v1.7.5 deteniendo servidor 3001. Sin
release/instalar/Shizuku. Snapshot v1.7.6-snapshot-local.tgz.
SSIM/PSNR/DeltaE (strict no, pad; captura 976×2192): 093
0,3138/11,94/25,33 (ref 1008×2240) · 094 0,2954/11,93/26,72
(ref 1008×2128) · 095 0,3114/12,27/24,68 (ref 1008×2128) · 096
0,3113/11,93/25,62 (ref 1008×2128). Clase E, no 1:1.
