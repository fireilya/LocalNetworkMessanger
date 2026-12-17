package ru.PerminovIlya.LocalNetworkMessanger.repository;

import org.springframework.data.repository.CrudRepository;
import ru.PerminovIlya.LocalNetworkMessanger.entities.ChatBase;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatBaseRepository extends CrudRepository<ChatBase, UUID> {
    Optional<ChatBase> findByTag(String tag);

    boolean existsByTag(String tag);

    List<ChatBase> findByTagContainingIgnoreCase(String tag);
}