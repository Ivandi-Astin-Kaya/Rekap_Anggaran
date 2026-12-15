package rekapanggaran.dao;

import rekapanggaran.config.DatabaseConfig;
import rekapanggaran.model.Periode;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class PeriodeDAO {

    public List<Periode> findAll(String keyword) throws SQLException {
        List<Periode> list = new ArrayList<>();
        String sql = "SELECT id, kode_periode, nama_periode, tanggal_mulai, tanggal_selesai, " +
                "status_aktif, keterangan FROM periode " +
                "WHERE (? = '' OR kode_periode LIKE ? OR nama_periode LIKE ? " +
                "OR COALESCE(keterangan, '') LIKE ?) " +
                "ORDER BY tanggal_mulai DESC, id DESC";
        String kataKunci = keyword == null ? "" : keyword.trim();
        String pola = "%" + kataKunci + "%";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, kataKunci);
            ps.setString(2, pola);
            ps.setString(3, pola);
            ps.setString(4, pola);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Periode periode = new Periode();
                    periode.setId(rs.getInt("id"));
                    periode.setKodePeriode(rs.getString("kode_periode"));
                    periode.setNamaPeriode(rs.getString("nama_periode"));
                    Date tanggalMulai = rs.getDate("tanggal_mulai");
                    if (tanggalMulai != null) {
                        periode.setTanggalMulai(tanggalMulai.toLocalDate());
                    }
                    Date tanggalSelesai = rs.getDate("tanggal_selesai");
                    if (tanggalSelesai != null) {
                        periode.setTanggalSelesai(tanggalSelesai.toLocalDate());
                    }
                    periode.setStatusAktif(rs.getBoolean("status_aktif"));
                    periode.setKeterangan(rs.getString("keterangan"));
                    list.add(periode);
                }
            }
        }
        return list;
    }

    public int insert(Periode periode) throws SQLException {
        String sql = "INSERT INTO periode " +
                "(kode_periode, nama_periode, tanggal_mulai, tanggal_selesai, status_aktif, keterangan) " +
                "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            isiParameter(ps, periode, 1);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Database tidak mengembalikan ID untuk periode yang baru dibuat.");
    }

    public boolean update(Periode periode) throws SQLException {
        String sql = "UPDATE periode SET kode_periode = ?, nama_periode = ?, tanggal_mulai = ?, " +
                "tanggal_selesai = ?, status_aktif = ?, keterangan = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            isiParameter(ps, periode, 1);
            ps.setInt(7, periode.getId());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM periode WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private void isiParameter(PreparedStatement ps, Periode periode, int parameterAwal) throws SQLException {
        ps.setString(parameterAwal, periode.getKodePeriode());
        ps.setString(parameterAwal + 1, periode.getNamaPeriode());
        ps.setDate(parameterAwal + 2, Date.valueOf(periode.getTanggalMulai()));
        ps.setDate(parameterAwal + 3, Date.valueOf(periode.getTanggalSelesai()));
        ps.setBoolean(parameterAwal + 4, periode.isStatusAktif());
        ps.setString(parameterAwal + 5, periode.getKeterangan());
    }
}