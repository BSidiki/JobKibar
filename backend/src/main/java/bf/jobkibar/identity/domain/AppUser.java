package bf.jobkibar.identity.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import bf.jobkibar.common.security.Roles;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, updatable = false)
    private AccountType type = AccountType.ADMIN;

    @Column(nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    /** Pour un candidat, nom et prénoms, facultatifs. */
    @Column(name = "full_name")
    private String fullName;

    /** Numéro international d'un candidat, facultatif. */
    private String phone;

    @Column(name = "terms_version")
    private String termsVersion;

    @Column(name = "terms_accepted_at")
    private Instant termsAcceptedAt;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "temporary_password_expires_at")
    private Instant temporaryPasswordExpiresAt;

    /** Date à laquelle un candidat a prouvé, par un code, qu'il lit cette adresse. */
    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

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

    /** Compte administrateur. */
    public AppUser(String email, String passwordHash, String fullName, Set<AppRole> roles) {
        this.email = normalizeEmail(email);
        this.passwordHash = passwordHash;
        this.fullName = fullName.strip();
        this.roles.addAll(roles);
    }

    public static AppUser candidate(String email, String passwordHash) {
        AppUser user = new AppUser();
        user.type = AccountType.CANDIDATE;
        user.email = normalizeEmail(email);
        user.passwordHash = passwordHash;
        return user;
    }

    /** Nom et téléphone qu'un candidat choisit de donner ; une valeur vide efface la précédente. */
    public void introduce(String fullName, String phone) {
        this.fullName = blankToNull(fullName);
        this.phone = blankToNull(phone);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /** Garde la preuve des conditions acceptées à l'inscription. */
    public void acceptTerms(String version, Instant at) {
        this.termsVersion = version.strip();
        this.termsAcceptedAt = at;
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

    public void verifyEmail(Instant at) {
        if (emailVerifiedAt == null) {
            this.emailVerifiedAt = at;
        }
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public CandidateState getCandidateState() {
        if (!enabled) {
            return CandidateState.SUSPENDU;
        }
        return isEmailVerified() ? CandidateState.ACTIF : CandidateState.NON_VERIFIE;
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

    /** Un candidat ne porte que son propre rôle, quoi que contienne la base. */
    public List<String> getRoleCodes() {
        if (type == AccountType.CANDIDATE) {
            return List.of(Roles.CANDIDATE);
        }
        return roles.stream().map(AppRole::getCode).sorted().toList();
    }

    public AccountType getType() {
        return type;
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

    public String getPhone() {
        return phone;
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
