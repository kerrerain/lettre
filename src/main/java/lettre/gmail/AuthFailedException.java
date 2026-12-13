package lettre.gmail;

/** Clean user-facing auth failure: missing client secret, declined consent, revoked token... */
public class AuthFailedException extends RuntimeException {

    public AuthFailedException(String message) {
        super(message);
    }

    public AuthFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
