package ru.PerminovIlya.LocalNetworkMessanger.services;

import org.springframework.stereotype.Service;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.GroupSearchResultDto;
import ru.PerminovIlya.LocalNetworkMessanger.entities.GroupChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatVisibility;
import ru.PerminovIlya.LocalNetworkMessanger.infrastructure.TextDistance;
import ru.PerminovIlya.LocalNetworkMessanger.repository.GroupChatMemberRepository;
import ru.PerminovIlya.LocalNetworkMessanger.repository.GroupChatRepository;

import java.security.InvalidParameterException;
import java.util.Comparator;
import java.util.List;

@Service
public class GroupSearchService implements IGroupSearchService {
    private static final int MAX_RESULTS = 50;

    private final GroupChatRepository groupChatRepository;
    private final GroupChatMemberRepository groupChatMemberRepository;

    public GroupSearchService(
            GroupChatRepository groupChatRepository,
            GroupChatMemberRepository groupChatMemberRepository) {
        this.groupChatRepository = groupChatRepository;
        this.groupChatMemberRepository = groupChatMemberRepository;
    }

    @Override
    public List<GroupSearchResultDto> searchByTag(final String query, final User requester) {
        if (query == null || query.isBlank())
            throw new InvalidParameterException("Search query must not be empty");
        var raw = query.strip();
        var tagMode = raw.startsWith("@");
        var normalized = (tagMode ? raw.substring(1) : raw).strip().toLowerCase();
        if (normalized.isEmpty())
            return List.of();

        var candidates = tagMode
                ? groupChatRepository.findByTagContainingIgnoreCase(normalized)
                : groupChatRepository.findByTitleContainingIgnoreCase(normalized);

        return candidates.stream()
                .sorted(Comparator
                        .comparingInt((GroupChat chat) -> TextDistance.levenshtein(
                                normalized,
                                (tagMode ? chat.getTag() : chat.getTitle()).toLowerCase()))
                        .thenComparing(GroupChat::getTag))
                .limit(MAX_RESULTS)
                .map(chat -> toDto(chat, requester))
                .filter(dto -> dto != null)
                .toList();
    }

    private GroupSearchResultDto toDto(GroupChat chat, User requester) {
        var membership = groupChatMemberRepository.findByChatAndUser(chat, requester)
                .filter(member -> !member.isBanned())
                .orElse(null);
        if (membership == null && chat.getVisibility() != GroupChatVisibility.OPEN)
            return null;
        return new GroupSearchResultDto(
                chat.getTag(),
                chat.getTitle(),
                chat.getDescription(),
                chat.getVisibility().getStringValue(),
                chat.getVisibility().getUserFriendlyName(),
                groupChatMemberRepository.countByChatAndBannedFalse(chat),
                membership != null,
                membership == null ? null : membership.getRole().getHumanFriendlyName());
    }
}