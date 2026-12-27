package com.otokazma;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class OtoKazma implements ClientModInitializer {
    private boolean active = false;     // L: düz kazma
    private boolean areaMode = false;   // J: alan kazma
    private boolean pressing = false;   // alan modu tuş basıyor mu
    private BlockPos corner1, corner2;
    private int depth = 1;

    @Override
    public void onInitializeClient() {
        KeyMapping key = key("Oto Kazma", InputConstants.KEY_L);
        KeyMapping cornerKey = key("Alan Kose Sec", InputConstants.KEY_U);
        KeyMapping areaKey = key("Alan Kazmaya Basla", InputConstants.KEY_J);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) ->
            dispatcher.register(ClientCommands.literal("derinlik")
                .then(ClientCommands.argument("blok", IntegerArgumentType.integer(1, 64))
                    .executes(c -> {
                        depth = IntegerArgumentType.getInteger(c, "blok");
                        c.getSource().sendFeedback(Component.literal("§aDerinlik: " + depth));
                        return 1;
                    }))));

        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            if (corner1 == null) return;
            AABB box = corner2 == null ? new AABB(corner1)
                : new AABB(minX(), bottom(), minZ(), maxX() + 1, top() + 1, maxZ() + 1);
            Gizmos.cuboid(box, GizmoStyle.stroke(0xFF33FF33)).setAlwaysOnTop();
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null || mc.player == null) {
                active = false;
                areaMode = false;
                corner1 = corner2 = null;
                return;
            }
            while (key.consumeClick()) {
                active = !active;
                areaMode = false;
                if (!active) mc.options.keyAttack.setDown(false);
                say(mc, active ? "§aOto kazma açık" : "§cOto kazma kapalı");
            }
            while (cornerKey.consumeClick()) selectCorner(mc);
            while (areaKey.consumeClick()) {
                if (areaMode) {
                    stop(mc, "§cAlan kazma durdu");
                } else if (corner2 == null) {
                    say(mc, "§cÖnce U ile iki köşe seç");
                } else {
                    areaMode = true;
                    active = false;
                    say(mc, "§aAlan kazma başladı");
                }
            }
            if (active) mc.options.keyAttack.setDown(true);
            if (areaMode) mineArea(mc);
        });
    }

    private static KeyMapping key(String name, int code) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, code, KeyMapping.Category.MISC));
    }

    private static void say(Minecraft mc, String text) {
        mc.player.sendSystemMessage(Component.literal(text));
    }

    private void selectCorner(Minecraft mc) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            say(mc, "§cBir bloğa bak");
            return;
        }
        if (areaMode) stop(mc, "§cAlan kazma durdu");
        if (corner1 == null || corner2 != null) {
            corner1 = hit.getBlockPos();
            corner2 = null;
            say(mc, "§a1. köşe seçildi, 2. köşeye bakıp U'ya bas");
        } else {
            corner2 = hit.getBlockPos();
            say(mc, "§a2. köşe seçildi. /derinlik sayı yaz, sonra J'ye bas");
        }
    }

    private int minX() { return Math.min(corner1.getX(), corner2.getX()); }
    private int maxX() { return Math.max(corner1.getX(), corner2.getX()); }
    private int minZ() { return Math.min(corner1.getZ(), corner2.getZ()); }
    private int maxZ() { return Math.max(corner1.getZ(), corner2.getZ()); }
    private int top() { return Math.max(corner1.getY(), corner2.getY()); }
    private int bottom() { return top() - depth + 1; }

    private boolean inArea(BlockPos p) {
        return p.getX() >= minX() && p.getX() <= maxX() && p.getZ() >= minZ() && p.getZ() <= maxZ()
            && p.getY() >= bottom() && p.getY() <= top();
    }

    private void stop(Minecraft mc, String text) {
        areaMode = false;
        pressing = false;
        mc.options.keyAttack.setDown(false);
        mc.options.keyUp.setDown(false);
        mc.options.keyJump.setDown(false);
        say(mc, text);
    }

    // kazılacak blok mu: hava, sıvı, kırılmaz ya da lava komşusu olmasın
    private boolean mineable(Minecraft mc, BlockPos p) {
        BlockState state = mc.level.getBlockState(p);
        if (state.isAir() || !state.getFluidState().isEmpty()) return false;
        if (state.getDestroySpeed(mc.level, p) < 0) return false;
        for (BlockPos n : new BlockPos[] {p.above(), p.below(), p.north(), p.south(), p.east(), p.west()}) {
            if (mc.level.getBlockState(n).is(Blocks.LAVA)) return false;
        }
        return true;
    }

    private void mineArea(Minecraft mc) {
        var tool = mc.player.getMainHandItem();
        if (tool.isDamageableItem() && tool.getMaxDamage() - tool.getDamageValue() < 10) {
            stop(mc, "§cKazman kırılmak üzere, durdum");
            return;
        }
        mc.options.keyUp.setDown(false);
        mc.options.keyJump.setDown(false);

        List<BlockPos> left = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(minX(), bottom(), minZ(), maxX(), top(), maxZ())) {
            if (mineable(mc, p)) left.add(p.immutable());
        }
        if (left.isEmpty()) {
            stop(mc, "§aAlan bitti (lava yanındaki bloklar bırakıldı)");
            return;
        }

        // önce üst katman, sonra en yakın
        Vec3 eye = mc.player.getEyePosition();
        left.sort(Comparator.<BlockPos>comparingInt(p -> -p.getY())
            .thenComparingDouble(p -> eye.distanceToSqr(Vec3.atCenterOf(p))));

        double reach = mc.player.blockInteractionRange();
        for (BlockPos p : left) {
            Vec3 target = Vec3.atCenterOf(p);
            if (eye.distanceTo(target) > reach) continue;
            look(mc, eye, target);
            if (mc.player.pick(reach, 1.0f, false) instanceof BlockHitResult hit
                    && hit.getType() == HitResult.Type.BLOCK
                    && inArea(hit.getBlockPos()) && mineable(mc, hit.getBlockPos())) {
                pressing = true;
                mc.options.keyAttack.setDown(true);
                return;
            }
        }

        // uzanamıyorsa en yakın bloğa doğru yürü
        if (pressing) {
            mc.options.keyAttack.setDown(false);
            pressing = false;
        }
        Vec3 goal = Vec3.atCenterOf(left.get(0));
        look(mc, eye, new Vec3(goal.x, eye.y, goal.z));
        double dx = goal.x - eye.x, dz = goal.z - eye.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1) {
            stop(mc, "§eKalan bloklara ulaşamıyorum, yaklaşıp J'ye tekrar bas");
            return;
        }
        BlockPos ahead = BlockPos.containing(mc.player.getX() + dx / len, mc.player.getY(), mc.player.getZ() + dz / len);
        if (danger(mc, ahead)) {
            stop(mc, "§eÖnümde lava ya da uçurum var, durdum");
            return;
        }
        mc.options.keyUp.setDown(true);
        if (mc.player.horizontalCollision) mc.options.keyJump.setDown(true);
    }

    // önde lava var mı ya da 3 bloktan derin boşluk mu
    private boolean danger(Minecraft mc, BlockPos ahead) {
        for (int i = 0; i <= 3; i++) {
            BlockState s = mc.level.getBlockState(ahead.below(i));
            if (s.is(Blocks.LAVA)) return true;
            if (i > 0 && !s.isAir()) return false;
        }
        return true;
    }

    private static void look(Minecraft mc, Vec3 eye, Vec3 target) {
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        mc.player.setYRot((float) Math.toDegrees(Math.atan2(dz, dx)) - 90);
        mc.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
    }
}
