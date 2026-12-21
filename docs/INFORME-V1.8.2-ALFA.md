# FreeLLMAPI v1.8.2 Alfa — tandas 041–108 (cierre integración)

1.8.2-Alfa, versionCode 184, instalable encima de v1.8.1 deteniendo
antes el servidor 3001. Sin release, sin instalar en RedMagic, sin
Shizuku ni emulator-5554 (ADB solo emulador CI qemu 5556).
Avance integración: 108/108 = 100 % en código; verificación
funcional/SSIM en CI y comprobación en RedMagic pendientes de cierre.

Mismo mecanismo `envolverViejo`/`filaSub` cristal: la presentación
vieja bajo el diseño pasa a subpantalla con el mismo shell, migas y
Atrás ventana por ventana. Nada perdido.

## Salida/entrada

- 041 Aplicaciones → «Módulo Aplicaciones»; 042 APK →
  «Analizador APK»; 043 Ecosistema Android → «Módulos del
  ecosistema»; 044 Dispositivo → «Módulo Dispositivo».
- 045–061 (Root, Bootloader, Vulnerabilidades, Custom ROM, Recovery,
  Firmware, Kernel, Herramientas, Particiones, Sideload, Archivos,
  Repositorios, Compatibilidad, Diagnóstico, Instalación,
  Restauración, IA): `vistaEcoOpcion` íntegro → «Módulo <nombre>».
- 062 IPA → «Auditoría IPA»; 063 Ecosistema iOS → «Módulos
  Ecosistema iOS»; 064 Jailbreak → «Detalle Jailbreak»;
  065–073 → «Detalle <nombre>» (Vulnerabilidades, Herramientas,
  Repositorios, Compatibilidad, Diagnóstico, Instalación,
  Restauración, Firma de apps) y 066 → «Identificar IPSW».
- 074 Estilo → «Selector de estilo»; 075 API → «Módulo API»;
  076 Boot → «Módulo Boot»; 077 Tasker → «Módulo Tasker»;
  078 Float → «Módulo Float»; 079 Widget → «Módulo Widget»;
  080 Colores → «Selector de colores»; 081 Fuentes → «Selector de
  fuentes».
- 082–099 distribuciones → «Módulo distribución» (082–088, con
  Termux interno en Termux) o «Distribuciones» (089–099);
  100 Diálogo descargar → «Distribuciones». Descargas 0–100
  sincronizadas sin cambios; PRÓXIMAMENTE rojo con motivo donde no
  hay rootfs verificado.
- 101–108 diálogos-pantalla: «Módulo real conservado» + contenido
  → fila «Módulo real». Diálogos propios: shell cristal único
  v1.8.0 (53 rutas) sin cambios.

Verificación: `verificar-funcional.py` 001–040 + muestra
041–108 (abre, filaSub, subpantalla, Atrás, diálogos, teclado,
persistencia, segundo plano, servidor honesto en x86_64).
Captura/SSIM: job único 001–020 con timeouts.
