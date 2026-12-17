package ru.PerminovIlya.LocalNetworkMessanger.enumsConverters;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.AttachmentType;

@Converter(autoApply = true)
public class AttachmentTypeConverter implements AttributeConverter<AttachmentType, String> {
    @Override
    public String convertToDatabaseColumn(AttachmentType attribute) {
        return attribute.getStringValue();
    }

    @Override
    public AttachmentType convertToEntityAttribute(String dbData) {
        return AttachmentType.fromStringValue(dbData);
    }
}