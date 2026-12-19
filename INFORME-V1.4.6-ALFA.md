# FreeLLMAPI v1.4.6 Alfa — diseño futurista realista 3D con tokens medidos

Fecha: 2026-12-19. Base v1.4.5 (vc147). Nueva **1.4.6-Alfa, versionCode 148**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `8b26603`.
CI verde **`50528173212`** (pruebas-cve, compilar, emulador-adb con 44 capturas
reales de la APK en emulador, no renders). SSIM medio 0,3384 (mín 0,2909,
máx 0,4273, 40 referencias); Inicio 0,3903. Clase aproximada, **no 1:1**.
APK firmada en Termux sin leer ni mostrar la contraseña (apksigner v3,
certificado `49348fd3…fc8a`): **42.316.606 bytes**, SHA-256
`ae2490decd37419b5ee465018bebd3d1500eb2eed3176bab3281611c4ddb90bc`.
Sin release, sin instalar, sin Shizuku, sin ADB al RedMagic.

Captura real de Inicio de esta APK/fase (CI emulador):
`~/workspace/your_files/FreeLLMAPI v1.4.6 Inicio captura real CI emulador.png`
(511.932 bytes). Se ve el Icono 4 completo sin fondo en la cabecera junto
a FreeLLMAPI, Acceso, Acceso rápido en 3 columnas, servidor local con
medidores e Iniciar/Detener servidor.

## Mediciones de las imágenes ejemplo aplicadas vía tokens

Ejemplos f895960c (Inicio) y 2ff1c513 (Auditoría), 1008×2240, medidos con
PIL (colores dominantes cuantizados y muestras):
- Fondo dominante #000020/#001020; tarjeta #020E23/#00050F;
  centro #1E2A7C/#091B33.
- Acentos saturados: violeta en clústeres #303090/#4830A8, cian
  #186090–#3090A8.
Preset «Aplicar diseño futurista» (Editor de diseño) escribe en tokens
mapeados: fondo #000818, superficie #020E23, superficie2 #0A1830,
acento/cian #18D8F0, violeta #6A3DF0, magenta #D946EF, borde #1E4A6A,
relieve 3, radio 18dp, grosor borde 1.5dp, relleno tarjeta 13dp,
alto botón 48dp, fondo resplandor, luz3d 1.4, exposicion3d 14.
Todo editable/exportable/importable desde el Editor; sin perder funciones.

## 3D realista con Filament, sin fingir 2D

- Motor3D (Filament 1.71.6 + gltfio, GLB real) ahora toma de tokens:
  intensidad de luces PBR direccionales cian/violeta (`luz3d`),
  exposición de cámara (`exposicion3d`), distancia/profundidad
  (`profundidad3d`), skybox con color de fondo del tema y sombras de la
  luz clave según relieve ≥2. 30 tokens editables en total.
- Ejemplo 3D dentro de la app en Editor de diseño (vista Filament real
  200dp) además del escudo 3D de Auditoría. El resto de la UI es 2D con
  relieve/sombras de tokens y se dice tal cual.
- Fondo Omega usa colores de tokens (fondo/cian/violeta) en degradado,
  rejilla y diagonales; Icono 4 transparente en cabecera; botones
  PRÓXIMAMENTE sin estirar la tarjeta; rejillas de 3 columnas en Más,
  Auditoría, Temas, Editor y Acceso rápido de Inicio.

Pendiente comprobación Dujani en RedMagic: instalar encima de v1.4.5
(detener servidor 3001 antes), Inicio con Icono 4, aplicar diseño
futurista en Editor y ver ejemplo 3D, ajustar luz3d/exposición.
