package ru.PerminovIlya.LocalNetworkMessanger.services;

import org.springframework.web.multipart.MultipartFile;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.MessageDto;
import ru.PerminovIlya.LocalNetworkMessanger.entities.ChatBase;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface IMessageService {
    MessageDto sendMessage(User sender, String chatTag, String content, List<MultipartFile> files, UUID replyToId);

    MessageDto editMessage(User actor, String chatTag, UUID messageId, String content);

    void deleteForAll(User actor, String chatTag, UUID messageId);

    void deleteForMe(User actor, String chatTag, UUID messageId);

    MessageDto getMessage(User user, String chatTag, UUID messageId);

    List<MessageDto> getHistoryPage(ChatBase chat, User user, Instant before);

    void markRead(User user, String chatTag);

    void sendTyping(User user, String chatTag);
}