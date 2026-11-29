package androidmanager;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class Downloader {

    public static final int STATE_UNKNOWN = -1;
    public static final int STATE_QUEUED = 0;
    public static final int STATE_RUNNING = 1;
    public static final int STATE_DONE = 2;
    public static final int STATE_FAILED = 3;
    public static final int STATE_CANCELLED = 4;

    private static final int BUFFER = 64 * 1024;
    private static final int MAX_REDIRECTS = 8;

    private static final AtomicInteger counter = new AtomicInteger(0);
    private static final ConcurrentHashMap<Integer, Task> tasks = new ConcurrentHashMap<>();
    private static ExecutorService executor = null;
    private static int maxParallel = 3;

    private static class Task {
        final int id;
        final String url;
        final File target;
        final String headers;
        final boolean resume;
        volatile int state = STATE_QUEUED;
        volatile long loaded = 0;
        volatile long total = -1;
        volatile int status = 0;
        volatile String error = "";
        volatile boolean cancelled = false;

        Task(int id, String url, File target, String headers, boolean resume) {
            this.id = id;
            this.url = url;
            this.target = target;
            this.headers = headers;
            this.resume = resume;
        }
    }

    private static synchronized ExecutorService executor() {
        if (executor == null)
            executor = Executors.newFixedThreadPool(maxParallel);
        return executor;
    }

    public static synchronized void setMaxParallel(int value) {
        int next = Math.max(1, Math.min(8, value));
        if (next == maxParallel)
            return;
        maxParallel = next;
        if (executor != null) {
            executor.shutdown();
            executor = null;
        }
    }

    private static File resolve(String path) {
        File file = new File(path);
        if (file.isAbsolute())
            return file;
        Context ctx = Utils.context();
        File base = ctx != null ? ctx.getFilesDir() : new File(".");
        return new File(base, path);
    }

    public static int start(String url, String path, String headers, boolean resume) {
        if (url == null || url.isEmpty() || path == null || path.isEmpty())
            return -1;
        final Task task = new Task(counter.incrementAndGet(), url, resolve(path), headers, resume);
        tasks.put(task.id, task);
        executor().execute(new Runnable() {
            @Override
            public void run() {
                download(task);
            }
        });
        return task.id;
    }

    private static void download(Task task) {
        if (task.cancelled) {
            task.state = STATE_CANCELLED;
            return;
        }
        task.state = STATE_RUNNING;
        File part = new File(task.target.getAbsolutePath() + ".part");
        HttpURLConnection connection = null;
        try {
            File parent = task.target.getParentFile();
            if (parent != null && !parent.exists())
                parent.mkdirs();

            long offset = task.resume && part.exists() ? part.length() : 0;
            if (!task.resume && part.exists())
                part.delete();

            String location = task.url;
            int code = 0;
            for (int i = 0; i <= MAX_REDIRECTS; i++) {
                connection = (HttpURLConnection) new URL(location).openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setRequestProperty("Accept-Encoding", "identity");
                applyHeaders(connection, task.headers);
                if (offset > 0)
                    connection.setRequestProperty("Range", "bytes=" + offset + "-");
                code = connection.getResponseCode();
                if (code >= 300 && code < 400 && connection.getHeaderField("Location") != null) {
                    location = new URL(new URL(location), connection.getHeaderField("Location")).toString();
                    connection.disconnect();
                    connection = null;
                    continue;
                }
                break;
            }

            task.status = code;
            if (connection == null || code < 200 || code >= 300) {
                fail(task, "HTTP " + code);
                return;
            }

            boolean append = offset > 0 && code == 206;
            if (!append)
                offset = 0;

            long length = connection.getContentLength();
            task.total = length >= 0 ? length + offset : -1;
            task.loaded = offset;

            InputStream input = connection.getInputStream();
            OutputStream output = new FileOutputStream(part, append);
            byte[] buffer = new byte[BUFFER];
            int read;
            try {
                while ((read = input.read(buffer)) != -1) {
                    if (task.cancelled)
                        break;
                    output.write(buffer, 0, read);
                    task.loaded += read;
                }
            } finally {
                output.close();
                input.close();
            }

            if (task.cancelled) {
                if (!task.resume)
                    part.delete();
                task.state = STATE_CANCELLED;
                return;
            }

            if (task.target.exists())
                task.target.delete();
            if (!part.renameTo(task.target)) {
                fail(task, "Could not move the downloaded file");
                return;
            }
            if (task.total < 0)
                task.total = task.loaded;
            task.state = STATE_DONE;
        } catch (Exception e) {
            fail(task, e.getMessage() != null ? e.getMessage() : e.toString());
        } finally {
            if (connection != null)
                connection.disconnect();
        }
    }

    private static void applyHeaders(HttpURLConnection connection, String headers) {
        if (headers == null || headers.isEmpty())
            return;
        try {
            JSONObject json = new JSONObject(headers);
            Iterator<String> names = json.keys();
            while (names.hasNext()) {
                String name = names.next();
                connection.setRequestProperty(name, json.optString(name));
            }
        } catch (Exception e) {
        }
    }

    private static void fail(Task task, String message) {
        task.error = message == null ? "" : message;
        task.state = task.cancelled ? STATE_CANCELLED : STATE_FAILED;
    }

    public static void cancel(int id) {
        Task task = tasks.get(id);
        if (task != null)
            task.cancelled = true;
    }

    public static void cancelAll() {
        for (Task task : tasks.values())
            task.cancelled = true;
    }

    public static void forget(int id) {
        Task task = tasks.get(id);
        if (task != null && task.state != STATE_RUNNING && task.state != STATE_QUEUED)
            tasks.remove(id);
    }

    public static int getState(int id) {
        Task task = tasks.get(id);
        return task != null ? task.state : STATE_UNKNOWN;
    }

    public static double getLoaded(int id) {
        Task task = tasks.get(id);
        return task != null ? task.loaded : 0;
    }

    public static double getTotal(int id) {
        Task task = tasks.get(id);
        return task != null ? task.total : -1;
    }

    public static int getStatus(int id) {
        Task task = tasks.get(id);
        return task != null ? task.status : 0;
    }

    public static String getError(int id) {
        Task task = tasks.get(id);
        return task != null ? task.error : "";
    }

    public static String getPath(int id) {
        Task task = tasks.get(id);
        return task != null ? task.target.getAbsolutePath() : "";
    }
}
