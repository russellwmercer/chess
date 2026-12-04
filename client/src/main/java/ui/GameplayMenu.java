package ui;

import chess.ChessGame;
import model.GameData;
import serverfacade.ServerFacade;
import serverfacade.ServerFacadeException;
import serverfacade.ServerMessageObserver;
import websocket.messages.ErrorServerMessage;
import websocket.messages.LoadGameServerMessage;
import websocket.messages.NotificationServerMessage;
import websocket.messages.ServerMessage;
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

    private void makeMove(String[] words) {}

    private void highlight(String[] words) {}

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
        InGameUI ui = new InGameUI(gameData.game().getBoard(), perspective);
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