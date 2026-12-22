package Chess;

import static Chess.Constants.*;
import java.util.Scanner;

public class ChessTester {
    static Scanner scnr = new Scanner(System.in);
    public static void main(String[] args) {
///*
        System.out.println("starting:\n");
        MoveGen gen = new MoveGen();
        ChessEngine engine = new ChessEngine(gen);
        int[] perftExpected = {20,400,8902,197281,4865609};
        for (int i = 0; i < 5; i++) {
            long startTime = System.nanoTime();
            int perft = perft(i+1, 0, gen);
            long totalTime = (System.nanoTime() - startTime) / 1000000; // In millisec
            System.out.println("Depth "+ (i+1) + ": " + perft + ". Total Time: " + totalTime + ". " + (perft==perftExpected[i]));
        }

        System.out.println("\nkiwipete:\n");
        gen = new MoveGen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        engine = new ChessEngine(gen);
        int[] kiwiExpected = {48,2039,97862,4085603,193690690};
        for (int i = 0; i < 5; i++) {
            long startTime = System.nanoTime();
            int perft = perft(i+1, 0, gen);
            long totalTime = (System.nanoTime() - startTime) / 1000000; // In millisec
            System.out.println("Depth "+ (i+1) + ": " + perft + ". Total Time: " + totalTime + ". " + (perft==kiwiExpected[i]));
        }

    }


    public static int perft(int depth, int color, MoveGen game) {
        long pieces = game.board.occupancy[color];
        int nodes = 0;

        if(depth == 0) return 1;

        while(pieces != 0L) {
            int from = Long.numberOfTrailingZeros(pieces);
            long moves = game.getMoves(from, false);

            while(moves != 0L) {
                int to = Long.numberOfTrailingZeros(moves);

               try {
                   int last = game.isPromotion(from, to) ? KNIGHT : QUEEN;
                   for (int promo = QUEEN; promo >= last; promo--) {
                       game.move(from, to, promo);
                       nodes += perft(depth - 1, color ^ 1, game);
                       game.undoMove(from, to);
                   }
               } catch (IllegalArgumentException | IllegalStateException _) {}
               //System.out.println(from + "->" + to + " ");
               moves &= moves - 1L;
            }
            pieces &= pieces-1L;
        }
        return nodes;
    }

    public static int perftDivide(int depth, int color, MoveGen game) {
        long pieces = game.board.occupancy[color];
        int nodes = 0;

        if(depth == 0) return 1;

        while(pieces != 0L) {
            int from = Long.numberOfTrailingZeros(pieces);
            long moves = game.getMoves(from, false);

            while(moves != 0L) {
                int to = Long.numberOfTrailingZeros(moves);
                int count = 0;
                try {
                    game.move(from, to);
                    count = perft(depth - 1, color ^ 1, game);
                    nodes+= count;
                    game.undoMove(from, to);
                } catch (IllegalArgumentException | IllegalStateException _) {}
                System.out.println(toString(from) + "->" + toString(to) + ". " + count);
                moves &= moves - 1L;
            }
            pieces &= pieces-1L;
        }
        return nodes;
    }

    public static String toString(int sqr) {
        int file = sqr %8;
        int rank = sqr/8;
        return ("" + ((char)(file+97)) + (rank+1));
    }
    public static int toInt(String sqr) {
        char[] dim = sqr.toCharArray();

        int file = dim[0] - 'a';
        int rank = (dim[1]-'1');

        return (rank*8)+file;
    }
}
