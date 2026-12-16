package rekapanggaran.service;

import rekapanggaran.config.ApplicationPaths;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class BackupScheduler {
    private static final Logger LOGGER = Logger.getLogger(BackupScheduler.class.getName());
    private static final Object INSTANCE_LOCK = new Object();
    private static final long BACKUP_INTERVAL_MINUTES = 30;
    private static BackupScheduler applicationScheduler;

    private final BackupService backupService;
    private final Clock clock;
    private final ScheduledExecutorService executor;
    private final Path logPath;
    private final AtomicBoolean started = new AtomicBoolean();

    private BackupScheduler(BackupService backupService, Clock clock,
                            ScheduledExecutorService executor, Path logPath) {
        this.backupService = Objects.requireNonNull(backupService);
        this.clock = Objects.requireNonNull(clock);
        this.executor = Objects.requireNonNull(executor);
        this.logPath = Objects.requireNonNull(logPath).toAbsolutePath().normalize();
    }

    static BackupScheduler forTesting(BackupService backupService, Clock clock,
                                      ScheduledExecutorService executor, Path logPath) {
        return new BackupScheduler(backupService, clock, executor, logPath);
    }

    public static void start() {
        try {
            BackupScheduler scheduler;
            synchronized (INSTANCE_LOCK) {
                if (applicationScheduler == null) {
                    ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(daemonThreadFactory());
                    applicationScheduler = new BackupScheduler(new BackupService(), Clock.systemDefaultZone(), executor,
                            ApplicationPaths.resolve("backup", "backup-scheduler.log"));
                }
                scheduler = applicationScheduler;
            }
            scheduler.startScheduler();
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Backup scheduler tidak dapat dimulai; aplikasi tetap dapat digunakan.", e);
        }
    }

    void startScheduler() {
        if (!started.compareAndSet(false, true)) {
            return;
        }
        try {
            executor.execute(this::runStartupCatchUp);
        } catch (RuntimeException e) {
            started.set(false);
            throw e;
        }
    }

    private void runStartupCatchUp() {
        try {
            runBackupCycle(LocalDate.now(clock), "Catch-up startup", true);
        } catch (RuntimeException e) {
            log("Catch-up startup gagal; backup berikutnya tetap dijadwalkan.", e);
        } finally {
            scheduleRecurringBackups();
        }
    }

    private void runScheduledBackup() {
        try {
            runBackupCycle(LocalDate.now(clock), "Jadwal berkala", false);
        } catch (RuntimeException e) {
            log("Tugas backup terjadwal gagal; jadwal berikutnya tetap dibuat.", e);
        }
    }

    private void runBackupCycle(LocalDate runDate, String trigger, boolean startup) {
        log(trigger + " dimulai untuk tanggal lokal " + runDate + ".", null);
        try {
            Path dailyArchive = startup
                    ? backupService.createDailyBackupIfMissing()
                    : backupService.refreshDailyBackup();
            log("Backup " + BackupService.Category.HARIAN.getDisplayName()
                    + " berhasil: " + dailyArchive.toAbsolutePath(), null);
        } catch (Exception e) {
            log("Backup Harian gagal; sinkronisasi Bulanan dilewati dan jadwal berikutnya tetap berjalan.", e);
            log(trigger + " selesai dengan kegagalan.", null);
            return;
        }

        try {
            Path monthlyArchive = backupService.createOrUpdateMonthlyBackup();
            log("Backup " + BackupService.Category.BULANAN.getDisplayName()
                    + " berhasil: " + monthlyArchive.toAbsolutePath(), null);
        } catch (Exception e) {
            log("Sinkronisasi Bulanan gagal; arsip Bulanan valid sebelumnya dipertahankan.", e);
        }
        log(trigger + " selesai.", null);
    }

    private void scheduleRecurringBackups() {
        try {
            executor.scheduleAtFixedRate(this::runScheduledBackup, BACKUP_INTERVAL_MINUTES,
                    BACKUP_INTERVAL_MINUTES, TimeUnit.MINUTES);
        } catch (RuntimeException e) {
            log("Tidak dapat menjadwalkan backup berkala setiap 30 menit.", e);
        }
    }

    static List<BackupService.Category> categoriesFor(LocalDate date) {
        return List.of(BackupService.Category.HARIAN, BackupService.Category.BULANAN);
    }

    static ThreadFactory daemonThreadFactory() {
        return task -> {
            Thread thread = new Thread(task, "rekapanggaran-backup-scheduler");
            thread.setDaemon(true);
            return thread;
        };
    }

    private void log(String message, Throwable error) {
        LocalDateTime timestamp = LocalDateTime.now(clock);
        String line = timestamp + " " + message + (error == null ? "" : " Detail: " + error.getMessage());
        if (error == null) {
            LOGGER.info(line);
        } else {
            LOGGER.log(Level.SEVERE, line, error);
        }
        try {
            Files.createDirectories(logPath.getParent());
            try (BufferedWriter writer = Files.newBufferedWriter(logPath, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                writer.write(line);
                writer.newLine();
            }
        } catch (IOException logError) {
            LOGGER.log(Level.WARNING, "Tidak dapat menulis log backup ke " + logPath + ".", logError);
        }
    }

}