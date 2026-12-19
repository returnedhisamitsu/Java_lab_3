import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

final class DownloadTask implements Runnable {
    private static final int MAX_ATTEMPTS = 3;

    private static class PermanentError extends IOException {
        PermanentError(String message) { super(message); }
    }

    final int id;
    final String url;
    final Path directory;
    volatile long bytes, total = -1;
    volatile int attempt;
    volatile String status = "В очереди";
    volatile boolean cancelled, finished;
    volatile HttpURLConnection connection;
    Thread worker;
    Path target;

    DownloadTask(int id, String url, Path directory) {
        this.id = id;
        this.url = url;
        this.directory = directory;
    }

    void cancel() {
        HttpURLConnection active;
        synchronized (this) {
            if (finished || cancelled) return;
            cancelled = true;
            if (worker != null) worker.interrupt();
            active = connection;
        }
        if (active != null) active.disconnect();
    }

    String line() {
        long size = total;
        long count = bytes;
        String progress = size > 0
            ? String.format("%.1f%% (%d/%d Б)", 100.0 * count / size, count, size)
            : count + " Б";
        return String.format("[%d] %s | %s | попыток %d | %s | %s", id,
            cancelled ? "Отменено" : status, progress, attempt, url,
            target == null ? "-" : target.getFileName());
    }

    public void run() {
        try {
            synchronized (this) {
                if (cancelled) return;
                worker = Thread.currentThread();
            }
            URI uri = URI.create(url);
            if (!Set.of("http", "https").contains(
                    Objects.toString(uri.getScheme(), "").toLowerCase(Locale.ROOT))
                    || uri.getHost() == null || uri.getPort() > 65535)
                throw new PermanentError("Некорректный HTTP URL");

            String path = uri.getPath();
            String name = path.substring(path.lastIndexOf('/') + 1)
                .replaceAll("[^\\p{L}\\p{N}._-]", "_").replaceAll("\\.+$", "");
            if (name.isBlank()) name = "file.bin";
            if (name.length() > 80) name = name.substring(name.length() - 80);
            target = directory.resolve(id + "-" + name);
            for (int n = 1; n <= MAX_ATTEMPTS && !cancelled; n++) {
                attempt = n;
                bytes = 0;
                total = -1;
                status = "Загрузка";
                Path temp = Files.createTempFile(directory, "download-", ".part");
                try {
                    download(uri.toURL(), temp);
                    synchronized (this) {
                        if (cancelled) return;
                        Files.move(temp, target);
                        status = "Готово";
                        finished = true;
                    }
                    return;
                } catch (PermanentError | FileSystemException e) {
                    throw e;
                } catch (IOException e) {
                    if (cancelled) return;
                    if (n == MAX_ATTEMPTS) throw e;
                    status = "Повтор через " + n + " с (" + e.getMessage() + ")";
                } finally {
                    Files.deleteIfExists(temp);
                }
                Thread.sleep(n * 1000L);
            }
        } catch (Exception e) {
            status = "Ошибка: " + e;
        } finally {
            synchronized (this) {
                worker = null;
                finished = true;
            }
            System.out.println(line());
        }
    }

    void download(URL source, Path temp) throws IOException {
        HttpURLConnection http = (HttpURLConnection) source.openConnection();
        connection = http;
        try {
            if (cancelled) return;
            http.setConnectTimeout(10000);
            http.setReadTimeout(15000);
            int code = http.getResponseCode();
            if (code == 408 || code == 429 || code >= 500 || code == -1)
                throw new IOException("HTTP " + code);
            if (code < 200 || code >= 300 || code == 206)
                throw new PermanentError("HTTP " + code);
            total = http.getContentLengthLong();
            try (InputStream input = http.getInputStream();
                 OutputStream output = Files.newOutputStream(temp)) {
                byte[] buffer = new byte[65536];
                int length;
                while (!cancelled && (length = input.read(buffer)) != -1) {
                    output.write(buffer, 0, length);
                    bytes += length;
                }
            }
            if (!cancelled && total >= 0 && bytes != total)
                throw new EOFException("Неполный файл");
        } finally {
            connection = null;
            http.disconnect();
        }
    }
}
