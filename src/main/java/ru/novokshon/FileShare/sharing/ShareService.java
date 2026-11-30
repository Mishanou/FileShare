package ru.novokshon.FileShare.sharing;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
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

/** Creates and revokes download links, and serializes download counts with file deletion. */
@Service
class ShareService {
    private final ShareLinkRepository links;
    private final FileService files;
    private final UserService users;

    ShareService(ShareLinkRepository links, FileService files, UserService users) {
        this.links = links;
        this.files = files;
        this.users = users;
    }

    public List<String> listRecipients() {
        return users.listEnabledUsernames();
    }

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

    @Transactional
    public void create(UUID fileId, String owner, String recipientName, String validForHours) {
        StoredFile file = files.requireOwned(fileId, owner);
        String login = recipientName.trim();
        User recipient = login.isEmpty() ? null : users.findByUsername(login).filter(User::isEnabled)
                .orElseThrow(() -> new IllegalArgumentException("Получатель недоступен. Выберите другого пользователя."));
        Instant now = Instant.now();
        links.save(new ShareLink(file, recipient, expiration(now, validForHours.trim()), now));
    }

    @Transactional
    public void revoke(UUID fileId, UUID token, String owner) {
        files.requireOwned(fileId, owner);
        links.findByTokenAndFileId(token, fileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))
                .revoke();
    }

    @Transactional(readOnly = true)
    public List<SharedFile> listAvailable(String username) {
        return links.findAvailableTo(username, Instant.now()).stream()
                .map(link -> new SharedFile(link.getToken(), FileInfo.from(link.getFile()), link.getExpiresAt()))
                .toList();
    }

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

    public record FileLinks(FileInfo file, List<LinkInfo> links) {
    }

    public record LinkInfo(UUID token, String recipient, Instant expiresAt, boolean revoked,
                           boolean expired, long downloadCount) {
    }

    public record SharedFile(UUID token, FileInfo file, Instant expiresAt) {
    }
}
