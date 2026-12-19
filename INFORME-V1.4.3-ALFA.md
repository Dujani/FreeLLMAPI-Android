# FreeLLMAPI v1.4.3 Alfa — agente de pantalla, mapeo forense total, IA seleccionable

Fecha: 2026-12-19. Base v1.4.2 (vc144). Nueva **1.4.3-Alfa, versionCode 145**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `ee91234`.
CI verde **`50525200021`** (pruebas-cve, compilar, emulador-adb con 40 capturas).
APK firmada en Termux sin leer ni mostrar la contraseña (apksigner v3,
certificado `49348fd3…fc8a`): **41.873.454 bytes**, SHA-256
`bdde43ba8d948c14846b4a96092655edb8561471b82ab0b864e334621eea32af`.
Sin release, sin instalar, sin Shizuku, sin ADB al RedMagic.

## Agente de pantalla (Más → Agente de pantalla)

Trabaja sobre el árbol de vistas real de la propia app: describe la
pantalla actual (textos y pulsables), comandos `describe`, `pulsables`,
`ir a <apartado>`, `pulsa <texto>`, `mapea`, `diseño`. Sin visión fingida:
la captura/visión y accesibilidad van en v1.4.5 con permisos que activa
Dujani en su RedMagic.

## Mapeo forense de TODA la app

Catálogo de **53/53 apartados**: 20 rutas, 15 módulos de Auditoría,
3 modos de Terminal, subapartados de Terminal/Multimedia, motores
(Node 3001, Filament 1.71.6, proot/Termux interno, GLOBAL CVE) y sistema
(actualizador, widget/flotante). Cada apartado con navegación, función,
estados/datos y permisos/motor. El JSON exportado (copiar al portapapeles)
incluye además en vivo: versión/paquete, permisos del manifiesto con
concedido o no, componentes (actividades/servicios/receptores/proveedores),
estado de motores, nombres de claves de preferencias (nunca valores),
tokens de diseño vigentes y árbol completo de la pantalla actual
(clase, texto, posición/tamaño en dp, rellenos, visible/activado/pulsable,
tipografía, color, fondo, elevación, jerarquía).

## IA seleccionable para analizar el mapeo

- **FreeLLMAPI**: análisis real vía Api.chat con el motor local si está activo.
- **IA online**: PRÓXIMAMENTE rojo — falta cliente directo con clave del
  proveedor; hoy las claves las usa el motor.
- **IA local**: PRÓXIMAMENTE rojo — falta runtime llama.cpp ARM64.
La selección se guarda (ia_mapeo). Nada se finge.

## Registro de diseño editable

`Diseno.java`: 27 tokens (colores Tema/Omega, radio, escala de texto,
densidad, relieve, barra, fondo, rellenos/márgenes de tarjeta, alto y
rellenos de botón, tamaño de botón, grosor de borde) con sobrescrituras
JSON global/por apartado aplicadas en vivo; Editor de diseño en Más.
La ampliación del editor (ámbitos por módulo, archivo, vista previa) y el
icono principal elegido (Icono 4, transparente) van en v1.4.4.

Pendiente comprobación Dujani en RedMagic: instalar encima de v1.4.2
(detener servidor 3001 antes), Más → Agente de pantalla: describe, ir a
un apartado, mapea (JSON copiado), analizar con FreeLLMAPI con motor activo.
