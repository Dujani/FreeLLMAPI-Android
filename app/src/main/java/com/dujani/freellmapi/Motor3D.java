/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 *
 * Motor 3D real con Google Filament (Apache-2.0) en Java puro, sin
 * AndroidX/Kotlin/Compose. Ver MOTOR3D.md para versiones, licencia y uso.
 * Dependencias que debe declarar build.gradle (no se tocan desde aquí):
 *   implementation 'com.google.android.filament:filament-android:1.82.0'
 *   implementation 'com.google.android.filament:gltfio-android:1.82.0'
 */
package com.dujani.freellmapi;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.util.Log;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.google.android.filament.Camera;
import com.google.android.filament.Engine;
import com.google.android.filament.EntityManager;
import com.google.android.filament.Filament;
import com.google.android.filament.LightManager;
import com.google.android.filament.Renderer;
import com.google.android.filament.Scene;
import com.google.android.filament.Skybox;
import com.google.android.filament.SwapChain;
import com.google.android.filament.TransformManager;
import com.google.android.filament.Viewport;
import com.google.android.filament.android.UiHelper;
import com.google.android.filament.gltfio.AssetLoader;
import com.google.android.filament.gltfio.FilamentAsset;
import com.google.android.filament.gltfio.ResourceLoader;
import com.google.android.filament.gltfio.UbershaderProvider;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Vista 3D real (Filament + gltfio) que carga {@code assets/models/omega-core.glb}
 * y lo rota de forma animada con Choreographer.
 *
 * <p>Uso desde MainActivity (Java Views, sin AndroidX):
 * <pre>{@code
 * contenedor.addView(Motor3D.crear(this, 220));
 * }</pre>
 *
 * <p>Si Filament, el GLB o la superficie fallan en el dispositivo, se muestra
 * un texto de reserva con el motivo real en vez de fingir el 3D.
 */
public final class Motor3D {

    private static final String TAG = "Motor3D";
    private static final String MODELO = "models/omega-core.glb";
    private static volatile boolean filamentListo = false;

    private Motor3D() {
    }

    /** Vista 3D de 220 dp de alto, ancho completo. */
    public static View crear(Context c) {
        return crear(c, 220);
    }

