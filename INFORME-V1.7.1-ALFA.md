# FreeLLMAPI v1.7.1 Alfa — clonación 073–076 (implementación local)

1.7.1-Alfa, versionCode 173, instalable encima de v1.7.0 deteniendo
antes el servidor del puerto 3001 (cuando se entregue). Snapshot local
`v1.7.1-snapshot-local.tgz` (huella en el informe de entrega).
Sin release, sin instalar en el RedMagic, sin Shizuku ni ADB a su
teléfono (ADB solo emulador CI cuando se entregue).

## Entrega pendiente

Implementación local sin compilar todavía: falta push a main, CI verde
con capturas de emulador (93–96, nunca emulator-5554), tabla honesta
SSIM/PSNR/DeltaE, firma en Termux sin leer/mostrar contraseña y APK
en your_files instalable encima deteniendo el servidor 3001. Sin
artefactos, capturas CI, métricas, firma ni APK inventados. Siguiente
pantalla del bucle: 077.

## Implementado localmente (sin compilar todavía)

23 assets recortados de las referencias 073–076 (240×240, hoja
`contacto-073-076-assets.png`, verificada visualmente: iconos por
pantalla, sin etiquetas ni textos fijos del generador), referencias
073–076 en `ci/referencias/` y capturas CI 93–96 + mapeo en
`ci/tools/comparar.py` / `ci/tools/capturar.sh` (con `dismiss_anr`
conservado). Organización exacta de cada imagen sobre el módulo real
existente, conservado debajo íntegro. Atrás ventana por ventana a
Ecosistema iOS (073) y a Terminal (074–076), pantalla completa.
Entradas: tile y módulo Firma de apps de Ecosistema iOS (063) e
iPhone/iOS, tiles Estilo/API/Boot de Terminal (018), y claves
`auditoria:FirmaAppsIos`, `terminal:estilo`, `terminal:api` y
`terminal:boot`.

- **073 Firma de apps**: 5 filas + estado + Verificar ahora exactos
  sobre el analizador IPA real conservado debajo. Sin «iOS 17 ·
  Xcode 15» fijos: certificado, perfil, entitlements y caducidad
  (ExpirationDate si consta) se leen del IPA elegido; sin archivo no
  se afirma identidad ni vigencia. Firmar/re-firmar no conectado,
  dicho en el módulo de abajo; verificar sí es real.
- **074 Terminal Estilo**: vista previa real (Android/ABI, shell real
  bash interno o /system/bin/sh, versión real, tema y fuente reales
  con sus colores) + Colores/Fuentes/Fondo/Cursor/Tamaño de texto
  exactos sobre el selector real de TermuxEstilo conservado debajo.
  Colores, Fuentes y Tamaño (9–24 sp) reales.
  PRÓXIMAMENTE rojo: Fondo (imagen/transparencia no conectadas) y
  Cursor (forma/parpadeo no conectados).
- **075 Terminal API**: Endpoint local/Puerto/Clave API/Estado/
  Iniciar-Detener/Registros + Copiar endpoint exactos sobre el
  servidor real y la API interna termux-* conservados debajo. Sin
  «127.0.0.1:8080 / Activo / 128» fijos: endpoint y puerto reales del
  motor (3001), estado real, iniciar/detener reales y copiar real.
  PRÓXIMAMENTE rojo: cambiar el Puerto (fijo en el motor).
- **076 Terminal Boot**: Inicio automático/Sesión/Servicios/Retraso/
  Notificación + Probar arranque exactos sobre el Boot real
  conservado debajo (scripts y boot.log reales). Inicio automático,
  Servicios (API interna) y Probar arranque reales.
  PRÓXIMAMENTE rojo: Sesión al inicio, Retraso de arranque y
  Notificación de fin (no conectados; se dice qué sí existe).

Verificación local sin compilar: 23/23 assets de 073–076 referenciados
existen a 240×240 (49/49 con 069–072), referencias 073–076 presentes,
capturas 93–96 mapeadas a 073–076, `comparar.py` compila
(`py_compile`), `capturar.sh` sintaxis OK (`bash -n`), balance de
llaves exacto en Auditoria.java y Terminal.java (lexer con
cadenas/comentarios). Honesto: sin captura CI no hay SSIM/PSNR/DeltaE;
no se declara 1:1 ni perfecto; organización tal cual imagen sobre
módulo real conservado debajo (opción 2 de la skill), clase E
esperada.
