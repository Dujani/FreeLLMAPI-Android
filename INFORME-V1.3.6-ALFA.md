# FreeLLMAPI v1.3.6 Alfa — OMEGA 300 universal 39+9 + Motor 3D

Fecha: 2026-12-19. Desde v1.3.5 Alfa. Sin release, sin instalar en el
RedMagic, sin Shizuku, sin ADB a `emulator-5554`. Capturas solo en el
emulador de GitHub Actions (pixel_6, 1008×2240).

## Entrega

- APK: `workspace/your_files/FreeLLMAPI v1.3.6 Alfa.apk`
- Tamaño: 41.836.590 bytes. SHA-256:
  `5a984fc31e6132cb042ebf75d7f89c18ef318325d06d68b2fc6a9bea5d6dc9cb`
- versionCode 138, versionName 1.3.6-Alfa, instalable encima de v1.3.5.
- Firmada en Termux con la clave de Dujani (contraseña no leída ni
  mostrada); apksigner v3 verifica, certificado SHA-256
  `49348fd38046f6b797230f5c2eddef4d2c17fa3ca99fde4c0d4eef80a7cffc8a`.
- Repo `Dujani/FreeLLMAPI-Android` main `b659cfa`; CI verde
  `50510885951` (compilar arm64 + emulador ADB).
- DEX verificado: 0 apariciones de «Más opciones de este apartado» y
  0 de «RECONSTRUIDA» (sin genéricos/numerados).
- Antes de instalar encima: **detener el servidor (puerto 3001)**.

## Alcance OMEGA 300

Inventario visual de las 48 imágenes (39 originales + 9 nuevas) en
`INVENTARIO-48-V1.3.6.md`, antes de tocar código. Las 9 nuevas mandan
donde duplican: Terminal, Analítica, Inicio, Modelos, Chat, Claves,
Multimedia, Agentes y Android Auditoría. La imagen de Más cancelada no
se usó; Más se reconstruyó según la referencia original 005 (título +
chip «8 módulos», Multimedia ancha, pares Agentes/Analítica,
Registros/Auditoría, Terminal/Ajustes, Temas ancha y el resto en
rejilla de 3 sin perder funciones). Orden de Auditoría según referencia
016. Tarjetas/botones/barra más saturados, nebula superior más fuerte,
cabeceras compactas y densidad mayor según el patrón medido de las 48.
Sin imagen como fondo ni overlay; datos reales o «—», nada inventado;
PRÓXIMAMENTE rojo donde no hay capacidad real.

## Motor 3D real

- **Filament 1.71.6 + gltfio 1.71.6** (Apache-2.0) dentro de la APK:
  `lib/arm64-v8a/libfilament-jni.so`, `libgltfio-jni.so` y modelo propio
  `assets/models/omega-core.glb` (112.428 bytes). Manifiesto en
  `omega300-manifest.json` y nota `MOTOR3D.md`; licencia en
  Licencias/NOTICES.
- Por qué no SceneView: su API 4.x es Kotlin + Compose/AndroidX y pide
  compileSdk 37; la app es Java Views sin ese stack. Filament es el
  motor que SceneView usa por debajo, con API Java oficial. Filament
  1.82 también exigiría compileSdk 37, por eso 1.71.6 (compatible con
  compileSdk 36, alineado 16 KB).
- Uso real, no solo dependencia: tarjeta «Núcleo FreeLLMAPI · 3D» en
  Inicio y escudo 3D en la cabecera de Auditoría, con escena PBR
  (2 luces direccionales, skybox, cámara orbital animada con
  Choreographer, backend OpenGL). Fallback honesto con el error real si
  el dispositivo no puede.
- Verificación CI: logcat `Motor3D` con SwapChain creado, viewport y
  «Primer fotograma 3D renderizado» en Inicio y Auditoría, 0 fallos en
  la corrida final. Fallos reales corregidos iterando: AndroidX de
  gltfio, `temas.xml` duplicado, `UnsatisfiedLinkError` por no cargar
  `gltfio-jni`, y modelo invisible por pisar la transformada raíz del
  glTF (ahora orbita la cámara).
- Pendiente: verlo rotando en el RedMagic real; el emulador CI no
  sustituye esa comprobación.

## Métricas por pantalla (CI emulador, referencia ganadora)

SSIM medio 40 capturas: **0,3376**; PSNR medio 11,72 dB; MAE medio
36,17; RMSE medio 66,24. **Clase E, no 1:1.** Las referencias incluyen
barra de estado y la app va a pantalla completa por orden de Dujani;
los datos de ejemplo de las referencias no se copian. No se afirma
fidelidad píxel a píxel: queda trabajo de ajuste fino pantalla a
pantalla si se quiere subir la clase.

