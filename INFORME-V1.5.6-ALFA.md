# FreeLLMAPI v1.5.6 Alfa — clonación 013–016

1.5.6-Alfa, versionCode 158, instalable encima de v1.5.5 deteniendo antes el
servidor del puerto 3001. Firmada en Termux (CN=Dujani, certificado
49348fd3…fc8a), 54.217.774 bytes, SHA-256
6864842e6aa50a1b2340a5ada422ce834f890f15e6f92600757b8694fea772cb.
Push main 3bd98ae, CI verde 50560267049. Sin release, sin instalar en el
RedMagic, sin Shizuku ni ADB a su teléfono. Dujani autorizó pese al aviso
cerrar v1.5.6 completa con push, CI y firma, y seguir sin pedir permiso.

## Reconstruido pantalla por pantalla (bucle 1:1)

- **013 Acceso del sistema**: rejilla 3×3 exacta
  (Accesibilidad/Notificaciones/Batería/Almacenamiento/Cámara/Micrófono/
  Ubicación/Superposición/Arranque), estados y acciones reales a ajustes
  del sistema; Ubicación PRÓXIMAMENTE rojo (permiso no declarado).
  Tarjeta ancha «Permisos del sistema».
- **014 Servidor híbrido**: Local/Nube/Híbrido reales con selección,
  Sincronizar, Estado, Latencia (ping real ms), Respaldo,
  Conectar/Desconectar con confirmación.
- **015 Acceso rápido**: Iniciar/Detener servidor, Chat rápido, Modelos,
  Claves, Terminal, IA local, Auditoría, Ajustes con navegación/acción y
  datos reales; editor personalizable conservado debajo.
- **016 IA local**: catálogo GGUF real con compatibilidad, descarga
  reanudable 0–100, Modelo activo, Activar/Desactivar, Compatibilidad,
  RAM y Almacenamiento reales; Inferencia PRÓXIMAMENTE rojo (falta
  runtime llama.cpp ARM64).
- 37 assets recortados exactos; referencias 013–016 en el comparador
  strict 976×2192. Resto de cada pantalla conservado debajo.

## Métricas strict 976×2192 (CI 50560267049)

| Pantalla | SSIM | PSNR | DeltaE |
|---|---|---|---|
| 013 Acceso del sistema | 0,3095 | 11,72 | 27,07 |
| 014 Servidor híbrido | 0,3378 | 12,75 | 21,87 |
| 015 Acceso rápido | 0,3311 | 11,85 | 22,83 |
| 016 IA local | 0,3026 | 11,83 | 24,73 |

Honesto: clase E aproximada, no 1:1. Captura real de Acceso del sistema
en `workspace/your_files/FreeLLMAPI v1.5.6 Acceso captura real CI
emulador.png`; APK en `workspace/your_files/FreeLLMAPI v1.5.6 Alfa.apk`.

## Pendiente

Comprobación de Dujani en su RedMagic (detener servidor 3001 antes de
instalar encima). Siguiente del bucle: 017 Auditoría en adelante como
v1.5.7, continuidad automática sin pedir permiso.
