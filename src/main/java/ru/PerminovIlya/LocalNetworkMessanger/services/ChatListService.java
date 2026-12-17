package ru.PerminovIlya.LocalNetworkMessanger.services;

import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.ChatListItemDto;
import ru.PerminovIlya.LocalNetworkMessanger.entities.ChatBase;
import ru.PerminovIlya.LocalNetworkMessanger.entities.DirectChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChatMember;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Message;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.AttachmentType;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.infrastructure.OnlinePresenceRegistry;
import ru.PerminovIlya.LocalNetworkMessanger.repository.DirectChatRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.GroupChatMemberRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.MessageRepository;

import java.security.InvalidParameterException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class ChatListService {
    private static final int PREVIEW_LENGTH = 64;

    private final DirectChatRepository directChatRepository;
    private final GroupChatMemberRepository groupChatMemberRepository;
    private final MessageRepository messageRepository;
    private final OnlinePresenceRegistry presenceRegistry;
    private final DateTimeFormatter timeFormatter;
    private final DateTimeFormatter dateFormatter;
    private final Clock clock;

    public ChatListService(
            DirectChatRepository directChatRepository,
            GroupChatMemberRepository groupChatMemberRepository,
            MessageRepository messageRepository,
            OnlinePresenceRegistry presenceRegistry,
            Clock clock) {
        this.directChatRepository = directChatRepository;
        this.groupChatMemberRepository = groupChatMemberRepository;
        this.messageRepository = messageRepository;
        this.presenceRegistry = presenceRegistry;
        this.clock = clock;
        this.timeFormatter = DateTimeFormatter.ofPattern("HH:mm").withZone(clock.getZone());
        this.dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yy").withZone(clock.getZone());
    }

    @Transactional(rollbackOn = Exception.class)
    public List<ChatListItemDto> getChatList(final User user) {
        var items = new ArrayList<ChatListItemDto>();
        directChatRepository.findAllByUserAOrUserB(user)
                .forEach(directChat -> items.add(buildDirect(user, directChat)));
        groupChatMemberRepository.findAllByUserAndBannedFalseWithChat(user)
                .forEach(member -> items.add(buildGroup(member)));
        items.sort(Comparator.comparing(ChatListItemDto::lastMessageAtIso).reversed());
        return items;
    }

    @Transactional(rollbackOn = Exception.class)
    public ChatListItemDto getChatListItem(final User user, final ChatBase chat) {
        if (chat instanceof DirectChat directChat)
            return buildDirect(user, directChat);
        if (chat instanceof GroupChat groupChat) {
            var member = groupChatMemberRepository.findByChatAndUser(groupChat, user)
                    .orElseThrow(() -> new ResourceNotFoundException("Membership not found"));
            return buildGroup(member);
        }
        throw new InvalidParameterException("Unknown chat type");
    }

    private ChatListItemDto buildDirect(User user, DirectChat directChat) {
        var isFirst = directChat.getUserA().getId().equals(user.getId());
        var counterpart = isFirst ? directChat.getUserB() : directChat.getUserA();
        var myLastRead = isFirst ? directChat.getLastReadAtA() : directChat.getLastReadAtB();
        var since = myLastRead != null ? myLastRead : directChat.getCreatedAt();
        var unread = messageRepository.countByChatAndSentAtAfterAndSenderNotAndDeletedForAllFalse(directChat, since, user);
        var last = messageRepository.findTopByChatAndDeletedForAllFalseOrderBySentAtDesc(directChat).orElse(null);
        return build(
                directChat.getTag(),
                counterpart.getName(),
                false,
                userAvatarUrl(counterpart),
                counterpart.getTag(),
                presenceRegistry.isOnline(counterpart.getLoginEmail()),
                last,
                user,
                unread,
                directChat.getCreatedAt());
    }

    private ChatListItemDto buildGroup(GroupChatMember member) {
        var chat = member.getChat();
        var since = member.getLastReadAt() != null ? member.getLastReadAt() : member.getJoinedAt();
        var unread = messageRepository.countByChatAndSentAtAfterAndSenderNotAndDeletedForAllFalse(chat, since, member.getUser());
        var last = messageRepository.findTopByChatAndDeletedForAllFalseOrderBySentAtDesc(chat).orElse(null);
        return build(
                chat.getTag(),
                chat.getTitle(),
                true,
                chat.getAvatarPath() == null ? null : "/api/groups/" + chat.getTag() + "/avatar",
                null,
                false,
                last,
                member.getUser(),
                unread,
                chat.getCreatedAt());
    }

    private ChatListItemDto build(
            String tag,
            String title,
            boolean group,
            String avatarUrl,
            String counterpartTag,
            boolean online,
            Message last,
            User user,
            long unread,
            Instant createdAt) {
        String preview = null;
        String lastMessageId = null;
        var own = false;
        var at = createdAt;
        if (last != null) {
            preview = previewOf(last);
            lastMessageId = last.getId().toString();
            own = !last.isSystemMessage() && last.getSender().getId().equals(user.getId());
            at = last.getSentAt();
        }
        return new ChatListItemDto(
                tag, title, group, avatarUrl, counterpartTag, online,
                lastMessageId, preview, formatTime(at), at.toString(), own, unread);
    }

    private String userAvatarUrl(User user) {
        return user.getAvatarPath() == null ? null : "/api/users/" + user.getTag() + "/avatar";
    }

    private String previewOf(Message message) {
        if (message.isDeletedForAll())
            return "Удалённое сообщение";
        if (message.getContent() != null && !message.getContent().isBlank()) {
            var content = message.getContent().strip();
            return content.length() <= PREVIEW_LENGTH ? content : content.substring(0, PREVIEW_LENGTH) + "…";
        }
        var attachments = message.getAttachments();
        if (attachments == null || attachments.isEmpty())
            return "Нет сообщений";
        if (attachments.size() == 1) {
            var type = attachments.getFirst().getType();
            if (type == AttachmentType.PHOTO) return "Фотография";
            if (type == AttachmentType.VIDEO) return "Видео";
            if (type == AttachmentType.AUDIO) return "Аудио";
            return "Файл";
        }
        return "Вложения (" + attachments.size() + ")";
    }

    private String formatTime(Instant instant) {
        var zoned = instant.atZone(clock.getZone());
        return zoned.toLocalDate().equals(LocalDate.now(clock))
                ? timeFormatter.format(zoned)
                : dateFormatter.format(zoned);
    }
}