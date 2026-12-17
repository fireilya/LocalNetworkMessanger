package ru.PerminovIlya.LocalNetworkMessanger.controllers;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.BlockStateDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.MessageDto;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.repository.ChatBaseRepository;
import ru.PerminovIlya.LocalNetworkMessanger.services.ChatAccessService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IDirectChatService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IMessageService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;
import ru.PerminovIlya.LocalNetworkMessanger.services.UserBlockService;

import java.security.InvalidParameterException;
import java.security.Principal;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/chats/{tag}")
public class ChatApiController {
    private final IUserService userService;
    private final IMessageService messageService;
    private final IDirectChatService directChatService;
    private final UserBlockService userBlockService;
    private final ChatAccessService chatAccessService;
    private final ChatBaseRepository chatBaseRepository;
    private final Clock clock;

    public ChatApiController(
            IUserService userService,
            IMessageService messageService,
            IDirectChatService directChatService,
            UserBlockService userBlockService,
            ChatAccessService chatAccessService,
            ChatBaseRepository chatBaseRepository,
            Clock clock) {
        this.userService = userService;
        this.messageService = messageService;
        this.directChatService = directChatService;
        this.userBlockService = userBlockService;
        this.chatAccessService = chatAccessService;
        this.chatBaseRepository = chatBaseRepository;
        this.clock = clock;
    }

    @GetMapping("/messages")
    public List<MessageDto> messages(
            @PathVariable String tag,
            @RequestParam(required = false) String before,
            Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        var chat = chatBaseRepository.findByTag(tag)
                .orElseThrow(() -> new ResourceNotFoundException("Chat not found"));
        chatAccessService.checkReadAccess(chat, user);
        return messageService.getHistoryPage(chat, user, parseBefore(before));
    }

    @GetMapping("/messages/{id}")
    public MessageDto message(@PathVariable String tag, @PathVariable UUID id, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        return messageService.getMessage(user, tag, id);
    }

    @PostMapping("/messages")
    public MessageDto send(
            @PathVariable String tag,
            @RequestParam(required = false) String content,
            @RequestParam(name = "files", required = false) List<MultipartFile> files,
            @RequestParam(required = false) UUID replyToId,
            Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        return messageService.sendMessage(user, tag, content, files, replyToId);
    }

    @PostMapping("/messages/{id}/edit")
    public MessageDto edit(
            @PathVariable String tag,
            @PathVariable UUID id,
            @RequestParam(required = false) String content,
            Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        return messageService.editMessage(user, tag, id, content);
    }

    @PostMapping("/messages/{id}/delete-for-all")
    public void deleteForAll(@PathVariable String tag, @PathVariable UUID id, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        messageService.deleteForAll(user, tag, id);
    }

    @PostMapping("/messages/{id}/delete-for-me")
    public void deleteForMe(@PathVariable String tag, @PathVariable UUID id, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        messageService.deleteForMe(user, tag, id);
    }

    @PostMapping("/read")
    public void markRead(@PathVariable String tag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        messageService.markRead(user, tag);
    }

    @PostMapping("/typing")
    public void typing(@PathVariable String tag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        messageService.sendTyping(user, tag);
    }

    @PostMapping("/block")
    public BlockStateDto block(@PathVariable String tag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        return userBlockService.blockInChat(user, tag);
    }

    @PostMapping("/unblock")
    public BlockStateDto unblock(@PathVariable String tag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        return userBlockService.unblockInChat(user, tag);
    }

    @DeleteMapping
    public void deleteChat(@PathVariable String tag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        directChatService.deleteDirectChat(user, tag);
    }

    private Instant parseBefore(String before) {
        if (before == null || before.isBlank())
            return Instant.now(clock);
        try {
            return Instant.parse(before);
        } catch (DateTimeParseException ex) {
            throw new InvalidParameterException("Invalid cursor format, expected ISO instant");
        }
    }
}