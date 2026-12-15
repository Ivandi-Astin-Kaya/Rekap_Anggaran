package rekapanggaran.dao;

import rekapanggaran.config.DatabaseConfig;
import rekapanggaran.model.ItemAnggaran;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class RealisasiDAO {

    public List<ItemAnggaran> findByKegiatan(int kegiatanId, String keyword, String kategoriFilter) throws SQLException {
        List<ItemAnggaran> list = new ArrayList<>();
        String sql = "SELECT a.id, a.kegiatan_id, k.nama_kegiatan, a.kategori_biaya, a.volume, a.unit, a.harga_satuan, a.jumlah, a.keterangan, a.tanggal_transaksi, a.bukti_foto_path " +
                     "FROM realisasi_anggaran a " +
                     "JOIN kegiatan k ON a.kegiatan_id = k.id " +
                     "WHERE a.kegiatan_id = ? " +
                     "AND (? = '' OR a.kategori_biaya LIKE ? OR COALESCE(a.keterangan, '') LIKE ? OR a.unit LIKE ?) " +
                     "AND (? = 'Semua' OR a.kategori_biaya = ?) " +
                     "ORDER BY a.id ASC";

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
                    Date tanggalTransaksi = rs.getDate("tanggal_transaksi");
                    item.setTanggalTransaksi(tanggalTransaksi == null ? null : tanggalTransaksi.toLocalDate());
                    item.setBuktiFotoPath(rs.getString("bukti_foto_path"));
                    list.add(item);
                }
            }
        }
        return list;
    }

    public void insert(ItemAnggaran item) throws SQLException {
        String sql = "INSERT INTO realisasi_anggaran (kegiatan_id, kategori_biaya, volume, unit, harga_satuan, jumlah, keterangan, tanggal_transaksi, bukti_foto_path) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, item.getKegiatanId());
            ps.setString(2, item.getKategoriBiaya());
            ps.setBigDecimal(3, item.getVolume());
            ps.setString(4, item.getUnit());
            ps.setBigDecimal(5, item.getHargaSatuan());
            ps.setBigDecimal(6, item.getJumlah());
            ps.setString(7, item.getKeterangan());
            ps.setDate(8, item.getTanggalTransaksi() == null ? null : Date.valueOf(item.getTanggalTransaksi()));
            ps.setString(9, item.getBuktiFotoPath());
            ps.executeUpdate();
        }
    }

    public void update(ItemAnggaran item) throws SQLException {
        String sql = "UPDATE realisasi_anggaran SET kategori_biaya = ?, volume = ?, unit = ?, harga_satuan = ?, jumlah = ?, keterangan = ?, tanggal_transaksi = ?, bukti_foto_path = ? " +
                     "WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, item.getKategoriBiaya());
            ps.setBigDecimal(2, item.getVolume());
            ps.setString(3, item.getUnit());
            ps.setBigDecimal(4, item.getHargaSatuan());
            ps.setBigDecimal(5, item.getJumlah());
            ps.setString(6, item.getKeterangan());
            ps.setDate(7, item.getTanggalTransaksi() == null ? null : Date.valueOf(item.getTanggalTransaksi()));
            ps.setString(8, item.getBuktiFotoPath());
            ps.setInt(9, item.getId());
            ps.executeUpdate();
        }
    }

    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM realisasi_anggaran WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}
