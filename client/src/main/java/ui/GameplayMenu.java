package ui;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import model.GameData;
import serverfacade.ServerFacade;
import serverfacade.ServerFacadeException;
import serverfacade.ServerMessageObserver;
import websocket.messages.ErrorServerMessage;
import websocket.messages.LoadGameServerMessage;
import websocket.messages.NotificationServerMessage;
import websocket.messages.ServerMessage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Scanner;

public class GameplayMenu implements ServerMessageObserver {
    private final ServerFacade facade;
    private final Scanner scanner;
    private Integer gameID;
    private ChessGame.TeamColor perspective;
    private GameData gameData;

    public GameplayMenu(ServerFacade facade, Scanner scanner) {
        this.facade = facade;
        this.scanner = scanner;
    }

    public void enterGame(Integer gameID, ChessGame.TeamColor color) {
        this.gameID = gameID;
        this.perspective = color;
    }

    // Handles any gameplay command and then chooses the right helper func.
    public ClientStateEnum handle(String command, String[] words) {
        switch (command) {
            case "help" -> printHelp();
            case "redraw" -> drawGame(); //Redraw - it shows already but this is if they missed it.
            case "move" -> makeMove(words);
            case "leave" -> {return leaveGame();}
            case "resign" -> resignGame(scanner);
            case "highlight" -> highlight(words);
            default -> System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + "Unknown command." +
                    " Type help to see options." + EscapeSequences.SET_TEXT_COLOR_YELLOW);
        }
        return ClientStateEnum.GAMEPLAY; // If no switch, it stays the same.
    }

    private void makeMove(String[] words) {
        if (words.length != 3 && words.length != 4) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + "Usage: move <FROM> <TO> [PROMOTION]");
            return;
        }
        // Does NOT need a check for an unset gameData because it doesn't actually touch game data.
        ChessPosition from = positionFromText(words[1]);
        ChessPosition to = positionFromText(words[2]);
        if (from == null) { //It gets null back from the helper if its not a valid piece :)
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + words[1] + " is not a valid position.");
            return;
        }
        if (to == null) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + words[2] + " is not a valid position.");
            return;
        } // Note to self: Don't have to confirm its a pawn beacuse we already implemented that in other classes for phase 0 and phase 1.
        ChessPiece.PieceType promotionPiece = null; //Default is null
        if (words.length == 4) {
            promotionPiece = pieceFromText(words[3]);
            if (promotionPiece == null) {
                System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + words[3] + " must be a valid chess piece: knight (n)," +
                        " bishop (b), queen (q), rook (r)");
                return;
            }
        }
        try {
            facade.makeMove(gameID, new ChessMove(from, to, promotionPiece));
        } catch (ServerFacadeException e) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + e.getMessage());
        }
    }

    // Helper to turn text into a chess position
    private ChessPosition positionFromText(String text) {
        if (text.length() != 2) {
            return null;
        }
        char columnChar = Character.toUpperCase(text.charAt(0));
        char rowChar = text.charAt(1);
        int column = columnChar - 'A' + 1; // Weird syntax to convert to an integer but it works
        int row = rowChar - '0';
        if (column < 1 || column > 8 || row < 1 || row > 8) {
            return null;
        }
        return new ChessPosition(row, column);
    }

    // Helper to turn text into a promotion piece.
    private ChessPiece.PieceType pieceFromText(String text) {
        return switch (text.toLowerCase()) {
            case "queen", "q" -> ChessPiece.PieceType.QUEEN;
            case "rook", "r" -> ChessPiece.PieceType.ROOK;
            case "bishop", "b" -> ChessPiece.PieceType.BISHOP;
            case "knight", "n" -> ChessPiece.PieceType.KNIGHT;
            default -> null;
        };
    }

    private void highlight(String[] words) {
        if (words.length != 2) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + "Usage: highlight <POSITION>");
            return;
        }
        ChessPosition position = positionFromText(words[1]);
        if (position == null) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + words[1] + " is not a valid position.");
            return;
        }
        if (gameData == null) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + "Still loading the game. " +
                    "Try again in a moment." + EscapeSequences.SET_TEXT_COLOR_YELLOW);
            return;
        }

        Collection<ChessMove> possibleMoves = gameData.game().validMoves(position);
        if (possibleMoves == null) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + words[1] + " does not have a piece in it.");
            return;
        }
        Collection<ChessPosition> possiblePositions = new ArrayList<>();
        for (ChessMove move : possibleMoves) {
            possiblePositions.add(move.getEndPosition());
        }

        InGameUI ui = new InGameUI(gameData.game().getBoard(), perspective, possiblePositions, position);
        ui.drawBoard();
    }

    private ClientStateEnum leaveGame() {
        try {
            facade.leave(gameID);
            gameData = null;
            System.out.println(EscapeSequences.SET_TEXT_COLOR_GREEN + "You left the game."
                    + EscapeSequences.SET_TEXT_COLOR_YELLOW);
            return ClientStateEnum.POSTLOGIN;
        } catch (ServerFacadeException e) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + e.getMessage()
                    + EscapeSequences.SET_TEXT_COLOR_YELLOW);
            return ClientStateEnum.GAMEPLAY;
        }
    }

    private void resignGame(Scanner scanner) {
        System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + "Are you sure you want to resign? (type yes to confirm): "
                + EscapeSequences.SET_TEXT_COLOR_YELLOW);
        String answer = scanner.nextLine().trim().toLowerCase();
        if (!answer.equals("yes") && !answer.equals("y")) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_GREEN + "You are still in the game. You've got this!"
                    + EscapeSequences.SET_TEXT_COLOR_YELLOW);
            return;
        }
        try {
            facade.resign(gameID);
        } catch (ServerFacadeException e) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + e.getMessage()
                    + EscapeSequences.SET_TEXT_COLOR_YELLOW);
        }
    }

    @Override
    public void notify(ServerMessage message) {
        System.out.println(); // To get it off of the previous line.
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                LoadGameServerMessage newMessage = (LoadGameServerMessage) message;
                gameData = newMessage.getGame();
                drawGame();
            }
            case ERROR -> {
                ErrorServerMessage errorMessage = (ErrorServerMessage) message;
                System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + errorMessage.getErrorMessage()
                        + EscapeSequences.SET_TEXT_COLOR_YELLOW);
            }
            case NOTIFICATION -> {
                NotificationServerMessage notice = (NotificationServerMessage) message;
                System.out.println(EscapeSequences.SET_TEXT_COLOR_YELLOW + notice.getNotification());
            }
        }
        System.out.print(EscapeSequences.SET_TEXT_COLOR_BLUE + "[" + EscapeSequences.SET_TEXT_COLOR_WHITE
                + "GAMEPLAY" + EscapeSequences.SET_TEXT_COLOR_BLUE + "] " + EscapeSequences.SET_TEXT_COLOR_YELLOW
                + ">>> " + EscapeSequences.SET_TEXT_COLOR_YELLOW);
    }

    private void drawGame() {
        if (gameData == null) {
            System.out.println(EscapeSequences.SET_TEXT_COLOR_RED + "Still loading the game. " +
                    "Try again in a moment." + EscapeSequences.SET_TEXT_COLOR_YELLOW);
            return;
        }
        InGameUI ui = new InGameUI(gameData.game().getBoard(), perspective, new ArrayList<>(), null);
        ui.drawBoard();
    }

    private void printHelp() {
        System.out.println(EscapeSequences.SET_TEXT_COLOR_BLUE + "Since you are in the"
                + EscapeSequences.SET_TEXT_COLOR_WHITE + " GAMEPLAY " + EscapeSequences.SET_TEXT_COLOR_BLUE
                + "state, here are the available commands:" + EscapeSequences.SET_TEXT_COLOR_YELLOW);
        System.out.println("move <FROM> <TO> [PROMOTION] - To move a piece. If a pawn is promoting, choose the resulting" +
                " piece type: Q, R, B, N");
        System.out.println("redraw - redraws the game so you can see it again");
        System.out.println("highlight <SQUARE> - highlights a piece, showing legal moves");
        System.out.println("resign - Forfeits the match");
        System.out.println("leave - back to POSTLOGIN");
        System.out.println("help - view this menu");
    }
}