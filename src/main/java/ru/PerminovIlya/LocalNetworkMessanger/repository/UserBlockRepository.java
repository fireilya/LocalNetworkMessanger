package ru.PerminovIlya.LocalNetworkMessanger.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.PerminovIlya.LocalNetworkMessanger.EmbeddedIDs.UserBlockId;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.entities.UserBlock;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserBlockRepository extends CrudRepository<UserBlock, UserBlockId> {
    boolean existsByBlockerAndBlocked(User blocker, User blocked);

    Optional<UserBlock> findByBlockerAndBlocked(User blocker, User blocked);

    @Query("SELECT COUNT(b) > 0 FROM UserBlock b " +
            "WHERE (b.blocker.id = :first AND b.blocked.id = :second) " +
            "OR (b.blocker.id = :second AND b.blocked.id = :first)")
    boolean existsBetween(@Param("first") UUID first, @Param("second") UUID second);

    @Query("SELECT b FROM UserBlock b JOIN FETCH b.blocked WHERE b.blocker = :blocker")
    List<UserBlock> findAllByBlockerWithBlocked(@Param("blocker") User blocker);
}