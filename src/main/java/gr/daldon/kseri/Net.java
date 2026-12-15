package gr.daldon.kseri;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    static final String VERSION="2";
    public static final SimpleChannel CH=NetworkRegistry.newSimpleChannel(new ResourceLocation(Kseri.ID,"main"),()->VERSION,VERSION::equals,VERSION::equals);
    public record Action(int type,int value,int revision) {}
    public record View(CompoundTag tag) {}
    public static void init() {
        CH.messageBuilder(Action.class,0,NetworkDirection.PLAY_TO_SERVER)
          .encoder((m,b)->{b.writeVarInt(m.type);b.writeVarInt(m.value);b.writeVarInt(m.revision);})
          .decoder(b->new Action(b.readVarInt(),b.readVarInt(),b.readVarInt()))
          .consumerMainThread((m,c)->{ServerPlayer p=c.get().getSender(); if(p!=null) Sessions.action(p,m);c.get().setPacketHandled(true);}).add();
        CH.messageBuilder(View.class,1,NetworkDirection.PLAY_TO_CLIENT)
          .encoder((m,b)->b.writeNbt(m.tag))
          .decoder(b->new View(b.readNbt()))
          .consumerMainThread((m,c)->{DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->Client.receive(m.tag));c.get().setPacketHandled(true);}).add();
    }
    public static void send(ServerPlayer p,CompoundTag tag) { CH.send(PacketDistributor.PLAYER.with(()->p),new View(tag)); }
    public static void action(int type,int value,int revision) { CH.sendToServer(new Action(type,value,revision)); }
}
