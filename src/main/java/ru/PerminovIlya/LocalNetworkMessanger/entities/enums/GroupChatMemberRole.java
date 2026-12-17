package ru.PerminovIlya.LocalNetworkMessanger.entities.enums;

import lombok.Getter;

@Getter
public enum GroupChatMemberRole {
    MEMBER(StringValues.MEMBER, StringValues.USER_FRIENDLY_MEMBER),
    MODERATOR(StringValues.MODERATOR, StringValues.USER_FRIENDLY_MODERATOR),
    ADMIN(StringValues.ADMIN, StringValues.USER_FRIENDLY_ADMIN),
    CREATOR(StringValues.CREATOR, StringValues.USER_FRIENDLY_CREATOR);

    private final String stringValue;
    private final String humanFriendlyName;

    GroupChatMemberRole(final String stringValue, final String humanFriendlyName) {
        this.stringValue = stringValue;
        this.humanFriendlyName = humanFriendlyName;
    }

    public static GroupChatMemberRole fromStringValue(String stringValue) {
        for (GroupChatMemberRole role : GroupChatMemberRole.values()) {
            if (role.stringValue.equals(stringValue))
                return role;
        }
        return null;
    }

    public static class StringValues {
        public static final String MEMBER = "MEMBER";
        public static final String MODERATOR = "MODERATOR";
        public static final String ADMIN = "ADMIN";
        public static final String CREATOR = "CREATOR";
        public static final String USER_FRIENDLY_MEMBER = "Участник";
        public static final String USER_FRIENDLY_MODERATOR = "Модератор";
        public static final String USER_FRIENDLY_ADMIN = "Администратор";
        public static final String USER_FRIENDLY_CREATOR = "Создатель";
    }
}