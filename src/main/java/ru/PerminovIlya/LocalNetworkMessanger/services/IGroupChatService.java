package ru.PerminovIlya.LocalNetworkMessanger.services;

import org.springframework.web.multipart.MultipartFile;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.GroupMembersDto;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChatMember;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatMemberRole;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatVisibility;

public interface IGroupChatService {
    GroupChat createGroup(User creator, String tag, String title, String description,
                          GroupChatVisibility visibility, String welcomeMessage, MultipartFile avatar);

    GroupChat getGroupByTag(String tag);

    GroupChatMember joinGroup(User user, GroupChat chat);

    GroupChat joinByInviteLink(User user, String token);

    void leaveGroup(User user, GroupChat chat);

    void deleteGroup(User actor, GroupChat chat);

    GroupMembersDto getMembers(User requester, GroupChat chat);

    void mute(User actor, GroupChat chat, String targetTag, boolean permanent, Long minutes);

    void unmute(User actor, GroupChat chat, String targetTag);

    void kick(User actor, GroupChat chat, String targetTag);

    void unban(User actor, GroupChat chat, String targetTag);

    void changeRole(User actor, GroupChat chat, String targetTag, GroupChatMemberRole newRole);

    void updateTitle(User actor, GroupChat chat, String title);

    void updateAvatar(User actor, GroupChat chat, MultipartFile avatar);

    void updateWelcomeMessage(User actor, GroupChat chat, String welcomeMessage);

    void updateVisibility(User actor, GroupChat chat, GroupChatVisibility visibility);
}