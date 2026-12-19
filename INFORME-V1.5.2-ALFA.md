# FreeLLMAPI v1.5.2 Alfa — reconstrucción píxel por píxel (lista 1:1)

Método central: reconstrucción desde cero píxel por píxel de cada
imagen, pasar ese mismo diseño a la aplicación píxel por píxel,
comparando uno a uno. No tema encima: Inicio se reescribió según la
imagen 001 y el sistema visual global se sustituyó.

## Implementado
- Inventario 108 + layout-spec JSON medido (`docs/CLONACION-108-LAYOUT-SPEC.json`,
  35 elementos de Inicio en px y %, tokens por pantalla de las 108).
- Assets recortados exactos de la imagen 001 (logo F, campana, avatar,
  tiles servidor/cerebro/Auditoría/Terminal/Multimedia, iconos
  Local/Remoto/Híbrido/Motor, texturas nebulosa/cristal), con alfa
  redondeado/circular. Nunca la captura como fondo completo.
- Trazado vectorial: iconos barra inferior `ic_vec_*.xml` + hexágono Canvas.
- Nine-patch `asset_cristal.9.png` desde textura cristal recortada.
- Tokens por pantalla (`Clon.acentoPantalla`) + HEX medidos globales.
- Fuente coincidente: sans-serif-medium/sans-serif del sistema en Ui.
- Medidas según layout-spec: tarjetas radio 20dp, botones 52dp lado a
  lado, tiles 76dp, rejilla 3 columnas, barra inferior 5 destinos.
- AGSL cristal (RuntimeShader API 33+, respaldo degradado) en
  `Tema.tarjeta()` global y tarjetas Inicio; blur real RenderEffect
  en fondo; Canvas fondo con textura nebulosa + orbes + estrellas.
- Filament 1.71.6 real sigue dentro (Motor3D/Editor/Auditoría).
- Animaciones: entrada escalonada, presión con física spring
  (OvershootInterpolator), ripple, háptica, parallax por giroscopio.
- 120 Hz si la pantalla lo ofrece, color amplio (wide gamut),
  áreas seguras/cutout ya existentes, pantalla completa y Atrás intactos.
- Overlay de comparación: pulsación larga en logo muestra referencia
  001 al 45 % (solo herramienta, oculta por defecto).
- Atlas de assets + manifiesto, mapas de normales/profundidad PBR
  generados por Sobel desde los tiles (`assets/clon/`).
- Screenshot tests: `ci/tools/golden.py` + `comparar.py` con
  SSIM/PSNR/DeltaE/MAE/RMSE/mapa de calor.
- Datos reales y PRÓXIMAMENTE rojo conservados; detalle del servidor
  (CPU/RAM/endpoint/datos/red), Acceso, Familia y Android IA local
  conservados debajo de lo que muestra la imagen 001.

## No viable / techo honesto
- Lottie/Rive: no hay archivos de animación en las referencias; no se
  finge. OCR/segmentación automática de las 108: los recortes son
  medidos/verificados visualmente, no segmentación ML. Super-resolución:
  no aplicada (inventaría detalle). Alpha matting fino: alfa por forma
  (redondeado/círculo), no matting por pelo. Splash/widget/
  notificaciones/diálogos: conservan diseño futurista previo, no
  clonados de una imagen concreta porque no hay referencia de ellos
  en las 108. Misma resolución/densidad que la referencia: el
  emulador CI no es 976×2192 ni el RedMagic; la comparación reescala.
- SSIM 1,0 exacto no existe con datos reales cambiando y referencias
  generadas (texto/iconos inconsistentes entre imágenes).

## Entrega
- 1.5.2-Alfa, versionCode 154, instalable encima de v1.5.1 deteniendo
  antes el servidor del puerto 3001.
- Push main `7a7365c` + iteración 2 `273afb6`; CI verde `50551822817`
  y `50552673910` iteración 2, ambos verdes.
- Firmada en Termux sin leer ni mostrar contraseña, 43.720.131 bytes,
  SHA-256 `eff5df21…953fc3`.
- Sin release, sin instalar, sin Shizuku ni ADB al RedMagic.

## Métricas Inicio vs imagen 001 (emulador CI, reescalado)
| Versión | SSIM | PSNR | MAE | RMSE |
|---|---:|---:|---:|---:|
| v1.5.1 | 0,3615 | 12,26 | 34,58 | 62,16 |
| v1.5.2 iter.1 | 0,3208 | 12,04 | 38,38 | 63,72 |
| v1.5.2 iter.2 | 0,3122 | 11,80 | 40,13 | 65,58 |

Honesto: visualmente Inicio quedó mucho más cerca de la imagen
(assets exactos, organización y botones iguales), pero el SSIM bajó
en la iteración 1 por alturas/posición distintas y textos extra;
la iteración 2 alinea alturas y mueve el detalle debajo, pero el SSIM siguió bajando: la captura CI es más alta que la referencia (que incluye barra de estado), todo queda desplazado verticalmente y la comparación reescala; el SSIM así medido castiga la posición, no solo el parecido. Para subirlo de verdad hace falta capturar a la misma resolución/densidad y recortar la barra de estado de la referencia antes de comparar. Clase E
aproximada, no 1:1. Pendiente: comprobación de Dujani en su RedMagic
y seguir pantalla por pantalla (002 Modelos en adelante) con el
mismo bucle.
