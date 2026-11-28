package com.example.fakemoney;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class FakeMoneyClient implements ClientModInitializer {

    // Fake balance - exists only on your client
    public static double balance = 0;

    private static KeyBinding openKey;

    @Override
    public void onInitializeClient() {
        // 1.21.9+ requires a keybinding category
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("fakemoney", "main"));
        openKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.fakemoney.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_N, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) {
                client.setScreen(new BalScreen());
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {

            // /bal  -> shows balance
            // /bal set 1000 -> sets fake balance
            dispatcher.register(ClientCommandManager.literal("bal")
                    .executes(ctx -> {
                        ctx.getSource().sendFeedback(Text.literal("Balance: $" + fmt(balance)));
                        return 1;
                    })
                    .then(ClientCommandManager.literal("set")
                            .then(ClientCommandManager.argument("amount", DoubleArgumentType.doubleArg(0))
                                    .executes(ctx -> {
                                        balance = DoubleArgumentType.getDouble(ctx, "amount");
                                        ctx.getSource().sendFeedback(Text.literal("Balance set to $" + fmt(balance)));
                                        return 1;
                                    }))));

            // /pay <user> <amount> -> only shows a message, nothing is sent to the server
            dispatcher.register(ClientCommandManager.literal("pay")
                    .then(ClientCommandManager.argument("user", StringArgumentType.word())
                            .then(ClientCommandManager.argument("amount", DoubleArgumentType.doubleArg(0))
                                    .executes(ctx -> {
                                        String user = StringArgumentType.getString(ctx, "user");
                                        double amount = DoubleArgumentType.getDouble(ctx, "amount");
                                        if (amount > balance) {
                                            ctx.getSource().sendFeedback(Text.literal("You don't have enough money."));
                                            return 0;
                                        }
                                        balance -= amount;
                                        ctx.getSource().sendFeedback(Text.literal("You paid " + user + " $" + fmt(amount) + "."));
                                        return 1;
                                    }))));
        });
    }

    static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format("%.2f", v);
    }

    // Simple screen opened with N
    public static class BalScreen extends Screen {
        protected BalScreen() {
            super(Text.literal("Balance"));
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            super.render(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.literal("Balance: $" + fmt(balance)), this.width / 2, this.height / 2, 0xFFFFFFFF);
        }
    }
}
