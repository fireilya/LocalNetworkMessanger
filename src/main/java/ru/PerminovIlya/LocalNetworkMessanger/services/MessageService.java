package ru.PerminovIlya.LocalNetworkMessanger.services;

import jakarta.transaction.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.MessageDeletedDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.MessageDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.ReadReceiptDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.RealtimeEvent;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.TypingDto;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Attachment;
import ru.PerminovIlya.LocalNetworkMessanger.entities.ChatBase;
import ru.PerminovIlya.LocalNetworkMessanger.entities.DirectChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.HiddenMessage;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Message;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.infrastructure.MessageDtoMapper;
import ru.PerminovIlya.LocalNetworkMessanger.repository.AttachmentRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.ChatBaseRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.DirectChatRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.GroupChatMemberRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.HiddenMessageRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.MessageRepository;

import java.security.InvalidParameterException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class MessageService implements IMessageService {
    private static final int PAGE_SIZE = 50;
    private static final int MAX_CONTENT_LENGTH = 4096;
    private static final int MAX_ATTACHMENTS = 10;

    private final MessageRepository messageRepository;
    private final ChatBaseRepository chatBaseRepository;
    private final DirectChatRepository directChatRepository;
    private final GroupChatMemberRepository groupChatMemberRepository;
    private final HiddenMessageRepository hiddenMessageRepository;
    private final AttachmentRepository attachmentRepository;
    private final ChatAccessService chatAccessService;
    private final ChatListService chatListService;
    private final FileStorageService fileStorageService;
    private final MessageDtoMapper messageDtoMapper;
    private final SimpMessagingTemplate messagingTemplate;
    private final Clock clock;

    public MessageService(
            MessageRepository messageRepository,
            ChatBaseRepository chatBaseRepository,
            DirectChatRepository directChatRepository,
            GroupChatMemberRepository groupChatMemberRepository,
            HiddenMessageRepository hiddenMessageRepository,
            AttachmentRepository attachmentRepository,
            ChatAccessService chatAccessService,
            ChatListService chatListService,
            FileStorageService fileStorageService,
            MessageDtoMapper messageDtoMapper,
            SimpMessagingTemplate messagingTemplate,
            Clock clock) {
        this.messageRepository = messageRepository;
        this.chatBaseRepository = chatBaseRepository;
        this.directChatRepository = directChatRepository;
        this.groupChatMemberRepository = groupChatMemberRepository;
        this.hiddenMessageRepository = hiddenMessageRepository;
        this.attachmentRepository = attachmentRepository;
        this.chatAccessService = chatAccessService;
        this.chatListService = chatListService;
        this.fileStorageService = fileStorageService;
        this.messageDtoMapper = messageDtoMapper;
        this.messagingTemplate = messagingTemplate;
        this.clock = clock;
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public MessageDto sendMessage(
            final User sender,
            final String chatTag,
            final String content,
            final List<MultipartFile> files,
            final UUID replyToId) {
        var chat = resolveChat(chatTag);
        chatAccessService.checkWriteAccess(chat, sender);

        var cleanContent = content == null ? "" : content.strip();
        var hasFiles = files != null && !files.isEmpty();
        if (cleanContent.isEmpty() && !hasFiles)
            throw new InvalidParameterException("Message must contain text or attachments");
        if (cleanContent.length() > MAX_CONTENT_LENGTH)
            throw new InvalidParameterException("Message text exceeds " + MAX_CONTENT_LENGTH + " characters");
        if (hasFiles && files.size() > MAX_ATTACHMENTS)
            throw new InvalidParameterException("Message can't have more than " + MAX_ATTACHMENTS + " attachments");

        var message = new Message();
        message.setChat(chat);
        message.setSender(sender);
        message.setContent(cleanContent);
        message.setSentAt(Instant.now(clock));

        if (replyToId != null) {
            var target = messageRepository.findByIdWithChatAndSender(replyToId)
                    .orElseThrow(() -> new ResourceNotFoundException("Reply target not found"));
            if (!target.getChat().getId().equals(chat.getId()))
                throw new InvalidParameterException("Reply target must be in the same chat");
            if (target.isDeletedForAll())
                throw new InvalidParameterException("Can't reply to a deleted message");
            if (target.isSystemMessage())
                throw new InvalidParameterException("Can't reply to a system message");
            message.setReplyToMessage(target);
        }

        if (hasFiles) {
            var attachments = new ArrayList<Attachment>();
            for (var file : files) {
                var stored = fileStorageService.store(file);
                var attachment = new Attachment();
                attachment.setMessage(message);
                attachment.setName(stored.originalName());
                attachment.setType(stored.type());
                attachment.setContentType(stored.contentType());
                attachment.setDataSizeBytes(stored.sizeBytes());
                attachment.setPath(stored.path());
                attachment.setThumbnailPath(stored.thumbnailPath());
                attachments.add(attachment);
            }
            message.setAttachments(attachments);
        }

        var saved = messageRepository.save(message);
        var dto = messageDtoMapper.toDto(saved);
        broadcast(chat, "MESSAGE", dto);
        return dto;
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public MessageDto editMessage(final User actor, final String chatTag, final UUID messageId, final String content) {
        var message = loadInChat(chatTag, messageId);
        chatAccessService.checkReadAccess(message.getChat(), actor);
        if (!message.getSender().getId().equals(actor.getId()))
            throw new AccessDeniedException("Only the author can edit a message");
        if (message.isDeletedForAll())
            throw new InvalidParameterException("Deleted message can't be edited");
        if (message.isSystemMessage())
            throw new InvalidParameterException("System message can't be edited");

        var cleanContent = content == null ? "" : content.strip();
        var hasAttachments = message.getAttachments() != null && !message.getAttachments().isEmpty();
        if (cleanContent.isEmpty() && !hasAttachments)
            throw new InvalidParameterException("Message must contain text or attachments");
        if (cleanContent.length() > MAX_CONTENT_LENGTH)
            throw new InvalidParameterException("Message text exceeds " + MAX_CONTENT_LENGTH + " characters");

        message.setContent(cleanContent);
        message.setEditedAt(Instant.now(clock));
        var saved = messageRepository.save(message);
        var dto = messageDtoMapper.toDto(saved);
        broadcast(message.getChat(), "MESSAGE_EDITED", dto);
        return dto;
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void deleteForAll(final User actor, final String chatTag, final UUID messageId) {
        var message = loadInChat(chatTag, messageId);
        var chat = message.getChat();
        chatAccessService.checkReadAccess(chat, actor);
        var isAuthor = message.getSender().getId().equals(actor.getId());
        if (!isAuthor && !chatAccessService.isModeratorOrHigher(chat, actor))
            throw new AccessDeniedException("Only the author or a moderator can delete for everyone");
        if (message.isDeletedForAll())
            return;

        var attachments = message.getAttachments();
        if (attachments != null && !attachments.isEmpty()) {
            attachments.forEach(attachment -> {
                fileStorageService.delete(attachment.getPath());
                if (attachment.getThumbnailPath() != null)
                    fileStorageService.delete(attachment.getThumbnailPath());
            });
            attachmentRepository.deleteAll(attachments);
            message.setAttachments(new ArrayList<>());
        }
        message.setContent("");
        message.setDeletedForAll(true);
        message.setDeletedAt(Instant.now(clock));
        messageRepository.save(message);

        var recipients = recipients(chat);
        recipients.forEach(user -> sendEvent(user, "MESSAGE_DELETED", new MessageDeletedDto(messageId, chatTag)));
        recipients.forEach(user -> sendEvent(user, "CHAT_UPDATED", chatListService.getChatListItem(user, chat)));
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void deleteForMe(final User actor, final String chatTag, final UUID messageId) {
        var message = loadInChat(chatTag, messageId);
        chatAccessService.checkReadAccess(message.getChat(), actor);
        if (hiddenMessageRepository.existsByMessageAndUser(message, actor))
            return;
        var hidden = new HiddenMessage();
        hidden.setMessage(message);
        hidden.setUser(actor);
        hiddenMessageRepository.save(hidden);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public MessageDto getMessage(final User user, final String chatTag, final UUID messageId) {
        var message = loadInChat(chatTag, messageId);
        chatAccessService.checkReadAccess(message.getChat(), user);
        if (message.isDeletedForAll() || hiddenMessageRepository.existsByMessageAndUser(message, user))
            throw new ResourceNotFoundException("Message not found");
        return messageDtoMapper.toDto(message);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public List<MessageDto> getHistoryPage(final ChatBase chat, final User user, final Instant before) {
        var page = messageRepository.findVisibleBefore(chat, before, user, PageRequest.of(0, PAGE_SIZE));
        var result = new ArrayList<>(page.stream().map(messageDtoMapper::toDto).toList());
        Collections.reverse(result);
        return result;
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void markRead(final User user, final String chatTag) {
        var chat = resolveChat(chatTag);
        chatAccessService.checkReadAccess(chat, user);
        var now = Instant.now(clock);
        if (chat instanceof DirectChat) {
            var directChat = directChatRepository.findByTagWithUsers(chatTag)
                    .orElseThrow(() -> new ResourceNotFoundException("Chat not found"));
            var isFirst = directChat.getUserA().getId().equals(user.getId());
            if (isFirst)
                directChat.setLastReadAtA(now);
            else
                directChat.setLastReadAtB(now);
            directChatRepository.save(directChat);
            var counterpart = isFirst ? directChat.getUserB() : directChat.getUserA();
            sendEvent(counterpart, "READ", new ReadReceiptDto(chatTag, user.getTag(), now.toString()));
        } else if (chat instanceof GroupChat groupChat) {
            var member = groupChatMemberRepository.findByChatAndUser(groupChat, user)
                    .orElseThrow(() -> new AccessDeniedException("You are not a member of this chat"));
            member.setLastReadAt(now);
            groupChatMemberRepository.save(member);
        }
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void sendTyping(final User user, final String chatTag) {
        var chat = resolveChat(chatTag);
        chatAccessService.checkWriteAccess(chat, user);
        var payload = new TypingDto(chatTag, user.getTag(), user.getName());
        recipients(chat).stream()
                .filter(recipient -> !recipient.getId().equals(user.getId()))
                .forEach(recipient -> sendEvent(recipient, "TYPING", payload));
    }

    private ChatBase resolveChat(String chatTag) {
        return chatBaseRepository.findByTag(chatTag)
                .orElseThrow(() -> new ResourceNotFoundException("Chat not found"));
    }

    private Message loadInChat(String chatTag, UUID messageId) {
        var message = messageRepository.findByIdWithChatAndSender(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found"));
        if (!message.getChat().getTag().equals(chatTag))
            throw new ResourceNotFoundException("Message not found in this chat");
        return message;
    }

    private List<User> recipients(ChatBase chat) {
        if (chat instanceof DirectChat directChat)
            return List.of(directChat.getUserA(), directChat.getUserB());
        if (chat instanceof GroupChat groupChat)
            return groupChatMemberRepository.findAllByChatAndBannedFalse(groupChat).stream()
                    .map(member -> member.getUser())
                    .toList();
        return List.of();
    }

    private void broadcast(ChatBase chat, String type, Object payload) {
        recipients(chat).forEach(user -> sendEvent(user, type, payload));
    }

    private void sendEvent(User user, String type, Object payload) {
        messagingTemplate.convertAndSendToUser(user.getLoginEmail(), "/queue/events", new RealtimeEvent(type, payload));
    }
}