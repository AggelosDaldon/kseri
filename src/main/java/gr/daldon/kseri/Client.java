package gr.daldon.kseri;

import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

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
        Entity oldCamera;
        CameraType oldCameraType;
        ArmorStand camera;
        boolean remoteClose, pending;
        EditBox target;
        int targetDraft, animationTicks, previousPile=-1;
        boolean lobby, end;
        double cx,cy,cz;
        float startYaw,startPitch;
        int focusTicks, pendingTicks;
        TableScreen(CompoundTag t) {super(Component.literal("Kseri"));view=t;targetDraft=t.getInt("target");}
        @Override protected void init() {
            if(camera==null && minecraft.player!=null && minecraft.level!=null) {
                oldCameraType=minecraft.options.getCameraType();
                oldCamera=minecraft.getCameraEntity();
                if(oldCamera==null)oldCamera=minecraft.player;
                camera=new ArmorStand(minecraft.level,oldCamera.getX(),oldCamera.getY(),oldCamera.getZ());
                camera.setInvisible(true);camera.setNoGravity(true);
                cx=oldCamera.getX();cy=oldCamera.getY();cz=oldCamera.getZ();
                startYaw=oldCamera.getYRot();startPitch=oldCamera.getXRot();
                setCamera(cx,cy,cz,startYaw,startPitch);
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.setCameraEntity(camera);
            }
            widgets();
        }
        void setCamera(double x,double y,double z,float yaw,float pitch) {
            camera.setPos(x,y,z);camera.setYRot(yaw);camera.setXRot(pitch);
            camera.xo=x;camera.yo=y;camera.zo=z;camera.yRotO=yaw;camera.xRotO=pitch;
        }
        void update(CompoundTag t) {
            int oldSize=view.getIntArray("pile").length;
            boolean rebuild=view.getBoolean("started")!=t.getBoolean("started") ||
                view.getBoolean("guest")!=t.getBoolean("guest") ||
                view.getBoolean("roundOver")!=t.getBoolean("roundOver") ||
                view.getInt("winner")!=t.getInt("winner");
            view=t;pending=false;
            if(oldSize!=t.getIntArray("pile").length)animationTicks=8;
            if(rebuild && minecraft!=null)widgets();
        }
        private void widgets() {
            clearWidgets();target=null;
            int x=width/2,y=height/2;
            boolean host=view.getInt("seat")==0;
            lobby=!view.getBoolean("started");end=view.getBoolean("roundOver");
            if(lobby && host) {
                target=new EditBox(font,x-48,y-16,96,20,Component.literal("Target score"));
                target.setMaxLength(5);target.setFilter(s->s.matches("[0-9]*"));target.setValue(Integer.toString(targetDraft));
                target.setResponder(s->{try{targetDraft=Integer.parseInt(s);}catch(NumberFormatException ignored){targetDraft=0;}});
                addRenderableWidget(target);
                Button bot=Button.builder(Component.literal("Play vs computer"),b->start(2)).bounds(x-82,y+14,164,20).build();
                bot.active=!view.getBoolean("guest");addRenderableWidget(bot);
                Button human=Button.builder(Component.literal("Start 1 vs 1"),b->start(1)).bounds(x-82,y+39,164,20).build();
                human.active=view.getBoolean("guest");addRenderableWidget(human);
            }
            if(!lobby && end && host) {
                boolean won=view.getInt("winner")>=0;
                addRenderableWidget(Button.builder(Component.literal(won?"New match":"Next round"),b->send(won?6:5,0)).bounds(x-56,y+20,112,20).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Leave"),b->onClose()).bounds(width-62,6,56,20).build());
        }
        void start(int type) {
            if(targetDraft>=1 && targetDraft<=10000)send(type,targetDraft);
        }
        void send(int type,int val) {
            if(pending)return;
            pending=true;pendingTicks=0;Net.action(type,val,view.getInt("rev"));
        }
        @Override public void tick() {
            super.tick();
            if(camera!=null) {
                BlockPos p=BlockPos.of(view.getLong("pos"));
                focusTicks=Math.min(14,focusTicks+1);
                float t=focusTicks/14f,tween=t*t*(3-2*t);
                float yaw=view.getInt("seat")==0?180:0;
                double distance=1.0/(0.82*Math.tan(Math.toRadians(minecraft.options.fov().get()/2.0)));
                double cameraY=p.getY()+1+distance-camera.getEyeHeight();
                setCamera(Mth.lerp(tween,cx,p.getX()+1),Mth.lerp(tween,cy,cameraY),Mth.lerp(tween,cz,p.getZ()+1),
                    startYaw+Mth.wrapDegrees(yaw-startYaw)*tween,Mth.lerp(tween,startPitch,90f));
            }
            if(animationTicks>0)animationTicks--;
            if(pending && ++pendingTicks>60)pending=false;
        }
        @Override public boolean isPauseScreen(){return false;}
        @Override public void onClose(){minecraft.setScreen(null);}
        @Override public void removed() {
            if(minecraft!=null && minecraft.getCameraEntity()==camera) {
                minecraft.setCameraEntity(oldCamera!=null && !oldCamera.isRemoved()?oldCamera:minecraft.player);
                if(oldCameraType!=null)minecraft.options.setCameraType(oldCameraType);
            }
            if(!remoteClose && minecraft!=null && minecraft.getConnection()!=null)Net.action(4,0,view.getInt("rev"));
            super.removed();
        }
        int cardW(){return Math.max(19,Math.min(54,Math.min((width-20)/9,(height-30)/6)));}
        int cardH(){return cardW()*3/2;}
        int gap(){return 5;}
        int handX(int count){return (width-count*(cardW()+gap())+gap())/2;}
        int handY(){return height/2+(int)(height*.41)-cardH()-5;}
        static String rankLabel(int card) {int r=Game.rank(card);return switch(r){case 1->"A";case 11->"J";case 12->"Q";case 13->"K";default->Integer.toString(r);};}
        static final String[][] SUITS={
            {"0011100","0111110","0111110","1101011","1111111","1101011","0001000","0011100"},
            {"0001000","0011100","0111110","1111111","0111110","0011100","0001000"},
            {"0110110","1111111","1111111","0111110","0011100","0001000"},
            {"0001000","0011100","0111110","1111111","1111111","0101010","0001000","0011100"}
        };
        void suit(GuiGraphics g,int card,int x,int y,int scale) {
            String[] rows=SUITS[Game.suit(card)];
            for(int j=0;j<rows.length;j++)for(int i=0;i<rows[j].length();i++)
                if(rows[j].charAt(i)=='1')g.fill(x+i*scale,y+j*scale,x+(i+1)*scale,y+(j+1)*scale,0xff080808);
        }
        void card(GuiGraphics g,int x,int y,int id,boolean hover) {
            int w=cardW(),h=cardH();
            g.fill(x+2,y+2,x+w+2,y+h+2,0x99000000);
            g.fill(x,y,x+w,y+h,hover?0xffdbb65d:0xff40342c);
            g.fill(x+1,y+1,x+w-1,y+h-1,0xfff0e5cf);
            if(id<0) {
                g.fill(x+3,y+3,x+w-3,y+h-3,0xff65312f);
                g.fill(x+5,y+5,x+w-5,y+h-5,0xff422522);
                for(int yy=y+7;yy<y+h-6;yy+=4)for(int xx=x+7;xx<x+w-6;xx+=4)
                    if(((xx-x+yy-y)/4)%2==0)g.fill(xx,yy,xx+2,yy+2,0xff986a49);
            } else {
                g.drawString(font,rankLabel(id),x+3,y+3,0xff121212,false);
                int scale=w>=29?2:1;
                suit(g,id,x+(w-7*scale)/2,y+(h-SUITS[Game.suit(id)].length*scale)/2+2,scale);
            }
        }
        @Override public boolean mouseClicked(double mx,double my,int button) {
            if(super.mouseClicked(mx,my,button))return true;
            if(button==0 && !lobby && !end && view.getInt("turn")==view.getInt("seat") && !pending) {
                int[] h=view.getIntArray("hand");
                for(int i=0;i<h.length;i++) {
                    int x=handX(h.length)+i*(cardW()+gap()),y=handY();
                    if(mx>=x&&mx<x+cardW()&&my>=y-5&&my<y+cardH()){send(3,i);return true;}
                }
            }
            return false;
        }
        void panel(GuiGraphics g,int x,int y,int w,int h){g.fill(x,y,x+w,y+h,0xd0221915);g.fill(x,y,x+w,y+1,0xffa28754);}
        @Override public void render(GuiGraphics g,int mx,int my,float partial) {
            int x=width/2,y=height/2;
            if(lobby) {
                panel(g,x-94,y-62,188,144);
                g.drawCenteredString(font,"KSERI TABLE",x,y-52,0xfff2d89e);
                g.drawCenteredString(font,view.getInt("seat")==0?"Points to win (1 - 10000)":"Waiting for host",x,y-32,0xffeeeeee);
                if(view.getInt("seat")!=0)g.drawCenteredString(font,view.getString("host"),x,y-8,0xffeeeeee);
                else if(targetDraft<1||targetDraft>10000)g.drawCenteredString(font,"Invalid target",x,y+63,0xffff8888);
            } else {
                String opponent=view.getInt("seat")==0?view.getString("opponent"):view.getString("host");
                panel(g,5,5,105,43);
                g.drawString(font,"You",10,10,0xffefcf8b);
                g.drawString(font,"Total: "+view.getInt("myTotal"),10,21,0xffffffff);
                g.drawString(font,"Round: "+view.getInt("myRound"),10,32,0xffffffff);
                panel(g,width-110,29,105,43);
                g.drawString(font,opponent.length()>14?opponent.substring(0,14):opponent,width-105,34,0xffefcf8b);
                g.drawString(font,"Total: "+view.getInt("otherTotal"),width-105,45,0xffffffff);
                g.drawString(font,"Round: "+view.getInt("otherRound"),width-105,56,0xffffffff);
                g.drawCenteredString(font,"Round "+view.getInt("roundNumber")+" / Goal "+view.getInt("target"),x,8,0xffffffff);
                int other=view.getInt("otherCount");
                for(int i=0;i<other;i++)card(g,handX(other)+i*(cardW()+gap()),height/2-(int)(height*.41)+5,-1,false);
                int[] pile=view.getIntArray("pile");
                if(view.getInt("deck")>0) {
                    card(g,x-cardW()*2,y-cardH()/2,-1,false);
                    g.drawCenteredString(font,Integer.toString(view.getInt("deck")),x-cardW()*2+cardW()/2,y+cardH()/2+3,0xffffffff);
                }
                if(pile.length>0) {
                    int xx=x-cardW()/2,yy=y-cardH()/2;
                    for(int i=Math.max(0,pile.length-4);i<pile.length;i++) {
                        int d=pile.length-1-i;
                        card(g,xx-d*3,yy+d*2+(i==pile.length-1?animationTicks:0),pile[i],false);
                    }
                    g.drawCenteredString(font,pile.length+" on table",x,y+cardH()/2+7,0xffffffff);
                } else g.drawCenteredString(font,"Empty pile",x,y-3,0xffeeeeee);
                int[] hand=view.getIntArray("hand");
                for(int i=0;i<hand.length;i++) {
                    int xx=handX(hand.length)+i*(cardW()+gap()),yy=handY();
                    boolean hover=!end&&view.getInt("seat")==view.getInt("turn")&&mx>=xx&&mx<xx+cardW()&&my>=yy-5&&my<yy+cardH();
                    card(g,xx,yy-(hover?5:0),hand[i],hover);
                }
                g.drawCenteredString(font,end?"Round complete":view.getInt("turn")==view.getInt("seat")?"Your turn":opponent+"'s turn",x,height-13,0xfff4d38c);
                if(!end)g.drawCenteredString(font,view.getString("event"),x,y+cardH()/2+19,0xfff4d38c);
                if(end) {
                    panel(g,x-90,y-35,180,82);
                    int winner=view.getInt("winner");
                    g.drawCenteredString(font,winner<0?"Round complete":winner==view.getInt("seat")?"You win!":"Opponent wins",x,y-25,0xfff6d48f);
                    g.drawCenteredString(font,"Round: "+view.getInt("myRound")+" - "+view.getInt("otherRound"),x,y-11,0xffffffff);
                    g.drawCenteredString(font,"Total: "+view.getInt("myTotal")+" - "+view.getInt("otherTotal"),x,y+1,0xffffffff);
                    if(view.getInt("seat")!=0)g.drawCenteredString(font,"Waiting for host",x,y+23,0xffeeeeee);
                }
            }
            super.render(g,mx,my,partial);
        }
    }
}
