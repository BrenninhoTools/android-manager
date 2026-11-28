package androidmanager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

public class Shell {

    private static final String[] SU_PATHS = {
        "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su", "/system/sbin/su",
        "/vendor/bin/su", "/data/local/su", "/data/local/bin/su", "/data/local/xbin/su",
        "/debug_ramdisk/su", "/system_ext/bin/su"
    };

    private static volatile Boolean rootGranted = null;

    private static final class Reader extends Thread {
        private final InputStream stream;
        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        private final int limit;

        Reader(InputStream stream, int limit) {
            this.stream = stream;
            this.limit = limit;
            setDaemon(true);
        }

        @Override
        public void run() {
            byte[] chunk = new byte[8192];
            try {
                int read;
                while ((read = stream.read(chunk)) != -1) {
                    synchronized (buffer) {
                        int room = limit - buffer.size();
                        if (room > 0)
                            buffer.write(chunk, 0, Math.min(room, read));
                    }
                }
            } catch (Exception e) {
            }
        }

        String text() {
            synchronized (buffer) {
                return new String(buffer.toByteArray(), Charset.forName("UTF-8"));
            }
        }
    }

    private static boolean finished(Process process) {
        try {
            process.exitValue();
            return true;
        } catch (IllegalThreadStateException e) {
            return false;
        }
    }

    private static String run(String command, String input, boolean root, int timeoutMs, Jobs.Handle handle) {
        JSONObject json = new JSONObject();
        long start = System.currentTimeMillis();
        Process process = null;

        try {
            List<String> args = new ArrayList<>();
            if (root) {
                args.add("su");
                args.add("-c");
            } else {
                args.add("sh");
                args.add("-c");
            }
            args.add(command == null ? "" : command);

            ProcessBuilder builder = new ProcessBuilder(args);
            if (Utils.context() != null)
                builder.directory(Utils.context().getFilesDir());

            process = builder.start();
            final Process running = process;
            if (handle != null)
                handle.onCancel(running::destroy);

            Reader out = new Reader(process.getInputStream(), 4 * 1024 * 1024);
            Reader err = new Reader(process.getErrorStream(), 1024 * 1024);
            out.start();
            err.start();

            OutputStream stdin = process.getOutputStream();
            try {
                if (input != null && !input.isEmpty())
                    stdin.write(input.getBytes(Charset.forName("UTF-8")));
                stdin.flush();
            } catch (Exception e) {
            } finally {
                try {
                    stdin.close();
                } catch (Exception e) {
                }
            }

            boolean timedOut = false;
            long deadline = timeoutMs > 0 ? start + timeoutMs : Long.MAX_VALUE;
            while (!finished(process)) {
                if (System.currentTimeMillis() >= deadline || Thread.currentThread().isInterrupted()) {
                    timedOut = true;
                    process.destroy();
                    break;
                }
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    timedOut = true;
                    process.destroy();
                    break;
                }
            }

            out.join(500);
            err.join(500);

            int code = -1;
            try {
                code = process.exitValue();
            } catch (Exception e) {
            }

            json.put("command", command);
            json.put("root", root);
            json.put("exitCode", code);
            json.put("success", code == 0 && !timedOut);
            json.put("timedOut", timedOut);
            json.put("output", out.text());
            json.put("error", err.text());
            json.put("duration", System.currentTimeMillis() - start);
        } catch (Exception e) {
            try {
                json.put("command", command);
                json.put("root", root);
                json.put("exitCode", -1);
                json.put("success", false);
                json.put("timedOut", false);
                json.put("output", "");
                json.put("error", e.toString());
                json.put("duration", System.currentTimeMillis() - start);
            } catch (Exception ignored) {
            }
        } finally {
            if (process != null && !finished(process))
                process.destroy();
        }
        return json.toString();
    }

    public static String exec(String command, String input, boolean root, int timeoutMs) {
        return run(command, input, root, timeoutMs, null);
    }

    public static int execAsync(final String command, final String input, final boolean root, final int timeoutMs) {
        return Jobs.submit(handle -> {
            String result = run(command, input, root, timeoutMs, handle);
            if (root) {
                try {
                    JSONObject json = new JSONObject(result);
                    if (command != null && command.trim().equals("id") && !json.optBoolean("timedOut"))
                        rootGranted = json.optInt("exitCode", -1) == 0 && json.optString("output").contains("uid=0");
                } catch (Exception e) {
                }
            }
            return result;
        });
    }

    public static boolean hasSuBinary() {
        for (String path : SU_PATHS)
            if (new File(path).exists())
                return true;

        String env = System.getenv("PATH");
        if (env != null)
            for (String dir : env.split(":"))
                if (!dir.isEmpty() && new File(dir, "su").exists())
                    return true;

        return false;
    }

    public static int isRootGranted() {
        Boolean value = rootGranted;
        return value == null ? -1 : (value ? 1 : 0);
    }

    public static String which(String binary) {
        if (binary == null || binary.isEmpty())
            return "";

        String env = System.getenv("PATH");
        if (env == null)
            env = "/system/bin:/system/xbin:/vendor/bin";

        for (String dir : env.split(":")) {
            File file = new File(dir, binary);
            if (file.exists() && file.canExecute())
                return file.getAbsolutePath();
        }
        return "";
    }

    public static String getProp(String key) {
        if (key == null || key.isEmpty() || !key.matches("[A-Za-z0-9._\\-]+"))
            return "";

        try {
            JSONObject json = new JSONObject(run("getprop " + key, null, false, 3000, null));
            return json.optString("output").trim();
        } catch (Exception e) {
            return "";
        }
    }

    public static String getProps() {
        JSONObject props = new JSONObject();
        try {
            JSONObject json = new JSONObject(run("getprop", null, false, 5000, null));
            Matcher matcher = Pattern.compile("^\\[(.*?)\\]: \\[(.*)\\]$", Pattern.MULTILINE).matcher(json.optString("output"));
            while (matcher.find())
                props.put(matcher.group(1), matcher.group(2));
        } catch (Exception e) {
        }
        return props.toString();
    }

    public static String getEnv() {
        JSONObject json = new JSONObject();
        try {
            for (java.util.Map.Entry<String, String> entry : System.getenv().entrySet())
                json.put(entry.getKey(), entry.getValue());
        } catch (Exception e) {
        }
        return json.toString();
    }
}
