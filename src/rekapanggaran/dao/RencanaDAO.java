package rekapanggaran.dao;

import rekapanggaran.config.DatabaseConfig;
import rekapanggaran.model.ItemAnggaran;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class RencanaDAO {

    public List<ItemAnggaran> findByKegiatan(int kegiatanId, String keyword, String kategoriFilter) throws SQLException {
        List<ItemAnggaran> list = new ArrayList<>();
        String sql = "SELECT r.id, r.kegiatan_id, k.nama_kegiatan, r.kategori_biaya, r.volume, r.unit, r.harga_satuan, r.jumlah, r.keterangan " +
                     "FROM rencana_anggaran r " +
                     "JOIN kegiatan k ON r.kegiatan_id = k.id " +
                     "WHERE r.kegiatan_id = ? " +
                     "AND (? = '' OR r.kategori_biaya LIKE ? OR COALESCE(r.keterangan, '') LIKE ? OR r.unit LIKE ?) " +
                     "AND (? = 'Semua' OR r.kategori_biaya = ?) " +
                     "ORDER BY r.id ASC";

        String kw = keyword == null ? "" : keyword.trim();
        String pattern = "%" + kw + "%";
        String kat = (kategoriFilter == null || kategoriFilter.isBlank()) ? "Semua" : kategoriFilter.trim();

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, kegiatanId);
            ps.setString(2, kw);
            ps.setString(3, pattern);
            ps.setString(4, pattern);
            ps.setString(5, pattern);
            ps.setString(6, kat);
            ps.setString(7, kat);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ItemAnggaran item = new ItemAnggaran();
                    item.setId(rs.getInt("id"));
                    item.setKegiatanId(rs.getInt("kegiatan_id"));
                    item.setNamaKegiatan(rs.getString("nama_kegiatan"));
                    item.setKategoriBiaya(rs.getString("kategori_biaya"));
                    item.setVolume(rs.getBigDecimal("volume"));
                    item.setUnit(rs.getString("unit"));
                    item.setHargaSatuan(rs.getBigDecimal("harga_satuan"));
                    item.setSatuan("Rp");
                    item.setJumlah(rs.getBigDecimal("jumlah"));
                    item.setKeterangan(rs.getString("keterangan"));
                    list.add(item);
                }
            }
        }
        return list;
    }

    public void insert(ItemAnggaran item) throws SQLException {
        String sql = "INSERT INTO rencana_anggaran (kegiatan_id, kategori_biaya, volume, unit, harga_satuan, jumlah, keterangan) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, item.getKegiatanId());
            ps.setString(2, item.getKategoriBiaya());
            ps.setBigDecimal(3, item.getVolume());
            ps.setString(4, item.getUnit());
            ps.setBigDecimal(5, item.getHargaSatuan());
            ps.setBigDecimal(6, item.getJumlah());
            ps.setString(7, item.getKeterangan());
            ps.executeUpdate();
        }
    }

    public void update(ItemAnggaran item) throws SQLException {
        String sql = "UPDATE rencana_anggaran SET kategori_biaya = ?, volume = ?, unit = ?, harga_satuan = ?, jumlah = ?, keterangan = ? " +
                     "WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, item.getKategoriBiaya());
            ps.setBigDecimal(2, item.getVolume());
            ps.setString(3, item.getUnit());
            ps.setBigDecimal(4, item.getHargaSatuan());
            ps.setBigDecimal(5, item.getJumlah());
            ps.setString(6, item.getKeterangan());
            ps.setInt(7, item.getId());
            ps.executeUpdate();
        }
    }

    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM rencana_anggaran WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}
