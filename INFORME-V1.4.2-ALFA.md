# FreeLLMAPI v1.4.2 Alfa — código menor y muerto

Fecha: 2026-12-19. Base v1.4.1 (vc143). Nueva **1.4.2-Alfa, versionCode 144**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `ef5c83c`.
CI verde **`50524248755`** (pruebas-cve, compilar, emulador-adb con 40 capturas).
APK firmada en Termux sin leer ni mostrar la contraseña (apksigner v3,
certificado `49348fd3…fc8a`): **41.836.590 bytes**, SHA-256
`84f0f951041658161fe26655f1e19d9de3683dd0afb9a7e153b04f2ff83e1b1d`.
Sin release, sin instalar, sin Shizuku, sin ADB al RedMagic.
Con esto cierra el plan de repetidos (v1.3.8–v1.4.2).

## Muerto verificado y retirado

- **`TermuxSesiones.java` entera: 454 líneas**, 0 referencias fuera de la
  propia clase (grep en src/manifiesto/res/docs), duplicaba la consola viva.
- Métodos muertos directos (1 sola aparición, la definición): Api.perfiles,
  Api.modelosV1, MainActivity.versionApp/filaAcceso/estadoVpn/
  dialogoAccesoRapido, Motor3D.lineal, Tema.fondoPantalla/colorTexto,
  Terminal.navegacion.
- Muertos transitivos tras lo anterior: Terminal.botonNav (solo lo usaba
  navegacion), MainActivity.estadoPaquetes (solo estadoVpn),
  TermuxInterno.crearSesion (solo TermuxSesiones).
- Total: 596 líneas retiradas (454 + 142), 30 → 29 archivos Java.
  El ajuste visible «Fondo de pantalla» y su clave se conservan; solo se
  quitó el método Tema.fondoPantalla() que nadie llamaba.

## Constantes centralizadas

- **Puerto 3001**: única definición `Red.PUERTO_MOTOR`, con
  `Red.HOST_MOTOR`, `Red.BASE_MOTOR` y `Red.ENDPOINT_V1`. Literales
  `127.0.0.1:3001`/`http://127.0.0.1:3001/v1` en código: 35 → 0
  (quedan solo en comentarios y el NOTIF_ID=3001 de MotorService, que es
  un id de notificación, no el puerto).
- **Claves de preferencias**: 56 constantes `Prefs.K_*` (53 claves +
  pkgsTor/Tailscale/Vpn + prefijo distro_). 151 usos migrados; literales
  en llamadas Prefs.*: 151 → 0. Los valores de las claves no cambian, así
  que los datos ya guardados se siguen leyendo igual.

Sin opciones visibles tocadas ni funciones quitadas.

Pendiente comprobación Dujani en RedMagic: detener servidor (puerto 3001)
antes de instalar encima de v1.4.1; arranque, Inicio/Ajustes con endpoint,
Terminal y temas con tus ajustes guardados intactos.

Siguientes fases autorizadas: v1.4.3 agente de pantalla + mapeo forense
completo con IA seleccionable, v1.4.4 editor de diseño/export-import/
aplicar en vivo, v1.4.5 agente accesibilidad/captura/pruebas internas.
