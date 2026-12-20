# FreeLLMAPI v1.7.8 Alfa — clonación 101–104

1.7.8-Alfa, versionCode 180, instalable encima de v1.7.7 deteniendo
antes el servidor del puerto 3001. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono (ADB solo emulador CI,
nunca emulator-5554).

16 assets recortados de las referencias 101–104 (240×240, hoja
`contacto-101-104-assets.png`, verificada visualmente sin etiquetas;
el hero 103 se recortó de nuevo para que no entrara texto),
referencias 101–104 en `ci/referencias/` y capturas CI 121–124 +
mapeo en `ci/tools/comparar.py` / `ci/tools/capturar.sh`.
Organización tal cual imagen sobre el módulo real existente,
conservado debajo (opción 2 de la skill, honesto: no
reconstrucción desde cero ni 1:1). Cada constructor sirve para el
diálogo real y para su pantalla `dialogo:<clave>` de captura CI,
como el 100. Atrás ventana por ventana, pantalla completa.

- **101 Diálogos Ordenar catálogo local**: cabecera + Nombre A-Z /
  Tamaño / Compatibilidad / Fecha de descarga con radio +
  Cancelar/Aplicar. Todo real: Nombre A-Z ordena el catálogo local;
  Tamaño alterna menor/mayor al tocar otra vez; Compatibilidad
  cicla el mínimo Recomendados 100/90/80/60/50 %; Fecha de
  descarga ordena por la fecha real guardada al instalar cada
  modelo (nuevo campo `fecha`) con el conteo real de descargados.
  Sustituye el diálogo de lista anterior en IA local.
- **102 Diálogos Cambiar modelo Chat**: cabecera + Modelo actual
  real + Automático RECOMENDADO / SmolLM2 / Qwen3 / Modelo local +
  Cancelar/Aceptar. Automático y Aceptar reales; SmolLM2/Qwen3 con
  PRÓXIMAMENTE rojo y motivo exacto (sin runtime llama.cpp ARM64);
  Modelo local lleva a IA local. Debajo de la imagen se conservan
  Fusión y los modelos reales del motor (hasta 20 activos),
  seleccionables. Sustituye el diálogo de lista anterior en Chat.
- **103 Diálogos Confirmar detener servidor**: hero servidor con
  aviso + «¿Detener el servidor?» + conexiones del puerto real
  3001 + estado real + Cancelar/Detener servidor en rojo. Detener
  es real; si ya está detenido lo dice con su estado. Sustituye la
  confirmación anterior de Inicio.
- **104 Diálogos Compartir endpoint**: cabecera + migas + QR real
  generado con ZXing core 3.5.3 (Apache-2.0, dependencia nueva
  declarada en NOTICES) del endpoint real
  `http://127.0.0.1:3001/v1` + URL real pulsable para copiar +
  Copiar/Compartir/Cerrar reales (portapapeles e Intent de
  compartir) + pie con estado real del servidor. Si hay IP de red
  local real se muestra también su URL. Entrada nueva «Compartir
  endpoint» en el detalle del servidor de Inicio.

Verificación local: 16/16 assets 240×240, referencias 101–104
presentes, capturas 121–124 mapeadas, `comparar.py` compila y
`capturar.sh` sintaxis OK. Honesto: clase E esperada, no 1:1 ni
perfecto. Siguiente pantalla del bucle: 105 Puerto ocupado.

## Entrega (cierre 2026-12-20)
Push main c8cd923 (incluye informe v1.7.7 cerrado), CI verde
50628639640 (pruebas CVE, compilar y emulador ADB), capturas
121–124 limpias (121 y 124 revisadas visualmente, QR real visible,
sin diálogo del emulador). Firmada Termux CN=Dujani v3
(certificado 49348fd3…fc8a, contraseña no leída ni mostrada),
102.973.862 bytes, SHA-256
c3a60ecbcd918528946d7a3adecad4c3e95d99d193c2df2b027250383bd3d697.
APK your_files/FreeLLMAPI v1.7.8 Alfa.apk + captura real 101.
Instalable encima de v1.7.7 deteniendo servidor 3001. Sin
release/instalar/Shizuku. Snapshot v1.7.8-snapshot-local.tgz
SHA-256 7723e22c…01931.
SSIM/PSNR/DeltaE (strict, pad, crop_ref 64; captura 976×2192):
101 0,3339/12,15/22,82 · 102 0,3366/12,81/21,55 ·
103 0,3527/13,25/19,41 · 104 0,2697/8,62/34,26 (el QR real
blanco domina la diferencia frente al QR de ejemplo). Clase E,
no 1:1.
