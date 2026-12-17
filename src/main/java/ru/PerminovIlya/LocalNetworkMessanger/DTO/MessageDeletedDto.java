package ru.PerminovIlya.LocalNetworkMessanger.DTO;

import java.util.UUID;

public record MessageDeletedDto(
        UUID id,
        String chatTag
) {}