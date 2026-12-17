package ru.PerminovIlya.LocalNetworkMessanger.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import ru.PerminovIlya.LocalNetworkMessanger.EmbeddedIDs.HiddenMessageId;

@Getter
@Setter
@Entity
@Table(name = "hidden_messages")
public class HiddenMessage {
    @EmbeddedId
    private HiddenMessageId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("messageId")
    @JoinColumn(name = "message_id")
    private Message message;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id")
    private User user;
}