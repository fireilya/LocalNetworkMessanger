package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record RealtimeEvent(
        String type,
        Object payload
) {}