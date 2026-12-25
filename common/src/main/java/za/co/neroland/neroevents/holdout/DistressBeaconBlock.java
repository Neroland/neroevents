package za.co.neroland.neroevents.holdout;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.registry.BlockCodecs;

import za.co.neroland.neroevents.event.EventEngine;

/**
 * {@code neroevents:distress_beacon}: the beacon players hold in a holdout, and a craftable decoration.
 *
 * <p>{@code active} is true only on a beacon a running event placed: its screen is lit, players cannot mine it and
 * it takes the Field Repair Kit. {@code damage} (0 to 3) picks the cracked models. A decoration is always inactive
 * and whole. An active beacon whose event is over (it ended while the chunk was unloaded) removes itself on a
 * random tick; one that never belonged to an event (the gallery, the demo world) stays.
 */
public class DistressBeaconBlock extends BaseEntityBlock {

    public static final MapCodec<DistressBeaconBlock> CODEC = BlockCodecs.simple(DistressBeaconBlock::new);

    public static final int MAX_DAMAGE = 3;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final IntegerProperty DAMAGE = IntegerProperty.create("damage", 0, MAX_DAMAGE);

    private static final VoxelShape SHAPE = Block.box(2.0D, 0.0D, 2.0D, 14.0D, 16.0D, 14.0D);

    @SuppressWarnings("this-escape")
    public DistressBeaconBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(ACTIVE, false).setValue(DAMAGE, 0));
    }

    /** The damage step for this much health: whole above three quarters, then one step per quarter. */
    public static int damageFor(int health, int maxHealth) {
        double fraction = maxHealth <= 0 ? 0.0D : (double) health / maxHealth;
        return fraction > 0.75D ? 0 : fraction > 0.5D ? 1 : fraction > 0.25D ? 2 : MAX_DAMAGE;
    }

    // No @Override: codec() is abstract up to 26.2 and no longer declared on the supertype in 26.3.
    protected MapCodec<DistressBeaconBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, DAMAGE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DistressBeaconBlockEntity(pos, state);
    }

    /** Nobody mines the beacon out of a running event (creative players still break it). */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return state.getValue(ACTIVE) ? 0.0F : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(ACTIVE);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // The engine restores its events when it is created, so without one nothing can be called over yet.
        if (state.getValue(ACTIVE) && EventEngine.current() != null
                && level.getBlockEntity(pos) instanceof DistressBeaconBlockEntity beacon
                && beacon.instanceId() != null && !HoldoutPayload.running(beacon.instanceId())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Sparks and smoke, more of them the closer the beacon is to falling. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int damage = state.getValue(DAMAGE);
        if (!state.getValue(ACTIVE) || damage == 0) {
            return;
        }
        for (int i = 0; i < damage; i++) {
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, side(pos.getX(), random),
                        pos.getY() + 0.2D + random.nextDouble() * 0.8D, side(pos.getZ(), random),
                        (random.nextDouble() - 0.5D) * 0.2D, 0.05D, (random.nextDouble() - 0.5D) * 0.2D);
            }
        }
        if (damage == MAX_DAMAGE && random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 0.0D, 0.04D,
                    0.0D);
        }
    }

    private static double side(int origin, RandomSource random) {
        return origin + 0.15D + random.nextDouble() * 0.7D;
    }
}
