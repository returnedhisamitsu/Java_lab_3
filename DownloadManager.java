import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;

final class DownloadManager {
    static void run(List<DownloadTask> jobs, int limit, Consumer<DownloadTask> progress)
            throws InterruptedException {
        // Каждый поток обслуживает одну загрузку, остальные задачи ждут в очереди.
        ExecutorService pool = Executors.newFixedThreadPool(limit);
        jobs.forEach(pool::execute);
        pool.shutdown();
        while (!pool.awaitTermination(1, TimeUnit.SECONDS)) {
            for (DownloadTask job : jobs)
                if (!job.finished && job.attempt > 0) progress.accept(job);
        }
    }
}
