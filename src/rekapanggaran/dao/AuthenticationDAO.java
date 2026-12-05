package rekapanggaran.dao;

import rekapanggaran.config.DatabaseConfig;
import rekapanggaran.service.PasswordHasher;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class AuthenticationDAO {
    private static final String FIND_ACCOUNT =
            "SELECT password_hash FROM akun_pengguna WHERE username = ? AND aktif = TRUE LIMIT 1";

    public boolean authenticate(String username, char[] password) throws SQLException {
        if (username == null || username.isBlank() || password == null || password.length == 0) {
            return false;
        }

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement statement = conn.prepareStatement(FIND_ACCOUNT)) {
            statement.setString(1, username.trim());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return false;
                }
                return PasswordHasher.verify(password, result.getString("password_hash"));
            }
        }
    }
}