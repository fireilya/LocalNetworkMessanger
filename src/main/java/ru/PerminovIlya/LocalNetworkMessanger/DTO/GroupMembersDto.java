package ru.PerminovIlya.LocalNetworkMessanger.DTO;

import java.util.List;

public record GroupMembersDto(
        List<GroupMemberDto> active,
        List<GroupMemberDto> banned,
        String myRole
) {}