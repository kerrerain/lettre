package lettre.gmail;

import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartHeader;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/** Helpers shared by the API clients and the exploded dumper. */
public final class Payloads {

    private Payloads() {
    }

    /**
     * Decodes the base64url strings Gmail hands out. Lenient about the quirks seen in the wild:
     * embedded whitespace, standard-alphabet characters and missing padding.
     */
    public static byte[] decodeBase64Url(String data) {
        if (data == null) {
            return new byte[0];
        }
        String cleaned = data.replaceAll("\\s", "");
        // Gmail documents base64url, but some payloads still use the standard alphabet.
        cleaned = cleaned.replace('+', '-').replace('/', '_');
        try {
            return Base64.getUrlDecoder().decode(cleaned);
        } catch (IllegalArgumentException e) {
            throw new GmailApiException(0, "invalid base64 payload from Gmail: " + e.getMessage(), e);
        }
    }

    /** First value of a header (case-insensitive name), or null. */
    public static String header(MessagePart part, String name) {
        if (part == null || part.getHeaders() == null) {
            return null;
        }
        for (MessagePartHeader header : part.getHeaders()) {
            if (header.getName() != null && header.getName().equalsIgnoreCase(name)) {
                return header.getValue();
            }
        }
        return null;
    }

    /**
     * Charset parameter of a Content-Type header value, e.g. "ISO-8859-1" out of
     * "text/plain; charset=ISO-8859-1". Falls back to UTF-8 when absent, quoted or unsupported.
     */
    public static Charset charsetOf(String contentType) {
        if (contentType != null) {
            for (String param : contentType.split(";")) {
                String[] kv = param.split("=", 2);
                if (kv.length == 2 && kv[0].trim().equalsIgnoreCase("charset")) {
                    String name = kv[1].trim().replace("\"", "");
                    try {
                        return Charset.forName(name);
                    } catch (Exception ignored) {
                        // unknown charset: decoding as UTF-8 is safer than collapsing the part
                    }
                }
            }
        }
        return StandardCharsets.UTF_8;
    }

    /** True when the part is a multipart/* node with children. */
    public static boolean isMultipart(MessagePart part) {
        String mimeType = part.getMimeType() == null ? "" : part.getMimeType();
        return mimeType.toLowerCase(Locale.ROOT).startsWith("multipart/") && part.getParts() != null;
    }

    /**
     * Leaf text/plain or text/html parts carry the body directly. Parts with a filename or an
     * attachmentId are attachments (inline images included) even when their type is text/*.
     */
    public static boolean isBodyCandidate(MessagePart part) {
        String mimeType = part.getMimeType() == null ? "" : part.getMimeType().toLowerCase(Locale.ROOT);
        return (mimeType.equals("text/plain") || mimeType.equals("text/html"))
                && part.getFilename() == null
                && bodyAttachmentId(part) == null;
    }

    public static String bodyData(MessagePart part) {
        return part.getBody() == null ? null : part.getBody().getData();
    }

    public static String bodyAttachmentId(MessagePart part) {
        return part.getBody() == null ? null : part.getBody().getAttachmentId();
    }

    public static List<MessagePart> children(MessagePart part) {
        return part.getParts() == null ? List.of() : part.getParts();
    }
}
