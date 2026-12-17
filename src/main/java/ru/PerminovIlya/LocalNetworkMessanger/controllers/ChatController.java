package ru.PerminovIlya.LocalNetworkMessanger.controllers;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.PerminovIlya.LocalNetworkMessanger.entities.DirectChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatMemberRole;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.UserRole;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.infrastructure.OnlinePresenceRegistry;
import ru.PerminovIlya.LocalNetworkMessanger.repository.ChatBaseRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.GroupChatMemberRepository;
import ru.PerminovIlya.LocalNetworkMessanger.services.ChatAccessService;
import ru.PerminovIlya.LocalNetworkMessanger.services.ChatListService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IDirectChatService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IMessageService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;
import ru.PerminovIlya.LocalNetworkMessanger.services.UserBlockService;

import java.security.InvalidParameterException;
import java.security.Principal;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Controller
public class ChatController {
    private final IUserService userService;
    private final IDirectChatService directChatService;
    private final IMessageService messageService;
    private final ChatAccessService chatAccessService;
    private final ChatListService chatListService;
    private final UserBlockService userBlockService;
    private final ChatBaseRepository chatBaseRepository;
    private final GroupChatMemberRepository groupChatMemberRepository;
    private final OnlinePresenceRegistry presenceRegistry;
    private final DateTimeFormatter muteLabelFormatter;
    private final Clock clock;

    public ChatController(
            IUserService userService,
            IDirectChatService directChatService,
            IMessageService messageService,
            ChatAccessService chatAccessService,
            ChatListService chatListService,
            UserBlockService userBlockService,
            ChatBaseRepository chatBaseRepository,
            GroupChatMemberRepository groupChatMemberRepository,
            OnlinePresenceRegistry presenceRegistry,
            Clock clock) {
        this.userService = userService;
        this.directChatService = directChatService;
        this.messageService = messageService;
        this.chatAccessService = chatAccessService;
        this.chatListService = chatListService;
        this.userBlockService = userBlockService;
        this.chatBaseRepository = chatBaseRepository;
        this.groupChatMemberRepository = groupChatMemberRepository;
        this.presenceRegistry = presenceRegistry;
        this.clock = clock;
        this.muteLabelFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm")
                .withLocale(Locale.forLanguageTag("ru"))
                .withZone(clock.getZone());
    }

