package ru.PerminovIlya.LocalNetworkMessanger.infrastructure;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.PresenceDto;
import ru.PerminovIlya.LocalNetworkMessanger.DTO.RealtimeEvent;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;

@Component
public class PresenceEventListener {
    private final OnlinePresenceRegistry presenceRegistry;
    private final SimpMessagingTemplate messagingTemplate;
    private final IUserService userService;

    public PresenceEventListener(
            OnlinePresenceRegistry presenceRegistry,
            SimpMessagingTemplate messagingTemplate,
            IUserService userService) {
        this.presenceRegistry = presenceRegistry;
        this.messagingTemplate = messagingTemplate;
        this.userService = userService;
    }

    @EventListener
    public void onConnect(SessionConnectEvent event) {
        var accessor = StompHeaderAccessor.wrap(event.getMessage());
        var principal = accessor.getUser();
        if (principal == null || accessor.getSessionId() == null)
            return;
        if (presenceRegistry.addSession(principal.getName(), accessor.getSessionId()))
            broadcast(principal.getName(), true);
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        var accessor = StompHeaderAccessor.wrap(event.getMessage());
        var principal = accessor.getUser();
        if (principal == null || accessor.getSessionId() == null)
            return;
        if (presenceRegistry.removeSession(principal.getName(), accessor.getSessionId()))
            broadcast(principal.getName(), false);
    }

    private void broadcast(String email, boolean online) {
        var user = userService.getUserByLogin(email);
        messagingTemplate.convertAndSend("/topic/presence",
                new RealtimeEvent("PRESENCE", new PresenceDto(user.getTag(), online)));
    }
}