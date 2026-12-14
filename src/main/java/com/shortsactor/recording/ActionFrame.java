package com.shortsactor.recording;

import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/**
 * Represents a single server tick (1/20th of a second) of a player's state and actions.
 */
public class ActionFrame {

    public enum InteractionType {
        NONE,
        ATTACK_BLOCK,
        ATTACK_ENTITY,
        USE_BLOCK,
        USE_ITEM
    }

    public final double x;
    public final double y;
    public final double z;
    public final float yaw;
    public final float pitch;
    public final float headYaw;
    public final double vx;
    public final double vy;
    public final double vz;
    public final boolean sneaking;
    public final boolean sprinting;
    public final boolean swimming;
    public final int selectedSlot;
    public final ItemStack mainHandStack;
    public final ItemStack offHandStack;

    @Nullable
    public Hand swingHand;
    public InteractionType interactionType = InteractionType.NONE;
    @Nullable
    public BlockPos targetBlockPos;
    @Nullable
    public Direction targetDirection;
    @Nullable
    public Vec3d hitPos;
    @Nullable
    public Hand interactionHand;

    public ActionFrame(
            double x, double y, double z,
            float yaw, float pitch, float headYaw,
            double vx, double vy, double vz,
            boolean sneaking, boolean sprinting, boolean swimming,
            int selectedSlot,
            ItemStack mainHandStack,
            ItemStack offHandStack
    ) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.headYaw = headYaw;
        this.vx = vx;
        this.vy = vy;
        this.vz = vz;
        this.sneaking = sneaking;
        this.sprinting = sprinting;
        this.swimming = swimming;
        this.selectedSlot = selectedSlot;
        this.mainHandStack = mainHandStack.copy();
        this.offHandStack = offHandStack.copy();
    }
}
