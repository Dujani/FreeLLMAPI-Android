# FreeLLMAPI v1.8.0 Alfa — tanda 001–020 + diálogos cristal

1.8.0-Alfa, versionCode 182, instalable encima de v1.7.9 deteniendo
antes el servidor del puerto 3001. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono (ADB solo emulador CI
qemu puerto 5556, nunca emulator-5554).

Orden aplicada: las funciones fuera del diseño 108 viven DENTRO del
diseño nuevo. Se quitó la presentación vieja debajo de la rejilla/hero
sin perder funciones: cada bloque real íntegro se abre ahora desde una
fila cristal del diseño nuevo en subpantalla con el mismo shell
(Clon cristal, migas, «‹ Atrás» y Atrás ventana por ventana vía
pilaNav), o quedó integrado en las tarjetas del diseño. Mecanismo
único en MainActivity: `abrirSub/filaSub/colSub`.

## Salida/entrada por pantalla (001–020)

- **001 Inicio** — Salida de debajo: tarjeta Android, Acceso, Familia
  Endpoints y Detalle del servidor. Entrada: filas cristal «Servidor
  Android», «Acceso», «Familia Endpoints» y «Detalle del servidor»
  tras la fila Motor. Integrados en diseño: hero, All Uncensored,
  Tipo de servidor, Acceso rápido, Motor y estados reales (sin
  conexión/primera configuración/puerto ocupado, solo si ocurren).
- **002 Modelos** — Salida: Gestiona activa, Enrutamiento y lista.
  Entrada: «Gestiona y enrutamiento» y «Catálogo de modelos».
  Integrados: buscador, tiles y tarjeta IA local.
- **003 Chat** — Sin bloque viejo debajo: estado, conversación y
  controles son el diseño; nada que mover.
- **004 Claves** — Salida: «Tus proveedores» (lista, probar/eliminar)
  y formulario Añadir clave. Entrada: filas homónimas. Integrados:
  tiles y resumen/bóveda con cifras reales.
- **005 Más** — Solo rejilla 3×5 del diseño; nada debajo.
- **006 Multimedia** — Salida: panel Generar y Vista previa. Entrada:
  fila «Generar». Integrados: cabecera, rejilla y Audio en vivo; las
  subpantallas 021–026 siguen como estaban.
- **007 Agentes** — Salida: resumen, endpoint, Android local, lista,
  actividad por cliente e info. Entrada: «Resumen y endpoint»,
  «Android local», «Agentes conectados», «Cómo conectar un agente».
  Integrados: tiles y API online.
- **008 Analítica** — Salida: detalle, actividad, proveedores, salud
  y cuotas. Entrada: «Actividad y proveedores» y «Salud y cuotas».
  Integrados: rangos, tiles, estadísticas y Actualizar/Ver registros.
- **009 Registros** — Salida: diagnóstico del motor. Entrada:
  «Diagnóstico del motor». Integrados en diseño: tiles, estadísticas,
  filtros, buscador, chips, Copiar/Exportar/Limpiar/Pausar y consola.
- **010 Ajustes** — Salida: Servidor, Seguridad, batería, copias,
  acceso y tarjeta de actualización. Entrada: «Servidor y seguridad»
  y «Sistema y datos». Integrados: tiles y tarjetas de la app.
- **011 Acerca** — Salida: lista de licencias y obligaciones GPL/LGPL.
  Entrada: fila «Licencias» y tiles Licencia/Créditos (ya no dicen
  «abajo»). Integrados: rejilla y tarjeta propia.
- **012 Temas** — Salida: controles de personalización. Entrada:
  «Personalización». Integrados: tiles, Más temas, previa y Aplicar.
- **013 Acceso** — Salida: Root/Shizuku/Sin root, Identidad UID,
  capacidades y riesgo. Entrada: «Modo de acceso», «Identidad UID» y
  «Capacidades y riesgo». **Captura conectada**: la fila Capacidades
  «Captura» ya no es PRÓXIMAMENTE; llama a `pedirCaptura` /
  CapturaService (MediaProjection real con consentimiento) y muestra
  ruta/bytes o el error real. Integrados: rejilla y Permisos.
- **014 Híbrido** — Salida: combinaciones por origen, agentes por
  origen y pestañas Familia/Endpoints/Proveedores. Entrada:
  «Combinaciones» y «Familia, endpoints y proveedores». Integrado:
  estado del servidor híbrido.
- **015 Acceso rápido** — Salida: modo edición, lista reordenable y
  Añadir acceso. Entrada: «Personalizar accesos». Integrados: rejilla,
  vista previa, Restablecer/Ir a Inicio.
- **016 IA local** — Salida: contenido GGUF completo (descargas
  0–100 sincronizadas, sin cambios). Entrada: «Modelos GGUF».
  Integrados: cabecera y tiles.
- **017 Auditoría** — Salida: buscador, filtros, rejilla de
  categorías, resumen de hallazgos y nota de alcance. Entrada:
  «Categorías de Auditoría». Integrados: cabecera, rejilla 3×5 y
  tarjeta FreeLLMAPI con estado real.
