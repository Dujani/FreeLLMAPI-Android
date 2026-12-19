# FreeLLMAPI v1.4.7 Alfa — reorganización completa de interfaz + uniformidad

Fecha: 2026-12-19. Base v1.4.6 (vc148). Nueva **1.4.7-Alfa, versionCode 149**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `861bbfb` (reorganización) + `9fce036` (uniformidad) +
`6deafd6` (precisión tras capturas CI). CI verde **`50531448117`**.
APK firmada en Termux sin leer ni mostrar la contraseña (apksigner v3,
certificado `49348fd3…fc8a`): **42.316.681 bytes**, SHA-256
`cac0ee5ba55efc58a22106868ed41ee86fbcad94a7be6ab85d96d46eadb7dc8c`.
Sin release, sin instalar, sin Shizuku, sin ADB al RedMagic
(`emulator-5554` no usado; ADB solo emulador CI GitHub).

Captura real de Inicio (CI emulador):
`~/workspace/your_files/FreeLLMAPI v1.4.7 Inicio captura real CI emulador.png`
(525.199 bytes). Se ve Icono 4 completo sin fondo, Acceso,
Acceso rápido Auditoría/Terminal/Multimedia en tarjetas uniformes
iguales a las de Más, servidor local con medidores e
Iniciar/Detener servidor.

## Jerarquía (53 apartados del mapeo forense, sin perder funciones)

- Barra inferior única: Inicio / Modelos / Chat / Claves / Más.
- **Más = índice único** de los 15 apartados restantes, 5 grupos por
  función × 3, todo rejilla de 3 columnas, cada apartado una sola vez:
  IA y creación (Multimedia, Agentes, IA local) · Servidor y datos
  (Servidor híbrido, Analítica, Registros) · Seguridad y terminal
  (Auditoría, Terminal, Agente de pantalla) · Acceso y apariencia
  (Acceso del sistema, Acceso rápido, Temas) · Sistema (Editor de
  diseño, Ajustes, Acerca de). Antes: tarjetas anchas ×2 + pares de 2 ×3
  + rejilla de 3 (6) + pie de servidor repetido de Inicio, y Acerca de
  no estaba en Más. Chip «8 módulos» (falso) → «15 apartados».
- **Inicio sin duplicar la barra inferior**: acceso rápido por defecto
  Auditoría / Terminal / Multimedia (antes Nuevo chat / Modelos /
  Claves API, repetidos del menú inferior; y la pantalla de
  personalización tenía otro defecto distinto con Chat/Claves).
  Catálogo de acceso rápido = los 15 de Más; los guardados antiguos con
  Inicio/Modelos/Chat/Claves se filtran al leer. Tipo de servidor con
  nombres únicos Online / Android / Híbrido (antes «Servidor local» ×2).
- **Ajustes deja de ser un segundo Más**: fuera tarjeta de Temas con
  círculos (duplicaba Temas), fuera 4 filas-enlace (Híbrido, Acceso
  rápido, IA local, Acerca de) y botón «Abrir Acceso del sistema».
  Quedan sus funciones propias agrupadas: Servidor y seguridad
  (servidor, seguridad/clave) · Sistema y datos (batería, copias,
  permisos) + actualizador. Ninguna función única se pierde: Temas,
  Híbrido, IA local, Acceso rápido, Acceso del sistema y Acerca de
  viven en Más.
- **Multimedia en orden lógico**: Herramientas (rejilla 3) → panel de la
  herramienta → vista previa (antes panel y previa antes que las
  herramientas).
- **Auditoría**: fuera pie FreeLLMAPI/motor repetido (como el de Más);
  quedan hallazgos y alcance seguro. Sus 15 módulos y submenús ya eran
  rejilla de 3 y se conservan.
- **Terminal**: distros 4 → 3 columnas (18 distros); chips envueltos
  4 → 3 columnas en toda la app.
- **Versión real, no fosilizada**: 8 textos «v1.4.0 Alfa» + 1
  «1.2.1-omega300» → `Ui.version()` lee el versionName instalado
  (Ajustes, Acerca de, Híbrido, Terminal chip/manual/reporte/about).
- Catálogo `MapeoForense.APARTADOS` actualizado con el grupo de cada
  apartado (53 apartados, mismos ids: enlaces `auditoria:`/`terminal:`
  y capturas CI intactos). Atrás ventana por ventana sin cambios.
