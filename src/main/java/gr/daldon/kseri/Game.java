package gr.daldon.kseri;

import java.util.*;

/** Server-authoritative two-seat match; card ids 0..51, suits C,D,H,S. */
public final class Game {
    public static final int HAND_SIZE = 4;
    public static final int DEFAULT_TARGET = 101;
    public final int target;
    public final List<Integer> deck = new ArrayList<>(), pile = new ArrayList<>();
    public final List<List<Integer>> hands = List.of(new ArrayList<>(), new ArrayList<>());
    public final int[] total = new int[2], round = new int[2], captured = new int[2];
    private final Random rng;
    public int turn, starter=-1, roundNumber, moves, lastTaker = -1, winner = -1;
    public record Capture(int seat,int count,int top,int xeri) {}
    public final List<Capture> transfers=new ArrayList<>();
    public final List<List<Integer>> xerias=List.of(new ArrayList<>(),new ArrayList<>());
    public boolean roundOver;
    public String event = "";
    public Game(int target, Random rng) {
        if (target < 1 || target > 10000) throw new IllegalArgumentException("target");
        this.target = target; this.rng = rng; nextRound();
    }
    public static int rank(int c) { return c % 13 + 1; }
    public static int suit(int c) { return c / 13; }
    public static boolean takes(int card, int top) { return rank(card) == 11 || rank(card) == rank(top); }
    public static int value(int c) {
        int r = rank(c);
        if ((suit(c) == 0 && r == 2) || (suit(c) == 1 && r == 10)) return 2;
        return r == 1 || r == 11 ? 1 : 0;
    }
    public static int xeri(int card, List<Integer> pile) {
        if (pile.size() != 1 || rank(card) != rank(pile.get(0))) return 0;
        return rank(card) == 11 ? 20 : 10;
    }
    public int liveTotal(int seat) { return total[seat] + (roundOver ? 0 : round[seat]); }
    public void nextRound() {
        if (winner != -1 || (roundNumber != 0 && !roundOver)) return;
        roundNumber++; moves=0; roundOver = false; lastTaker = -1;
        Arrays.fill(round, 0); Arrays.fill(captured, 0); transfers.clear();xerias.forEach(List::clear);
        pile.clear(); deck.clear(); hands.forEach(List::clear);
        for (int i=0;i<52;i++) deck.add(i);
        Collections.shuffle(deck, rng);
        starter=starter<0?rng.nextInt(2):1-starter;turn=starter;
        deal();
        for (int i=0;i<4;i++) pile.add(draw());
        event = "New round";
    }
    private int draw() { return deck.remove(deck.size()-1); }
    private void deal() {
        for(int p:new int[]{turn,1-turn}) for(int i=0;i<HAND_SIZE;i++) if(!deck.isEmpty()) hands.get(p).add(draw());
    }
    public boolean play(int seat, int index) {
        if (roundOver || seat != turn || index < 0 || index >= hands.get(seat).size()) return false;
        transfers.clear();int card = hands.get(seat).remove(index); moves++;
        event = "Card played";
        if (!pile.isEmpty() && takes(card, pile.get(pile.size()-1))) {
            int bonus = xeri(card, pile);
            pile.add(card); collect(seat,bonus);
            if(bonus>0)xerias.get(seat).add(card);
            round[seat] += bonus; lastTaker = seat;
            event = bonus == 20 ? "Double Xeri! +20" : bonus == 10 ? "Xeri! +10" : "Cards captured";
        } else pile.add(card);
        turn = 1-seat;
        if (hands.get(0).isEmpty() && hands.get(1).isEmpty()) {
            if (deck.isEmpty()) finishRound(); else deal();
        }
        return true;
    }
    private void collect(int seat,int bonus) {
        if(!pile.isEmpty())transfers.add(new Capture(seat,pile.size(),pile.get(pile.size()-1),bonus));
        for (int c : pile) round[seat] += value(c);
        captured[seat] += pile.size(); pile.clear();
    }
    private void finishRound() {
        if (!pile.isEmpty()) collect(lastTaker < 0 ? 1-turn : lastTaker,0);
        if(captured[0]!=captured[1]) round[captured[0]>captured[1]?0:1]+=4;
        for(int p=0;p<2;p++) total[p] += round[p];
        roundOver = true;
        if (Math.max(total[0],total[1]) >= target && total[0] != total[1])
            winner = total[0] > total[1] ? 0 : 1;
    }
    public int botMove() {
        List<Integer> h = hands.get(1);
        int best = 0, bestScore = Integer.MIN_VALUE;
        for(int i=0;i<h.size();i++) {
            int c = h.get(i);
            int score = -value(c)*3 - (rank(c)==11 ? 5 : 0);
            if(!pile.isEmpty() && takes(c,pile.get(pile.size()-1)))
                score = 10 + pile.size() + xeri(c,pile)*4 + pile.stream().mapToInt(Game::value).sum()*3 - (rank(c)==11 ? 3 : 0);
            if(score>bestScore) { bestScore=score; best=i; }
        }
        return best;
    }
}
