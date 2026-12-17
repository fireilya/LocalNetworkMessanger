package ru.PerminovIlya.LocalNetworkMessanger.DTO;

public record ReadReceiptDto(
        String chatTag,
        String readerTag,
        String lastReadAt
) {}