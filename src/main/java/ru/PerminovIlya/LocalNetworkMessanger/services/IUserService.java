package ru.PerminovIlya.LocalNetworkMessanger.services;

import org.springframework.web.multipart.MultipartFile;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;

public interface IUserService {
    User registerUser(String tag, String login, String password, String name);

    User getUserByLogin(String login);

    User getUserByTag(String tag);

    User updateProfile(User user, String name, MultipartFile avatar);

    void changePassword(User user, String currentPassword, String newPassword);
}