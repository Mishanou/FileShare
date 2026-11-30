package ru.novokshon.FileShare.users;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.novokshon.FileShare.files.FileService;
import ru.novokshon.FileShare.sharing.ShareService;

import java.util.List;

/** Удаляет учётную запись, её файлы и ссылки в одной транзакции. */
@Service
public class AccountDeletionService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final FileService files;
    private final ShareService sharing;

    AccountDeletionService(UserRepository users, PasswordEncoder passwords, FileService files, ShareService sharing) {
        this.users = users;
        this.passwords = passwords;
        this.files = files;
        this.sharing = sharing;
    }

    /**
     * Удаляет собственную учётную запись после подтверждения пароля.
     * @param id идентификатор вошедшего пользователя
     * @param password текущий пароль пользователя
     * @throws DeletionRejectedException если пароль неверен или учётную запись нельзя удалить
     */
    @Transactional
    public void deleteOwn(long id, String password) {
        List<User> locked = users.lockForDeletion(id, id, Role.ADMIN);
        User account = requireEnabledActor(locked, id);
        if (!passwords.matches(password, account.getPasswordHash())) {
            throw new DeletionRejectedException("Пароль введён неверно.");
        }
        delete(account, locked);
    }

    /**
     * Удаляет другую учётную запись по запросу активного администратора.
     * @param id идентификатор удаляемой учётной записи
     * @param actorId идентификатор вошедшего администратора
     * @throws DeletionRejectedException если администратор выбрал собственную учётную запись
     */
    @Transactional
    public void deleteByAdmin(long id, long actorId) {
        List<User> locked = users.lockForDeletion(id, actorId, Role.ADMIN);
        if (requireEnabledActor(locked, actorId).getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (id == actorId) {
            throw new DeletionRejectedException("Свою учётную запись можно удалить в разделе «Аккаунт».");
        }
        User account = locked.stream().filter(user -> user.getId() == id).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        delete(account, locked);
    }

    private User requireEnabledActor(List<User> locked, long id) {
        return locked.stream().filter(user -> user.getId() == id && user.isEnabled()).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    private void delete(User account, List<User> locked) {
        long id = account.getId();
        if (account.getRole() == Role.ADMIN && locked.stream().noneMatch(user ->
                user.getId() != id && user.getRole() == Role.ADMIN && user.isEnabled())) {
            throw new DeletionRejectedException("Нельзя удалить последнего активного администратора.");
        }
        files.deleteAllOwned(id);
        sharing.deletePersonalLinksForRecipient(id);
        users.delete(account);
    }

    /** Сообщает, почему подтверждённое удаление не может быть выполнено. */
    public static class DeletionRejectedException extends RuntimeException {
        private DeletionRejectedException(String message) {
            super(message);
        }
    }
}
