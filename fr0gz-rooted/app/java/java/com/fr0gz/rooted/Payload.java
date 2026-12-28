package com.fr0gz.rooted;

import android.content.Context;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The mod payload (assets/payload.dat) is 12 random bytes + AES-256-GCM
 * ciphertext of a zip. Decrypting it gives the Frida injector, the menu
 * script, the bypass scripts and the native menu library. The files are
 * extracted into a private staging folder and then copied into /data/adb/gilla
 * by deploy.sh (run as root from the package's payload folder).
 */
public final class Payload {

    public static final String VERSION = "1.0.7";
    private static final String ASSET = "payload.dat";
    private static final byte[] KEY = hex("81c0e496727e54c0d5c7dacec548d0a430d00b57dbe7660425e4ff28e66d3de8");

    public static File prepare(Context context) throws Exception {
        File stage = new File(context.getFilesDir(), "payload");
        byte[] encrypted;
        try (InputStream in = context.getAssets().open(ASSET)) {
            encrypted = readAll(in);
        }
        if (encrypted.length < 29) {
            throw new IOException("bad payload");
        }
        byte[] nonce = new byte[12];
        System.arraycopy(encrypted, 0, nonce, 0, 12);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(KEY, "AES"), new GCMParameterSpec(128, nonce));
        byte[] zip = cipher.doFinal(encrypted, 12, encrypted.length - 12);

        deleteRecursive(stage);
        if (!stage.mkdirs()) {
            throw new IOException("Could not create staging directory");
        }
        try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry entry;
            byte[] buffer = new byte[128 * 1024];
            while ((entry = zin.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory()) {
                    continue;
                }
                if (name.startsWith("/") || name.contains("..")) {
                    throw new IOException("Unsafe payload path: " + name);
                }
                File target = new File(stage, name);
                File parent = target.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                try (OutputStream out = new FileOutputStream(target)) {
                    int n;
                    while ((n = zin.read(buffer)) > 0) {
                        out.write(buffer, 0, n);
                    }
                }
                zin.closeEntry();
            }
        }
        return stage;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(40 * 1024 * 1024);
        byte[] buffer = new byte[256 * 1024];
        int n;
        while ((n = in.read(buffer)) > 0) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    private static void deleteRecursive(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursive(child);
            }
        }
        file.delete();
    }

    private static byte[] hex(String text) {
        byte[] out = new byte[text.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(text.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private Payload() {
    }
}
