package lettre.gmail;

/** Gmail API call failed. Carries the HTTP status when there is one, 0 for transport errors. */
public class GmailApiException extends RuntimeException {

    public final int status;

    public GmailApiException(int status, String detail) {
        super(detail);
        this.status = status;
    }

    public GmailApiException(int status, String detail, Throwable cause) {
        super(detail, cause);
        this.status = status;
    }

    public boolean isNotFound() {
        return status == 404;
    }
}
