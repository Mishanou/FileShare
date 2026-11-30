package ru.novokshon.FileShare.admin;

import org.junit.jupiter.api.Test;
import ru.novokshon.FileShare.users.UserService;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** Проверяет создание администратора и запуск с уже инициализированной базой. */
class AdminInitializerTests {
    private final UserService users = mock(UserService.class);

    @Test
    void requiresCredentialsWhenTheDatabaseHasNoAdministrator() {
        assertThatThrownBy(new AdminInitializer(users, "", "")::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FILESHARE_ADMIN_USERNAME")
                .hasMessageContaining("FILESHARE_ADMIN_PASSWORD");
    }

    @Test
    void reusesTheExistingAdministratorWithoutCredentials() {
        when(users.hasAdministrator()).thenReturn(true);
        new AdminInitializer(users, "", "").afterSingletonsInstantiated();
        verify(users).hasAdministrator();
        verifyNoMoreInteractions(users);
    }

    @Test
    void doesNotRecreateTheConfiguredAccountWhenAnotherAdministratorExists() {
        when(users.hasAdministrator()).thenReturn(true);
        new AdminInitializer(users, "removed-admin", "test-only-password").afterSingletonsInstantiated();
        verify(users).hasAdministrator();
        verifyNoMoreInteractions(users);
    }

    @Test
    void createsTheConfiguredAdministrator() {
        new AdminInitializer(users, "demo", "test-only-password").afterSingletonsInstantiated();
        verify(users).createAdminIfMissing("demo", "test-only-password");
    }
}
