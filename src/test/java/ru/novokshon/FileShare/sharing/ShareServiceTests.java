package ru.novokshon.FileShare.sharing;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import ru.novokshon.FileShare.files.FileDownload;
import ru.novokshon.FileShare.files.FileService;
import ru.novokshon.FileShare.files.StoredFile;
import ru.novokshon.FileShare.users.User;
import ru.novokshon.FileShare.users.UserService;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Проверяет создание, отзыв и права на скачивание по ссылке без подключения к базе. */
class ShareServiceTests {
    private final ShareLinkRepository links = mock(ShareLinkRepository.class);
    private final FileService files = mock(FileService.class);
    private final UserService users = mock(UserService.class);
    private final ShareService sharing = new ShareService(links, files, users);
    private final StoredFile file = mock(StoredFile.class);
    private final UUID fileId = UUID.randomUUID();
    private final UUID token = UUID.randomUUID();

    @Test
    void permitsDownloadForTheRecipientAndIncrementsTheCounter() {
        ShareLink link = downloadLink(recipient(), null);
        FileDownload expected = new FileDownload("report.pdf", 512, null);
        when(files.open(file, true)).thenReturn(expected);

        assertThat(sharing.download(token, "anna", true)).isSameAs(expected);
        assertThat(link.getDownloadCount()).isEqualTo(1);
    }

    @Test
    void rejectsAnExpiredLinkWithoutCountingADownload() {
        ShareLink link = downloadLink(null, Instant.EPOCH);

        assertDownloadDenied("anna", HttpStatus.GONE, link);
    }

    @Test
    void deniesDownloadToAnyoneOtherThanTheRecipient() {
        ShareLink link = downloadLink(recipient(), null);

        assertDownloadDenied("ivan", HttpStatus.FORBIDDEN, link);
    }

    @Test
    void rejectsARevokedLinkWithoutCountingADownload() {
        ShareLink link = downloadLink(null, null);
        link.revoke();

        assertDownloadDenied("anna", HttpStatus.GONE, link);
    }

    @Test
    void createsAnActivePersonalLinkWithTheRequestedExpiration() {
        User anna = recipient();
        when(users.lockEnabledAccount("anna")).thenReturn(Optional.of(anna));
        when(files.requireOwned(fileId, "ivan")).thenReturn(file);
        Instant earliestExpiration = Instant.now().plus(2, ChronoUnit.HOURS);

        sharing.create(fileId, "ivan", "anna", "2");

        ArgumentCaptor<ShareLink> created = ArgumentCaptor.forClass(ShareLink.class);
        verify(links).save(created.capture());
        ShareLink link = created.getValue();
        assertThat(link.getFile()).isSameAs(file);
        assertThat(link.getRecipient()).isSameAs(anna);
        assertThat(link.getExpiresAt()).isBetween(earliestExpiration, Instant.now().plus(2, ChronoUnit.HOURS));
        assertThat(link.isRevoked()).isFalse();
        assertThat(link.getDownloadCount()).isZero();
    }

    @Test
    void revokesTheLinkAfterCheckingFileOwnership() {
        ShareLink link = new ShareLink(file, null, null, Instant.now());
        when(links.findByTokenAndFileId(token, fileId)).thenReturn(Optional.of(link));

        sharing.revoke(fileId, token, "ivan");

        verify(files).requireOwned(fileId, "ivan");
        assertThat(link.isRevoked()).isTrue();
    }

    private ShareLink downloadLink(User recipient, Instant expiration) {
        ShareLink link = new ShareLink(file, recipient, expiration, Instant.now());
        when(links.findFileIdByToken(token)).thenReturn(Optional.of(fileId));
        when(links.findById(token)).thenReturn(Optional.of(link));
        when(files.lockFile(fileId)).thenReturn(file);
        return link;
    }

    private User recipient() {
        User anna = mock(User.class);
        when(anna.getUsername()).thenReturn("anna");
        return anna;
    }

    private void assertDownloadDenied(String username, HttpStatus expected, ShareLink link) {
        assertThatThrownBy(() -> sharing.download(token, username, true))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(expected));
        verify(files, never()).open(file, true);
        assertThat(link.getDownloadCount()).isZero();
    }
}
