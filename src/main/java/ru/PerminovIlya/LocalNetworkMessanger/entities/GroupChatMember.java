package ru.PerminovIlya.LocalNetworkMessanger.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.AssertTrue;
import lombok.Getter;
import lombok.Setter;
import ru.PerminovIlya.LocalNetworkMessanger.EmbeddedIDs.GroupChatMemberId;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.GroupChatMemberRole;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table(
        name = "group_chat_members",
        check = {@CheckConstraint(constraint = "NOT (mute_permanent = true AND muted_until IS NOT NULL)")})
public class GroupChatMember {
    @EmbeddedId
    private GroupChatMemberId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("chatId")
    @JoinColumn(name = "chat_id")
    private GroupChat chat;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private GroupChatMemberRole role;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "last_read_at")
    private Instant lastReadAt;

    @Column(name = "muted_until")
    private Instant mutedUntil;

    @Column(name = "mute_permanent", nullable = false)
    private boolean mutePermanent = false;

    @Column(nullable = false)
    private boolean banned = false;

    @AssertTrue(message = "Mute can't be permanent and timed at the same time")
    public boolean isMuteStateConsistent() {
        return !mutePermanent || mutedUntil == null;
    }
}