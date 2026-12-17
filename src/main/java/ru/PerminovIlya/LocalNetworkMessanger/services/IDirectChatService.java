package ru.PerminovIlya.LocalNetworkMessanger.services;

import ru.PerminovIlya.LocalNetworkMessanger.entities.DirectChat;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;

public interface IDirectChatService {
    DirectChat getOrCreateDirectChat(User first, User second);

    DirectChat getDirectChatByTagForParticipant(String tag, User user);

    User getCounterpart(DirectChat chat, User user);

    void deleteDirectChat(User actor, String chatTag);
}