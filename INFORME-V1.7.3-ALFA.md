# FreeLLMAPI v1.7.3 Alfa — clonación 081–084

1.7.3-Alfa, versionCode 175, instalable encima de v1.7.2 deteniendo
antes el servidor del puerto 3001. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono (ADB solo emulador CI).

33 assets recortados de las referencias 081–084 (240×240, hoja
`contacto-081-084-assets.png`, verificada visualmente: iconos por
pantalla, sin etiquetas ni textos fijos del generador), referencias
081–084 en `ci/referencias/` y capturas CI 101–104 + mapeo en
`ci/tools/comparar.py` / `ci/tools/capturar.sh`. Organización tal
cual imagen sobre el módulo real existente, conservado debajo
íntegro (opción 2 de la skill, honesto: no reconstrucción desde
cero ni 1:1). Atrás ventana por ventana (081 a Estilo, 082–084 a
Terminal), pantalla completa. Entradas: fila Fuentes de Estilo
(074), celdas Termux/Kali/Parrot de Distribución y claves
`terminal:fuentes|termux|kali|parrot`.

- **081 Terminal Estilo Fuentes**: vista previa real + Tamaño de
  fuente (slider 10–22 sp) + Familias tipográficas (JetBrains Mono,
  Fira Code, Roboto Mono, Ubuntu Mono, Hack) + Aplicar/Restablecer
  exactos sobre el selector real conservado debajo. Sin «14 sp /
  5 fuentes» fijos: tamaño, fuente seleccionada y total del
  catálogo (27) reales; las 5 familias existen en el catálogo
  termux-styling y se descargan/aplican de verdad con progreso
  0–100 sincronizado (bytes y fase). Restablecer vuelve a la
  fuente predeterminada y 13 sp.
- **082 Terminal Distribución Termux**: hero Termux + Arquitectura /
  Paquetes / Shell + Descargar Termux (Mínima/Normal/Completa) +
  progreso + Descargar/Cancelar exactos sobre Termux interno real
  conservado debajo. Sin «v0.118 / ~28/85/320 MB» fijos: versión y
  bytes del bootstrap, arquitectura y shell reales; Mínima descarga
  e instala el bootstrap oficial con progreso 0–100 sincronizado
  (bytes, velocidad y fase); ACTIVO solo instalado + seleccionado.
  PRÓXIMAMENTE rojo: Normal y Completa (se forman con apt/pkg tras
  el bootstrap, peso no fijable antes).
- **083 Terminal Distribución Kali**: hero Kali Linux + Arquitectura /
  Base / Herramientas + Descargar Kali (Mínima/Normal/Completa) +
  progreso + Descargar/Cancelar exactos sobre Distribución real
  conservada debajo. Sin «v2.4.1 / ~220 MB / ~1,2 GB / ~3,8 GB»
  fijos: arquitectura real y tamaños orientativos ya existentes,
  marcados como orientativos. PRÓXIMAMENTE rojo bajo el nombre y en
  cada nivel/descarga con motivo exacto: Kali no publica rootfs
  ARM64 genérico estable; NetHunter es para su app/kernel y no se
  verificó aquí. Progreso a 0 sin fingir descarga.
- **084 Terminal Distribución Parrot**: hero Parrot OS + Arquitectura /
  Base / Privacidad y auditoría + Descargar Parrot
  (Mínima/Normal/Completa) + progreso + Descargar/Cancelar exactos
  sobre Distribución real conservada debajo. Sin «~1,2/2,8/6,5 GB»
  fijos: arquitectura real y tamaños orientativos marcados.
  PRÓXIMAMENTE rojo bajo el nombre y en cada nivel/descarga con
  motivo exacto: Parrot no publica rootfs ARM64 oficial estable
  verificable. Progreso a 0 sin fingir descarga.

Verificación local: 33/33 assets 240×240 referenciados existen,
referencias 081–084 presentes, capturas 101–104 mapeadas,
`comparar.py` compila y `capturar.sh` sintaxis OK. Honesto: clase E
esperada, no 1:1 ni perfecto.

## Entrega (pendiente de cierre)
Pendiente: compilación/firma en Termux, push a main, CI verde con
capturas 101–104, tabla SSIM/PSNR/DeltaE, APK firmada en your_files
con bytes/SHA-256 y captura real CI de 081.
Siguiente pantalla del bucle: 085.
