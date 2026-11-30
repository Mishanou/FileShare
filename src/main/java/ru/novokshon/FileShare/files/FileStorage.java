package ru.novokshon.FileShare.files;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.UUID;

/** Хранит содержимое файлов под именами UUID и откладывает окончательное удаление до фиксации транзакции с метаданными. */
@Component
class FileStorage {
    /** Журнал ошибок при очистке файлового хранилища. */
    private static final Logger log = LoggerFactory.getLogger(FileStorage.class);

    private final Path directory;
    private final Path pendingDeletions;

    FileStorage(@Value("${app.storage.path}") String directory) throws IOException {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        this.pendingDeletions = Files.createDirectories(this.directory.resolve(".deleting"));
    }

    void write(UUID id, InputStream source) throws IOException {
        Path path = directory.resolve(id.toString());
        try (var target = Files.newOutputStream(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        delete(path);
                    }
                }
            });
            source.transferTo(target);
        }
    }

    InputStream open(UUID id) throws IOException {
        Path path = directory.resolve(id.toString());
        try {
            return Files.newInputStream(path);
        } catch (NoSuchFileException ignored) {
            // The caller holds the row lock, so a staged file can be restored while its row still exists.
            restore(id);
            return Files.newInputStream(path);
        }
    }

    void stageDeletion(UUID id) throws IOException {
        Path staged = pendingDeletions.resolve(id.toString());
        moveIfPresent(directory.resolve(id.toString()), staged);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    delete(staged);
                }
            }
        });
    }

    List<UUID> pendingDeletions() throws IOException {
        try (var paths = Files.list(pendingDeletions)) {
            return paths.map(path -> path.getFileName().toString())
                    .filter(name -> name.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))
                    .map(UUID::fromString)
                    .toList();
        }
    }

    void restore(UUID id) throws IOException {
        moveIfPresent(pendingDeletions.resolve(id.toString()), directory.resolve(id.toString()));
    }

    void purge(UUID id) {
        delete(pendingDeletions.resolve(id.toString()));
    }

    private void moveIfPresent(Path source, Path target) throws IOException {
        try {
            Files.move(source, target);
        } catch (NoSuchFileException ignored) {
            // A prior attempt may already have moved or removed this file.
        }
    }

    private void delete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            log.error("Could not remove stored data at {}", path, exception);
        }
    }
}
