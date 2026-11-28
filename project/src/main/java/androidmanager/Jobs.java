package androidmanager;

import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

public class Jobs {

    private static final class Job {
        volatile boolean done = false;
        volatile String result = null;
        volatile Future<?> future = null;
        volatile Runnable canceller = null;
    }

    public interface Task {
        String run(Handle handle) throws Exception;
    }

    public static final class Handle {
        private final Job job;

        private Handle(Job job) {
            this.job = job;
        }

        public void onCancel(Runnable runnable) {
            job.canceller = runnable;
        }
    }

    private static final Map<Integer, Job> jobs = new ConcurrentHashMap<>();
    private static final AtomicInteger counter = new AtomicInteger(0);
    private static final ExecutorService pool = Executors.newCachedThreadPool(r -> {
        Thread thread = new Thread(r, "AndroidManager-Job");
        thread.setDaemon(true);
        return thread;
    });

    public static int submit(final Task task) {
        final int id = counter.incrementAndGet();
        final Job job = new Job();
        jobs.put(id, job);

        job.future = pool.submit(() -> {
            String result;
            try {
                result = task.run(new Handle(job));
            } catch (Throwable e) {
                result = Utils.error(e.toString());
            }
            job.result = result == null ? "null" : result;
            job.done = true;
        });
        return id;
    }

    public static int submit(final Callable<String> callable) {
        return submit(handle -> callable.call());
    }

    public static boolean exists(int id) {
        return jobs.containsKey(id);
    }

    public static boolean isDone(int id) {
        Job job = jobs.get(id);
        return job == null || job.done;
    }

    public static String take(int id) {
        Job job = jobs.get(id);
        if (job == null)
            return Utils.error("Unknown job");

        if (!job.done)
            return null;

        jobs.remove(id);
        return job.result;
    }

    public static boolean cancel(int id) {
        Job job = jobs.remove(id);
        if (job == null)
            return false;

        Runnable canceller = job.canceller;
        if (canceller != null) {
            try {
                canceller.run();
            } catch (Exception e) {
            }
        }

        if (job.future != null)
            job.future.cancel(true);
        return true;
    }

    public static int count() {
        return jobs.size();
    }
}
