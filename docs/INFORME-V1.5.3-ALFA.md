# FreeLLMAPI v1.5.3 Alfa — clonación 002–005

1.5.3-Alfa, versionCode 155, instalable encima de v1.5.2 deteniendo antes el
servidor del puerto 3001. Firmada en Termux (CN=Dujani, certificado
49348fd3…fc8a), 46.511.803 bytes, SHA-256
4a16dc0bcc9e00837c2e6d77636c9b2caee533491aafdde5fbfb2f279a492f72.
Push main 996c5d9, CI verde 50554505024 (pruebas CVE, compilar arm64,
emulador ADB con capturas y comparación). Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono.

## Reconstruido pantalla por pantalla (bucle 1:1)

- **002 Modelos** desde cero: cabecera con título degradado de la sección,
  buscador cristal «Buscar modelo» con botón de ajustes degradado, rejilla
  3×3 en el orden exacto de la imagen (Todos, Gratuitos, Locales / Online,
  Favoritos, Sincronizar / Descargar, Compatibilidad, Ordenar catálogo) con
  assets recortados exactos de la referencia, tarjeta ancha IA local con
  Activar/Desactivar. Todo real: búsqueda filtra por id/nombre/plataforma,
  filtros Todos/Gratuitos/Locales/Online/Favoritos, orden Nombre/Proveedor/
  Contexto, Sincronizar llama al motor, Descargar/Compatibilidad van a IA
  local. Debajo se conserva Gestiona activa, enrutamiento y la lista real
  de modelos en 3 columnas. Nota: buscador y ordenar vuelven porque la
  imagen 002 aprobada los trae; Familias/Proveedores/micrófono no volvieron.
- **003 Chat**: cabecera «Conversación» + chip «router local» dentro del
  contorno, fila única de 5 controles con assets exactos (Adjuntar, Ajustes,
  Micrófono con PRÓXIMAMENTE rojo debajo, Sugerir código, Limpiar), burbuja
  con logo recortado. Escritura directa sin campo «Escribir mensaje» intacta.
- **004 Claves**: rejilla 3×3 exacta (Añadir clave, Proveedores, Sin clave /
  Kilo, Pollinations, LLM7 / OVH, AI Horde, Probar conexión) con assets
  recortados y subtítulos reales (activas reales, estado real por proveedor,
  Ping ·:3001 real); Añadir clave abre diálogo con detección automática;
  Probar conexión hace ping real. Debajo se conserva bóveda, proveedores,
  alta completa y catálogo. Kilo/Pollinations/LLM7/OVH/AI Horde muestran su
  estado real, no «Activo» fingido.
- **005 Más**: rejilla 3×5 exacta en orden de imagen, solo nombre, assets
  recortados; fuera agrupaciones y descripciones.
- Cabecera dinámica: título grande degradado por sección y llave hexagonal
  en Claves.

## Métricas válidas: misma resolución y recorte de barra de estado

CI ahora captura a 976×2192 @380 dpi (la resolución de las referencias
001–005) y comparar.py recorta 64 px de barra de estado de la referencia,
sin reescalar, con puerta --strict para 01–05. Tabla antes/después con el
mismo comparador y recorte; ojo: el «antes» (v1.5.2) se capturó a 1008×2240
y se comparó con pad (strict:false), el «después» es strict 976×2192, así
que la mejora mezcla reconstrucción y medición correcta.

| Pantalla | SSIM antes | SSIM después | PSNR después | DeltaE después | MAE después |
|---|---|---|---|---|---|
| 001 Inicio | 0,2891 | 0,3668 | 13,20 | 22,85 | 32,86 |
| 002 Modelos | 0,2775 | 0,2914 | 11,95 | 26,30 | 39,05 |
| 003 Chat | 0,3493 | 0,4402 | 14,87 | 15,98 | 23,29 |
| 004 Claves | 0,2793 | 0,2845 | 11,37 | 28,08 | 41,89 |
| 005 Más | 0,2833 | 0,3379 | 12,40 | 23,75 | 35,25 |

Honesto: clase E aproximada, no 1:1. En la captura real de Modelos los
tiles quedan más altos que en la referencia y Gestiona activa asoma al
final; en Más la última fila queda bajo la barra inferior (scroll). Subir
exige igualar alturas de tile/fila a las medidas de la imagen en la
siguiente iteración.

## Pendiente

Comprobación de Dujani en su RedMagic (detener servidor 3001 antes de
instalar encima). Siguiente pantalla del bucle: 006 Multimedia en adelante,
misma continuidad pantalla por pantalla.
