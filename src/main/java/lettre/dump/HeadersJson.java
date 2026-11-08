package lettre.dump;

import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartHeader;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.time.Instant;

/** Renders headers.json from a format=full response: message metadata plus the MIME tree. */
final class HeadersJson {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private HeadersJson() {
    }

    static String of(Message message) {
        JsonObject root = new JsonObject();
        addString(root, "id", message.getId());
        addString(root, "threadId", message.getThreadId());
        addNumber(root, "sizeEstimate", message.getSizeEstimate());
        addString(root, "snippet", message.getSnippet());
        addString(root, "historyId", message.getHistoryId() == null ? null : message.getHistoryId().toString());
        Long internalDate = message.getInternalDate();
        addString(root, "internalDateRaw", internalDate == null ? null : internalDate.toString());
        addString(root, "internalDateIso", toIso(internalDate));

        if (message.getLabelIds() != null) {
            JsonArray labels = new JsonArray();
            message.getLabelIds().forEach(labels::add);
            root.add("labelIds", labels);
        }

        MessagePart payload = message.getPayload();
        if (payload != null) {
            JsonArray headers = new JsonArray();
            if (payload.getHeaders() != null) {
                for (MessagePartHeader header : payload.getHeaders()) {
                    JsonObject pair = new JsonObject();
                    addString(pair, "name", header.getName());
                    addString(pair, "value", header.getValue());
                    headers.add(pair);
                }
            }
            root.add("headers", headers);
            root.add("parts", partTree(payload));
        }
        return GSON.toJson(root);
    }

    /** Structural summary of the MIME tree: types, filenames, sizes, attachment ids. */
    private static JsonArray partTree(MessagePart part) {
        JsonArray array = new JsonArray();
        JsonObject node = new JsonObject();
        addString(node, "partId", part.getPartId());
        addString(node, "mimeType", part.getMimeType());
        addString(node, "filename", part.getFilename());
        if (part.getBody() != null) {
            addNumber(node, "size", part.getBody().getSize());
            addString(node, "attachmentId", part.getBody().getAttachmentId());
        }
        array.add(node);
        if (part.getParts() != null) {
            for (MessagePart child : part.getParts()) {
                array.addAll(partTree(child));
            }
        }
        return array;
    }

    private static String toIso(Long internalDate) {
        if (internalDate == null) {
            return null;
        }
        try {
            return Instant.ofEpochMilli(internalDate).toString();
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void addString(JsonObject object, String name, String value) {
        if (value != null) {
            object.addProperty(name, value);
        }
    }

    private static void addNumber(JsonObject object, String name, Number value) {
        if (value != null) {
            object.addProperty(name, value);
        }
    }
}
