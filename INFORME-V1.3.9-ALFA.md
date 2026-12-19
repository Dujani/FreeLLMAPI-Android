# FreeLLMAPI v1.3.9 Alfa — resto de repetidos visibles + servidor Inicio/Android

Fecha: 2026-12-19. Base v1.3.8 (vc140). Nueva **1.3.9-Alfa, versionCode 141**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `cc50dd5` +
`801ed1d` + `64cf42c` + `2a49088`. CI verde **`50520588978`**
(pruebas-cve, compilar, emulador-adb con capturas; revisada Inicio).
APK firmada en Termux sin leer ni mostrar la contraseña (apksigner v3,
certificado `49348fd3…fc8a`): **41.848.878 bytes**, SHA-256
`86f8b32226fd59f2d41ed3b545ceb3fce7825949578b62753986337e43d50772`.
Sin release, sin instalar, sin Shizuku, sin ADB al RedMagic.

## Repetidos visibles retirados (resto, tras v1.3.8)

- Auditoría: fuera «Herramientas rápidas» duplicada, segundo «Iniciar
  auditoría» en APK, «Auditar una», chips APK/AAB/ZIP duplicados, entrada
  `.img` duplicada, tarjeta Identificación sin pulsación duplicada.
- iOS/IPA: módulos/filas sin pulsaciones duplicadas; queda «INICIAR
  AUDITORÍA COMPLETA» como único acceso a IPA; fuera chip «→ Más».
- Red/Web: fuera «Re-escanear» duplicado, actualización duplicada en
  Dispositivos, envío duplicado en Web y los dos «Comprobar ahora».
- Linux/Windows/Código/Nube-IoT: módulos informativos sin selector de
  archivo repetido; fuera chips EXE/DLL/Código duplicados, segundo Sandbox,
  «Compartir (copiar)» y «Copiar informe» duplicados. PRÓXIMAMENTE únicos
  conservados.
- Depuración/USB: fuera Manual Terminal, Shell sin root e IA Terminal
  duplicadas; USB universal sin autorreferencias; «Conectar / emparejar ADB»
  duplicado fuera en inalámbrica.
- Principal: fuera «Editar cadena» engañoso, «Regenerar» duplicado,
  «Modelos más usados» duplicada, «Ver todos» proveedores, «Descargar y
  sincronizar» duplicada, botones Claves por agente → un «Ir a Claves»,
  «Copiar endpoint» duplicado en Agentes, «Cambiar combinación» duplicado,
  tarjeta de repositorio duplicada en Licencias.
- Terminal: chip de versión duplicado fuera, segmento IA/MANUAL duplicado
  fuera, Sesiones con «Nueva» única, historial ▲/▼ oculto cuando las teclas
  extra lo cubren, instalar/cancelar duplicados del detalle de distro fuera,
  comandos apt/pkg predefinidos duplicados fuera. Rejilla 3 columnas intacta.

Intencionales intactos: barra inferior, cabecera, acceso rápido, índice Más.
En Más no se quitó ninguna opción.

## Añadidos de Dujani en esta fase

- Inicio, tarjeta Servidor local FreeLLMAPI: debajo de «Red sin datos»,
  botones **Iniciar servidor** y debajo **Detener servidor**, formato
  tarjeta de Acceso, funciones reales con confirmación al detener y estado
  honesto (Detenido/Iniciando/Ya activo/En marcha/Ya detenido). Verificado
  en captura CI Inicio.
- Tarjeta **Servidor local Android**: sin IA local descargada lleva a
  descargar IA local (catálogo Hugging Face GGUF, progreso 0–100 real con
  MB y MB/s, cancelar, 100 solo al instalar/registrar). Con modelo
  descargado, la tarjeta y la pantalla IA local muestran
  **Activar/Desactivar servidor local** con estado ACTIVO/DESACTIVADO
  persistido. Honesto: la inferencia GGUF sigue PRÓXIMAMENTE (falta runtime
  llama.cpp ARM64); activar no finge servir inferencia.

Pendiente comprobación Dujani en RedMagic: detener servidor (puerto 3001)
antes de instalar encima de v1.3.8; Inicio botones servidor, Servidor
local Android → descarga IA local → Activar/Desactivar, y recorrido de
Auditoría/Terminal sin duplicados.

Siguiente fase autorizada: v1.4.0 etiquetas PRÓXIMAMENTE falsas/textos.
