package rekapanggaran.model;

import java.nio.file.Path;
import java.time.LocalDateTime;

public class BackupEntry {
    private final String category;
    private final LocalDateTime createdAt;
    private final String status;
    private final long sizeBytes;
    private final Path path;
    private final LocalDateTime sourceSnapshotAt;

    public BackupEntry(String category, LocalDateTime createdAt, String status, long sizeBytes, Path path) {
        this(category, createdAt, status, sizeBytes, path, null);
    }

    public BackupEntry(String category, LocalDateTime createdAt, String status, long sizeBytes, Path path,
                       LocalDateTime sourceSnapshotAt) {
        this.category = category;
        this.createdAt = createdAt;
        this.status = status;
        this.sizeBytes = sizeBytes;
        this.path = path;
        this.sourceSnapshotAt = sourceSnapshotAt;
    }

    public String getCategory() {
        return category;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getStatus() {
        return status;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public Path getPath() {
        return path;
    }

    public LocalDateTime getSourceSnapshotAt() {
        return sourceSnapshotAt;
    }
}