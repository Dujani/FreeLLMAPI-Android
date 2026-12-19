# FreeLLMAPI v1.4.0 Alfa — etiquetas PRÓXIMAMENTE falsas (solo texto)

Fecha: 2026-12-19. Base v1.3.9 (vc141). Nueva **1.4.0-Alfa, versionCode 142**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `375655e` +
`cf3bd7e` (corrección de compilación del aviso CVE). CI verde
**`50521821977`** (pruebas-cve, compilar, emulador-adb con capturas).
APK firmada en Termux sin leer ni mostrar la contraseña (apksigner v3,
certificado `49348fd3…fc8a`): **41.848.878 bytes**, SHA-256
`aba974d53e3dc765bd0a009b15de87729ff3466b1c5ed67698ade3b72ba5c583`.
Sin release, sin instalar, sin Shizuku, sin ADB al RedMagic.

## Solo se quitó el texto PRÓXIMAMENTE; función y apartado quedan

1. **Aviso GLOBAL CVE** (×30 pantallas de Auditoría): ya no lleva la leyenda
   roja; la tarjeta informativa queda igual.
2. **«Auditar dispositivo USB»** (Todo auditar) y **«Auditar este
   dispositivo»** (TODO AUDITAR): botones normales, auditan de verdad.
3. **Linux → Puertos abiertos** (abre Red, escaneo TCP real) y **Permisos**
   (parcial en texto): sin marca «prox».
4. **Textos desactualizados corregidos**: Web/API ya no dice «sin fuente CVE
   local» (dice GLOBAL CVE en Hallazgos); Terminal ya no dice «esta versión
   no incluye proot» (proot va en la APK para Termux/apt; lo que falta es el
   lanzador de rootfs de distros, y eso sigue PRÓXIMAMENTE con motivo).

## Lo que sigue PRÓXIMAMENTE y por qué (sin fingir)

De la auditoría de 169 controles: 78 parciales y 88 no existen conservan
leyenda roja con motivo exacto (ADB/Fastboot/sideload/MTP, 16 distros sin
lanzador rootfs, inferencia GGUF sin runtime llama.cpp, voz/dictado,
sandbox, etc.). No se quitó ninguna función ni apartado en esta fase.

Pendiente comprobación Dujani en RedMagic: detener servidor (puerto 3001)
antes de instalar encima de v1.3.9; Auditoría sin leyenda en el aviso CVE,
Todo auditar sin etiqueta, Linux Puertos/Permisos.

Siguientes fases autorizadas: v1.4.1 código de riesgo, v1.4.2 menor/muerto.
