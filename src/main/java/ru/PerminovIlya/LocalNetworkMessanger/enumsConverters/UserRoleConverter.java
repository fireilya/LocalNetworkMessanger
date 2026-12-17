package ru.PerminovIlya.LocalNetworkMessanger.enumsConverters;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.UserRole;

@Converter(autoApply = true)
public class UserRoleConverter implements AttributeConverter<UserRole, String> {
    @Override
    public String convertToDatabaseColumn(UserRole attribute) {
        return attribute.getStringValue();
    }

    @Override
    public UserRole convertToEntityAttribute(String dbData) {
        return UserRole.fromStringValue(dbData);
    }
}