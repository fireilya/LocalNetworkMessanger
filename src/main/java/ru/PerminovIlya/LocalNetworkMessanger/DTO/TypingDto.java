package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record TypingDto(
        String chatTag,
        String senderTag,
        String senderName
) {}