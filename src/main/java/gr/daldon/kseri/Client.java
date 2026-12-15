package gr.daldon.kseri;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class Client {
    public static void receive(CompoundTag t) {
        Minecraft mc=Minecraft.getInstance();
        if(t==null)return;
        if(t.getBoolean("close")) {
            if(mc.screen instanceof TableScreen s){s.remoteClose=true;mc.setScreen(null);}
        } else if(mc.screen instanceof TableScreen s) s.update(t);
        else if(t.getBoolean("open") && mc.player!=null && mc.level!=null) mc.setScreen(new TableScreen(t));
    }
    static final class TableScreen extends Screen {
        CompoundTag view;
        boolean remoteClose, pending, ending, confirmEnd;
        int targetDraft, pendingTicks, revealAge;
        EditBox target;
        TableScreen(CompoundTag t){super(Component.literal("Kseri"));view=t;targetDraft=t.getInt("target");syncAnimation();}
        boolean lobby(){return !view.getBoolean("started");}
        boolean end(){return view.getBoolean("roundOver");}
        boolean paused(){return view.getBoolean("paused");}
        boolean host(){return view.getInt("seat")==0;}
        boolean canPlay(){return !lobby()&&!end()&&!paused()&&!view.getBoolean("locked")&&!pending&&!confirmEnd&&view.getInt("turn")==view.getInt("seat");}
        int pw(){return Math.min(width-12,440);}
        int ph(){return Math.min(height-12,278);}
        int left(){return (width-pw())/2;}
        int top(){return (height-ph())/2;}
        int cardW(){return Math.max(19,Math.min(45,Math.min((pw()-20)/5,(ph()-64)/5)));}
        int cardH(){return cardW()*3/2;}
        int gap(){return Math.max(3,cardW()/8);}
        int handX(int count){return (width-count*(cardW()+gap())+gap())/2;}
        int handY(){return top()+ph()-cardH()-22;}
        int otherY(){return top()+36;}
        int centerY(){return top()+ph()/2-cardH()/2;}
        @Override protected void init(){widgets();}
        void syncAnimation(){revealAge=Math.max(0,24-view.getInt("revealTicks"));}
        void update(CompoundTag t){
            boolean rebuild=lobby()!=!t.getBoolean("started")||view.getBoolean("guest")!=t.getBoolean("guest")||end()!=t.getBoolean("roundOver")||view.getInt("winner")!=t.getInt("winner")||paused()!=t.getBoolean("paused");
            boolean newReveal=view.getInt("played")!=t.getInt("played")||view.getInt("playedSeat")!=t.getInt("playedSeat")||paused()!=t.getBoolean("paused");
            view=t;pending=false;if(newReveal)syncAnimation();if(rebuild&&minecraft!=null)widgets();
        }
        void widgets(){
            clearWidgets();target=null;int x=width/2,y=height/2;
            if(confirmEnd){
                addRenderableWidget(Button.builder(Component.literal("End match"),b->{ending=true;Net.action(4,0,view.getInt("rev"));minecraft.setScreen(null);}).bounds(x-92,y+10,88,20).build());
                addRenderableWidget(Button.builder(Component.literal("Cancel"),b->{confirmEnd=false;widgets();}).bounds(x+4,y+10,88,20).build());return;
            }
            if(lobby()&&host()){
                target=new EditBox(font,x-45,y-18,90,20,Component.literal("Target score"));
                target.setMaxLength(5);target.setFilter(v->v.matches("[0-9]*"));target.setValue(Integer.toString(targetDraft));
                target.setResponder(v->{try{targetDraft=Integer.parseInt(v);}catch(NumberFormatException e){targetDraft=0;}});
                addRenderableWidget(target);
                Button bot=Button.builder(Component.literal("Play vs computer"),b->start(2)).bounds(x-75,y+8,150,20).build();
                bot.active=!view.getBoolean("guest");addRenderableWidget(bot);
                Button human=Button.builder(Component.literal("Start 1 vs 1"),b->start(1)).bounds(x-75,y+32,150,20).build();
                human.active=view.getBoolean("guest");addRenderableWidget(human);
            }
            if(!lobby()&&end()&&host()&&!paused()){
                boolean won=view.getInt("winner")>=0;
                addRenderableWidget(Button.builder(Component.literal(won?"New match":"Next round"),b->send(won?6:5,0)).bounds(x-54,y+23,108,20).build());
            }
            addRenderableWidget(Button.builder(Component.literal("End game"),b->{confirmEnd=true;widgets();}).bounds(left()+pw()-68,top()+5,63,20).build());
        }
        void start(int type){if(targetDraft>=1&&targetDraft<=10000)send(type,targetDraft);}
        void send(int type,int val){if(pending)return;pending=true;pendingTicks=0;Net.action(type,val,view.getInt("rev"));}
        @Override public void tick(){
            super.tick();
            if(view.getBoolean("locked")&&!paused()&&view.getInt("played")>=0)revealAge=Math.min(24,revealAge+1);
            if(pending&&++pendingTicks>60)pending=false;
        }
        @Override public boolean isPauseScreen(){return false;}
        @Override public void onClose(){
            if(confirmEnd){confirmEnd=false;widgets();return;}
            minecraft.setScreen(null);
        }
        @Override public void removed(){
            if(!remoteClose&&!ending&&minecraft!=null&&minecraft.getConnection()!=null)Net.action(7,0,view.getInt("rev"));
            super.removed();
        }
        static String rankLabel(int card){return switch(Game.rank(card)){case 1->"A";case 11->"J";case 12->"Q";case 13->"K";default->Integer.toString(Game.rank(card));};}
        static final String[][] SUITS={
            {"0011100","0111110","0011100","1101011","1111111","1101011","0001000","0011100"},
            {"0001000","0011100","0111110","1111111","0111110","0011100","0001000"},
            {"0110110","1111111","1111111","0111110","0011100","0001000"},
            {"0001000","0011100","0111110","1111111","1111111","0101010","0001000","0011100"}
        };
        void pip(GuiGraphics g,int suit,int x,int y,int scale){
            String[] rows=SUITS[suit];
            for(int j=0;j<rows.length;j++)for(int i=0;i<rows[j].length();i++)
                if(rows[j].charAt(i)=='1')g.fill(x+i*scale,y+j*scale,x+(i+1)*scale,y+(j+1)*scale,0xff161616);
        }
        void card(GuiGraphics g,int x,int y,int id,boolean hover){
            int w=cardW(),h=cardH();
            g.fill(x+2,y+2,x+w+2,y+h+2,0x77000000);
            g.fill(x,y,x+w,y+h,hover?0xffe6bb58:0xff30271f);
            g.pose().pushPose();g.pose().translate(x+1,y+1,0);g.pose().scale((w-2)/40f,(h-2)/60f,1);
            g.fill(0,0,40,60,0xfff6f0df);
            g.fill(1,1,39,59,0xffd7c6a5);g.fill(2,2,38,58,0xfffaf3e5);
            if(id<0){
                g.fill(3,3,37,57,0xff783e36);g.fill(5,5,35,55,0xff442a27);
                for(int yy=7;yy<54;yy+=4)for(int xx=7;xx<34;xx+=4)if(((xx+yy)/4)%2==0)g.fill(xx,yy,xx+2,yy+2,0xffbd8654);
                g.fill(15,24,25,36,0xffc7a46d);g.fill(17,26,23,34,0xff713b32);
            }else{
                int rank=Game.rank(id),suit=Game.suit(id);String r=rankLabel(id);
                g.drawString(font,r,3,3,0xff161616,false);pip(g,suit,4,12,1);
                g.pose().pushPose();g.pose().translate(40,60,0);g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(180));g.drawString(font,r,3,3,0xff161616,false);pip(g,suit,4,12,1);g.pose().popPose();
                if(rank>=11)portrait(g,rank,suit);
                else if(rank==1)pip(g,suit,13,22,2);
                else {
                    int rows=(rank+1)/2;
                    if(rank<=3){for(int i=0;i<rank;i++)pip(g,suit,17,12+(i+1)*36/(rank+1)-3,1);}
                    else for(int i=0;i<rank;i++){
                        int px=(rank%2==1&&i==rank-1)?17:(i%2==0?11:23);
                        int py=9+(i/2)*40/Math.max(1,rows-1);
                        pip(g,suit,px,py,1);
                    }
                }
            }
            g.pose().popPose();
        }
        void portrait(GuiGraphics g,int rank,int suit){
            int gold=0xffcf9e43,coat=rank==12?0xff8e3947:rank==13?0xff354c6d:0xff426953;
            g.fill(11,10,29,50,0xffbfa879);g.fill(12,11,28,49,0xffe6d7b9);
            for(int k=0;k<2;k++){
                g.pose().pushPose();if(k==1){g.pose().translate(40,60,0);g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(180));}
                g.fill(15,12,25,15,gold);g.fill(15,12,17,13,0xff66442c);g.fill(19,12,21,13,0xff66442c);g.fill(23,12,25,13,0xff66442c);
                g.fill(15,15,25,22,0xff4c3025);g.fill(17,16,23,21,0xffdca77c);
                g.fill(17,17,19,18,0xff171717);g.fill(21,17,23,18,0xff171717);
                if(rank==13)g.fill(18,20,22,22,0xff4c3025);
                g.fill(13,22,27,30,coat);g.fill(19,22,21,30,gold);g.fill(14,24,16,29,gold);g.fill(24,24,26,29,gold);
                g.pose().popPose();
            }
        }
        @Override public boolean mouseClicked(double mx,double my,int button){
            if(super.mouseClicked(mx,my,button))return true;
            if(button==0&&canPlay()){
                int[] h=view.getIntArray("hand");
                for(int i=0;i<h.length;i++){
                    int x=handX(h.length)+i*(cardW()+gap()),y=handY();
                    if(mx>=x&&mx<x+cardW()&&my>=y-4&&my<y+cardH()){send(3,i);return true;}
                }
            }return false;
        }
        void frame(GuiGraphics g,int x,int y,int w,int h,int fill){
            g.fill(x,y,x+w,y+h,0xff241c17);g.fill(x+1,y+1,x+w-1,y+h-1,0xff9a7950);
            g.fill(x+3,y+3,x+w-3,y+h-3,fill);
        }
        void score(GuiGraphics g,String name,int x,int y,int total,int round,int captured){
            g.drawString(font,name.length()>16?name.substring(0,16):name,x,y,0xfff3d9a3,false);
            g.drawString(font,"Total "+total+"  Round "+round,x,y+10,0xfff5efdf,false);
            g.drawString(font,"Cards "+captured,x,y+20,0xffc0d0b4,false);
        }
        @Override public void render(GuiGraphics g,int mx,int my,float partial){
            renderBackground(g);int x=width/2,y=height/2,L=left(),T=top(),W=pw(),H=ph();
            frame(g,L,T,W,H,0xff513b2b);
            g.fill(L+5,T+30,L+W-5,T+H-5,0xff1a4533);
            g.fill(L+7,T+32,L+W-7,T+H-7,0xff265a40);
            for(int yy=T+34;yy<T+H-8;yy+=4)for(int xx=L+9;xx<L+W-8;xx+=4)
                if(((xx+yy)/4)%2==0)g.fill(xx,yy,xx+1,yy+1,0xff2a6145);
            g.drawCenteredString(font,"KSERI",x,T+9,0xfff4dbab);
            if(lobby()){
                g.drawCenteredString(font,host()?"Points to win (1 - 10000)":"Waiting for host",x,y-33,0xfff2e7d2);
                if(!host())g.drawCenteredString(font,view.getString("host"),x,y-10,0xfff2e7d2);
                else if(targetDraft<1||targetDraft>10000)g.drawCenteredString(font,"Invalid target",x,y+56,0xffff8888);
            }else{
                String opponent=host()?view.getString("opponent"):view.getString("host");
                score(g,opponent,L+10,T+36,view.getInt("otherTotal"),view.getInt("otherRound"),view.getInt("otherCaptured"));
                score(g,"You",L+10,T+H-38,view.getInt("myTotal"),view.getInt("myRound"),view.getInt("myCaptured"));
                g.drawString(font,"Round "+view.getInt("roundNumber")+" / "+view.getInt("target")+" pts",L+8,T+10,0xfff0e2c6,false);
                int other=view.getInt("otherCount");
                for(int i=0;i<other;i++)card(g,handX(other)+i*(cardW()+gap()),otherY(),-1,false);
                int[] pile=view.getIntArray("pile");int played=view.getInt("played");
                int shown=view.getBoolean("initial")?Math.min(4,pile.length):Math.min(1,pile.length);
                int count=shown+(played>=0?1:0),yy=centerY(),xx=handX(count);
                if(view.getInt("deck")>0){
                    int dx=L+10;card(g,dx,yy,-1,false);
                    g.drawCenteredString(font,Integer.toString(view.getInt("deck")),dx+cardW()/2,yy+cardH()+3,0xffe3d3b6);
                }
                for(int i=0;i<shown;i++)card(g,xx+i*(cardW()+gap()),yy,pile[pile.length-shown+i],false);
                if(played>=0){
                    boolean mine=view.getInt("playedSeat")==view.getInt("seat");
                    int n=(mine?view.getIntArray("hand").length:other)+1;
                    int from=handX(n)+Math.min(n-1,view.getInt("revealIndex"))*(cardW()+gap());
                    float t=Mth.clamp((revealAge+(paused()?0:partial))/9f,0f,1f);t=t*t*(3-2*t);
                    int dest=xx+shown*(cardW()+gap());
                    card(g,(int)Mth.lerp(t,from,dest),(int)Mth.lerp(t,mine?handY():otherY(),yy),played,true);
                }
                if(count==0)g.drawCenteredString(font,"Empty pile",x,yy+cardH()/2,0xffe5e0d0);
                else g.drawCenteredString(font,played>=0?"Card played":pile.length+" on pile",x,yy+cardH()+4,0xffe5e0d0);
                int[] hand=view.getIntArray("hand");
                for(int i=0;i<hand.length;i++){
                    int hx=handX(hand.length)+i*(cardW()+gap()),hy=handY();
                    boolean hover=canPlay()&&mx>=hx&&mx<hx+cardW()&&my>=hy-4&&my<hy+cardH();
                    card(g,hx,hy-(hover?4:0),hand[i],hover);
                }
                String status=end()?"Round complete":paused()?"Game paused":view.getBoolean("opening")?"Opening cards":view.getBoolean("locked")?"Showing played card":view.getInt("turn")==view.getInt("seat")?"Your turn":opponent+"'s turn";
                g.drawCenteredString(font,status,x,T+H-13,0xfff5d894);
                if(!end()&&!paused()&&!view.getBoolean("locked"))g.drawCenteredString(font,view.getString("event"),x,yy+cardH()+14,0xffe6d7b8);
                if(end()&&!paused()){
                    frame(g,x-94,y-39,188,86,0xff382a22);
                    int winner=view.getInt("winner");
                    g.drawCenteredString(font,winner<0?"Round complete":winner==view.getInt("seat")?"You win!":"Opponent wins",x,y-28,0xfff4d18e);
                    g.drawCenteredString(font,"Round: "+view.getInt("myRound")+" - "+view.getInt("otherRound"),x,y-14,0xffffffff);
                    int a=view.getInt("myCaptured"),b=view.getInt("otherCaptured");
                    g.drawCenteredString(font,a==b?"Most cards: tie":a>b?"Most cards: You +4":"Most cards: Opponent +4",x,y-2,0xfff5d894);
                    if(!host())g.drawCenteredString(font,"Waiting for host",x,y+23,0xffeeeeee);
                }
                if(paused()){
                    frame(g,x-104,y-27,208,54,0xff382a22);
                    g.drawCenteredString(font,"GAME PAUSED",x,y-17,0xfff4d18e);
                    g.drawCenteredString(font,"Waiting for the other player",x,y-2,0xffffffff);
                    g.drawCenteredString(font,"Right-click the mat to resume",x,y+10,0xffe6d7b8);
                }
            }
            if(confirmEnd){
                g.fill(L+3,T+3,L+W-3,T+H-3,0xd0221915);
                frame(g,x-100,y-30,200,68,0xff382a22);
                g.drawCenteredString(font,"End this match for everyone?",x,y-16,0xfff3d9a3);
            }
            super.render(g,mx,my,partial);
        }
    }
}
