package ru.novokshon.FileShare.files;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import ru.novokshon.FileShare.users.User;
import ru.novokshon.FileShare.users.UserService;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.file.NoSuchFileException;
import java.text.NumberFormat;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Проверяет доступ к файлам и согласует работу с их метаданными и содержимым на диске. */
@Service
public class FileService {
    private final StoredFileRepository files;
    private final FileStorage storage;
    private final UserService users;
    private final FileUploadLimit limit;

    FileService(StoredFileRepository files, FileStorage storage, UserService users, FileUploadLimit limit) {
        this.files = files;
        this.storage = storage;
        this.users = users;
        this.limit = limit;
    }

    /**
     * Возвращает файлы пользователя, начиная с последних загруженных.
     * @param username логин владельца
     * @return метаданные файлов владельца
     */
    @Transactional(readOnly = true)
    public List<FileInfo> listOwned(String username) {
        return files.findAllByOwnerUsernameOrderByCreatedAtDesc(username).stream().map(FileInfo::from).toList();
    }

    /** {@return метаданные всех файлов для панели администратора, начиная с последних загруженных} */
    @Transactional(readOnly = true)
    public List<FileInfo> listAll() {
        return files.findAllByOrderByCreatedAtDesc().stream().map(FileInfo::from).toList();
    }

    /**
     * Проверяет загрузку и сохраняет содержимое и метаданные файла.
     * @param username логин пользователя, загружающего файл
     * @param upload файл из multipart-запроса
     * @throws MaxUploadSizeExceededException если размер файла превышает настроенный лимит
     */
    @Transactional
    public void upload(String username, MultipartFile upload) {
        String originalName = originalName(upload.getOriginalFilename());
        if (!limit.allows(upload.getSize())) {
            throw new MaxUploadSizeExceededException(limit.bytes());
        }
        User owner = users.lockEnabledAccount(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        StoredFile file = files.save(new StoredFile(originalName, upload.getSize(), owner));
        try (var source = upload.getInputStream()) {
            storage.write(file.getId(), source);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not store file " + file.getId(), exception);
        }
    }

    /**
     * Подготавливает скачивание после проверки, что файл принадлежит текущему пользователю.
     * @param id UUID файла
     * @param username учётная запись вошедшего пользователя
     * @param includeContent нужно ли включать содержимое файла в ответ
     * @return заголовки скачивания и, при необходимости, содержимое файла
     */
    @Transactional
    public FileDownload downloadOwned(UUID id, String username, boolean includeContent) {
        return open(requireOwned(id, username), includeContent);
    }

    /**
     * Удаляет файл владельца вместе со ссылками на скачивание.
     * @param id UUID файла
     * @param username учётная запись вошедшего пользователя
     */
    @Transactional
    public void deleteOwned(UUID id, String username) {
        delete(requireOwned(id, username));
    }

    /**
     * Удаляет файл и его ссылки по запросу из панели администратора.
     * @param id UUID файла
     */
    @Transactional
    public void deleteAny(UUID id) {
        delete(lockFile(id));
    }

    /**
     * Удаляет файлы владельца и их ссылки в текущей транзакции удаления учётной записи.
     * @param ownerId идентификатор владельца
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteAllOwned(long ownerId) {
        files.findAllOwnedForUpdate(ownerId).forEach(this::delete);
    }

    /**
     * Блокирует запись о файле в текущей транзакции и проверяет владельца.
     * @param id UUID файла
     * @param username учётная запись предполагаемого владельца файла
     * @return метаданные файла, запись которого заблокирована
     * @throws ResponseStatusException если файл отсутствует или принадлежит другому пользователю
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public StoredFile requireOwned(UUID id, String username) {
        StoredFile file = lockFile(id);
        if (!file.getOwner().getUsername().equals(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return file;
    }

    /**
     * Блокирует запись о файле, чтобы операции обмена и удаления работали с согласованными данными.
     * @param id UUID файла
     * @return метаданные файла, запись которого заблокирована
     * @throws ResponseStatusException если файл не существует
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public StoredFile lockFile(UUID id) {
        return files.findForUpdate(id).orElseThrow(FileMissingException::new);
    }

    /**
     * Открывает файл, запись которого заблокирована, и подготавливает заголовки скачивания.
     * @param file метаданные файла, запись которого заблокирована текущей транзакцией
     * @param includeContent нужно ли оставить поток открытым для отправки тела ответа
     * @return заголовки скачивания и, при необходимости, содержимое файла
     */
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

    /**
     * Восстанавливает или завершает отложенное удаление файлов после прерванной работы приложения.
     * @throws IOException если не удаётся прочитать каталог отложенного удаления или восстановить файл, который должен остаться в хранилище
     */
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

    /**
     * Метаданные файла для веб-страниц.
     * @param id UUID файла
     * @param originalName имя файла, видимое пользователю
     * @param sizeBytes размер файла в байтах
     * @param createdAt время загрузки
     * @param owner логин владельца
     */
    public record FileInfo(UUID id, String originalName, long sizeBytes, Instant createdAt, String owner) {
        /** Обозначения десятичных единиц размера в порядке возрастания. */
        private static final List<String> SIZE_UNITS = List.of("байт", "КБ", "МБ", "ГБ", "ТБ", "ПБ", "ЭБ");

        /** {@return размер файла с десятичной единицей и не более чем тремя значащими цифрами} */
        public String formattedSize() {
            int unit = 0;
            for (long remaining = sizeBytes; remaining >= 1000; remaining /= 1000) {
                unit++;
            }
            BigDecimal amount = BigDecimal.valueOf(sizeBytes, unit * 3).round(new MathContext(3, RoundingMode.DOWN));
            return NumberFormat.getNumberInstance(Locale.forLanguageTag("ru-RU")).format(amount)
                    + " " + SIZE_UNITS.get(unit);
        }

        /**
         * Копирует метаданные загруженного файла и сведения о владельце.
         * @param file сущность файла
         * @return метаданные, доступные после завершения транзакции
         */
        public static FileInfo from(StoredFile file) {
            return new FileInfo(file.getId(), file.getOriginalName(), file.getSizeBytes(), file.getCreatedAt(),
                    file.getOwner().getUsername());
        }
    }

    /** Сообщает об отсутствии записи о файле в базе или содержимого на диске. */
    static final class FileMissingException extends ResponseStatusException {
        FileMissingException() {
            this(null);
        }

        FileMissingException(Throwable cause) {
            super(HttpStatus.NOT_FOUND, "Файл не найден.", cause);
        }
    }
}
