package ru.novokshon.FileShare.users;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService implements UserDetailsService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public void register(String username, String password) {
        createUser(username.trim(), password, Role.USER);
    }

    public void createAdminIfMissing(String username, String password) {
        String login = username.trim();
        if (users.existsByUsernameAndRole(login, Role.ADMIN)) {
            return;
        }

        try {
            createUser(login, password, Role.ADMIN);
        } catch (UsernameTakenException exception) {
            if (!users.existsByUsernameAndRole(login, Role.ADMIN)) {
                throw new IllegalStateException("The configured administrator username belongs to a regular user", exception);
            }
        }
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        if (!isValidUsername(username)) {
            throw new UsernameNotFoundException("User not found");
        }
        User user = users.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .roles(user.getRole().name())
                .disabled(!user.isEnabled())
                .build();
    }

    private void createUser(String username, String password, Role role) {
        if (!isValidUsername(username)) {
            throw new RegistrationException("Введите логин длиной от 1 до 100 символов без управляющих символов.");
        }
        if (password.isBlank() || password.codePointCount(0, password.length()) < 6) {
            throw new RegistrationException("Пароль должен содержать не менее 6 символов.");
        }
        if (!UserPasswordEncoder.isWithinLengthLimit(password)) {
            throw new RegistrationException("Пароль должен занимать не более 72 байт в UTF-8.");
        }
        if (users.existsByUsername(username)) {
            throw new UsernameTakenException();
        }

        try {
            users.saveAndFlush(new User(username, passwordEncoder.encode(password), role));
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception.getCause(); cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && User.USERNAME_CONSTRAINT.equals(violation.getConstraintName())) {
                    throw new UsernameTakenException();
                }
            }
            throw exception;
        }
    }

    private boolean isValidUsername(String username) {
        return !username.isBlank() && username.length() <= User.USERNAME_MAX_LENGTH
                && username.codePoints().noneMatch(Character::isISOControl);
    }

    public static class RegistrationException extends RuntimeException {
        private RegistrationException(String message) {
            super(message);
        }
    }

    private static class UsernameTakenException extends RegistrationException {
        private UsernameTakenException() {
            super("Этот логин уже занят.");
        }
    }
}
