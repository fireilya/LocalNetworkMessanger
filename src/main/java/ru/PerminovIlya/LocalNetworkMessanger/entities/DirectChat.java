package ru.PerminovIlya.LocalNetworkMessanger.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.AssertTrue;
import lombok.Getter;
import lombok.Setter;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.ChatType;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table(
        name = "direct_chats",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_a_id", "user_b_id"}),
        check = {@CheckConstraint(constraint = "user_a_id <> user_b_id")})
@DiscriminatorValue(ChatType.StringValues.DIRECT)
public class DirectChat extends ChatBase {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_a_id", nullable = false)
    private User userA;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_b_id", nullable = false)
    private User userB;

    @Column(name = "last_read_at_a")
    private Instant lastReadAtA;

    @Column(name = "last_read_at_b")
    private Instant lastReadAtB;

    @AssertTrue(message = "Direct chat users must be different")
    public boolean isUsersDistinct() {
        return userA != null
                && userB != null
                && userA.getId() != null
                && userB.getId() != null
                && !userA.getId().equals(userB.getId());
    }
}