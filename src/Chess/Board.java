package Chess;
import static Chess.Constants.*;

public class Board {
    long[][] pieces;
    long[] occupancy;

    public Board() {
        this.pieces = new long[2][6];
        this.occupancy = new long[3];
        initPieces();
    }

    private void initPieces() {
        this.pieces[WHITE][PAWN] = 0x000000000000FF00L;
        this.pieces[BLACK][PAWN] = 0x00FF000000000000L;
        this.pieces[WHITE][KNIGHT] = 0x0000000000000042L;
        this.pieces[BLACK][KNIGHT] = 0x4200000000000000L;
        this.pieces[WHITE][BISHOP] = 0x0000000000000024L;
        this.pieces[BLACK][BISHOP] = 0x2400000000000000L;
        this.pieces[WHITE][ROOK] = 0x0000000000000081L;
        this.pieces[BLACK][ROOK] = 0x8100000000000000L;
        this.pieces[WHITE][QUEEN] = 0x0000000000000008L;
        this.pieces[BLACK][QUEEN] = 0x0800000000000000L;
        this.pieces[WHITE][KING] = 0x0000000000000010L;
        this.pieces[BLACK][KING] = 0x1000000000000000L;
        setOcc();
    }
    private void setOcc() {
        occupancy[WHITE] = 0x0;
        occupancy[BLACK] = 0x0;
        occupancy[ALL] = 0x0;
        for(int i = PAWN; i <= KING; i++) {
            occupancy[WHITE] |= pieces[WHITE][i];
            occupancy[BLACK] |= pieces[BLACK][i];
        }
        occupancy[ALL] = occupancy[WHITE] | occupancy[BLACK];
    }

    //Public Methods
    public void move(int from, int to) {
        move(from, to, false, false, NULL);
    }
    public void move(int from, int to, boolean passant, boolean castling, int promo) {
        int color = getColor(from);
        int piece = getPiece(from);

        clearSqr(from, piece, color);
        if(passant) {
            int displace = color==WHITE?-8:8;
            clearSqr(to+displace, PAWN, color^1);
        } else {
            clearSqr(to, getPiece(to), color ^ 1);
        }

        if(castling) {
            int file = to>from?7:0;
            int sqr = (getRank(from) * 8) + file;
            clearSqr(sqr, ROOK, color);
            setSqr(to+(file==7?-1:1), ROOK, color);
        }

        if(promo != NULL) piece = promo;

        setSqr(to, piece, color);
    }

    public boolean isOccupied(int sqr, long occupancy) {
        return ((1L<<sqr) & occupancy) != 0;
    }
    public boolean isOccupied(int sqr) {
        return ((1L<<sqr) & this.occupancy[ALL]) != 0;
    }
    public boolean isOccupied(int sqr, int color) {
        return ((1L<<sqr) & this.occupancy[color]) != 0;
    }
    public boolean onBoard(int sqr) {
        return (sqr >=0 && sqr <=63);
    }

    //BitBoard Methods
    public long setSqr(long board, int sqr, int color) {
        return board | 1L<<sqr;
    }

    //SQR Editing
    public void clearSqr(int sqr, int piece, int color) {
        if(piece == NULL) return;
        pieces[color][piece] &= ~(1L<<sqr);
        occupancy[color] &= ~(1L<<sqr);
        occupancy[ALL] &= ~(1L<<sqr);
    }
    public void setSqr(int sqr, int piece, int color) {
        if(piece == NULL) return;
        pieces[color][piece] |= 1L<<sqr;
        occupancy[color] |= 1L<<sqr;
        occupancy[ALL] |= 1L<<sqr;
    }


    //Getters
    public int getPiece(int sqr) {
        int color = getColor(sqr);
        if(color == NULL) return NULL;

        for(int i = PAWN; i <= KING; i++) {
            if(isOccupied(sqr,pieces[color][i])) return i;
        }
        return NULL;
    }
    public int getSqrColor(int sqr) {
        if((getRank(sqr) + getFile(sqr)) % 2 == 1) return 1;
        return 0;
    }
    public int getColor(int sqr) {
        if(isOccupied(sqr,occupancy[WHITE])) return WHITE;
        else if(isOccupied(sqr, occupancy[BLACK])) return BLACK;
        else return NULL;
    }
    public int getRank(int sqr) {
        return sqr / 8;
    }
    public int getFile(int sqr) {
        return sqr % 8;
    }

    public String toString() {
        StringBuilder str = new StringBuilder();
        for(int i = 7; i >= 0; i--) {
            for(int j = 0; j < 8; j++) {
                str.append(String.valueOf(getPiece((i*8)+j)+1));
            }
            str.append("\n");
        }
        return str.toString();
    }

}
