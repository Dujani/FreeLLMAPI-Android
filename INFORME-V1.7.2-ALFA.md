# FreeLLMAPI v1.7.2 Alfa — clonación 077–080

1.7.2-Alfa, versionCode 174, instalable encima de v1.7.1 deteniendo
antes el servidor del puerto 3001. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono (ADB solo emulador CI).

34 assets recortados de las referencias 077–080 (240×240, hoja
`contacto-077-080-assets.png`, verificada visualmente: iconos por
pantalla, sin etiquetas ni textos fijos del generador), referencias
077–080 en `ci/referencias/` y capturas CI 97–100 + mapeo en
`ci/tools/comparar.py` / `ci/tools/capturar.sh`. Organización tal
cual imagen sobre el módulo real existente, conservado debajo
íntegro (opción 2 de la skill, honesto: no reconstrucción desde
cero ni 1:1). Atrás ventana por ventana a Terminal (080 a Estilo),
pantalla completa. Entradas: tiles Tasker/Float/Widget de Terminal
(018), fila Colores de Estilo (074) y claves
`terminal:tasker|float|widget|colores`.

- **077 Terminal Tasker**: hero Activar integración + Ejecutar
  comando / Iniciar servidor / Detener servidor / Variables +
  Perfiles y tareas + Probar acción exactos sobre la integración
  real conservada debajo. Sin «localhost:8733 / v2.4.1 / 18 ms /
  3 tareas» fijos: estado, puerto 3001 y versión reales; activar,
  iniciar/detener y probar (echo en sesión real) reales.
  PRÓXIMAMENTE rojo: Variables %FREELLMAPI_* y sincronizar
  perfiles/tareas (plugin Locale real sí existe).
- **078 Terminal Float**: vista previa real + Activar ventana
  flotante + Tamaño / Transparencia / Posición / Siempre visible /
  Minimizar + Mostrar flotante exactos sobre el Float real
  conservado debajo. Sin «75% / 65% / v2.4.1» fijos: permiso de
  superposición, shell y versión reales; activar/mostrar reales.
  PRÓXIMAMENTE rojo: tamaño, transparencia, posición, siempre
  visible configurable y minimizar (ventana real arrastrable con
  cierre ✕).
- **079 Terminal Widget**: vista previa real + Añadir widget +
  Tamaño / Estilo / Mostrar estado / Acciones rápidas + Actualizar
  exactos sobre el widget real conservado debajo. Sin «v2.4.1 /
  CPU 12% / RAM 38% / 42ms» fijos: estado del bootstrap, RAM y
  widgets colocados reales; añadir (requestPinAppWidget) real.
  PRÓXIMAMENTE rojo: tamaño S/M/L, estilo, CPU/RAM/latencia en el
  widget, acciones configurables e intervalo de actualización.
- **080 Terminal Estilo Colores**: vista previa real + paleta de 6
  orbes + Color de fondo / del texto / de acento / Tema +
  Restablecer + Aplicar colores exactos sobre el selector real
  conservado debajo. Sin «pkg update 100% / CPU 12%» fijos:
  esquema, fondo, texto y acento reales en hex; paleta y filas
  abren el selector real completo, restablecer vuelve a
  FreeLLMAPI Neón y aplicar confirma el esquema real.

Verificación local: 34/34 assets 240×240 referenciados existen,
referencias 077–080 presentes, capturas 97–100 mapeadas,
`comparar.py` compila, `capturar.sh` sintaxis OK y compilación
Java/recursos en Termux correcta (lintVital local falla por
entorno «37.0», ajeno al código; la CI decide). Honesto: clase E
esperada, no 1:1 ni perfecto.

## Entrega
Pendiente de completar tras push/CI/firma en esta corrida.
Siguiente pantalla del bucle: 081 Terminal Estilo Fuentes.
