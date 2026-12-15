package gr.daldon.kseri;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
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
        int dealShown,dealTimer,dealTotal,dealFirst,captureTicks,captureIndex,cueSeq;
        String cue="";
        boolean dealing(){return dealShown<dealTotal;}
        boolean busy(){return revealTicks>0||captureTicks>0||dealing();}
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
            p.displayClientMessage(Component.literal("Return to your Xeri mat to resume or end the match."),true);
            return;
        }
        Session s=TABLES.get(k);
        if(s==null) {s=new Session(k,p.getUUID());TABLES.put(k,s);}
        else if(s.guest==null && s.game==null) s.guest=p.getUUID();
        else {p.displayClientMessage(Component.literal("This Xeri table is occupied."),true);return;}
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
            if(a.type()==3 && !s.busy()) changed=beginPlay(s,seat,a.value());
            if(a.type()==5 && !s.busy() && seat==0 && s.game.roundOver && s.game.winner<0) {s.game.nextRound();changed=true;}
            if(a.type()==6 && !s.busy() && seat==0 && s.game.winner>=0) {s.game=new Game(s.target,new Random());changed=true;}
        }
        if(changed) {
            if(a.type()==1 || a.type()==2 || a.type()==5 || a.type()==6) {startDeal(s,true);}
            if(a.type()==3)cue(s,"card_place");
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
    static void cue(Session s,String name){s.cue=name;s.cueSeq++;}
    static void startDeal(Session s,boolean opening){
        s.opening=opening;s.revealCard=-1;s.revealSeat=-1;s.revealTicks=0;
        s.dealShown=0;s.dealFirst=s.game.turn;
        s.dealTotal=s.game.hands.get(0).size()+s.game.hands.get(1).size()+(opening?4:0);
        s.dealTimer=opening?15:3;
        if(opening)cue(s,"shuffle");
    }
    static void beginCapture(Session s){
        s.captureTicks=9;
        Game.Capture cap=s.game.transfers.get(s.captureIndex);
        cue(s,cap.xeri()>0?"xeri":"capture");
    }
    static void finishMove(Session s){
        s.captureTicks=0;s.captureIndex=0;
        s.game.transfers.clear();
        if(!s.game.roundOver&&s.game.hands.get(0).size()==4&&s.game.hands.get(1).size()==4)startDeal(s,false);
        s.delay=14;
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
            t.putBoolean("locked",s.busy());t.putBoolean("opening",s.opening);t.putBoolean("initial",game.moves==0);
            t.putString("cue",s.cue);t.putInt("cueSeq",s.cueSeq);
            t.putBoolean("dealing",s.dealing());
            t.putInt("captureTicks",s.captureTicks);
            if(s.captureTicks>0){
                Game.Capture cap=game.transfers.get(s.captureIndex);
                t.putInt("captureSeat",cap.seat());t.putInt("captureCount",cap.count());t.putInt("captureCard",cap.top());
            }
            t.putIntArray("myXeri",game.xerias.get(i).stream().mapToInt(Integer::intValue).toArray());
            t.putIntArray("otherXeri",game.xerias.get(o).stream().mapToInt(Integer::intValue).toArray());
            t.putInt("revealTicks",s.revealTicks);t.putInt("revealIndex",s.revealIndex);
            t.putInt("played",s.revealCard);t.putInt("playedSeat",s.revealSeat);
            int mine=game.hands.get(i).size(),other=game.hands.get(o).size();
            int[] visiblePile=game.pile.stream().mapToInt(Integer::intValue).toArray();
            int remaining=game.deck.size();
            if(s.dealing()){
                int first=Math.min(4,s.dealShown),second=Math.max(0,Math.min(4,s.dealShown-4));
                mine=Math.min(mine,i==s.dealFirst?first:second);other=Math.min(other,o==s.dealFirst?first:second);
                if(s.opening)visiblePile=Arrays.copyOf(visiblePile,Math.min(visiblePile.length,Math.max(0,s.dealShown-8)));
                remaining+=s.dealTotal-s.dealShown;
            }else if(s.captureTicks>0&&game.hands.get(0).size()==4&&game.hands.get(1).size()==4){
                mine=0;other=0;remaining+=8;
            }
            t.putIntArray("hand",game.hands.get(i).stream().limit(mine).filter(card->s.revealCard<0 || s.revealSeat!=i || card!=s.revealCard).mapToInt(Integer::intValue).toArray());
            t.putInt("otherCount",other-(s.revealCard>=0 && s.revealSeat==o?1:0));
            t.putIntArray("pile",visiblePile);
            t.putInt("deck",remaining);t.putInt("turn",game.turn);t.putInt("roundNumber",game.roundNumber);
            t.putInt("myTotal",game.liveTotal(i));t.putInt("otherTotal",game.liveTotal(o));
            t.putInt("myRound",game.round[i]);t.putInt("otherRound",game.round[o]);
            int myCount=game.captured[i],otherCount=game.captured[o];
            if(s.captureTicks>0)for(int j=s.captureIndex;j<game.transfers.size();j++){
                Game.Capture cap=game.transfers.get(j);if(cap.seat()==i)myCount-=cap.count();else otherCount-=cap.count();
            }
            t.putInt("myCaptured",myCount);t.putInt("otherCaptured",otherCount);
            t.putBoolean("roundOver",game.roundOver&&!s.busy());t.putInt("winner",game.winner);t.putString("event",game.event);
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
            if(s.dealing()){
                if(--s.dealTimer<=0){s.dealShown++;s.dealTimer=4;cue(s,"deal");
                    if(!s.dealing()){s.delay=s.opening&&s.bot?100:14;s.opening=false;}
                    s.revision++;publish(s,server);
                }
                continue;
            }
            if(s.captureTicks>0){
                if(--s.captureTicks==0){
                    s.captureIndex++;
                    if(s.captureIndex<s.game.transfers.size())beginCapture(s);else finishMove(s);
                    s.revision++;publish(s,server);
                }
                continue;
            }
            if(s.revealTicks>0) {
                if(--s.revealTicks==0) {
                    if(s.revealCard>=0) {
                        int index=s.game.hands.get(s.revealSeat).indexOf(s.revealCard);
                        s.game.play(s.revealSeat,index);
                    }
                    s.revealCard=-1;s.revealSeat=-1;s.opening=false;
                    if(!s.game.transfers.isEmpty()){s.captureIndex=0;beginCapture(s);}else finishMove(s);
                    s.revision++;publish(s,server);
                }
                continue;
            }
            if(s.bot && s.game!=null && !s.game.roundOver && s.game.turn==1 && --s.delay<=0) {
                if(beginPlay(s,1,s.game.botMove())) {cue(s,"card_place");s.revision++;publish(s,server);}
            }
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {if(e.getEntity() instanceof ServerPlayer p){Session s=SEATS.get(p.getUUID());if(s!=null)close(s,p.server);}}
    @SubscribeEvent public static void stop(ServerStoppedEvent e) {TABLES.clear();SEATS.clear();}
}
