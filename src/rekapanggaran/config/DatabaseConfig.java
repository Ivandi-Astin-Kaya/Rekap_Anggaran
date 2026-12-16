package rekapanggaran.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class DatabaseConfig {
    private static final String CONFIG_PATH = "config" + File.separator + "db.properties";
    private static final String JDBC_OPTIONS = "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Jakarta";

    public static Connection getConnection() throws SQLException {
        Properties props = loadProperties();
        String host = props.getProperty("db.host", "localhost").trim();
        String port = props.getProperty("db.port", "3306").trim();
        String dbName = validatedDatabaseName(props.getProperty("db.name", "db_rekap_anggaran").trim());
        String user = props.getProperty("db.user", "root").trim();
        String password = props.getProperty("db.password", "");

        return connect(String.format("jdbc:mysql://%s:%s/%s%s", host, port, dbName, JDBC_OPTIONS), user, password);
    }

    public static Connection getServerConnection() throws SQLException {
        Properties props = loadProperties();
        String host = props.getProperty("db.host", "localhost").trim();
        String port = props.getProperty("db.port", "3306").trim();
        String user = props.getProperty("db.user", "root").trim();
        String password = props.getProperty("db.password", "");

        return connect(String.format("jdbc:mysql://%s:%s/%s", host, port, JDBC_OPTIONS), user, password);
    }

    public static String getDatabaseName() throws SQLException {
        Properties props = loadProperties();
        return validatedDatabaseName(props.getProperty("db.name", "db_rekap_anggaran").trim());
    }

    private static Properties loadProperties() throws SQLException {
        Properties props = new Properties();
        File configFile = new File(CONFIG_PATH);

        if (configFile.exists()) {
            try (FileInputStream fis = new FileInputStream(configFile)) {
                props.load(fis);
            } catch (IOException e) {
                throw new SQLException("Gagal membaca berkas konfigurasi: " + CONFIG_PATH, e);
            }
        }

        return props;
    }

    private static String validatedDatabaseName(String dbName) throws SQLException {
        if (dbName.isBlank() || dbName.length() > 64 || !dbName.matches("[A-Za-z0-9_]+")) {
            throw new SQLException("Nama database pada " + CONFIG_PATH +
                    " tidak valid. Gunakan maksimal 64 huruf, angka, atau garis bawah.");
        }
        return dbName;
    }

    private static Connection connect(String url, String user, String password) throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("Driver MySQL JDBC (mysql-connector-j) tidak ditemukan di classpath.", e);
        }

        return DriverManager.getConnection(url, user, password);
    }
}
