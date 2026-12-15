package gr.daldon.kseri;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class Sessions {
    record Key(ResourceKey<Level> dim,BlockPos pos) {}
    static final Map<Key,Session> TABLES=new HashMap<>();
    static final Map<UUID,Session> SEATS=new HashMap<>();
    static final class Session {
        final Key key;
        final UUID host;
        UUID guest;
        boolean bot;
        int target=101, revision=0, delay;
        Game game;
        int revealTicks, revealSeat=-1, revealCard=-1;
        boolean opening;
        final boolean[] paused=new boolean[2];
        int revealIndex;
        boolean isPaused(){return paused[0]||paused[1];}
        Session(Key key,UUID host) {this.key=key;this.host=host;}
        int seat(UUID id) {return host.equals(id)?0:id.equals(guest)?1:-1;}
    }
    static boolean near(ServerPlayer p,Key k) {
        return p.level().dimension().equals(k.dim) && p.distanceToSqr(k.pos.getX()+.5,k.pos.getY()+.5,k.pos.getZ()+.5)<64;
    }
    static void open(ServerPlayer p,BlockPos pos) {
        if(!p.isAlive() || p.isSpectator()) return;
        Key k=new Key(p.level().dimension(),pos.immutable());
        if(!near(p,k)) return;
        Session old=SEATS.get(p.getUUID());
        if(old!=null) {
            if(old.key.equals(k)) {
                old.paused[old.seat(p.getUUID())]=false;
                old.revision++;send(p,old,true);publish(old,p.server);return;
            }
            p.displayClientMessage(Component.literal("Return to your Kseri mat to resume or end the match."),true);
            return;
        }
        Session s=TABLES.get(k);
        if(s==null) {s=new Session(k,p.getUUID());TABLES.put(k,s);}
        else if(s.guest==null && s.game==null) s.guest=p.getUUID();
        else {p.displayClientMessage(Component.literal("This Kseri table is occupied."),true);return;}
        SEATS.put(p.getUUID(),s);
        s.revision++;
        send(p,s,true); publish(s,p.server);
    }
    static void action(ServerPlayer p,Net.Action a) {
        Session s=SEATS.get(p.getUUID());
        if(s==null) return;
        if(a.type()==4) {close(s,p.server);return;}
        if(a.type()==7) {
            if(s.game==null){close(s,p.server);return;}
            int seat=s.seat(p.getUUID());s.paused[seat]=true;
            s.revision++;publish(s,p.server);return;
        }
        if(s.isPaused() || !near(p,s.key) || !p.isAlive() || a.revision()!=s.revision) {send(p,s,false);return;}
        int seat=s.seat(p.getUUID()); boolean changed=false;
        if(s.game==null && seat==0) {
            if(a.type()==0 && a.value()>=1 && a.value()<=10000) {s.target=a.value();changed=true;}
            if((a.type()==1 && s.guest!=null)||(a.type()==2 && s.guest==null)) {
                if(a.value()<1 || a.value()>10000) return;
                s.target=a.value();s.bot=a.type()==2;s.game=new Game(s.target,new Random());changed=true;
            }
        } else if(s.game!=null) {
            if(a.type()==3 && s.revealTicks==0) changed=beginPlay(s,seat,a.value());
            if(a.type()==5 && seat==0 && s.game.roundOver && s.game.winner<0) {s.game.nextRound();changed=true;}
            if(a.type()==6 && seat==0 && s.game.winner>=0) {s.game=new Game(s.target,new Random());changed=true;}
        }
        if(changed) {
            if(a.type()==1 || a.type()==2 || a.type()==5 || a.type()==6) {s.opening=true;s.revealTicks=30;s.revealCard=-1;}
            if(a.type()==3)playSound(p.server,s);
            s.revision++;s.delay=14;publish(s,p.server);
        } else send(p,s,false);
    }
    static boolean beginPlay(Session s,int seat,int index) {
        Game g=s.game;
        if(g.roundOver || seat!=g.turn || index<0 || index>=g.hands.get(seat).size())return false;
        s.revealCard=g.hands.get(seat).get(index);s.revealSeat=seat;s.revealIndex=index;
        s.revealTicks=24;s.opening=false;
        return true;
    }
    static void playSound(MinecraftServer server,Session s) {
        ServerLevel level=server.getLevel(s.key.dim);
        if(level!=null)level.playSound(null,s.key.pos,SoundEvents.BOOK_PAGE_TURN,SoundSource.BLOCKS,.65f,1.0f);
    }
    static boolean isPaused(ServerLevel level,BlockPos pos) {
        Session s=TABLES.get(new Key(level.dimension(),pos));return s!=null&&s.isPaused();
    }
    static void updateModel(Session s,MinecraftServer server,boolean paused) {
        ServerLevel level=server.getLevel(s.key.dim);
        if(level==null||!level.hasChunkAt(s.key.pos))return;
        var state=level.getBlockState(s.key.pos);
        if(!(state.getBlock() instanceof TableBlock))return;
        if(state.getValue(TableBlock.PAUSED)!=paused) {
            level.setBlock(s.key.pos,state.setValue(TableBlock.PAUSED,paused),net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        if(paused)level.scheduleTick(s.key.pos,state.getBlock(),40);
    }
    static void publish(Session s,MinecraftServer server) {
        updateModel(s,server,s.isPaused());
        ServerPlayer host=server.getPlayerList().getPlayer(s.host);
        if(host!=null) send(host,s,false);
        if(s.guest!=null) {ServerPlayer guest=server.getPlayerList().getPlayer(s.guest);if(guest!=null)send(guest,s,false);}
    }
    static void send(ServerPlayer p,Session s,boolean open) {
        int i=s.seat(p.getUUID()), o=1-i;
        CompoundTag t=new CompoundTag();
        t.putBoolean("open",open);t.putLong("pos",s.key.pos.asLong());t.putInt("seat",i);t.putInt("rev",s.revision);
        t.putBoolean("paused",s.isPaused());t.putBoolean("opponentPaused",s.paused[o]);
        t.putInt("target",s.target);t.putBoolean("guest",s.guest!=null);t.putBoolean("bot",s.bot);
        ServerPlayer h=p.server.getPlayerList().getPlayer(s.host);
        ServerPlayer g=s.guest==null?null:p.server.getPlayerList().getPlayer(s.guest);
        t.putString("host",h==null?"Host":h.getGameProfile().getName());
        t.putString("opponent",s.bot?"Computer":g==null?"Waiting":g.getGameProfile().getName());
        Game game=s.game;t.putBoolean("started",game!=null);
        if(game!=null) {
            t.putBoolean("locked",s.revealTicks>0);t.putBoolean("opening",s.opening);t.putBoolean("initial",game.moves==0);
            t.putInt("revealTicks",s.revealTicks);t.putInt("revealIndex",s.revealIndex);
            t.putInt("played",s.revealCard);t.putInt("playedSeat",s.revealSeat);
            t.putIntArray("hand",game.hands.get(i).stream().filter(card->s.revealCard<0 || s.revealSeat!=i || card!=s.revealCard).mapToInt(Integer::intValue).toArray());
            t.putInt("otherCount",game.hands.get(o).size()-(s.revealCard>=0 && s.revealSeat==o?1:0));
            t.putIntArray("pile",game.pile.stream().mapToInt(Integer::intValue).toArray());
            t.putInt("deck",game.deck.size());t.putInt("turn",game.turn);t.putInt("roundNumber",game.roundNumber);
            t.putInt("myTotal",game.liveTotal(i));t.putInt("otherTotal",game.liveTotal(o));
            t.putInt("myRound",game.round[i]);t.putInt("otherRound",game.round[o]);
            t.putInt("myCaptured",game.captured[i]);t.putInt("otherCaptured",game.captured[o]);
            t.putBoolean("roundOver",game.roundOver);t.putInt("winner",game.winner);t.putString("event",game.event);
        }
        Net.send(p,t);
    }
    static void close(Session s,MinecraftServer server) {
        TABLES.remove(s.key,s);SEATS.remove(s.host,s);
        updateModel(s,server,false);
        if(s.guest!=null) SEATS.remove(s.guest,s);
        CompoundTag t=new CompoundTag();t.putBoolean("close",true);
        ServerPlayer h=server.getPlayerList().getPlayer(s.host);if(h!=null)Net.send(h,t);
        if(s.guest!=null) {ServerPlayer g=server.getPlayerList().getPlayer(s.guest);if(g!=null)Net.send(g,t);}
    }
    static void remove(ServerLevel l,BlockPos p) {Session s=TABLES.get(new Key(l.dimension(),p));if(s!=null)close(s,l.getServer());}
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        MinecraftServer server=e.getServer();
        for(Session s:new ArrayList<>(TABLES.values())) {
            ServerPlayer h=server.getPlayerList().getPlayer(s.host);
            ServerPlayer g=s.guest==null?null:server.getPlayerList().getPlayer(s.guest);
            if(h==null||!h.isAlive()||(s.guest!=null&&(g==null||!g.isAlive()))) {close(s,server);continue;}
            if((!s.paused[0]&&!near(h,s.key))||(g!=null&&!s.paused[1]&&!near(g,s.key))) {close(s,server);continue;}
            if(s.isPaused())continue;
            if(s.revealTicks>0) {
                if(--s.revealTicks==0) {
                    if(s.revealCard>=0) {
                        int index=s.game.hands.get(s.revealSeat).indexOf(s.revealCard);
                        s.game.play(s.revealSeat,index);
                    }
                    s.revealCard=-1;s.revealSeat=-1;s.opening=false;
                    s.revision++;s.delay=14;publish(s,server);
                }
                continue;
            }
            if(s.bot && s.game!=null && !s.game.roundOver && s.game.turn==1 && --s.delay<=0) {
                if(beginPlay(s,1,s.game.botMove())) {playSound(server,s);s.revision++;publish(s,server);}
            }
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {if(e.getEntity() instanceof ServerPlayer p){Session s=SEATS.get(p.getUUID());if(s!=null)close(s,p.server);}}
    @SubscribeEvent public static void stop(ServerStoppedEvent e) {TABLES.clear();SEATS.clear();}
}
