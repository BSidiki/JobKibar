package bf.jobkibar.payment.application;

import bf.jobkibar.payment.domain.PaymentMethod;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpHeaders;

/**
 * Agrégateur Mobile Money. Une implémentation par prestataire ; {@code jobkibar.payment.provider} désigne celle qui reçoit
 * les nouveaux paiements. Une panne se signale par une exception.
 */
public interface MobileMoneyProvider {

    /** Nom court et définitif, enregistré avec chaque paiement et présent dans l'adresse de notification. */
    String code();

    /** Moyens de paiement acceptés, dans l'ordre où les proposer. */
    List<PaymentMethod> methods();

    /** Crée la transaction chez le prestataire et renvoie la page où le client paie. */
    Checkout open(PaymentOrder order);

    /**
     * Authentifie une notification et en extrait la référence JobKibar ; vide si elle est illisible ou non authentique.
     * Le statut qu'elle annonce est ignoré : {@link #check} fait foi.
     */
    Optional<String> referenceIn(String body, HttpHeaders headers);

    /** Demande au prestataire l'état réel de la transaction. */
    Transaction check(String token);

    /** @param url adresse de la page de paiement */
    record Checkout(String token, String url) {
    }
}
