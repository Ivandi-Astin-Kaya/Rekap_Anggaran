package rekapanggaran.dao;

import rekapanggaran.config.DatabaseConfig;
import rekapanggaran.model.Kegiatan;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class KegiatanDAO {

    public record JumlahItemTerkait(int rencana, int realisasi) { }

    public List<Kegiatan> findAll(String keyword, Integer periodeId) throws SQLException {
        List<Kegiatan> list = new ArrayList<>();
        String sql = "SELECT kg.id, kg.periode_id, kg.nama_kegiatan, kg.tanggal_kegiatan, kg.keterangan, " +
                     "COALESCE(r.total_rencana, 0) AS total_rencana, " +
                     "COALESCE(a.total_realisasi, 0) AS total_realisasi " +
                     "FROM kegiatan kg JOIN periode p ON p.id = kg.periode_id " +
                     "LEFT JOIN (SELECT kegiatan_id, SUM(jumlah) AS total_rencana FROM rencana_anggaran GROUP BY kegiatan_id) r ON kg.id = r.kegiatan_id " +
                     "LEFT JOIN (SELECT kegiatan_id, SUM(jumlah) AS total_realisasi FROM realisasi_anggaran GROUP BY kegiatan_id) a ON kg.id = a.kegiatan_id " +
                     "WHERE kg.periode_id = ? AND (? = '' OR kg.nama_kegiatan LIKE ? OR COALESCE(kg.keterangan, '') LIKE ?) " +
                     "ORDER BY kg.tanggal_kegiatan DESC, kg.id DESC";

        String kw = keyword == null ? "" : keyword.trim();
        String pattern = "%" + kw + "%";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, periodeId == null ? -1 : periodeId);
            ps.setString(2, kw);
            ps.setString(3, pattern);
            ps.setString(4, pattern);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Kegiatan k = new Kegiatan();
                    k.setId(rs.getInt("id"));
                    k.setPeriodeId(rs.getInt("periode_id"));
                    k.setNamaKegiatan(rs.getString("nama_kegiatan"));
                    Date tgl = rs.getDate("tanggal_kegiatan");
                    if (tgl != null) {
                        k.setTanggalKegiatan(tgl.toLocalDate());
                    }
                    k.setKeterangan(rs.getString("keterangan"));
                    k.setTotalRencana(rs.getBigDecimal("total_rencana"));
                    k.setTotalRealisasi(rs.getBigDecimal("total_realisasi"));
                    list.add(k);
                }
            }
        }
        return list;
    }

    public void insert(Kegiatan k) throws SQLException {
        String sql = "INSERT INTO kegiatan (nama_kegiatan, tanggal_kegiatan, keterangan, periode_id) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, k.getNamaKegiatan());
            ps.setDate(2, Date.valueOf(k.getTanggalKegiatan()));
            ps.setString(3, k.getKeterangan());
            ps.setInt(4, k.getPeriodeId());
            ps.executeUpdate();
        }
    }

    public void update(Kegiatan k) throws SQLException {
        String sql = "UPDATE kegiatan SET nama_kegiatan = ?, tanggal_kegiatan = ?, keterangan = ?, periode_id = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, k.getNamaKegiatan());
            ps.setDate(2, Date.valueOf(k.getTanggalKegiatan()));
            ps.setString(3, k.getKeterangan());
            ps.setInt(4, k.getPeriodeId());
            ps.setInt(5, k.getId());
            ps.executeUpdate();
        }
    }

    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM kegiatan WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public JumlahItemTerkait hitungItemTerkait(int kegiatanId) throws SQLException {
        String sql = "SELECT " +
                "(SELECT COUNT(*) FROM rencana_anggaran WHERE kegiatan_id = ?) AS jumlah_rencana, " +
                "(SELECT COUNT(*) FROM realisasi_anggaran WHERE kegiatan_id = ?) AS jumlah_realisasi";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, kegiatanId);
            ps.setInt(2, kegiatanId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new JumlahItemTerkait(rs.getInt("jumlah_rencana"),
                            rs.getInt("jumlah_realisasi"));
                }
            }
        }
        return new JumlahItemTerkait(0, 0);
    }
}
