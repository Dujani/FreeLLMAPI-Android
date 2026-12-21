# FreeLLMAPI v1.8.1 Alfa — tanda 021–040

1.8.1-Alfa, versionCode 183, instalable encima de v1.8.0 deteniendo
antes el servidor 3001. Sin release, sin instalar en RedMagic, sin
Shizuku ni emulator-5554 (ADB solo emulador CI qemu 5556).

Mecanismo único: `MainActivity.envolverViejo(root, desde, …)` mueve
todo lo que quedaba como presentación vieja debajo del diseño a una
subpantalla cristal `filaSub` (mismo shell, migas, Atrás ventana por
ventana). Nada perdido: módulo real íntegro dentro.

## Salida/entrada 021–040

- 021 Imagen / 022 Vídeo / 023 Texto a voz / 024 Transcripción —
  Salida: panel modelo/chips/guardar/compartir/copiar. Entrada: fila
  «Modelo y acciones». Integrados: hero, entrada, botones, tiles y
  salida/resultado en tarjeta del diseño.
- 025 Embeddings / 026 Búsqueda web — Salida: panel modelo/generar/
  copiar/historial. Entrada: «Modelo y acciones». Integrados: rejilla
  3×3, entrada y salida en tarjetas del diseño.
- 027 Android — Salida: identificación/APK/CVE/hallazgos. Entrada:
  «Módulo Android».
- 028 iPhone/iOS — Salida: resumen/IPA/módulos/CVE/hallazgos.
  Entrada: «Módulo iPhone/iOS».
- 029 Red — Salida: objetivo/dispositivos/puertos/CVE/hallazgos/IA.
  Entrada: «Escáner de red».
- 030 Web/API — Salida: URL/cabeceras/TLS/módulos/CVE/evidencia/
  corrección. Entrada: «Panel Web/API».
- 031 Linux / 032 Windows EXE / 033 Código / 034 Nube-IoT — Salida:
  identificación/módulos/CVE/evidencia/exportación. Entrada:
  «Análisis de archivo» (misma vistaArchivo, cabecera según imagen).
- 035 Depuración USB — Salida: identificación y módulos ADB.
  Entrada: «Herramientas ADB». Barra USB inferior conservada.
- 036 Depuración inalámbrica — Salida: emparejamiento/dispositivo/
  módulos. Entrada: «Emparejamiento y herramientas».
- 037 USB universal — Salida: dispositivo/descriptor/categorías/
  registro. Entrada: «Auditoría USB».
- 038 Hallazgos — Integrados: hero, barra, conteos, filas severidad
  y exportar. Salida: buscador/filtros/semáforo/lista/informe.
  Entrada: «Detalle de hallazgos».
- 039 Plan — Integrados: hero, progreso y 5 pasos. Salida:
  estadísticas/pasos de creación/generar/copiar. Entrada: «Crear plan».
- 040 Flujo — Integrados: hero, 5 nodos, 2×2, Ejecutar y
  Automatización. Salida: progreso por evidencia/sincronización/
  regla de oro. Entrada: «Progreso por evidencia».

Diálogos: shell cristal único de v1.8.0 sin cambios (53 rutas).
PRÓXIMAMENTE rojo solo sin capacidad real, con motivo.
Verificación: `verificar-funcional.py` extendido a 001–040
(abre, toca filaSub, subpantalla, Atrás) + captura/SSIM 001–020
en un solo job CI con timeouts (antes 128 capturas: jobs cancelados
~1 h). Avance integración: 40/108 = 37,0 %.
