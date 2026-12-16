package rekapanggaran.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackupSchedulerTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void setiapSiklusMembuatHarianDanMemastikanBulanan() {
        assertEquals(List.of(BackupService.Category.HARIAN, BackupService.Category.BULANAN),
                BackupScheduler.categoriesFor(LocalDate.of(2026, 2, 27)));
        assertEquals(List.of(BackupService.Category.HARIAN, BackupService.Category.BULANAN),
                BackupScheduler.categoriesFor(LocalDate.of(2026, 2, 28)));
    }

    @Test
    void startupMembuatSnapshotDanMenjadwalkanIntervalTigaPuluhMenit() {
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        Clock clock = clockAt(LocalDateTime.of(2026, 12, 16, 10, 0), zone);
        RecordingBackupService backupService = new RecordingBackupService(temporaryDirectory, clock);
        ManualScheduledExecutor executor = new ManualScheduledExecutor();
        BackupScheduler scheduler = BackupScheduler.forTesting(backupService, clock, executor,
                temporaryDirectory.resolve("scheduler.log"));

        try {
            scheduler.startScheduler();
            scheduler.startScheduler();

            assertEquals(1, executor.immediateTasks.size());
            executor.runImmediateTask();

            assertEquals(List.of(BackupService.Category.HARIAN, BackupService.Category.BULANAN),
                    backupService.requestedCategories);
            assertEquals(List.of("create-if-missing", "sync-monthly"), backupService.requestedOperations);
            assertEquals(1, executor.scheduledTasks.size());
            assertEquals(30, executor.initialDelay);
            assertEquals(30, executor.delay);
            assertEquals(TimeUnit.MINUTES, executor.unit);

            executor.runScheduledTask(0);

            assertEquals(List.of(BackupService.Category.HARIAN, BackupService.Category.BULANAN,
                            BackupService.Category.HARIAN, BackupService.Category.BULANAN),
                    backupService.requestedCategories);
            assertEquals(List.of("create-if-missing", "sync-monthly", "refresh-daily", "sync-monthly"),
                    backupService.requestedOperations);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void startupPadaTanggalBerbedaTetapMemastikanBulananDariSnapshotHarian() {
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        Clock clock = clockAt(LocalDateTime.of(2026, 12, 31, 10, 0), zone);
        RecordingBackupService backupService = new RecordingBackupService(temporaryDirectory, clock);
        ManualScheduledExecutor executor = new ManualScheduledExecutor();
        BackupScheduler scheduler = BackupScheduler.forTesting(backupService, clock, executor,
                temporaryDirectory.resolve("scheduler.log"));

        try {
            scheduler.startScheduler();
            executor.runImmediateTask();

            assertEquals(List.of(BackupService.Category.HARIAN, BackupService.Category.BULANAN),
                    backupService.requestedCategories);
            assertEquals(List.of("create-if-missing", "sync-monthly"), backupService.requestedOperations);
            assertEquals(1, executor.scheduledTasks.size());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void kegagalanBackupTetapMenjadwalkanEksekusiBerikutnyaDanMelanjutkanKategori() {
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        Clock clock = clockAt(LocalDateTime.of(2026, 12, 31, 10, 0), zone);
        RecordingBackupService backupService = new RecordingBackupService(temporaryDirectory, clock);
        backupService.failNextDailyBackup = true;
        ManualScheduledExecutor executor = new ManualScheduledExecutor();
        BackupScheduler scheduler = BackupScheduler.forTesting(backupService, clock, executor,
                temporaryDirectory.resolve("scheduler.log"));

        try {
            scheduler.startScheduler();
            executor.runImmediateTask();

            assertEquals(List.of(BackupService.Category.HARIAN), backupService.requestedCategories);
            assertEquals(List.of("create-if-missing"), backupService.requestedOperations);
            assertEquals(1, executor.scheduledTasks.size());

            executor.runScheduledTask(0);

            assertEquals(List.of(BackupService.Category.HARIAN, BackupService.Category.HARIAN,
                            BackupService.Category.BULANAN), backupService.requestedCategories);
            assertEquals(List.of("create-if-missing", "refresh-daily", "sync-monthly"),
                    backupService.requestedOperations);
            assertEquals(1, executor.scheduledTasks.size());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void schedulerMenggunakanThreadDaemon() {
        Thread thread = BackupScheduler.daemonThreadFactory().newThread(() -> { });

        assertTrue(thread.isDaemon());
    }

    private Clock clockAt(LocalDateTime dateTime, ZoneId zone) {
        return Clock.fixed(dateTime.atZone(zone).toInstant(), zone);
    }

    private static final class RecordingBackupService extends BackupService {
        private final List<Category> requestedCategories = new ArrayList<>();
        private final List<String> requestedOperations = new ArrayList<>();
        private boolean failNextDailyBackup;

        private RecordingBackupService(Path directory, Clock clock) {
            super(directory.resolve("backup"), directory.resolve("evidence"),
                    output -> output.write("SQL".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    "test-version", clock);
        }

        @Override
        public Path createBackup(Category category) throws IOException {
            return record(category, "create-backup");
        }

        @Override
        public Path createDailyBackupIfMissing() throws IOException {
            return record(Category.HARIAN, "create-if-missing");
        }

        @Override
        public Path refreshDailyBackup() throws IOException {
            return record(Category.HARIAN, "refresh-daily");
        }

        @Override
        public Path createOrUpdateMonthlyBackup() throws IOException {
            return record(Category.BULANAN, "sync-monthly");
        }

        private Path record(Category category, String operation) throws IOException {
            requestedCategories.add(category);
            requestedOperations.add(operation);
            if (category == Category.HARIAN && failNextDailyBackup) {
                failNextDailyBackup = false;
                throw new IOException("simulasi kegagalan harian");
            }
            return Path.of("backup-" + category.name() + "-" + requestedCategories.size() + ".zip");
        }
    }

    private static final class ManualScheduledExecutor extends ScheduledThreadPoolExecutor {
        private final List<Runnable> immediateTasks = new ArrayList<>();
        private final List<Runnable> scheduledTasks = new ArrayList<>();
        private long initialDelay;
        private long delay;
        private TimeUnit unit;

        private ManualScheduledExecutor() {
            super(1, BackupScheduler.daemonThreadFactory());
        }

        @Override
        public void execute(Runnable command) {
            immediateTasks.add(command);
        }

        @Override
        public ScheduledFuture<?> scheduleAtFixedRate(Runnable command, long initialDelay, long delay,
                                                      TimeUnit unit) {
            scheduledTasks.add(command);
            this.initialDelay = initialDelay;
            this.delay = delay;
            this.unit = unit;
            return super.schedule(() -> { }, 1, TimeUnit.DAYS);
        }

        private void runImmediateTask() {
            immediateTasks.remove(0).run();
        }

        private void runScheduledTask(int index) {
            scheduledTasks.get(index).run();
        }
    }
}