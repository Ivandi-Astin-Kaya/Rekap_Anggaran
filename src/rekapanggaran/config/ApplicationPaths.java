package rekapanggaran.config;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ApplicationPaths {
    private ApplicationPaths() {
    }

    public static Path applicationDirectory() {
        Path workingDirectory = Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        try {
            Path location = Path.of(ApplicationPaths.class.getProtectionDomain()
                            .getCodeSource().getLocation().toURI())
                    .toAbsolutePath().normalize();
            if (Files.isRegularFile(location)) {
                Path jarDirectory = location.getParent();
                if (Files.isDirectory(jarDirectory.resolve("config")) || Files.isDirectory(jarDirectory.resolve("data"))
                        || (!Files.isDirectory(workingDirectory.resolve("config"))
                        && !Files.isDirectory(workingDirectory.resolve("data")))) {
                    return jarDirectory;
                }
            }
        } catch (URISyntaxException | RuntimeException ignored) {
        }
        return workingDirectory;
    }

    public static Path resolve(String... segments) {
        Path path = applicationDirectory();
        for (String segment : segments) {
            path = path.resolve(segment);
        }
        return path.toAbsolutePath().normalize();
    }
}