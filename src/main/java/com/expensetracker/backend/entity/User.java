package com.expensetracker.backend.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.util.Date;

@Entity
@Table(name = "users")
@Data
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(unique = true, nullable = false, length = 64)
    private String tenantId;

    @Column(unique = true, length = 64)
    private String apiTokenHash;

    @Temporal(TemporalType.TIMESTAMP)
    private Date apiTokenIssuedAt;

    // We only need to store the Refresh Token. Google libraries will use this to automatically generate fresh Access Tokens in the background.
    @Column(length = 500)
    private String refreshToken;

    @Temporal(TemporalType.TIMESTAMP)
    private Date lastSync;
}