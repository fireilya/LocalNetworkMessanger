package ru.PerminovIlya.LocalNetworkMessanger.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.UserRole;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(unique = true, nullable = false, length = 50)
    private String tag;

    @Column(name = "login_email", unique = true, nullable = false, length = 254)
    private String loginEmail;

    @Column(name = "password_hash", nullable = false, columnDefinition = "TEXT")
    private String passwordHash;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private UserRole role;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String name;

    @Column(name = "registration_date", nullable = false)
    private Instant registrationDate;

    @Column(name = "avatar_path", columnDefinition = "TEXT")
    private String avatarPath;
}