package za.co.neroland.neroevents.scavenger;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * The Scavenger spawn egg. Not vanilla's class: that one binds its entity type in the constructor, and items
 * register before entity types on two of the three loaders.
 */
public final class ScavengerSpawnEggItem extends Item {

    private final Supplier<? extends EntityType<? extends Mob>> type;

    public ScavengerSpawnEggItem(Properties properties, Supplier<? extends EntityType<? extends Mob>> type) {
        super(properties);
        this.type = type;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = context.getItemInHand();
        BlockPos clicked = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockPos spawnPos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty() ? clicked
                : clicked.relative(face);
        Player player = context.getPlayer();
        Mob mob = type.get().spawn(level, stack, player, spawnPos, EntitySpawnReason.SPAWN_ITEM_USE, true,
                !clicked.equals(spawnPos) && face == Direction.UP);
        if (mob != null && (player == null || !player.getAbilities().instabuild)) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }
}
