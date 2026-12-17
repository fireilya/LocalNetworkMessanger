package ru.PerminovIlya.LocalNetworkMessanger.infrastructure;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class OnlinePresenceRegistry {
    private final Map<String, Set<String>> sessionsByEmail = new ConcurrentHashMap<>();

    public boolean addSession(String email, String sessionId) {
        var sessions = sessionsByEmail.computeIfAbsent(email, key -> ConcurrentHashMap.newKeySet());
        sessions.add(sessionId);
        return sessions.size() == 1;
    }

    public boolean removeSession(String email, String sessionId) {
        var sessions = sessionsByEmail.get(email);
        if (sessions == null)
            return false;
        sessions.remove(sessionId);
        if (sessions.isEmpty()) {
            sessionsByEmail.remove(email);
            return true;
        }
        return false;
    }

    public boolean isOnline(String email) {
        return sessionsByEmail.containsKey(email);
    }
}