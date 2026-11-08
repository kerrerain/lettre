package lettre.gmail;

import com.google.api.services.gmail.model.Message;

import java.util.List;

/**
 * The slice of the Gmail API the tool uses, shaped to avoid N+1 round trips:
 * messages.list, one batched metadata call for many ids, one batched raw+full
 * call per message, attachments.get.
 */
public interface GmailClient extends AutoCloseable {

    /** ids of the most recent messages, newest first. */
    List<String> listRecentMessageIds(int limit);

    /** format=metadata for several messages in one round trip; result order matches the ids. */
    List<Message> getMetadata(List<String> messageIds);

    /** format=raw and format=full for one message in one round trip. */
    RawAndFull getRawAndFull(String messageId);

    /**
     * Attachment body via attachments.get. Needed even after format=full:
     * full only carries the attachmentId, not the content.
     */
    byte[] getAttachment(String messageId, String attachmentId);

    /** Raw RFC2822 bytes and the parsed-full shape of the same message. */
    record RawAndFull(byte[] raw, Message full) {
    }

    @Override
    default void close() {
    }
}
