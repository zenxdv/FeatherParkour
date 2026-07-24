package dev.featherparkour.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class PluginStateControllerTest {
    @Test
    void acceptsExpectedTransitions() {
        final PluginStateController controller = new PluginStateController();

        controller.transition(PluginState.NEW, PluginState.STARTING);
        controller.transition(PluginState.STARTING, PluginState.READY);

        assertEquals(PluginState.READY, controller.current());
        assertTrue(controller.isReady());
    }

    @Test
    void rejectsUnexpectedTransitions() {
        final PluginStateController controller = new PluginStateController();

        assertThrows(
                IllegalStateException.class,
                () -> controller.transition(PluginState.READY, PluginState.STOPPING));
        assertEquals(PluginState.NEW, controller.current());
        assertFalse(controller.isReady());
    }
}
