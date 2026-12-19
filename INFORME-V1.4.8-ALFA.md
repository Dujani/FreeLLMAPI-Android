# FreeLLMAPI v1.4.8 Alfa — Terminal reorganizada + Icono 4 adaptable + descarga IA local reanudable

Fecha: 2026-12-19. Base v1.4.7 (vc149). Nueva **1.4.8-Alfa, versionCode 150**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `92ffd18`
(Terminal + icono) + `398afec` (descarga IA local + filas apt/estilo) +
`89b282d` (informe) + limpieza de código (commit siguiente).
CI verde **`50534517538`** (pruebas-cve, compilar y emulador-adb success;
44 capturas reales en emulador CI, ADB solo emulador GitHub, nunca
`emulator-5554`/RedMagic, sin Shizuku, sin instalar, sin release).
El CI del primer commit (`50534058048`) falló solo por infraestructura:
sdkmanager no pudo leer el zip del paquete Emulator; pruebas-cve y
compilar fueron verdes.
APK firmada en Termux sin leer ni mostrar la contraseña (zipalign +
apksigner v3, certificado CN=Dujani `49348fd3…fc8a`):
**42.419.305 bytes**, SHA-256
`dc9f1cff525d6de7a6be8ede7bd7ee235f107ee7d1ad8c30f8426fffdf527e01`,
en `~/workspace/your_files/FreeLLMAPI v1.4.8 Alfa.apk`.
Capturas reales CI en your_files: Inicio, Terminal, Cajón (icono) e
IA local v1.4.8. SSIM medio 0,3453 (mín 0,3055, máx 0,4197, 40
referencias); Inicio 0,3859, Terminal 0,3680, IA local 0,3666.
Clase aproximada, **no 1:1**, sin declarar perfecto.

## Terminal reorganizada (capturas de Dujani revisadas)

Orden nuevo, sin perder ninguna función única:

1. **Iconos y opciones al inicio**, rejilla de 3 columnas, tarjetas del
   mismo tamaño (icono 50dp, nombre 14sp/2 líneas, descripción 11sp/2
   líneas, huecos invisibles en la última fila): Sesiones (4),
   Módulos Termux (8: Paquetes/Repositorios/Estilo/API/Boot/Tasker/
   Float/Widget) y Modo de asistencia (3 botones iguales).
2. **Terminal/consola en el centro**: ventana única con teclas extra,
   entrada, Ejecutar/Ejecutar directo/Llamar IA/Limpiar, historial,
   Detener, propuesta IA e historial de comandos.
3. **Lo que no es icono al final, agrupado** («Detalle e instalación»):
   aviso de acceso, Distribución (18 distros, 3 columnas), Nivel (3
   iguales), Comandos personalizados, Progreso 0–100 e INICIAR
   INSTALACIÓN, Estado real de paquetes, modo detallado según selección
   (IA+Terminal / IA+Manual / Manual+Terminal) y Termux interno
   completo (instalación, apt/pkg, repositorios, Estilo, API,
   Boot/Tasker/Float/Widget y Diagnóstico).

Duplicados/prescindibles quitados (verificados, conteos antes→después):

- Cabecera «Terminal Termux» repetida tras la consola (título + chip
  ACTIVO + subtítulo ya presentes en la cabecera principal y en el
  estado de Termux interno): 2 cabeceras → 1. Método
  `TermuxInterno.crearCabecera` eliminado (único llamador; −26 líneas).
  De paso, la cabecera principal construía título/subtítulo y nunca los
  añadía: ahora se ven (TERMINAL / FreeLLMAPI / subtítulo + chips).
- Aviso de acceso duplicado (tarjeta + impreso en la consola): 2 → 1
  (queda la tarjeta, agrupada al final).
- Campos muertos sin ningún uso real: `salidaPreview` (nunca asignado,
  solo comprobaciones null), `zonaPaquetesChips`,
  `textoPaquetesCuenta`: 3 → 0.
- Sesiones en fila de 4 con principal/ia-agent/dev sin acción al
  tocarlas → rejilla de 3 con acción real en las 4 (principal baja a la
  consola, ia-agent activa IA+Terminal, dev Manual+Terminal, Nueva
  reinicia la sesión).
- Filas de 4 o 2 desiguales → 3 columnas uniformes: flujo de decisión
  IA (4 pasos en fila → rejilla 3+1), comandos manuales (2 columnas →
  3, celda vertical icono 50dp), acciones apt (4 en fila + upgrade
  suelto → rejilla 3+2 con hueco), Estilo (A−/sp/A+/Teclas en fila de
  4 → Teclas extra pasa a la fila Elegir color/fuente, 3+3 iguales),
  Conclusión/Evidencia (2 columnas → apiladas a ancho completo),
  celdas de distro con icono 38→50dp y nombre 12→14sp uniforme.
- Título engañoso «Teclas extra y módulos» (no había teclas ahí) →
  «Módulos Termux»; textos «terminal justo debajo» corregidos a «en el
  centro». PRÓXIMAMENTE rojo debajo del nombre con motivo, progreso
  0–100 honesto y datos reales o «—»: conservados.
- Código: Terminal.java 3.095 → 3.095 líneas tras la limpieza final
  (reordenar y uniformar cuesta líneas; no se fingió una reducción),
  TermuxInterno.java 1.396 → 1.372.

## Icono 4 adaptable a cualquier tamaño

Medido antes: el foreground adaptive ocupaba un diámetro máximo del
81,1 % del lienzo (zona segura Android: 66/108 = 61,1 %; máscara
visible 72/108) y el legacy un 108,8 % con alto del 99 %: en
launchers con máscara circular/squircle el escudo se recortaba.

