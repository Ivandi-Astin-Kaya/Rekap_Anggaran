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

    public static Connection getConnection() throws SQLException {
        Properties props = new Properties();
        File configFile = new File(CONFIG_PATH);

        if (configFile.exists()) {
            try (FileInputStream fis = new FileInputStream(configFile)) {
                props.load(fis);
            } catch (IOException e) {
                throw new SQLException("Gagal membaca berkas konfigurasi: " + CONFIG_PATH, e);
            }
        }

        String host = props.getProperty("db.host", "localhost").trim();
        String port = props.getProperty("db.port", "3306").trim();
        String dbName = props.getProperty("db.name", "db_rekap_anggaran").trim();
        String user = props.getProperty("db.user", "root").trim();
        String password = props.getProperty("db.password", "");

        String url = String.format(
                "jdbc:mysql://%s:%s/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Jakarta",
                host, port, dbName
        );

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("Driver MySQL JDBC (mysql-connector-j) tidak ditemukan di classpath.", e);
        }

        return DriverManager.getConnection(url, user, password);
    }
}