    /**
     * Vista 3D de {@code altoDp} dp de alto y ancho completo, lista para
     * añadir a cualquier contenedor. Nunca lanza: ante un fallo devuelve el
     * texto de reserva con el motivo.
     */
    public static View crear(Context c, int altoDp) {
        FrameLayout caja = new FrameLayout(c);
        caja.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, altoDp)));
        caja.setBackgroundColor(Tema.fondo);

        TextView reserva = new TextView(c);
        reserva.setGravity(Gravity.CENTER);
        reserva.setTextColor(Tema.tenue);
        reserva.setTextSize(11 * Tema.escalaTexto);
        int pad = Ui.dp(c, 16);
        reserva.setPadding(pad, pad, pad, pad);
        reserva.setVisibility(View.GONE);
        caja.addView(reserva, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        try {
            Vista3D vista = new Vista3D(c);
            vista.alFallar = motivo -> {
                reserva.setText("Motor 3D (Filament) no disponible en este dispositivo.\n" + motivo);
                reserva.setVisibility(View.VISIBLE);
                vista.setVisibility(View.GONE);
            };
            caja.addView(vista, 0, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (Throwable t) {
            Log.w(TAG, "No se pudo crear la vista 3D", t);
            reserva.setText("Motor 3D (Filament) no disponible en este dispositivo.\n"
                    + t.getClass().getSimpleName() + ": " + String.valueOf(t.getMessage()));
            reserva.setVisibility(View.VISIBLE);
        }
        return caja;
    }

    private static void asegurarFilament() {
        if (!filamentListo) {
            synchronized (Motor3D.class) {
                if (!filamentListo) {
                    Filament.init();
                    System.loadLibrary("gltfio-jni");
                    filamentListo = true;
                }
            }
        }
    }

    private static byte[] leerAsset(Context c, String ruta) throws Exception {
        try (InputStream in = c.getAssets().open(ruta);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    /** sRGB 0..1 a lineal, que es lo que espera el Skybox de Filament. */
    private static float lineal(float srgb) {
        return srgb <= 0.04045f ? srgb / 12.92f
                : (float) Math.pow((srgb + 0.055f) / 1.055f, 2.4);
    }

    /** SurfaceView con el ciclo de vida completo de Filament. */
    private static final class Vista3D extends SurfaceView
            implements Choreographer.FrameCallback {

        interface AlFallar {
            void fallar(String motivo);
        }

        AlFallar alFallar;

        private UiHelper uiHelper;
        private Engine engine;
        private Renderer renderer;
        private Scene scene;
        private com.google.android.filament.View view;
        private Camera camera;
        private int cameraEntity;
        private Skybox skybox;
        private SwapChain swapChain;
        private UbershaderProvider materialProvider;
        private AssetLoader assetLoader;
        private FilamentAsset asset;
        private final int[] luces = new int[2];
        private boolean adjunta = false;
        private boolean fallida = false;
        private long inicioNs = 0L;
        private boolean primerFotograma = false;

        Vista3D(Context c) {
            super(c);
            getHolder().setFormat(PixelFormat.OPAQUE);
            setBackgroundColor(Tema.fondo);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            adjunta = true;
            if (fallida) return;
            // Inicializar Filament tras el primer fotograma de la pantalla:
            // en arranque en frio no debe bloquear ni ennegrecer la ventana.
            postDelayed(() -> {
                if (!adjunta || fallida) return;
                try {
                    if (engine == null) iniciar();
                    uiHelper.attachTo(this);
                    Choreographer.getInstance().postFrameCallback(this);
                } catch (Throwable t) {
                    fallar(t);
                }
            }, 800);
        }

        @Override
        protected void onDetachedFromWindow() {
            adjunta = false;
            Choreographer.getInstance().removeFrameCallback(this);
            try {
                if (uiHelper != null) uiHelper.detach();
            } catch (Throwable t) {
                Log.w(TAG, "UiHelper.detach", t);
            }
            liberar();
            super.onDetachedFromWindow();
        }

        private void iniciar() throws Exception {
            asegurarFilament();
            engine = Engine.create(Engine.Backend.OPENGL);
            renderer = engine.createRenderer();
            scene = engine.createScene();
            view = engine.createView();
            cameraEntity = EntityManager.get().create();
            camera = engine.createCamera(cameraEntity);
            camera.setExposure(16.0f, 1.0f / 125.0f, 100.0f);
            camera.lookAt(0.0, 0.45, 3.6, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0);
            view.setScene(scene);
            view.setCamera(camera);
            view.setAntiAliasing(com.google.android.filament.View.AntiAliasing.FXAA);

            // Fondo opaco con el color de fondo del tema vigente.
            skybox = new Skybox.Builder()
                    .color(0.004f, 0.016f, 0.055f, 1.0f)
                    .build(engine);
            scene.setSkybox(skybox);

            // Luz clave cian-blanca y relleno violeta, direccionales PBR.
            luces[0] = EntityManager.get().create();
            new LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(0.85f, 0.97f, 1.0f)
                    .intensity(100000.0f)
                    .direction(-0.55f, -0.8f, -0.45f)
                    .castShadows(false)
                    .build(engine, luces[0]);
            scene.addEntity(luces[0]);
            luces[1] = EntityManager.get().create();
            new LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(0.62f, 0.35f, 1.0f)
                    .intensity(45000.0f)
                    .direction(0.7f, 0.25f, -0.6f)
                    .castShadows(false)
                    .build(engine, luces[1]);
            scene.addEntity(luces[1]);

            // Modelo GLB real desde assets, con materiales ubershader de gltfio.
            materialProvider = new UbershaderProvider(engine);
            assetLoader = new AssetLoader(engine, materialProvider, EntityManager.get());
            byte[] glb = leerAsset(getContext(), MODELO);
            ByteBuffer buffer = ByteBuffer.allocateDirect(glb.length);
            buffer.put(glb);
            buffer.position(0);
            asset = assetLoader.createAsset(buffer);
            if (asset == null) throw new IllegalStateException("gltfio no pudo crear el activo " + MODELO);
            ResourceLoader resourceLoader = new ResourceLoader(engine);
            resourceLoader.loadResources(asset);
            asset.releaseSourceData();
            scene.addEntities(asset.getEntities());

            uiHelper = new UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK);
            uiHelper.setRenderCallback(new UiHelper.RendererCallback() {
                @Override
                public void onNativeWindowChanged(Surface surface) {
                    try {
                        if (swapChain != null) engine.destroySwapChain(swapChain);
                        swapChain = engine.createSwapChain(surface);
                        Log.i(TAG, "SwapChain creado");
                    } catch (Throwable t) {
                        fallar(t);
                    }
                }

                @Override
                public void onDetachedFromSurface() {
                    try {
                        if (swapChain != null) {
                            engine.destroySwapChain(swapChain);
                            swapChain = null;
                        }
                    } catch (Throwable t) {
                        Log.w(TAG, "destroySwapChain", t);
                    }
                }

                @Override
                public void onResized(int width, int height) {
                    if (width <= 0 || height <= 0) return;
                    view.setViewport(new Viewport(0, 0, width, height));
                    Log.i(TAG, "Viewport " + width + "x" + height);
                    camera.setProjection(40.0, (double) width / (double) height,
                            0.1, 50.0, Camera.Fov.VERTICAL);
                }
            });
            inicioNs = 0L;
        }

        @Override
        public void doFrame(long frameTimeNs) {
            if (!adjunta || fallida) return;
            Choreographer.getInstance().postFrameCallback(this);
            if (engine == null || swapChain == null || uiHelper == null
                    || !uiHelper.isReadyToRender()) {
                return;
            }
            try {
                if (inicioNs == 0L) inicioNs = frameTimeNs;
                double segundos = (frameTimeNs - inicioNs) / 1_000_000_000.0;
                rotarModelo(segundos);
                if (renderer.beginFrame(swapChain, frameTimeNs)) {
                    if (!primerFotograma) { primerFotograma = true; Log.i(TAG, "Primer fotograma 3D renderizado"); }
                    renderer.render(view);
                    renderer.endFrame();
                }
            } catch (Throwable t) {
                fallar(t);
            }
        }

        /** Rotación continua del nodo raíz: giro Y + inclinación X suave. */
        private void rotarModelo(double segundos) {
            if (asset == null) return;
            TransformManager tm = engine.getTransformManager();
            int instancia = tm.getInstance(asset.getRoot());
            if (instancia == 0) return;
            double ay = segundos * 0.65;                       // giro principal
            double ax = 0.38 + Math.sin(segundos * 0.45) * 0.14; // balanceo
            float cy = (float) Math.cos(ay), sy = (float) Math.sin(ay);
            float cx = (float) Math.cos(ax), sx = (float) Math.sin(ax);
            // Matriz columna-mayor Ry * Rx (la que espera TransformManager).
            float[] m = new float[]{
                    cy, 0f, -sy, 0f,
                    sy * sx, cx, cy * sx, 0f,
                    sy * cx, -sx, cy * cx, 0f,
                    0f, 0f, 0f, 1f
            };
            tm.setTransform(instancia, m);
        }

        private void fallar(Throwable t) {
            if (fallida) return;
            fallida = true;
            Log.w(TAG, "Motor 3D no disponible", t);
            Choreographer.getInstance().removeFrameCallback(this);
            liberar();
            if (alFallar != null) {
                alFallar.fallar(t.getClass().getSimpleName() + ": "
                        + String.valueOf(t.getMessage()));
            }
        }

        /** Libera todo Filament; la vista puede volver a adjuntarse y reiniciar. */
        private void liberar() {
            try {
                if (engine != null && swapChain != null) engine.destroySwapChain(swapChain);
            } catch (Throwable ignored) {
            }
            swapChain = null;
            if (engine == null) return;
            try {
                if (asset != null && assetLoader != null) assetLoader.destroyAsset(asset);
            } catch (Throwable ignored) {
            }
            asset = null;
            try {
                if (assetLoader != null) assetLoader.destroy();
            } catch (Throwable ignored) {
            }
            assetLoader = null;
            try {
                if (materialProvider != null) materialProvider.destroyMaterials();
            } catch (Throwable ignored) {
            }
            materialProvider = null;
            try {
                if (skybox != null) engine.destroySkybox(skybox);
            } catch (Throwable ignored) {
            }
            skybox = null;
            try {
                engine.destroyCameraComponent(cameraEntity);
            } catch (Throwable ignored) {
            }
            EntityManager.get().destroy(cameraEntity);
            for (int luz : luces) {
                if (luz != 0) EntityManager.get().destroy(luz);
            }
            luces[0] = 0;
            luces[1] = 0;
            try {
                if (view != null) engine.destroyView(view);
            } catch (Throwable ignored) {
            }
            view = null;
            try {
                if (scene != null) engine.destroyScene(scene);
            } catch (Throwable ignored) {
            }
            scene = null;
            try {
                if (renderer != null) engine.destroyRenderer(renderer);
            } catch (Throwable ignored) {
            }
            renderer = null;
            camera = null;
            try {
                engine.destroy();
            } catch (Throwable ignored) {
            }
            engine = null;
            uiHelper = null;
        }
    }
}
