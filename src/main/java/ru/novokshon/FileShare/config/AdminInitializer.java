package ru.novokshon.FileShare.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import ru.novokshon.FileShare.users.UserService;

@Component
public class AdminInitializer implements ApplicationRunner {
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
    public void run(ApplicationArguments args) {
        if (username.isEmpty() && password.isEmpty()) {
            return;
        }
        if (username.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Set both FILESHARE_ADMIN_USERNAME and FILESHARE_ADMIN_PASSWORD");
        }
        users.createAdminIfMissing(username, password);
    }
}
