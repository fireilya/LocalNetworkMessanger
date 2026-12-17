package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record UserStatsDto(
        long chatsCount,
        long groupsCount,
        long messagesCount
) {}