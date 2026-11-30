package ru.novokshon.FileShare.users;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/** Выполняет поиск учётных записей, формирует список получателей и блокирует записи при изменении статуса. */
public interface UserRepository extends JpaRepository<User, Long> {
    /**
     * Ищет учётную запись по уникальному логину.
     * @param username логин
     * @return найденную учётную запись, если такая есть
     */
    Optional<User> findByUsername(String username);

    /**
     * Проверяет, занят ли логин.
     * @param username логин
     * @return найдена ли хотя бы одна подходящая учётная запись
     */
    boolean existsByUsername(String username);

    /**
     * Проверяет наличие учётной записи с указанными логином и ролью.
     * @param username логин
     * @param role требуемая роль
     * @return соответствует ли учётная запись обоим критериям
     */
    boolean existsByUsernameAndRole(String username, Role role);

    /**
     * Проверяет, есть ли учётная запись с указанной ролью.
     * @param role роль для поиска
     * @return есть ли хотя бы одна учётная запись с этой ролью
     */
    boolean existsByRole(Role role);

    /**
     * Проверяет, существует ли активная учётная запись с указанным идентификатором.
     * @param id идентификатор учётной записи
     * @return найдена ли активная учётная запись
     */
    boolean existsByIdAndEnabledTrue(long id);

    /**
     * Блокирует запись пользователя на время создания файла или персональной ссылки.
     * @param username логин
     * @return найденную учётную запись, если такая есть
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.username = :username")
    Optional<User> findByUsernameForUpdate(String username);

    /** {@return все учётные записи, отсортированные по логину} */
    List<User> findAllByOrderByUsernameAsc();

    /** {@return логины активных пользователей в порядке возрастания} */
    @Query("select u.username from User u where u.enabled = true order by u.username")
    List<String> findEnabledUsernames();

    /**
     * Блокирует записи изменяемого пользователя и действующего администратора в фиксированном порядке.
     * @param id идентификатор изменяемой учётной записи
     * @param actor логин администратора
     * @return найденные учётные записи, отсортированные по идентификатору
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id or u.username = :actor order by u.id")
    List<User> lockForStatusChange(long id, String actor);

    /**
     * Блокирует записи удаляемого пользователя, инициатора операции и всех администраторов.
     * @param id идентификатор удаляемой учётной записи
     * @param actorId идентификатор инициатора
     * @param adminRole роль администраторов, доступ которых нужно сохранить
     * @return найденные записи в порядке идентификаторов
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id in (:id, :actorId) or u.role = :adminRole order by u.id")
    List<User> lockForDeletion(long id, long actorId, Role adminRole);
}
