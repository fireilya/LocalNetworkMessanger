package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record GroupSearchResultDto(
        String tag,
        String title,
        String description,
        String visibility,
        String visibilityLabel,
        long membersCount,
        boolean member,
        String myRole
) {}