package ru.PerminovIlya.LocalNetworkMessanger.repository;

import org.springframework.data.repository.CrudRepository;
import ru.PerminovIlya.LocalNetworkMessanger.entities.User;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends CrudRepository<User, UUID> {
    Optional<User> findByLoginEmail(String loginEmail);

    Optional<User> findByTag(String tag);

    boolean existsByLoginEmail(String loginEmail);

    boolean existsByTag(String tag);

    List<User> findByTagContainingIgnoreCase(String tag);

    List<User> findByNameContainingIgnoreCase(String name);
}