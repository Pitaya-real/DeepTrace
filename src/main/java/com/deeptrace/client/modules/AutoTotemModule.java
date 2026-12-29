package com.deeptrace.client.modules;

import com.deeptrace.client.module.Category;
import com.deeptrace.client.module.Module;
import com.deeptrace.client.setting.BooleanSetting;
import com.deeptrace.client.setting.NumberSetting;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Items;

public class AutoTotemModule extends Module {
    private final NumberSetting delay = add(new NumberSetting("Độ trễ (tick)", 4, 1, 40, 1));
    private final BooleanSetting reserve = add(new BooleanSetting("Nạp ô dự phòng", true));
    private final NumberSetting reserveSlot = add(new NumberSetting("Ô dự phòng (1-9)", 9, 1, 9, 1));
    private int cooldown;

    public AutoTotemModule() {
        super("autototem", "Vật tổ tự động", "Trang bị vật tổ ở tay phụ và nạp ô dự phòng", Category.SURVIVAL, -1);
    }

    @Override
    public void onTick() {
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (mc.gameMode == null || mc.player.isSpectator() || !mc.player.isAlive()) return;
        InventoryMenu menu = mc.player.inventoryMenu;
        // Không can thiệp khi đang mở rương hoặc đang cầm đồ trên con trỏ
        if (mc.player.containerMenu != menu || !menu.getCarried().isEmpty()) return;

        // Slot của InventoryMenu: 9-35 túi đồ, 36-44 hotbar. Nút 40 = đổi với tay phụ.
        if (!mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            int source = find(menu, 9, 44);
            if (source >= 0) swap(menu, source, 40);
        } else if (reserve.value) {
            int hotbar = reserveSlot.asInt() - 1;
            if (!menu.getSlot(36 + hotbar).getItem().is(Items.TOTEM_OF_UNDYING)) {
                int source = find(menu, 9, 35);
                if (source >= 0) swap(menu, source, hotbar);
            }
        }
    }

    private int find(InventoryMenu menu, int from, int to) {
        for (int i = from; i <= to; i++) {
            if (menu.getSlot(i).getItem().is(Items.TOTEM_OF_UNDYING)) return i;
        }
        return -1;
    }

    private void swap(InventoryMenu menu, int slot, int button) {
        mc.gameMode.handleInventoryMouseClick(menu.containerId, slot, button, ClickType.SWAP, mc.player);
        cooldown = delay.asInt();
    }
}
