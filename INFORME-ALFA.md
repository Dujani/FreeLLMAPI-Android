# FreeLLMAPI v1.3.0 Alfa — licencias, actualizaciones, Terminal única y verificación píxel por píxel

Fecha: 2026-12-18 (CST). Autorizaciones de Dujani: licencias y entrega
«FreeLLMAPI v1.3.0 Alfa.apk» (22:20), detección automática de actualización
(22:20), repositorio Dujani/FreeLLMAPI-Android precargado, corrección con
10 capturas del RedMagic (22:27: catálogo completo de Estilo, todo en
español, una sola Terminal, fallo apt) y verificación píxel por píxel
contra el ZIP re-subido con 39 entradas 01–38 + 32.5 (22:30).

## APK entregada

- Archivo: `FreeLLMAPI v1.3.0 Alfa.apk`
- Tamaño: 36.613.285 bytes
- SHA-256: `452fa3949968ad2b42796793ed0418992e95053ac3ab4f89d77fad026e0401e2`
- Paquete `com.dujani.freellmapi`, versionCode 132, versionName 1.3.0-Alfa,
  arm64-v8a, instalable encima de 1.3.0-omega300 y de la Alfa anterior.
- Firmada en Termux con la clave de Dujani sin leer ni mostrar la
  contraseña; `apksigner verify` v3 correcto, certificado CN=Dujani
  `49348fd3…fc8a`. No instalada por Muse, no publicada, sin push, sin
  `emulator-5554`, sin Shizuku.
- Dentro verificado: Node ARM64 + librerías, `server.mjs`, proot nativo,
  manifiestos OMEGA/Termux, `assets/LICENSE.txt`, `assets/NOTICES.txt` y
  `assets/licenses/*.txt`.

## Licencias

- Código/interfaz/diseño/funciones propias: © 2026 Dujani, todos los
  derechos reservados, mismos términos que SoundStickerStudio, en
  `LICENSE` del proyecto, `assets/LICENSE.txt`, cabeceras en fuentes
  propias y Ajustes → Acerca de la aplicación.
- No es un fork de GitHub: es una aplicación Android derivada/adaptada del
  proyecto FreeLLMAPI. Servidor original MIT (Tashfeen Ahmed); Node y
  librerías nativas con sus licencias (MIT/Apache/Unicode/zlib/SQLite
  dominio público/MPL); componentes Termux y proot GPL/LGPL/Apache según
  manifiesto. Textos completos en `assets/licenses/` y accesibles desde
  Acerca de, por componente, sin reclamar derechos sobre terceros.
- Obligaciones GPL/LGPL declaradas con honestidad en Acerca de: textos y
  enlaces a fuentes oficiales incluidos; si se distribuye fuera de uso
  personal conviene publicar el código fuente correspondiente de los
  componentes GPL/LGPL tal como se compilaron. No se finge cumplimiento
  completo.

## Actualización automática

- Repositorio predeterminado precargado y editable:
  `Dujani/FreeLLMAPI-Android` (público, rama main). No se subió código ni
  release: solo detección contra sus releases.
- Comprueba al abrir, al volver a primer plano y cada 60 s en cualquier
  pantalla (GitHub Releases API). Si hay release más reciente con asset
  APK: diálogo con versión/notas, Actualizar / Ahora no (Ahora no solo
  esa apertura). Sin aceptación no descarga ni instala.
- Al aceptar: descarga 0–100 sincronizada (porcentaje + bytes + estado,
  100 solo tras verificar tamaño y SHA-256 si la release publica digest) y
  lanza el instalador Android para que Dujani confirme. Sin instalación
  silenciosa. Comparador probado con tags v1.3.0 / v1.3.0-Alfa y nombres
  «FreeLLMAPI vX.Y.Z Alfa.apk» (pruebas unitarias OK).

## Corrección 22:27 — Estilo completo, español, una sola Terminal, apt

