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
            boolean isCastling = false;
            if(piece==KING && (to==from+2 || to==from-2)) {
                isCastling = true;
            }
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

        public long getLegalMoves(int sqr, boolean attacking) {
            int color = board.getColor(sqr);
            long moves = getMoves(sqr, attacking);
            long legalMoves = 0L;
            while(moves != 0L) {
                int i = Long.numberOfTrailingZeros(moves);
                move(sqr, i, false);
                if(!inCheck(color)) legalMoves |= 1L<<i;
                undoMove(sqr, i);
                moves &= (moves - 1L);
            }
            return legalMoves;
        }

        public long getMoves(int sqr, boolean attacking) {
            int piece = board.getPiece(sqr);
            return switch(piece) {
                case PAWN -> getPawnMoves(sqr);
                case KNIGHT -> getKnightMoves(sqr);
                case BISHOP -> getBishopMoves(sqr);
                case ROOK -> getRookMoves(sqr);
                case QUEEN -> getQueenMoves(sqr);
                case KING -> getKingMoves(sqr, attacking);
                default -> 0L;
            };
        }
        public long getPawnMoves(int sqr) {
            int color = board.getColor(sqr);
            int multi = color==WHITE?1:-1;
            int startRank = color == WHITE ? 1 : 6;
            long moves = 0L;

            if(!board.isOccupied(sqr+(8* multi)) && board.onBoard(sqr+(8*multi))) {
                moves = board.setSqr(moves, sqr+(8* multi), color);
                if(board.getRank(sqr) == startRank && !board.isOccupied(sqr+(16* multi)) && board.onBoard(sqr+(16*multi))) {
                    moves = board.setSqr(moves, sqr + (16 * multi), color);
                }
            }
            if(sqr%8>0){
                if(color == WHITE && (board.isOccupied(sqr+7, color^1) || sqr+7 == enPassant.peek()) && board.onBoard(sqr+7)) {
                    moves = board.setSqr(moves, sqr+7, color);
                }
                else if(color == BLACK && (board.isOccupied(sqr-9, color^1) || sqr-9 == enPassant.peek()) && board.onBoard(sqr-9)) {
                    moves = board.setSqr(moves, sqr-9, color);
                }
            }
            if(sqr%8<7) {
                if(color == WHITE && (board.isOccupied(sqr+9, color^1) || sqr+9 == enPassant.peek()) && board.onBoard(sqr+9)) {
                    moves = board.setSqr(moves, sqr+9, color);
                }
                else if(color==BLACK && (board.isOccupied(sqr-7, color^1) || sqr-7 == enPassant.peek()) && board.onBoard(sqr-7)) {
                    moves = board.setSqr(moves, sqr-7, color);
                }
            }
            return moves;
        }
        public long getKnightMoves(int sqr) {
            int color = board.getColor(sqr);
            long moves = 0L;

            if(sqr % 8 < 7) {
                if(board.onBoard(sqr+17) && !board.isOccupied(sqr+17, color)) moves = board.setSqr(moves, sqr+17, color);
                if(board.onBoard(sqr-15) && !board.isOccupied(sqr-15, color)) moves = board.setSqr(moves, sqr-15, color);
                if(sqr%8<6) {
                    if(board.onBoard(sqr+10) && !board.isOccupied(sqr+10, color)) moves = board.setSqr(moves, sqr+10, color);
                    if(board.onBoard(sqr-6) && !board.isOccupied(sqr-6, color)) moves = board.setSqr(moves, sqr-6, color);
                }
            }
            if(sqr % 8 > 0) {
                if(board.onBoard(sqr-17) && !board.isOccupied(sqr-17, color)) moves = board.setSqr(moves, sqr-17, color);
                if(board.onBoard(sqr+15) && !board.isOccupied(sqr+15, color)) moves = board.setSqr(moves, sqr+15, color);
                if(sqr%8 > 1) {
                    if(board.onBoard(sqr-10) && !board.isOccupied(sqr-10, color)) moves = board.setSqr(moves, sqr-10, color);
                    if(board.onBoard(sqr+6) && !board.isOccupied(sqr+6, color)) moves = board.setSqr(moves, sqr+6, color);
                }
            }

            return moves;
        }
        public long getBishopMoves(int sqr) {
            int color = board.getColor(sqr);
            long moves = 0L;
            moves |= slidingMove(sqr, color, 1,1);
            moves |= slidingMove(sqr, color, -1,1);
            moves |= slidingMove(sqr, color, 1,-1);
            moves |= slidingMove(sqr, color, -1,-1);

            return moves;
        }
        public long getRookMoves(int sqr) {
            int color = board.getColor(sqr);
            long moves = 0L;
            moves |= slidingMove(sqr, color, 1,0);
            moves |= slidingMove(sqr, color, -1,0);
            moves |= slidingMove(sqr, color, 0,1);
            moves |= slidingMove(sqr, color, 0,-1);

            return moves;
        }
        public long getQueenMoves(int sqr) {
            int color = board.getColor(sqr);
            long moves = 0L;
            moves |= slidingMove(sqr, color, 1,0);
            moves |= slidingMove(sqr, color, -1,0);
            moves |= slidingMove(sqr, color, 0,1);
            moves |= slidingMove(sqr, color, 0,-1);
            moves |= slidingMove(sqr, color, 1,1);
            moves |= slidingMove(sqr, color, -1,1);
            moves |= slidingMove(sqr, color, 1,-1);
            moves |= slidingMove(sqr, color, -1,-1);

            return moves;
        }
        public long getKingMoves(int sqr, boolean attacking) {
            int color = board.getColor(sqr);
            long moves = 0L;

            if(!board.isOccupied(sqr+8, color) && board.onBoard(sqr+8)) moves = board.setSqr(moves, sqr+8, color);
            if(!board.isOccupied(sqr-8, color) && board.onBoard(sqr-8)) moves = board.setSqr(moves, sqr-8, color);
            if(sqr %  8 < 7) {
                if(!board.isOccupied(sqr+9, color) && board.onBoard(sqr+9)) moves = board.setSqr(moves, sqr+9, color);
                if(!board.isOccupied(sqr+1, color) && board.onBoard(sqr+1)) moves = board.setSqr(moves, sqr+1, color);
                if(!board.isOccupied(sqr-7, color) && board.onBoard(sqr-7)) moves = board.setSqr(moves, sqr-7, color);
            }
            if(sqr %  8 > 0) {
                if(!board.isOccupied(sqr-9, color) && board.onBoard(sqr-9)) moves = board.setSqr(moves, sqr-9, color);
                if(!board.isOccupied(sqr-1, color) && board.onBoard(sqr-1)) moves = board.setSqr(moves, sqr-1, color);
                if(!board.isOccupied(sqr+7, color) && board.onBoard(sqr+7)) moves = board.setSqr(moves, sqr+7, color);
            }
            if(!attacking && (kingMoved.peek() & (1<<color)) == 0) {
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
                        if(valid) moves = board.setSqr(moves, sqr+2, color);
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
                        if(valid) moves = board.setSqr(moves, sqr-2, color);
                    }
                }
            }
            return moves;
        }
        private long getAllMoves(int color, boolean attacking) {
            long moves = 0L;

            for(int i = 0; i < 64; i++) {
                if(board.isOccupied(i, color)) {
                    int piece = board.getPiece(i);
                    moves |= getMoves(i, attacking);
                }
            }
            return moves;
        }

        private long slidingMove(int sqr,  int color, int x, int y) {
            int displace = (y*8)+x;
            int currSqr = sqr+displace;
            long moves = 0L;

            while(true) {
                if((x>0 && currSqr % 8 == 0) || (x < 0 && currSqr % 8 == 7)) break;
                if(currSqr < 0 || currSqr > 63) break;
                if(board.onBoard(currSqr) && !board.isOccupied(currSqr, color)) moves = board.setSqr(moves, currSqr, color);
                if(board.isOccupied(currSqr)) break;
                currSqr+=displace;
            }
            return moves;
        }
        private boolean validMove(int from, int to) {
            int piece = board.getPiece(from);
            int color = board.getColor(from);
            if(piece == NULL) return false;

            long moves = getMoves(from, false);
            return board.isOccupied(to, moves) && !inCheck(from, to, color);
        }
        public boolean inCheck (int from, int to, int color) {

            move(from, to, false);

            long moves = getAllMoves(color^1, true);
            boolean valid = board.isOccupied(kingSqr[color], moves);
            undoMove(from, to);
            return valid;
        }
        public boolean inCheck(int color) {
            long moves = getAllMoves(color^1, true);
            return board.isOccupied(kingSqr[color], moves);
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
                if (getLegalMoves(from, false) != 0L) return true;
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
