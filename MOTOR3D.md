# Motor 3D real — Filament directo (sin SceneView)

Integración aislada creada el 2026-12-19. Archivos nuevos, sin tocar
`MainActivity` ni `build.gradle` (la integración la hace el agente principal):

| Archivo | Qué es |
|---|---|
| `src/com/dujani/freellmapi/Motor3D.java` | Vista 3D Java pura sobre Filament + gltfio |
| `assets/models/omega-core.glb` | Modelo glTF 2.0 binario generado proceduralmente |
| `MOTOR3D.md` | Esta nota |

## Por qué Filament directo y no SceneView

SceneView (el envoltorio habitual de Filament) es hoy una API **declarativa de
Jetpack Compose en Kotlin** (`io.github.sceneview:sceneview:4.x`): su uso en
Android Views exige meter un `ComposeView`, y la versión actual pide además
Kotlin 2.3+, `compileSdk 37` y AGP 9.4. Este proyecto es **Java Views sin
AndroidX/Kotlin/Compose** (minSdk 31, target 36, AGP 8.10.1), así que SceneView
obligaría a introducir todo ese stack solo para una vista.

Filament, en cambio, tiene API Java/JNI oficial para Android y funciona con un
`SurfaceView` clásico mediante `UiHelper`
(`com.google.android.filament.android.UiHelper`). Es el mismo motor de
renderizado PBR que usa SceneView por debajo, sin capas intermedias.

## Versiones (Maven Central, verificadas el 2026-12-19)

```gradle
// build.gradle del módulo app — AÑADIR al integrar (no hecho en esta tarea)
dependencies {
    implementation 'com.google.android.filament:filament-android:1.82.0'
    implementation 'com.google.android.filament:gltfio-android:1.82.0'
}
```

- `filament-android` 1.82.0: motor de renderizado PBR (Engine, Renderer,
  Scene, View, Camera, luces, Skybox, UiHelper).
- `gltfio-android` 1.82.0: cargador glTF/GLB (`AssetLoader`,
  `UbershaderProvider`, `ResourceLoader`); depende de `filament-android`.
- No se usa `filament-utils-android` (utilidades Kotlin/KTX: innecesarias y
  arrastran Kotlin) ni `filamat-android` (compilador de materiales en tiempo
  de ejecución: los materiales del GLB los resuelve el ubershader de gltfio).
- Repositorio: `mavenCentral()` ya está declarado en `ci/settings.gradle`.
- Bytecode Java 17: compatible con `compileOptions` 17 del proyecto.
- ABI: el proyecto filtra `arm64-v8a`, así que solo se empaqueta el
  `libfilament-jni.so` de esa ABI. El aumento de tamaño de la APK hay que
  medirlo tras integrar; no se afirma ninguna cifra sin compilar.

### ⚠ Aviso de toolchain: compileSdk

La documentación de SceneView indica que **Filament 1.76+ declara
`minCompileSdk 37`**. Este proyecto compila con `compileSdk 36` y AGP 8.10.1,
así que al añadir la dependencia 1.82.0 el chequeo de metadatos AAR puede
detener la compilación. Opciones al integrar, a decidir por el agente
principal con Dujani:

1. Subir `compileSdk` a 37 (probablemente exige también subir AGP; el
   `targetSdk` puede quedarse en 36).
2. Si el chequeo lo permite, suprimirlo y comprobar que compila y corre.
3. Bajar Filament a una versión anterior a 1.76 compatible con compileSdk 36
   (la API usada en `Motor3D.java` es estable desde hace muchas versiones).

En esta tarea aislada **no se compiló** (no se tocan `build.gradle` ni
`MainActivity`), así que este punto queda pendiente de verificación real en
CI/Termux y en el RedMagic.

## Licencia

Filament y gltfio son de Google, licencia **Apache-2.0** (uso comercial
permitido, con aviso). El modelo `omega-core.glb` es procedural propio de
este proyecto. Al integrar, conviene añadir la entrada de Filament a los
avisos de terceros (`assets/licenses/` ya contiene `Apache-2.0.txt`; falta
referenciar Filament en `NOTICES.txt`/`Licencias.java`, fuera del alcance de
esta tarea).

## Uso

```java
// En cualquier pantalla Java Views (p. ej. Inicio o Temas):
contenedor.addView(Motor3D.crear(this, 220)); // 220 = alto en dp
// o Motor3D.crear(this) para el alto por defecto (220 dp)
```

`Motor3D.crear(Context, int altoDp)` devuelve una `View` de ancho completo:

- `SurfaceView` opaca con `UiHelper` (swap chain creada/destruida en los
  callbacks `onNativeWindowChanged`/`onDetachedFromSurface`, viewport y
  proyección de cámara en `onResized`).
- `Engine`, `Renderer`, `Scene`, `View`, `Camera` (exposición fotográfica,
  FOV vertical 40°) y `Skybox` con el color `Tema.fondo` vigente.
- Dos luces direccionales PBR: clave cian-blanca (100 000 lux) y relleno
  violeta (45 000 lux), sin sombras.
- Carga real de `assets/models/omega-core.glb` con gltfio
  (`AssetLoader` + `UbershaderProvider` + `ResourceLoader`).
- Rotación animada con `Choreographer`: giro Y continuo + balanceo X suave,
  aplicada al nodo raíz con `TransformManager`. `beginFrame(swapChain,
  frameTimeNs)` / `render` / `endFrame` por fotograma.
- Ciclo de vida: al adjuntarse inicia Filament y el bucle; al desadjuntarse
  para el bucle, desvincula `UiHelper` y libera activo, materiales, skybox,
  cámara, vista, escena, renderer y motor. Si la misma vista se vuelve a
  adjuntar, reinicia limpiamente.
- **Reserva honesta**: si Filament, el GLB o la superficie fallan (p. ej.
  GPU sin OpenGL ES 3.0/Vulkan), no se finge el 3D: se muestra un texto con
  «Motor 3D (Filament) no disponible en este dispositivo» y la clase/mensaje
  del error real, también registrado en logcat con la etiqueta `Motor3D`.

Nota de rendimiento: cada vista crea su propio `Engine`; usar una por
pantalla visible, no una por tarjeta de una lista larga.

## Modelo `omega-core.glb`

Generado proceduralmente con Python (sin descargas ni recursos de terceros):

- Núcleo: icosaedro facetado (20 triángulos, normales planas) cian metálico
  con emisión.
- Anillo principal: toroide violeta metálico (72×18 segmentos, inclinado 72°).
- Anillo secundario: toroide cian emisivo (72×12, inclinado −38°).
- Materiales PBR metallic-roughness de glTF 2.0, sin texturas.
- 112 428 bytes, SHA-256
  `38142700a4e402a53427faa32d3705dbd41b52d97fcd863d0fa3d99a4ab534e7`.

Verificación realizada parseando el GLB: cabecera `glTF` v2 con longitud
total exacta, chunk JSON (`0x4E4F534A`) parseado con `json.loads` (asset
2.0, 4 nodos, 3 mallas, 3 materiales, 9 accessors, 9 bufferViews), chunk
BIN (`0x004E4942`) de 109 584 bytes coincidiendo con `buffers[0].byteLength`,
y todos los bufferViews dentro del buffer. No se ha renderizado aún en un
dispositivo: eso queda para la comprobación de Dujani tras integrar.
