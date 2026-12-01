public class EvalUtils {

    public static MoveGen game;
    public static int[][] tables = {{
            0,  0,  0,  0,  0,  0,  0,  0,
            50, 50, 50, 50, 50, 50, 50, 50,
            10, 10, 20, 30, 30, 20, 10, 10,
            5,  5, 10, 25, 25, 10,  5,  5,
            0,  0,  0, 20, 20,  0,  0,  0,
            5, -5,-10,  0,  0,-10, -5,  5,
            5, 10, 10,-20,-20, 10, 10,  5,
            0,  0,  0,  0,  0,  0,  0,  0
        },{
            -50,-40,-30,-30,-30,-30,-40,-50,
            -40,-20,  0,  0,  0,  0,-20,-40,
            -30,  0, 10, 15, 15, 10,  0,-30,
            -30,  5, 15, 20, 20, 15,  5,-30,
            -30,  0, 15, 20, 20, 15,  0,-30,
            -30,  5, 10, 15, 15, 10,  5,-30,
            -40,-20,  0,  5,  5,  0,-20,-40,
            -50,-40,-30,-30,-30,-30,-40,-50,
        },{
            -20,-10,-10,-10,-10,-10,-10,-20,
            -10,  0,  0,  0,  0,  0,  0,-10,
            -10,  0,  5, 10, 10,  5,  0,-10,
            -10,  5,  5, 10, 10,  5,  5,-10,
            -10,  0, 10, 10, 10, 10,  0,-10,
            -10, 10, 10, 10, 10, 10, 10,-10,
            -10,  5,  0,  0,  0,  0,  5,-10,
            -20,-10,-10,-10,-10,-10,-10,-20,
        },{
            0,  0,  0,  0,  0,  0,  0,  0,
            5, 10, 10, 10, 10, 10, 10,  5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            0,  0,  0,  5,  5,  0,  0,  0,
        },{
            -20,-10,-10, -5, -5,-10,-10,-20,
            -10,  0,  0,  0,  0,  0,  0,-10,
            -10,  0,  5,  5,  5,  5,  0,-10,
            -5,  0,  5,  5,  5,  5,  0, -5,
            0,  0,  5,  5,  5,  5,  0, -5,
            -10,  5,  5,  5,  5,  5,  0,-10,
            -10,  0,  5,  0,  0,  0,  0,-10,
            -20,-10,-10, -5, -5,-10,-10,-20,
        },{
            -30,-40,-40,-50,-50,-40,-40,-30,
            -30,-40,-40,-50,-50,-40,-40,-30,
            -30,-40,-40,-50,-50,-40,-40,-30,
            -30,-40,-40,-50,-50,-40,-40,-30,
            -20,-30,-30,-40,-40,-30,-30,-20,
            -10,-20,-20,-20,-20,-20,-20,-10,
            20, 20,  0,  0,  0,  0, 20, 20,
            20, 30, 10,  0,  0, 10, 30, 20,
        }};

    public static double evaluate(MoveGen gen, int color) {
        game = gen;
        int multi = color==0?1:-1;
        int status = game.gameStatus(color);
        if(status == 0) return -1000;
        if(status == 1) return 0;

        double eval = evaluatePieces();
        eval += evaluateMobility();
        eval += evaluateTables();
        return eval*multi;
    }
    private static double evaluatePieces(){
        double eval = game.getPieceTotal(0, 0) - game.getPieceTotal(0,1);
        eval += game.getPieceTotal(1, 0) - game.getPieceTotal(1,1);
        eval += game.getPieceTotal(2, 0) - game.getPieceTotal(2,1);
        eval += game.getPieceTotal(3, 0) - game.getPieceTotal(3,1);
        eval += game.getPieceTotal(4, 0) - game.getPieceTotal(4,1);
        eval += game.getPieceTotal(5, 0) - game.getPieceTotal(5,1);
        return eval;
    }

    private static double evaluateMobility() {
        double eval = evaluatePieceMobility(1, 0) - evaluatePieceMobility(1,1);
        eval += evaluatePieceMobility(2, 0) - evaluatePieceMobility(2,1);
        eval += evaluatePieceMobility(3, 0) - evaluatePieceMobility(3,1);
        eval += evaluatePieceMobility(4, 0) - evaluatePieceMobility(4,1);
        return eval;
    }
    private static double evaluatePieceMobility(int piece, int color) {
        long pieces = game.board.pieces[color][piece];
        int moves = 0;
        while (pieces != 0) {
            int sqr = Long.numberOfTrailingZeros(pieces);
            moves+=Long.bitCount(game.getMoves(sqr, false));
            pieces &= (pieces - 1L);
        }
        double multi = switch(piece) {
            case 1, 2 -> 0.03;
            case 3 -> 0.02;
            case 4 -> 0.01;
            default -> 0;
        };
        return moves * multi;
    }

    private static double evaluateTables() {
        double eval = evaluateTables(0,0) - evaluateTables(0,1);
        eval += evaluateTables(1,0) - evaluateTables(1,1);
        eval += evaluateTables(2,0) - evaluateTables(2,1);
        eval += evaluateTables(3,0) - evaluateTables(3,1);
        eval += evaluateTables(4,0) - evaluateTables(4,1);
        eval += evaluateTables(5,0) - evaluateTables(5,1);

        return eval;
    }
    private static double evaluateTables(int piece, int color) {
        double eval = 0.0;
        int[] table = tables[piece];
        long pieces = game.board.pieces[color][piece];
        while (pieces != 0) {
            int sqr = Long.numberOfTrailingZeros(pieces);
            if(color==0) sqr^=56;
            eval += (table[sqr] * 0.01);
            pieces &= (pieces -1L);
        }

        return eval;
    }

}
