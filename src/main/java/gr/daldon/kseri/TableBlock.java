package gr.daldon.kseri;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class TableBlock extends Block {
    public static final IntegerProperty PART=IntegerProperty.create("part",0,3);
    public TableBlock(BlockBehaviour.Properties p) { super(p); registerDefaultState(stateDefinition.any().setValue(PART,0)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(PART); }
    public static BlockPos anchor(BlockPos p, BlockState s) { int i=s.getValue(PART); return p.offset(-(i%2),0,-(i/2)); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockPos p=c.getClickedPos(); Level l=c.getLevel();
        for(int i=0;i<4;i++) {
            BlockPos q=p.offset(i%2,0,i/2);
            if(!l.getWorldBorder().isWithinBounds(q) || !l.getBlockState(q).canBeReplaced(c)) return null;
        }
        return defaultBlockState();
    }
    @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity entity,ItemStack stack) {
        if(!l.isClientSide) for(int i=1;i<4;i++) l.setBlock(p.offset(i%2,0,i/2),defaultBlockState().setValue(PART,i),3);
    }
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState n,boolean moving) {
        if(!s.is(n.getBlock()) && !l.isClientSide) {
            BlockPos a=anchor(p,s);
            Sessions.remove((ServerLevel)l,a);
            for(int i=0;i<4;i++) {
                BlockPos q=a.offset(i%2,0,i/2);
                BlockState other=l.getBlockState(q);
                if(!q.equals(p) && other.is(this) && other.getValue(PART)==i) l.removeBlock(q,false);
            }
        }
        super.onRemove(s,l,p,n,moving);
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c) {
        int i=s.getValue(PART), x=i%2==0?1:12, z=i/2==0?1:12;
        return Shapes.or(box(0,12,0,16,16,16),box(x,0,z,x+3,12,z+3));
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit) {
        if(!l.isClientSide && hand==InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) Sessions.open(sp,anchor(p,s));
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
