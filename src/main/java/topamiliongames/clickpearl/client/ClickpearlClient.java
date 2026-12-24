package topamiliongames.clickpearl.client;

// 1.21.11 port of ClickPearl by Topamiliongames (MIT).
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

public final class ClickpearlClient implements ClientModInitializer {
    private static KeyBinding throwKey;
    private static int restoreMain = -1;
    private static int restoreHotbar = -1;
    private static int restoreTicks = 0;

    @Override
    public void onInitializeClient() {
        throwKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.clickpearl.throw_pearl", InputUtil.Type.MOUSE,
                GLFW.GLFW_MOUSE_BUTTON_MIDDLE, KeyBinding.Category.GAMEPLAY));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (throwKey.wasPressed()) {
                if (client.player != null) throwPearl(client);
            }
            if (client.player != null && client.interactionManager != null
                    && restoreTicks > 0 && --restoreTicks == 0) {
                restore(client);
            }
        });
    }

    private static void throwPearl(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null) return;
        PlayerInventory inv = client.player.getInventory();
        int current = inv.getSelectedSlot();

        int pearl = -1;
        for (int i = 0; i < inv.getMainStacks().size(); i++) {
            if (inv.getMainStacks().get(i).isOf(Items.ENDER_PEARL)) {
                pearl = i;
                break;
            }
        }
        if (pearl == -1) return;
        if (pearl <= 8) {
            usePearl(client, current, pearl);
            return;
        }

        // Pearl is in the inventory: swap it into the hotbar, throw, swap back.
        int hotbar = -1;
        for (int i = 0; i < 9; i++) {
            if (i != current && inv.getMainStacks().get(i).isEmpty()) {
                hotbar = i;
                break;
            }
        }
        if (hotbar == -1) hotbar = (current + 1) % 9;

        swap(client, pearl, hotbar);
        usePearl(client, current, hotbar);
        restoreMain = pearl;
        restoreHotbar = hotbar;
        restoreTicks = 2;
    }

    private static void swap(MinecraftClient client, int mainSlot, int hotbar) {
        int screenSlot = mainSlot <= 8 ? 36 + mainSlot : mainSlot;
        client.interactionManager.clickSlot(client.player.playerScreenHandler.syncId,
                screenSlot, hotbar, SlotActionType.SWAP, client.player);
    }

    private static void usePearl(MinecraftClient client, int current, int slot) {
        var network = client.player.networkHandler;
        network.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        network.sendPacket(new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, 0,
                client.player.getYaw(), client.player.getPitch()));
        network.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
        network.sendPacket(new UpdateSelectedSlotC2SPacket(current));
    }

    private static void restore(MinecraftClient client) {
        if (restoreMain < 0 || restoreHotbar < 0) return;
        swap(client, restoreMain, restoreHotbar);
        restoreMain = -1;
        restoreHotbar = -1;
    }
}
