# FreeLLMAPI v1.7.9 Alfa — clonación 105–108 (cierre 108/108)

1.7.9-Alfa, versionCode 181, instalable encima de v1.7.8 deteniendo
antes el servidor del puerto 3001. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono (ADB solo emulador CI,
nunca emulator-5554).

16 assets recortados de las referencias 105–108 (240×240, hoja
`contacto-105-108-assets.png`, verificada visualmente sin etiquetas),
referencias 105–108 en `ci/referencias/` y capturas CI 125–128 +
mapeo en `ci/tools/comparar.py` / `ci/tools/capturar.sh`.
Organización tal cual imagen sobre el módulo real existente,
conservado debajo (opción 2 de la skill, honesto: no
reconstrucción desde cero ni 1:1). Cada constructor sirve para el
diálogo/estado real y para su pantalla `dialogo:<clave>` de
captura CI. Atrás ventana por ventana, pantalla completa.

- **105 Diálogos Puerto ocupado**: cabecera + hero conector/aviso +
  mensaje con puerto real 3001 y error real + campo 3001 +
  Cambiar puerto / Reintentar / Cancelar. Reintentar inicia el
  motor real. Cambiar puerto con PRÓXIMAMENTE rojo y motivo exacto
  (puerto fijo en motor/endpoint; exige parametrizarlo). Sustituye
  la tarjeta de estado anterior en Inicio cuando ocurre.
- **106 Diálogos Sin conexión**: hero wifi con X + estado real de
  red (ConnectivityManager) + Reintentar / Usar sin conexión /
  Cancelar, todo real; el servidor local sigue en 127.0.0.1:3001
  con su estado real. Sustituye la tarjeta anterior en Inicio.
- **107 Diálogos Primera configuración**: engranaje + 3 pasos
  reales y pulsables (iniciar servidor con estado real, claves con
  conteo real de la bóveda, modelo con modelo de Chat y locales
  reales) + Empezar/Omitir que guardan `primeraConfiguracionHecha`.
  Aparece en Inicio si no hay claves y no se ha hecho/omitido.
- **108 Diálogos Actualizar aplicación**: hero descarga + versión
  instalada y estado real del actualizador + barra 0 % +
  Descargar e instalar / Ahora no. El botón comprueba la release
  real en Dujani/FreeLLMAPI-Android; el diálogo real de
  Actualizador ahora usa este diseño (hero exacto, versiones y
  bytes reales) y la descarga actualiza la misma barra 0–100
  sincronizada (máx. 99 descargando, 100 solo tras verificar
  tamaño/SHA-256), sin actualizarse sola.

Verificación local: 16/16 assets 240×240, referencias 105–108
presentes, capturas 125–128 mapeadas, `comparar.py` compila y
`capturar.sh` sintaxis OK. Honesto: clase E esperada, no 1:1.
Con esta tanda el bucle de las 108 imágenes queda cerrado
001–108; tabla resumen en la entrega.
