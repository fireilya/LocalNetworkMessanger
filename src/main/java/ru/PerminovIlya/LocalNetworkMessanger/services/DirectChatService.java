package ru.PerminovIlya.LocalNetworkMessanger.services;

import jakarta.transaction.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.ChatDeletedDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.RealtimeEvent;
import ru.PerminovIlya.LocalNetworkMessanger.entities.DirectChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.repository.AttachmentRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.ChatBaseRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.DirectChatRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.HiddenMessageRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.MessageRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.UserBlockRepository;

import java.security.InvalidParameterException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class DirectChatService implements IDirectChatService {
    private final DirectChatRepository directChatRepository;
    private final ChatBaseRepository chatBaseRepository;
    private final AttachmentRepository attachmentRepository;
    private final HiddenMessageRepository hiddenMessageRepository;
    private final MessageRepository messageRepository;
    private final UserBlockRepository userBlockRepository;
    private final FileStorageService fileStorageService;
    private final SimpMessagingTemplate messagingTemplate;
    private final Clock clock;

    public DirectChatService(
            DirectChatRepository directChatRepository,
            ChatBaseRepository chatBaseRepository,
            AttachmentRepository attachmentRepository,
            HiddenMessageRepository hiddenMessageRepository,
            MessageRepository messageRepository,
            UserBlockRepository userBlockRepository,
            FileStorageService fileStorageService,
            SimpMessagingTemplate messagingTemplate,
            Clock clock) {
        this.directChatRepository = directChatRepository;
        this.chatBaseRepository = chatBaseRepository;
        this.attachmentRepository = attachmentRepository;
        this.hiddenMessageRepository = hiddenMessageRepository;
        this.messageRepository = messageRepository;
        this.userBlockRepository = userBlockRepository;
        this.fileStorageService = fileStorageService;
        this.messagingTemplate = messagingTemplate;
        this.clock = clock;
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public DirectChat getOrCreateDirectChat(final User first, final User second) {
        if (first.getId().equals(second.getId()))
            throw new InvalidParameterException("You can't create a direct chat with yourself");
        if (userBlockRepository.existsBetween(first.getId(), second.getId()))
            throw new AccessDeniedException("Direct chat is unavailable because one of you blocked the other");

        var existing = directChatRepository.findBetweenUsers(first, second);
        if (existing.isPresent())
            return existing.get();

        var firstIsLower = first.getId().compareTo(second.getId()) <= 0;
        var userA = firstIsLower ? first : second;
        var userB = firstIsLower ? second : first;

        var chat = new DirectChat();
        chat.setTag(generateTag());
        chat.setTitle(userA.getTag() + " & " + userB.getTag());
        chat.setCreatedAt(Instant.now(clock));
        chat.setUserA(userA);
        chat.setUserB(userB);

        try {
            return directChatRepository.save(chat);
        } catch (DataIntegrityViolationException ex) {
            return directChatRepository.findBetweenUsers(first, second).orElseThrow(() -> ex);
        }
    }

    @Override
    public DirectChat getDirectChatByTagForParticipant(final String tag, final User user) {
        var chat = directChatRepository.findByTagWithUsers(tag)
                .orElseThrow(() -> new ResourceNotFoundException("Chat not found"));
        if (!chat.getUserA().getId().equals(user.getId()) && !chat.getUserB().getId().equals(user.getId()))
            throw new AccessDeniedException("You are not a participant of this chat");
        return chat;
    }

    @Override
    public User getCounterpart(final DirectChat chat, final User user) {
        return chat.getUserA().getId().equals(user.getId()) ? chat.getUserB() : chat.getUserA();
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void deleteDirectChat(final User actor, final String chatTag) {
        var chat = getDirectChatByTagForParticipant(chatTag, actor);
        var participants = List.of(chat.getUserA(), chat.getUserB());

        var attachments = attachmentRepository.findAllByMessageChat(chat);
        attachments.forEach(attachment -> {
            fileStorageService.delete(attachment.getPath());
            if (attachment.getThumbnailPath() != null)
                fileStorageService.delete(attachment.getThumbnailPath());
        });
        attachmentRepository.deleteAll(attachments);
        hiddenMessageRepository.deleteByMessageChat(chat);
        messageRepository.deleteByChat(chat);
        directChatRepository.delete(chat);

        participants.forEach(user -> messagingTemplate.convertAndSendToUser(
                user.getLoginEmail(), "/queue/events",
                new RealtimeEvent("CHAT_DELETED", new ChatDeletedDto(chatTag))));
    }

    private String generateTag() {
        String tag;
        do {
            tag = "dm-" + UUID.randomUUID().toString().substring(0, 12);
        } while (chatBaseRepository.existsByTag(tag));
        return tag;
    }
}