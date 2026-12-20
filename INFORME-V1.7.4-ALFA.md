# FreeLLMAPI v1.7.4 Alfa — clonación 085–088

1.7.4-Alfa, versionCode 176, instalable encima de v1.7.3 deteniendo
antes el servidor del puerto 3001. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono (ADB solo emulador CI).

32 assets recortados de las referencias 085–088 (240×240, hoja
`contacto-085-088-assets.png`, verificada visualmente: iconos por
pantalla, sin etiquetas ni textos fijos del generador), referencias
085–088 en `ci/referencias/` y capturas CI 105–108 + mapeo en
`ci/tools/comparar.py` / `ci/tools/capturar.sh`. Organización tal
cual imagen sobre el módulo real existente, conservado debajo
íntegro (opción 2 de la skill, honesto: no reconstrucción desde
cero ni 1:1). Atrás ventana por ventana a Terminal, pantalla
completa. Entradas: celdas Debian/Ubuntu/Arch/Fedora de
Distribución y claves `terminal:debian|ubuntu|arch|fedora`.
También sube el informe v1.7.3 cerrado con su entrega.

- **085 Terminal Distribución Debian**: hero Debian + Estado /
  Compatibilidad / Terminal Linux + Descargar Debian
  (Mínima/Normal/Completa) + progreso + Descargar/Cancelar exactos
  sobre Distribución real conservada debajo. Sin «v2.4.1» fijo:
  estado, arquitectura y bytes reales; Mínima descarga el rootfs
  ARM64 verificado (94.956.700 bytes) con progreso 0–100
  sincronizado (bytes, velocidad), reanudable, parcial conservado
  y Cancelar real; ACTIVO solo descargada + seleccionada.
  PRÓXIMAMENTE rojo: Normal/Completa (paquetes tras el primer
  login, peso no fijable) y login/ejecución (lanzador proot sin
  verificar).
- **086 Terminal Distribución Ubuntu**: hero Ubuntu + Estado /
  Compatibilidad / Terminal Linux + Descargar Ubuntu
  (Mínima/Normal/Completa) + progreso + Descargar/Cancelar exactos
  sobre Distribución real conservada debajo. Sin «~1,2 GB /
  5–10 min» fijos: Mínima descarga ubuntu-base ARM64 verificado
  (29.865.086 bytes) con progreso 0–100 sincronizado y
  extracción tar.gz real; ACTIVO solo descargada + seleccionada.
  PRÓXIMAMENTE rojo: Normal/Completa y login (proot).
- **087 Terminal Distribución Arch**: hero Arch Linux + Estado /
  Compatibilidad / Terminal Linux + Descargar Arch
  (Mínima/Normal/Completa) + progreso + Descargar/Cancelar exactos
  sobre Distribución real conservada debajo. Sin tamaños fijos del
  generador: Mínima descarga ArchLinuxARM aarch64 verificado
  (829.367.415 bytes) con progreso 0–100 sincronizado,
  reanudable y Cancelar real; ACTIVO solo descargada +
  seleccionada. PRÓXIMAMENTE rojo: Normal/Completa y login
  (proot).
- **088 Terminal Distribución Fedora**: hero Fedora + Estado /
  Compatibilidad / Terminal Linux + Descargar Fedora
  (Mínima/Normal/Completa) + progreso + Descargar/Cancelar exactos
  sobre Distribución real conservada debajo. Sin «v41» fijo:
  arquitectura y estado reales, tamaños orientativos marcados.
  PRÓXIMAMENTE rojo bajo el nombre y en cada nivel/descarga con
  motivo exacto: Fedora Container Base ARM64 cambia de nombre por
  versión y no se verificó una URL estable. Progreso a 0 sin
  fingir descarga.

Verificación local: 32/32 assets 240×240 referenciados existen,
referencias 085–088 presentes, capturas 105–108 mapeadas,
`comparar.py` compila y `capturar.sh` sintaxis OK. Honesto: clase
E esperada, no 1:1 ni perfecto.
Siguiente pantalla del bucle: 089 Alpine.
