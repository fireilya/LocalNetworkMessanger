package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record BlockStateDto(
        String chatTag,
        boolean blockedByMe,
        boolean blockedMe
) {}