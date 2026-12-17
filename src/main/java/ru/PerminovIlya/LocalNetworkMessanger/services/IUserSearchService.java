package ru.PerminovIlya.LocalNetworkMessanger.services;

import ru.PerminovIlya.LocalNetworkMessanger.entities.User;

import java.util.List;

public interface IUserSearchService {
    List<User> searchByTag(String query, User requester);
}