package ru.novokshon.FileShare.users;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class UserService implements UserDetailsService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public String register(String username, String password) {
        String login = username.trim();
        createUser(login, password, Role.USER);
        return login;
    }

    public boolean isEnabled(String username) {
        return users.existsByUsernameAndEnabledTrue(username);
    }

    public boolean hasAdministrator() {
        return users.existsByRole(Role.ADMIN);
    }

    public List<String> listEnabledUsernames() {
        return users.findEnabledUsernames();
    }

    public Optional<User> findByUsername(String username) {
        return isValidUsername(username) ? users.findByUsername(username) : Optional.empty();
    }

    @Transactional(readOnly = true)
    public List<Account> listAccounts() {
        return users.findAllByOrderByUsernameAsc().stream()
                .map(user -> new Account(user.getId(), user.getUsername(), user.getRole(), user.isEnabled(), user.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void setEnabled(long id, boolean enabled, String actor) {
        List<User> locked = users.lockForStatusChange(id, actor);
        User admin = locked.stream()
                .filter(user -> user.getUsername().equals(actor) && user.isEnabled() && user.getRole() == Role.ADMIN)
                .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        if (!enabled && admin.getId() == id) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Нельзя заблокировать свою учётную запись.");
        }
        User account = locked.stream().filter(user -> user.getId() == id).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        account.setEnabled(enabled);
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
        User user = findByUsername(username)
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

    public record Account(long id, String username, Role role, boolean enabled, Instant createdAt) {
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
