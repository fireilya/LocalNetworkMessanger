package ru.PerminovIlya.LocalNetworkMessanger.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.PerminovIlya.LocalNetworkMessanger.entities.DirectChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DirectChatRepository extends CrudRepository<DirectChat, UUID> {
    @Query("SELECT dc FROM DirectChat dc " +
            "WHERE (dc.userA = :first AND dc.userB = :second) " +
            "OR (dc.userA = :second AND dc.userB = :first)")
    Optional<DirectChat> findBetweenUsers(@Param("first") User first, @Param("second") User second);

    @Query("SELECT dc FROM DirectChat dc JOIN FETCH dc.userA JOIN FETCH dc.userB WHERE dc.tag = :tag")
    Optional<DirectChat> findByTagWithUsers(@Param("tag") String tag);

    @Query("SELECT dc FROM DirectChat dc JOIN FETCH dc.userA JOIN FETCH dc.userB WHERE dc.userA = :user OR dc.userB = :user")
    List<DirectChat> findAllByUserAOrUserB(@Param("user") User user);

    @Query("SELECT COUNT(dc) > 0 FROM DirectChat dc WHERE dc.id = :chatId AND (dc.userA.id = :userId OR dc.userB.id = :userId)")
    boolean isParticipant(@Param("chatId") UUID chatId, @Param("userId") UUID userId);
}