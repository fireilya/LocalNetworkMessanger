package ru.PerminovIlya.LocalNetworkMessanger.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.UserSearchResultDto;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.UserRole;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserSearchService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;

import java.security.Principal;
import java.util.List;

@Controller
public class SearchController {
    private final IUserService userService;
    private final IUserSearchService userSearchService;

    public SearchController(IUserService userService, IUserSearchService userSearchService) {
        this.userService = userService;
        this.userSearchService = userSearchService;
    }

    @GetMapping("/search")
    public String searchPage(
            @RequestParam(required = false) String q,
            Principal principal,
            Model model) {
        var user = userService.getUserByLogin(principal.getName());
        var results = q == null || q.isBlank()
                ? List.<UserSearchResultDto>of()
                : userSearchService.searchByTag(q, user).stream()
                .map(found -> new UserSearchResultDto(found.getTag(), found.getName()))
                .toList();
        model.addAttribute("query", q == null ? "" : q);
        model.addAttribute("results", results);
        model.addAttribute("currentUserName", user.getName());
        model.addAttribute("currentUserTag", user.getTag());
        model.addAttribute("isAdmin", user.getRole() == UserRole.ADMIN);
        return "search";
    }
}