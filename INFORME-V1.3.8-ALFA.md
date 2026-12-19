# FreeLLMAPI v1.3.8 Alfa — repetidos visibles prioritarios

Fecha: 2026-12-19. Base v1.3.7 (vc139). Nueva **1.3.8-Alfa, versionCode 140**,
instalable encima. Push `Dujani/FreeLLMAPI-Android` main `4a1e828`.
APK firmada en Termux sin leer contraseña (apksigner v3, certificado
`49348fd3…fc8a`): **41.865.337 bytes**, SHA-256
`1faff963ec19a47d5063288b2c0ae7073d7ae94ce125f2dc262608deaa459e8e`.
Sin release, sin instalar, sin Shizuku, sin ADB al RedMagic.
Compilación local Termux BUILD SUCCESSFUL. CI verde `50517743246` (pruebas-cve, compilar, emulador-adb con capturas; revisadas Auditoría 3 columnas y Terminal chip v1.3.8).

## Conteos antes → después (prioritarios, tras Inicio/Terminal v1.3.7)

| Categoría | Antes | Después | Borrado |
|---|---:|---:|---|
| Hallazgos | 48 máx. (23 sin filas) | 15, una/pantalla | Herramientas rápidas, Historial tile Eco Android, cabecera Historial Eco iOS, 5 chips severidad Código, listener cabecera Código, listeners de filas (contenido conservado); Red pasa a cabecera |
| Chat | 16 fijos + N | 11 fijos + N | Ver en Chat, Consultar Eco Android, chip IA Eco iOS, IA Manual Dep. USB, Manual→Chat inalámbrica |
| Servidor híbrido | 15 (19 ver todos) | 10 | Cambiar Inicio, Ver todas, Configurar origen ×3/7 |
| IA local | 6 accesos + catálogo embebido | 3 accesos + pantalla propia | Añadir/Eliminar Claves, catálogo embebido Claves, Añadir agente local |
| Iniciar/Detener | 2 + notificación | igual | Ninguno; textos «en Inicio» → «en Ajustes» |
| Terminal módulos | rejilla 8 imprecisa + menú Estilo 3 + chips Paquetes 13 + botón distro | rejilla 3 columnas con scroll preciso por tag + secciones reales | Menú Estilo/Elegir color/fuente, chips selección Paquetes, botón «Abrir sesiones/paquetes», código muerto `crearComplementos` |

Intencionales intactos: barra inferior, cabecera, acceso rápido, índice Más.
Diseño 3 columnas conservado. Sin perder funciones únicas: cada destino
sigue alcanzable una vez por pantalla.

Pendiente comprobación Dujani en RedMagic: detener servidor (puerto 3001)
antes de instalar encima de v1.3.7; recorrer Auditoría/Hallazgos, Chat,
Híbrido, IA local y Terminal módulos.
