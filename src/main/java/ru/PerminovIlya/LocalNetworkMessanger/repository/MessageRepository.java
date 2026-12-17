package ru.PerminovIlya.LocalNetworkMessanger.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.PerminovIlya.LocalNetworkMessanger.entities.ChatBase;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Message;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageRepository extends CrudRepository<Message, UUID> {
    @Query("SELECT m FROM Message m " +
            "WHERE m.chat = :chat AND m.sentAt < :before AND m.deletedForAll = false " +
            "AND NOT EXISTS (SELECT h.id FROM HiddenMessage h WHERE h.message = m AND h.user = :user) " +
            "ORDER BY m.sentAt DESC")
    List<Message> findVisibleBefore(
            @Param("chat") ChatBase chat,
            @Param("before") Instant before,
            @Param("user") User user,
            Pageable pageable);

    @Query("SELECT m FROM Message m JOIN FETCH m.chat JOIN FETCH m.sender WHERE m.id = :id")
    Optional<Message> findByIdWithChatAndSender(@Param("id") UUID id);

    Optional<Message> findTopByChatAndDeletedForAllFalseOrderBySentAtDesc(ChatBase chat);

    long countByChatAndSentAtAfterAndSenderNotAndDeletedForAllFalse(ChatBase chat, Instant sentAt, User sender);

    long countBySender(User sender);

    void deleteByChat(ChatBase chat);
}