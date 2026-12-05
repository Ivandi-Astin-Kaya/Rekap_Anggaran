package rekapanggaran.service;

import java.io.Console;
import java.util.Arrays;

public final class PasswordHashGenerator {
    private PasswordHashGenerator() {
    }

    public static void main(String[] args) {
        Console console = System.console();
        if (console == null) {
            System.err.println("Jalankan dari terminal interaktif agar password tidak tampil saat diketik.");
            System.exit(1);
        }

        char[] password = console.readPassword("Password baru: ");
        char[] confirmation = console.readPassword("Ulangi password: ");
        if (password == null || password.length == 0 || !Arrays.equals(password, confirmation)) {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            if (confirmation != null) {
                Arrays.fill(confirmation, '\0');
            }
            System.err.println("Password kosong atau konfirmasi tidak sama.");
            System.exit(1);
            return;
        }

        try {
            System.out.println("Hash PBKDF2 untuk kolom password_hash:");
            System.out.println(PasswordHasher.hash(password));
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            if (confirmation != null) {
                Arrays.fill(confirmation, '\0');
            }
        }
    }
}