package lettre.gmail;

import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePartBody;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory GmailClient fed with fixed API JSON payloads (the exact response bodies Gmail
 * returns). Any message, format or attachment without a fixture answers 404, like the real API.
 * Test seam: drive the picocli commands against it, no network, no mocking framework.
 */
public final class JsonGmailClient implements GmailClient {

    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();

    private String listResponseJson = "{\"messages\":[],\"resultSizeEstimate\":0}";
    private final Map<String, String> metadataJson = new HashMap<>();
    private final Map<String, String> fullJson = new HashMap<>();
    private final Map<String, String> rawJson = new HashMap<>();
    private final Map<String, String> attachmentJson = new HashMap<>();

    public JsonGmailClient listResponse(String json) {
        this.listResponseJson = json;
        return this;
    }

    public JsonGmailClient metadata(String messageId, String json) {
        metadataJson.put(messageId, json);
        return this;
    }

    public JsonGmailClient full(String messageId, String json) {
        fullJson.put(messageId, json);
        return this;
    }

    public JsonGmailClient raw(String messageId, String json) {
        rawJson.put(messageId, json);
        return this;
    }

    public JsonGmailClient attachment(String messageId, String attachmentId, String json) {
        attachmentJson.put(messageId + "/" + attachmentId, json);
        return this;
    }

    @Override
    public List<String> listRecentMessageIds(int limit) {
        ListMessagesResponse response =
                parse(listResponseJson, ListMessagesResponse.class, "/");
        List<String> ids = new ArrayList<>();
        if (response.getMessages() != null) {
            response.getMessages().stream().limit(limit).forEach(m -> ids.add(m.getId()));
        }
        return ids;
    }

    @Override
    public List<Message> getMetadata(List<String> messageIds) {
        List<Message> messages = new ArrayList<>(messageIds.size());
        for (String messageId : messageIds) {
            messages.add(getMetadata(messageId));
        }
        return messages;
    }

    private Message getMetadata(String messageId) {
        String json = metadataJson.containsKey(messageId)
                ? metadataJson.get(messageId)
                : fullJson.get(messageId);
        if (json == null) {
            throw notFound("messages.get format=metadata id=" + messageId);
        }
        return parse(json, Message.class, messageId);
    }

    @Override
    public RawAndFull getRawAndFull(String messageId) {
        String rawFixture = rawJson.get(messageId);
        if (rawFixture == null) {
            throw notFound("messages.get format=raw id=" + messageId);
        }
        String fullFixture = fullJson.get(messageId);
        if (fullFixture == null) {
            throw notFound("messages.get format=full id=" + messageId);
        }
        Message raw = parse(rawFixture, Message.class, messageId);
        Message full = parse(fullFixture, Message.class, messageId);
        return new RawAndFull(Payloads.decodeBase64Url(raw.getRaw()), full);
    }

    @Override
    public byte[] getAttachment(String messageId, String attachmentId) {
        String json = attachmentJson.get(messageId + "/" + attachmentId);
        if (json == null) {
            throw notFound("attachments.get id=" + messageId + "/" + attachmentId);
        }
        MessagePartBody body = parse(json, MessagePartBody.class, messageId + "/" + attachmentId);
        return Payloads.decodeBase64Url(body.getData());
    }

    private static GmailApiException notFound(String what) {
        return new GmailApiException(404, "no such resource: " + what);
    }

    private static <T> T parse(String json, Class<T> type, String what) {
        try {
            return JSON_FACTORY.fromString(json, type);
        } catch (Exception e) {
            throw new IllegalStateException("bad fixture JSON for " + what, e);
        }
    }
}
