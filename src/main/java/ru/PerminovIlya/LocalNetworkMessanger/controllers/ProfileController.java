package ru.PerminovIlya.LocalNetworkMessanger.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.UserRole;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;
import ru.PerminovIlya.LocalNetworkMessanger.services.UserBlockService;

import java.security.InvalidParameterException;
import java.security.Principal;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Controller
public class ProfileController {
    private final IUserService userService;
    private final UserBlockService userBlockService;
    private final DateTimeFormatter registrationDateFormatter;

    public ProfileController(IUserService userService, UserBlockService userBlockService, Clock clock) {
        this.userService = userService;
        this.userBlockService = userBlockService;
        this.registrationDateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy")
                .withLocale(Locale.forLanguageTag("ru"))
                .withZone(clock.getZone());
    }

    @GetMapping("/profile")
    public String profilePage(Principal principal, Model model) {
        var user = userService.getUserByLogin(principal.getName());
        model.addAttribute("user", user);
        model.addAttribute("avatarUrl", user.getAvatarPath() == null ? null : "/api/users/" + user.getTag() + "/avatar");
        model.addAttribute("registrationDate", registrationDateFormatter.format(user.getRegistrationDate()));
        model.addAttribute("blacklist", userBlockService.getBlacklist(user));
        model.addAttribute("currentUserName", user.getName());
        model.addAttribute("currentUserTag", user.getTag());
        model.addAttribute("isAdmin", user.getRole() == UserRole.ADMIN);
        return "profile";
    }

    @PostMapping("/profile")
    public String updateProfile(
            @RequestParam String name,
            @RequestParam(name = "avatar", required = false) MultipartFile avatar,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        var user = userService.getUserByLogin(principal.getName());
        try {
            userService.updateProfile(user, name, avatar);
            redirectAttributes.addFlashAttribute("success", "Профиль обновлён");
        } catch (InvalidParameterException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/profile";
    }

    @PostMapping("/profile/password")
    public String changePassword(
            @RequestParam String currentPassword,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        var user = userService.getUserByLogin(principal.getName());
        if (!newPassword.equals(confirmPassword)) {
            redirectAttributes.addFlashAttribute("error", "Новые пароли не совпадают");
            return "redirect:/profile";
        }
        try {
            userService.changePassword(user, currentPassword, newPassword);
            redirectAttributes.addFlashAttribute("success", "Пароль изменён");
        } catch (InvalidParameterException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/profile";
    }

    @PostMapping("/profile/unblock")
    public String unblock(
            @RequestParam String tag,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        var user = userService.getUserByLogin(principal.getName());
        try {
            userBlockService.unblockByTag(user, tag);
            redirectAttributes.addFlashAttribute("success", "Пользователь разблокирован");
        } catch (InvalidParameterException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/profile";
    }
}