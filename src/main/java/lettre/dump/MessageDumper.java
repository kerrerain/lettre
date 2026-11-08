package lettre.dump;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;

import lettre.cli.UsageException;
import lettre.gmail.GmailClient;
import lettre.gmail.Payloads;

/**
 * Writes the mail-<id>/ folder for `lettre get`:
 *
 *   message.eml     the format=raw bytes, untouched
 *   headers.json   parsed metadata from the format=full response
 *   body.txt/html  first text/plain and text/html leaf of the MIME tree
 *   attachments/   named parts (inline images included), decoded, collisions renamed
 */
public final class MessageDumper {

    private final GmailClient client;

    public MessageDumper(GmailClient client) {
        this.client = client;
    }

    public Path dump(String messageId, Path outDir) {
        if (Files.exists(outDir)) {
            throw new UsageException("output folder already exists, refusing to overwrite: "
                    + outDir + " (delete it or pass another --out)");
        }
        // fetch before touching the file system: a bad id must not leave an empty folder behind
        GmailClient.RawAndFull fetched = client.getRawAndFull(messageId);
        byte[] raw = fetched.raw();
        Message full = fetched.full();

        try {
            Path parent = outDir.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.createDirectory(outDir);
            Files.write(outDir.resolve("message.eml"), raw);
            Files.writeString(outDir.resolve("headers.json"), HeadersJson.of(full), StandardCharsets.UTF_8);
            writeExploded(messageId, full, outDir);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return outDir;
    }

    private void writeExploded(String messageId, Message full, Path outDir) throws IOException {
        MessagePart payload = full.getPayload();
        if (payload == null) {
            return;
        }
        Path attachmentsDir = outDir.resolve("attachments");
        Set<String> usedNames = new HashSet<>();
        boolean plainWritten = false;
        boolean htmlWritten = false;
        int syntheticSeq = 0;

        for (MessagePart part : leafParts(payload)) {
            String mimeType = part.getMimeType() == null ? "" : part.getMimeType().toLowerCase(Locale.ROOT);
            if (Payloads.isBodyCandidate(part)) {
                if (mimeType.equals("text/plain") && !plainWritten) {
                    writeBody(outDir.resolve("body.txt"), part);
                    plainWritten = true;
                    continue;
                }
                if (mimeType.equals("text/html") && !htmlWritten) {
                    writeBody(outDir.resolve("body.html"), part);
                    htmlWritten = true;
                    continue;
                }
            }
            byte[] bytes = attachmentBytes(messageId, part);
            if (!Files.isDirectory(attachmentsDir)) {
                Files.createDirectory(attachmentsDir);
            }
            Path target = attachmentsDir.resolve(uniqueName(usedNames, displayName(part, ++syntheticSeq)));
            Files.write(target, bytes);
        }
    }

    private void writeBody(Path target, MessagePart part) throws IOException {
        byte[] bytes = Payloads.decodeBase64Url(Payloads.bodyData(part));
        String contentType = Payloads.header(part, "Content-Type");
        Files.writeString(target, new String(bytes, Payloads.charsetOf(contentType)), StandardCharsets.UTF_8);
    }

    private byte[] attachmentBytes(String messageId, MessagePart part) {
        if (Payloads.bodyData(part) != null) {
            return Payloads.decodeBase64Url(Payloads.bodyData(part));
        }
        String attachmentId = Payloads.bodyAttachmentId(part);
        if (attachmentId != null) {
            return client.getAttachment(messageId, attachmentId);
        }
        return new byte[0];
    }

    /**
     * Depth-first leaf collection. A part with a filename (typical for an attached .eml) is a
     * leaf even when it has children; unnamed containers are descended into.
     */
    private static List<MessagePart> leafParts(MessagePart root) {
        List<MessagePart> leaves = new ArrayList<>();
        collect(root, leaves);
        return leaves;
    }

    private static void collect(MessagePart part, List<MessagePart> leaves) {
        if (part.getFilename() == null && part.getParts() != null && !part.getParts().isEmpty()) {
            for (MessagePart child : part.getParts()) {
                collect(child, leaves);
            }
            return;
        }
        leaves.add(part);
    }

    private static String displayName(MessagePart part, int syntheticSeq) {
        String filename = part.getFilename();
        if (filename != null && !filename.isEmpty()) {
            return sanitize(filename);
        }
        String id = part.getPartId() != null ? part.getPartId() : String.valueOf(syntheticSeq);
        return "part-" + id + "." + extensionOf(part.getMimeType());
    }

    /** Simple filesystem-safety pass: no separators, no control characters, no dot-dots. */
    private static String sanitize(String filename) {
        String cleaned = filename.replace('\\', '/');
        int slash = cleaned.lastIndexOf('/');
        if (slash >= 0) {
            cleaned = cleaned.substring(slash + 1);
        }
        cleaned = cleaned.replace("..", "__");
        cleaned = cleaned.replaceAll("[\\x00-\\x1f\"*/:<>?\\\\|]", "_").trim();
        return cleaned.isEmpty() ? "unnamed" : cleaned;
    }

    /** name collision within the same folder: "a.pdf" then "a-2.pdf", "a-3.pdf", ... */
    private static String uniqueName(Set<String> used, String desired) {
        if (used.add(desired.toLowerCase(Locale.ROOT))) {
            return desired;
        }
        int dot = desired.lastIndexOf('.');
        String stem = dot > 0 ? desired.substring(0, dot) : desired;
        String extension = dot > 0 ? desired.substring(dot) : "";
        int counter = 2;
        while (!used.add((stem + "-" + counter + extension).toLowerCase(Locale.ROOT))) {
            counter++;
        }
        return stem + "-" + counter + extension;
    }

    private static String extensionOf(String mimeType) {
        if (mimeType == null) {
            return "bin";
        }
        String subtype = mimeType.toLowerCase(Locale.ROOT);
        subtype = subtype.contains("/") ? subtype.substring(subtype.indexOf('/') + 1) : subtype;
        if (subtype.equals("rfc822")) {
            return "eml";
        }
        return subtype.matches("[a-z0-9]{1,10}") ? subtype : "bin";
    }
}
