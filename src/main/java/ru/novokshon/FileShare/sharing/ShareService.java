package ru.novokshon.FileShare.sharing;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.novokshon.FileShare.files.FileDownload;
import ru.novokshon.FileShare.files.FileService;
import ru.novokshon.FileShare.files.FileService.FileInfo;
import ru.novokshon.FileShare.files.StoredFile;
import ru.novokshon.FileShare.users.User;
import ru.novokshon.FileShare.users.UserService;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/** Создаёт и отзывает ссылки, согласует обновление счётчика скачиваний с удалением файла. */
@Service
public class ShareService {
    private final ShareLinkRepository links;
    private final FileService files;
    private final UserService users;

    ShareService(ShareLinkRepository links, FileService files, UserService users) {
        this.links = links;
        this.files = files;
        this.users = users;
    }

    /** {@return логины активных пользователей, которым можно отправить новую персональную ссылку} */
    public List<String> listRecipients() {
        return users.listEnabledUsernames();
    }

    /**
     * Возвращает все ссылки на файл владельца и определяет их текущий статус.
     * @param fileId UUID файла
     * @param owner логин владельца, выполняющего запрос
     * @return метаданные файла и список его ссылок
     */
    @Transactional
    public FileLinks listOwned(UUID fileId, String owner) {
        StoredFile file = files.requireOwned(fileId, owner);
        Instant now = Instant.now();
        List<LinkInfo> fileLinks = links.findAllByFileIdOrderByCreatedAtDesc(fileId).stream()
                .map(link -> new LinkInfo(link.getToken(), recipientName(link), link.getExpiresAt(),
                        link.isRevoked(), link.isExpired(now), link.getDownloadCount()))
                .toList();
        return new FileLinks(FileInfo.from(file), fileLinks);
    }

    /**
     * Создаёт ссылку на скачивание после проверки владельца файла и выбранного получателя.
     * @param fileId UUID файла
     * @param owner логин владельца, выполняющего запрос
     * @param recipientName логин получателя или пустая строка для открытой ссылки
     * @param validForHours положительный срок действия в часах или пустая строка для бессрочной ссылки
     * @throws IllegalArgumentException если получатель или срок действия указаны неверно
     */
    @Transactional
    public void create(UUID fileId, String owner, String recipientName, String validForHours) {
        String login = recipientName.trim();
        User recipient = login.isEmpty() ? null : users.lockEnabledAccount(login)
                .orElseThrow(() -> new IllegalArgumentException("Получатель недоступен. Выберите другого пользователя."));
        StoredFile file = files.requireOwned(fileId, owner);
        Instant now = Instant.now();
        links.save(new ShareLink(file, recipient, expiration(now, validForHours.trim()), now));
    }

    /**
     * Удаляет входящие персональные ссылки, не меняя доступ к файлам других владельцев.
     * @param recipientId идентификатор удаляемого получателя
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void deletePersonalLinksForRecipient(long recipientId) {
        links.deleteForRecipient(recipientId);
    }

    /**
     * Отзывает ссылку на указанный файл после проверки владельца.
     * @param fileId UUID файла
     * @param token токен отзываемой ссылки
     * @param owner логин владельца, выполняющего запрос
     */
    @Transactional
    public void revoke(UUID fileId, UUID token, String owner) {
        files.requireOwned(fileId, owner);
        links.findByTokenAndFileId(token, fileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))
                .revoke();
    }

    /**
     * Выгружает активные персональные ссылки, назначенные пользователю.
     * @param username логин получателя
     * @return файлы, которые получатель может скачать в данный момент
     */
    @Transactional(readOnly = true)
    public List<SharedFile> listAvailable(String username) {
        return links.findAvailableTo(username, Instant.now()).stream()
                .map(link -> new SharedFile(link.getToken(), FileInfo.from(link.getFile()), link.getExpiresAt()))
                .toList();
    }

    /**
     * Проверяет токен под блокировкой записи о файле и учитывает каждый разрешённый GET-запрос на скачивание.
     * @param token токен из URL скачивания
     * @param username учётная запись пользователя, который запрашивает скачивание
     * @param includeContent нужно ли отправить тело ответа и увеличить счётчик скачиваний
     * @return заголовки скачивания и, при необходимости, содержимое файла
     * @throws LinkUnavailableException если токен не найден, просрочен или отозван
     * @throws ResponseStatusException если пользователь не является указанным получателем
     */
    @Transactional
    public FileDownload download(UUID token, String username, boolean includeContent) {
        UUID fileId = links.findFileIdByToken(token)
                .orElseThrow(LinkUnavailableException::invalid);
        StoredFile file = files.lockFile(fileId);
        ShareLink link = links.findById(token).orElseThrow(LinkUnavailableException::invalid);
        if (link.getRecipient() != null && !link.getRecipient().getUsername().equals(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (link.isRevoked()) {
            throw new LinkUnavailableException(HttpStatus.GONE, "Владелец отозвал эту ссылку.");
        }
        if (link.isExpired(Instant.now())) {
            throw new LinkUnavailableException(HttpStatus.GONE, "Срок действия ссылки истёк.");
        }

        FileDownload download = files.open(file, includeContent);
        if (includeContent) {
            link.recordDownload();
        }
        return download;
    }

    private Instant expiration(Instant from, String hours) {
        if (hours.isEmpty()) {
            return null;
        }
        try {
            int amount = Integer.parseInt(hours);
            if (amount > 0) {
                return from.plus(amount, ChronoUnit.HOURS);
            }
        } catch (NumberFormatException ignored) {
            // Invalid or out-of-range form value.
        }
        throw new IllegalArgumentException("Укажите срок действия целым положительным числом часов.");
    }

    private String recipientName(ShareLink link) {
        return link.getRecipient() == null ? null : link.getRecipient().getUsername();
    }

    /**
     * Данные для страницы управления ссылками владельца файла.
     * @param file метаданные файла
     * @param links ссылки на файл
     */
    public record FileLinks(FileInfo file, List<LinkInfo> links) {
    }

    /**
     * Ссылка и её состояние для страницы владельца файла.
     * @param token токен, используемый в URL скачивания
     * @param recipient логин получателя или {@code null} для открытой ссылки
     * @param expiresAt время окончания действия ссылки или {@code null}, если срок не ограничен
     * @param revoked отозвал ли владелец ссылку
     * @param expired истёк ли срок действия ссылки
     * @param downloadCount число разрешённых GET-запросов на скачивание
     */
    public record LinkInfo(UUID token, String recipient, Instant expiresAt, boolean revoked,
                           boolean expired, long downloadCount) {
    }

    /**
     * Файл, доступный пользователю по персональной ссылке.
     * @param token токен, используемый в URL скачивания
     * @param file метаданные файла, на который ведёт ссылка
     * @param expiresAt время окончания действия ссылки или {@code null}, если срок не ограничен
     */
    public record SharedFile(UUID token, FileInfo file, Instant expiresAt) {
    }
}
