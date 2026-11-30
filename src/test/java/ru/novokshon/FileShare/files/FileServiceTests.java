package ru.novokshon.FileShare.files;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import ru.novokshon.FileShare.users.User;
import ru.novokshon.FileShare.users.UserService;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Проверяет принятие файла ровно на границе лимита и отклонение файла при превышении. */
class FileServiceTests {
    private final StoredFileRepository repository = mock(StoredFileRepository.class);
    private final FileStorage storage = mock(FileStorage.class);
    private final UserService users = mock(UserService.class);
    private final FileService files = new FileService(repository, storage, users, new FileUploadLimit(1024));

    @Test
    void rejectsAFileOverTheLimitBeforeSavingAnything() {
        assertThatThrownBy(() -> files.upload("ivan", uploadOfSize(1025)))
                .isInstanceOfSatisfying(MaxUploadSizeExceededException.class,
                        exception -> assertThat(exception.getMaxUploadSize()).isEqualTo(1024));
        verifyNoInteractions(repository, storage, users);
    }

    @Test
    void savesAFileExactlyAtTheLimit() throws IOException {
        User owner = mock(User.class);
        when(users.lockEnabledAccount("ivan")).thenReturn(Optional.of(owner));
        StoredFile saved = mock(StoredFile.class);
        UUID id = UUID.randomUUID();
        when(saved.getId()).thenReturn(id);
        when(repository.save(any(StoredFile.class))).thenReturn(saved);

        files.upload("ivan", uploadOfSize(1024));

        ArgumentCaptor<StoredFile> metadata = ArgumentCaptor.forClass(StoredFile.class);
        verify(repository).save(metadata.capture());
        assertThat(metadata.getValue().getSizeBytes()).isEqualTo(1024);
        assertThat(metadata.getValue().getOwner()).isSameAs(owner);
        verify(storage).write(eq(id), any(InputStream.class));
    }

    private MockMultipartFile uploadOfSize(int size) {
        return new MockMultipartFile("file", "report.pdf", "application/pdf", new byte[size]);
    }
}
