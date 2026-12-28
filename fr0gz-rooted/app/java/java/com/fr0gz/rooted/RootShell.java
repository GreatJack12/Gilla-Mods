package com.fr0gz.rooted;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/**
 * Runs one shell command through the headset's root manager (KernelSU/SukiSU,
 * Magisk, APatch or a plain su). The first su binary that can start a process
 * wins; other candidates are not tried after that, so the root prompt is only
 * shown once per call.
 */
public final class RootShell {

    public static final class Result {
        public final boolean ran;
        public final int exit;
        public final String output;

        Result(boolean ran, int exit, String output) {
            this.ran = ran;
            this.exit = exit;
            this.output = output == null ? "" : output;
        }

        public boolean contains(String text) {
            return output.contains(text);
        }
    }

    private static final String[] SU_PATHS = {
        "/data/adb/ksu/bin/su",
        "/data/adb/magisk/su",
        "/data/adb/ap/bin/su",
        "/data/adb/su/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/debug_ramdisk/su",
    };

    public static Result run(String command, int timeoutSeconds) {
        for (String path : SU_PATHS) {
            File file = new File(path);
            if (!file.exists() || !file.canExecute()) {
                continue;
            }
            Result r = exec(path, command, timeoutSeconds);
            if (r != null) {
                return r;
            }
        }
        Result r = exec("su", command, timeoutSeconds);
        if (r != null) {
            return r;
        }
        return new Result(false, -1, "Root binary (su) not found");
    }

    private static Result exec(String su, String command, int timeoutSeconds) {
        Process process = null;
        try {
            ProcessBuilder builder = new ProcessBuilder(su, "-c", command);
            builder.redirectErrorStream(true);
            process = builder.start();
            final InputStream in = process.getInputStream();
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thread reader = new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        byte[] buffer = new byte[8192];
                        int n;
                        while ((n = in.read(buffer)) > 0) {
                            out.write(buffer, 0, n);
                        }
                    } catch (IOException ignored) {
                        // stream closed
                    }
                }
            });
            reader.setDaemon(true);
            reader.start();
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return new Result(true, -1,
                    "Timed out waiting for root command (approve the root prompt if it asks).");
            }
            reader.join(2000);
            String text = out.toString();
            return new Result(true, process.exitValue(), text.trim());
        } catch (IOException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
            return new Result(true, -1, "Root command interrupted.");
        }
    }
}
