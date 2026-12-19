import java.nio.file.*;
import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {
        int limit = args.length > 1 ? Integer.parseInt(args[1]) : 3;
        if (limit < 1 || limit > 64) {
            System.err.println("Укажите число потоков от 1 до 64");
            return;
        }
        Path list = Path.of(args.length > 0 ? args[0] : "urls.txt");
        List<String> urls = Files.readAllLines(list).stream()
            .map(s -> s.replace("\uFEFF", "").strip())
            .filter(s -> !s.isEmpty() && !s.startsWith("#")).toList();
        if (urls.isEmpty()) {
            System.out.println("Список пуст");
            return;
        }
        Path root = Files.createDirectories(Path.of("downloads"));
        Path dir = Files.createTempDirectory(root, "run-");
        List<DownloadTask> jobs = new ArrayList<>();
        for (String url : urls) {
            DownloadTask job = new DownloadTask(jobs.size() + 1, url, dir);
            jobs.add(job);
            System.out.println("[" + job.id + "] " + url);
        }
        ConsoleCommands.start(jobs);
        DownloadManager.run(jobs, limit, job -> System.out.println(job.line()));
        ReportWriter.write(jobs, dir);
    }
}

