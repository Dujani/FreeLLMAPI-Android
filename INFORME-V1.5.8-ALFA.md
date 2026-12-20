# FreeLLMAPI v1.5.8 Alfa — clonación 021–024

1.5.8-Alfa, versionCode 160, instalable encima de v1.5.7 deteniendo antes el
servidor del puerto 3001. Firmada en Termux (CN=Dujani, certificado
49348fd3…fc8a), 65.338.122 bytes, SHA-256
ca9fb7e50c32e2eb803a739fbb6efc93c3fa9b801d5868b0ed73ab62b6d62131.
Push main 7774919, CI verde 50562546058 (pruebas CVE, compilar arm64,
emulador ADB con capturas y comparación). Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono. Continuidad sin pedir permiso
autorizada por Dujani.

## Reconstruido pantalla por pantalla (bucle 1:1)

Subpantallas dedicadas al tocar Imagen/Vídeo/Texto a voz/Transcripción en
006 Multimedia (Embeddings/Búsqueda web conservan su panel); Atrás vuelve
ventana por ventana. 25 assets recortados exactos de las referencias
(hero + tiles), referencias 021–024 y capturas 41–44 en el comparador CI.

- **021 Imagen**: migas Más › Multimedia › Imagen, hero/vista previa,
  «Describe tu imagen», Generar imagen real (sustituye la previa de
  referencia por la imagen generada, sin base64), Editar imagen
  PRÓXIMAMENTE rojo, tiles Modelo/Tamaño reales y Estilo PRÓXIMAMENTE
  rojo, Historial→Registros y Descargar→guardar en Pictures/FreeLLMAPI.
  Panel real debajo: modelo, chips de tamaño, salida, Guardar/Compartir/
  Copiar prompt.
- **022 Vídeo**: hero, «Describe tu vídeo», Generar vídeo PRÓXIMAMENTE
  rojo (sin proveedor/endpoint conectado), tiles Modelo/Historial reales
  y Duración/Resolución/Formato/Descargar PRÓXIMAMENTE rojo con motivo.
- **023 Texto a voz**: hero onda, «Escribe tu texto», Generar audio real
  vía /v1/audio/speech, Reproducir PRÓXIMAMENTE rojo (falta guardar el
  binario), tiles Voz real (diálogo) e Idioma/Español/Velocidad/Tono/
  Descargar PRÓXIMAMENTE rojo; chips de voz y salida conservados debajo.
- **024 Transcripción**: hero micrófono, Subir audio/Grabar/Transcribir
  PRÓXIMAMENTE rojo, tiles anchos Idioma Español, Modelo Resultado
  (diálogo real), Copiar (copia la salida) y Descargar PRÓXIMAMENTE.

## Métricas CI 50562546058

| Pantalla | SSIM | PSNR | DeltaE | strict |
|---|---|---|---|---|
| 021 Imagen | 0,3273 | 13,09 | 21,90 | no (ref. 1008×2240) |
| 022 Vídeo | 0,3294 | 12,51 | 25,69 | no (ref. 1008×2240) |
| 023 Texto a voz | 0,2967 | 11,21 | 29,45 | sí |
| 024 Transcripción | 0,3421 | 11,70 | 27,90 | no (ref. 1008×2240) |

Honesto: clase E aproximada, no 1:1. En la captura real de 021 el
PRÓXIMAMENTE de Estilo queda recortado al pie del tile y la cabecera
global (Multimedia) más el título (Imagen) desplazan el contenido frente
a la referencia; la barra de navegación del emulador se superpone abajo.
Captura en `workspace/your_files/FreeLLMAPI v1.5.8 Multimedia Imagen
captura real CI emulador.png`; APK en `workspace/your_files/FreeLLMAPI
v1.5.8 Alfa.apk`.

## Pendiente

Comprobación de Dujani en su RedMagic (detener servidor 3001 antes de
instalar encima). Siguiente del bucle: 025 Embeddings, 026 Búsqueda web
y 027 Auditoría Android en adelante, continuidad automática sin pedir
permiso.
