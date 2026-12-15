package gr.daldon.kseri;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class TableBlock extends Block {
    public static final IntegerProperty PART=IntegerProperty.create("part",0,3);
    public TableBlock(BlockBehaviour.Properties p){super(p);registerDefaultState(stateDefinition.any().setValue(PART,0));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(PART);}
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState n,boolean moving){
        if(!s.is(n.getBlock()) && l instanceof ServerLevel server)Sessions.remove(server,p);
        super.onRemove(s,l,p,n,moving);
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return Shapes.or(box(0,12,0,16,16,16),box(1,0,1,4,12,4),box(12,0,1,15,12,4),box(1,0,12,4,12,15),box(12,0,12,15,12,15));
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!l.isClientSide && hand==InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp)Sessions.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}