/*
 * FreeLLMAPI Android
 * Copyright (c) 2026 Dujani. Todos los derechos reservados.
 * Ver LICENSE: sin uso, copia, modificación ni distribución sin permiso
 * previo y por escrito. Los componentes de terceros conservan sus licencias.
 */
package com.dujani.freellmapi;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Cifrado de secretos locales (contraseña del motor, etc.) con una clave
 * AES-256 que vive en Android Keystore y nunca sale de él.
 *
 * Formato del texto cifrado: Base64( IV (12 bytes) || datos cifrados AES-GCM ).
 * Cada cifrado usa un IV aleatorio nuevo generado por el Keystore.
 *
 * Ningún método registra el texto plano ni el cifrado en logs.
 */
public final class Cripto {

    private static final String ALIAS = "freellmapi-app";
    private static final String TRANSFORMACION = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private Cripto() {
    }

    /** Cifra texto plano y devuelve Base64(iv+datos). */
    public static String cifrar(String plano) throws Exception {
        if (plano == null) throw new IllegalArgumentException("texto plano nulo");
        Cipher cipher = Cipher.getInstance(TRANSFORMACION);
        cipher.init(Cipher.ENCRYPT_MODE, clave());
        byte[] iv = cipher.getIV();
        if (iv == null || iv.length != IV_BYTES) {
            throw new IllegalStateException("IV inesperado del Keystore");
        }
        byte[] datos = cipher.doFinal(plano.getBytes(StandardCharsets.UTF_8));
        byte[] junto = new byte[iv.length + datos.length];
        System.arraycopy(iv, 0, junto, 0, iv.length);
        System.arraycopy(datos, 0, junto, iv.length, datos.length);
        return Base64.encodeToString(junto, Base64.NO_WRAP);
    }

    /** Descifra un texto producido por {@link #cifrar(String)}. */
    public static String descifrar(String cifrado) throws Exception {
        if (cifrado == null || cifrado.isEmpty()) {
            throw new IllegalArgumentException("texto cifrado vacío");
        }
        byte[] junto = Base64.decode(cifrado, Base64.NO_WRAP);
        if (junto.length <= IV_BYTES) {
            throw new IllegalArgumentException("texto cifrado demasiado corto");
        }
        byte[] iv = new byte[IV_BYTES];
        System.arraycopy(junto, 0, iv, 0, IV_BYTES);
        Cipher cipher = Cipher.getInstance(TRANSFORMACION);
        cipher.init(Cipher.DECRYPT_MODE, clave(), new GCMParameterSpec(TAG_BITS, iv));
        byte[] plano = cipher.doFinal(junto, IV_BYTES, junto.length - IV_BYTES);
        return new String(plano, StandardCharsets.UTF_8);
    }

    /** Obtiene la clave del Keystore, creándola la primera vez. */
    private static synchronized SecretKey clave() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(ALIAS)) {
            KeyStore.Entry entry = ks.getEntry(ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
            // Entrada de otro tipo con nuestro alias: no tocarla.
            throw new IllegalStateException("Alias de clave ocupado por otro tipo de entrada");
        }
        KeyGenerator gen = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build());
        return gen.generateKey();
    }
}
