package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record GroupMemberDto(
        String tag,
        String name,
        String role,
        String roleLabel,
        boolean banned,
        boolean muted,
        boolean mutePermanent,
        String mutedUntil,
        String joinedAt
) {}