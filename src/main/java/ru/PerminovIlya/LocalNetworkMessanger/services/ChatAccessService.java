package ru.PerminovIlya.LocalNetworkMessanger.services;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import ru.PerminovIlya.LocalNetworkMessanger.entities.ChatBase;
import ru.PerminovIlya.LocalNetworkMessanger.entities.DirectChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatMemberRole;
import ru.PerminovIlya.LocalNetworkMessanger.repository.DirectChatRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.GroupChatMemberRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.UserBlockRepository;

import java.security.InvalidParameterException;
import java.time.Clock;
import java.time.Instant;

@Service
public class ChatAccessService {
    private final DirectChatRepository directChatRepository;
    private final GroupChatMemberRepository groupChatMemberRepository;
    private final UserBlockRepository userBlockRepository;
    private final Clock clock;

    public ChatAccessService(
            DirectChatRepository directChatRepository,
            GroupChatMemberRepository groupChatMemberRepository,
            UserBlockRepository userBlockRepository,
            Clock clock) {
        this.directChatRepository = directChatRepository;
        this.groupChatMemberRepository = groupChatMemberRepository;
        this.userBlockRepository = userBlockRepository;
        this.clock = clock;
    }

    public void checkReadAccess(ChatBase chat, User user) {
        if (chat instanceof DirectChat directChat) {
            if (!directChatRepository.isParticipant(directChat.getId(), user.getId()))
                throw new AccessDeniedException("You are not a participant of this chat");
            return;
        }
        if (chat instanceof GroupChat groupChat) {
            var member = groupChatMemberRepository.findByChatAndUser(groupChat, user)
                    .orElseThrow(() -> new AccessDeniedException("You are not a member of this chat"));
            if (member.isBanned())
                throw new AccessDeniedException("You are banned in this chat");
            return;
        }
        throw new InvalidParameterException("Unknown chat type");
    }

    public void checkWriteAccess(ChatBase chat, User user) {
        checkReadAccess(chat, user);
        if (chat instanceof DirectChat directChat) {
            var counterpart = directChat.getUserA().getId().equals(user.getId())
                    ? directChat.getUserB()
                    : directChat.getUserA();
            if (userBlockRepository.existsByBlockerAndBlocked(user, counterpart))
                throw new AccessDeniedException("You have blocked this user");
            if (userBlockRepository.existsByBlockerAndBlocked(counterpart, user))
                throw new AccessDeniedException("This user has blocked you");
            return;
        }
        if (chat instanceof GroupChat groupChat) {
            var member = groupChatMemberRepository.findByChatAndUser(groupChat, user)
                    .orElseThrow(() -> new AccessDeniedException("You are not a member of this chat"));
            if (member.isMutePermanent()
                    || (member.getMutedUntil() != null && member.getMutedUntil().isAfter(Instant.now(clock))))
                throw new AccessDeniedException("You are muted in this chat");
        }
    }

    public boolean isModeratorOrHigher(ChatBase chat, User user) {
        if (chat instanceof GroupChat groupChat) {
            return groupChatMemberRepository.findByChatAndUser(groupChat, user)
                    .filter(member -> !member.isBanned())
                    .map(member -> member.getRole() == GroupChatMemberRole.MODERATOR
                            || member.getRole() == GroupChatMemberRole.ADMIN
                            || member.getRole() == GroupChatMemberRole.CREATOR)
                    .orElse(false);
        }
        return false;
    }
}