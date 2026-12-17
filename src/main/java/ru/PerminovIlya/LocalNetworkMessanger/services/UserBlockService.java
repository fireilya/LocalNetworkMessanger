package ru.PerminovIlya.LocalNetworkMessanger.services;

import jakarta.transaction.Transactional;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.BlockStateDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.RealtimeEvent;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.UserBlockDto;
import ru.PerminovIlya.LocalNetworkMessanger.entities.DirectChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.entities.UserBlock;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.repository.DirectChatRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.UserBlockRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.UserRepository;

import java.security.InvalidParameterException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class UserBlockService {
    private final UserBlockRepository userBlockRepository;
    private final UserRepository userRepository;
    private final DirectChatRepository directChatRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final Clock clock;

    public UserBlockService(
            UserBlockRepository userBlockRepository,
            UserRepository userRepository,
            DirectChatRepository directChatRepository,
            SimpMessagingTemplate messagingTemplate,
            Clock clock) {
        this.userBlockRepository = userBlockRepository;
        this.userRepository = userRepository;
        this.directChatRepository = directChatRepository;
        this.messagingTemplate = messagingTemplate;
        this.clock = clock;
    }

    @Transactional(rollbackOn = Exception.class)
    public void block(final User blocker, final User blocked) {
        if (blocker.getId().equals(blocked.getId()))
            throw new InvalidParameterException("You can't block yourself");
        if (userBlockRepository.existsByBlockerAndBlocked(blocker, blocked))
            return;
        var block = new UserBlock();
        block.setBlocker(blocker);
        block.setBlocked(blocked);
        block.setBlockedAt(Instant.now(clock));
        userBlockRepository.save(block);
    }

    @Transactional(rollbackOn = Exception.class)
    public void unblock(final User blocker, final User blocked) {
        userBlockRepository.findByBlockerAndBlocked(blocker, blocked)
                .ifPresent(userBlockRepository::delete);
    }

    @Transactional(rollbackOn = Exception.class)
    public BlockStateDto blockInChat(final User user, final String chatTag) {
        var chat = requireDirectChat(chatTag, user);
        var counterpart = counterpart(chat, user);
        block(user, counterpart);
        broadcastState(chat, user, counterpart);
        return stateFor(chat, user);
    }

    @Transactional(rollbackOn = Exception.class)
    public BlockStateDto unblockInChat(final User user, final String chatTag) {
        var chat = requireDirectChat(chatTag, user);
        var counterpart = counterpart(chat, user);
        unblock(user, counterpart);
        broadcastState(chat, user, counterpart);
        return stateFor(chat, user);
    }

    @Transactional(rollbackOn = Exception.class)
    public void unblockByTag(final User blocker, final String tag) {
        var blocked = userRepository.findByTag(tag)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        unblock(blocker, blocked);
        directChatRepository.findBetweenUsers(blocker, blocked)
                .ifPresent(chat -> broadcastState(chat, blocker, blocked));
    }

    @Transactional(rollbackOn = Exception.class)
    public List<UserBlockDto> getBlacklist(final User user) {
        return userBlockRepository.findAllByBlockerWithBlocked(user).stream()
                .map(block -> new UserBlockDto(block.getBlocked().getTag(), block.getBlocked().getName()))
                .toList();
    }

    public BlockStateDto stateFor(final DirectChat chat, final User user) {
        var counterpart = counterpart(chat, user);
        return new BlockStateDto(
                chat.getTag(),
                userBlockRepository.existsByBlockerAndBlocked(user, counterpart),
                userBlockRepository.existsByBlockerAndBlocked(counterpart, user));
    }

    private DirectChat requireDirectChat(String chatTag, User user) {
        var chat = directChatRepository.findByTagWithUsers(chatTag)
                .orElseThrow(() -> new ResourceNotFoundException("Chat not found"));
        if (!chat.getUserA().getId().equals(user.getId()) && !chat.getUserB().getId().equals(user.getId()))
            throw new AccessDeniedException("You are not a participant of this chat");
        return chat;
    }

    private User counterpart(DirectChat chat, User user) {
        return chat.getUserA().getId().equals(user.getId()) ? chat.getUserB() : chat.getUserA();
    }

    private void broadcastState(DirectChat chat, User first, User second) {
        send(first, stateFor(chat, first));
        send(second, stateFor(chat, second));
    }

    private void send(User user, BlockStateDto payload) {
        messagingTemplate.convertAndSendToUser(user.getLoginEmail(), "/queue/events",
                new RealtimeEvent("BLOCK_STATE", payload));
    }
}