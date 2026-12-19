# FreeLLMAPI v1.4.5 Alfa — agente accesibilidad, captura y pruebas internas

Fecha: 2026-12-19. Base v1.4.4 (vc146). Nueva **1.4.5-Alfa, versionCode 147**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `eb12c78`.
CI verde **`50527203633`** (pruebas-cve, compilar, emulador-adb con 44 capturas;
SSIM medio 0,3429, mín 0,2949, máx 0,4232 sobre 40 referencias — clase
aproximada, no 1:1).
APK firmada en Termux sin leer ni mostrar la contraseña (apksigner v3,
certificado `49348fd3…fc8a`): **42.316.606 bytes**, SHA-256
`bd923143ed4657ebdc6c1694ff2453043e019d581801ae87dcd758f36ac2dd5b`.
Sin release, sin instalar, sin Shizuku, sin ADB al RedMagic.

## Icono verificado en cajón del emulador

Captura 41-Cajon: FreeLLMAPI aparece con el Icono 4 completo (escudo/
cerebro cian) en el cajón. El fondo adaptativo transparente lo renderiza
el launcher del emulador como cuadrado oscuro tras el escudo; el diseño
no se recorta. En el RedMagic puede verse distinto según launcher.

## Agente: accesibilidad, captura, pruebas

- **Accesibilidad** (`AgenteAccesibilidad`): servicio declarado con
  configuración y descripción; solo actúa si Dujani lo activa en Ajustes
  → Accesibilidad. Lee textos de la ventana activa de cualquier app,
  pulsa por texto y acciones atrás/inicio. Sin root, Android limita
  contraseñas, huella, pagos y datos privados: dicho en pantalla.
- **Captura** (`CapturaService`, MediaProjection): consentimiento de
  Android en cada sesión, PNG real en files/capturas-agente con ruta y
  bytes. OCR y visión IA de la captura: PRÓXIMAMENTE rojo con motivo
  (falta motor OCR / envío multimodal verificado). Shizuku/ADB del
  agente: PRÓXIMAMENTE rojo (sin SDK en la APK); se detecta si Shizuku
  está instalado.
- **Pruebas internas**: micrófono real (permiso + 1 s AudioRecord, RMS y
  pico), cámara/sensores (lista real), estado de permisos/superposición/
  accesibilidad/Shizuku.

Pendiente comprobación Dujani en RedMagic: instalar encima de v1.4.4
(detener servidor 3001 antes), activar accesibilidad del agente, leer
ventana activa, capturar pantalla con consentimiento, probar micrófono.

Siguiente fase: v1.4.6 diseño futurista realista 3D con tokens medidos
de las imágenes ejemplo y Filament PBR editable.
