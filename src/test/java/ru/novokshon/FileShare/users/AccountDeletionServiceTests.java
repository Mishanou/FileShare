package ru.novokshon.FileShare.users;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.novokshon.FileShare.files.FileService;
import ru.novokshon.FileShare.sharing.ShareService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Проверяет очистку данных и ограничения на удаление учётных записей. */
class AccountDeletionServiceTests {
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final FileService files = mock(FileService.class);
    private final ShareService sharing = mock(ShareService.class);
    private final AccountDeletionService deletion = new AccountDeletionService(users, passwords, files, sharing);

    @Test
    void administratorDeletesBlockedUserAndCleansUpRelatedData() {
        User admin = account(1, Role.ADMIN, true);
        User blocked = account(2, Role.USER, false);
        when(users.lockForDeletion(2, 1, Role.ADMIN)).thenReturn(List.of(admin, blocked));

        deletion.deleteByAdmin(2, 1);

        InOrder cleanup = inOrder(files, sharing, users);
        cleanup.verify(files).deleteAllOwned(2);
        cleanup.verify(sharing).deletePersonalLinksForRecipient(2);
        cleanup.verify(users).delete(blocked);
    }

    @Test
    void doesNotDeleteOwnAccountWithAnIncorrectPassword() {
        User owner = account(2, Role.USER, true);
        when(owner.getPasswordHash()).thenReturn("password-hash");
        when(users.lockForDeletion(2, 2, Role.ADMIN)).thenReturn(List.of(owner));

        assertThatThrownBy(() -> deletion.deleteOwn(2, "wrong-password"))
                .isInstanceOf(AccountDeletionService.DeletionRejectedException.class)
                .hasMessage("Пароль введён неверно.");
        verifyNoInteractions(files, sharing);
    }

    @Test
    void protectsTheLastActiveAdministratorEvenIfAnotherAdministratorIsBlocked() {
        User active = account(1, Role.ADMIN, true);
        User blocked = account(2, Role.ADMIN, false);
        when(active.getPasswordHash()).thenReturn("password-hash");
        when(passwords.matches("current-password", "password-hash")).thenReturn(true);
        when(users.lockForDeletion(1, 1, Role.ADMIN)).thenReturn(List.of(active, blocked));

        assertThatThrownBy(() -> deletion.deleteOwn(1, "current-password"))
                .isInstanceOf(AccountDeletionService.DeletionRejectedException.class)
                .hasMessage("Нельзя удалить последнего активного администратора.");
        verifyNoInteractions(files, sharing);
    }

    private User account(long id, Role role, boolean enabled) {
        User account = mock(User.class);
        when(account.getId()).thenReturn(id);
        when(account.getRole()).thenReturn(role);
        when(account.isEnabled()).thenReturn(enabled);
        return account;
    }
}
