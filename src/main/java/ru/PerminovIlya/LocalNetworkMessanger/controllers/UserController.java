package ru.PerminovIlya.LocalNetworkMessanger.controllers;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.UserRole;
import ru.PerminovIlya.LocalNetworkMessanger.services.ChatListService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;

import java.security.InvalidParameterException;
import java.security.Principal;

@Controller
public class UserController {
    private final IUserService userService;
    private final ChatListService chatListService;

    public UserController(IUserService userService, ChatListService chatListService) {
        this.userService = userService;
        this.chatListService = chatListService;
    }

    @GetMapping("/")
    public String home(Principal principal, Model model) {
        var user = userService.getUserByLogin(principal.getName());
        model.addAttribute("chats", chatListService.getChatList(user));
        model.addAttribute("currentUserName", user.getName());
        model.addAttribute("currentUserTag", user.getTag());
        model.addAttribute("isAdmin", user.getRole() == UserRole.ADMIN);
        return "index";
    }

    @GetMapping("/register")
    public String registerPage(Principal principal) {
        if (principal != null)
            return "redirect:/";
        return "register";
    }

    @PostMapping("/register")
    public String register(
            @RequestParam String login,
            @RequestParam String password,
            @RequestParam String tag,
            @RequestParam(required = false) String name,
            Model model) {
        var finalName = (name == null || name.isBlank()) ? tag : name;
        try {
            userService.registerUser(tag, login, password, finalName);
            return "redirect:/login?registered";
        } catch (InvalidParameterException | DataIntegrityViolationException ex) {
            model.addAttribute("error", ex instanceof DataIntegrityViolationException
                    ? "This email or tag is already taken"
                    : ex.getMessage());
            model.addAttribute("login", login);
            model.addAttribute("tag", tag);
            model.addAttribute("name", name);
            return "register";
        }
    }

    @GetMapping("/login")
    public String loginPage(Principal principal) {
        if (principal != null)
            return "redirect:/";
        return "login";
    }
}