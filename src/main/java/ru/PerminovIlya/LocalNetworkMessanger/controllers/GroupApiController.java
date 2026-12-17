package ru.PerminovIlya.LocalNetworkMessanger.controllers;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.GroupMembersDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.GroupSearchResultDto;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatMemberRole;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatVisibility;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.services.ChatAccessService;
import ru.PerminovIlya.LocalNetworkMessanger.services.FileStorageService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IGroupChatService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IGroupSearchService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;

import java.nio.charset.StandardCharsets;
import java.security.InvalidParameterException;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/groups")
public class GroupApiController {
    private final IUserService userService;
    private final IGroupChatService groupChatService;
    private final IGroupSearchService groupSearchService;
    private final ChatAccessService chatAccessService;
    private final FileStorageService fileStorageService;

    public GroupApiController(
            IUserService userService,
            IGroupChatService groupChatService,
            IGroupSearchService groupSearchService,
            ChatAccessService chatAccessService,
            FileStorageService fileStorageService) {
        this.userService = userService;
        this.groupChatService = groupChatService;
        this.groupSearchService = groupSearchService;
        this.chatAccessService = chatAccessService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping("/search")
    public List<GroupSearchResultDto> search(@RequestParam String q, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        return groupSearchService.searchByTag(q, user);
    }

    @GetMapping("/{tag}/members")
    public GroupMembersDto members(@PathVariable String tag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        var chat = groupChatService.getGroupByTag(tag);
        return groupChatService.getMembers(user, chat);
    }

    @PostMapping("/{tag}/leave")
    public void leave(@PathVariable String tag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        groupChatService.leaveGroup(user, groupChatService.getGroupByTag(tag));
    }

    @DeleteMapping("/{tag}")
    public void delete(@PathVariable String tag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        groupChatService.deleteGroup(user, groupChatService.getGroupByTag(tag));
    }

    @PostMapping("/{tag}/members/{userTag}/mute")
    public void mute(
            @PathVariable String tag,
            @PathVariable String userTag,
            @RequestParam(defaultValue = "false") boolean permanent,
            @RequestParam(required = false) Long minutes,
            Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        groupChatService.mute(user, groupChatService.getGroupByTag(tag), userTag, permanent, minutes);
    }

    @PostMapping("/{tag}/members/{userTag}/unmute")
    public void unmute(@PathVariable String tag, @PathVariable String userTag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        groupChatService.unmute(user, groupChatService.getGroupByTag(tag), userTag);
    }

    @PostMapping("/{tag}/members/{userTag}/kick")
    public void kick(@PathVariable String tag, @PathVariable String userTag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        groupChatService.kick(user, groupChatService.getGroupByTag(tag), userTag);
    }

    @PostMapping("/{tag}/members/{userTag}/unban")
    public void unban(@PathVariable String tag, @PathVariable String userTag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        groupChatService.unban(user, groupChatService.getGroupByTag(tag), userTag);
    }

    @PostMapping("/{tag}/members/{userTag}/role")
    public void changeRole(
            @PathVariable String tag,
            @PathVariable String userTag,
            @RequestParam String role,
            Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        var newRole = GroupChatMemberRole.fromStringValue(role);
        if (newRole == null)
            throw new InvalidParameterException("Unknown role");
        groupChatService.changeRole(user, groupChatService.getGroupByTag(tag), userTag, newRole);
    }

    @PostMapping("/{tag}/settings/title")
    public void updateTitle(@PathVariable String tag, @RequestParam String title, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        groupChatService.updateTitle(user, groupChatService.getGroupByTag(tag), title);
    }

    @PostMapping("/{tag}/settings/avatar")
    public void updateAvatar(
            @PathVariable String tag,
            @RequestParam("avatar") MultipartFile avatar,
            Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        groupChatService.updateAvatar(user, groupChatService.getGroupByTag(tag), avatar);
    }

    @PostMapping("/{tag}/settings/welcome")
    public void updateWelcome(
            @PathVariable String tag,
            @RequestParam(required = false) String welcomeMessage,
            Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        groupChatService.updateWelcomeMessage(user, groupChatService.getGroupByTag(tag), welcomeMessage);
    }

    @PostMapping("/{tag}/settings/visibility")
    public void updateVisibility(@PathVariable String tag, @RequestParam String visibility, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        var parsed = GroupChatVisibility.fromStringValue(visibility);
        if (parsed == null)
            throw new InvalidParameterException("Visibility must be OPEN or INVITE_ONLY");
        groupChatService.updateVisibility(user, groupChatService.getGroupByTag(tag), parsed);
    }

    @GetMapping("/{tag}/avatar")
    public ResponseEntity<Resource> avatar(@PathVariable String tag, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        var chat = groupChatService.getGroupByTag(tag);
        chatAccessService.checkReadAccess(chat, user);
        if (chat.getAvatarPath() == null)
            throw new ResourceNotFoundException("This chat has no avatar");
        var resource = fileStorageService.load(chat.getAvatarPath());
        var disposition = ContentDisposition.inline()
                .filename("avatar", StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(fileStorageService.contentTypeOf(chat.getAvatarPath())))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(resource);
    }
}