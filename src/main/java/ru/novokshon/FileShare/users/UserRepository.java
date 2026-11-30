package ru.novokshon.FileShare.users;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByUsernameAndRole(String username, Role role);

    boolean existsByRole(Role role);

    boolean existsByUsernameAndEnabledTrue(String username);

    List<User> findAllByOrderByUsernameAsc();

    @Query("select u.username from User u where u.enabled = true order by u.username")
    List<String> findEnabledUsernames();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id or u.username = :actor order by u.id")
    List<User> lockForStatusChange(long id, String actor);
}
