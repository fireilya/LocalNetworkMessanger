package ru.PerminovIlya.LocalNetworkMessanger.enumsConverters;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.ChatType;

@Converter(autoApply = true)
public class ChatTypeConverter implements AttributeConverter<ChatType, String> {
    @Override
    public String convertToDatabaseColumn(ChatType attribute) {
        return attribute.getStringValue();
    }

    @Override
    public ChatType convertToEntityAttribute(String dbData) {
        return ChatType.fromStringValue(dbData);
    }
}