package ru.PerminovIlya.LocalNetworkMessanger.services;

import jakarta.transaction.Transactional;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.ChatDeletedDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.GroupMemberDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.GroupMembersDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.MuteStateDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.RealtimeEvent;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChatMember;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Message;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatMemberRole;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatVisibility;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.infrastructure.MessageDtoMapper;
import ru.PerminovIlya.LocalNetworkMessanger.repository.AttachmentRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.ChatBaseRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.GroupChatMemberRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.GroupChatRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.HiddenMessageRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.MessageRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.UserRepository;

import java.security.InvalidParameterException;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class GroupChatService implements IGroupChatService {
    private static final Pattern TAG_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{3,50}$");
    private static final long MAX_AVATAR_SIZE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_MUTE_MINUTES = 525_600;

    private final GroupChatRepository groupChatRepository;
    private final GroupChatMemberRepository groupChatMemberRepository;
    private final ChatBaseRepository chatBaseRepository;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final AttachmentRepository attachmentRepository;
    private final HiddenMessageRepository hiddenMessageRepository;
    private final FileStorageService fileStorageService;
    private final MessageDtoMapper messageDtoMapper;
    private final SimpMessagingTemplate messagingTemplate;
    private final DateTimeFormatter muteLabelFormatter;
    private final Clock clock;

    public GroupChatService(
            GroupChatRepository groupChatRepository,
            GroupChatMemberRepository groupChatMemberRepository,
            ChatBaseRepository chatBaseRepository,
            UserRepository userRepository,
            MessageRepository messageRepository,
            AttachmentRepository attachmentRepository,
            HiddenMessageRepository hiddenMessageRepository,
            FileStorageService fileStorageService,
            MessageDtoMapper messageDtoMapper,
            SimpMessagingTemplate messagingTemplate,
            Clock clock) {
        this.groupChatRepository = groupChatRepository;
        this.groupChatMemberRepository = groupChatMemberRepository;
        this.chatBaseRepository = chatBaseRepository;
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
        this.attachmentRepository = attachmentRepository;
        this.hiddenMessageRepository = hiddenMessageRepository;
        this.fileStorageService = fileStorageService;
        this.messageDtoMapper = messageDtoMapper;
        this.messagingTemplate = messagingTemplate;
        this.clock = clock;
        this.muteLabelFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm")
                .withLocale(Locale.forLanguageTag("ru"))
                .withZone(clock.getZone());
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public GroupChat createGroup(
            final User creator,
            final String tag,
            final String title,
            final String description,
            final GroupChatVisibility visibility,
            final String welcomeMessage,
            final MultipartFile avatar) {
        if (tag == null || !TAG_PATTERN.matcher(tag).matches())
            throw new InvalidParameterException("Tag must be 3-50 characters: latin letters, digits, '.', '_' or '-'");
        if (title == null || title.isBlank())
            throw new InvalidParameterException("Title must not be empty");
        if (visibility == null)
            throw new InvalidParameterException("Visibility must be specified");
        if (chatBaseRepository.existsByTag(tag))
            throw new InvalidParameterException("Chat with this tag already exists");

        var chat = new GroupChat();
        chat.setTag(tag);
        chat.setTitle(title.strip());
        chat.setDescription(description == null || description.isBlank() ? null : description.strip());
        chat.setVisibility(visibility);
        chat.setWelcomeMessage(welcomeMessage == null || welcomeMessage.isBlank() ? null : welcomeMessage.strip());
        chat.setInviteLink(UUID.randomUUID().toString());
        chat.setCreatedAt(Instant.now(clock));
        chat.setCreatedBy(creator);
        if (avatar != null && !avatar.isEmpty())
            chat.setAvatarPath(storeAvatar(avatar));
        var saved = groupChatRepository.save(chat);

        var member = new GroupChatMember();
        member.setChat(saved);
        member.setUser(creator);
        member.setRole(GroupChatMemberRole.CREATOR);
        member.setJoinedAt(Instant.now(clock));
        groupChatMemberRepository.save(member);
        return saved;
    }

    @Override
    public GroupChat getGroupByTag(final String tag) {
        return groupChatRepository.findByTag(tag)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found"));
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public GroupChatMember joinGroup(final User user, final GroupChat chat) {
        var existing = groupChatMemberRepository.findByChatAndUser(chat, user).orElse(null);
        if (existing != null) {
            if (existing.isBanned())
                throw new AccessDeniedException("You are banned in this chat and can't rejoin");
            return existing;
        }
        var member = new GroupChatMember();
        member.setChat(chat);
        member.setUser(user);
        member.setRole(GroupChatMemberRole.MEMBER);
        member.setJoinedAt(Instant.now(clock));
        var saved = groupChatMemberRepository.save(member);
        announceSystemMessage(chat, user, user.getName() + " теперь с нами!");
        return saved;
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public GroupChat joinByInviteLink(final User user, final String token) {
        var chat = groupChatRepository.findByInviteLink(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invite link is not valid"));
        joinGroup(user, chat);
        return chat;
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void leaveGroup(final User user, final GroupChat chat) {
        var member = requireMember(chat, user);
        if (member.getRole() == GroupChatMemberRole.CREATOR)
            throw new InvalidParameterException("Creator can't leave the chat, only delete it");
        groupChatMemberRepository.delete(member);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void deleteGroup(final User actor, final GroupChat chat) {
        var member = requireMember(chat, actor);
        if (member.getRole() != GroupChatMemberRole.CREATOR)
            throw new AccessDeniedException("Only creator can delete the chat");

        var recipients = groupChatMemberRepository.findAllByChatAndBannedFalse(chat).stream()
                .map(GroupChatMember::getUser)
                .toList();

        var attachments = attachmentRepository.findAllByMessageChat(chat);
        attachments.forEach(attachment -> {
            fileStorageService.delete(attachment.getPath());
            if (attachment.getThumbnailPath() != null)
                fileStorageService.delete(attachment.getThumbnailPath());
        });
        attachmentRepository.deleteAll(attachments);
        hiddenMessageRepository.deleteByMessageChat(chat);
        messageRepository.deleteByChat(chat);
        groupChatMemberRepository.deleteByChat(chat);
        if (chat.getAvatarPath() != null)
            fileStorageService.delete(chat.getAvatarPath());
        groupChatRepository.delete(chat);

        recipients.forEach(user -> messagingTemplate.convertAndSendToUser(
                user.getLoginEmail(), "/queue/events",
                new RealtimeEvent("CHAT_DELETED", new ChatDeletedDto(chat.getTag()))));
    }

    @Override
    public GroupMembersDto getMembers(final User requester, final GroupChat chat) {
        var myMember = requireMember(chat, requester);
        var all = groupChatMemberRepository.findAllByChatWithUser(chat);
        var active = all.stream().filter(member -> !member.isBanned()).map(this::toDto).toList();
        var banned = all.stream().filter(GroupChatMember::isBanned).map(this::toDto).toList();
        return new GroupMembersDto(active, banned, myMember.getRole().getStringValue());
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void mute(final User actor, final GroupChat chat, final String targetTag, final boolean permanent, final Long minutes) {
        var actorMember = requireMember(chat, actor);
        var target = requireTarget(chat, targetTag);
        requireLowerRole(actorMember, target);
        if (permanent) {
            target.setMutePermanent(true);
            target.setMutedUntil(null);
        } else {
            if (minutes == null || minutes < 1 || minutes > MAX_MUTE_MINUTES)
                throw new InvalidParameterException("Mute duration must be between 1 minute and 1 year");
            target.setMutePermanent(false);
            target.setMutedUntil(Instant.now(clock).plusSeconds(minutes * 60));
        }
        groupChatMemberRepository.save(target);
        sendMuteState(target);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void unmute(final User actor, final GroupChat chat, final String targetTag) {
        var actorMember = requireMember(chat, actor);
        var target = requireTarget(chat, targetTag);
        requireLowerRole(actorMember, target);
        target.setMutePermanent(false);
        target.setMutedUntil(null);
        groupChatMemberRepository.save(target);
        sendMuteState(target);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void kick(final User actor, final GroupChat chat, final String targetTag) {
        var actorMember = requireMember(chat, actor);
        var target = requireTarget(chat, targetTag);
        requireLowerRole(actorMember, target);
        target.setBanned(true);
        target.setRole(GroupChatMemberRole.MEMBER);
        target.setMutePermanent(false);
        target.setMutedUntil(null);
        groupChatMemberRepository.save(target);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void unban(final User actor, final GroupChat chat, final String targetTag) {
        var actorMember = requireMember(chat, actor);
        if (rank(actorMember.getRole()) < rank(GroupChatMemberRole.ADMIN))
            throw new AccessDeniedException("Only admin or creator can return banned members");
        var target = requireTarget(chat, targetTag);
        if (!target.isBanned())
            throw new InvalidParameterException("This member is not banned");
        target.setBanned(false);
        target.setRole(GroupChatMemberRole.MEMBER);
        target.setJoinedAt(Instant.now(clock));
        target.setLastReadAt(null);
        groupChatMemberRepository.save(target);
        announceSystemMessage(chat, target.getUser(), target.getUser().getName() + " снова с нами!");
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void changeRole(final User actor, final GroupChat chat, final String targetTag, final GroupChatMemberRole newRole) {
        var actorMember = requireMember(chat, actor);
        var target = requireTarget(chat, targetTag);
        if (target.getUser().getId().equals(actor.getId()))
            throw new InvalidParameterException("You can't change your own role");
        if (newRole == null || newRole == GroupChatMemberRole.CREATOR)
            throw new InvalidParameterException("Role must be MEMBER, MODERATOR or ADMIN");
        if (rank(actorMember.getRole()) < rank(GroupChatMemberRole.ADMIN))
            throw new AccessDeniedException("Only admin or creator can manage roles");
        requireLowerRole(actorMember, target);
        if (rank(newRole) >= rank(actorMember.getRole()))
            throw new AccessDeniedException("You can't assign a role equal to or higher than your own");
        target.setRole(newRole);
        groupChatMemberRepository.save(target);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void updateTitle(final User actor, final GroupChat chat, final String title) {
        requireRole(chat, actor, GroupChatMemberRole.ADMIN);
        if (title == null || title.isBlank())
            throw new InvalidParameterException("Title must not be empty");
        chat.setTitle(title.strip());
        groupChatRepository.save(chat);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void updateAvatar(final User actor, final GroupChat chat, final MultipartFile avatar) {
        requireRole(chat, actor, GroupChatMemberRole.ADMIN);
        if (avatar == null || avatar.isEmpty())
            throw new InvalidParameterException("Avatar file must not be empty");
        var oldPath = chat.getAvatarPath();
        chat.setAvatarPath(storeAvatar(avatar));
        groupChatRepository.save(chat);
        if (oldPath != null)
            fileStorageService.delete(oldPath);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void updateWelcomeMessage(final User actor, final GroupChat chat, final String welcomeMessage) {
        requireRole(chat, actor, GroupChatMemberRole.CREATOR);
        chat.setWelcomeMessage(welcomeMessage == null || welcomeMessage.isBlank() ? null : welcomeMessage.strip());
        groupChatRepository.save(chat);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void updateVisibility(final User actor, final GroupChat chat, final GroupChatVisibility visibility) {
        requireRole(chat, actor, GroupChatMemberRole.CREATOR);
        if (visibility == null)
            throw new InvalidParameterException("Visibility must be specified");
        chat.setVisibility(visibility);
        groupChatRepository.save(chat);
    }

    private void announceSystemMessage(GroupChat chat, User author, String text) {
        var message = new Message();
        message.setChat(chat);
        message.setSender(author);
        message.setContent(text);
        message.setSentAt(Instant.now(clock));
        message.setSystemMessage(true);
        var dto = messageDtoMapper.toDto(messageRepository.save(message));
        groupChatMemberRepository.findAllByChatAndBannedFalse(chat).forEach(member ->
                messagingTemplate.convertAndSendToUser(member.getUser().getLoginEmail(), "/queue/events",
                        new RealtimeEvent("MESSAGE", dto)));
    }

    private void sendMuteState(GroupChatMember member) {
        messagingTemplate.convertAndSendToUser(member.getUser().getLoginEmail(), "/queue/events",
                new RealtimeEvent("MUTE_STATE", muteStateFor(member)));
    }

    private MuteStateDto muteStateFor(GroupChatMember member) {
        var mutedUntil = member.getMutedUntil();
        var muted = member.isMutePermanent()
                || (mutedUntil != null && mutedUntil.isAfter(Instant.now(clock)));
        return new MuteStateDto(
                member.getChat().getTag(),
                muted,
                member.isMutePermanent(),
                mutedUntil == null ? null : mutedUntil.toString(),
                mutedUntil == null ? null : muteLabelFormatter.format(mutedUntil));
    }

    private String storeAvatar(MultipartFile avatar) {
        if (avatar.getSize() > MAX_AVATAR_SIZE_BYTES)
            throw new InvalidParameterException("Avatar exceeds the 5 MB limit");
        var contentType = avatar.getContentType();
        if (contentType == null || !contentType.startsWith("image/"))
            throw new InvalidParameterException("Avatar must be an image");
        return fileStorageService.store(avatar).path();
    }

    private GroupChatMember requireMember(GroupChat chat, User user) {
        return groupChatMemberRepository.findByChatAndUser(chat, user)
                .filter(member -> !member.isBanned())
                .orElseThrow(() -> new AccessDeniedException("You are not a member of this chat"));
    }

    private GroupChatMember requireTarget(GroupChat chat, String targetTag) {
        var targetUser = userRepository.findByTag(targetTag)
                .orElseThrow(() -> new ResourceNotFoundException("Target user not found"));
        return groupChatMemberRepository.findByChatAndUser(chat, targetUser)
                .orElseThrow(() -> new ResourceNotFoundException("Target user is not a member of this chat"));
    }

    private void requireLowerRole(GroupChatMember actor, GroupChatMember target) {
        if (target.getUser().getId().equals(actor.getUser().getId()))
            throw new InvalidParameterException("You can't perform this action on yourself");
        if (rank(actor.getRole()) < rank(GroupChatMemberRole.MODERATOR))
            throw new AccessDeniedException("Only moderator or higher can perform this action");
        if (rank(target.getRole()) >= rank(actor.getRole()))
            throw new AccessDeniedException("You can only act on members with a lower role");
    }

    private void requireRole(GroupChat chat, User user, GroupChatMemberRole minimum) {
        var member = requireMember(chat, user);
        if (rank(member.getRole()) < rank(minimum))
            throw new AccessDeniedException("Your role is too low for this action");
    }

    private GroupMemberDto toDto(GroupChatMember member) {
        var muted = member.isMutePermanent()
                || (member.getMutedUntil() != null && member.getMutedUntil().isAfter(Instant.now(clock)));
        return new GroupMemberDto(
                member.getUser().getTag(),
                member.getUser().getName(),
                member.getRole().getStringValue(),
                member.getRole().getHumanFriendlyName(),
                member.isBanned(),
                muted,
                member.isMutePermanent(),
                member.getMutedUntil() == null ? null : member.getMutedUntil().toString(),
                member.getJoinedAt().toString());
    }

    private static int rank(GroupChatMemberRole role) {
        return switch (role) {
            case MEMBER -> 0;
            case MODERATOR -> 1;
            case ADMIN -> 2;
            case CREATOR -> 3;
        };
    }
}