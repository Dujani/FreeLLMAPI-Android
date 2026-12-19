/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Servicio de accesibilidad del agente de pantalla (v1.4.5). Solo actúa
 * si Dujani lo activa en Ajustes de Android; sin root Android limita
 * contraseñas, huella, pagos y datos privados de otras apps, y eso se
 * dice tal cual en la pantalla del agente. Lee el árbol de la ventana
 * activa, pulsa nodos por texto y hace acciones globales (atrás/inicio).
 */
public class AgenteAccesibilidad extends AccessibilityService {

    public static volatile AgenteAccesibilidad instancia;

    @Override
    protected void onServiceConnected() {
        instancia = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Sin registro continuo: el agente lee bajo demanda.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        instancia = null;
        return super.onUnbind(intent);
    }

    public static boolean activo() {
        return instancia != null;
    }

    /** Textos visibles de la ventana activa de cualquier app. */
    public List<String> textosVentana(boolean soloPulsables) {
        List<String> out = new ArrayList<>();
        AccessibilityNodeInfo raiz = getRootInActiveWindow();
        if (raiz != null) recoger(raiz, soloPulsables, out, 0);
        return out;
    }

    private void recoger(AccessibilityNodeInfo n, boolean soloPulsables,
                         List<String> out, int profundidad) {
        if (n == null || profundidad > 20) return;
        CharSequence t = n.getText();
        if (t == null) t = n.getContentDescription();
        if (t != null && t.toString().trim().length() > 0
                && (!soloPulsables || n.isClickable())) {
            out.add(t.toString().trim());
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            recoger(n.getChild(i), soloPulsables, out, profundidad + 1);
        }
    }

    /** Pulsa el primer nodo cuyo texto/descripción contenga el fragmento. */
    public boolean pulsarPorTexto(String fragmento) {
        AccessibilityNodeInfo raiz = getRootInActiveWindow();
        if (raiz == null) return false;
        AccessibilityNodeInfo nodo = buscar(raiz, fragmento.toLowerCase(), 0);
        if (nodo == null) return false;
        AccessibilityNodeInfo actual = nodo;
        while (actual != null && !actual.isClickable()) actual = actual.getParent();
        return actual != null
                && actual.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    private AccessibilityNodeInfo buscar(AccessibilityNodeInfo n, String fragmento,
                                         int profundidad) {
        if (n == null || profundidad > 20) return null;
        CharSequence t = n.getText();
        if (t == null) t = n.getContentDescription();
        if (t != null && t.toString().toLowerCase().contains(fragmento)) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo r = buscar(n.getChild(i), fragmento, profundidad + 1);
            if (r != null) return r;
        }
        return null;
    }

    public boolean atras() {
        return performGlobalAction(GLOBAL_ACTION_BACK);
    }

    public boolean inicio() {
        return performGlobalAction(GLOBAL_ACTION_HOME);
    }
}
