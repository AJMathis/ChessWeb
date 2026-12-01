import java.util.Scanner;

public class ChessTester {
    static Scanner scnr = new Scanner(System.in);
    public static void main(String[] args) {
///*
        MoveGen gen = new MoveGen();
        ChessEngine engine = new ChessEngine(gen);
        for (int i = 0; i < 6; i++) {
            System.out.println("Depth "+ i + ": " + perft(i, 0, gen));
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
                    game.move(from, to);
                    nodes += perft(depth - 1, color ^ 1, game);
                    game.undoMove(from, to);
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
