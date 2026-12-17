package ru.PerminovIlya.LocalNetworkMessanger.DTO;

import java.util.UUID;

public record ReplyDto(
        UUID id,
        String senderName,
        String preview,
        boolean deleted
) {}