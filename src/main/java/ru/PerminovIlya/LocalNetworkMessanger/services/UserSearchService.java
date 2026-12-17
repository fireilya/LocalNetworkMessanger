package ru.PerminovIlya.LocalNetworkMessanger.services;

import org.springframework.stereotype.Service;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.infrastructure.TextDistance;
import ru.PerminovIlya.LocalNetworkMessanger.repository.UserRepository;

import java.security.InvalidParameterException;
import java.util.Comparator;
import java.util.List;

@Service
public class UserSearchService implements IUserSearchService {
    private static final int MAX_RESULTS = 50;

    private final UserRepository userRepository;

    public UserSearchService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public List<User> searchByTag(final String query, final User requester) {
        if (query == null || query.isBlank())
            throw new InvalidParameterException("Search query must not be empty");
        var raw = query.strip();
        var tagMode = raw.startsWith("@");
        var normalized = (tagMode ? raw.substring(1) : raw).strip().toLowerCase();
        if (normalized.isEmpty())
            return List.of();

        var candidates = tagMode
                ? userRepository.findByTagContainingIgnoreCase(normalized)
                : userRepository.findByNameContainingIgnoreCase(normalized);

        return candidates.stream()
                .filter(user -> !user.getId().equals(requester.getId()))
                .sorted(Comparator
                        .comparingInt((User user) -> TextDistance.levenshtein(
                                normalized,
                                (tagMode ? user.getTag() : user.getName()).toLowerCase()))
                        .thenComparing(User::getTag))
                .limit(MAX_RESULTS)
                .toList();
    }
}