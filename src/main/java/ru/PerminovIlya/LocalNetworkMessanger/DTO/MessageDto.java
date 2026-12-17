package ru.PerminovIlya.LocalNetworkMessanger.DTO;

import java.util.List;
import java.util.UUID;

public record MessageDto(
        UUID id,
        String chatTag,
        String senderTag,
        String senderName,
        String senderAvatarUrl,
        String content,
        String sentAt,
        String sentAtIso,
        String editedAt,
        boolean deletedForAll,
        boolean system,
        ReplyDto replyTo,
        List<AttachmentDto> attachments
) {}