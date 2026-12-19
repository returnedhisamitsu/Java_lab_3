import java.util.*;

final class ConsoleCommands {
    static void start(List<DownloadTask> jobs) {
        System.out.println("Для отмены введите cancel и номер, например cancel 2");
        Thread commands = new Thread(() -> readCommands(jobs), "commands");
        commands.setDaemon(true);
        commands.start();
    }

    private static void readCommands(List<DownloadTask> jobs) {
        Scanner scanner = new Scanner(System.in);
        while (scanner.hasNextLine()) {
            String[] parts = scanner.nextLine().trim().split("\\s+");
            if (parts.length == 2 && parts[0].equalsIgnoreCase("cancel")) {
                try {
                    int id = Integer.parseInt(parts[1]);
                    if (id > 0 && id <= jobs.size()) {
                        jobs.get(id - 1).cancel();
                        continue;
                    }
                } catch (NumberFormatException ignored) {}
            }
            System.out.println("Введите cancel и номер загрузки, например cancel 2");
        }
    }
}
