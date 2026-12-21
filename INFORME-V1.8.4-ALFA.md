# FreeLLMAPI v1.8.4 Alfa — verificación funcional

- 1.8.4-Alfa vc186, firmada Termux CN=Dujani v3, 104.121.643 bytes, SHA-256 6ffecb23…d90fd. Instalable encima deteniendo servidor 3001. Sin release/instalar/Shizuku/emulator-5554.
- Commits main: 6cfd30b, 85e1722 (espejo Maven Google + reintentos, causa raíz 429), 77d3309, 8bbb556, 77df7e3.
- CI: 50737448321 funcional 178/180 (98,9 %), SSIM 001–020 0,299–0,4388 clase E no 1:1 (strict 19/20, Terminal no strict); 50741251833 funcional 179/180 (99,4 %); cierre en 50744739036.
- Descargas: RedDescargaTest JVM en CI y Termux: pausar/cancelar conserva parcial 65.536 B, reanudar Range 206 completa 300.000 B íntegros, progreso monótono, 100 solo al completar, 416 aceptado.
- PRÓXIMAMENTE implementados visibles en diseño 108, sin extras: Temas Oscuro/Claro/Cristal/Metal/OLED/Degradado paletas reales; Ubicación permiso+fijación real; dictado Chat RecognizerIntent es-MX; Embeddings similitud coseno/buscar similares/dimensiones/exportar JSON; Analítica Exportar resumen real. OCR sigue PRÓXIMAMENTE: sin motor OCR en APK. GGUF/ADB/iOS/root/distros sin rootfs siguen PRÓXIMAMENTE con motivo.
- Dos emuladores 16/22: no ejecutado; límite honesto: app sin cliente ADB (SPAKE2/TLS), OTG físico no emulable entre emuladores; pairing real pendiente RedMagic+aparato.
- Lista 1–22: inventario/botón/teclado/diálogos/Atrás/persistencia/segundo plano probados en emulador qemu; descargas JVM+CI; PRÓXIMAMENTE auditado; pendiente dispositivo servidor ARM64, dictado real, ubicación real, OTG/pairing, descargas en RedMagic.
- Cierre CI 50744739036: éxito completo (pruebas-cve, compilar, emulador-adb). Funcional 180/180 (100 %). SSIM 001–020: 0,294–0,4388 clase E, strict 19/20.