| Pantalla | SSIM | PSNR | MAE | RMSE |
|---|---|---|---|---|
| 01-Inicio | 0,3830 | 11,57 | 35,65 | 67,32 |
| 02-Modelos | 0,3580 | 11,94 | 33,92 | 64,49 |
| 03-Chat | 0,3590 | 11,99 | 34,99 | 64,12 |
| 04-Claves | 0,3985 | 11,35 | 37,39 | 69,02 |
| 05-Mas | 0,3037 | 12,65 | 32,38 | 59,43 |
| 06-Multimedia | 0,3236 | 10,88 | 43,52 | 72,88 |
| 07-Agentes | 0,3324 | 12,41 | 32,73 | 61,08 |
| 08-Analitica | 0,3154 | 12,54 | 32,43 | 60,16 |
| 09-Registros | 0,3971 | 12,58 | 31,13 | 59,88 |
| 10-Ajustes | 0,3010 | 11,79 | 36,65 | 65,65 |
| 11-Temas | 0,2882 | 11,05 | 41,44 | 71,42 |
| 12-Acceso-del-sistema | 0,3344 | 12,02 | 34,38 | 63,89 |
| 13-Servidor-hibrido | 0,3594 | 12,42 | 32,10 | 61,05 |
| 14-Acceso-rapido | 0,3407 | 10,71 | 40,55 | 74,28 |
| 15-IA-local | 0,3664 | 11,68 | 35,41 | 66,49 |
| 16-Auditoria | 0,3500 | 11,84 | 36,02 | 65,24 |
| 17-Android | 0,3433 | 10,94 | 41,69 | 72,38 |
| 18-Aplicaciones-instaladas | 0,3082 | 10,91 | 40,34 | 72,63 |
| 19-Ecosistema-Android | 0,3147 | 11,44 | 37,11 | 68,35 |
| 20-APK | 0,3208 | 10,41 | 44,01 | 76,89 |
| 21-iPhone-iOS | 0,3433 | 12,19 | 33,39 | 62,67 |
| 22-Ecosistema-iPhone-iOS | 0,3394 | 11,68 | 36,83 | 66,45 |
| 23-Red | 0,3211 | 12,08 | 33,77 | 63,46 |
| 24-Web-API | 0,3637 | 12,50 | 32,17 | 60,46 |
| 25-Linux | 0,3132 | 11,35 | 37,19 | 69,04 |
| 26-Windows-EXE | 0,3261 | 11,94 | 34,44 | 64,50 |
| 27-Codigo | 0,3480 | 11,07 | 38,84 | 71,29 |
| 28-Nube-IoT | 0,3912 | 11,55 | 35,90 | 67,44 |
| 29-Depuracion-USB | 0,3011 | 12,00 | 34,98 | 64,05 |
| 30-Depuracion-inalambrica | 0,3340 | 11,71 | 35,63 | 66,25 |
| 31-Conexion-USB-universal | 0,2944 | 11,83 | 36,71 | 65,30 |
| 32-Terminal | 0,3253 | 11,69 | 36,16 | 66,38 |
| 32.5-Terminal-complementos | 0,3008 | 11,51 | 37,55 | 67,80 |
| 33-IA-Terminal | 0,3246 | 11,83 | 36,73 | 65,31 |
| 34-IA-Manual | 0,3746 | 12,19 | 33,85 | 62,68 |
| 35-Manual-Terminal | 0,2957 | 11,63 | 37,03 | 66,86 |
| 36-Hallazgos | 0,4003 | 12,39 | 31,88 | 61,26 |
| 37-Plan | 0,3073 | 11,87 | 34,88 | 64,98 |
| 38-Flujo | 0,3761 | 11,18 | 38,69 | 70,39 |

Peores: Temas 0,2882, USB universal 0,2944, Manual Terminal 0,2957.
Mejores: Hallazgos 0,4003, Claves 0,3985, Registros 0,3971.

## Pendiente de comprobación de Dujani en su RedMagic

Detener servidor (3001) antes de instalar encima; núcleo 3D visible y
rotando en Inicio y Auditoría; ninguna tarjeta numerada/genérica;
`apt update`/buscar/instalar paquete pequeño; Multimedia sin base64
crudo y Agentes sin JSON crudo; Registros en vivo; Temas. Nada de esto
está verificado en su teléfono todavía.
