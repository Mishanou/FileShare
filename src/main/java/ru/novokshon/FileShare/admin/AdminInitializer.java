package ru.novokshon.FileShare.admin;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ru.novokshon.FileShare.users.UserService;

/** Обеспечивает наличие администратора до начала обработки запросов. */
@Component
public class AdminInitializer implements SmartInitializingSingleton {
    private final UserService users;
    private final String username;
    private final String password;

    /**
     * Создаёт компонент инициализации с учётными данными из конфигурации приложения.
     * @param users сервис учётных записей
     * @param username логин администратора из конфигурации или пустая строка для инициализированной базы
     * @param password пароль администратора из конфигурации или пустая строка для инициализированной базы
     */
    public AdminInitializer(UserService users,
                            @Value("${fileshare.admin.username}") String username,
                            @Value("${fileshare.admin.password}") String password) {
        this.users = users;
        this.username = username;
        this.password = password;
    }

    /**
     * Создаёт администратора из конфигурации или проверяет, что администратор уже существует.
     * @throws IllegalStateException если обязательные учётные данные отсутствуют или не прошли проверку
     */
    @Override
    public void afterSingletonsInstantiated() {
        if (users.hasAdministrator()) {
            return;
        }
        if (username.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Для первого запуска задайте FILESHARE_ADMIN_USERNAME и FILESHARE_ADMIN_PASSWORD в .env.");
        }
        try {
            users.createAdminIfMissing(username, password);
        } catch (UserService.RegistrationException exception) {
            throw new IllegalStateException("Настройки администратора в .env: " + exception.getMessage(), exception);
        }
    }
}
