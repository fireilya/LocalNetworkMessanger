package ru.PerminovIlya.LocalNetworkMessanger.entities.enums;

import lombok.Getter;

@Getter
public enum GroupChatVisibility {
    OPEN(StringValues.OPEN, StringValues.USER_FRIENDLY_OPEN),
    INVITE_ONLY(StringValues.INVITE_ONLY, StringValues.USER_FRIENDLY_INVITE_ONLY);

    private final String stringValue;
    private final String userFriendlyName;

    GroupChatVisibility(final String stringValue, final String userFriendlyName) {
        this.stringValue = stringValue;
        this.userFriendlyName = userFriendlyName;
    }

    public static GroupChatVisibility fromStringValue(String stringValue) {
        for (GroupChatVisibility visibility : GroupChatVisibility.values()) {
            if (visibility.stringValue.equals(stringValue))
                return visibility;
        }
        return null;
    }

    public static class StringValues {
        public static final String OPEN = "OPEN";
        public static final String INVITE_ONLY = "INVITE_ONLY";
        public static final String USER_FRIENDLY_OPEN = "Открытый";
        public static final String USER_FRIENDLY_INVITE_ONLY = "По пригласительной ссылке";
    }
}