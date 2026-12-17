CREATE DATABASE IF NOT EXISTS db_rekap_anggaran
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE db_rekap_anggaran;

-- Akun login aplikasi. password_hash berisi hash PBKDF2, bukan password asli.
CREATE TABLE IF NOT EXISTS akun_pengguna (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    aktif BOOLEAN NOT NULL DEFAULT TRUE,
    dibuat_pada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Master periode organisasi. Definisi ini digunakan untuk instalasi baru.
CREATE TABLE IF NOT EXISTS periode (
    id INT AUTO_INCREMENT PRIMARY KEY,
    kode_periode VARCHAR(30) NOT NULL UNIQUE,
    nama_periode VARCHAR(100) NOT NULL,
    tanggal_mulai DATE NOT NULL,
    tanggal_selesai DATE NOT NULL,
    status_aktif BOOLEAN NOT NULL DEFAULT TRUE,
    keterangan TEXT NULL,
    dibuat_pada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    diperbarui_pada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_tanggal_periode CHECK (tanggal_selesai >= tanggal_mulai)
);

-- Tabel 1: Master Kegiatan / Event
CREATE TABLE IF NOT EXISTS kegiatan (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nama_kegiatan VARCHAR(150) NOT NULL,
    tanggal_kegiatan DATE NOT NULL,
    keterangan TEXT NULL,
    periode_id INT NOT NULL,
    CONSTRAINT fk_kegiatan_periode
        FOREIGN KEY (periode_id) REFERENCES periode(id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT
);

-- Tabel 2: Rancangan Anggaran Biaya (RAB)
CREATE TABLE IF NOT EXISTS rencana_anggaran (
    id INT AUTO_INCREMENT PRIMARY KEY,
    kegiatan_id INT NOT NULL,
    kategori_biaya VARCHAR(100) NOT NULL,
    volume DECIMAL(12,2) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    harga_satuan DECIMAL(15,2) NOT NULL,
    jumlah DECIMAL(15,2) GENERATED ALWAYS AS (ROUND(volume * harga_satuan, 2)) STORED,
    keterangan TEXT NULL,
    CONSTRAINT fk_rencana_kegiatan
        FOREIGN KEY (kegiatan_id) REFERENCES kegiatan(id)
        ON DELETE RESTRICT,
    CONSTRAINT chk_rencana_volume_positif CHECK (volume > 0),
    CONSTRAINT chk_rencana_harga_nonnegatif CHECK (harga_satuan >= 0),
    CONSTRAINT chk_rencana_kategori_biaya CHECK (
        BINARY kategori_biaya IN (BINARY 'Gaji Upah', BINARY 'Perjalanan', BINARY 'Barang/Jasa', BINARY 'Bahan')
    )
);

-- Tabel 3: Realisasi Anggaran Biaya
CREATE TABLE IF NOT EXISTS realisasi_anggaran (
    id INT AUTO_INCREMENT PRIMARY KEY,
    kegiatan_id INT NOT NULL,
    kategori_biaya VARCHAR(100) NOT NULL,
    volume DECIMAL(12,2) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    harga_satuan DECIMAL(15,2) NOT NULL,
    jumlah DECIMAL(15,2) GENERATED ALWAYS AS (ROUND(volume * harga_satuan, 2)) STORED,
    keterangan TEXT NULL,
    tanggal_transaksi DATE NOT NULL,
    bukti_foto_path VARCHAR(500) NULL,
    CONSTRAINT fk_realisasi_kegiatan
        FOREIGN KEY (kegiatan_id) REFERENCES kegiatan(id)
        ON DELETE RESTRICT,
    CONSTRAINT chk_realisasi_volume_positif CHECK (volume > 0),
    CONSTRAINT chk_realisasi_harga_nonnegatif CHECK (harga_satuan >= 0),
    CONSTRAINT chk_realisasi_kategori_biaya CHECK (
        BINARY kategori_biaya IN (BINARY 'Gaji Upah', BINARY 'Perjalanan', BINARY 'Barang/Jasa', BINARY 'Bahan')
    )
);
