package lettre.gmail;

import com.google.api.client.googleapis.batch.BatchRequest;
import com.google.api.client.googleapis.batch.json.JsonBatchCallback;
import com.google.api.client.googleapis.json.GoogleJsonError;
import com.google.api.client.http.HttpHeaders;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePartBody;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thin adapter over the generated Gmail client. Per-message calls go through
 * gmail.batch() so `latest` costs one HTTP round trip for all metadata fetches
 * and `get` one for its raw+full pair (Gmail has no bulk endpoint; batching
 * saves the round trips, not the quota units). Errors map to GmailApiException.
 */
public final class GoogleGmailClient implements GmailClient {

    private static final String USER = "me";

    private final Gmail gmail;

    public GoogleGmailClient(Gmail gmail) {
        this.gmail = gmail;
    }

    @Override
    public List<String> listRecentMessageIds(int limit) {
        try {
            ListMessagesResponse response = gmail.users().messages()
                    .list(USER)
                    .setMaxResults((long) limit)
                    .execute();
            List<String> ids = new ArrayList<>();
            if (response.getMessages() != null) {
                response.getMessages().forEach(m -> ids.add(m.getId()));
            }
            return ids;
        } catch (IOException e) {
            throw transport(e);
        }
    }

    @Override
    public List<Message> getMetadata(List<String> messageIds) {
        if (messageIds.isEmpty()) {
            return List.of();
        }
        Message[] results = new Message[messageIds.size()];
        AtomicReference<GoogleJsonError> failure = new AtomicReference<>();
        try {
            BatchRequest batch = gmail.batch();
            for (int i = 0; i < messageIds.size(); i++) {
                String id = messageIds.get(i);
                int index = i;
                gmail.users().messages()
                        .get(USER, id)
                        .setFormat("metadata")
                        .setMetadataHeaders(List.of("From", "Date", "Subject"))
                        .queue(batch, new JsonBatchCallback<Message>() {
                            @Override
                            public void onSuccess(Message message, HttpHeaders responseHeaders) {
                                results[index] = message;
                            }

                            @Override
                            public void onFailure(GoogleJsonError error, HttpHeaders responseHeaders) {
                                failure.compareAndSet(null, error);
                            }
                        });
            }
            batch.execute();
        } catch (IOException e) {
            throw transport(e);
        }
        throwIfFailed(failure);
        return List.of(results);
    }

    @Override
    public RawAndFull getRawAndFull(String messageId) {
        AtomicReference<byte[]> raw = new AtomicReference<>();
        AtomicReference<Message> full = new AtomicReference<>();
        AtomicReference<GoogleJsonError> failure = new AtomicReference<>();
        try {
            BatchRequest batch = gmail.batch();
            gmail.users().messages()
                    .get(USER, messageId)
                    .setFormat("raw")
                    .queue(batch, new JsonBatchCallback<Message>() {
                        @Override
                        public void onSuccess(Message message, HttpHeaders responseHeaders) {
                            raw.set(Payloads.decodeBase64Url(message.getRaw()));
                        }

                        @Override
                        public void onFailure(GoogleJsonError error, HttpHeaders responseHeaders) {
                            failure.compareAndSet(null, error);
                        }
                    });
            gmail.users().messages()
                    .get(USER, messageId)
                    .setFormat("full")
                    .queue(batch, new JsonBatchCallback<Message>() {
                        @Override
                        public void onSuccess(Message message, HttpHeaders responseHeaders) {
                            full.set(message);
                        }

                        @Override
                        public void onFailure(GoogleJsonError error, HttpHeaders responseHeaders) {
                            failure.compareAndSet(null, error);
                        }
                    });
            batch.execute();
        } catch (IOException e) {
            throw transport(e);
        }
        throwIfFailed(failure);
        if (raw.get() == null || full.get() == null) {
            throw new GmailApiException(0,
                    "call to Gmail failed: no response for id " + messageId);
        }
        return new RawAndFull(raw.get(), full.get());
    }

    @Override
    public byte[] getAttachment(String messageId, String attachmentId) {
        try {
            MessagePartBody body = gmail.users().messages()
                    .attachments()
                    .get(USER, messageId, attachmentId)
                    .execute();
            return Payloads.decodeBase64Url(body.getData());
        } catch (IOException e) {
            throw transport(e);
        }
    }

    private static void throwIfFailed(AtomicReference<GoogleJsonError> failure) {
        GoogleJsonError error = failure.get();
        if (error != null) {
            throw new GmailApiException(error.getCode(), error.getMessage());
        }
    }

    private static GmailApiException transport(IOException e) {
        return new GmailApiException(0, "call to Gmail failed: " + e.getMessage(), e);
    }
}
