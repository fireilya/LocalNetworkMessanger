package ru.PerminovIlya.LocalNetworkMessanger.controllers;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.UserRole;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;

@ControllerAdvice
public class GlobalModelAdvice {
    private final IUserService userService;

    public GlobalModelAdvice(IUserService userService) {
        this.userService = userService;
    }

    @ModelAttribute
    public void addCurrentUser(Model model) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken)
            return;
        var user = userService.getUserByLogin(authentication.getName());
        model.addAttribute("currentUserName", user.getName());
        model.addAttribute("currentUserTag", user.getTag());
        model.addAttribute("currentUserAvatarUrl",
                user.getAvatarPath() == null ? null : "/api/users/" + user.getTag() + "/avatar");
        model.addAttribute("isAdmin", user.getRole() == UserRole.ADMIN);
    }
}