Ahora, mismo diseño Icono 4 (escudo/cerebro, fondo retirado,
transparente, completo), regenerado desde la extracción aprobada:

- Adaptive (anydpi-v26): foreground 432×432 con diámetro máximo
  60,1 % (dentro de la zona segura), fondo transparente.
- Adaptive anydpi-v33 con capa **monochrome** (silueta) para iconos
  temáticos Android 13+.
- Legacy mdpi–xxxhdpi + round: diámetro máximo 87,9–92,5 % según
  densidad, sin tocar los bordes.
- Icono dentro de la app (`ic_principal`, cabecera de Inicio): escudo
  completo al 92 % de alto, sin el margen de zona segura del launcher.
- Verificado en captura real del cajón del emulador CI
  (`41-Cajon`): FreeLLMAPI se ve con el escudo completo, sin recorte
  (el launcher pinta oscuro tras el fondo transparente). Simulación
  local de máscara circular/cuadrada también completa.

## Descarga IA local: causa raíz y corrección

Causa raíz del fallo de SmolLM2 360M Q4_K_M: la URL del catálogo
apuntaba a `HuggingFaceTB/SmolLM2-360M-Instruct-GGUF/…q4_k_m.gguf`,
archivo que **no existe** en ese repo (solo hay Q8_0): Hugging Face
respondía HTTP 404, `getInputStream()` lanzaba con la URL como
mensaje y el código borraba el parcial. Igual pasaba con Qwen3 0.6B
Q4_K_M (el repo oficial solo tiene Q8_0). Verificado en vivo contra
Hugging Face el 2026-12-19:

- SmolLM2 360M Q4_K_M → `bartowski/SmolLM2-360M-Instruct-GGUF`,
  270.590.880 bytes, HTTP 200 y Range 206 verificados.
- Qwen3 0.6B Q4_K_M → `unsloth/Qwen3-0.6B-GGUF`, 396.705.472 bytes
  (catálogo corregido ~520 → ~397 MB).
- Qwen2.5 0.5B (491.400.032 B) y Llama 3.2 1B (807.694.464 B): URLs
  ya válidas, sin cambio.

Corrección (`Red.descargarReanudable` + IA local):

- **Reanudación Range**: si hay parcial, pide `Range: bytes=N-` y
  añade solo con HTTP 206; si el servidor ignora Range (200) empieza
  de cero truncando; 416 con parcial completo se acepta como
  terminado. El parcial **nunca se borra** al cancelar o fallar; el
  botón pasa a «▶ Reanudar (X MB)» y el texto dice cuánto se conserva.
- **Progreso 0–100 real sincronizado**: % (máx. 99 en descarga),
  MB/MB con un decimal, bytes exactos y MB/s de la sesión, desde una
  sola fuente (bytes en disco, incluido lo reanudado).
- **100 solo verificado/instalado**: tamaño completo + cabecera
  `GGUF` comprobada + renombrado a destino y registro; entonces 100.
- **Error claro en español**: «HTTP 404: archivo no encontrado en el
  servidor», sin conexión/DNS, timeout, incompleta con bytes, etc.;
  ya no se muestra la URL cruda como motivo.
- Prueba JVM en Termux con servidor Range local: reanudar 206,
  servidor sin Range 200, 404 con parcial intacto y 416 completo:
  4/4 correctos, bytes finales idénticos al original. La descarga
  real del modelo en el RedMagic queda pendiente de su comprobación
  (no se descargaron 271 MB en CI ni en Termux).

## Limpieza de código (sin cambiar comportamiento)

Hecha en v1.4.8, solo lo seguro y verificable en los archivos tocados:

- Código muerto eliminado tras comprobar cero llamadores: 6 métodos de
  MainActivity (`compartirEndpoint`, `tarjetaStatInicio`,
  `accionSeccion`, `fondoRojo`, `statBox`, `tarjetaServidor`, −62
  líneas) y `TermuxEstilo.hex` (−3). MainActivity 4.773 → 4.714 líneas.
- Duplicado fusionado: el bucle de copia con progreso/cancelación/
  digest de `Red` existía dos veces (descarga normal y reanudable) →
  un solo `copiarConProgreso`; prueba JVM Range repetida tras el
  cambio: 4/4. Huecos de rejilla de Terminal (4 copias) →
  `completarFila`. Formato MB de IA local (4 copias) → `mb1`.
- Comentarios útiles y al día: cabecera de `Terminal` reescrita con el
  orden real de pantalla (la anterior describía la fusión antigua);
  nombres `seccionSesiones`/`seccionModulos` en vez de «Futurista».
- `sync-build.sh` reparado: no enviaba el tar a Termux (stdin del
  heredoc), no copiaba `res/` (iconos) y el tar pisaba el
  `build.gradle` raíz con el de la app; ahora sincroniza y restaura la
  raíz desde `ci/root-build.gradle`.
- Queda para la fase inmediata siguiente (riesgoso sin más pruebas):
  partir MainActivity (4.714 líneas) y Auditoria (6.111) en clases por
  pantalla, unificar los constructores de tarjetas/rejillas repetidos
  entre pantallas y formateo global con herramienta; hacerlo en plena
  entrega mezclaría limpieza con comportamiento y rompería la
  comparación de capturas CI.

Pendiente comprobación Dujani en RedMagic: instalar encima de v1.4.7
(**detener servidor 3001 antes**), Terminal iconos→consola→detalle,
icono en escritorio/cajón completo a su tamaño, descargar SmolLM2
(cancelar a mitad y reanudar para ver el parcial conservado),
uniformidad de tarjetas/botones.
