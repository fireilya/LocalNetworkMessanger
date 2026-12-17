package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record ChatListItemDto(
        String tag,
        String title,
        boolean group,
        String avatarUrl,
        String counterpartTag,
        boolean online,
        String lastMessageId,
        String lastMessagePreview,
        String lastMessageTime,
        String lastMessageAtIso,
        boolean lastMessageOwn,
        long unreadCount
) {}