package ru.PerminovIlya.LocalNetworkMessanger.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.PerminovIlya.LocalNetworkMessanger.EmbeddedIDs.GroupChatMemberId;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChatMember;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;

import java.util.List;
import java.util.Optional;

public interface GroupChatMemberRepository extends CrudRepository<GroupChatMember, GroupChatMemberId> {
    List<GroupChatMember> findAllByUserAndBannedFalse(User user);

    @Query("SELECT m FROM GroupChatMember m JOIN FETCH m.chat WHERE m.user = :user AND m.banned = false")
    List<GroupChatMember> findAllByUserAndBannedFalseWithChat(@Param("user") User user);

    List<GroupChatMember> findAllByChatAndBannedFalse(GroupChat chat);

    @Query("SELECT m FROM GroupChatMember m JOIN FETCH m.user WHERE m.chat = :chat")
    List<GroupChatMember> findAllByChatWithUser(@Param("chat") GroupChat chat);

    Optional<GroupChatMember> findByChatAndUser(GroupChat chat, User user);

    boolean existsByChatAndUser(GroupChat chat, User user);

    long countByChatAndBannedFalse(GroupChat chat);

    void deleteByChat(GroupChat chat);
}