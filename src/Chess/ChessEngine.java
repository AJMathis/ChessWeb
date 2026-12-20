package Chess;
import static Chess.Constants.*;

public class ChessEngine {
    MoveGen game;
    int depth;

    public ChessEngine(MoveGen game) {
        this.game = game;
        this.depth = 4;
    }

    public void move() {
        int color = game.playerTurn;
        double max = Double.NEGATIVE_INFINITY;
        int bestFrom = NULL;
        int bestTo = NULL;
        long pieces = game.board.occupancy[color];
        while(pieces != 0L) {
            int from = Long.numberOfTrailingZeros(pieces);
            long moves = game.getLegalMoves(from, false);

            while(moves != 0L) {
                int to = Long.numberOfTrailingZeros(moves);

                game.move(from, to);
                double eval = -negaMax(this.depth, color^1, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
                game.undoMove(from, to);

                if(eval > max || bestFrom == -1) {
                    max=eval;
                    bestFrom = from;
                    bestTo = to;
                }

                moves &= moves - 1L;
            }
            pieces &= pieces-1L;
        }
        if(bestFrom != NULL && bestTo != NULL) game.move(bestFrom, bestTo);
    }

    public double negaMax(int depth, int color, double alpha, double beta) {
        if(depth==0) return EvalUtils.evaluate(game, color);
        double max = Double.NEGATIVE_INFINITY;
        long pieces = game.board.occupancy[color];

        while(pieces != 0L) {
            int from = Long.numberOfTrailingZeros(pieces);
            long moves = game.getLegalMoves(from, false);

            while(moves != 0L) {
                int to = Long.numberOfTrailingZeros(moves);

                    game.move(from, to);
                    double score = -negaMax(depth-1, color^1, -beta, -alpha);
                    game.undoMove(from,to);

                    if(score > max) max=score;
                    alpha = Math.max(alpha, max);
                    if(beta <= alpha) break;

                moves &= moves - 1L;
            }
            if(beta <= alpha) break;
            pieces &= pieces-1L;
        }
        return max;
    }
}
