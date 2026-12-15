package gr.daldon.kseri;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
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
    public static final BooleanProperty PAUSED=BooleanProperty.create("paused");
    public TableBlock(BlockBehaviour.Properties p){super(p);registerDefaultState(stateDefinition.any().setValue(PART,0).setValue(PAUSED,false));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(PART,PAUSED);}
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState n,boolean moving){
        if(!s.is(n.getBlock()) && l instanceof ServerLevel server)Sessions.remove(server,p);
        super.onRemove(s,l,p,n,moving);
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return s.getValue(PAUSED)?box(1,0,1,15,1.15,15):Shapes.or(box(1,0,1,15,1,15),box(5,1,3.5,11,2.5,12.5));
    }
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        // A saved paused model must not remain after the in-memory match is gone.
        if(!state.getValue(PAUSED))return;
        if(!Sessions.isPaused(level,pos))level.setBlock(pos,state.setValue(PAUSED,false),Block.UPDATE_CLIENTS);
        else level.scheduleTick(pos,this,40);
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!l.isClientSide && hand==InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp)Sessions.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}