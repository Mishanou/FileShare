package ru.novokshon.FileShare.admin;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ru.novokshon.FileShare.users.UserService;

@Component
public class AdminInitializer implements SmartInitializingSingleton {
    private final UserService users;
    private final String username;
    private final String password;

    public AdminInitializer(UserService users,
                            @Value("${fileshare.admin.username}") String username,
                            @Value("${fileshare.admin.password}") String password) {
        this.users = users;
        this.username = username;
        this.password = password;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (username.isEmpty() && password.isEmpty()) {
            if (users.hasAdministrator()) {
                return;
            }
            throw new IllegalStateException("Для первого запуска задайте FILESHARE_ADMIN_USERNAME и FILESHARE_ADMIN_PASSWORD в .env.");
        }
        if (username.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Укажите оба параметра администратора: FILESHARE_ADMIN_USERNAME и FILESHARE_ADMIN_PASSWORD.");
        }
        try {
            users.createAdminIfMissing(username, password);
        } catch (UserService.RegistrationException exception) {
            throw new IllegalStateException("Настройки администратора в .env: " + exception.getMessage(), exception);
        }
    }
}
