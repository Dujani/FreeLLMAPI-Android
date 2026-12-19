# FreeLLMAPI v1.4.4 Alfa — editor de diseño completo e icono principal

Fecha: 2026-12-19. Base v1.4.3 (vc145). Nueva **1.4.4-Alfa, versionCode 146**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `f6e8aa5`.
CI verde **`50526167563`** (pruebas-cve, compilar, emulador-adb con 43 capturas,
incluidas 39-Agente-pantalla y 40-Editor-diseno revisadas).
APK firmada en Termux sin leer ni mostrar la contraseña (apksigner v3,
certificado `49348fd3…fc8a`): **42.300.166 bytes**, SHA-256
`7bf010476b2d9664c7d0e9b6b23dda62c3f08df4785facdbe26f7b0646e64550`.
Sin release, sin instalar, sin Shizuku, sin ADB al RedMagic.

## Editor de diseño (Más → Editor de diseño)

- 27 tokens editables sin límites (colores, radio/esquinas, tipografía,
  densidad, relieve, barra, fondo, rellenos/márgenes, botones, grosor de
  borde) en ámbito **global o cualquier apartado mapeado (53/53)**:
  rutas, módulos de Auditoría, modos/subapartados de Terminal y
  Multimedia, motores y sistema. Los módulos/modos aplican su diseño al
  abrirse sobre el de su ruta y el global.
- Guardar aplica en vivo (reconstruye la interfaz); vista previa con
  tarjeta/botones/chip; quitar sobrescritura por token; restablecer
  ámbito o todo.
- Exportar diseño completo a JSON (copiar/compartir), importar pegando
  JSON o desde archivo, con conteo de tokens sobrescritos. Formato
  `freellmapi-diseno-v1` con tokens, valores vigentes y overrides.

## Icono principal Icono 4

Escudo/cerebro elegido por Dujani, fondo retirado (transparente,
interior del escudo conservado, diseño completo sin recorte), adaptive
icon (fondo transparente + foreground en zona segura) y legacy
mdpi–xxxhdpi + round. Manifiesto con icon/roundIcon.
La captura 41-Launcher del emulador muestra el escritorio sin la app en
la pantalla principal, así que el icono en cajón queda por verificar en
la siguiente CI (captura de cajón) y en su RedMagic; no se declara
verificado en launcher sin esa evidencia.

Pendiente comprobación Dujani en RedMagic: instalar encima de v1.4.3
(detener servidor 3001 antes), icono en escritorio/cajón completo sin
fondo, Editor: cambiar un color global y uno por apartado, exportar e
importar el JSON, restablecer.

Siguientes fases: v1.4.5 agente accesibilidad/captura/pruebas internas;
después diseños futuristas con mapa/tokens en toda la app (3 columnas
donde aplique, SSIM medido, sin declarar 1:1 sin evidencia).
