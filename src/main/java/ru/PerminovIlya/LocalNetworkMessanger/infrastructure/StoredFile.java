package ru.PerminovIlya.LocalNetworkMessanger.infrastructure;

import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.AttachmentType;

public record StoredFile(
        String path,
        String thumbnailPath,
        String contentType,
        long sizeBytes,
        String originalName,
        AttachmentType type
) {}