package rekapanggaran.config;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DatabaseInitializer {
    private static final String SCHEMA_RESOURCE = "/data/schema.sql";
    private static final Pattern CREATE_DATABASE = Pattern.compile(
            "(?is)^(\\s*CREATE\\s+DATABASE\\s+IF\\s+NOT\\s+EXISTS\\s+)(?:`[^`]+`|[A-Za-z0-9_]+)(.*)$");

    private DatabaseInitializer() {
    }

    public static void initialize() throws SQLException {
        String databaseName = DatabaseConfig.getDatabaseName();
        List<String> tableStatements = new ArrayList<>();
        String createDatabaseStatement = null;

        for (String statement : readSchemaStatements()) {
            String normalized = statement.stripLeading().toUpperCase(Locale.ROOT);
            if (normalized.startsWith("CREATE DATABASE IF NOT EXISTS")) {
                if (createDatabaseStatement != null) {
                    throw new SQLException("Skema berisi lebih dari satu perintah pembuatan database.");
                }
                createDatabaseStatement = databaseStatementFor(statement, databaseName);
            } else if (normalized.startsWith("USE ")) {
                // Database dipilih dari config/db.properties, bukan dari nama tetap dalam skrip.
            } else if (normalized.startsWith("CREATE TABLE IF NOT EXISTS")) {
                tableStatements.add(statement);
            } else {
                throw new SQLException("Skema berisi perintah SQL yang tidak didukung oleh inisialisasi otomatis.");
            }
        }

        if (createDatabaseStatement == null || tableStatements.isEmpty()) {
            throw new SQLException("Skema database tidak memiliki perintah CREATE DATABASE atau CREATE TABLE yang diperlukan.");
        }

        try (Connection connection = DatabaseConfig.getServerConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(createDatabaseStatement);
        }

        try (Connection connection = DatabaseConfig.getConnection();
             Statement statement = connection.createStatement()) {
            for (String tableStatement : tableStatements) {
                statement.execute(tableStatement);
            }
        } catch (SQLException e) {
            throw new SQLException("Gagal menyiapkan database '" + databaseName + "': " + e.getMessage(), e);
        }
    }

    private static String databaseStatementFor(String statement, String databaseName) throws SQLException {
        Matcher matcher = CREATE_DATABASE.matcher(statement);
        if (!matcher.matches()) {
            throw new SQLException("Perintah CREATE DATABASE pada skema tidak dapat diproses.");
        }
        return matcher.group(1) + "`" + databaseName + "`" + matcher.group(2);
    }

    private static List<String> readSchemaStatements() throws SQLException {
        InputStream resource = DatabaseInitializer.class.getResourceAsStream(SCHEMA_RESOURCE);
        if (resource == null) {
            throw new SQLException("Resource skema " + SCHEMA_RESOURCE + " tidak ditemukan. Pastikan data/schema.sql disertakan saat build.");
        }

        StringBuilder sql = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.stripLeading().startsWith("--")) {
                    sql.append(line).append('\n');
                }
            }
        } catch (IOException e) {
            throw new SQLException("Gagal membaca resource skema " + SCHEMA_RESOURCE + ".", e);
        }

        List<String> statements = new ArrayList<>();
        for (String statement : sql.toString().split(";")) {
            if (!statement.isBlank()) {
                statements.add(statement.trim());
            }
        }
        return statements;
    }
}