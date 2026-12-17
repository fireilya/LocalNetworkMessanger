package ru.PerminovIlya.LocalNetworkMessanger.repository;

import org.springframework.data.repository.CrudRepository;
import ru.PerminovIlya.LocalNetworkMessanger.EmbeddedIDs.HiddenMessageId;
import ru.PerminovIlya.LocalNetworkMessanger.entities.ChatBase;
import ru.PerminovIlya.LocalNetworkMessanger.entities.HiddenMessage;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Message;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;

public interface HiddenMessageRepository extends CrudRepository<HiddenMessage, HiddenMessageId> {
    boolean existsByMessageAndUser(Message message, User user);

    void deleteByMessageChat(ChatBase chat);
}