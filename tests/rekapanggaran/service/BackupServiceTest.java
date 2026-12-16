package rekapanggaran.service;

import rekapanggaran.model.BackupEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackupServiceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void membuatZipBerisiDumpBuktiDanManifest() throws Exception {
        Path evidence = temporaryDirectory.resolve("data").resolve("bukti-realisasi");
        Path photo = evidence.resolve("nested").resolve("nota.txt");
        Files.createDirectories(photo.getParent());
        Files.writeString(photo, "isi bukti", StandardCharsets.UTF_8);

        Clock clock = Clock.fixed(Instant.parse("2026-12-16T06:57:00Z"), ZoneId.of("Asia/Jakarta"));
        BackupService service = service(evidence, output -> output.write(
                "CREATE TABLE sample(id INT);\nINSERT INTO sample VALUES (1);\n".getBytes(StandardCharsets.UTF_8)), clock);

        Path archive = service.createBackup(BackupService.Category.HARIAN);

        assertTrue(Files.isRegularFile(archive));
        assertTrue(archive.toString().contains("HARIAN"));
        try (var files = Files.list(archive.getParent())) {
            assertEquals(1, files.count());
        }
        try (ZipFile zip = new ZipFile(archive.toFile(), StandardCharsets.UTF_8)) {
            try (InputStream input = zip.getInputStream(zip.getEntry("db_rekap_anggaran.sql"))) {
                assertEquals("CREATE TABLE sample(id INT);\nINSERT INTO sample VALUES (1);\n",
                        new String(input.readAllBytes(), StandardCharsets.UTF_8));
            }
            try (InputStream input = zip.getInputStream(zip.getEntry("bukti-realisasi/nested/nota.txt"))) {
                assertArrayEquals(Files.readAllBytes(photo), input.readAllBytes());
            }
            Properties manifest = new Properties();
            try (InputStream input = zip.getInputStream(zip.getEntry("manifest.properties"))) {
                manifest.load(new java.io.InputStreamReader(input, StandardCharsets.UTF_8));
            }
            assertEquals("HARIAN", manifest.getProperty("category"));
            assertEquals("2026-12-16T13:57", manifest.getProperty("createdAt"));
            assertEquals("test-version", manifest.getProperty("applicationVersion"));
            assertEquals("SUCCESS", manifest.getProperty("status"));
        }
    }

    @Test
    void kegagalanDumpMenghapusBerkasSementaraDanTidakMempublikasikanZip() throws Exception {
        Path evidence = temporaryDirectory.resolve("bukti");
        Files.createDirectories(evidence);
        BackupService service = service(evidence, output -> {
            output.write("partial".getBytes(StandardCharsets.UTF_8));
            throw new IOException("akses database ditolak");
        }, Clock.systemUTC());

        IOException error = assertThrows(IOException.class, () -> service.createBackup(BackupService.Category.HARIAN));

        assertTrue(error.getMessage().contains("membuat dump database"));
        Path directory = temporaryDirectory.resolve("backup").resolve("harian");
        try (var files = Files.list(directory)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    void snapshotHarianPadaTanggalYangSamaMenggantiZipKanonis() throws Exception {
        AtomicInteger dumpCalls = new AtomicInteger();
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        BackupService firstService = service(evidence, output -> {
            dumpCalls.incrementAndGet();
            output.write("SQL lama".getBytes(StandardCharsets.UTF_8));
        }, Clock.fixed(LocalDateTime.of(2026, 12, 16, 13, 57).atZone(zone).toInstant(), zone));
        BackupService latestService = service(evidence, output -> {
            dumpCalls.incrementAndGet();
            output.write("SQL terbaru".getBytes(StandardCharsets.UTF_8));
        }, Clock.fixed(LocalDateTime.of(2026, 12, 16, 17, 0).atZone(zone).toInstant(), zone));

        Path first = firstService.createBackup(BackupService.Category.HARIAN);
        Path refreshed = latestService.createBackup(BackupService.Category.HARIAN);

        assertEquals(first, refreshed);
        assertEquals(2, dumpCalls.get());
        try (var files = Files.list(first.getParent())) {
            assertEquals(1, files.count());
        }
        try (ZipFile zip = new ZipFile(refreshed.toFile(), StandardCharsets.UTF_8);
             InputStream input = zip.getInputStream(zip.getEntry("db_rekap_anggaran.sql"))) {
            assertEquals("SQL terbaru", new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
        assertEquals(LocalDateTime.of(2026, 12, 16, 17, 0),
                latestService.readHistory(BackupService.Category.HARIAN).get(0).getCreatedAt());
    }

    @Test
    void startupTidakMenggantiArsipHarianValidHariIniDanMemperbaikiArsipRusak() throws Exception {
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        Clock clock = Clock.fixed(LocalDateTime.of(2026, 12, 16, 13, 57).atZone(zone).toInstant(), zone);
        BackupService initialService = service(evidence,
                output -> output.write("SQL snapshot awal".getBytes(StandardCharsets.UTF_8)), clock);
        Path archive = initialService.createDailyBackupIfMissing();
        byte[] initialBytes = Files.readAllBytes(archive);
        var initialModifiedAt = Files.getLastModifiedTime(archive);
        BackupService startupService = service(evidence,
                output -> { throw new AssertionError("Startup tidak boleh menulis ulang ZIP valid hari ini."); }, clock);

        assertEquals(archive, startupService.createDailyBackupIfMissing());
        assertArrayEquals(initialBytes, Files.readAllBytes(archive));
        assertEquals(initialModifiedAt, Files.getLastModifiedTime(archive));

        Files.writeString(archive, "ZIP rusak", StandardCharsets.UTF_8);
        BackupService repairService = service(evidence,
                output -> output.write("SQL snapshot pengganti".getBytes(StandardCharsets.UTF_8)), clock);

        assertEquals(archive, repairService.createDailyBackupIfMissing());
        assertEquals(1, countSuccessful(repairService.readHistory(BackupService.Category.HARIAN)));
        assertEquals("SQL snapshot pengganti", readSql(archive));
    }

    @Test
    void kegagalanRefreshHarianMempertahankanZipLamaYangValid() throws Exception {
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        BackupService firstService = service(evidence,
                output -> output.write("SQL lama".getBytes(StandardCharsets.UTF_8)),
                Clock.fixed(LocalDateTime.of(2026, 12, 16, 13, 57).atZone(zone).toInstant(), zone));
        Path existing = firstService.createBackup(BackupService.Category.HARIAN);
        byte[] existingBytes = Files.readAllBytes(existing);
        BackupService failingService = service(evidence, output -> {
            output.write("SQL parsial".getBytes(StandardCharsets.UTF_8));
            throw new IOException("simulasi dump terputus");
        }, Clock.fixed(LocalDateTime.of(2026, 12, 16, 17, 0).atZone(zone).toInstant(), zone));

        assertThrows(IOException.class, () -> failingService.createBackup(BackupService.Category.HARIAN));

        assertArrayEquals(existingBytes, Files.readAllBytes(existing));
        assertEquals(1, countSuccessful(firstService.readHistory(BackupService.Category.HARIAN)));
        try (var files = Files.list(existing.getParent())) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void refreshMenggantiZipKanonisYangRusak() throws Exception {
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        BackupService firstService = service(evidence,
                output -> output.write("SQL lama".getBytes(StandardCharsets.UTF_8)),
                Clock.fixed(LocalDateTime.of(2026, 12, 16, 13, 57).atZone(zone).toInstant(), zone));
        Path archive = firstService.createBackup(BackupService.Category.HARIAN);
        Files.writeString(archive, "ZIP rusak", StandardCharsets.UTF_8);
        BackupService replacementService = service(evidence,
                output -> output.write("SQL hasil pengganti".getBytes(StandardCharsets.UTF_8)),
                Clock.fixed(LocalDateTime.of(2026, 12, 16, 17, 0).atZone(zone).toInstant(), zone));

        Path replacement = replacementService.createBackup(BackupService.Category.HARIAN);

        assertEquals(archive, replacement);
        assertEquals(1, countSuccessful(replacementService.readHistory(BackupService.Category.HARIAN)));
        try (ZipFile zip = new ZipFile(replacement.toFile(), StandardCharsets.UTF_8);
             InputStream input = zip.getInputStream(zip.getEntry("db_rekap_anggaran.sql"))) {
            assertEquals("SQL hasil pengganti", new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void membersihkanBerkasPartParsialPadaAwalPembuatanBackup() throws Exception {
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        Path dailyDirectory = temporaryDirectory.resolve("backup").resolve("harian");
        Path monthlyDirectory = temporaryDirectory.resolve("backup").resolve("bulanan");
        Files.createDirectories(dailyDirectory);
        Files.createDirectories(monthlyDirectory);
        Path dailyPartial = dailyDirectory.resolve("daily.part");
        Path monthlyPartial = monthlyDirectory.resolve("monthly.part");
        Files.writeString(dailyPartial, "partial");
        Files.writeString(monthlyPartial, "partial");
        BackupService service = service(evidence,
                output -> output.write("SQL".getBytes(StandardCharsets.UTF_8)), Clock.systemUTC());

        service.createBackup(BackupService.Category.HARIAN);

        assertFalse(Files.exists(dailyPartial));
        assertFalse(Files.exists(monthlyPartial));
    }

    @Test
    void snapshotBulananMemakaiHarianTerbaruDanDiperbaruiSaatSumberBerubah() throws Exception {
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        LocalDateTime day15 = LocalDateTime.of(2026, 11, 15, 10, 0);
        LocalDateTime day18 = LocalDateTime.of(2026, 11, 18, 11, 0);
        LocalDateTime day20 = LocalDateTime.of(2026, 11, 20, 12, 0);
        for (LocalDateTime dailyTime : List.of(day15, day18, day20)) {
            String sql = "SQL snapshot tanggal " + dailyTime.getDayOfMonth();
            BackupService dailyService = service(evidence,
                    output -> output.write(sql.getBytes(StandardCharsets.UTF_8)),
                    Clock.fixed(dailyTime.atZone(zone).toInstant(), zone));
            dailyService.createBackup(BackupService.Category.HARIAN);
        }
        LocalDateTime monthEnd = LocalDateTime.of(2026, 11, 30, 23, 59);
        BackupService monthlyService = service(evidence,
                output -> { throw new AssertionError("Bulanan harus menyalin arsip Harian, bukan membuat dump baru."); },
                Clock.fixed(monthEnd.atZone(zone).toInstant(), zone));

        Path monthlyArchive = monthlyService.createBackup(BackupService.Category.BULANAN);
        BackupEntry monthlyEntry = monthlyService.readHistory(BackupService.Category.BULANAN).get(0);
        assertEquals(monthEnd, monthlyEntry.getCreatedAt());
        assertEquals(day20, monthlyEntry.getSourceSnapshotAt());
        assertEquals("SQL snapshot tanggal 20", readSql(monthlyArchive));

        LocalDateTime refreshedDay20 = LocalDateTime.of(2026, 11, 20, 20, 0);
        BackupService refreshedDailyService = service(evidence,
                output -> output.write("SQL snapshot tanggal 20 terbaru".getBytes(StandardCharsets.UTF_8)),
                Clock.fixed(refreshedDay20.atZone(zone).toInstant(), zone));
        assertEquals(monthlyService.readHistory(BackupService.Category.HARIAN).stream()
                        .filter(entry -> entry.getCreatedAt().equals(day20))
                        .findFirst().orElseThrow().getPath(),
                refreshedDailyService.createBackup(BackupService.Category.HARIAN));

        Path refreshedMonthlyArchive = monthlyService.createBackup(BackupService.Category.BULANAN);
        BackupEntry refreshedMonthlyEntry = monthlyService.readHistory(BackupService.Category.BULANAN).get(0);
        assertEquals(monthlyArchive, refreshedMonthlyArchive);
        assertEquals(refreshedDay20, refreshedMonthlyEntry.getSourceSnapshotAt());
        assertEquals("SQL snapshot tanggal 20 terbaru", readSql(refreshedMonthlyArchive));

        byte[] archiveBeforeNoOp = Files.readAllBytes(refreshedMonthlyArchive);
        assertEquals(monthlyArchive, monthlyService.createBackup(BackupService.Category.BULANAN));
        assertArrayEquals(archiveBeforeNoOp, Files.readAllBytes(monthlyArchive));
        assertEquals(1, countSuccessful(monthlyService.readHistory(BackupService.Category.BULANAN)));

        Path latestDailyArchive = refreshedDailyService.readHistory(BackupService.Category.HARIAN).stream()
                .filter(entry -> entry.getCreatedAt().equals(refreshedDay20))
                .findFirst().orElseThrow().getPath();
        Files.writeString(latestDailyArchive, "arsip sumber rusak", StandardCharsets.UTF_8);
        assertEquals(monthlyArchive, monthlyService.createBackup(BackupService.Category.BULANAN));
        assertArrayEquals(archiveBeforeNoOp, Files.readAllBytes(monthlyArchive));
        assertEquals(refreshedDay20,
                monthlyService.readHistory(BackupService.Category.BULANAN).get(0).getSourceSnapshotAt());
        try (var files = Files.list(monthlyArchive.getParent())) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void bulananTidakDibuatJikaBelumAdaSnapshotHarianBulanItu() throws Exception {
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        BackupService service = service(evidence,
                output -> output.write("SQL".getBytes(StandardCharsets.UTF_8)),
                Clock.fixed(LocalDateTime.of(2026, 12, 16, 13, 57).atZone(zone).toInstant(), zone));

        IOException error = assertThrows(IOException.class,
                () -> service.createBackup(BackupService.Category.BULANAN));

        assertTrue(error.getMessage().contains("Belum ada snapshot Harian valid"));
        assertTrue(service.readHistory(BackupService.Category.BULANAN).isEmpty());
    }

    @Test
    void menyalinArsipTervalidasiTidakMengubahSumberDanMenolakArsipRusak() throws Exception {
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        BackupService service = service(evidence, output -> output.write("SQL backup".getBytes(StandardCharsets.UTF_8)),
                Clock.fixed(Instant.parse("2026-12-16T06:57:00Z"), ZoneId.of("Asia/Jakarta")));
        Path source = service.createBackup(BackupService.Category.HARIAN);
        BackupEntry validEntry = service.readHistory(BackupService.Category.HARIAN).get(0);
        byte[] sourceBefore = Files.readAllBytes(source);
        Path destination = temporaryDirectory.resolve("unduhan.zip");

        assertEquals(destination.toAbsolutePath().normalize(), service.copyBackup(validEntry, destination));
        assertArrayEquals(sourceBefore, Files.readAllBytes(source));
        assertArrayEquals(sourceBefore, Files.readAllBytes(destination));
        assertThrows(IOException.class, () -> service.copyBackup(validEntry, source));

        Path invalidArchive = source.getParent().resolve("rusak.zip");
        Files.writeString(invalidArchive, "bukan zip", StandardCharsets.UTF_8);
        BackupEntry invalidEntry = new BackupEntry("HARIAN", validEntry.getCreatedAt(), "Tidak valid",
                Files.size(invalidArchive), invalidArchive);
        Path rejectedDestination = temporaryDirectory.resolve("ditolak.zip");
        assertThrows(IOException.class, () -> service.copyBackup(invalidEntry, rejectedDestination));
        assertFalse(Files.exists(rejectedDestination));

        Path changedDestination = temporaryDirectory.resolve("berubah.zip");
        Files.writeString(source, "ZIP berubah setelah riwayat dimuat", StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> service.copyBackup(validEntry, changedDestination));
        assertFalse(Files.exists(changedDestination));
    }

    @Test
    void serializerMenanganiNullUnicodeKarakterKhususTanggalAngkaBooleanDanBiner() throws SQLException {
        assertEquals("NULL", BackupService.serializeSqlValue(null));
        assertEquals("42", BackupService.serializeSqlValue(42));
        assertEquals("''", BackupService.serializeSqlValue(""));
        assertEquals("'Kopi ☕ \\'baik\\'\\\\baru\\nbaris'",
                BackupService.serializeSqlValue("Kopi ☕ 'baik'\\baru\nbaris"));
        assertEquals("'2026-12-16'", BackupService.serializeSqlValue(Date.valueOf("2026-12-16")));
        assertEquals("'2026-12-16 13:57:00.0'",
                BackupService.serializeSqlValue(Timestamp.valueOf("2026-12-16 13:57:00")));
        assertEquals("1234.50", BackupService.serializeSqlValue(new BigDecimal("1234.50")));
        assertEquals("1", BackupService.serializeSqlValue(Boolean.TRUE));
        assertEquals("X'00ff10'", BackupService.serializeSqlValue(new byte[]{0, (byte) 0xFF, 0x10}));
    }

    @Test
    void serializerMenolakNilaiYangTidakDidukungDanAngkaNonFinite() {
        assertThrows(SQLException.class, () -> BackupService.serializeSqlValue(new Object()));
        assertThrows(SQLException.class, () -> BackupService.serializeSqlValue(Double.NaN));
    }

    @Test
    void dumpJdbcMempertahankanDdlForeignKeyDanData() throws Exception {
        FakeDatabase database = new FakeDatabase(false);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        BackupService.writeDatabaseDump(database.connection, output, "test_db");

        String dump = output.toString(StandardCharsets.UTF_8);
        assertTrue(dump.contains("CONSTRAINT `fk_child_parent` FOREIGN KEY (`parent_id`) REFERENCES `parent` (`id`)"));
        assertTrue(dump.contains("INSERT INTO `parent` VALUES (1);"));
        assertTrue(dump.contains("INSERT INTO `child` VALUES (2, 'Kopi ☕ \\'baik\\'\\\\baru\\nbaris');"));
        assertTrue(dump.contains("SET FOREIGN_KEY_CHECKS=0;"));
        assertTrue(dump.contains("SET FOREIGN_KEY_CHECKS=1;"));
        assertTrue(database.startedReadOnlySnapshot);
        assertTrue(database.committed);
    }

    @Test
    void dumpJdbcMenolakTriggerSebelumMenghasilkanSql() {
        FakeDatabase database = new FakeDatabase(true);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        SQLException error = assertThrows(SQLException.class,
                () -> BackupService.writeDatabaseDump(database.connection, output, "test_db"));

        assertTrue(error.getMessage().contains("TRIGGER"));
        assertEquals(0, output.size());
        assertTrue(database.rolledBack);
    }

    @Test
    void retensiHarianDanBulananTerpisahDanRiwayatMemvalidasiArsip() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 16, 13, 57);
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        Path expiredDaily = createBackupAt(BackupService.Category.HARIAN, now.minusDays(14), evidence);
        Path boundaryDaily = createBackupAt(BackupService.Category.HARIAN, now.minusDays(13), evidence);
        Path recentDaily = createBackupAt(BackupService.Category.HARIAN, now.minusDays(1), evidence);
        Path expiredMonthly = createBackupAt(BackupService.Category.BULANAN, now.minusMonths(12), evidence);
        Path boundaryMonthly = createBackupAt(BackupService.Category.BULANAN, now.minusMonths(11), evidence);
        Path recentMonthly = createBackupAt(BackupService.Category.BULANAN, now.minusMonths(1), evidence);
        for (int daysAgo = 12; daysAgo >= 2; daysAgo--) {
            createBackupAt(BackupService.Category.HARIAN, now.minusDays(daysAgo), evidence);
        }
        for (int monthsAgo = 10; monthsAgo >= 2; monthsAgo--) {
            createBackupAt(BackupService.Category.BULANAN, now.minusMonths(monthsAgo), evidence);
        }
        BackupService service = service(evidence, output -> output.write("SQL".getBytes(StandardCharsets.UTF_8)),
                Clock.fixed(now.atZone(ZoneId.of("Asia/Jakarta")).toInstant(), ZoneId.of("Asia/Jakarta")));

        Path latestDaily = service.createBackup(BackupService.Category.HARIAN);

        assertFalse(Files.exists(expiredDaily));
        assertTrue(Files.exists(boundaryDaily));
        assertTrue(Files.exists(recentDaily));
        assertTrue(Files.exists(expiredMonthly));
        assertTrue(Files.exists(boundaryMonthly));
        assertEquals(14, countSuccessful(service.readHistory(BackupService.Category.HARIAN)));
        assertEquals(latestDaily, service.createBackup(BackupService.Category.HARIAN));

        Path invalidArchive = latestDaily.getParent().resolve("rusak.zip");
        Files.writeString(invalidArchive, "bukan zip", StandardCharsets.UTF_8);
        Files.writeString(latestDaily.getParent().resolve("belum-selesai.part"), "partial", StandardCharsets.UTF_8);
        List<BackupEntry> dailyHistory = service.readHistory(BackupService.Category.HARIAN);
        assertEquals(15, dailyHistory.size());
        assertEquals(14, countSuccessful(dailyHistory));
        assertTrue(dailyHistory.stream().anyMatch(entry -> entry.getStatus().equals("Tidak valid")
                && entry.getPath().equals(invalidArchive)));
        assertFalse(dailyHistory.stream().anyMatch(entry -> entry.getPath().toString().endsWith(".part")));

        service.createBackup(BackupService.Category.BULANAN);

        assertFalse(Files.exists(expiredMonthly));
        assertTrue(Files.exists(boundaryMonthly));
        assertTrue(Files.exists(recentMonthly));
        assertEquals(12, countSuccessful(service.readHistory(BackupService.Category.BULANAN)));
        assertTrue(Files.exists(boundaryDaily));
        assertTrue(Files.exists(recentDaily));
        assertTrue(Files.exists(latestDaily));
        assertEquals(14, countSuccessful(service.readHistory(BackupService.Category.HARIAN)));
    }

    @Test
    void refreshHarianMembuatDumpBaruDanMembersihkanArsipKedaluwarsaSetelahBerhasil() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 16, 13, 57);
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        BackupService service = service(evidence, output -> output.write("SQL".getBytes(StandardCharsets.UTF_8)),
                Clock.fixed(now.atZone(zone).toInstant(), zone));
        Path existing = service.createBackup(BackupService.Category.HARIAN);
        Path oldArchiveSource = createBackupAt(BackupService.Category.HARIAN, now.minusDays(14), evidence,
                temporaryDirectory.resolve("seed-backup"));
        Path dailySeedRoot = temporaryDirectory.resolve("recent-daily-seeds");
        for (int daysAgo = 13; daysAgo >= 1; daysAgo--) {
            Path recentSource = createBackupAt(BackupService.Category.HARIAN, now.minusDays(daysAgo), evidence,
                    dailySeedRoot);
            Files.copy(recentSource, existing.getParent().resolve(recentSource.getFileName()));
        }
        Path expiredArchive = existing.getParent().resolve("expired-copy.zip");
        Files.copy(oldArchiveSource, expiredArchive);

        Path retry = service.createBackup(BackupService.Category.HARIAN);

        assertEquals(existing, retry);
        assertFalse(Files.exists(expiredArchive));
    }

    @Test
    void kegagalanBackupBaruMempertahankanArsipLama() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 16, 13, 57);
        Path evidence = temporaryDirectory.resolve("evidence-absent");
        Path oldArchiveSource = createBackupAt(BackupService.Category.HARIAN, now.minusDays(14), evidence,
                temporaryDirectory.resolve("seed-backup"));
        Path categoryDirectory = temporaryDirectory.resolve("backup").resolve("harian");
        Files.createDirectories(categoryDirectory);
        Path oldArchive = categoryDirectory.resolve("expired-copy.zip");
        Files.copy(oldArchiveSource, oldArchive);
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        BackupService service = service(evidence, output -> {
            throw new IOException("simulasi dump gagal");
        }, Clock.fixed(now.atZone(zone).toInstant(), zone));

        assertThrows(IOException.class, () -> service.createBackup(BackupService.Category.HARIAN));

        assertTrue(Files.exists(oldArchive));
    }

    private long countSuccessful(List<BackupEntry> entries) {
        return entries.stream().filter(entry -> entry.getStatus().equals("Berhasil")).count();
    }

    private String readSql(Path archive) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile(), StandardCharsets.UTF_8);
             InputStream input = zip.getInputStream(zip.getEntry("db_rekap_anggaran.sql"))) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private BackupService service(Path evidence, BackupService.DumpWriter dumpWriter, Clock clock) {
        return service(temporaryDirectory.resolve("backup"), evidence, dumpWriter, clock);
    }

    private BackupService service(Path backupRoot, Path evidence, BackupService.DumpWriter dumpWriter, Clock clock) {
        return new BackupService(backupRoot, evidence,
                dumpWriter, "test-version", clock);
    }

    private Path createBackupAt(BackupService.Category category, LocalDateTime createdAt, Path evidence) throws IOException {
        return createBackupAt(category, createdAt, evidence, temporaryDirectory.resolve("backup"));
    }

    private Path createBackupAt(BackupService.Category category, LocalDateTime createdAt, Path evidence,
                                Path backupRoot) throws IOException {
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        Clock clock = Clock.fixed(createdAt.atZone(zone).toInstant(), zone);
        Path targetRoot = backupRoot;
        if (category == BackupService.Category.BULANAN) {
            targetRoot = temporaryDirectory.resolve("monthly-seeds")
                    .resolve(YearMonth.from(createdAt).toString());
        }
        BackupService service = new BackupService(targetRoot, evidence,
                output -> output.write("SQL".getBytes(StandardCharsets.UTF_8)), "test-version", clock);
        if (category == BackupService.Category.BULANAN) {
            service.createBackup(BackupService.Category.HARIAN);
            Path monthlyArchive = service.createBackup(BackupService.Category.BULANAN);
            Path targetDirectory = backupRoot.resolve("bulanan");
            Files.createDirectories(targetDirectory);
            return Files.copy(monthlyArchive, targetDirectory.resolve(monthlyArchive.getFileName()));
        }
        return service.createBackup(category);
    }

    private static ResultSet resultSet(List<String> labels, List<Object[]> rows) {
        int[] rowIndex = {-1};
        ResultSetMetaData metadata = proxy(ResultSetMetaData.class, (instance, method, args) -> {
            if (method.getName().equals("getColumnCount")) return labels.size();
            if (method.getName().equals("getColumnLabel") || method.getName().equals("getColumnName")) {
                return labels.get((Integer) args[0] - 1);
            }
            return defaultValue(method.getReturnType());
        });
        return proxy(ResultSet.class, (instance, method, args) -> switch (method.getName()) {
            case "next" -> ++rowIndex[0] < rows.size();
            case "getMetaData" -> metadata;
            case "getString", "getObject" -> {
                int column = args[0] instanceof Integer index
                        ? index - 1 : labels.indexOf(args[0].toString().toUpperCase(java.util.Locale.ROOT));
                if (column < 0 || column >= labels.size()) throw new SQLException("Kolom hasil tiruan tidak dikenal.");
                yield rows.get(rowIndex[0])[column];
            }
            default -> defaultValue(method.getReturnType());
        });
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive() || type == void.class) return null;
        if (type == boolean.class) return false;
        if (type == char.class) return '\0';
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == float.class) return 0f;
        if (type == double.class) return 0d;
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    private static final class FakeDatabase {
        private static final String PARENT_DDL =
                "CREATE TABLE `parent` (`id` int NOT NULL, PRIMARY KEY (`id`)) ENGINE=InnoDB";
        private static final String CHILD_DDL =
                "CREATE TABLE `child` (`id` int NOT NULL, `parent_id` int NOT NULL, " +
                        "CONSTRAINT `fk_child_parent` FOREIGN KEY (`parent_id`) REFERENCES `parent` (`id`)) ENGINE=InnoDB";

        private final boolean containsTrigger;
        private boolean committed;
        private boolean rolledBack;
        private boolean startedReadOnlySnapshot;
        private final Connection connection;

        private FakeDatabase(boolean containsTrigger) {
            this.containsTrigger = containsTrigger;
            DatabaseMetaData metadata = proxy(DatabaseMetaData.class, (instance, method, args) -> {
                if (method.getName().equals("getTables")) {
                    return resultSet(List.of("TABLE_NAME", "TABLE_TYPE"), List.<Object[]>of(
                            new Object[]{"child", "TABLE"}, new Object[]{"parent", "TABLE"}));
                }
                return defaultValue(method.getReturnType());
            });
            this.connection = proxy(Connection.class, (instance, method, args) -> switch (method.getName()) {
                case "getMetaData" -> metadata;
                case "getCatalog" -> "test_db";
                case "prepareStatement" -> preparedStatement((String) args[0]);
                case "createStatement" -> statement();
                case "commit" -> {
                    committed = true;
                    yield null;
                }
                case "rollback" -> {
                    rolledBack = true;
                    yield null;
                }
                default -> defaultValue(method.getReturnType());
            });
        }

        private PreparedStatement preparedStatement(String sql) {
            return proxy(PreparedStatement.class, (instance, method, args) -> {
                if (method.getName().equals("executeQuery")) return preparedQuery(sql);
                return defaultValue(method.getReturnType());
            });
        }

        private Statement statement() {
            return proxy(Statement.class, (instance, method, args) -> {
                if (method.getName().equals("executeQuery")) return query((String) args[0]);
                if (method.getName().equals("execute") && args[0].toString().contains("WITH CONSISTENT SNAPSHOT, READ ONLY")) {
                    startedReadOnlySnapshot = true;
                    return false;
                }
                return defaultValue(method.getReturnType());
            });
        }

        private ResultSet preparedQuery(String sql) {
            if (sql.contains("information_schema.TABLES")) {
                return resultSet(List.of("TABLE_NAME", "ENGINE"), List.<Object[]>of(
                        new Object[]{"child", "InnoDB"}, new Object[]{"parent", "InnoDB"}));
            }
            List<Object[]> rows = containsTrigger
                    ? List.<Object[]>of(new Object[]{"TRIGGER", "trg_child"}) : List.of();
            return resultSet(List.of("OBJECT_TYPE", "OBJECT_NAME"), rows);
        }

        private ResultSet query(String sql) throws SQLException {
            if (sql.startsWith("SHOW CREATE TABLE")) {
                String name = sql.contains("`child`") ? "child" : "parent";
                return resultSet(List.of("TABLE", "CREATE TABLE"), List.<Object[]>of(
                        new Object[]{name, name.equals("child") ? CHILD_DDL : PARENT_DDL}));
            }
            if (sql.startsWith("SELECT * FROM")) {
                if (sql.contains("`child`")) {
                    return resultSet(List.of("id", "description"), List.<Object[]>of(
                            new Object[]{2, "Kopi ☕ 'baik'\\baru\nbaris"}));
                }
                return resultSet(List.of("id"), List.<Object[]>of(new Object[]{1}));
            }
            throw new SQLException("Query tiruan tidak didukung: " + sql);
        }
    }
}