package ru.PerminovIlya.LocalNetworkMessanger.DTO;

import java.util.UUID;

public record AttachmentDto(
        UUID id,
        String name,
        String type,
        String contentType,
        long sizeBytes,
        String sizeLabel,
        String url,
        String thumbnailUrl
) {}