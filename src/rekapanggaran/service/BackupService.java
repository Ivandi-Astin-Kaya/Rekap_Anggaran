package rekapanggaran.service;

import rekapanggaran.config.ApplicationPaths;
import rekapanggaran.config.DatabaseConfig;
import rekapanggaran.model.BackupEntry;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.Blob;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.SQLXML;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public class BackupService {
    private static final Logger LOGGER = Logger.getLogger(BackupService.class.getName());
    private static final String SQL_ENTRY = "db_rekap_anggaran.sql";
    private static final String MANIFEST_ENTRY = "manifest.properties";
    private static final String EVIDENCE_ENTRY = "bukti-realisasi/";
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final ReentrantLock BACKUP_LOCK = new ReentrantLock();

    private final Path backupRoot;
    private final Path evidenceRoot;
    private final DumpWriter dumpWriter;
    private final String applicationVersion;
    private final Clock clock;

    public BackupService() {
        this(ApplicationPaths.resolve("backup"), ApplicationPaths.resolve("data", "bukti-realisasi"),
                BackupService::writeDatabaseDump, applicationVersion(), Clock.systemDefaultZone());
    }

    BackupService(Path backupRoot, Path evidenceRoot, DumpWriter dumpWriter,
                  String applicationVersion, Clock clock) {
        this.backupRoot = backupRoot.toAbsolutePath().normalize();
        this.evidenceRoot = evidenceRoot.toAbsolutePath().normalize();
        this.dumpWriter = dumpWriter;
        this.applicationVersion = applicationVersion == null || applicationVersion.isBlank()
                ? "unknown" : applicationVersion;
        this.clock = clock;
    }

    public Path createBackup(Category category) throws IOException {
        if (category == null) {
            throw new IllegalArgumentException("Kategori backup wajib dipilih.");
        }

        BACKUP_LOCK.lock();
        try {
            return createBackupLocked(category);
        } finally {
            BACKUP_LOCK.unlock();
        }
    }

    public Path createDailyBackupIfMissing() throws IOException {
        BACKUP_LOCK.lock();
        try {
            BackupEntry existingBackup = findExistingDailyBackup(LocalDate.now(clock));
            return existingBackup == null ? createBackupLocked(Category.HARIAN) : existingBackup.getPath();
        } finally {
            BACKUP_LOCK.unlock();
        }
    }

    public Path refreshDailyBackup() throws IOException {
        return createBackup(Category.HARIAN);
    }

    public Path createOrUpdateMonthlyBackup() throws IOException {
        return createBackup(Category.BULANAN);
    }

    private BackupEntry findExistingDailyBackup(LocalDate date) throws IOException {
        return readHistory(Category.HARIAN).stream()
                .filter(entry -> "Berhasil".equals(entry.getStatus()))
                .filter(entry -> entry.getCreatedAt().toLocalDate().equals(date))
                .max(Comparator.comparing(BackupEntry::getCreatedAt)
                        .thenComparing(entry -> entry.getPath().toString()))
                .orElse(null);
    }

    private Path createBackupLocked(Category category) throws IOException {
        LocalDateTime createdAt = LocalDateTime.now(clock);
        Path categoryDirectory = backupRoot.resolve(category.directoryName);
        Path partialFile = null;
        BackupArchive monthlySource = null;
        BackupEntry existingMonthlyBackup = null;
        String stage = "menyiapkan folder backup";

        try {
            Files.createDirectories(backupRoot);
            if (Files.isSymbolicLink(backupRoot)
                    || !Files.isDirectory(backupRoot, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Folder backup bukan folder biasa yang aman.");
            }
            cleanupPartialFiles();
            if (Files.isSymbolicLink(categoryDirectory)) {
                throw new IOException("Folder kategori backup tidak boleh berupa tautan simbolis.");
            }
            Files.createDirectories(categoryDirectory);
            if (category == Category.BULANAN) {
                stage = "memeriksa arsip Bulanan yang sudah tersedia";
                existingMonthlyBackup = findExistingMonthlyBackup(YearMonth.from(createdAt));
                stage = "memilih snapshot Harian sumber";
                monthlySource = findLatestDailySnapshot(YearMonth.from(createdAt));
                if (monthlySource == null) {
                    if (existingMonthlyBackup != null) {
                        return existingMonthlyBackup.getPath();
                    }
                    throw new IOException("Belum ada snapshot Harian valid pada bulan ini; backup Bulanan tidak dibuat.");
                }
                if (existingMonthlyBackup != null && existingMonthlyBackup.getSourceSnapshotAt() != null
                        && !monthlySource.createdAt().isAfter(existingMonthlyBackup.getSourceSnapshotAt())) {
                    return existingMonthlyBackup.getPath();
                }
            }
            Path finalFile = category == Category.BULANAN && existingMonthlyBackup != null
                    ? existingMonthlyBackup.getPath() : nextArchivePath(categoryDirectory, category, createdAt);
            partialFile = categoryDirectory.resolve(finalFile.getFileName() + "." + UUID.randomUUID() + ".part");

            try (OutputStream fileOutput = new BufferedOutputStream(Files.newOutputStream(
                    partialFile, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE));
                 ZipOutputStream zip = new ZipOutputStream(fileOutput, StandardCharsets.UTF_8)) {
                if (monthlySource == null) {
                    stage = "membuat dump database";
                    zip.putNextEntry(new ZipEntry(SQL_ENTRY));
                    dumpWriter.write(new NonClosingOutputStream(zip));
                    zip.closeEntry();

                    stage = "menyalin foto bukti";
                    copyEvidence(zip);
                } else {
                    stage = "menyalin snapshot Harian sumber";
                    copySnapshotContent(monthlySource, zip);
                }

                stage = "menulis manifest backup";
                writeManifest(zip, category, createdAt,
                        monthlySource == null ? null : monthlySource.createdAt());
            }

            stage = "memverifikasi isi ZIP";
            verifyArchive(partialFile, category, createdAt,
                    monthlySource == null ? null : monthlySource.createdAt());

            stage = "mempublikasikan ZIP";
            try {
                Files.move(partialFile, finalFile, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                throw new IOException("Lokasi backup tidak mendukung pemindahan atomik; arsip tidak dipublikasikan.", e);
            }
            try {
                cleanupExpiredBackups(category);
            } catch (IOException e) {
                LOGGER.warning("Backup berhasil dibuat, tetapi retensi " + category.displayName +
                        " belum dapat dibersihkan: " + e.getMessage());
            }
            return finalFile;
        } catch (Exception e) {
            IOException failure = new IOException("Backup " + category.displayName + " gagal saat " + stage + ": " +
                    friendlyDetail(e), e);
            if (partialFile != null) {
                try {
                    Files.deleteIfExists(partialFile);
                } catch (IOException cleanupError) {
                    failure.addSuppressed(cleanupError);
                    failure = new IOException(failure.getMessage() + " Berkas sementara mungkin masih tertinggal di: " +
                            partialFile, failure);
                }
            }
            throw failure;
        }
    }

    private void cleanupPartialFiles() throws IOException {
        if (!Files.exists(backupRoot, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        if (Files.isSymbolicLink(backupRoot) || !Files.isDirectory(backupRoot, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Folder backup bukan folder biasa yang aman.");
        }
        for (Category category : Category.values()) {
            Path categoryDirectory = backupRoot.resolve(category.directoryName);
            if (!Files.exists(categoryDirectory, LinkOption.NOFOLLOW_LINKS)
                    || Files.isSymbolicLink(categoryDirectory)
                    || !Files.isDirectory(categoryDirectory, LinkOption.NOFOLLOW_LINKS)) {
                continue;
            }
            try (var files = Files.list(categoryDirectory)) {
                for (Path file : files.toList()) {
                    if (file.getFileName().toString().endsWith(".part")
                            && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                            && !Files.isSymbolicLink(file)) {
                        try {
                            Files.deleteIfExists(file);
                        } catch (IOException e) {
                            LOGGER.warning("Berkas parsial backup lama tidak dapat dibersihkan: " + file);
                        }
                    }
                }
            }
        }
    }

    private Path nextArchivePath(Path categoryDirectory, Category category, LocalDateTime createdAt) {
        String period = category == Category.HARIAN
                ? createdAt.toLocalDate().toString().replace("-", "")
                : YearMonth.from(createdAt).toString().replace("-", "");
        return categoryDirectory.resolve("RekapAnggaran_" + category.name() + "_" + period + ".zip");
    }

    public List<BackupEntry> readHistory(Category category) throws IOException {
        if (category == null) {
            throw new IllegalArgumentException("Kategori backup wajib dipilih.");
        }
        Path categoryDirectory = backupRoot.resolve(category.directoryName);
        if (!Files.exists(categoryDirectory, LinkOption.NOFOLLOW_LINKS)) {
            return List.of();
        }
        if (Files.isSymbolicLink(categoryDirectory) || !Files.isDirectory(categoryDirectory, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Folder riwayat backup " + category.displayName + " bukan folder yang valid.");
        }

        List<BackupEntry> history = new ArrayList<>();
        try (var files = Files.list(categoryDirectory)) {
            for (Path file : files.toList()) {
                String fileName = file.getFileName().toString();
                if (!fileName.toLowerCase(java.util.Locale.ROOT).endsWith(".zip")
                        || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                    continue;
                }

                LocalDateTime createdAt = LocalDateTime.ofInstant(
                        Files.getLastModifiedTime(file, LinkOption.NOFOLLOW_LINKS).toInstant(), clock.getZone());
                LocalDateTime sourceSnapshotAt = null;
                String status = "Tidak valid";
                try {
                    Properties manifest = inspectArchive(file);
                    LocalDateTime manifestDate = LocalDateTime.parse(manifest.getProperty("createdAt"));
                    String sourceSnapshotDate = manifest.getProperty("sourceSnapshotAt");
                    if (sourceSnapshotDate != null) {
                        sourceSnapshotAt = LocalDateTime.parse(sourceSnapshotDate);
                    }
                    if (category.name().equals(manifest.getProperty("category"))) {
                        createdAt = manifestDate;
                        status = "Berhasil";
                    } else {
                        createdAt = manifestDate;
                    }
                } catch (IOException | RuntimeException ignored) {
                    // Arsip rusak tetap terlihat dengan status tidak valid, bukan dianggap backup berhasil.
                }
                history.add(new BackupEntry(category.name(), createdAt, status, Files.size(file), file,
                        sourceSnapshotAt));
            }
        }
        history.sort(Comparator.comparing(BackupEntry::getCreatedAt).reversed()
                .thenComparing(entry -> entry.getPath().toString()));
        return List.copyOf(history);
    }

    public Path copyBackup(BackupEntry entry, Path destination) throws IOException {
        if (entry == null || destination == null || !"Berhasil".equals(entry.getStatus())) {
            throw new IOException("Pilih arsip backup yang berstatus berhasil sebelum menyimpan salinan.");
        }

        Category category;
        try {
            category = Category.valueOf(entry.getCategory());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IOException("Kategori arsip backup tidak valid.", e);
        }

        Path categoryDirectory = backupRoot.resolve(category.directoryName).normalize();
        Path source = entry.getPath() == null ? null : entry.getPath().toAbsolutePath().normalize();
        if (source == null || !source.startsWith(categoryDirectory) || source.equals(categoryDirectory)
                || Files.isSymbolicLink(categoryDirectory)
                || !Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Arsip yang dipilih sudah tidak tersedia pada folder riwayat backup.");
        }

        Properties sourceManifest = inspectArchive(source);
        LocalDateTime createdAt;
        try {
            createdAt = LocalDateTime.parse(sourceManifest.getProperty("createdAt"));
        } catch (RuntimeException e) {
            throw new IOException("Tanggal pada manifest backup tidak valid.", e);
        }
        String sourceSnapshotAt = sourceManifest.getProperty("sourceSnapshotAt");
        String selectedSourceSnapshotAt = entry.getSourceSnapshotAt() == null
                ? null : entry.getSourceSnapshotAt().toString();
        if (!category.name().equals(sourceManifest.getProperty("category"))
                || !createdAt.equals(entry.getCreatedAt())
                || !Objects.equals(sourceSnapshotAt, selectedSourceSnapshotAt)) {
            throw new IOException("Arsip backup berubah atau tidak lagi sesuai dengan riwayat yang dipilih.");
        }

        Path target = destination.toAbsolutePath().normalize();
        if (target.equals(source)) {
            throw new IOException("Pilih lokasi lain agar arsip sumber tetap tidak berubah.");
        }
        if (target.startsWith(backupRoot)) {
            throw new IOException("Simpan salinan di luar folder backup aplikasi agar arsip riwayat tidak tertimpa.");
        }
        Path targetDirectory = target.getParent();
        if (target.getFileName() == null || targetDirectory == null
                || !Files.isDirectory(targetDirectory) || Files.isSymbolicLink(target)) {
            throw new IOException("Lokasi tujuan tidak valid atau folder tujuan tidak dapat diakses.");
        }

        Path temporaryFile = targetDirectory.resolve(target.getFileName() + "." + UUID.randomUUID() + ".part");
        try {
            Files.copy(source, temporaryFile);
            if (Files.size(source) != Files.size(temporaryFile) || Files.mismatch(source, temporaryFile) != -1) {
                throw new IOException("Salinan arsip tidak identik dengan ZIP sumber.");
            }
            if (!sourceManifest.equals(inspectArchive(temporaryFile))) {
                throw new IOException("Verifikasi salinan ZIP tidak cocok dengan arsip sumber.");
            }
            try {
                Files.move(temporaryFile, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporaryFile, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return target;
        } catch (IOException e) {
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw new IOException("Salinan backup gagal: " + e.getMessage(), e);
        }
    }

    private BackupEntry findExistingMonthlyBackup(YearMonth month) throws IOException {
        return readHistory(Category.BULANAN).stream()
                .filter(entry -> "Berhasil".equals(entry.getStatus()))
                .filter(entry -> YearMonth.from(entry.getCreatedAt()).equals(month))
                .max(Comparator.comparing(BackupEntry::getSourceSnapshotAt,
                                Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(BackupEntry::getCreatedAt)
                        .thenComparing(entry -> entry.getPath().toString()))
                .orElse(null);
    }

    private BackupArchive findLatestDailySnapshot(YearMonth month) throws IOException {
        return readHistory(Category.HARIAN).stream()
                .filter(entry -> "Berhasil".equals(entry.getStatus()))
                .filter(entry -> YearMonth.from(entry.getCreatedAt()).equals(month))
                .max(Comparator.comparing(BackupEntry::getCreatedAt)
                        .thenComparing(entry -> entry.getPath().toString()))
                .map(entry -> new BackupArchive(entry.getPath(), entry.getCreatedAt()))
                .orElse(null);
    }

    private void copySnapshotContent(BackupArchive source, ZipOutputStream target) throws IOException {
        Properties sourceManifest = inspectArchive(source.path());
        if (!Category.HARIAN.name().equals(sourceManifest.getProperty("category"))
                || !source.createdAt().toString().equals(sourceManifest.getProperty("createdAt"))) {
            throw new IOException("Snapshot Harian sumber berubah atau tidak lagi valid.");
        }

        try (ZipFile sourceZip = new ZipFile(source.path().toFile(), StandardCharsets.UTF_8)) {
            var entries = sourceZip.entries();
            byte[] buffer = new byte[BUFFER_SIZE];
            while (entries.hasMoreElements()) {
                ZipEntry sourceEntry = entries.nextElement();
                if (MANIFEST_ENTRY.equals(sourceEntry.getName())) {
                    continue;
                }
                target.putNextEntry(new ZipEntry(sourceEntry.getName()));
                try (InputStream input = new BufferedInputStream(sourceZip.getInputStream(sourceEntry))) {
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        target.write(buffer, 0, count);
                    }
                }
                target.closeEntry();
            }
        }
    }

    private void cleanupExpiredBackups(Category category) throws IOException {
        Path categoryDirectory = backupRoot.resolve(category.directoryName);
        List<Path> archives;
        try (var files = Files.list(categoryDirectory)) {
            archives = files.toList();
        }
        List<BackupArchive> validArchives = new ArrayList<>();
        for (Path file : archives) {
            if (!file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".zip")
                    || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                continue;
            }
            Properties manifest;
            try {
                manifest = inspectArchive(file);
            } catch (IOException | RuntimeException ignored) {
                // Arsip yang tidak valid tidak dihapus otomatis.
                continue;
            }
            if (!category.name().equals(manifest.getProperty("category"))) {
                continue;
            }
            LocalDateTime createdAt;
            try {
                createdAt = LocalDateTime.parse(manifest.getProperty("createdAt"));
            } catch (RuntimeException ignored) {
                continue;
            }
            validArchives.add(new BackupArchive(file, createdAt));
        }

        validArchives.sort(Comparator.comparing(BackupArchive::createdAt).reversed()
                .thenComparing(archive -> archive.path().toString()));
        Set<String> retainedPeriods = new HashSet<>();
        int retainedCount = 0;
        int maximumPeriods = category == Category.HARIAN ? 14 : 12;
        for (BackupArchive archive : validArchives) {
            String period = category == Category.HARIAN
                    ? LocalDate.from(archive.createdAt()).toString()
                    : YearMonth.from(archive.createdAt()).toString();
            if (!retainedPeriods.contains(period) && retainedCount < maximumPeriods) {
                retainedPeriods.add(period);
                retainedCount++;
            } else {
                Files.deleteIfExists(archive.path());
            }
        }
    }

    private void copyEvidence(ZipOutputStream zip) throws IOException {
        zip.putNextEntry(new ZipEntry(EVIDENCE_ENTRY));
        zip.closeEntry();

        if (!Files.exists(evidenceRoot, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        if (Files.isSymbolicLink(evidenceRoot) || !Files.isDirectory(evidenceRoot, LinkOption.NOFOLLOW_LINKS)
                || !Files.isReadable(evidenceRoot)) {
            throw new IOException("Folder data/bukti-realisasi tidak dapat dibaca sebagai folder biasa.");
        }

        Files.walkFileTree(evidenceRoot, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) throws IOException {
                if (!directory.equals(evidenceRoot)) {
                    String entryName = evidenceEntryName(directory) + "/";
                    zip.putNextEntry(new ZipEntry(entryName));
                    zip.closeEntry();
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                if (attributes.isSymbolicLink() || !attributes.isRegularFile() || !Files.isReadable(file)) {
                    throw new IOException("Berkas bukti bukan berkas biasa atau tidak dapat dibaca: " +
                            evidenceRoot.relativize(file));
                }
                zip.putNextEntry(new ZipEntry(evidenceEntryName(file)));
                try (InputStream input = new BufferedInputStream(Files.newInputStream(file))) {
                    input.transferTo(zip);
                }
                zip.closeEntry();
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private String evidenceEntryName(Path path) throws IOException {
        Path relative = evidenceRoot.relativize(path).normalize();
        if (relative.isAbsolute() || relative.startsWith("..")) {
            throw new IOException("Path foto bukti berada di luar folder yang dicadangkan.");
        }
        return EVIDENCE_ENTRY + relative.toString().replace('\\', '/');
    }

    private void writeManifest(ZipOutputStream zip, Category category, LocalDateTime createdAt,
                               LocalDateTime sourceSnapshotAt) throws IOException {
        Properties manifest = new Properties();
        manifest.setProperty("createdAt", createdAt.toString());
        manifest.setProperty("category", category.name());
        manifest.setProperty("applicationVersion", applicationVersion);
        manifest.setProperty("status", "SUCCESS");
        if (sourceSnapshotAt != null) {
            manifest.setProperty("sourceSnapshotAt", sourceSnapshotAt.toString());
        }

        zip.putNextEntry(new ZipEntry(MANIFEST_ENTRY));
        Writer writer = new BufferedWriter(new OutputStreamWriter(new NonClosingOutputStream(zip), StandardCharsets.UTF_8));
        manifest.store(writer, "RekapAnggaran backup metadata");
        writer.flush();
        zip.closeEntry();
    }

    private void verifyArchive(Path archive, Category category, LocalDateTime createdAt,
                               LocalDateTime sourceSnapshotAt) throws IOException {
        Properties manifest = inspectArchive(archive);
        if (!category.name().equals(manifest.getProperty("category"))
                || !createdAt.toString().equals(manifest.getProperty("createdAt"))
                || !applicationVersion.equals(manifest.getProperty("applicationVersion"))
                || (sourceSnapshotAt != null
                && !sourceSnapshotAt.toString().equals(manifest.getProperty("sourceSnapshotAt")))) {
            throw new IOException("Metadata manifest tidak sesuai dengan backup yang dibuat.");
        }
    }

    private Properties inspectArchive(Path archive) throws IOException {
        Set<String> entries = new HashSet<>();
        Properties manifest = new Properties();
        boolean hasSql = false;
        boolean hasEvidenceDirectory = false;

        try (ZipFile zip = new ZipFile(archive.toFile(), StandardCharsets.UTF_8)) {
            var enumeration = zip.entries();
            byte[] buffer = new byte[BUFFER_SIZE];
            while (enumeration.hasMoreElements()) {
                ZipEntry entry = enumeration.nextElement();
                if (!entries.add(entry.getName())) {
                    throw new IOException("ZIP berisi nama entri yang berulang: " + entry.getName());
                }
                if (entry.getName().equals(SQL_ENTRY)) {
                    hasSql = true;
                    if (entry.getSize() <= 0) {
                        throw new IOException("Dump database di dalam ZIP kosong.");
                    }
                } else if (entry.getName().equals(EVIDENCE_ENTRY)) {
                    hasEvidenceDirectory = true;
                } else if (entry.getName().equals(MANIFEST_ENTRY)) {
                    try (Reader reader = new BufferedReader(new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8))) {
                        manifest.load(reader);
                    }
                    continue;
                }
                try (InputStream input = new BufferedInputStream(zip.getInputStream(entry))) {
                    while (input.read(buffer) != -1) {
                        // Membaca sampai akhir memeriksa integritas dan CRC setiap entri.
                    }
                }
            }
        }

        if (!hasSql || !hasEvidenceDirectory || !entries.contains(MANIFEST_ENTRY)) {
            throw new IOException("ZIP tidak memuat dump database, folder bukti, dan manifest yang diwajibkan.");
        }
        if (manifest.getProperty("createdAt") == null || manifest.getProperty("category") == null
                || manifest.getProperty("applicationVersion") == null
                || !"SUCCESS".equals(manifest.getProperty("status"))) {
            throw new IOException("Metadata manifest tidak lengkap atau tidak berstatus berhasil.");
        }
        try {
            Category category = Category.valueOf(manifest.getProperty("category"));
            LocalDateTime createdAt = LocalDateTime.parse(manifest.getProperty("createdAt"));
            String sourceSnapshotAt = manifest.getProperty("sourceSnapshotAt");
            if (category == Category.BULANAN) {
                if (sourceSnapshotAt == null
                        || !YearMonth.from(createdAt).equals(YearMonth.from(LocalDateTime.parse(sourceSnapshotAt)))) {
                    throw new IOException("Metadata Bulanan tidak menunjuk snapshot Harian dalam bulan yang sama.");
                }
            }
        } catch (RuntimeException e) {
            throw new IOException("Kategori atau tanggal pada manifest backup tidak valid.", e);
        }
        return manifest;
    }

    private static void writeDatabaseDump(OutputStream output) throws Exception {
        try (Connection connection = DatabaseConfig.getConnection()) {
            String databaseName = connection.getCatalog();
            if (databaseName == null || databaseName.isBlank()) {
                databaseName = DatabaseConfig.getDatabaseName();
            }
            writeDatabaseDump(connection, output, databaseName);
        }
    }

    static void writeDatabaseDump(Connection connection, OutputStream output, String databaseName) throws Exception {
        connection.setReadOnly(true);
        connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        connection.setAutoCommit(false);
        try {
            try (Statement transaction = connection.createStatement()) {
                transaction.execute("START TRANSACTION WITH CONSISTENT SNAPSHOT, READ ONLY");
            }
            List<String> tableNames = readTableNames(connection, databaseName);
            if (tableNames.isEmpty()) {
                throw new SQLException("Database tidak memiliki tabel yang dapat dicadangkan.");
            }
            ensureNoUnsupportedObjects(connection, databaseName);
            ensureInnoDbTables(connection, databaseName, tableNames);

            Writer writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
            writer.write("-- Dump JDBC RekapAnggaran; dibuat " + LocalDateTime.now() + "\n");
            writer.write("CREATE DATABASE IF NOT EXISTS " + quoteIdentifier(databaseName) +
                    " CHARACTER SET utf8mb4;\nUSE " + quoteIdentifier(databaseName) + ";\n");
            writer.write("SET NAMES utf8mb4;\nSET SQL_MODE='NO_AUTO_VALUE_ON_ZERO';\nSET FOREIGN_KEY_CHECKS=0;\n\n");

            Map<String, String> definitions = new HashMap<>();
            for (String tableName : tableNames) {
                String definition = readCreateTable(connection, tableName);
                definitions.put(tableName, definition);
                writer.write(definition);
                writer.write(";\n\n");
            }
            writer.flush();

            for (String tableName : tableNames) {
                writeTableRows(connection, tableName, writer);
            }
            writer.write("SET FOREIGN_KEY_CHECKS=1;\n");
            writer.flush();

            if (!tableNames.equals(readTableNames(connection, databaseName))) {
                throw new SQLException("Daftar tabel berubah selama backup. Ulangi saat tidak ada migrasi skema.");
            }
            ensureNoUnsupportedObjects(connection, databaseName);
            for (String tableName : tableNames) {
                if (!definitions.get(tableName).equals(readCreateTable(connection, tableName))) {
                    throw new SQLException("Definisi tabel " + tableName + " berubah selama backup.");
                }
            }
            connection.commit();
        } catch (Exception e) {
            try {
                connection.rollback();
            } catch (SQLException rollbackError) {
                e.addSuppressed(rollbackError);
            }
            throw e;
        }
    }

    private static List<String> readTableNames(Connection connection, String databaseName) throws SQLException {
        DatabaseMetaData metadata = connection.getMetaData();
        List<String> tableNames = new ArrayList<>();
        try (ResultSet tables = metadata.getTables(databaseName, null, "%", new String[]{"TABLE", "VIEW"})) {
            while (tables.next()) {
                String name = tables.getString("TABLE_NAME");
                String type = tables.getString("TABLE_TYPE");
                if ("VIEW".equalsIgnoreCase(type)) {
                    throw new SQLException("Database berisi view '" + name + "' yang belum didukung; backup dihentikan.");
                }
                if ("TABLE".equalsIgnoreCase(type) || "BASE TABLE".equalsIgnoreCase(type)) {
                    tableNames.add(name);
                }
            }
        }
        tableNames.sort(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()));
        return tableNames;
    }

    private static void ensureNoUnsupportedObjects(Connection connection, String databaseName) throws SQLException {
        String sql = "SELECT object_type, object_name FROM (" +
                "SELECT 'VIEW' AS object_type, TABLE_NAME AS object_name FROM information_schema.VIEWS WHERE TABLE_SCHEMA = ? " +
                "UNION ALL SELECT 'TRIGGER', TRIGGER_NAME FROM information_schema.TRIGGERS WHERE TRIGGER_SCHEMA = ? " +
                "UNION ALL SELECT ROUTINE_TYPE, ROUTINE_NAME FROM information_schema.ROUTINES WHERE ROUTINE_SCHEMA = ? " +
                "UNION ALL SELECT 'EVENT', EVENT_NAME FROM information_schema.EVENTS WHERE EVENT_SCHEMA = ?" +
                ") AS unsupported_objects LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 1; index <= 4; index++) {
                statement.setString(index, databaseName);
            }
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    throw new SQLException("Database berisi " + result.getString("object_type") + " '" +
                            result.getString("object_name") + "' yang belum didukung; backup dihentikan.");
                }
            }
        }
    }

    private static void ensureInnoDbTables(Connection connection, String databaseName,
                                           List<String> tableNames) throws SQLException {
        String sql = "SELECT TABLE_NAME, ENGINE FROM information_schema.TABLES " +
                "WHERE TABLE_SCHEMA = ? AND TABLE_TYPE = 'BASE TABLE'";
        Map<String, String> engines = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, databaseName);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    engines.put(result.getString("TABLE_NAME"), result.getString("ENGINE"));
                }
            }
        }
        for (String tableName : tableNames) {
            String engine = engines.get(tableName);
            if (engine == null) {
                throw new SQLException("Metadata engine untuk tabel '" + tableName + "' tidak dapat dibaca.");
            }
            if (!"InnoDB".equalsIgnoreCase(engine)) {
                throw new SQLException("Tabel '" + tableName + "' menggunakan engine " + engine +
                        "; snapshot konsisten hanya dijamin untuk tabel InnoDB.");
            }
        }
    }

    private static String readCreateTable(Connection connection, String tableName) throws SQLException {
        String sql = "SHOW CREATE TABLE " + quoteIdentifier(tableName);
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            if (!result.next()) {
                throw new SQLException("Definisi tabel '" + tableName + "' tidak dapat dibaca.");
            }
            String definition = result.getString(2);
            if (definition == null || definition.isBlank()) {
                throw new SQLException("Definisi tabel '" + tableName + "' kosong.");
            }
            return definition;
        }
    }

    private static void writeTableRows(Connection connection, String tableName, Writer writer) throws SQLException, IOException {
        String sql = "SELECT * FROM " + quoteIdentifier(tableName);
        try (Statement statement = connection.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
            statement.setFetchSize(Integer.MIN_VALUE);
            try (ResultSet rows = statement.executeQuery(sql)) {
                ResultSetMetaData metadata = rows.getMetaData();
                int columnCount = metadata.getColumnCount();
                while (rows.next()) {
                    writer.write("INSERT INTO " + quoteIdentifier(tableName) + " VALUES (");
                    for (int column = 1; column <= columnCount; column++) {
                        if (column > 1) writer.write(", ");
                        writeSqlValue(writer, rows.getObject(column));
                    }
                    writer.write(");\n");
                }
                writer.flush();
            }
        }
        writer.write('\n');
    }

    static String serializeSqlValue(Object value) throws SQLException {
        StringWriter writer = new StringWriter();
        try {
            writeSqlValue(writer, value);
        } catch (IOException e) {
            throw new SQLException("Gagal menulis nilai SQL.", e);
        }
        return writer.toString();
    }

    private static void writeSqlValue(Writer writer, Object value) throws IOException, SQLException {
        if (value == null) {
            writer.write("NULL");
        } else if (value instanceof Boolean bool) {
            writer.write(bool ? "1" : "0");
        } else if (value instanceof Number number) {
            if ((number instanceof Double d && !Double.isFinite(d)) ||
                    (number instanceof Float f && !Float.isFinite(f))) {
                throw new SQLException("Nilai angka non-finite tidak dapat diserialisasi ke SQL.");
            }
            writer.write(number.toString());
        } else if (value instanceof byte[] bytes) {
            writeBinary(writer, new ByteArrayInputStream(bytes));
        } else if (value instanceof Blob blob) {
            try (InputStream input = blob.getBinaryStream()) {
                writeBinary(writer, input);
            }
        } else if (value instanceof InputStream input) {
            writeBinary(writer, input);
        } else if (value instanceof Clob clob) {
            try (Reader reader = clob.getCharacterStream()) {
                writeQuoted(writer, reader);
            }
        } else if (value instanceof SQLXML sqlxml) {
            writeQuoted(writer, new StringReader(sqlxml.getString()));
        } else if (value instanceof Character character) {
            writeQuoted(writer, character.toString());
        } else if (value instanceof CharSequence || value instanceof java.util.Date ||
                value instanceof TemporalAccessor || value instanceof UUID || value instanceof Enum<?>) {
            writeQuoted(writer, value.toString());
        } else {
            throw new SQLException("Tipe data " + value.getClass().getName() + " belum didukung oleh dump JDBC.");
        }
    }

    private static void writeQuoted(Writer writer, String value) throws IOException {
        writeQuoted(writer, new StringReader(value));
    }

    private static void writeQuoted(Writer writer, Reader value) throws IOException {
        writer.write('\'');
        char[] buffer = new char[8192];
        int count;
        while ((count = value.read(buffer)) != -1) {
            for (int index = 0; index < count; index++) {
                char character = buffer[index];
                switch (character) {
                    case '\0' -> writer.write("\\0");
                    case '\b' -> writer.write("\\b");
                    case '\t' -> writer.write("\\t");
                    case '\n' -> writer.write("\\n");
                    case '\r' -> writer.write("\\r");
                    case '\u001a' -> writer.write("\\Z");
                    case '\\' -> writer.write("\\\\");
                    case '\'' -> writer.write("\\'");
                    default -> writer.write(character);
                }
            }
        }
        writer.write('\'');
    }

    private static void writeBinary(Writer writer, InputStream input) throws IOException {
        writer.write("X'");
        byte[] buffer = new byte[BUFFER_SIZE];
        int count;
        while ((count = input.read(buffer)) != -1) {
            for (int index = 0; index < count; index++) {
                int value = buffer[index] & 0xFF;
                writer.write(Character.forDigit(value >>> 4, 16));
                writer.write(Character.forDigit(value & 0x0F, 16));
            }
        }
        writer.write('\'');
    }

    private static String quoteIdentifier(String identifier) {
        return "`" + identifier.replace("`", "``") + "`";
    }

    private static String applicationVersion() {
        Package applicationPackage = BackupService.class.getPackage();
        String version = applicationPackage == null ? null : applicationPackage.getImplementationVersion();
        return version == null || version.isBlank() ? "development" : version;
    }

    private static String friendlyDetail(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        if (cause instanceof SQLException sqlException) {
            String state = sqlException.getSQLState();
            int code = sqlException.getErrorCode();
            if ((state != null && state.startsWith("28")) || code == 1044 || code == 1045) {
                return "Akses database ditolak. Minta administrator memeriksa izin baca database dan metadata.";
            }
            if (state != null && state.startsWith("08")) {
                return "Koneksi MySQL tidak tersedia. Periksa layanan, host, dan port pada konfigurasi.";
            }
        }
        String message = error.getMessage();
        if (message == null || message.isBlank()) {
            return "Penyebab teknis tidak tersedia; minta administrator memeriksa log aplikasi.";
        }
        return message.replaceAll("(?i)(password|passwd|pwd)\\s*[=:]\\s*[^\\s;,]+", "$1=[disamarkan]");
    }

    public enum Category {
        HARIAN("harian", "Harian"),
        BULANAN("bulanan", "Bulanan");

        private final String directoryName;
        private final String displayName;

        Category(String directoryName, String displayName) {
            this.directoryName = directoryName;
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDirectoryName() {
            return directoryName;
        }
    }

    private record BackupArchive(Path path, LocalDateTime createdAt) {
    }

    @FunctionalInterface
    interface DumpWriter {
        void write(OutputStream output) throws Exception;
    }

    private static final class NonClosingOutputStream extends OutputStream {
        private final OutputStream delegate;

        private NonClosingOutputStream(OutputStream delegate) {
            this.delegate = delegate;
        }

        @Override
        public void write(int value) throws IOException {
            delegate.write(value);
        }

        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            delegate.write(bytes, offset, length);
        }

        @Override
        public void flush() throws IOException {
            delegate.flush();
        }

        @Override
        public void close() throws IOException {
            delegate.flush();
        }
    }
}