1. **Catálogo completo real de termux-styling** (commit
   79338cb19f4b86cae4d2e81e6de60ba7f613bb9b verificado contra el
   repositorio): 114 esquemas de color (Default/Predeterminada, Argonaut,
   toda la serie Base16, Catppuccin, Dracula, E Ink, GnomeTerm, Gotham,
   Gruvbox y Gruvbox Material, Iceberg, Material, Nancy, Neon, Nord,
   Rosé Pine, Rydgel, Smyck, Solarized, Spacemacs, TokyoNight, Tomorrow
   Night, Ubuntu, Wild Cherry, Zenburn…) + FreeLLMAPI Neón propio = 116
   opciones; 26 fuentes (Anonymous Pro, Bedstead Condensed, CascadiaCode,
   Courier Prime, D2 Coding, DejaVu Sans Mono, Fantasque Sans Mono, Fira
   Code/Mono, GNU FreeFont, Go Mono, Hack, Hermit, Inconsolata, Iosevka,
   JetBrains Mono, Liberation Mono, Meslo, Monofur, Monoid, OpenDyslexic,
   Roboto Mono, Source Code Pro, Terminus, Ubuntu Mono, Victor Mono) +
   Predeterminada = 27. Buscador, vista previa, seleccionado marcado,
   diálogos futuristas cristal cian/violeta (nada de paneles blancos).
   Al elegir se descarga el archivo oficial de ese commit fijo con
   progreso 0–100, se verifica (esquema con background/foreground; fuente
   TTF válida cargable) y se guarda tal cual en
   `~/.termux/colors.properties` o `~/.termux/font.ttf`, aplicándose a la
   consola única. Sin red se muestra el error real y no se cambia nada.
2. **Todo en español**: menú de la terminal completo (Seleccionar URL,
   Compartir transcripción, Autocompletar usuario/contraseña con
   PRÓXIMAMENTE rojo debajo del nombre, Reiniciar, Matar proceso, Estilo,
   Elegir color, Elegir fuente, Mantener pantalla encendida, Ayuda,
   Ajustes, Reportar problema), sin CHOOSE COLOR/FONT ni textos en inglés.
3. **Una sola Terminal y una sola consola visible** (fusión 32 + 32.5):
   1 Distribución, 2 Complementos, 3 Modo, consola única con teclas
   extra y única fila Nueva sesión/Paquetes/Detener; después asistencia
   del modo (33/34/35 como modos de la misma consola), nivel,
   paquetes/comandos, progreso e INICIAR INSTALACIÓN, estado de paquetes
   y Termux interno (apt/pkg, repositorios, Estilo completo, API,
   Boot/Tasker/Float/Widget, historial y diagnóstico). Eliminadas la
   consola de sesiones duplicada, la consola de vista previa enorme vacía
   y los botones Nueva sesión/Detener duplicados. Cabecera de consola sin
   corte a la derecha.
4. **Fallo apt diagnosticado y corregido**: la sonda aceptaba una
   estrategia sin proot (bash-linker) solo por responder FLAPI_OK, y apt
   moría por su shebang `/data/data/com.termux/...`. Ahora la sonda es
   estricta (bash Y `apt --version`), una estrategia sin proot cacheada se
   re-sondea si hay proot nativo, proot usa `--link2symlink` y TMPDIR
   real existente, el Diagnóstico muestra la sonda por estrategia con el
   motivo exacto y apt/pkg sin proot verificado se declaran
   PRÓXIMAMENTE sin fingir. Pendiente la comprobación de Dujani en su
   RedMagic: Diagnóstico debe decir estrategia proot y `apt update`
   funcionar; si proot fallara en su sandbox, el Diagnóstico dirá por qué.

## Verificación píxel por píxel (39 referencias: 01–38 + 32.5)

Motor de desarrollo fuera de la APK (`omega300/render/metricas.py`):
render Robolectric de la app real 39/39 capturas 1236×2748, cada captura
reescalada al viewport exacto de su referencia del ZIP re-subido,
diferencia píxel a píxel, SSIM, PSNR, % de píxeles distintos (diferencia
> 16 en algún canal) y mapa de calor de diferencias por imagen. OCR no
ejecutado: no hay tesseract en la VM; se declara, no se finge.

**SSIM medio 0,3550 · PSNR medio 12,0 dB · píxeles distintos medio
59,67 %. Clase E aproximada: no es 1:1 ni píxel por píxel verificado.**
La organización sigue las imágenes (orden 01–38 con 32.5 entre 32 y 33,
menús/submenús visibles, PRÓXIMAMENTE rojo debajo del nombre donde falta
capacidad real), pero densidad, datos dinámicos reales y scroll hacen que
varias pantallas no coincidan píxel a píxel con el concepto.

