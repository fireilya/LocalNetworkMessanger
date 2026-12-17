package ru.PerminovIlya.LocalNetworkMessanger.enumsConverters;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatVisibility;

@Converter(autoApply = true)
public class GroupChatVisibilityConverter implements AttributeConverter<GroupChatVisibility, String> {
    @Override
    public String convertToDatabaseColumn(GroupChatVisibility attribute) {
        return attribute.getStringValue();
    }

    @Override
    public GroupChatVisibility convertToEntityAttribute(String dbData) {
        return GroupChatVisibility.fromStringValue(dbData);
    }
}