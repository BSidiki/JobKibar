package bf.jobkibar.identity.infrastructure;

import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.identity.domain.AppUser;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, UUID>, JpaSpecificationExecutor<AppUser> {

    @EntityGraph(attributePaths = "roles")
    Optional<AppUser> findByTypeAndEmail(AccountType type, String email);

    /** Lit l'empreinte sans charger le compte, qui devra être relu sous verrou avant toute modification. */
    @Query("select u.id as id, u.type as type, u.email as email, u.passwordHash as passwordHash from AppUser u "
            + "where u.type = :type and u.email = :email")
    Optional<Credentials> findCredentials(AccountType type, String email);

    /** Candidats ayant donné ce numéro : d'abord ceux dont l'adresse e-mail est vérifiée, puis les plus anciens. */
    @Query("select u.id as id, u.type as type, u.email as email, u.passwordHash as passwordHash from AppUser u "
            + "where u.type = bf.jobkibar.identity.domain.AccountType.CANDIDATE and u.phone = :phone "
            + "order by case when u.emailVerifiedAt is null then 1 else 0 end, u.createdAt, u.id limit :count")
    List<Credentials> findCredentialsByPhone(String phone, int count);

    @Query("select u.id as id, u.type as type, u.email as email, u.passwordHash as passwordHash from AppUser u "
            + "where u.id = :id")
    Optional<Credentials> findCredentialsById(UUID id);

    /**
     * Verrouille le compte. Toute opération sur un compte ou ses sessions commence par là : une connexion en cours
     * ne peut ainsi ni annuler une désactivation, ni survivre à un changement de mot de passe. Le compte ne doit pas
     * avoir été chargé plus tôt dans la transaction, car Hibernate rendrait alors l'état déjà lu.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where u.id = :id")
    Optional<AppUser> findAndLock(UUID id);

    boolean existsByTypeAndEmail(AccountType type, String email);

    boolean existsByTypeAndEmailAndIdNot(AccountType type, String email, UUID id);

    boolean existsByTypeAndId(AccountType type, UUID id);

    boolean existsByRolesCode(String roleCode);

    boolean existsByRolesCodeAndEnabledTrueAndIdNot(String roleCode, UUID id);

    boolean existsByIdAndEnabledTrueAndTokenVersion(UUID id, int tokenVersion);

    interface Credentials {

        UUID getId();

        AccountType getType();

        String getEmail();

        String getPasswordHash();
    }
}
