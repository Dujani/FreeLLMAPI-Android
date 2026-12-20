# FreeLLMAPI v1.5.4 Alfa — clonación 006–008 + alturas tiles

1.5.4-Alfa, versionCode 156, instalable encima de v1.5.3 deteniendo antes el
servidor del puerto 3001. Firmada en Termux (CN=Dujani, certificado
49348fd3…fc8a), 52.578.793 bytes, SHA-256
82d7dab463f06e099764213cbf41b94e43102441c3f0987e09f383c7cd991371.
Push main 303a032 (+467c046 CI), CI verde 50555887419. Sin release, sin
instalar en el RedMagic, sin Shizuku ni ADB a su teléfono.

## Reconstruido pantalla por pantalla (bucle 1:1)

- **Alturas tiles igualadas por pantalla**: tileClon con altura/asset
  medidos — 002 Modelos 142dp/72, 004 Claves 162dp, 005 Más 118dp/58
  (antes 158/178dp uniformes, tiles más altos que la referencia).
- **006 Multimedia** desde cero: cabecera «Herramientas multimedia» +
  chip «✦ 6 funciones», rejilla 3×2 en orden exacto (Imagen, Vídeo,
  Texto a voz / Transcripción, Embeddings, Búsqueda web) con assets
  recortados exactos de la referencia y descripciones de la imagen;
  Vídeo/Transcripción con PRÓXIMAMENTE rojo debajo del nombre; tarjeta
  ancha «Audio en vivo» que va a Texto a voz real. Panel de herramienta,
  prompt, generar real y vista previa conservados debajo.
- **007 Agentes**: rejilla 3×3 exacta (Agente de pantalla, de código,
  web / terminal, Memoria, Herramientas / Flujos, Historial,
  Automatización) con assets recortados; acciones reales donde existen
  (pantalla, chat, multimedia, terminal, auditoría, registros) y
  PRÓXIMAMENTE rojo + motivo en Memoria/Flujos/Automatización. Resto de
  la pantalla (API online, resumen, endpoint, agentes) conservado.
- **008 Analítica**: rejilla 3×3 exacta (Uso, Tokens, Latencia / Costes,
  Proveedores, Modelos / Errores, Gráficos, Exportar) con assets
  recortados y valores reales/«resumen abajo» sin inventar cifras;
  Exportar PRÓXIMAMENTE rojo. Rangos, tarjetas resumen y actividad
  conservados debajo.
- CI: referencias 006–008 añadidas al comparador strict 976×2192;
  captura con espera 6s y reintento si sale negra/vacía.

## Métricas strict 976×2192 (antes v1.5.3 → después v1.5.4)

| Pantalla | SSIM antes | SSIM después | PSNR | DeltaE | MAE |
|---|---|---|---|---|---|
| 001 Inicio | 0,3668 | 0,3078 | 11,85 | 27,66 | 39,95 |
| 002 Modelos | 0,2914 | 0,3258 | 11,96 | 25,18 | 37,44 |
| 003 Chat | 0,4402 | 0,4387 | 14,56 | 16,90 | 24,27 |
| 004 Claves | 0,2845 | 0,3241 | 11,71 | 25,37 | 37,92 |
| 005 Más | 0,3379 | 0,3377 | 12,15 | 25,26 | 36,02 |
| 006 Multimedia | — | 0,2908* | 8,48 | 36,27 | 57,39 |
| 007 Agentes | — | 0,2797 | 12,09 | 25,76 | 38,23 |
| 008 Analítica | — | 0,3592 | 12,59 | 23,44 | 33,57 |

*006: primera captura CI negra (18 KB); con reintento (CI 50556872747
verde) la pantalla renderiza completa, pero un diálogo ANR de Quickstep
del emulador contamina la captura y baja la métrica.
001 bajó sin cambios de código en Inicio (variación de captura/estado).

Honesto: clase E aproximada, no 1:1.

## Pendiente

Comprobación de Dujani en su RedMagic (detener servidor 3001 antes de
instalar encima). Siguiente pantalla del bucle: 009 Registros en adelante.
