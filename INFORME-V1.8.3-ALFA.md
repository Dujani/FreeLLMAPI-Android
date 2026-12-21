# FreeLLMAPI v1.8.3 Alfa — solo diseño imagen 108

1.8.3-Alfa vc185, instalable encima deteniendo servidor 3001.
Corrección Dujani: todo botón/opción no presente en la imagen se
ELIMINA de vista y acceso; no se reubica ni se esconde en controles.

## Eliminados por pantalla (filas/módulos extra v1.8.0-1.8.2)
- 001 Servidor Android, Acceso, Familia Endpoints, Detalle del servidor
- 002 Gestiona y enrutamiento, Catálogo de modelos
- 004 Tus proveedores, Añadir clave (fila)
- 006 Generar (fila); 021-026 Modelo y acciones
- 007 Resumen y endpoint, Android local, Agentes conectados, Cómo conectar
- 008 Actividad y proveedores, Salud y cuotas
- 009 stats, Filtros/buscar, Todos-Info-Éxito-Aviso-Error,
  Copiar/Exportar/Limpiar/Pausar, Consola, Diagnóstico del motor
- 010 Servidor y seguridad, Sistema y datos; 011 Licencias (fila)
- 012 Personalización; 013 Modo de acceso, Identidad UID, Capacidades
- 014 Combinaciones, Familia/endpoints/proveedores
- 015 Personalizar accesos; 016 Modelos GGUF
- 017 Categorías de Auditoría; 018 Distribución, Termux interno
- 019 Comando e IA, Accesibilidad y captura, Pruebas internas
- 020 Ámbito y vista previa, Ejemplo 3D, Tokens editables, Código/JSON
- 027-108 módulos/detalle/selector/distribuciones/módulo real de
  envolverViejo (Android, iOS, Red, Web, Linux/Windows/Código/Nube,
  ADB, USB, Hallazgos, Plan, Flujo, Aplicaciones, APK, Ecosistemas,
  Dispositivo, Root-IA, IPA-Jailbreak-iOS, Firma, Estilo/API/Boot/
  Tasker/Float/Widget/Colores/Fuentes, distribuciones, diálogos)

Mecanismo: filaSub/envolverViejo eliminan el bloque y no dejan acceso.
Verificación: dump robusto reintento XML vacío, alcance exacto fila
017/018, ausencia de fila extra comprobada en CI.
