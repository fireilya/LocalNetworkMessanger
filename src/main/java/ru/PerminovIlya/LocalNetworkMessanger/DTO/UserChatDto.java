package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record UserChatDto(
        String title,
        String tag,
        String type,
        String role,
        String createdAt,
        long unreadCount
) {}