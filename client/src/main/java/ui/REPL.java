package ui;

import serverfacade.*;

import java.util.Scanner;

public class REPL {
    private final ServerFacade facade;
    private final PreLoginMenu preLoginMenu;
    private final PostLoginMenu postLoginMenu;
    private final GameplayMenu gameplayMenu;
    private final Scanner scanner;
    private ClientStateEnum state = ClientStateEnum.PRELOGIN; // Starts as a prelogin

    public REPL(int port) {
        facade = new ServerFacade(port);
        scanner = new Scanner(System.in);
        preLoginMenu = new PreLoginMenu(facade);
        gameplayMenu = new GameplayMenu(facade, scanner);
        postLoginMenu = new PostLoginMenu(facade, gameplayMenu);
    }

    public void run() {
        System.out.println(EscapeSequences.SET_BG_COLOR_LIGHT_GREY + EscapeSequences.SET_TEXT_COLOR_BLUE +
                "Welcome to the Chess server. Type a command to get started (try 'help').");
        while (true) { //Does this loop over and over (the REPL) until someone types quit command
            System.out.print(EscapeSequences.SET_TEXT_COLOR_BLUE + "[" + EscapeSequences.SET_TEXT_COLOR_WHITE
                    + state + EscapeSequences.SET_TEXT_COLOR_BLUE + "] " + EscapeSequences.SET_TEXT_COLOR_YELLOW
                    + ">>> ");
            String[] words = scanner.nextLine().trim().split("\\s+");
            String command = words[0].toLowerCase();
            if (command.equals("quit")) {
                System.out.println(EscapeSequences.SET_TEXT_COLOR_BLUE + "Leaving the chess client...");
                break;
            }
            ClientStateEnum before = state; // Saves the state before it handles.
            state = switch (state) {
                case PRELOGIN -> preLoginMenu.handle(command, words);
                case POSTLOGIN -> postLoginMenu.handle(command, words);
                case GAMEPLAY -> gameplayMenu.handle(command, words);
            };

            if ((before == ClientStateEnum.PRELOGIN || before == ClientStateEnum.GAMEPLAY) && state == ClientStateEnum.POSTLOGIN) {
                postLoginMenu.updateGamesList();
            }
        }
    }
}
