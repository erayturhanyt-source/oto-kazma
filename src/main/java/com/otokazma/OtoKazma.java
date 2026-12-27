package com.otokazma;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

public class OtoKazma implements ClientModInitializer {
    private boolean active = false;

    @Override
    public void onInitializeClient() {
        KeyMapping key = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("Oto Kazma", InputConstants.KEY_L, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) {
                active = !active;
                if (!active) mc.options.keyAttack.setDown(false);
                if (mc.player != null) {
                    mc.player.sendSystemMessage(Component.literal(active ? "§aOto kazma açık" : "§cOto kazma kapalı"));
                }
            }
            if (mc.level == null) active = false;
            if (active) mc.options.keyAttack.setDown(true);
        });
    }
}
