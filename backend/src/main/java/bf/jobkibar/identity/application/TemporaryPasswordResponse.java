package bf.jobkibar.identity.application;

/** Seule réponse où le mot de passe provisoire apparaît : il n'est conservé nulle part en clair. */
public record TemporaryPasswordResponse(UserResponse user, String temporaryPassword) {

    @Override
    public String toString() {
        return "TemporaryPasswordResponse[user=" + user.id() + "]";
    }
}
