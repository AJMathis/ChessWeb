package Chess;
import static Chess.Constants.*;

import java.util.Stack;

    public class MoveGen {

        Board board;
        int playerTurn;
        Stack<Integer> enPassant;
        Stack<Integer> takenPieces;
        Stack<Integer> promotion;
        int[] kingSqr;
        Stack<Integer> kingMoved;
        Stack<Integer> rookMoved;
        Stack<Integer> plies;

        static final long[][] pawnMoves = new long[2][64];
        static final long[][]pawnAttacks = new long[2][64];
        static final long[] knightMoves = new long[64];
        static final long[][] rayMoves = new long[8][64];
        static final long[] kingMoves = new long[64];

        public MoveGen(){
            board = new Board();
            playerTurn = WHITE;
            enPassant = new Stack<>();
            enPassant.add(NULL);
            takenPieces = new Stack<>();
            takenPieces.add(NULL);
            promotion = new Stack<>();
            promotion.add(NULL);
            kingSqr = new int[]{4,60};
            kingMoved = new Stack<>();
            kingMoved.add(0);
            rookMoved = new Stack<>();
            rookMoved.add(0);
            plies = new Stack<>();
            plies.add(0);

            buildMoves();
        }
        public MoveGen(String fen) {

            String[] fields = fen.trim().split("\\s+");
            if (fields.length < 4) throw new IllegalArgumentException("FEN needs at least 4 fields: " + fen);

            // 1. Piece placement (rank 8 first, file a first). Square index = rank*8 + file, a1 = 0.
            board = new Board();
            for (int color = WHITE; color <= BLACK; color++) {
                for (int piece = PAWN; piece <= KING; piece++) {
                    board.pieces[color][piece] = 0L;
                }
            }
            for(int color = WHITE; color <= ALL; color++){
                board.occupancy[color] = 0L;
            }
            kingSqr = new int[]{NULL, NULL};
            String[] ranks = fields[0].split("/");
            if (ranks.length != 8) throw new IllegalArgumentException("FEN board needs 8 ranks: " + fen);
            for (int i = 0; i < 8; i++) {
                int rank = 7 - i;
                int file = 0;
                for (char c : ranks[i].toCharArray()) {
                    if (Character.isDigit(c)) {
                        file += c - '0';
                        continue;
                    }
                    if (file > 7) throw new IllegalArgumentException("Too many squares on rank " + (rank + 1) + ": " + fen);
                    int color = Character.isUpperCase(c) ? WHITE : BLACK;
                    int piece = switch (Character.toLowerCase(c)) {
                        case 'p' -> PAWN;
                        case 'n' -> KNIGHT;
                        case 'b' -> BISHOP;
                        case 'r' -> ROOK;
                        case 'q' -> QUEEN;
                        case 'k' -> KING;
                        default -> throw new IllegalArgumentException("Bad piece '" + c + "' in FEN: " + fen);
                    };
                    int sqr = rank * 8 + file;
                    board.setSqr(sqr, piece, color);
                    if (piece == KING) kingSqr[color] = sqr;
                    file++;
                }
                if (file != 8) throw new IllegalArgumentException("Rank " + (rank + 1) + " does not have 8 squares: " + fen);
            }
            if (kingSqr[WHITE] == NULL || kingSqr[BLACK] == NULL) {
                throw new IllegalArgumentException("FEN must contain both kings: " + fen);
            }

            // 2. Side to move
            playerTurn = switch (fields[1]) {
                case "w" -> WHITE;
                case "b" -> BLACK;
                default -> throw new IllegalArgumentException("Bad side to move in FEN: " + fen);
            };

            // 3. Castling rights. rookMoved bit (color*2 + side): side 0 = queenside, 1 = kingside.
            //    A set bit means that right is gone.
            int rookState = 0b1111;
            if (!fields[2].equals("-")) {
                for (char c : fields[2].toCharArray()) {
                    switch (c) {
                        case 'K' -> rookState &= ~(1 << (WHITE * 2 + 1));
                        case 'Q' -> rookState &= ~(1 << (WHITE * 2));
                        case 'k' -> rookState &= ~(1 << (BLACK * 2 + 1));
                        case 'q' -> rookState &= ~(1 << (BLACK * 2));
                        default -> throw new IllegalArgumentException("Bad castling field in FEN: " + fen);
                    }
                }
            }
            rookMoved = new Stack<>();
            rookMoved.add(rookState);
            kingMoved = new Stack<>();
            kingMoved.add(0);

            // 4. En passant target square (the square behind the pawn that just moved two)
            enPassant = new Stack<>();
            if (fields[3].equals("-")) {
                enPassant.add(NULL);
            } else {
                if (fields[3].length() != 2) throw new IllegalArgumentException("Bad en passant square in FEN: " + fen);
                int file = fields[3].charAt(0) - 'a';
                int rank = fields[3].charAt(1) - '1';
                if (file < 0 || file > 7 || rank < 0 || rank > 7) {
                    throw new IllegalArgumentException("Bad en passant square in FEN: " + fen);
                }
                enPassant.add(rank * 8 + file);
            }

            // 5. Halfmove clock (optional; the fullmove number is not tracked)
            plies = new Stack<>();
            plies.add(fields.length > 4 ? Integer.parseInt(fields[4]) : 0);

            takenPieces = new Stack<>();
            takenPieces.add(NULL);
            promotion = new Stack<>();
            promotion.add(NULL);
            buildMoves();
        }
        public void move(int from, int to) {move(from, to, QUEEN,true);}
        public void move(int from, int to, boolean check) {move(from, to, QUEEN, check);}
        public void move(int from, int to, int promoPiece) {move(from, to, promoPiece, true);}
        public void move(int from, int to, int promoPiece, boolean check) {
            int color = board.getColor(from);
            int piece = board.getPiece(from);
            if (check && color != playerTurn) throw new IllegalArgumentException();
            if(check && !validMove(from, to)) throw new IllegalStateException();
            if(promoPiece < KNIGHT || promoPiece > QUEEN) throw new IllegalArgumentException("Cannot promote to Pawn or King");

            boolean isPassant = false;
            int takenPiece = board.getPiece(to);
            if(takenPiece==NULL && enPassant.peek()==to && piece==PAWN) {
                takenPiece = PAWN;
                isPassant = true;
            }
            int rookMoving = rookMoved.peek();
            if(takenPiece==ROOK) {
                int rank = (color^1)==WHITE?0:7;
                if((rookMoved.peek() & 3<<((color^1)*2)) != 3<<((color^1) * 2)) {
                    if(to==(rank*8) && (rookMoved.peek() & 1<<((color^1)*2)) == 0) {
                        rookMoving |=  (1<<((color^1)*2));
                    }
                    if(to==(rank*8+7) && (rookMoved.peek() & 1<<(((color^1)*2)+1)) == 0) {
                        rookMoving |= (1<<(((color^1)*2)+1));
                    }
                }
            }
            boolean isCastling = (piece == KING) && (to == from + 2 || to == from - 2);
            int passant = getEnPassant(from, to);
            enPassant.add(passant);
            playerTurn ^= 1;
            if(piece==KING) {
                kingSqr[color] = to;
                kingMoved.add(kingMoved.peek() | (1<<color));
            }
            if(piece==ROOK) {
                int file = board.getFile(from);
                int rank = board.getRank(from);
                if((file == 0 || file == 7) && (rank == 0 || rank == 7)) {
                    int side = file == 0 ? 0 : 1;
                    int displace = ((color * 2) + side);
                    rookMoving |= ((1 << displace));
                }
            }
            int promo = NULL;
            if(isPromotion(from, to)) {
                promo = promoPiece;
            }
            rookMoved.add(rookMoving);
            takenPieces.add(takenPiece);
            promotion.add(promo);
            if(takenPiece == NULL && piece != PAWN) {
                plies.add(plies.peek()+1);
            } else plies.add(0);

            board.move(from, to, isPassant, isCastling, promo);
        }
        public void undoMove(int from, int to) {
            int color = board.getColor(to);
            int piece = board.getPiece(to);

            playerTurn ^= 1;
            enPassant.pop();
            rookMoved.pop();
            plies.pop();
            if(piece==KING) {
                kingSqr[color] = from;
                kingMoved.pop();
            }

            int promo = promotion.pop();
            board.move(to ,from, false, false, promo==NULL?NULL:PAWN);
            int taken = takenPieces.pop();
            if(taken != NULL ) {
                if(to==enPassant.peek()){
                    int displace = color==WHITE?-8:8;
                    board.setSqr(to+displace, taken, color^1);
                } else {
                    board.setSqr(to, taken, color^1);
                }
            }
            if(piece == KING) {
                int rank = color==WHITE?0:7;
                if(to == from+2) {
                    board.clearSqr(to-1, ROOK, color);
                    board.setSqr((rank*8)+7, ROOK, color);
                } else if (to == from-2) {
                    board.clearSqr(to+1, ROOK, color);
                    board.setSqr((rank*8), ROOK, color);
                }
            }
        }
        public long getLegalMoves(int sqr) {
            int color = board.getColor(sqr);
            long moves = getMoves(sqr);
            long legalMoves = 0L;
            while (moves != 0L) {
                int i = Long.numberOfTrailingZeros(moves);
                move(sqr, i, false);
                if (!inCheck(color)) legalMoves |= 1L << i;
                undoMove(sqr, i);
                moves &= (moves - 1L);
            }
            return legalMoves;
        }
        public void buildMoves() {
            buildPawnMoves();
            buildKnightMoves();
            buildRayMoves();
            buildKingMoves();
        }
        public long getMoves(int sqr) {
            int piece = board.getPiece(sqr);
            return switch(piece) {
                case PAWN -> getPawnMoves(sqr);
                case KNIGHT -> getKnightMoves(sqr);
                case BISHOP -> getBishopMoves(sqr);
                case ROOK -> getRookMoves(sqr);
                case QUEEN -> getQueenMoves(sqr);
                case KING -> getKingMoves(sqr);
                default -> 0L;
            };
        }
        public void buildPawnMoves() {
            for(int sqr = 0; sqr < 64; sqr++) {
                for(int color = WHITE; color <= BLACK; color++) {
                    int startRank = color == WHITE ? 1 : 6;
                    int multi = color==WHITE?1:-1;
                    long moves = 0L;
                    long attacks = 0L;

                    if(board.onBoard(sqr+(8*multi))) {
                        moves = board.setSqr(moves, sqr+(8* multi));
                        if(board.getRank(sqr) == startRank && board.onBoard(sqr+(16*multi))) {
                            moves = board.setSqr(moves, sqr + (16 * multi));
                        }
                    }
                    if(sqr%8>0){
                        if(color == WHITE && board.onBoard(sqr+7)) {
                            moves = board.setSqr(moves, sqr+7);
                            attacks = board.setSqr(attacks, sqr+7);
                        }
                        else if(color == BLACK && board.onBoard(sqr-9)) {
                            moves = board.setSqr(moves, sqr-9);
                            attacks = board.setSqr(attacks, sqr-9);
                        }
                    }
                    if(sqr%8<7) {
                        if(color == WHITE && board.onBoard(sqr+9)) {
                            moves = board.setSqr(moves, sqr+9);
                            attacks = board.setSqr(attacks, sqr+9);
                        }
                        else if(color==BLACK && board.onBoard(sqr-7)) {
                            moves = board.setSqr(moves, sqr-7);
                            attacks = board.setSqr(attacks, sqr-7);
                        }
                    }
                    pawnMoves[color][sqr] = moves;
                    pawnAttacks[color][sqr] = attacks;
                }
            }
        }
        public long getPawnMoves(int sqr) {
            int color = board.getColor(sqr);
            long validMoves = 0L;
            long moves = pawnMoves[color][sqr];

            while (moves != 0L) {
                int to = Long.numberOfTrailingZeros(moves);

                if(board.getFile(to) == board.getFile(sqr)) {
                    if(!board.isOccupied(to)) {
                        if((to-sqr) == 16){
                            if(!board.isOccupied(to-8)) validMoves = board.setSqr(validMoves, to);
                        } else if((to-sqr) == -16) {
                            if(!board.isOccupied(to+8)) validMoves = board.setSqr(validMoves, to);
                        } else validMoves = board.setSqr(validMoves, to);
                    }
                } else {
                    if(board.isOccupied(to, color^1) || enPassant.peek() == to) validMoves = board.setSqr(validMoves, to);
                }
                moves &= moves - 1L;
            }
            return validMoves;
        }
        public void buildKnightMoves() {
            for(int sqr = 0; sqr < 64; sqr++) {
                long moves = 0L;
                if(sqr % 8 < 7) {
                    if(board.onBoard(sqr+17)) moves = board.setSqr(moves, sqr+17);
                    if(board.onBoard(sqr-15)) moves = board.setSqr(moves, sqr-15);
                    if(sqr%8<6) {
                        if(board.onBoard(sqr+10)) moves = board.setSqr(moves, sqr+10);
                        if(board.onBoard(sqr-6)) moves = board.setSqr(moves, sqr-6);
                    }
                }
                if(sqr % 8 > 0) {
                    if(board.onBoard(sqr-17)) moves = board.setSqr(moves, sqr-17);
                    if(board.onBoard(sqr+15)) moves = board.setSqr(moves, sqr+15);
                    if(sqr%8 > 1) {
                        if(board.onBoard(sqr-10)) moves = board.setSqr(moves, sqr-10);
                        if(board.onBoard(sqr+6)) moves = board.setSqr(moves, sqr+6);
                    }
                }
                knightMoves[sqr] = moves;
            }
        }
        public long getKnightMoves(int sqr) {
            int color = board.getColor(sqr);
            long validMoves = 0L;
            long moves = knightMoves[sqr];

            while (moves != 0L) {
                int to = Long.numberOfTrailingZeros(moves);
                if(!board.isOccupied(to, color)) {
                    validMoves = board.setSqr(validMoves, to);
                }
                moves &= moves - 1L;
            }

            return validMoves;
        }
        public void buildRayMoves() {
            for(int sqr = 0; sqr < 64; sqr++) {
                rayMoves[NORTH][sqr] = slidingMove(sqr, 0, 1);
                rayMoves[EAST][sqr] = slidingMove(sqr, 1, 0);
                rayMoves[SOUTH][sqr] = slidingMove(sqr, 0, -1);
                rayMoves[WEST][sqr] = slidingMove(sqr, -1, 0);
                rayMoves[NEAST][sqr] = slidingMove(sqr, 1, 1);
                rayMoves[SEAST][sqr] = slidingMove(sqr, 1, -1);
                rayMoves[NWEST][sqr] = slidingMove(sqr, -1, 1);
                rayMoves[SWEST][sqr] = slidingMove(sqr, -1, -1);
            }
        }
        public long getBishopMoves(int sqr) {
            int color = board.getColor(sqr);
            long NERay = rayMoves[NEAST][sqr];
            long SERay = rayMoves[SEAST][sqr];
            long NWRay = rayMoves[NWEST][sqr];
            long SWRay = rayMoves[SWEST][sqr];
            long validMoves = 0L;

            //NEAST
            long blockers = NERay & board.occupancy[ALL];
            if(blockers != 0) {
                int blocker = Long.numberOfTrailingZeros(blockers);
                NERay &= ~rayMoves[NEAST][blocker];
            }
            validMoves |= NERay;

            //NWEST
            blockers = NWRay & board.occupancy[ALL];
            if(blockers != 0) {
                int blocker = Long.numberOfTrailingZeros(blockers);
                NWRay &= ~rayMoves[NWEST][blocker];
            }
            validMoves |= NWRay;

            //SEAST
            blockers = SERay & board.occupancy[ALL];
            if(blockers != 0) {
                int blocker = 63 - Long.numberOfLeadingZeros(blockers);
                SERay &= ~rayMoves[SEAST][blocker];
            }
            validMoves |= SERay;

            //SWEST
            blockers = SWRay & board.occupancy[ALL];
            if(blockers != 0) {
                int blocker = 63 - Long.numberOfLeadingZeros(blockers);
                SWRay &= ~rayMoves[SWEST][blocker];
            }
            validMoves |= SWRay;

            return validMoves & ~board.occupancy[color];
        }
        public long getRookMoves(int sqr) {
            int color = board.getColor(sqr);
            long NRAY = rayMoves[NORTH][sqr];
            long SRAY = rayMoves[SOUTH][sqr];
            long ERAY = rayMoves[EAST][sqr];
            long WRAY = rayMoves[WEST][sqr];
            long validMoves = 0L;

            //NORTH
            long blockers = NRAY & board.occupancy[ALL];
            if(blockers != 0) {
                int blocker = Long.numberOfTrailingZeros(blockers);
                NRAY &= ~rayMoves[NORTH][blocker];
            }
            validMoves |= NRAY;

            //EAST
            blockers = ERAY & board.occupancy[ALL];
            if(blockers != 0) {
                int blocker = Long.numberOfTrailingZeros(blockers);
                ERAY &= ~rayMoves[EAST][blocker];
            }
            validMoves |= ERAY;

            //SOUTH
            blockers = SRAY & board.occupancy[ALL];
            if(blockers != 0) {
                int blocker = 63 - Long.numberOfLeadingZeros(blockers);
                SRAY &= ~rayMoves[SOUTH][blocker];
            }
            validMoves |= SRAY;

            //WEST
            blockers = WRAY & board.occupancy[ALL];
            if(blockers != 0) {
                int blocker = 63 - Long.numberOfLeadingZeros(blockers);
                WRAY &= ~rayMoves[WEST][blocker];
            }
            validMoves |= WRAY;

            return validMoves & ~board.occupancy[color];
        }
        public long getQueenMoves(int sqr) {
            return getBishopMoves(sqr) | getRookMoves(sqr);
        }
        public void buildKingMoves() {
            for(int sqr = 0; sqr < 64; sqr++) {
                long moves = 0L;
                if(board.onBoard(sqr+8)) moves = board.setSqr(moves, sqr+8);
                if(board.onBoard(sqr-8)) moves = board.setSqr(moves, sqr-8);
                if(sqr %  8 < 7) {
                    if(board.onBoard(sqr+9)) moves = board.setSqr(moves, sqr+9);
                    if(board.onBoard(sqr+1)) moves = board.setSqr(moves, sqr+1);
                    if(board.onBoard(sqr-7)) moves = board.setSqr(moves, sqr-7);
                }
                if(sqr %  8 > 0) {
                    if(board.onBoard(sqr-9)) moves = board.setSqr(moves, sqr-9);
                    if(board.onBoard(sqr-1)) moves = board.setSqr(moves, sqr-1);
                    if(board.onBoard(sqr+7)) moves = board.setSqr(moves, sqr+7);
                }
                kingMoves[sqr] = moves;
            }
        }
        public long getKingMoves(int sqr) {
            int color = board.getColor(sqr);
            long moves = kingMoves[sqr];

            long validMoves = kingMoves[sqr] & ~board.occupancy[color];

            if((kingMoved.peek() & (1<<color)) == 0) {
                int rookState = rookMoved.peek();
                if ((rookState & 3<<(color * 2)) != 3<<(color * 2)) {
                    if ((rookState & 2 << (color * 2)) == 0) {
                        boolean valid = true;
                        for(int i = 0; i <= 2; i++) {
                            if (i == 0) {
                                if (inCheck(color)) valid = false;
                            } else {
                                if (board.isOccupied(sqr + i)) valid = false;
                                else if (valid && inCheck(sqr, sqr + i, color)) valid = false;
                            }
                        }
                        if(valid) validMoves = board.setSqr(validMoves, sqr+2);
                    }
                    if ((rookState & 1 << (color * 2)) == 0) {
                        boolean valid = true;
                        for(int i = 0; i >= -2; i--) {

                            if (i == 0) {
                                if (inCheck(color)) valid = false;
                            } else {
                                if (board.isOccupied(sqr + i)) valid = false;
                                else if (valid && inCheck(sqr, sqr + i, color)) valid = false;
                            }
                        }
                        if(board.isOccupied(sqr-3)) valid = false;
                        if(valid) validMoves = board.setSqr(validMoves, sqr-2);
                    }
                }
            }
            return validMoves;
        }
        private long slidingMove(int sqr, int x, int y) {
            int displace = (y*8)+x;
            int currSqr = sqr+displace;
            long moves = 0L;

            while(true) {
                if((x>0 && currSqr % 8 == 0) || (x < 0 && currSqr % 8 == 7)) break;
                if(currSqr < 0 || currSqr > 63) break;
                if(board.onBoard(currSqr)) moves = board.setSqr(moves, currSqr);
                currSqr+=displace;
            }
            return moves;
        }
        private boolean validMove(int from, int to) {
            int piece = board.getPiece(from);
            int color = board.getColor(from);
            if(piece == NULL) return false;

            long moves = getMoves(from);
            return board.isOccupied(to, moves) && !inCheck(from, to, color);
        }
        public boolean inCheck (int from, int to, int color) {

            move(from, to, false);
            boolean check = inCheck(color);
            undoMove(from, to);
            return check;
        }
        public boolean inCheck(int color) {
            int k = kingSqr[color];
            long[] enemy = board.pieces[color^1];

            if((knightMoves[k] & enemy[KNIGHT]) != 0) return true;
            if((getBishopMoves(k) & (enemy[BISHOP] | enemy[QUEEN])) != 0) return true;
            if((getRookMoves(k) & (enemy[ROOK] | enemy[QUEEN])) != 0) return true;
            if((pawnAttacks[color][k] & enemy[PAWN]) != 0) return true;
            return (kingMoves[k] & enemy[KING]) != 0;
        }
        public boolean isPromotion(int from, int to) {
            int piece = board.getPiece(from);
            if(piece == PAWN) {
                return board.getRank(to) == 0 || board.getRank(to) == 7;
            }
            return false;
        }
        public boolean hasLegalMove(int color) {
            long pieces = board.occupancy[color];
            while (pieces != 0L) {
                int from = Long.numberOfTrailingZeros(pieces);
                if (getLegalMoves(from) != 0L) return true;
                pieces &= pieces - 1L;
            }
            return false;
        }
        public int gameStatus(int color) {
            if (hasLegalMove(color)) {
                if(plies.peek() >= 100 || isInsufficientMaterial()) return DRAW;
                return ONGOING;
            }
            return inCheck(color) ? CHECKMATE : DRAW;
        }
        public boolean isInsufficientMaterial() {
            int[][] numPieces = new int[2][6];
            int[] totalPieces = new int[2];

            for(int i = PAWN; i <= KING; i++) {
                for(int j = WHITE; j <= BLACK; j++) {
                    numPieces[j][i] = Long.bitCount(board.pieces[j][i]);
                    totalPieces[j] += numPieces[j][i];
                }
            }

            if(totalPieces[WHITE] == 1) {
                if(totalPieces[BLACK] == 1) return true;
                if(totalPieces[BLACK] == 2) {
                    if(numPieces[BLACK][KNIGHT] == 1) return true;
                    if(numPieces[BLACK][BISHOP] == 1) return true;
                }
            }
            if(totalPieces[BLACK] == 1) {
                if(totalPieces[WHITE] == 2) {
                    if(numPieces[WHITE][KNIGHT] == 1) return true;
                    if(numPieces[WHITE][BISHOP] == 1) return true;
                }
            }
            if(totalPieces[WHITE] == 2 && totalPieces[BLACK] == 2) {
                if(numPieces[WHITE][BISHOP] == 1 && numPieces[BLACK][BISHOP] ==1) {
                    return board.getSqrColor(Long.numberOfTrailingZeros(board.pieces[WHITE][BISHOP]))
                            == board.getSqrColor(Long.numberOfTrailingZeros(board.pieces[BLACK][BISHOP]));
                }
            }
            return false;
        }
        public double getPieceTotal(int piece, int color) {
            long pieces = board.pieces[color][piece];
            int numOf = 0;
            while(pieces != 0) {
                numOf++;
                pieces &= (pieces-1L);
            }
            int multi = switch(piece) {
                case PAWN -> 1;
                case KNIGHT, BISHOP -> 3;
                case ROOK -> 5;
                case QUEEN -> 9;
                case KING -> 200;
                default -> 0;
            };
            return numOf * multi;
        }
        private int getEnPassant(int from, int to) {
            int piece = board.getPiece(from);
            if(piece == PAWN) {
                int color = board.getColor(from);
                int multi = color==WHITE?1:-1;

                if(to == (from + (16 * multi))) return from + (8 * multi);
            }
            return NULL;
        }
        public String toString() {
            return board.toString();
        }
    }