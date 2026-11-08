package lettre.cli;

public final class ExitCodes {

    private ExitCodes() {
    }

    public static final int OK = 0;
    /** file system trouble while writing the output folder. */
    public static final int IO_ERROR = 1;
    /** Gmail API call failed (404 included). */
    public static final int API_ERROR = 2;
    /** OAuth: missing secret, expired token, declined consent. */
    public static final int AUTH_ERROR = 3;
    /** user-side problem: existing output folder, unreachable request. */
    public static final int USAGE_ERROR = 4;
}
