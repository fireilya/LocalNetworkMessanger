package ru.PerminovIlya.LocalNetworkMessanger.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.ChatType;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatVisibility;

@Getter
@Setter
@Entity
@Table(name = "group_chats")
@DiscriminatorValue(ChatType.StringValues.GROUP)
public class GroupChat extends ChatBase {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "invite_link", unique = true, nullable = false, columnDefinition = "TEXT")
    private String inviteLink;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private GroupChatVisibility visibility;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "welcome_message", columnDefinition = "TEXT")
    private String welcomeMessage;

    @Column(name = "avatar_path", columnDefinition = "TEXT")
    private String avatarPath;
}