package ru.novokshon.FileShare.files;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Выполняет запросы к метаданным и блокирует записи при работе с содержимым файлов. */
interface StoredFileRepository extends JpaRepository<StoredFile, UUID> {
    /**
     * Возвращает файлы владельца от последних загруженных к первым.
     * @param username логин владельца
     * @return метаданные файлов вместе со сведениями о владельцах
     */
    @EntityGraph(attributePaths = "owner")
    List<StoredFile> findAllByOwnerUsernameOrderByCreatedAtDesc(String username);

    /** {@return все файлы от последних загруженных к первым, со сведениями о владельцах} */
    @EntityGraph(attributePaths = "owner")
    List<StoredFile> findAllByOrderByCreatedAtDesc();

    /**
     * Находит файл и блокирует его запись на время текущей транзакции.
     * @param id UUID файла
     * @return заблокированную запись о файле, если файл найден
     */
    @Query("select f from StoredFile f where f.id = :id")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StoredFile> findForUpdate(UUID id);

    /**
     * Блокирует все файлы владельца на время удаления учётной записи.
     * @param ownerId идентификатор владельца
     * @return файлы владельца в порядке UUID
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from StoredFile f where f.owner.id = :ownerId order by f.id")
    List<StoredFile> findAllOwnedForUpdate(long ownerId);
}
