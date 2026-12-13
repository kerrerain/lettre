package lettre.dump;

/** Bad usage the tool can diagnose itself, e.g. the target folder already exists. */
public class UsageException extends RuntimeException {

    public UsageException(String message) {
        super(message);
    }
}
