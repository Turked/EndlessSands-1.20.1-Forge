package net.MechGaming.EndlessSands.worldgen;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class SacrificeWorldBackup {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("uuuu-MM-dd_HH-mm-ss")
            .withZone(ZoneOffset.UTC);

    private SacrificeWorldBackup() { }

    public static Path save(MinecraftServer server) throws IOException {
        Path world = server.getWorldPath(LevelResource.ROOT).toRealPath();
        if (!server.saveEverything(true, true, true)) {
            throw new IOException("Minecraft did not save the world");
        }
        return archive(world);
    }

    public static Path archive(Path world) throws IOException {
        Path backups = world.resolveSibling("endlesssands-sacrifice-backups");
        Files.createDirectories(backups);
        if (backups.toRealPath().startsWith(world)) {
            throw new IOException("The sacrifice backup directory is inside the world");
        }
        String prefix = world.getFileName() + "-" + TIMESTAMP.format(Instant.now()) + "-";
        Path temporary = Files.createTempFile(backups, prefix, ".partial");
        Path backup = temporary.resolveSibling(temporary.getFileName().toString().replaceFirst("\\.partial$", ".zip"));
        try {
            try (var files = Files.walk(world);
                 var zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(temporary)))) {
                // Anvil regions and most NBT data are already compressed.
                zip.setLevel(Deflater.NO_COMPRESSION);
                var paths = files.iterator();
                while (paths.hasNext()) {
                    Path path = paths.next();
                    if (Files.isSymbolicLink(path) || !Files.isRegularFile(path)) continue;
                    Path relative = world.relativize(path);
                    if (relative.toString().equals("session.lock")) continue;
                    zip.putNextEntry(new ZipEntry(relative.toString().replace('\\', '/')));
                    Files.copy(path, zip);
                    zip.closeEntry();
                }
            }
            try {
                return Files.move(temporary, backup, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                return Files.move(temporary, backup);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
