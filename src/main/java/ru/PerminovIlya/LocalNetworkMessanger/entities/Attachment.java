package ru.PerminovIlya.LocalNetworkMessanger.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.AttachmentType;

import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "attachments")
public class Attachment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private Message message;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String name;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private AttachmentType type;

    @Column(name = "content_type", nullable = false, columnDefinition = "TEXT")
    private String contentType;

    @Column(
            name = "data_size_bytes",
            nullable = false,
            check = {@CheckConstraint(constraint = "data_size_bytes >= 0")})
    private long dataSizeBytes;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String path;

    @Column(name = "thumbnail_path", columnDefinition = "TEXT")
    private String thumbnailPath;
}