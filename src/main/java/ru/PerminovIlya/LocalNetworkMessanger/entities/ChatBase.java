package ru.PerminovIlya.LocalNetworkMessanger.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.ChatType;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "chats_base")
@Inheritance(strategy = InheritanceType.JOINED)
@DiscriminatorColumn(name = "type", discriminatorType = DiscriminatorType.STRING)
public abstract class ChatBase {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(unique = true, nullable = false, length = 50)
    private String tag;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String title;

    @Column(name = "type", insertable = false, updatable = false, nullable = false)
    @Enumerated(EnumType.STRING)
    private ChatType type;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}