package com.bgsoftware.wildtools.nms.v26_4;

import com.bgsoftware.common.reflection.ReflectField;
import com.bgsoftware.common.reflection.ReflectMethod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.DropExperienceEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.block.CraftBlock;

public class NMSWorldImpl extends com.bgsoftware.wildtools.nms.v26_4.AbstractNMSWorld {

    private static final boolean BLOCK_GET_EXP_DROP_IS_VALID = new ReflectMethod<>(
            Block.class, "getExpDrop", BlockState.class, ServerLevel.class, BlockPos.class, ItemStack.class, boolean.class).isValid();
    private static final ReflectField<IntProvider> DROP_EXPERIENCE_BLOCK_XP_RANGE = new ReflectField<>(
            DropExperienceBlock.class, IntProvider.class, "xpRange");
    private static final ReflectField<IntProvider> DROP_EXPERIENCE_ENTITY_BLOCK_XP_RANGE = new ReflectField<>(
            DropExperienceEntityBlock.class, IntProvider.class, "xpRange");
    private static final ReflectMethod<BlockState> CRAFT_BLOCK_GET_NMS = new ReflectMethod<>(
            CraftBlock.class, BlockState.class, "getNMS");
    private static final GameRule<Boolean> blockDropsGameRule = initializeBlockDropsGameRule();

    @Override
    protected BlockState getBlockState(Block block) {
        // Spigot still uses the CraftBlock#getNMS() method.
        if (CRAFT_BLOCK_GET_NMS.isValid()) {
            return CRAFT_BLOCK_GET_NMS.invoke(block);
        }

        return ((CraftBlock) block).getBlockState();
    }

    @Override
    protected int getExpDrop(BlockState blockState, ServerPlayer serverPlayer, BlockPos blockPos) {
        net.minecraft.world.level.block.Block block = blockState.getBlock();
        ServerLevel level = serverPlayer.level();
        ItemStack tool = serverPlayer.getMainHandItem();

        // Spigot removed the Block#getExpDrop() method.
        if (!BLOCK_GET_EXP_DROP_IS_VALID) {
            IntProvider xpRange;

            if (block instanceof DropExperienceBlock) {
                xpRange = DROP_EXPERIENCE_BLOCK_XP_RANGE.get(block);
            } else if (block instanceof DropExperienceEntityBlock) {
                xpRange = DROP_EXPERIENCE_ENTITY_BLOCK_XP_RANGE.get(block);
            } else {
                return 0;
            }

            if (xpRange == null) {
                return 0;
            }

            int experience = EnchantmentHelper.processBlockExperience(level, tool, xpRange.sample(level.getRandom()));

            return Math.max(experience, 0);
        }

        return block.getExpDrop(blockState, level, blockPos, tool, true);
    }

    @Override
    protected void setBlockState(LevelChunk levelChunk, BlockPos blockPos, BlockState blockState) {
        levelChunk.setBlockState(blockPos, blockState, 3);
    }

    @Override
    protected ClientboundLightUpdatePacket createLightUpdatePacket(ChunkPos chunkPos, ThreadedLevelLightEngine lightEngine) {
        return new ClientboundLightUpdatePacket(chunkPos, lightEngine, null, null);
    }

    @Override
    public boolean isBlockDropsGameRuleEnabled(World world) {
        if (blockDropsGameRule != null) {
            return world.getGameRuleValue(blockDropsGameRule);
        }

        return false;
    }

    private static GameRule<Boolean> initializeBlockDropsGameRule() {
        try {
            return org.bukkit.GameRules.BLOCK_DROPS;
        } catch (NoClassDefFoundError ignored) {
        }

        // Spigot still uses fields from GameRule class.
        try {
            //noinspection all
            return (GameRule<Boolean>) GameRule.class.getField("BLOCK_DROPS").get(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

}
