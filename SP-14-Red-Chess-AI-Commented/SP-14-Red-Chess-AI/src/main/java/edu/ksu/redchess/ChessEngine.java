package edu.ksu.redchess;
import com.github.bhlangonijr.chesslib.*;
import com.github.bhlangonijr.chesslib.move.Move;
import java.util.concurrent.CancellationException;

public interface ChessEngine {
    public Move choose(Board board, int depth);

    @Override
    String toString();

}
