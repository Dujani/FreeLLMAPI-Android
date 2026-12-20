# FreeLLMAPI v1.5.7 Alfa — clonación 017–020

1.5.7-Alfa, versionCode 159, instalable encima de v1.5.6 deteniendo antes el
servidor del puerto 3001. Firmada en Termux (CN=Dujani, certificado
49348fd3…fc8a), 56.751.343 bytes, SHA-256
8272137585505ab92971f9c5b9ba8ebc6ffa09b1adff37739c68a00f60016c45.
Push main 5d7ddd0, CI verde 50561405765. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono. Continuidad sin pedir permiso
autorizada por Dujani.

## Reconstruido pantalla por pantalla (bucle 1:1)

- **017 Auditoría**: rejilla 3×5 exacta de la imagen con assets recortados
  y tarjeta ancha FreeLLMAPI con estado real del motor; módulos reales
  vía `abrirSeccion`. Windows (AD·Credenciales) PRÓXIMAMENTE rojo: no
  existe módulo propio, solo el analizador PE que cubre EXE. Depuración
  USB/inalámbrica/Conexión USB universal abren su módulo real conservando
  el PRÓXIMAMENTE parcial anterior. Buscador y rejilla anterior debajo.
- **018 Terminal**: rejilla de módulos sustituida por tiles 3×2 con
  assets y subtítulos de la imagen (Estilo/API/Boot/Tasker/Float/Widget),
  acciones directas reales reutilizadas. Consola directa, Distribución y
  Termux interno intactos; sin Sesiones/Paquetes/Repositorios ni campo
  de comando.
- **019 Agente de pantalla**: rejilla 3×3 alta solo nombre
  (Accesibilidad/Captura/Visión OCR/Shizuku/ADB/Pruebas/Micrófono/
  Cámara/Sensores); reales salvo Visión OCR, Shizuku y ADB con
  PRÓXIMAMENTE rojo. Resto conservado debajo.
- **020 Editor de diseño**: rejilla 3×3 alta (Colores/Tipografía/Relieve/
  Bordes/Iconos/Fondo/Barra inferior/Vista previa/Guardar diseño);
  reales salvo Iconos PRÓXIMAMENTE rojo. Ámbito, vista previa, 3D,
  tokens y JSON conservados.
- 40 assets recortados exactos; referencias 017–020 en el comparador.
  La referencia 018 es 1088×2320, por eso su métrica no es strict.

## Métricas CI 50561405765

| Pantalla | SSIM | PSNR | DeltaE | strict |
|---|---|---|---|---|
| 017 Auditoría | 0,3298 | 12,71 | 22,10 | sí |
| 018 Terminal | 0,3543 | 12,83 | 21,34 | no (ref. 1088×2320) |
| 019 Agente de pantalla | 0,3737 | 12,76 | 21,06 | sí |
| 020 Editor de diseño | 0,4190 | 13,62 | 18,08 | sí |

Honesto: clase E aproximada, no 1:1. En la captura real de Auditoría los
tiles quedan más altos que la referencia y PRÓXIMAMENTE recorta el
subtítulo en Windows/USB; cabecera doble desplaza el contenido. Captura
en `workspace/your_files/FreeLLMAPI v1.5.7 Auditoria captura real CI
emulador.png`; APK en `workspace/your_files/FreeLLMAPI v1.5.7 Alfa.apk`.

## Pendiente

Comprobación de Dujani en su RedMagic (detener servidor 3001 antes de
instalar encima). Siguiente del bucle: 021 Multimedia Imagen en adelante,
continuidad automática sin pedir permiso.
