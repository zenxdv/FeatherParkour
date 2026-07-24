package dev.featherparkour.config;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Immutable language-message snapshot loaded from lang.yml. */
public record LanguageBundle(Map<String, String> messages, Map<String, List<String>> messageLists) {
    public LanguageBundle {
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(messageLists, "messageLists");
        messages = Map.copyOf(messages);
        messageLists = messageLists.entrySet().stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey,
                        entry -> List.copyOf(entry.getValue())));
    }

    /** Returns a required scalar message. */
    public String message(final String key) {
        final String value = this.messages.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Unknown language key: " + key);
        }
        return value;
    }

    /** Returns a required list message. */
    public List<String> messageList(final String key) {
        final List<String> value = this.messageLists.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Unknown language list key: " + key);
        }
        return value;
    }
}
