package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record MuteStateDto(
        String chatTag,
        boolean muted,
        boolean mutePermanent,
        String mutedUntil,
        String mutedUntilLabel
) {}