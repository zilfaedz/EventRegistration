package com.cubetech.eventregistration.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "staff_users")
public class StaffUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String username;
    private String passwordHash;
    private String role;

    protected StaffUser() {}

    public StaffUser(String name, String username, String passwordHash) {
        this.name = name;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = "STAFF";
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getRole() { return role; }
}
