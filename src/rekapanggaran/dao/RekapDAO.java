package rekapanggaran.dao;

import rekapanggaran.config.DatabaseConfig;
import rekapanggaran.model.RekapRow;
import rekapanggaran.model.SelisihItem;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class RekapDAO {

    public List<SelisihItem> getSelisihPerKegiatan(int kegiatanId) throws SQLException {
        List<SelisihItem> list = new ArrayList<>();
        String sql = "SELECT " +
                "k.kategori_biaya, " +
                "COALESCE(r.total_rencana, 0) AS total_rencana, " +
                "COALESCE(a.total_realisasi, 0) AS total_realisasi, " +
                "(COALESCE(r.total_rencana, 0) - COALESCE(a.total_realisasi, 0)) AS selisih " +
                "FROM (" +
                "  SELECT kategori_biaya FROM rencana_anggaran WHERE kegiatan_id = ? " +
                "  UNION " +
                "  SELECT kategori_biaya FROM realisasi_anggaran WHERE kegiatan_id = ?" +
                ") k " +
                "LEFT JOIN (" +
                "  SELECT kategori_biaya, SUM(jumlah) AS total_rencana " +
                "  FROM rencana_anggaran WHERE kegiatan_id = ? GROUP BY kategori_biaya" +
                ") r ON k.kategori_biaya = r.kategori_biaya " +
                "LEFT JOIN (" +
                "  SELECT kategori_biaya, SUM(jumlah) AS total_realisasi " +
                "  FROM realisasi_anggaran WHERE kegiatan_id = ? GROUP BY kategori_biaya" +
                ") a ON k.kategori_biaya = a.kategori_biaya " +
                "ORDER BY k.kategori_biaya ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, kegiatanId);
            ps.setInt(2, kegiatanId);
            ps.setInt(3, kegiatanId);
            ps.setInt(4, kegiatanId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new SelisihItem(
                            rs.getString("kategori_biaya"),
                            rs.getBigDecimal("total_rencana"),
                            rs.getBigDecimal("total_realisasi"),
                            rs.getBigDecimal("selisih")
                    ));
                }
            }
        }
        return list;
    }

    public List<RekapRow> getRekapBerdasarkanKegiatan() throws SQLException {
        List<RekapRow> list = new ArrayList<>();
        String sql = "SELECT " +
                "kg.nama_kegiatan, " +
                "kg.tanggal_kegiatan, " +
                "COALESCE(r.total_rencana, 0) AS total_rencana, " +
                "COALESCE(a.total_realisasi, 0) AS total_realisasi, " +
                "(COALESCE(r.total_rencana, 0) - COALESCE(a.total_realisasi, 0)) AS selisih " +
                "FROM kegiatan kg " +
                "LEFT JOIN (SELECT kegiatan_id, SUM(jumlah) AS total_rencana FROM rencana_anggaran GROUP BY kegiatan_id) r ON kg.id = r.kegiatan_id " +
                "LEFT JOIN (SELECT kegiatan_id, SUM(jumlah) AS total_realisasi FROM realisasi_anggaran GROUP BY kegiatan_id) a ON kg.id = a.kegiatan_id " +
                "ORDER BY kg.tanggal_kegiatan DESC, kg.id DESC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new RekapRow(
                        rs.getString("nama_kegiatan"),
                        rs.getString("tanggal_kegiatan"),
                        rs.getBigDecimal("total_rencana"),
                        rs.getBigDecimal("total_realisasi"),
                        rs.getBigDecimal("selisih")
                ));
            }
        }
        return list;
    }

    public List<RekapRow> getRekapBerdasarkanJenisBiaya() throws SQLException {
        List<RekapRow> list = new ArrayList<>();
        String sql = "SELECT " +
                "kat.kategori_biaya, " +
                "COALESCE(r.total_rencana, 0) AS total_rencana, " +
                "COALESCE(a.total_realisasi, 0) AS total_realisasi, " +
                "(COALESCE(r.total_rencana, 0) - COALESCE(a.total_realisasi, 0)) AS selisih " +
                "FROM (" +
                "  SELECT kategori_biaya FROM rencana_anggaran " +
                "  UNION " +
                "  SELECT kategori_biaya FROM realisasi_anggaran" +
                ") kat " +
                "LEFT JOIN (SELECT kategori_biaya, SUM(jumlah) AS total_rencana FROM rencana_anggaran GROUP BY kategori_biaya) r ON kat.kategori_biaya = r.kategori_biaya " +
                "LEFT JOIN (SELECT kategori_biaya, SUM(jumlah) AS total_realisasi FROM realisasi_anggaran GROUP BY kategori_biaya) a ON kat.kategori_biaya = a.kategori_biaya " +
                "ORDER BY kat.kategori_biaya ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new RekapRow(
                        rs.getString("kategori_biaya"),
                        "-",
                        rs.getBigDecimal("total_rencana"),
                        rs.getBigDecimal("total_realisasi"),
                        rs.getBigDecimal("selisih")
                ));
            }
        }
        return list;
    }

    public BigDecimal[] getRekapSemuaBiayaGabungan() throws SQLException {
        BigDecimal totalRencana = BigDecimal.ZERO;
        BigDecimal totalRealisasi = BigDecimal.ZERO;

        String sqlRencana = "SELECT COALESCE(SUM(jumlah), 0) FROM rencana_anggaran";
        String sqlRealisasi = "SELECT COALESCE(SUM(jumlah), 0) FROM realisasi_anggaran";

        try (Connection conn = DatabaseConfig.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(sqlRencana);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    totalRencana = rs.getBigDecimal(1);
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(sqlRealisasi);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    totalRealisasi = rs.getBigDecimal(1);
                }
            }
        }
        BigDecimal selisih = totalRencana.subtract(totalRealisasi);
        return new BigDecimal[]{totalRencana, totalRealisasi, selisih};
    }
}
