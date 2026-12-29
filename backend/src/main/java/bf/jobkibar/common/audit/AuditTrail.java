package bf.jobkibar.common.audit;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consigne les actions sensibles qui n'ont pas leur propre historique. L'écriture appartient à la transaction de
 * l'action : l'une n'est jamais enregistrée sans l'autre.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class AuditTrail {

    private static final String CREATE = "CREATE";
    private static final String UPDATE = "UPDATE";
    private static final String LOGIN = "LOGIN";

    private final AuditEventRepository events;
    private final Clock clock;

    AuditTrail(AuditEventRepository events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    /** @param values valeurs enregistrées, par libellé ; {@code null} pour une valeur absente */
    public void created(AuditSubject type, UUID id, String label, Map<String, String> values, UUID actorId) {
        record(type, id, label, CREATE, values.entrySet().stream()
                .filter(entry -> entry.getValue() != null)
                .map(entry -> entry.getKey() + " : " + entry.getValue())
                .collect(Collectors.joining("\n")), actorId);
    }

    /** Ne consigne rien si aucune valeur n'a changé. Les deux relevés portent les mêmes libellés. */
    public void updated(AuditSubject type, UUID id, String label, Map<String, String> before,
            Map<String, String> after, UUID actorId) {
        List<String> changes = new ArrayList<>();
        after.forEach((name, value) -> {
            String previous = before.get(name);
            if (!Objects.equals(previous, value)) {
                changes.add(name + " : " + orNone(previous) + " → " + orNone(value));
            }
        });
        if (!changes.isEmpty()) {
            record(type, id, label, UPDATE, String.join("\n", changes), actorId);
        }
    }

    public void loggedIn(UUID accountId, String fullName) {
        record(AuditSubject.ACCOUNT, accountId, fullName, LOGIN, null, accountId);
    }

    /**
     * @param action code stable, à traduire dans l'administration
     * @param detail texte montré tel quel ; ni mot de passe ni clé
     */
    public void record(AuditSubject type, UUID id, String label, String action, String detail, UUID actorId) {
        events.save(new AuditEvent(type, id, label, action, detail, Objects.requireNonNull(actorId),
                clock.instant().truncatedTo(ChronoUnit.MICROS)));
    }

    private static String orNone(String value) {
        return value == null ? "aucun" : value;
    }
}
