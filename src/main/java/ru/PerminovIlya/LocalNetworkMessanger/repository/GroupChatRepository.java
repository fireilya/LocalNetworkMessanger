package ru.PerminovIlya.LocalNetworkMessanger.repository;

import org.springframework.data.repository.CrudRepository;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatVisibility;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GroupChatRepository extends CrudRepository<GroupChat, UUID> {
    Optional<GroupChat> findByTag(String tag);

    Optional<GroupChat> findByInviteLink(String inviteLink);

    List<GroupChat> findByTagContainingIgnoreCase(String tag);

    List<GroupChat> findByTitleContainingIgnoreCase(String title);

    List<GroupChat> findByVisibilityAndTagContainingIgnoreCase(GroupChatVisibility visibility, String tag);
}