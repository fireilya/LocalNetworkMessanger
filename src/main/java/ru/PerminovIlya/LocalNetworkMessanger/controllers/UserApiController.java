package ru.PerminovIlya.LocalNetworkMessanger.controllers;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.UserSearchResultDto;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.services.FileStorageService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserSearchService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserApiController {
    private final IUserService userService;
    private final IUserSearchService userSearchService;
    private final FileStorageService fileStorageService;

    public UserApiController(
            IUserService userService,
            IUserSearchService userSearchService,
            FileStorageService fileStorageService) {
        this.userService = userService;
        this.userSearchService = userSearchService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping("/search")
    public List<UserSearchResultDto> search(@RequestParam String q, Principal principal) {
        var user = userService.getUserByLogin(principal.getName());
        return userSearchService.searchByTag(q, user).stream()
                .map(found -> new UserSearchResultDto(found.getTag(), found.getName()))
                .toList();
    }

    @GetMapping("/{tag}/avatar")
    public ResponseEntity<Resource> avatar(@PathVariable String tag) {
        var user = userService.getUserByTag(tag);
        if (user.getAvatarPath() == null)
            throw new ResourceNotFoundException("This user has no avatar");
        var resource = fileStorageService.load(user.getAvatarPath());
        var disposition = ContentDisposition.inline()
                .filename("avatar", StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(fileStorageService.contentTypeOf(user.getAvatarPath())))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(resource);
    }
}