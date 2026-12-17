package ru.PerminovIlya.LocalNetworkMessanger.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Attachment;
import ru.PerminovIlya.LocalNetworkMessanger.entities.ChatBase;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Message;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttachmentRepository extends CrudRepository<Attachment, UUID> {
    List<Attachment> findAllByMessage(Message message);

    List<Attachment> findAllByMessageChat(ChatBase chat);

    @Query("SELECT a FROM Attachment a JOIN FETCH a.message m JOIN FETCH m.chat WHERE a.id = :id")
    Optional<Attachment> findByIdWithMessageAndChat(@Param("id") UUID id);
}