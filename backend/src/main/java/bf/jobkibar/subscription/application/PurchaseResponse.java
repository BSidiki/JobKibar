package bf.jobkibar.subscription.application;

/** @param checkoutUrl page du prestataire où payer */
public record PurchaseResponse(String reference, String checkoutUrl) {
}