    @GetMapping("/chats/{tag}")
    public String chatPage(@PathVariable String tag, Principal principal, Model model) {
        var user = userService.getUserByLogin(principal.getName());
        var chat = chatBaseRepository.findByTag(tag)
                .orElseThrow(() -> new ResourceNotFoundException("Chat not found"));

        String chatTitle;
        String chatSubtitle;
        boolean isGroup = false;
        String myRole = null;
        boolean canManage = false;
        boolean isCreator = false;
        boolean canDeleteAnyMessage = false;
        String welcomeMessage = null;
        String inviteUrl = null;
        String chatAvatarUrl = null;
        long membersCount = 0;
        String visibility = null;
        String description = null;
        String counterpartTag = null;
        String counterpartLastReadAt = null;
        boolean counterpartOnline = false;
        boolean blockedByMe = false;
        boolean blockedMe = false;
        boolean muted = false;
        boolean mutePermanent = false;
        String mutedUntilLabel = null;

        if (chat instanceof DirectChat) {
            var directChat = directChatService.getDirectChatByTagForParticipant(tag, user);
            var counterpart = directChatService.getCounterpart(directChat, user);
            chatTitle = counterpart.getName();
            chatSubtitle = "@" + counterpart.getTag();
            counterpartTag = counterpart.getTag();
            counterpartOnline = presenceRegistry.isOnline(counterpart.getLoginEmail());
            chatAvatarUrl = counterpart.getAvatarPath() == null ? null : "/api/users/" + counterpart.getTag() + "/avatar";
            var blockState = userBlockService.stateFor(directChat, user);
            blockedByMe = blockState.blockedByMe();
            blockedMe = blockState.blockedMe();
            var counterpartLastRead = directChat.getUserA().getId().equals(counterpart.getId())
                    ? directChat.getLastReadAtA()
                    : directChat.getLastReadAtB();
            counterpartLastReadAt = counterpartLastRead == null ? null : counterpartLastRead.toString();
        } else if (chat instanceof GroupChat groupChat) {
            chatAccessService.checkReadAccess(chat, user);
            var member = groupChatMemberRepository.findByChatAndUser(groupChat, user)
                    .orElseThrow(() -> new ResourceNotFoundException("Membership not found"));
            isGroup = true;
            myRole = member.getRole().getStringValue();
            canManage = member.getRole() == GroupChatMemberRole.ADMIN || member.getRole() == GroupChatMemberRole.CREATOR;
            isCreator = member.getRole() == GroupChatMemberRole.CREATOR;
            canDeleteAnyMessage = member.getRole() != GroupChatMemberRole.MEMBER;
            welcomeMessage = groupChat.getWelcomeMessage();
            description = groupChat.getDescription();
            visibility = groupChat.getVisibility().getStringValue();
            membersCount = groupChatMemberRepository.countByChatAndBannedFalse(groupChat);
            inviteUrl = ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/chats/join/")
                    .path(groupChat.getInviteLink())
                    .toUriString();
            chatAvatarUrl = groupChat.getAvatarPath() == null ? null : "/api/groups/" + groupChat.getTag() + "/avatar";
            chatTitle = groupChat.getTitle();
            chatSubtitle = "@" + groupChat.getTag();
            mutePermanent = member.isMutePermanent();
            var mutedUntil = member.getMutedUntil();
            muted = mutePermanent || (mutedUntil != null && mutedUntil.isAfter(Instant.now(clock)));
            mutedUntilLabel = mutedUntil == null ? null : muteLabelFormatter.format(mutedUntil);
        } else {
            throw new ResourceNotFoundException("Unknown chat type");
        }

        messageService.markRead(user, tag);

        model.addAttribute("chats", chatListService.getChatList(user));
        model.addAttribute("chatTag", chat.getTag());
        model.addAttribute("chatTitle", chatTitle);
        model.addAttribute("chatSubtitle", chatSubtitle);
        model.addAttribute("chatType", chat.getType().getUserFriendlyName());
        model.addAttribute("currentUserTag", user.getTag());
        model.addAttribute("currentUserName", user.getName());
        model.addAttribute("isAdmin", user.getRole() == UserRole.ADMIN);
        model.addAttribute("isGroup", isGroup);
        model.addAttribute("myRole", myRole);
        model.addAttribute("canManage", canManage);
        model.addAttribute("isCreator", isCreator);
        model.addAttribute("canDeleteAnyMessage", canDeleteAnyMessage);
        model.addAttribute("welcomeMessage", welcomeMessage);
        model.addAttribute("inviteUrl", inviteUrl);
        model.addAttribute("chatAvatarUrl", chatAvatarUrl);
        model.addAttribute("membersCount", membersCount);
        model.addAttribute("visibility", visibility);
        model.addAttribute("description", description);
        model.addAttribute("counterpartTag", counterpartTag);
        model.addAttribute("counterpartLastReadAt", counterpartLastReadAt);
        model.addAttribute("counterpartOnline", counterpartOnline);
        model.addAttribute("blockedByMe", blockedByMe);
        model.addAttribute("blockedMe", blockedMe);
        model.addAttribute("muted", muted);
        model.addAttribute("mutePermanent", mutePermanent);
        model.addAttribute("mutedUntilLabel", mutedUntilLabel);
        model.addAttribute("messages", messageService.getHistoryPage(chat, user, Instant.now(clock)));
        return "chat";
    }

    @PostMapping("/chats/direct")
    public String createDirectChat(
            @RequestParam String tag,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        var user = userService.getUserByLogin(principal.getName());
        try {
            var target = userService.getUserByTag(tag);
            var chat = directChatService.getOrCreateDirectChat(user, target);
            return "redirect:/chats/" + chat.getTag();
        } catch (InvalidParameterException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/search";
        }
    }
}