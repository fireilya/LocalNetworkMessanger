package ru.PerminovIlya.LocalNetworkMessanger.enumsConverters;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatMemberRole;

@Converter(autoApply = true)
public class GroupChatMemberRoleConverter implements AttributeConverter<GroupChatMemberRole, String> {
    @Override
    public String convertToDatabaseColumn(GroupChatMemberRole attribute) {
        return attribute.getStringValue();
    }

    @Override
    public GroupChatMemberRole convertToEntityAttribute(String dbData) {
        return GroupChatMemberRole.fromStringValue(dbData);
    }
}