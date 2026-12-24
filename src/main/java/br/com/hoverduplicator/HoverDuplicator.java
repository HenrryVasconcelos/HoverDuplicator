package br.com.hoverduplicator;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

@Mod(modid = HoverDuplicator.MODID, name = "Hover Duplicator", version = "1.0.0", acceptedMinecraftVersions = "[1.12.2]")
public class HoverDuplicator {
    public static final String MODID = "hoverduplicator";
    private static final SimpleNetworkWrapper NET = NetworkRegistry.INSTANCE.newSimpleChannel(MODID);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        NET.registerMessage(DuplicateHandler.class, DuplicateMessage.class, 0, Side.SERVER);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (FMLCommonHandler.instance().getSide().isClient()) ClientHooks.init();
    }

    public static class DuplicateMessage implements IMessage {
        private int slot;
        private int windowId;
        public DuplicateMessage() {}
        public DuplicateMessage(int slot, int windowId) { this.slot = slot; this.windowId = windowId; }
        @Override public void fromBytes(ByteBuf buf) { slot = buf.readInt(); windowId = buf.readInt(); }
        @Override public void toBytes(ByteBuf buf) { buf.writeInt(slot); buf.writeInt(windowId); }
    }

    public static class DuplicateHandler implements IMessageHandler<DuplicateMessage, IMessage> {
        @Override public IMessage onMessage(DuplicateMessage msg, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                Container container = player.openContainer;
                if (container == null || container.windowId != msg.windowId) return;
                if (msg.slot < 0 || msg.slot >= container.inventorySlots.size()) return;
                Slot slot = container.getSlot(msg.slot);
                if (slot.inventory != player.inventory || !slot.getHasStack()) return;
                ItemStack original = slot.getStack();
                if (original.isEmpty()) return;
                ItemStack duplicate = original.copy();
                // Never exceed normal stack limits; insert into available player inventory space.
                player.inventory.addItemStackToInventory(duplicate);
                player.inventory.markDirty();
                container.detectAndSendChanges();
            });
            return null;
        }
    }

    @SideOnly(Side.CLIENT)
    public static class ClientHooks {
        private static KeyBinding key;
        static void init() {
            key = new KeyBinding("Duplicar item sob o mouse", Keyboard.KEY_Z, "Hover Duplicator");
            ClientRegistry.registerKeyBinding(key);
            MinecraftForge.EVENT_BUS.register(new ClientHooks());
        }
        @SubscribeEvent public void onKeyboard(GuiScreenEvent.KeyboardInputEvent.Pre event) {
            if (!(event.getGui() instanceof GuiContainer)) return;
            if (!Keyboard.getEventKeyState() || Keyboard.getEventKey() != key.getKeyCode()) return;
            GuiContainer gui = (GuiContainer) event.getGui();
            Container container = gui.inventorySlots;
            Minecraft mc = Minecraft.getMinecraft();
            int width = mc.displayWidth;
            int height = mc.displayHeight;
            int mouseX = Mouse.getX() * gui.width / width;
            int mouseY = gui.height - Mouse.getY() * gui.height / height - 1;
            int left = ObfuscationReflectionHelper.getPrivateValue(GuiContainer.class, gui, "field_147003_i");
            int top = ObfuscationReflectionHelper.getPrivateValue(GuiContainer.class, gui, "field_147009_r");
            for (Slot slot : container.inventorySlots) {
                if (slot.inventory != mc.player.inventory || !slot.getHasStack()) continue;
                int x = left + slot.xPos;
                int y = top + slot.yPos;
                if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                    NET.sendToServer(new DuplicateMessage(slot.slotNumber, container.windowId));
                    return;
                }
            }
        }
    }
}
