# FreeLLMAPI v1.4.1 Alfa — código de riesgo fusionado, sin cambio visible

Fecha: 2026-12-19. Base v1.4.0 (vc142). Nueva **1.4.1-Alfa, versionCode 143**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `180d773`.
CI verde **`50523202059`** (pruebas-cve, compilar, emulador-adb con 40 capturas).
APK firmada en Termux sin leer ni mostrar la contraseña (apksigner v3,
certificado `49348fd3…fc8a`): **41.852.974 bytes**, SHA-256
`c4923e0ab2f40cd3efe280c309f1af5fe70ea72fdab4172ccc0b22dd8bfb853b`.
Sin release, sin instalar, sin Shizuku, sin ADB al RedMagic.

## Fusión (conteos antes → después, medidos con grep sobre src/)

- **Descargas con progreso ×5 → 1**: Actualizador (APK), MainActivity
  (modelo IA local), Terminal (rootfs distro), TermuxEstilo (colores/fuentes)
  y TermuxInterno (bootstrap) usan ahora `Red.descargarAArchivo/descargarBytes`.
  Cada una conserva timeouts, User-Agent, mensajes de error, cancelación,
  ritmo de aviso (150 ms donde lo había) y su forma de pintar 0–100; el 100
  sigue poniéndolo cada llamante tras verificar (tamaño/SHA-256/registro).
- **HTTP texto/JSON ×3 → 1** (+CVE): Actualizador (GitHub), Api.peticion y
  Auditoria.peticionWeb abren con `Red.abrir` y leen con
  `Red.leerTexto/leerLineas`; también CveSync.http. User-Agent de cada
  cliente conservado (Android/Auditoria/GlobalCVE).
- **Ping motor ×3 → 1**: Api.motorActivo, MotorService.puertoYaResponde y
  vigilarSalud usan `Red.pingMotor(timeout)` con sus timeouts (1500/1200/1500).
- **Diálogos inline ×23 → 1**: todos pasan por `Ui.dialogo(ctx)` con el
  estilo DialogoFuturista; el único que no lo llevaba (desinstalar Termux
  interno) conserva el estilo por defecto con `Ui.dialogo(ctx, false)`.
- `openConnection()` en el código: 11 sitios → 1 (solo en Red.java).
  `new AlertDialog.Builder` fuera de Ui.java: 23 → 0.

Sin opciones visibles tocadas, sin funciones quitadas. Compilación local en
Termux OK excluyendo lintVital (falla del entorno Termux con SDK 37, no del
código); la CI compila completo con lint.

Pendiente comprobación Dujani en RedMagic: detener servidor (puerto 3001)
antes de instalar encima de v1.4.0; iniciar/detener motor, probar /api/ping,
una descarga con progreso (actualización o IA local o bootstrap) y un
diálogo cualquiera, sin diferencia visible frente a v1.4.0.

Siguientes fases autorizadas: v1.4.2 menor/muerto; después agente de
pantalla y mapeo forense completo con editor de diseño (v1.4.3+).
