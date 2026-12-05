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

-- Tabel 1: Master Kegiatan / Event
CREATE TABLE IF NOT EXISTS kegiatan (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nama_kegiatan VARCHAR(150) NOT NULL,
    tanggal_kegiatan DATE NOT NULL,
    keterangan TEXT NULL
);

-- Tabel 2: Rancangan Anggaran Biaya (RAB)
CREATE TABLE IF NOT EXISTS rencana_anggaran (
    id INT AUTO_INCREMENT PRIMARY KEY,
    kegiatan_id INT NOT NULL,
    kategori_biaya VARCHAR(100) NOT NULL,
    volume DECIMAL(12,2) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    harga_satuan DECIMAL(15,2) NOT NULL,
    jumlah DECIMAL(15,2) NOT NULL,
    keterangan TEXT NULL,
    CONSTRAINT fk_rencana_kegiatan
        FOREIGN KEY (kegiatan_id) REFERENCES kegiatan(id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);

-- Tabel 3: Realisasi Anggaran Biaya
CREATE TABLE IF NOT EXISTS realisasi_anggaran (
    id INT AUTO_INCREMENT PRIMARY KEY,
    kegiatan_id INT NOT NULL,
    kategori_biaya VARCHAR(100) NOT NULL,
    volume DECIMAL(12,2) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    harga_satuan DECIMAL(15,2) NOT NULL,
    jumlah DECIMAL(15,2) NOT NULL,
    keterangan TEXT NULL,
    CONSTRAINT fk_realisasi_kegiatan
        FOREIGN KEY (kegiatan_id) REFERENCES kegiatan(id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
);
