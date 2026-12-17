package ru.PerminovIlya.LocalNetworkMessanger.controllers;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatVisibility;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.UserRole;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.services.IGroupChatService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IGroupSearchService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;

import java.security.InvalidParameterException;
import java.security.Principal;
import java.util.List;

@Controller
public class GroupsController {
    private final IUserService userService;
    private final IGroupChatService groupChatService;
    private final IGroupSearchService groupSearchService;

    public GroupsController(
            IUserService userService,
            IGroupChatService groupChatService,
            IGroupSearchService groupSearchService) {
        this.userService = userService;
        this.groupChatService = groupChatService;
        this.groupSearchService = groupSearchService;
    }

    @GetMapping("/groups")
    public String groupsPage(
            @RequestParam(required = false) String q,
            Principal principal,
            Model model) {
        var user = userService.getUserByLogin(principal.getName());
        var results = q == null || q.isBlank()
                ? List.<ru.PerminovIlya.LocalNetworkMessanger.DTO.GroupSearchResultDto>of()
                : groupSearchService.searchByTag(q, user);
        model.addAttribute("query", q == null ? "" : q);
        model.addAttribute("results", results);
        model.addAttribute("currentUserName", user.getName());
        model.addAttribute("currentUserTag", user.getTag());
        model.addAttribute("isAdmin", user.getRole() == UserRole.ADMIN);
        return "groups";
    }

    @GetMapping("/groups/new")
    public String newGroupPage(Principal principal, Model model) {
        var user = userService.getUserByLogin(principal.getName());
        model.addAttribute("currentUserName", user.getName());
        model.addAttribute("currentUserTag", user.getTag());
        model.addAttribute("isAdmin", user.getRole() == UserRole.ADMIN);
        return "group-new";
    }

    @PostMapping("/groups/new")
    public String createGroup(
            @RequestParam String tag,
            @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam String visibility,
            @RequestParam(required = false) String welcomeMessage,
            @RequestParam(name = "avatar", required = false) MultipartFile avatar,
            Principal principal,
            Model model) {
        var user = userService.getUserByLogin(principal.getName());
        try {
            var parsedVisibility = GroupChatVisibility.fromStringValue(visibility);
            if (parsedVisibility == null)
                throw new InvalidParameterException("Visibility must be OPEN or INVITE_ONLY");
            var chat = groupChatService.createGroup(user, tag, title, description, parsedVisibility, welcomeMessage, avatar);
            return "redirect:/chats/" + chat.getTag();
        } catch (InvalidParameterException | DataIntegrityViolationException ex) {
            model.addAttribute("error", ex instanceof DataIntegrityViolationException
                    ? "Chat with this tag already exists"
                    : ex.getMessage());
            model.addAttribute("tag", tag);
            model.addAttribute("title", title);
            model.addAttribute("description", description);
            model.addAttribute("visibility", visibility);
            model.addAttribute("welcomeMessage", welcomeMessage);
            model.addAttribute("currentUserName", user.getName());
            model.addAttribute("currentUserTag", user.getTag());
            model.addAttribute("isAdmin", user.getRole() == UserRole.ADMIN);
            return "group-new";
        }
    }

    @PostMapping("/groups/{tag}/join")
    public String joinGroup(
            @PathVariable String tag,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        var user = userService.getUserByLogin(principal.getName());
        try {
            var chat = groupChatService.getGroupByTag(tag);
            groupChatService.joinGroup(user, chat);
            return "redirect:/chats/" + chat.getTag();
        } catch (ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/groups";
        }
    }

    @GetMapping("/chats/join/{token}")
    public String joinByInvite(
            @PathVariable String token,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        var user = userService.getUserByLogin(principal.getName());
        try {
            var chat = groupChatService.joinByInviteLink(user, token);
            return "redirect:/chats/" + chat.getTag();
        } catch (ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/groups";
        }
    }
}