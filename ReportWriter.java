import java.io.IOException;
import java.nio.file.*;
import java.util.*;

final class ReportWriter {
    static void write(List<DownloadTask> jobs, Path dir) throws IOException {
        long cancelled = jobs.stream().filter(j -> j.cancelled).count();
        long done = jobs.stream().filter(j -> j.status.equals("Готово")).count();
        String summary = String.format("Всего %d | успешно %d | отменено %d | ошибок %d",
            jobs.size(), done, cancelled, jobs.size() - done - cancelled);
        List<String> report = new ArrayList<>();
        report.add(summary);
        jobs.forEach(j -> report.add(j.line()));
        Path file = Files.write(dir.resolve("report.txt"), report);
        System.out.println(summary + "\nОтчёт: " + file.toAbsolutePath());
    }
}