| Imagen | SSIM antes | SSIM ahora | PSNR antes | PSNR ahora | Píxeles distintos |
|---|---|---|---|---|---|
| 01-Inicio | 0.3781 | 0.3781 | 12.57 | 12.57 | 50.49 % |
| 02-Modelos | 0.3818 | 0.3818 | 12.43 | 12.43 | 51.43 % |
| 03-Chat | 0.3141 | 0.3141 | 12.4 | 12.4 | 58.42 % |
| 04-Claves | 0.3342 | 0.3342 | 12.0 | 12.0 | 54.78 % |
| 05-Mas | 0.351 | 0.351 | 12.95 | 12.95 | 51.18 % |
| 06-Multimedia | 0.3378 | 0.3378 | 11.98 | 11.98 | 55.44 % |
| 07-Agentes | 0.3839 | 0.3839 | 12.54 | 12.54 | 45.35 % |
| 08-Analitica | 0.3728 | 0.3728 | 12.72 | 12.72 | 65.82 % |
| 09-Registros | 0.399 | 0.399 | 12.75 | 12.75 | 56.37 % |
| 10-Ajustes | 0.3552 | 0.3559 | 12.01 | 12.02 | 49.02 % |
| 11-Temas | 0.3013 | 0.3013 | 11.05 | 11.05 | 67.01 % |
| 12-Acceso-del-sistema | 0.3519 | 0.3519 | 12.16 | 12.16 | 52.27 % |
| 13-Servidor-hibrido | 0.3903 | 0.3903 | 12.46 | 12.46 | 74.89 % |
| 14-Acceso-rapido | 0.3524 | 0.3524 | 11.34 | 11.34 | 59.66 % |
| 15-IA-local | 0.3787 | 0.3787 | 11.61 | 11.61 | 54.67 % |
| 16-Auditoria | 0.3668 | 0.3668 | 11.91 | 11.91 | 64.71 % |
| 17-Android | 0.3756 | 0.3756 | 11.71 | 11.71 | 56.32 % |
| 18-Aplicaciones-instaladas | 0.2882 | 0.2882 | 11.03 | 11.03 | 57.62 % |
| 19-Ecosistema-Android | 0.3055 | 0.3055 | 11.35 | 11.35 | 49.54 % |
| 20-APK | 0.3164 | 0.3164 | 10.41 | 10.41 | 75.64 % |
| 21-iPhone-iOS | 0.3636 | 0.3636 | 12.13 | 12.13 | 65.22 % |
| 22-Ecosistema-iPhone-iOS | 0.3626 | 0.3626 | 11.59 | 11.59 | 65.49 % |
| 23-Red | 0.3444 | 0.3444 | 12.15 | 12.15 | 58.56 % |
| 24-Web-API | 0.366 | 0.366 | 12.59 | 12.59 | 75.03 % |
| 25-Linux | 0.3416 | 0.3416 | 11.64 | 11.64 | 58.65 % |
| 26-Windows-EXE | 0.3503 | 0.3503 | 11.35 | 11.35 | 58.67 % |
| 27-Codigo | 0.3679 | 0.3679 | 11.83 | 11.83 | 54.06 % |
| 28-Nube-IoT | 0.3973 | 0.3973 | 12.03 | 12.03 | 60.42 % |
| 29-Depuracion-USB | 0.3418 | 0.3418 | 12.55 | 12.55 | 60.97 % |
| 30-Depuracion-inalambrica | 0.3619 | 0.3619 | 11.74 | 11.74 | 78.02 % |
| 31-Conexion-USB-universal | 0.3673 | 0.3673 | 12.08 | 12.08 | 53.57 % |
| 32-Terminal | 0.3295 | 0.3289 | 11.47 | 11.64 | 59.45 % |
| 32.5 - Terminal unificar complementos | — | 0.3286 | — | 11.94 | 62.09 % |
| 33-IA-Terminal | 0.3457 | 0.3604 | 12.8 | 12.61 | 50.95 % |
| 34-IA-Manual | 0.3861 | 0.3736 | 12.1 | 12.79 | 76.65 % |
| 35-Manual-Terminal | 0.317 | 0.3324 | 12.08 | 12.45 | 59.14 % |
| 36-Hallazgos | 0.4039 | 0.4039 | 12.51 | 12.51 | 57.87 % |
| 37-Plan | 0.329 | 0.329 | 11.91 | 11.91 | 58.83 % |
| 38-Flujo | 0.3894 | 0.3894 | 11.13 | 11.13 | 63.03 % |

Capturas y mapas de diferencia: `FreeLLMAPI-capturas-39-Alfa.zip`
(81.906.334 bytes, SHA-256
`0b8d7509e8df33ce23d4c3ff3de232da39d436f94d227f3f139a89c0e09c3fcb`).

## Pruebas

- Robolectric/JUnit: ActualizadorTest + NavegacionTest + CapturasTest,
  7/7 OK (comparador/selección/repo precargado, Acerca de con licencias,
  Atrás nivel por nivel sin cerrar en raíz, 39 capturas).
- Gradle `assembleRelease` BUILD SUCCESSFUL en Termux; firma v3 y
  contenido verificados como arriba.
- Pendiente de Dujani en su RedMagic: detener el servidor, instalar
  encima, pantalla completa, Atrás, una sola Terminal, Menú en español,
  Elegir color/fuente del catálogo completo, Diagnóstico proot,
  `pkg update`, `termux-battery-status`, Ajustes → Acerca de y Comprobar
  ahora contra Dujani/FreeLLMAPI-Android.
