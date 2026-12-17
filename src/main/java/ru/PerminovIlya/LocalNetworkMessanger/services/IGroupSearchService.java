package ru.PerminovIlya.LocalNetworkMessanger.services;

import ru.PerminovIlya.LocalNetworkMessanger.DTO.GroupSearchResultDto;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;

import java.util.List;

public interface IGroupSearchService {
    List<GroupSearchResultDto> searchByTag(String query, User requester);
}