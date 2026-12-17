-- Jalankan secara manual pada MySQL 8.0.16+ setelah membuat backup.
-- Migrasi memeriksa kedua tabel sebelum melakukan ALTER. Jika preflight gagal,
-- tidak ada tabel item yang diubah. DDL MySQL tidak bersifat transaksional.
USE db_rekap_anggaran;

DROP PROCEDURE IF EXISTS migrate_budget_item_integrity;
DELIMITER $$
CREATE PROCEDURE migrate_budget_item_integrity()
BEGIN
    DECLARE v_version VARCHAR(128);
    DECLARE v_major INT UNSIGNED;
    DECLARE v_minor INT UNSIGNED;
    DECLARE v_patch INT UNSIGNED;
    DECLARE v_table_count INT DEFAULT 0;
    DECLARE v_legacy_amount_count INT DEFAULT 0;
    DECLARE v_existing_constraint_count INT DEFAULT 0;
    DECLARE v_bad_rencana BIGINT DEFAULT 0;
    DECLARE v_bad_realisasi BIGINT DEFAULT 0;

    SET v_version = SUBSTRING_INDEX(VERSION(), '-', 1);
    SET v_major = CAST(SUBSTRING_INDEX(v_version, '.', 1) AS UNSIGNED);
    SET v_minor = CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(v_version, '.', 2), '.', -1) AS UNSIGNED);
    SET v_patch = CAST(SUBSTRING_INDEX(v_version, '.', -1) AS UNSIGNED);

    IF LOCATE('MariaDB', VERSION()) > 0
       OR v_major < 8
       OR (v_major = 8 AND v_minor = 0 AND v_patch < 16) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Migrasi memerlukan MySQL 8.0.16 atau lebih baru; tidak ada tabel yang diubah.';
    END IF;

    SELECT COUNT(*) INTO v_table_count
    FROM information_schema.tables
    WHERE table_schema = DATABASE()
      AND table_type = 'BASE TABLE'
      AND table_name IN ('rencana_anggaran', 'realisasi_anggaran');

    IF v_table_count <> 2 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Tabel rencana_anggaran dan realisasi_anggaran harus tersedia; tidak ada tabel yang diubah.';
    END IF;

    SELECT COUNT(*) INTO v_legacy_amount_count
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name IN ('rencana_anggaran', 'realisasi_anggaran')
      AND column_name = 'jumlah'
      AND extra NOT LIKE '%GENERATED%';

    IF v_legacy_amount_count <> 2 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Migrasi hanya untuk skema lama dengan jumlah biasa pada kedua tabel; periksa skema sebelum melanjutkan.';
    END IF;

    SELECT COUNT(*) INTO v_existing_constraint_count
    FROM information_schema.table_constraints
    WHERE constraint_schema = DATABASE()
      AND constraint_type = 'CHECK'
      AND constraint_name IN (
          'chk_rencana_volume_positif', 'chk_rencana_harga_nonnegatif', 'chk_rencana_kategori_biaya',
          'chk_realisasi_volume_positif', 'chk_realisasi_harga_nonnegatif', 'chk_realisasi_kategori_biaya'
      );

    IF v_existing_constraint_count <> 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Constraint migrasi sudah ada; periksa kemungkinan migrasi parsial sebelum melanjutkan.';
    END IF;

    SELECT COUNT(*) INTO v_bad_rencana
    FROM rencana_anggaran
    WHERE volume IS NULL OR volume <= 0
       OR harga_satuan IS NULL OR harga_satuan < 0
       OR kategori_biaya IS NULL
       OR BINARY kategori_biaya NOT IN (BINARY 'Gaji Upah', BINARY 'Perjalanan', BINARY 'Barang/Jasa', BINARY 'Bahan')
       OR jumlah IS NULL OR jumlah <> ROUND(volume * harga_satuan, 2);

    SELECT COUNT(*) INTO v_bad_realisasi
    FROM realisasi_anggaran
    WHERE volume IS NULL OR volume <= 0
       OR harga_satuan IS NULL OR harga_satuan < 0
       OR kategori_biaya IS NULL
       OR BINARY kategori_biaya NOT IN (BINARY 'Gaji Upah', BINARY 'Perjalanan', BINARY 'Barang/Jasa', BINARY 'Bahan')
       OR jumlah IS NULL OR jumlah <> ROUND(volume * harga_satuan, 2);

    IF v_bad_rencana > 0 OR v_bad_realisasi > 0 THEN
        SELECT 'rencana_anggaran' AS tabel, id, kategori_biaya, volume, harga_satuan, jumlah,
               ROUND(volume * harga_satuan, 2) AS jumlah_seharusnya
        FROM rencana_anggaran
        WHERE volume IS NULL OR volume <= 0
           OR harga_satuan IS NULL OR harga_satuan < 0
           OR kategori_biaya IS NULL
           OR BINARY kategori_biaya NOT IN (BINARY 'Gaji Upah', BINARY 'Perjalanan', BINARY 'Barang/Jasa', BINARY 'Bahan')
           OR jumlah IS NULL OR jumlah <> ROUND(volume * harga_satuan, 2)
        ORDER BY id
        LIMIT 50;

        SELECT 'realisasi_anggaran' AS tabel, id, kategori_biaya, volume, harga_satuan, jumlah,
               ROUND(volume * harga_satuan, 2) AS jumlah_seharusnya
        FROM realisasi_anggaran
        WHERE volume IS NULL OR volume <= 0
           OR harga_satuan IS NULL OR harga_satuan < 0
           OR kategori_biaya IS NULL
           OR BINARY kategori_biaya NOT IN (BINARY 'Gaji Upah', BINARY 'Perjalanan', BINARY 'Barang/Jasa', BINARY 'Bahan')
           OR jumlah IS NULL OR jumlah <> ROUND(volume * harga_satuan, 2)
        ORDER BY id
        LIMIT 50;

        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Preflight gagal: perbaiki record dari hasil di atas setelah backup; tidak ada tabel item yang diubah.';
    END IF;

    ALTER TABLE rencana_anggaran
        MODIFY COLUMN jumlah DECIMAL(15,2) GENERATED ALWAYS AS (ROUND(volume * harga_satuan, 2)) STORED,
        ADD CONSTRAINT chk_rencana_volume_positif CHECK (volume > 0),
        ADD CONSTRAINT chk_rencana_harga_nonnegatif CHECK (harga_satuan >= 0),
        ADD CONSTRAINT chk_rencana_kategori_biaya CHECK (
            BINARY kategori_biaya IN (BINARY 'Gaji Upah', BINARY 'Perjalanan', BINARY 'Barang/Jasa', BINARY 'Bahan')
        );

    ALTER TABLE realisasi_anggaran
        MODIFY COLUMN jumlah DECIMAL(15,2) GENERATED ALWAYS AS (ROUND(volume * harga_satuan, 2)) STORED,
        ADD CONSTRAINT chk_realisasi_volume_positif CHECK (volume > 0),
        ADD CONSTRAINT chk_realisasi_harga_nonnegatif CHECK (harga_satuan >= 0),
        ADD CONSTRAINT chk_realisasi_kategori_biaya CHECK (
            BINARY kategori_biaya IN (BINARY 'Gaji Upah', BINARY 'Perjalanan', BINARY 'Barang/Jasa', BINARY 'Bahan')
        );
END$$
DELIMITER ;

CALL migrate_budget_item_integrity();
DROP PROCEDURE migrate_budget_item_integrity;