- **018 Terminal** — Salida: Distribución y Termux interno. Entrada:
  filas homónimas. Integrados: cabecera, Módulos, consola y aviso de
  acceso.
- **019 Agente** — Salida: comando, IA de mapeo, accesibilidad/
  captura y pruebas internas. Entrada: «Comando e IA»,
  «Accesibilidad y captura» y «Pruebas internas». Integrados:
  rejilla 3×3 y tarjeta Resultado (los tiles escriben ahí).
- **020 Editor** — Salida: ámbito, vista previa, ejemplo 3D, tokens
  y JSON. Entrada: «Ámbito y vista previa», «Ejemplo 3D», «Tokens
  editables» y «Código / JSON». Integrados: título y tiles.

PRÓXIMAMENTE: solo donde falta capacidad real, con motivo exacto
(ubicación sin permiso declarado, OCR/visión/Shizuku/ADB del agente
sin SDK, inferencia GGUF sin runtime llama.cpp ARM64, soporte en la
app, etc.). Descargas: sin cambios en esta tanda; siguen 0–100
sincronizadas con bytes/velocidad y parcial conservado.

## Diálogos: inventario completo y shell único

Todos los diálogos propios pasan por `Ui.dialogo`, centralizado en
v1.8.0 con el shell futurista cristal neón de las referencias 103
(confirmar), 100 (descargar) y 104 (compartir): ventana
`Clon.cristal` cian, atenuación, ancho 94 %, botones degradado
cian→violeta (principal) y contorno magenta (cancelar/neutro), texto
claro. `Ui.dialogo(c,false)` ya no es genérico: usa el mismo shell
(era el único viejo, «Desinstalar Termux interno»).
`TermuxEstilo.crearDialogo` ya no anula el fondo con transparente.

Conteo: 37 sitios `Ui.dialogo` + 6 rutas `Auditoria.confirmar` +
5 `TermuxEstilo.crearDialogo` + 4 `mostrarDialogoClon` (101–104) +
1 selector Termux = **53 rutas de diálogo propias**, todas con el
shell nuevo. Inventario por ruta:

| Tipo | Diálogos (ruta) |
|---|---|
| Confirmar 103 | Detener servidor (Inicio/Ajustes/Híbrido/Acceso rápido), Restablecer acceso rápido (015), Desinstalar Termux interno (018), Borrar hallazgos, Desinstalar app, Habilitar/Deshabilitar root, PRÓXIMAMENTE auditoría, Ejecutar distro (018) |
| Descargar 100/108 | Descargar distro (018, diálogo 100), Actualizar aplicación (108) + error de descarga y permiso de instalar (Actualizador) |
| Compartir 104 | Compartir endpoint (001 detalle), Compartir diseño (020, chooser del sistema) |
| Lista/selector | Ordenar catálogo (002, clon 101 y lista), Cambiar modelo Chat (003, clon 102), Proveedor (004), Modelo multimedia, Tamaño de imagen, Voz (006), Filtrar registros, Rango de registros (009), Añadir acceso (015), selector color/fuente Termux (018) |
| Entrada/formulario | Añadir clave (004), Personalizar paquetes Tailscale/Tor/VPN (001 Acceso), Personalizar colores (012), token del Editor (020) |
| Info/detalle | Personalizar ruta (001), Catálogo GGUF, Modelo activo, Compatibilidad, RAM, Almacenamiento (016), Resultados (006), Sistema (009), Detalle del registro (009), Arranque (013), Estado del servidor (014), Privacidad, Términos (011), Vista previa (020), distro detalle (018), Fuentes GLOBAL CVE, hallazgo detalle (017) |
| Estados clon 105–107 | Puerto ocupado, Sin conexión, Primera configuración (001, solo si ocurren) |

Diálogos del sistema (los pinta Android, no restilables, se declaran):
permisos, consentimiento MediaProjection de Captura, selector de
archivos, desinstalar app, ajustes de accesibilidad/superposición/
batería, chooser de compartir y abrir URL.

Salida/entrada diálogos: salida = AlertDialog genérico de
TermuxInterno y fondo transparente de TermuxEstilo; entrada = shell
cristal único para los 53. Sin funciones perdidas: mismos títulos,
mensajes, botones y acciones.

## Verificación funcional en emulador (CI)

Nuevo `ci/tools/verificar-funcional.py` + workflow: emulador con
`-port 5556` (nunca emulator-5554), guard qemu (`ro.kernel.qemu=1`,
fingerprint `sdk_gphone`, rechazo NX789J/RedMagic) antes de tocar
nada, UIAutomator por texto en 001–020 (abrir, tocar filaSub/tile,
subpantalla, Atrás ventana por ventana), teclado en Chat, diálogos
representativos de cada tipo (info Privacidad, confirmar
Restablecer, lista Rango, entrada Añadir clave, clon 103/104/108),
persistencia tras reiniciar proceso, segundo plano/vuelta y estado
honesto del servidor ARM64 en x86_64 (no se finge ACTIVO; pendiente
RedMagic). Informe `verificacion-funcional.json` con
probados/total y %; el job falla si hay fallos o crash.

## Entrega

Pendiente de cierre: push, CI, captura 001, SSIM 001–020 y APK
firmada (se completa abajo al cerrar).
