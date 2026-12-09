package com.yoshin.auth.domain;

import com.yoshin.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "app_user")
public class AppUser extends BaseEntity {

    private String phone;

    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_language", nullable = false)
    private Language preferredLanguage = Language.EN;

    @Column(nullable = false)
    private boolean active = true;

    protected AppUser() {}

    private AppUser(UUID id, Role role, String displayName, String passwordHash) {
        super(id);
        this.role = role;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
    }

    /** Patients and family members log in with phone + PIN. */
    public static AppUser withPhone(UUID id, Role role, String phone, String displayName, String pinHash) {
        AppUser user = new AppUser(id, role, displayName, pinHash);
        user.phone = phone;
        return user;
    }

    /** Clinicians and admins log in with email + password. */
    public static AppUser withEmail(UUID id, Role role, String email, String displayName, String passwordHash) {
        AppUser user = new AppUser(id, role, displayName, passwordHash);
        user.email = email;
        return user;
    }

    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public String getDisplayName() { return displayName; }
    public Language getPreferredLanguage() { return preferredLanguage; }
    public boolean isActive() { return active; }

    public void setPhone(String phone) { this.phone = phone; }
    public void setEmail(String email) { this.email = email; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public void setPreferredLanguage(Language preferredLanguage) { this.preferredLanguage = preferredLanguage; }
    public void setActive(boolean active) { this.active = active; }
}
