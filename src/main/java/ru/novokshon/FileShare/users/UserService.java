package ru.novokshon.FileShare.users;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Создаёт учётные записи, передаёт данные для входа в Spring Security и управляет статусом аккаунтов. */
@Service
public class UserService implements UserDetailsService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    /**
     * Создаёт сервис учётных записей на основе репозитория пользователей.
     * @param users репозиторий учётных записей
     * @param passwordEncoder компонент для хеширования паролей новых учётных записей
     */
    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Регистрирует обычного пользователя, удалив пробелы по краям логина.
     * @param username логин, введённый пользователем
     * @param password пароль в открытом виде для хеширования
     * @return сохранённый логин для последующей аутентификации
     * @throws RegistrationException если данные не прошли проверку или логин уже занят
     */
    public String register(String username, String password) {
        String login = username.trim();
        createUser(login, password, Role.USER);
        return login;
    }

    /**
     * Проверяет, может ли пользователь продолжать работу в текущей сессии.
     * @param id идентификатор вошедшего пользователя
     * @return существует ли подходящая активная учётная запись
     */
    public boolean isEnabled(long id) {
        return users.existsByIdAndEnabledTrue(id);
    }

    /** {@return есть ли в базе учётная запись администратора} */
    public boolean hasAdministrator() {
        return users.existsByRole(Role.ADMIN);
    }

    /** {@return логины активных пользователей для списка получателей персональной ссылки} */
    public List<String> listEnabledUsernames() {
        return users.findEnabledUsernames();
    }

    /**
     * Возвращает учётную запись по сохранённому логину.
     * @param username логин для поиска
     * @return найденную учётную запись или пустой результат, если логин неверный или неизвестный
     */
    public Optional<User> findByUsername(String username) {
        return isValidUsername(username) ? users.findByUsername(username) : Optional.empty();
    }

    /**
     * Ищет и блокирует активную учётную запись, чтобы она не исчезла до окончания записи связанных данных.
     * @param username логин для поиска
     * @return активную учётную запись или пустой результат
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<User> lockEnabledAccount(String username) {
        return isValidUsername(username) ? users.findByUsernameForUpdate(username).filter(User::isEnabled) : Optional.empty();
    }

    /**
     * Возвращает сведения об учётной записи для страницы подтверждения.
     * @param id идентификатор учётной записи
     * @return сведения об учётной записи без пароля
     * @throws ResponseStatusException если учётная запись не найдена
     */
    public Account getAccount(long id) {
        return users.findById(id).map(UserService::toAccount)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** {@return сведения обо всех учётных записях, отсортированные по логину, без хешей паролей} */
    @Transactional(readOnly = true)
    public List<Account> listAccounts() {
        return users.findAllByOrderByUsernameAsc().stream()
                .map(UserService::toAccount)
                .toList();
    }

    /**
     * Блокирует или разблокирует учётную запись по запросу активного администратора.
     * @param id идентификатор изменяемой учётной записи
     * @param enabled новый статус учётной записи
     * @param actor логин администратора, который выполняет изменение
     * @throws ResponseStatusException если прав недостаточно, учётная запись не найдена или администратор пытается заблокировать себя
     */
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

    /**
     * Создаёт администратора из конфигурации и сохраняет пароль существующей учётной записи.
     * @param username логин администратора из конфигурации
     * @param password пароль в открытом виде для новой учётной записи
     * @throws RegistrationException если данные новой учётной записи не прошли проверку
     * @throws IllegalStateException если логин принадлежит обычному пользователю
     */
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

    /**
     * Загружает учётные данные и права, необходимые для аутентификации.
     * @param username логин, предоставленный Spring Security
     * @return данные для аутентификации, включая статус учётной записи
     * @throws UsernameNotFoundException если учётная запись не существует
     */
    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        return new AccountPrincipal(user);
    }

    private static Account toAccount(User user) {
        return new Account(user.getId(), user.getUsername(), user.getRole(), user.isEnabled(), user.getCreatedAt());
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

    /**
     * Данные для списка пользователей в панели администратора.
     * @param id идентификатор в базе данных
     * @param username уникальный логин
     * @param role роль учётной записи
     * @param enabled активна ли учётная запись
     * @param createdAt время создания учётной записи
     */
    public record Account(long id, String username, Role role, boolean enabled, Instant createdAt) {
    }

    /** Сообщает об ошибке проверки данных при создании учётной записи. */
    public static class RegistrationException extends RuntimeException {
        private RegistrationException(String message) {
            super(message);
        }
    }

    /** Сообщает, что в базе уже есть учётная запись с таким логином. */
    private static class UsernameTakenException extends RegistrationException {
        private UsernameTakenException() {
            super("Этот логин уже занят.");
        }
    }
}
