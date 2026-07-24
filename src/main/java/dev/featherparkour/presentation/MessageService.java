package dev.featherparkour.presentation;

import dev.featherparkour.config.ConfigManager;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;

/** Renders all user-facing text through MiniMessage and the active language snapshot. */
public final class MessageService {
    private final ConfigManager configManager;
    private final MiniMessage miniMessage;

    public MessageService(final ConfigManager configManager, final MiniMessage miniMessage) {
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.miniMessage = Objects.requireNonNull(miniMessage, "miniMessage");
    }

    /** Sends a scalar language message. */
    public void send(
            final CommandSender audience,
            final String key,
            final TagResolver... resolvers) {
        audience.sendMessage(render(key, resolvers));
    }

    /** Sends every line in a list-valued language message. */
    public void sendList(
            final CommandSender audience,
            final String key,
            final TagResolver... resolvers) {
        for (final Component line : renderList(key, resolvers)) {
            audience.sendMessage(line);
        }
    }

    /** Renders a scalar language message. */
    public Component render(final String key, final TagResolver... resolvers) {
        final String input = this.configManager.snapshot().language().message(key);
        return this.miniMessage.deserialize(input, combinedResolvers(resolvers));
    }

    /** Renders a list-valued language message. */
    public List<Component> renderList(final String key, final TagResolver... resolvers) {
        final TagResolver combined = combinedResolvers(resolvers);
        return this.configManager.snapshot().language().messageList(key).stream()
                .map(line -> this.miniMessage.deserialize(line, combined))
                .toList();
    }

    private TagResolver combinedResolvers(final TagResolver... resolvers) {
        final String prefix = this.configManager.snapshot().language().message("prefix");
        return TagResolver.builder()
                .resolver(Placeholder.parsed("prefix", prefix))
                .resolvers(resolvers)
                .build();
    }
}
