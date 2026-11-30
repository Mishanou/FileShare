package ru.novokshon.FileShare.users;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/** Учитывает ограничение BCrypt на длину пароля в байтах UTF-8. */
@Component
class UserPasswordEncoder extends BCryptPasswordEncoder {
    static boolean isWithinLengthLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @Override
    protected boolean matchesNonNull(String password, String passwordHash) {
        return isWithinLengthLimit(password) && super.matchesNonNull(password, passwordHash);
    }
}
