package ru.PerminovIlya.LocalNetworkMessanger.services;

import jakarta.transaction.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.UserRole;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.repository.UserRepository;

import java.security.InvalidParameterException;
import java.time.Clock;
import java.time.Instant;
import java.util.regex.Pattern;

@Service
public class UserService implements IUserService {
    private static final Pattern TAG_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{3,50}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final int MAX_EMAIL_LENGTH = 254;
    private static final int MAX_NAME_LENGTH = 100;
    private static final long MAX_AVATAR_SIZE_BYTES = 5L * 1024 * 1024;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;
    private final Clock clock;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            FileStorageService fileStorageService,
            Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.fileStorageService = fileStorageService;
        this.clock = clock;
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public User registerUser(
            final String tag,
            final String login,
            final String password,
            final String name) {
        if (tag == null || !TAG_PATTERN.matcher(tag).matches())
            throw new InvalidParameterException("Tag must be 3-50 characters: latin letters, digits, '.', '_' or '-'");
        if (login == null || login.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(login).matches())
            throw new InvalidParameterException("Login must be a valid email address");
        if (password == null || password.length() < MIN_PASSWORD_LENGTH)
            throw new InvalidParameterException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters long");
        if (name == null || name.isBlank())
            throw new InvalidParameterException("Name must not be empty");
        if (userRepository.existsByLoginEmail(login))
            throw new InvalidParameterException("User with this email already exists");
        if (userRepository.existsByTag(tag))
            throw new InvalidParameterException("User with this tag already exists");

        var user = new User();
        user.setTag(tag);
        user.setLoginEmail(login);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setName(name);
        user.setRegistrationDate(Instant.now(clock));
        user.setRole(UserRole.USER);
        return userRepository.save(user);
    }

    @Override
    public User getUserByLogin(final String login) {
        if (login == null || login.isBlank())
            throw new InvalidParameterException("Login must not be empty");
        return userRepository
                .findByLoginEmail(login)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Override
    public User getUserByTag(final String tag) {
        if (tag == null || tag.isBlank())
            throw new InvalidParameterException("Tag must not be empty");
        return userRepository
                .findByTag(tag)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public User updateProfile(final User user, final String name, final MultipartFile avatar) {
        if (name == null || name.isBlank())
            throw new InvalidParameterException("Name must not be empty");
        if (name.strip().length() > MAX_NAME_LENGTH)
            throw new InvalidParameterException("Name must be at most " + MAX_NAME_LENGTH + " characters");
        user.setName(name.strip());
        if (avatar != null && !avatar.isEmpty()) {
            if (avatar.getSize() > MAX_AVATAR_SIZE_BYTES)
                throw new InvalidParameterException("Avatar exceeds the 5 MB limit");
            var contentType = avatar.getContentType();
            if (contentType == null || !contentType.startsWith("image/"))
                throw new InvalidParameterException("Avatar must be an image");
            var oldPath = user.getAvatarPath();
            user.setAvatarPath(fileStorageService.store(avatar).path());
            var saved = userRepository.save(user);
            if (oldPath != null)
                fileStorageService.delete(oldPath);
            return saved;
        }
        return userRepository.save(user);
    }

    @Override
    @Transactional(rollbackOn = Exception.class)
    public void changePassword(final User user, final String currentPassword, final String newPassword) {
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash()))
            throw new InvalidParameterException("Current password is incorrect");
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH)
            throw new InvalidParameterException("New password must be at least " + MIN_PASSWORD_LENGTH + " characters long");
        if (newPassword.equals(currentPassword))
            throw new InvalidParameterException("New password must differ from the current one");
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }
}