- Futurista 3D Filament, tokens HEX/relieves v1.4.6, Icono 4 sin fondo,
  datos reales o «—», PRÓXIMAMENTE rojo debajo del nombre con motivo y
  progreso 0–100 honesto: sin cambios, conservados.

## Uniformidad (precisión: mismo tamaño, sin desbordes ni recortes)

- `Ui.uniforme()`: nombre/desc de tarjeta con líneas fijas (2/2) y
  elipsis en Más, Multimedia, Temas, Auditoría (15 módulos y
  submenús), Acceso rápido, Terminal (módulos), Inicio (tipo de
  servidor 3 líneas, acceso 2, acceso rápido 2/2) y estadísticas.
- Icono de rejilla 50dp en todas (antes 44/52/54/56 según pantalla);
  nombre 14sp y descripción 11sp en todas las rejillas (Multimedia
  17/13 → 14/11, Acceso rápido 15 → 14, Terminal 15 → 14).
- PRÓXIMAMENTE / «● Seleccionada» / «✓ Activo» / estado de módulo:
  hueco invisible cuando no aplica, para que ninguna tarjeta crezca
  más que sus vecinas de fila.
- Última fila incompleta completada con huecos invisibles de igual
  peso (Temas 7, Terminal módulos 8, Acceso rápido ≤8, Editor ámbito
  53): ninguna tarjeta sale más ancha que las demás.
- Botones de una fila (`Ui.filaBotones`) a igual ancho (peso 1) y
  texto centrado; botones de ámbito del Editor de diseño a igual
  ancho, 11,5sp, 2 líneas con elipsis (antes ancho según texto y
  desborde con nombres largos). Celdas de distro con altura mínima
  uniforme 132dp.

## Conteos antes → después (duplicados visibles)

- Destinos repetidos fuera de su sitio: Más 14 destinos con 3 formatos
  distintos + pie duplicado → 15 destinos, 1 formato, 0 pies.
- Inicio acceso rápido: 3/3 duplicados de la barra inferior → 0/3.
- Ajustes enlaces a pantallas de Más: 6 (Temas, Acceso del sistema,
  Híbrido, Acceso rápido, IA local, Acerca de) → 0.
- Pies FreeLLMAPI/motor repetidos: 2 (Más, Auditoría) → 0.
- Textos de versión fosilizados: 9 → 0.
- Rejillas no-3 en menús/submenús: distros 4 col, chips 4 col,
  Más ancha/2 col → 0 (todo 3 columnas).
- Código: 3 commits, +310/−303 líneas; sin
  funciones únicas eliminadas (solo enlaces duplicados y helpers
  muertos `tarjetaMasAncha`/`filaMas`/`filaEnlace`).

## Verificación

- Compilación Termux `assembleRelease` BUILD SUCCESSFUL (lint vital
  excluido por SDK de Termux, como en fases anteriores); vc149 en
  `output-metadata.json`.
- CI GitHub verde **`50531448117`** (pruebas-cve, compilar y
  emulador-adb success; 44 capturas reales de la APK en emulador, no
  renders). SSIM medio 0,3361 (mín 0,2932, máx 0,4207, 40
  referencias); Inicio 0,3816. Clase aproximada, **no 1:1**, sin
  declarar perfecto. El CI del primer commit (`50530063477`) falló
  solo en compilar por 429 de Maven Central al descargar
  dependencias; pruebas-cve y emulador-adb fueron verdes y el CI
  final completo es verde.
- Capturas CI revisadas una a una (Inicio, Más, Multimedia, Ajustes,
  Temas, Acceso rápido, Auditoría, Editor): tras la primera ronda se
  corrigieron nombre truncado en acceso rápido de Inicio (tarjeta
  vertical igual a Más), Multimedia centrado con chip uniforme,
  PRÓXIMAMENTE duplicado en Ajustes, botones ✕/↑/↓ invisibles en
  Acceso rápido, vista previa truncada y descripción Futurista
  repetida. En la captura final de Inicio las 3 tarjetas de acceso
  rápido tienen mismo ancho/alto y nombres completos.

Pendiente comprobación Dujani en RedMagic: instalar encima de v1.4.6
(detener servidor 3001 antes), Más agrupado 5×3, Inicio con acceso
rápido Auditoría/Terminal/Multimedia, Ajustes sin enlaces repetidos,
Multimedia herramientas primero, uniformidad de tarjetas/botones.
