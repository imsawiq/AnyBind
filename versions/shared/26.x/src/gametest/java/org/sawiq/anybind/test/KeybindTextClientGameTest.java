package org.sawiq.anybind.test;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.network.chat.Component;
import org.sawiq.anybind.bind.Bind;
import org.sawiq.anybind.bind.Modifier;
import org.sawiq.anybind.bind.action.GameChatAction;
import org.sawiq.anybind.config.BindConfig;
import org.sawiq.anybind.gui.BindEditScreen;

import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicReference;

@SuppressWarnings("UnstableApiUsage")
public class KeybindTextClientGameTest implements FabricClientGameTest {

    private static final String NO_ID_UUID = "99999999-2222-3333-4444-555555555555";

    @Override
    public void runTest(ClientGameTestContext context) {
        Bind grimoire = new Bind("11111111-2222-3333-4444-555555555555", "Open Grimoire", "key.keyboard.g",
                EnumSet.noneOf(Modifier.class), new GameChatAction("/say grimoire"), true, false);
        grimoire.setKeybindId("OpenGrimoire");
        Bind withoutId = new Bind(NO_ID_UUID, "No id", "key.keyboard.j",
                EnumSet.of(Modifier.CTRL), new GameChatAction(""), true, false);
        context.runOnClient(client -> {
            BindConfig.get().addBind(grimoire);
            BindConfig.get().addBind(withoutId);
        });

        // since 26.3 key names follow the OS keyboard layout, so G is not always "G"
        String g = keyName(context, "key.keyboard.g");
        String h = keyName(context, "key.keyboard.h");
        String j = keyName(context, "key.keyboard.j");

        assertKeybindText(context, "anybind.OpenGrimoire", g);
        assertKeybindText(context, "anybind.opengrimoire", g);
        assertKeybindText(context, "anybind." + NO_ID_UUID, "Ctrl + " + j);
        assertKeybindText(context, "anybind.missing", "anybind.missing");
        if (!BindConfig.get().isKeybindIdTaken("OPENGRIMOIRE", withoutId)) {
            throw new AssertionError("duplicate keybind id was not detected");
        }

        AtomicReference<Component> lastMessage = new AtomicReference<>();
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> lastMessage.set(message));

        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            context.waitTicks(20);
            singleplayer.getServer().runCommand("tellraw @a [{\"text\":\"Press \"},"
                    + "{\"keybind\":\"anybind.OpenGrimoire\"},{\"text\":\" to open your Grimoire.\"}]");
            context.waitFor(client -> lastMessage.get() != null);
            assertEquals("Press " + g + " to open your Grimoire.", messageText(context, lastMessage));
            context.takeScreenshot("anybind-tellraw");

            context.runOnClient(client -> {
                grimoire.setKeyTranslation("key.keyboard.h");
                grimoire.getModifiers().add(Modifier.SHIFT);
            });
            lastMessage.set(null);
            singleplayer.getServer().runCommand("tellraw @a [{\"text\":\"Now \"},{\"keybind\":\"anybind.OpenGrimoire\"}]");
            context.waitFor(client -> lastMessage.get() != null);
            assertEquals("Now Shift + " + h, messageText(context, lastMessage));
            context.takeScreenshot("anybind-tellraw-rebound");
        }

        context.setScreen(() -> new BindEditScreen(null, grimoire));
        context.takeScreenshot("anybind-editor");
        context.setScreen(() -> null);
    }

    private static void assertKeybindText(ClientGameTestContext context, String keybind, String expected) {
        assertEquals(expected, context.computeOnClient(client -> Component.keybind(keybind).getString()));
    }

    private static String keyName(ClientGameTestContext context, String key) {
        return context.computeOnClient(client -> InputConstants.getKey(key).getDisplayName().getString());
    }

    private static String messageText(ClientGameTestContext context, AtomicReference<Component> message) {
        return context.computeOnClient(client -> message.get().getString());
    }

    private static void assertEquals(String expected, String actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("expected \"" + expected + "\" but got \"" + actual + "\"");
        }
    }
}
