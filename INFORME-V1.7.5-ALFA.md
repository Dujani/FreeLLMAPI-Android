# FreeLLMAPI v1.7.5 Alfa — clonación 089–092

1.7.5-Alfa, versionCode 177, instalable encima de v1.7.4 deteniendo
antes el servidor del puerto 3001. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono (ADB solo emulador CI).

32 assets recortados de las referencias 089–092 (240×240, hoja
`contacto-089-092-assets.png`, verificada visualmente: hero,
descargar y 6 tiles por pantalla, sin etiquetas ni textos fijos
del generador), referencias 089–092 en `ci/referencias/` y
capturas CI 109–112 + mapeo en `ci/tools/comparar.py` /
`ci/tools/capturar.sh`. Organización tal cual imagen sobre el
módulo real existente, conservado debajo íntegro (opción 2 de la
skill, honesto: no reconstrucción desde cero ni 1:1): hero con
chips Mínima/Normal/Completa + tarjeta de descarga con
Pausar/Cancelar + Iniciar + Abrir terminal + rejilla 3×2 exacta +
consola con estado real. Atrás ventana por ventana a Terminal,
pantalla completa. Entradas: celdas Alpine/NetHunter/BlackArch/
BackBox de Distribución y claves
`terminal:alpine|nethunter|blackarch|backbox`. También sube el
informe v1.7.4 cerrado con su entrega.

- **089 Terminal Distribución Alpine**: hero Alpine Linux
  «Ligera, segura y rápida» + chips + descarga + Iniciar Alpine +
  Abrir terminal + Paquetes/Repositorios/Actualizar/Archivos/Red/
  Ajustes + consola `apk update` con estado real. Sin «68 % /
  v2.4.1 / OK» fijos: Mínima descarga el minirootfs ARM64
  verificado (3.947.906 bytes) con progreso 0–100 sincronizado
  (bytes, velocidad), reanudable, Pausar conserva el parcial y
  Cancelar lo borra si no hay descarga en curso; extracción
  tar.gz real; ACTIVO solo descargada/instalada + seleccionada.
  PRÓXIMAMENTE rojo: Normal/Completa (paquetes tras el primer
  login, peso no fijable), login/ejecución (lanzador proot sin
  verificar) y tiles Paquetes/Repositorios/Actualizar/Archivos/
  Red con ese motivo; Ajustes abre Ajustes reales.
- **090 Terminal Distribución NetHunter**: hero Kali NetHunter
  «Auditoría móvil completa» + chips + descarga + Iniciar
  NetHunter + Abrir terminal + Herramientas/Wi-Fi/HID/Red/
  Paquetes/Ajustes + consola con estado real. Sin «42 % / 1,8 GB»
  fijos: tamaños orientativos marcados. PRÓXIMAMENTE rojo bajo el
  nombre, en cada nivel/descarga/Iniciar y en tiles (salvo
  Ajustes real) con motivo exacto: NetHunter Rootless depende de
  su app y rootfs no verificado dentro de FreeLLMAPI. Progreso a
  0 sin fingir descarga.
- **091 Terminal Distribución BlackArch**: hero BlackArch
  «Arsenal de auditoría sobre Arch» + chips + descarga + Iniciar
  BlackArch + Abrir terminal + Herramientas/Paquetes/
  Repositorios/Actualizar/Archivos/Ajustes + consola
  `pacman -Syu` con estado real. Sin «85 % / ISO x86_64» fijos.
  PRÓXIMAMENTE rojo con motivo exacto: BlackArch no publica
  rootfs ARM64 oficial. Progreso a 0 sin fingir descarga.
- **092 Terminal Distribución BackBox**: hero BackBox «Pruebas de
  penetración listas» + chips + descarga + Iniciar BackBox +
  Abrir terminal + Herramientas/Paquetes/Repositorios/Actualizar/
  Archivos/Ajustes + consola `apt update` con estado real. Sin
  «27 % / OK» fijos. PRÓXIMAMENTE rojo con motivo exacto: BackBox
  no publica rootfs ARM64 oficial. Progreso a 0 sin fingir
  descarga.

Verificación local: 32/32 assets 240×240 referenciados existen,
referencias 089–092 presentes, capturas 109–112 mapeadas,
`comparar.py` compila y `capturar.sh` sintaxis OK. Honesto: clase
E esperada, no 1:1 ni perfecto.
Siguiente pantalla del bucle: 093 Pentoo.

## Entrega (cierre 2026-12-20)
Push main 7528604 (incluye informe v1.7.4 cerrado, ya idéntico en
repo) + b0fc76c (chips de nivel en una línea y Pausar sin emoji,
tras ver la captura 109), CI verde 50614724152 (pruebas CVE,
compilar y emulador ADB), capturas 109–112 limpias. Firmada
Termux CN=Dujani v3 (certificado 49348fd3…fc8a), 97.730.981
bytes, SHA-256
76e5ac2bfc5e325301c78bac1eef511395bf2b163b8eaaad1ff82cd6fe277d7e.
APK your_files/FreeLLMAPI v1.7.5 Alfa.apk + captura real 089.
Instalable encima de v1.7.4 deteniendo servidor 3001. Sin
release/instalar/Shizuku. Snapshot v1.7.5-snapshot-local.tgz.
SSIM/PSNR/DeltaE (strict no, pad; captura 976×2192): 089
0,2959/11,77/26,52 (ref 1008×2128) · 090 0,3092/11,60/27,23
(ref 1008×2240) · 091 0,3105/11,39/27,53 (ref 1024×2304) · 092
0,2979/11,71/26,64 (ref 1008×2128). Clase E, no 1:1.
