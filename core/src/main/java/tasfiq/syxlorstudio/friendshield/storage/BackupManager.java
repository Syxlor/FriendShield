package tasfiq.syxlorstudio.friendshield.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/**
 * Manages bounded rotating backups and preservation of corrupt files.
 */
public final class BackupManager {
    private static final DateTimeFormatter TS_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);
    private static final AtomicLong SEQ = new AtomicLong(0);

    private BackupManager() {
    }

    public static Path createBackup(Path sourceFile, Path backupsDir, String prefix, int maxBackups) throws IOException {
        if (sourceFile == null || !Files.exists(sourceFile)) {
            return null;
        }
        Files.createDirectories(backupsDir);
        String stamp = TS_FORMAT.format(Instant.now());
        long seq = SEQ.incrementAndGet();
        Path backupPath = backupsDir.resolve(prefix + "-" + stamp + "-" + seq + ".json");
        Files.copy(sourceFile, backupPath, StandardCopyOption.REPLACE_EXISTING);
        pruneOldBackups(backupsDir, prefix, maxBackups);
        return backupPath;
    }

    public static List<Path> listBackups(Path backupsDir, String prefix) throws IOException {
        if (!Files.isDirectory(backupsDir)) {
            return List.of();
        }
        String filePrefix = prefix + "-";
        try (Stream<Path> stream = Files.list(backupsDir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return name.startsWith(filePrefix) && name.endsWith(".json");
                    })
                    .sorted(Comparator.comparing(BackupManager::safeLastModified).reversed()
                            .thenComparing(p -> p.getFileName().toString(), Comparator.reverseOrder()))
                    .toList();
        }
    }

    public static Path preserveCorruptFile(Path sourceFile, Path backupsDir, String prefix) throws IOException {
        if (!Files.exists(sourceFile)) {
            return null;
        }
        Files.createDirectories(backupsDir);
        String stamp = TS_FORMAT.format(Instant.now());
        long seq = SEQ.incrementAndGet();
        Path corruptTarget = backupsDir.resolve(prefix + ".corrupt-" + stamp + "-" + seq + ".json");
        Files.copy(sourceFile, corruptTarget, StandardCopyOption.REPLACE_EXISTING);
        return corruptTarget;
    }

    private static void pruneOldBackups(Path backupsDir, String prefix, int maxBackups) throws IOException {
        if (maxBackups < 1) {
            return;
        }
        List<Path> backups = listBackups(backupsDir, prefix);
        for (int i = maxBackups; i < backups.size(); i++) {
            Files.deleteIfExists(backups.get(i));
        }
    }

    private static long safeLastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException ex) {
            return 0L;
        }
    }
}
