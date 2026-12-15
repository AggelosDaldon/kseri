package gr.daldon.kseri;
import java.util.*;
public final class GameTest {
    private static void require(boolean ok) { if(!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        require(Game.value(1)==2 && Game.value(22)==2);
        require(Game.value(0)==1 && Game.value(10)==1 && Game.value(12)==0);
        require(Game.xeri(10,List.of(23))==20);
        require(Game.xeri(10,List.of(0))==0);
        require(Game.xeri(5,List.of(18))==10);
        require(Game.xeri(5,List.of(18,31))==0);
        for(int kind=0;kind<3;kind++){
            Game g=new Game(101,new Random(kind));
            g.deck.clear();g.pile.clear();g.hands.forEach(List::clear);
            g.turn=0;
            if(kind==0){g.pile.add(5);g.hands.get(0).add(18);}
            else if(kind==1){g.pile.addAll(List.of(5,6));g.hands.get(0).add(19);}
            else{g.pile.addAll(List.of(5,6));g.hands.get(0).add(10);}
            g.hands.get(1).add(12);
            require(g.play(0,0)&&g.lastTaker==0);
            int before=g.captured[0];
            require(g.play(1,0)&&g.roundOver&&g.captured[0]==before+1);
            require(g.transfers.get(0).seat()==0);
            require(g.xerias.get(0).size()==(kind==0?1:0));
        }
        for(int seed=0;seed<100;seed++) {
            Game g=new Game(101,new Random(seed));
            int rounds=0;
            while(g.winner<0 && rounds++<100) {
                require(g.hands.get(0).size()==4 && g.hands.get(1).size()==4 && g.pile.size()==4);
                require(!g.play(1-g.turn,0));
                while(!g.roundOver) {
                    require(g.play(g.turn,0));
                    require(g.captured[0]+g.captured[1]+g.pile.size()+g.deck.size()+g.hands.get(0).size()+g.hands.get(1).size()==52);
                }
                require(g.captured[0]+g.captured[1]==52);
                for(Game.Capture cap:g.transfers)if(cap.xeri()>0)require(g.xerias.get(cap.seat()).contains(cap.top()));
                if(g.transfers.size()>1)require(g.transfers.get(g.transfers.size()-1).seat()==g.lastTaker);
                require((g.round[0]+g.round[1]-12)%10==(g.captured[0]==g.captured[1]?0:4));
                require(g.liveTotal(0)==g.total[0] && g.liveTotal(1)==g.total[1]);
                if(g.winner<0) {int starter=g.starter;g.nextRound();require(g.starter==1-starter && g.turn==g.starter);}
            }
            require(g.winner>=0 && g.total[g.winner]>=101);
        }
        System.out.println("Kseri rules tests passed");
    }
}
