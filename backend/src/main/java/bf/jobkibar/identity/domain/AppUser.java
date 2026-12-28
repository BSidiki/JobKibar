package bf.jobkibar.identity.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "app_user")
public class AppUser extends AuditableEntity {

    @Column(nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "temporary_password_expires_at")
    private Instant temporaryPasswordExpiresAt;

    @Column(name = "token_version", nullable = false)
    private int tokenVersion;

    @ManyToMany
    @BatchSize(size = 100)
    @JoinTable(name = "app_user_role",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<AppRole> roles = new HashSet<>();

    protected AppUser() {
    }

    public AppUser(String email, String passwordHash, String fullName, Set<AppRole> roles) {
        this.email = normalizeEmail(email);
        this.passwordHash = passwordHash;
        this.fullName = fullName.strip();
        this.roles.addAll(roles);
    }

    /** Forme unique sous laquelle un e-mail est enregistré et recherché. */
    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public void recordLogin(Instant at) {
        this.lastLoginAt = at;
    }

    public void rename(String email, String fullName) {
        this.email = normalizeEmail(email);
        this.fullName = fullName.strip();
    }

    /** Retire les jetons d'accès en cours, qui portent les anciens rôles. Les sessions se renouvellent d'elles-mêmes. */
    public void assignRoles(Set<AppRole> roles) {
        this.roles.clear();
        this.roles.addAll(roles);
        this.tokenVersion++;
    }

    /** Enregistre un mot de passe choisi par la personne et retire les jetons d'accès en cours. */
    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.temporaryPasswordExpiresAt = null;
        this.tokenVersion++;
    }

    /** Le mot de passe actuel a été remis par un administrateur : il devra être remplacé dès la connexion. */
    public void expireTemporaryPasswordAt(Instant at) {
        this.temporaryPasswordExpiresAt = at;
    }

    public boolean mustChangePassword() {
        return temporaryPasswordExpiresAt != null;
    }

    public boolean isTemporaryPasswordExpired(Instant now) {
        return mustChangePassword() && !now.isBefore(temporaryPasswordExpiresAt);
    }

    public void disable() {
        this.enabled = false;
        this.tokenVersion++;
    }

    public void enable() {
        this.enabled = true;
    }

    public Set<AppRole> getRoles() {
        return Set.copyOf(roles);
    }

    public List<String> getRoleCodes() {
        return roles.stream().map(AppRole::getCode).sorted().toList();
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public Instant getTemporaryPasswordExpiresAt() {
        return temporaryPasswordExpiresAt;
    }

    public int getTokenVersion() {
        return tokenVersion;
    }
}
