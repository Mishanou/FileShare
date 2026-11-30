package ru.novokshon.FileShare.files;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import ru.novokshon.FileShare.users.User;
import ru.novokshon.FileShare.users.UserService;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.NoSuchFileException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class FileService {
    private final StoredFileRepository files;
    private final FileStorage storage;
    private final UserService users;
    private final long maxSize;

    FileService(StoredFileRepository files, FileStorage storage, UserService users,
                @Value("${spring.servlet.multipart.max-file-size}") String maxSize) {
        this.files = files;
        this.storage = storage;
        this.users = users;
        this.maxSize = DataSize.parse(maxSize).toBytes();
    }

    @Transactional(readOnly = true)
    public List<FileInfo> listOwned(String username) {
        return files.findAllByOwnerUsernameOrderByCreatedAtDesc(username).stream().map(FileInfo::from).toList();
    }

    @Transactional(readOnly = true)
    public List<FileInfo> listAll() {
        return files.findAllByOrderByCreatedAtDesc().stream().map(FileInfo::from).toList();
    }

    @Transactional
    public void upload(String username, MultipartFile upload) {
        String originalName = originalName(upload.getOriginalFilename());
        if (upload.getSize() > maxSize) {
            throw new MaxUploadSizeExceededException(maxSize);
        }
        User owner = users.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        StoredFile file = files.save(new StoredFile(originalName, upload.getSize(), owner));
        try (var source = upload.getInputStream()) {
            storage.write(file.getId(), source);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not store file " + file.getId(), exception);
        }
    }

    @Transactional
    public FileDownload downloadOwned(UUID id, String username, boolean includeContent) {
        return open(requireOwned(id, username), includeContent);
    }

    @Transactional
    public void deleteOwned(UUID id, String username) {
        delete(requireOwned(id, username));
    }

    @Transactional
    public void deleteAny(UUID id) {
        delete(lockFile(id));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public StoredFile requireOwned(UUID id, String username) {
        StoredFile file = lockFile(id);
        if (!file.getOwner().getUsername().equals(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return file;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public StoredFile lockFile(UUID id) {
        return files.findForUpdate(id).orElseThrow(FileMissingException::new);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public FileDownload open(StoredFile file, boolean includeContent) {
        try {
            var stream = storage.open(file.getId());
            if (!includeContent) {
                stream.close();
                return new FileDownload(file.getOriginalName(), file.getSizeBytes(), null);
            }
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        try {
                            stream.close();
                        } catch (IOException exception) {
                            throw new UncheckedIOException(exception);
                        }
                    }
                }
            });
            return new FileDownload(file.getOriginalName(), file.getSizeBytes(), new InputStreamResource(stream));
        } catch (NoSuchFileException exception) {
            throw new FileMissingException(exception);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read file " + file.getId(), exception);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void recoverPendingDeletions() throws IOException {
        for (UUID id : storage.pendingDeletions()) {
            if (files.findForUpdate(id).isPresent()) {
                storage.restore(id);
            } else {
                storage.purge(id);
            }
        }
    }

    private void delete(StoredFile file) {
        try {
            storage.stageDeletion(file.getId());
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not stage file for deletion " + file.getId(), exception);
        }
        files.delete(file);
    }

    private String originalName(String submittedName) {
        String path = submittedName == null ? "" : submittedName.replace('\\', '/');
        String name = path.substring(path.lastIndexOf('/') + 1);
        if (name.isBlank() || name.equals(".") || name.equals("..")) {
            throw new IllegalArgumentException("Выберите файл для загрузки.");
        }
        if (name.codePointCount(0, name.length()) > 255 || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Имя файла должно содержать не более 255 символов и не содержать управляющих символов.");
        }
        return name;
    }

    public record FileInfo(UUID id, String originalName, long sizeBytes, Instant createdAt, String owner) {
        public static FileInfo from(StoredFile file) {
            return new FileInfo(file.getId(), file.getOriginalName(), file.getSizeBytes(), file.getCreatedAt(),
                    file.getOwner().getUsername());
        }
    }

    static final class FileMissingException extends ResponseStatusException {
        FileMissingException() {
            this(null);
        }

        FileMissingException(Throwable cause) {
            super(HttpStatus.NOT_FOUND, "Файл не найден.", cause);
        }
    }
}
