package ru.PerminovIlya.LocalNetworkMessanger.infrastructure;

import org.springframework.stereotype.Component;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.AttachmentDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.MessageDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.ReplyDto;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Attachment;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Message;

import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Component
public class MessageDtoMapper {
    private static final int PREVIEW_LENGTH = 100;

    private final DateTimeFormatter dateTimeFormatter;

    public MessageDtoMapper(Clock clock) {
        this.dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                .withLocale(Locale.forLanguageTag("ru"))
                .withZone(clock.getZone());
    }

    public MessageDto toDto(Message message) {
        var deleted = message.isDeletedForAll();
        var sender = message.getSender();
        var senderAvatarUrl = sender.getAvatarPath() == null
                ? null
                : "/api/users/" + sender.getTag() + "/avatar";
        var attachments = deleted || message.getAttachments() == null
                ? List.<AttachmentDto>of()
                : message.getAttachments().stream().map(this::toDto).toList();
        var reply = message.getReplyToMessage() == null ? null : toReplyDto(message.getReplyToMessage());
        return new MessageDto(
                message.getId(),
                message.getChat().getTag(),
                sender.getTag(),
                sender.getName(),
                senderAvatarUrl,
                deleted ? "" : message.getContent(),
                dateTimeFormatter.format(message.getSentAt()),
                message.getSentAt().toString(),
                message.getEditedAt() == null ? null : dateTimeFormatter.format(message.getEditedAt()),
                deleted,
                message.isSystemMessage(),
                reply,
                attachments);
    }

    public String previewOf(Message message) {
        if (message.isDeletedForAll())
            return "Удалённое сообщение";
        if (message.getContent() != null && !message.getContent().isBlank()) {
            var content = message.getContent().strip();
            return content.length() <= PREVIEW_LENGTH ? content : content.substring(0, PREVIEW_LENGTH) + "…";
        }
        var count = message.getAttachments() == null ? 0 : message.getAttachments().size();
        return count > 0 ? "Вложение (" + count + ")" : "";
    }

    private ReplyDto toReplyDto(Message target) {
        return new ReplyDto(
                target.getId(),
                target.getSender().getName(),
                previewOf(target),
                target.isDeletedForAll());
    }

    private AttachmentDto toDto(Attachment attachment) {
        return new AttachmentDto(
                attachment.getId(),
                attachment.getName(),
                attachment.getType().getStringValue(),
                attachment.getContentType(),
                attachment.getDataSizeBytes(),
                formatSize(attachment.getDataSizeBytes()),
                "/api/files/" + attachment.getId(),
                attachment.getThumbnailPath() == null ? null : "/api/files/" + attachment.getId() + "/thumbnail");
    }

    private String formatSize(long bytes) {
        if (bytes < 1024)
            return bytes + " Б";
        if (bytes < 1024 * 1024)
            return String.format(Locale.ROOT, "%.1f КБ", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.1f МБ", bytes / (1024.0 * 1024.0));
    }
}