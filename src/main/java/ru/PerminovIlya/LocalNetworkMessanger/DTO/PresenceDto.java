package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record PresenceDto(
        String userTag,
        boolean online
) {}