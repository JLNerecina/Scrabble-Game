package com.example.scrabblegame;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.*;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.Timer;
import java.util.stream.Collectors;

public class ScrabbleGame extends Application {
    private static final int SIZE = 15;
    private static final int TILE_SIZE = 45;
    private Button[][] boardButtons = new Button[SIZE][SIZE];
    private Map<Button, String> bonusMap = new HashMap<>();
    private List<Character> playerRack = new ArrayList<>();
    private List<Character> aiRack = new ArrayList<>();
    private HBox rackBox = new HBox(5);
    private Label scoreLabel = new Label("Score: 0 | AI: 0");
    private Label turnLabel = new Label("Turn: Player");
    private int playerScore = 0;
    private int aiScore = 0;
    private boolean isPlayerTurn = true;
    private Set<String> dictionary = new HashSet<>();
    private Map<Character, Integer> letterScores = new HashMap<>();
    private boolean isFirstMove = true;
    private Random random = new Random();
    private List<Character> tileBag = new ArrayList<>();
    private Map<Button, Character> placedTiles = new HashMap<>(); // Track placed tiles and original chars
    private Character blankTileChoice = null; // Track blank tile choice
    private int aiPassCount = 0; // Track AI pass count
    private static final int CENTER_INDEX = SIZE / 2; // Assuming SIZE is odd

    @Override
    public void start(Stage primaryStage) {
        initializeTileBag();
        loadDictionary();
        initializeLetterScores();

        BorderPane root = new BorderPane();
        root.setCenter(createBoard());
        root.setRight(createControlPanel());
        root.setBottom(createRackPanel());

        dealInitialTiles();
        updateRackDisplay();

        Scene scene = new Scene(root);
        primaryStage.setTitle("Scrabble Game");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    private void initializeTileBag() {
        addTiles('A', 9);
        addTiles('B', 2);
        addTiles('C', 2);
        addTiles('D', 4);
        addTiles('E', 12);
        addTiles('F', 2);
        addTiles('G', 3);
        addTiles('H', 2);
        addTiles('I', 9);
        addTiles('J', 1);
        addTiles('K', 1);
        addTiles('L', 4);
        addTiles('M', 2);
        addTiles('N', 6);
        addTiles('O', 8);
        addTiles('P', 2);
        addTiles('Q', 1);
        addTiles('R', 6);
        addTiles('S', 4);
        addTiles('T', 6);
        addTiles('U', 4);
        addTiles('V', 2);
        addTiles('W', 2);
        addTiles('X', 1);
        addTiles('Y', 2);
        addTiles('Z', 1);
        addTiles(' ', 2); // Blanks
        Collections.shuffle(tileBag);
    }

    private void addTiles(char letter, int count) {
        for (int i = 0; i < count; i++) {
            tileBag.add(letter);
        }
    }

    private void dealInitialTiles() {
        drawTiles(playerRack, 7);
        drawTiles(aiRack, 7);
    }

    private void drawTiles(List<Character> rack, int count) {
        for (int i = 0; i < count && !tileBag.isEmpty(); i++) {
            rack.add(tileBag.remove(0));
        }
    }

    private GridPane createBoard() {
        GridPane board = new GridPane();
        board.setPadding(new Insets(10));
        board.setHgap(1);
        board.setVgap(1);

        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) {
                Button tile = new Button(getLabel(i, j));
                tile.setPrefSize(TILE_SIZE, TILE_SIZE);
                tile.setWrapText(true);
                tile.setTextAlignment(TextAlignment.CENTER);
                tile.setFont(Font.font("Arial", FontWeight.BOLD, 10));
                tile.setStyle("-fx-background-color: " + getColor(i, j) + ";");
                bonusMap.put(tile, getLabel(i, j));
                int row = i, col = j;
                tile.setOnDragOver(e -> {
                    if (e.getGestureSource() != tile && e.getDragboard().hasString() && tile.getUserData() == null) {
                        e.acceptTransferModes(TransferMode.MOVE);
                    }
                    e.consume();
                });
                tile.setOnDragDropped(e -> {
                    if (!isPlayerTurn) return;
                    Dragboard db = e.getDragboard();
                    String draggedLetter = db.getString();
                    if (db.hasString() && tile.getUserData() == null) {
                        char letterToPlace = draggedLetter.charAt(0);
                        if (draggedLetter.length() > 1) { // Blank tile
                            letterToPlace = draggedLetter.charAt(1);
                            blankTileChoice = letterToPlace;
                        }

                        tile.setText(letterToPlace + "\n" + letterScores.get(letterToPlace));
                        tile.setUserData(String.valueOf(letterToPlace));
                        placedTiles.put(tile, draggedLetter.charAt(0)); // Store original char
                        playerRack.remove((Character) draggedLetter.charAt(0));
                        updateRackDisplay();
                        e.setDropCompleted(true);
                    } else e.setDropCompleted(false);
                    e.consume();
                });
                tile.setOnMouseClicked(e -> {
                    if (isPlayerTurn && tile.getUserData() != null) {
                        char originalLetter = placedTiles.remove(tile);
                        tile.setText(bonusMap.get(tile));
                        tile.setUserData(null);
                        playerRack.add(originalLetter);
                        updateRackDisplay();
                    }
                });
                board.add(tile, j, i);
                boardButtons[i][j] = tile;
            }
        }
        return board;
    }

    private VBox createControlPanel() {
        VBox panel = new VBox(10);
        panel.setPadding(new Insets(10));
        Button submitBtn = new Button("Submit Word");
        submitBtn.setOnAction(e -> submitWord());
        Button resetBtn = new Button("Reset Game");
        resetBtn.setOnAction(e -> resetGame());
        Button swapBtn = new Button("Swap Tiles");
        swapBtn.setOnAction(e -> swapPlayerTiles());

        // Add Pass Button
        Button passBtn = new Button("Pass Turn");
        passBtn.setOnAction(e -> passTurn());

        // Add Dictionary Search Button
        Button dictSearchBtn = new Button("Search Dictionary");
        dictSearchBtn.setOnAction(e -> searchDictionary());

        panel.getChildren().addAll(turnLabel, scoreLabel, submitBtn, swapBtn, passBtn, dictSearchBtn, resetBtn);
        return panel;
    }

    private HBox createRackPanel() {
        rackBox.setPadding(new Insets(10));
        rackBox.setAlignment(Pos.CENTER);
        return rackBox;
    }

    private void updateRackDisplay() {
        rackBox.getChildren().clear();
        for (char c : playerRack) {
            Label tile = new Label(String.valueOf(c).equals(" ") ? "_ " + letterScores.get('A') : c + "\n" + letterScores.get(c)); // Show blank tile as _
            tile.setPrefSize(TILE_SIZE, TILE_SIZE);
            tile.setAlignment(Pos.CENTER);
            tile.setFont(Font.font("Arial", FontWeight.BOLD, 12));
            tile.setStyle("-fx-background-color: beige; -fx-border-color: black;");
            tile.setOnDragDetected(e -> {
                Dragboard db = tile.startDragAndDrop(TransferMode.MOVE);
                ClipboardContent content = new ClipboardContent();
                content.putString(String.valueOf(c)); // Send original char
                if (String.valueOf(c).equals(" ")) {
                    TextInputDialog dialog = new TextInputDialog("A");
                    dialog.setTitle("Choose Letter");
                    dialog.setHeaderText("Choose the letter for the blank tile");
                    dialog.setContentText("Enter letter:");
                    Optional<String> result = dialog.showAndWait();
                    result.ifPresent(letter -> {
                        if (letter.length() == 1 && Character.isLetter(letter.toUpperCase().charAt(0))) {
                            content.putString(" " + letter.toUpperCase().charAt(0)); // Send blank + chosen letter
                        } else {
                            content.putString(" " + 'A'); // Default to A
                        }
                    });

                }
                db.setContent(content);
                e.consume();
            });
            rackBox.getChildren().add(tile);
        }
    }

    private void refillRack(List<Character> rack) {
        drawTiles(rack, 7 - rack.size());
        if (rack == playerRack) updateRackDisplay();
    }

    private void submitWord() {
        placedTiles.clear(); // Clear placedTiles at the start of the method

        Map<Button, String> placed = new HashMap<>();
        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) {
                Object ud = boardButtons[i][j].getUserData();
                if (ud != null && !bonusMap.get(boardButtons[i][j]).equals(ud)) {
                    placed.put(boardButtons[i][j], (String) ud);
                }
            }
        }

        if (placed.isEmpty()) {
            showAlert("You need to place at least one tile.");
            return;
        }

        if (isFirstMove && !placed.keySet().stream().anyMatch(button -> GridPane.getRowIndex(button) == 7 && GridPane.getColumnIndex(button) == 7)) {
            showAlert("The first word must cover the center star.");
            return;
        }

        if (!isFirstMove && !areTilesConnected(placed)) {
            showAlert("New tiles must connect to existing tiles on the board.");
            return;
        }

        if (!isWordHorizontalOrVertical(placed)) {
            showAlert("All letters played must be in a single row or column.");
            return;
        }

        List<String> words = collectWords(placed);
        if (validateWords(words)) {
            int gained = scoreWords(placed, words);
            playerScore += gained;
            scoreLabel.setText("Score: " + playerScore + " | AI: " + aiScore);
            isPlayerTurn = false;
            turnLabel.setText("Turn: AI");
            isFirstMove = false;
            refillRack(playerRack);
            new Timer().schedule(new TimerTask() {
                public void run() {
                    Platform.runLater(() -> aiMove());
                }
            }, 1000);
        } else {
            revertInvalidMove(placed);
            showAlert("Invalid word(s)!");
        }
        blankTileChoice = null; // Reset blank tile choice
    }

    private boolean areTilesConnected(Map<Button, String> placed) {
        if (placed.isEmpty() || isFirstMove) return true;

        for (Button placedTile : placed.keySet()) {
            int r = GridPane.getRowIndex(placedTile);
            int c = GridPane.getColumnIndex(placedTile);

            // Check all four adjacent cells for a non-null UserData (meaning a tile exists)
            if ((r > 0 && boardButtons[r - 1][c].getUserData() != null) ||
                    (r < SIZE - 1 && boardButtons[r + 1][c].getUserData() != null) ||
                    (c > 0 && boardButtons[r][c - 1].getUserData() != null) ||
                    (c < SIZE - 1 && boardButtons[r][c + 1].getUserData() != null)) {
                return true; // This placed tile is connected to the board
            }
        }
        return false; // None of the placed tiles are connected to the board
    }

    private boolean isWordHorizontalOrVertical(Map<Button, String> placed) {
        if (placed.size() <= 1) return true;

        Set<Integer> rows = placed.keySet().stream().map(GridPane::getRowIndex).collect(Collectors.toSet());
        Set<Integer> cols = placed.keySet().stream().map(GridPane::getColumnIndex).collect(Collectors.toSet());

        if (rows.size() == 1) { // Horizontal placement
            int row = rows.iterator().next();
            //List<Integer> placedCols = placed.keySet().stream().map(GridPane::getColumnIndex).sorted().collect(Collectors.toList());

            // Check if ANY new tile extends an existing word OR all new tiles are contiguous
            boolean extendsExisting = false;
            boolean allContiguous = true;
            List<Integer> placedCols = new ArrayList<>(placed.keySet()).stream().map(GridPane::getColumnIndex).sorted().collect(Collectors.toList());
            for (int col : placedCols) {
                if ((col > 0 && boardButtons[row][col - 1].getUserData() != null) ||
                        (col < SIZE - 1 && boardButtons[row][col + 1].getUserData() != null)) {
                    extendsExisting = true;
                    break;
                }
            }
            if (!extendsExisting) {
                for (int i = 0; i < placedCols.size() - 1; i++) {
                    if (placedCols.get(i + 1) - placedCols.get(i) > 1) {
                        allContiguous = false;
                        break;
                    }
                }
                if (!allContiguous) return false;
            }
            return true;

        } else if (cols.size() == 1) { // Vertical placement
            int col = cols.iterator().next();
            //List<Integer> placedRows = placed.keySet().stream().map(GridPane::getRowIndex).sorted().collect(Collectors.toList());

            // Check if ANY new tile extends an existing word OR all new tiles are contiguous
            boolean extendsExisting = false;
            boolean allContiguous = true;
            List<Integer> placedRows = new ArrayList<>(placed.keySet()).stream().map(GridPane::getRowIndex).sorted().collect(Collectors.toList());
            for (int row : placedRows) {
                if ((row > 0 && boardButtons[row - 1][col].getUserData() != null) ||
                        (row < SIZE - 1 && boardButtons[row + 1][col].getUserData() != null)) {
                    extendsExisting = true;
                    break;
                }
            }
            if (!extendsExisting) {
                for (int i = 0; i < placedRows.size() - 1; i++) {
                    if (placedRows.get(i + 1) - placedRows.get(i) > 1) {
                        allContiguous = false;
                        break;
                    }
                }
                if (!allContiguous) return false;
            }
            return true;
        }

        return false; // Not horizontal or vertical
    }

    private List<String> collectWords(Map<Button, String> placed) {
        List<String> words = new ArrayList<>();
        Set<Integer> rows = placed.keySet().stream().map(GridPane::getRowIndex).collect(Collectors.toSet());
        Set<Integer> cols = placed.keySet().stream().map(GridPane::getColumnIndex).collect(Collectors.toSet());

        String mainWord = collectMainWord(placed, rows, cols); // Collect the main word
        if (mainWord.length() > 0) {
            words.add(mainWord);
        }

        Set<String> scoredPositions = new HashSet<>(); // Track scored tile positions
        Set<String> perpendicularWords = collectPerpendicularWords(placed, scoredPositions); // Collect perpendicular words (once per position)
        words.addAll(perpendicularWords);

        return words;
    }

    private String collectMainWord(Map<Button, String> placed, Set<Integer> rows, Set<Integer> cols) {
        StringBuilder word = new StringBuilder();
        if (rows.size() == 1) { // Horizontal word
            int row = rows.iterator().next();
            int minCol = cols.stream().min(Integer::compare).orElse(SIZE);
            int maxCol = cols.stream().max(Integer::compare).orElse(-1);
            for (int c = minCol; c < SIZE && c <= maxCol; c++) { // Added SIZE check
                if (boardButtons[row][c].getUserData() != null) {
                    word.append(boardButtons[row][c].getUserData());
                } else if (placed.containsKey(boardButtons[row][c])) {
                    word.append(placed.get(boardButtons[row][c]));
                } else {
                    if (word.length() > 0) {
                        break; // Stop collecting the word
                    }
                }
            }
        } else if (cols.size() == 1) { // Vertical word
            int col = cols.iterator().next();
            int minRow = rows.stream().min(Integer::compare).orElse(SIZE);
            int maxRow = rows.stream().max(Integer::compare).orElse(-1);
            for (int r = minRow; r < SIZE && r <= maxRow; r++) { // Added SIZE check
                if (boardButtons[r][col].getUserData() != null) {
                    word.append(boardButtons[r][col].getUserData());
                } else if (placed.containsKey(boardButtons[r][col])) {
                    word.append(placed.get(boardButtons[r][col]));
                } else {
                    if (word.length() > 0) {
                        break; // Stop collecting the word
                    }
                }
            }
        }
        return word.toString();
    }

    private Set<String> collectPerpendicularWords(Map<Button, String> placed, Set<String> scoredPositions) {
        Set<String> words = new HashSet<>(); // Use a Set to avoid duplicates
        for (Button b : placed.keySet()) {
            int row = GridPane.getRowIndex(b);
            int col = GridPane.getColumnIndex(b);
            String position = row + "," + col;
            if (!scoredPositions.contains(position)) { // Only score if not already scored
                String perpendicularWord = collectPerpendicularWord(placed, row, col);
                if (perpendicularWord.length() > 1) {
                    words.add(perpendicularWord);
                }
                scoredPositions.add(position); // Mark position as scored
            }
        }
        return words;
    }

    private String collectPerpendicularWord(Map<Button, String> placed, int row, int col) {
        StringBuilder word = new StringBuilder();
        boolean newTileUsed = false; // Flag to track if a new tile was used in this direction

        // Check upwards
        for (int r = row; r >= 0; r--) {
            Button btn = boardButtons[r][col];
            if (placed.containsKey(btn)) {
                word.insert(0, placed.get(btn));
                newTileUsed = true; // A new tile was used
            } else if (btn.getUserData() != null) {
                word.insert(0, btn.getUserData());
            } else {
                break;
            }
        }

        // Check downwards (but don't double-count the initial tile)
        boolean newTileUsedDown = false;
        for (int r = row + 1; r < SIZE; r++) {
            Button btn = boardButtons[r][col];
            if (placed.containsKey(btn)) {
                word.append(placed.get(btn));
                newTileUsedDown = true;
            } else if (btn.getUserData() != null) {
                word.append(btn.getUserData());
            } else {
                break;
            }
        }

        if (word.length() > 1 && (newTileUsed || newTileUsedDown)) {
            return word.toString();
        }

        word.setLength(0); // Clear for horizontal check
        boolean newTileUsedHoriz = false;

        // Check leftwards
        for (int c = col; c >= 0; c--) {
            Button btn = boardButtons[row][c];
            if (placed.containsKey(btn)) {
                word.insert(0, placed.get(btn));
                newTileUsedHoriz = true;
            } else if (btn.getUserData() != null) {
                word.insert(0, btn.getUserData());
            } else {
                break;
            }
        }

        // Check rightwards (but don't double-count the initial tile)
        boolean newTileUsedHorizRight = false;
        for (int c = col + 1; c < SIZE; c++) {
            Button btn = boardButtons[row][c];
            if (placed.containsKey(btn)) {
                word.append(placed.get(btn));
                newTileUsedHorizRight = true;
            } else if (btn.getUserData() != null) {
                word.append(btn.getUserData());
            } else {
                break;
            }
        }

        if (word.length() > 1 && (newTileUsedHoriz || newTileUsedHorizRight)) {
            return word.toString();
        }

        return ""; // Return an empty string if no valid perpendicular word is formed
    }

    private boolean validateWords(List<String> words) {
        if (words.isEmpty()) return false;
        for (String word : words) {
            if (!dictionary.contains(word.toLowerCase())) {
                return false;
            }
        }
        return true;
    }

    private int scoreWords(Map<Button, String> placed, List<String> words) {
        int totalScore = 0;
        System.out.println("--- Scoring Turn ---");
        for (String word : words) {
            int wordScore = calculateWordScore(placed, word);
            totalScore += wordScore;
            System.out.println("Word: " + word + ", Score: " + wordScore);
        }
        if (placed.size() == 7) {
            totalScore += 50; // Bingo bonus
            System.out.println("Bingo! +50");
        }
        System.out.println("Total Score: " + totalScore);
        return totalScore;
    }

    private void revertInvalidMove(Map<Button, String> placed) {
        placed.forEach((button, letter) -> {
            button.setText(bonusMap.get(button));
            button.setUserData(null);
            playerRack.add(letter.charAt(0));
        });
        updateRackDisplay();
    }

    private void aiMove() {
        if (aiRack.isEmpty() && tileBag.isEmpty()) {
            endGame();
            return;
        }

        List<AIMove> possibleValidMoves = new ArrayList<>();
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                if (boardButtons[r][c].getUserData() == null) {
                    for (int i = 0; i < aiRack.size(); i++) {
                        char letter = aiRack.get(i);
                        // Try placing horizontally
                        AIMove horizontalMove = findBestWordForAI(aiRack, r, c, true);
                        if (horizontalMove != null && (isFirstMove || doesConnect(horizontalMove))) {
                            // Simulate the move and check resulting words
                            if (isValidPlacement(horizontalMove)) {
                                possibleValidMoves.add(horizontalMove);
                            }
                        }

                        // Try placing vertically
                        AIMove verticalMove = findBestWordForAI(aiRack, r, c, false);
                        if (verticalMove != null && (isFirstMove || doesConnect(verticalMove))) {
                            // Simulate the move and check resulting words
                            if (isValidPlacement(verticalMove)) {
                                possibleValidMoves.add(verticalMove);
                            }
                        }
                    }
                }
            }
        }

        if (!possibleValidMoves.isEmpty()) {
            AIMove bestMove = Collections.max(possibleValidMoves, Comparator.comparingInt(AIMove::getScore));
            placeWordOnBoard(bestMove);
            aiScore += bestMove.getScore();
            scoreLabel.setText("Score: " + playerScore + " | AI: " + aiScore);
            refillRack(aiRack);
            aiPassCount = 0; // Reset pass count after a successful move
        } else {
            aiPassCount++;
            if (aiPassCount >= 3) {
                endGame(); // End game if AI passes 3 times consecutively
            } else {
                System.out.println("AI passes.");
            }
        }

        isPlayerTurn = true;
        turnLabel.setText("Turn: Player");
    }

    private boolean isValidPlacement(AIMove move) {
        Map<Button, String> tempPlacement = new HashMap<>();
        String word = move.getWord();
        int startRow = move.getRow();
        int startCol = move.getCol();
        boolean horizontal = move.isHorizontal();
        List<Character> tempAiRack = new ArrayList<>(aiRack); // To simulate tile removal

        // Temporarily place the AI's word on a copy of the board state
        Button[][] tempBoard = new Button[SIZE][SIZE];
        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) {
                tempBoard[i][j] = new Button();
                if (boardButtons[i][j].getUserData() != null) {
                    tempBoard[i][j].setUserData(boardButtons[i][j].getUserData().toString());
                }
            }
        }

        for (int i = 0; i < word.length(); i++) {
            int r = horizontal ? startRow : startRow + i;
            int c = horizontal ? startCol + i : startCol;
            tempBoard[r][c].setUserData(String.valueOf(word.charAt(i)));
            // We don't actually remove from the AI's real rack here, just simulating
        }

        // Collect all words formed by this placement
        List<String> formedWords = collectWordsFromPlacement(tempBoard, move);

        // Validate all formed words
        for (String formedWord : formedWords) {
            if (!dictionary.contains(formedWord.toLowerCase()) && formedWord.length() > 1) {
                return false; // Invalid word formed
            }
        }
        return true; // All formed words are valid
    }
    private List<String> collectWordsFromPlacement(Button[][] currentBoard, AIMove move) {
        List<String> words = new ArrayList<>();
        String placedWord = move.getWord();
        int startRow = move.getRow();
        int startCol = move.getCol();
        boolean horizontal = move.isHorizontal();

        // Collect the main placed word
        StringBuilder mainWord = new StringBuilder();
        for (int i = 0; i < placedWord.length(); i++) {
            int r = horizontal ? startRow : startRow + i;
            int c = horizontal ? startCol + i : startCol;
            if (currentBoard[r][c].getUserData() != null) {
                mainWord.append(currentBoard[r][c].getUserData());
            } else {
                mainWord.append(placedWord.charAt(i)); // Append the placed letter
            }
        }
        if (mainWord.length() > 1) {
            words.add(mainWord.toString());
        }

        // Collect perpendicular words formed
        for (int i = 0; i < placedWord.length(); i++) {
            int r = horizontal ? startRow : startRow + i;
            int c = horizontal ? startCol + i : startCol;
            words.addAll(collectPerpendicularWordFromPlacement(currentBoard, r, c));
        }

        return words;
    }

    private List<String> collectPerpendicularWordFromPlacement(Button[][] currentBoard, int row, int col) {
        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();

        // Collect vertical word
        word.append(currentBoard[row][col].getUserData());
        // Check upwards
        for (int r = row - 1; r >= 0; r--) {
            if (currentBoard[r][col].getUserData() != null) {
                word.insert(0, currentBoard[r][col].getUserData());
            } else {
                break;
            }
        }
        // Check downwards
        for (int r = row + 1; r < SIZE; r++) {
            if (currentBoard[r][col].getUserData() != null) {
                word.append(currentBoard[r][col].getUserData());
            } else {
                break;
            }
        }
        if (word.length() > 1) {
            words.add(word.toString());
        }

        word = new StringBuilder();
        // Collect horizontal word
        word.append(currentBoard[row][col].getUserData());
        // Check leftwards
        for (int c = col - 1; c >= 0; c--) {
            if (currentBoard[row][c].getUserData() != null) {
                word.insert(0, currentBoard[row][c].getUserData());
            } else {
                break;
            }
        }
        // Check rightwards
        for (int c = col + 1; c < SIZE; c++) {
            if (currentBoard[row][c].getUserData() != null) {
                word.append(currentBoard[row][c].getUserData());
            } else {
                break;
            }
        }
        if (word.length() > 1) {
            words.add(word.toString());
        }

        return words;
    }

    private AIMove findBestWordForAI(List<Character> rack, int startRow, int startCol, boolean horizontal) {
        int bestScore = 0;
        AIMove bestMove = null;
        List<Character> currentRack = new ArrayList<>(rack);
        int rackSize = currentRack.size();

        for (int length = 1; length <= rackSize; length++) {
            Set<String> possibleWords = generatePossibleWords(currentRack, length);
            for (String word : possibleWords) {
                if (dictionary.contains(word.toLowerCase())) {
                    if (canPlaceWordAt(word, startRow, startCol, horizontal)) {
                        int score = calculatePotentialScore(word, startRow, startCol, horizontal);
                        AIMove potentialMove = new AIMove(word, startRow, startCol, horizontal, score);
                        if (score > bestScore) {
                            bestScore = score;
                            bestMove = potentialMove;
                        }
                    }
                }
            }
        }
        return bestMove;
    }

    private boolean doesConnect(AIMove move) {
        String word = move.getWord();
        int row = move.getRow();
        int col = move.getCol();
        boolean horizontal = move.isHorizontal();

        for (int i = 0; i < word.length(); i++) {
            int r = horizontal ? row : row + i;
            int c = horizontal ? col + i : col;

            // Check adjacent cells for existing letters (that weren't just placed)
            if ((r > 0 && boardButtons[r - 1][c].getUserData() != null && !isNewPlacement(r - 1, c, move)) ||
                    (r < SIZE - 1 && boardButtons[r + 1][c].getUserData() != null && !isNewPlacement(r + 1, c, move)) ||
                    (c > 0 && boardButtons[r][c - 1].getUserData() != null && !isNewPlacement(r, c - 1, move)) ||
                    (c < SIZE - 1 && boardButtons[r][c + 1].getUserData() != null && !isNewPlacement(r, c + 1, move))) {
                return true;
            }
        }
        return false;
    }

    private boolean isNewPlacement(int r, int c, AIMove move) {
        String word = move.getWord();
        int startRow = move.getRow();
        int startCol = move.getCol();
        boolean horizontal = move.isHorizontal();

        for (int i = 0; i < word.length(); i++) {
            int placedR = horizontal ? startRow : startRow + i;
            int placedC = horizontal ? startCol + i : startCol;
            if (placedR == r && placedC == c) {
                return true;
            }
        }
        return false;
    }

    private boolean canPlaceWord(String word, int row, int col, boolean horizontal) {
        if (horizontal) {
            if (col + word.length() > SIZE) return false;
            for (int i = 0; i < word.length(); i++) {
                if (boardButtons[row][col + i].getUserData() != null) {
                    // Conflict: Existing letter doesn't match the letter being placed
                    if (!boardButtons[row][col + i].getUserData().toString().equalsIgnoreCase(String.valueOf(word.charAt(i)))) {
                        return false;
                    }
                    // No conflict: Letters match, this is part of a cross-word
                }
            }
        } else { // Vertical placement
            if (row + word.length() > SIZE) return false;
            for (int i = 0; i < word.length(); i++) {
                if (boardButtons[row + i][col].getUserData() != null) {
                    // Conflict: Existing letter doesn't match the letter being placed
                    if (!boardButtons[row + i][col].getUserData().toString().equalsIgnoreCase(String.valueOf(word.charAt(i)))) {
                        return false;
                    }
                    // No conflict: Letters match, this is part of a cross-word
                }
            }
        }
        return true;
    }

    private AIMove findBestWord(List<Character> rack, int row, int col, boolean horizontal) {
        int bestScore = 0;
        AIMove bestMove = null;

        List<Character> currentRack = new ArrayList<>(rack);
        int rackSize = currentRack.size();

        for (int length = 1; length <= rackSize; length++) {
            Set<String> possibleWords = generatePossibleWords(currentRack, length);
            for (String word : possibleWords) {
                if (dictionary.contains(word.toLowerCase())) {
                    if (canPlaceWordAt(word, row, col, horizontal)) {
                        int score = calculatePotentialScore(word, row, col, horizontal);
                        if (score > bestScore) {
                            bestScore = score;
                            bestMove = new AIMove(word, row, col, horizontal, score);
                        }
                    }
                }
            }
        }
        return bestMove;
    }
    private Set<String> generatePossibleWords(List<Character> rack, int length) {
        Set<String> words = new HashSet<>();
        generate("", rack, length, words);
        return words;
    }

    private void generate(String current, List<Character> remaining, int length, Set<String> words) {
        if (current.length() == length) {
            words.add(current);
            return;
        }
        if (remaining.isEmpty()) {
            return;
        }

        for (int i = 0; i < remaining.size(); i++) {
            char letter = remaining.get(i);
            List<Character> nextRemaining = new ArrayList<>(remaining);
            nextRemaining.remove(i);
            generate(current + letter, nextRemaining, length, words);
        }
    }

    private boolean canPlaceWordAt(String word, int row, int col, boolean horizontal) {
        if (horizontal) {
            if (col + word.length() > SIZE) return false;
            for (int i = 0; i < word.length(); i++) {
                if (boardButtons[row][col + i].getUserData() != null) {
                    if (!boardButtons[row][col + i].getUserData().toString().equalsIgnoreCase(String.valueOf(word.charAt(i)))) {
                        return false;
                    }
                }
            }
        } else {
            if (row + word.length() > SIZE) return false;
            for (int i = 0; i < word.length(); i++) {
                if (boardButtons[row + i][col].getUserData() != null) {
                    if (!boardButtons[row + i][col].getUserData().toString().equalsIgnoreCase(String.valueOf(word.charAt(i)))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private int calculatePotentialScore(String word, int row, int col, boolean horizontal) {
        int score = 0;
        int wordMultiplier = 1;
        for (int i = 0; i < word.length(); i++) {
            char letter = word.charAt(i);
            int letterScore = letterScores.get(letter);
            Button btn;
            if (horizontal) {
                btn = boardButtons[row][col + i];
            } else {
                btn = boardButtons[row + i][col];
            }
            String bonus = bonusMap.get(btn);
            if ("DL".equals(bonus)) {
                letterScore *= 2;
            } else if ("TL".equals(bonus)) {
                letterScore *= 3;
            } else if ("DW".equals(bonus)) {
                wordMultiplier *= 2;
            } else if ("TW".equals(bonus)) {
                wordMultiplier *= 3;
            }
            score += letterScore;
        }
        return score * wordMultiplier;
    }

    private void findHorizontalWords(int row, int col, StringBuilder currentWord, List<Character> remainingRack, List<String> validWords) {
        if (remainingRack.isEmpty() || col >= SIZE) {
            if (currentWord.length() > 1) {
                validWords.add(currentWord.toString());
            }
            return;
        }

        if (boardButtons[row][col].getUserData() == null) {
            for (int i = 0; i < remainingRack.size(); i++) {
                char letter = remainingRack.remove(i);
                currentWord.append(letter);
                findHorizontalWords(row, col + 1, currentWord, remainingRack, validWords);
                remainingRack.add(i, letter);
                currentWord.deleteCharAt(currentWord.length() - 1);
            }
        } else {
            currentWord.append(boardButtons[row][col].getUserData());
            findHorizontalWords(row, col + 1, currentWord, remainingRack, validWords);
        }
    }

    private void findVerticalWords(int row, int col, StringBuilder currentWord, List<Character> remainingRack, List<String> validWords) {
        if (remainingRack.isEmpty() || row >= SIZE) {
            if (currentWord.length() > 1) {
                validWords.add(currentWord.toString());
            }
            return;
        }

        if (boardButtons[row][col].getUserData() == null) {
            for (int i = 0; i < remainingRack.size(); i++) {
                char letter = remainingRack.remove(i);
                currentWord.append(letter);
                findVerticalWords(row + 1, col, currentWord, remainingRack, validWords);
                remainingRack.add(i, letter);
                currentWord.deleteCharAt(currentWord.length() - 1);
            }
        } else {
            currentWord.append(boardButtons[row][col].getUserData());
            findVerticalWords(row + 1, col, currentWord, remainingRack, validWords);
        }
    }

    private int calculateWordScore(Map<Button, String> placed, String word) {
        int score = 0;
        int wordMultiplier = 1;
        boolean wordMultiplierApplied = false;

        System.out.println("  Scoring word: " + word);

        // Determine if the word is horizontal or vertical (assuming all placed tiles are in a line for a single word)
        boolean horizontal = false;
        boolean vertical = false;
        if (placed.size() > 1) {
            List<Button> placedButtons = new ArrayList<>(placed.keySet());
            if (GridPane.getRowIndex(placedButtons.get(0)).equals(GridPane.getRowIndex(placedButtons.get(1)))) {
                horizontal = true;
            } else if (GridPane.getColumnIndex(placedButtons.get(0)).equals(GridPane.getColumnIndex(placedButtons.get(1)))) {
                vertical = true;
            }
        } else if (placed.size() == 1) {
            horizontal = true; // Treat single letter as horizontal for simplicity
        }

        // Get the starting row and column of the word
        Integer startRow = -1;
        Integer startCol = -1;
        if (!placed.isEmpty()) {
            Button anyButton = placed.keySet().iterator().next();
            startRow = GridPane.getRowIndex(anyButton);
            startCol = GridPane.getColumnIndex(anyButton);
        }

        for (int i = 0; i < word.length(); i++) {
            char letter = word.charAt(i);
            int letterScore = letterScores.get(letter);
            Button btn = null;

            for (Button placedBtn : placed.keySet()) {
                Integer row = GridPane.getRowIndex(placedBtn);
                Integer col = GridPane.getColumnIndex(placedBtn);
                String placedLetterData = placed.get(placedBtn);
                if (placedLetterData != null && String.valueOf(letter).equalsIgnoreCase(placedLetterData.substring(0, 1))) {
                    // Check if this placed button corresponds to the current letter's position in the word
                    if (horizontal && row.equals(startRow) && col.equals(startCol + i)) {
                        btn = placedBtn;
                        break;
                    } else if (vertical && col.equals(startCol) && row.equals(startRow + i)) {
                        btn = placedBtn;
                        break;
                    } else if (placed.size() == 1 && row.equals(startRow) && col.equals(startCol)) {
                        btn = placedBtn;
                        break;
                    }
                }
            }

            System.out.print("    " + letter + "(" + letterScore + ")");

            if (btn != null) {
                String bonus = bonusMap.get(btn);
                System.out.print("[" + bonus + "]");

                if ("DL".equals(bonus)) {
                    letterScore *= 2;
                } else if ("TL".equals(bonus)) {
                    letterScore *= 3;
                } else if ("DW".equals(bonus) && !wordMultiplierApplied) {
                    wordMultiplier *= 2;
                    wordMultiplierApplied = true;
                } else if ("TW".equals(bonus) && !wordMultiplierApplied) {
                    wordMultiplier *= 3;
                    wordMultiplierApplied = true;
                }
            }

            score += letterScore;
            System.out.println(" = " + letterScore);
        }

        int finalScore = score * wordMultiplier;
        System.out.println("  Word Total: " + score + " x " + wordMultiplier + " = " + finalScore);
        return finalScore;
    }

    private Button findButtonForLetterIndex(Map<Button, String> placed, String word, int index) {
        final Button firstButton = placed.keySet().iterator().next(); // Potential error: Assumes non-empty
        return placed.keySet().stream()
                .filter(btn -> {
                    if (word.length() == placed.size()) { // Word placed contiguously
                        int rowIndex = GridPane.getRowIndex(firstButton);
                        int colIndex = GridPane.getColumnIndex(firstButton);
                        int btnRowIndex = GridPane.getRowIndex(btn);
                        int btnColIndex = GridPane.getColumnIndex(btn);

                        return word.length() == 1 ||
                                (rowIndex == btnRowIndex && colIndex + index == btnColIndex) || // Horizontal
                                (colIndex == btnColIndex && rowIndex + index == btnRowIndex);   // Vertical
                    } else { // Word placed with existing tiles
                        return btn.getUserData() != null &&
                                String.valueOf(word.charAt(index))
                                        .equalsIgnoreCase(String.valueOf(btn.getUserData()).substring(0, 1));
                    }
                })
                .findFirst()
                .orElse(null);
    }

    private void placeWordOnBoard(AIMove move) {
        for (int i = 0; i < move.getWord().length(); i++) {
            char letter = move.getWord().charAt(i);
            int row = move.isHorizontal() ? move.getRow() : move.getRow() + i;
            int col = move.isHorizontal() ? move.getCol() + i : move.getCol();
            boardButtons[row][col].setText(letter + "\n" + letterScores.get(letter));
            boardButtons[row][col].setUserData(String.valueOf(letter));
            aiRack.remove((Character) letter);
        }
    }

    private void swapPlayerTiles() {
        if (!isPlayerTurn) {
            showAlert("It's not your turn to swap tiles.");
            return;
        }

        if (playerRack.isEmpty() || tileBag.isEmpty()) {
            showAlert("Cannot swap tiles. Either your rack or the tile bag is empty.");
            return;
        }

        List<Character> tilesToSwap = new ArrayList<>(playerRack);
        playerRack.clear();
        drawTiles(playerRack, tilesToSwap.size());
        tileBag.addAll(tilesToSwap);
        Collections.shuffle(tileBag);
        updateRackDisplay();
        isPlayerTurn = false;
        turnLabel.setText("Turn: AI");
        new Timer().schedule(new TimerTask() {
            public void run() {
                Platform.runLater(() -> aiMove());
            }
        }, 1000);
    }


    private void resetGame() {
        playerScore = 0;
        aiScore = 0;
        scoreLabel.setText("Score: 0 | AI: 0");
        isPlayerTurn = true;
        turnLabel.setText("Turn: Player");
        isFirstMove = true;
        playerRack.clear();
        aiRack.clear();
        tileBag.clear();
        placedTiles.clear();
        blankTileChoice = null;
        aiPassCount = 0;

        initializeTileBag();
        dealInitialTiles();
        updateBoard();
        updateRackDisplay();
    }

    private void updateBoard() {
        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) {
                boardButtons[i][j].setText(bonusMap.get(boardButtons[i][j]));
                boardButtons[i][j].setUserData(null);
            }
        }
    }

    private void loadDictionary() {
        try {
            List<String> lines = Files.readAllLines(Paths.get("src/main/java/com/example/scrabblegame/WordBank.txt"));
            dictionary.addAll(lines);
        } catch (IOException e) {
            e.printStackTrace();
            showAlert("Could not load dictionary file.");
        }
    }

    private void initializeLetterScores() {
        letterScores.put('A', 1);
        letterScores.put('B', 3);
        letterScores.put('C', 3);
        letterScores.put('D', 2);
        letterScores.put('E', 1);
        letterScores.put('F', 4);
        letterScores.put('G', 2);
        letterScores.put('H', 4);
        letterScores.put('I', 1);
        letterScores.put('J', 8);
        letterScores.put('K', 5);
        letterScores.put('L', 1);
        letterScores.put('M', 3);
        letterScores.put('N', 1);
        letterScores.put('O', 1);
        letterScores.put('P', 3);
        letterScores.put('Q', 10);
        letterScores.put('R', 1);
        letterScores.put('S', 1);
        letterScores.put('T', 1);
        letterScores.put('U', 1);
        letterScores.put('V', 4);
        letterScores.put('W', 4);
        letterScores.put('X', 8);
        letterScores.put('Y', 4);
        letterScores.put('Z', 10);
        letterScores.put(' ', 0); // Blank tile
    }

    private void showAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Scrabble");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void endGame() {
        String winner = playerScore > aiScore ? "Player" : (aiScore > playerScore ? "AI" : "Tie");
        showAlert("Game Over! " + winner + " wins! Final Score: Player " + playerScore + " - AI " + aiScore);
        resetGame();
    }

    private String getColor(int r, int c) {
        // Triple Word Score
        if ((r == 0 || r == 14) && (c == 0 || c == 7 || c == 14) || (r == 7) && (c == 0 || c == 14)) {
            return "#FF4444"; // Red
        }
        // Double Word Score
        if ((r == 1 || r == 13) && (c == 1 || c == 13) ||
                (r == 2 || r == 12) && (c == 2 || c == 12) ||
                (r == 3 || r == 11) && (c == 3 || c == 11) ||
                (r == 4 || r == 10) && (c == 4 || c == 10) ||
                (r == 7) && (c == 7)) {
            return "#FFBB33"; // Orange
        }
        // Triple Letter Score
        if ((r == 0 || r == 14) && (c == 3 || c == 11) ||
                (r == 2 || r == 12) && (c == 6 || c == 8) ||
                (r == 3 || r == 11) && (c == 0 || c == 7 || c == 14) ||
                (r == 6 || r == 8) && (c == 2 || c == 6 || c == 8 || c == 12) ||
                (r == 7) && (c == 3 || c == 11)) {
            return "#3366FF"; // Blue
        }
        // Double Letter Score (Modified to reduce density near TWS)
        if ((r == 1 || r == 13) && (c == 5 || c == 9)) {
            return "#99CCFF"; // Light Blue
        }
        if ((r == 5 || r == 9) && (c == 1 || c == 13)) {
            return "#99CCFF"; // Light Blue
        }
        if ((r == 5 || r == 9) && (c == 5 || c == 9)) {
            return "#99CCFF"; // Light Blue
        }
        if ((r == 6 || r == 8) && (c == 2 || c == 12)) {
            return "#99CCFF"; // Light Blue
        }
        if ((r == 8 || r == 6) && (c == 6 || c == 8)) {
            return "#99CCFF"; // Light Blue
        }
        return "#F0E68C"; // Beige (default)
    }

    private String getLabel(int r, int c) {
        // Triple Word Score
        if ((r == 0 || r == 14) && (c == 0 || c == 7 || c == 14) || (r == 7) && (c == 0 || c == 14)) {
            return "TW";
        }
        // Double Word Score
        if ((r == 1 || r == 13) && (c == 1 || c == 13) ||
                (r == 2 || r == 12) && (c == 2 || c == 12) ||
                (r == 3 || r == 11) && (c == 3 || c == 11) ||
                (r == 4 || r == 10) && (c == 4 || c == 10) ||
                (r == 7) && (c == 7)) {
            return "DW";
        }
        // Triple Letter Score
        if ((r == 0 || r == 14) && (c == 3 || c == 11) ||
                (r == 2 || r == 12) && (c == 6 || c == 8) ||
                (r == 3 || r == 11) && (c == 0 || c == 7 || c == 14) ||
                (r == 6 || r == 8) && (c == 2 || c == 6 || c == 8 || c == 12) ||
                (r == 7) && (c == 3 || c == 11)) {
            return "TL";
        }
        // Double Letter Score (Modified to reduce density near TWS)
        if ((r == 1 || r == 13) && (c == 5 || c == 9)) {
            return "DL";
        }
        if ((r == 5 || r == 9) && (c == 1 || c == 13)) {
            return "DL";
        }
        if ((r == 5 || r == 9) && (c == 5 || c == 9)) {
            return "DL";
        }
        if ((r == 6 || r == 8) && (c == 2 || c == 12)) {
            return "DL";
        }
        if ((r == 8 || r == 6) && (c == 6 || c == 8)) {
            return "DL";
        }
        return "";
    }

    private void passTurn() {
        if (isPlayerTurn) {
            isPlayerTurn = false;
            turnLabel.setText("Turn: AI");
            new Timer().schedule(new TimerTask() {
                public void run() {
                    Platform.runLater(() -> aiMove());
                }
            }, 1000);
        } else {
            showAlert("It's not your turn to pass.");
        }
    }

    private void searchDictionary() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Dictionary Search");
        dialog.setHeaderText("Enter a word to search:");
        dialog.setContentText("Word:");

        Optional<String> result = dialog.showAndWait();
        result.ifPresent(word -> {
            if (dictionary.contains(word.toLowerCase())) {
                showAlert("'" + word + "' is in the dictionary.");
            } else {
                showAlert("'" + word + "' is not in the dictionary.");
            }
        });
    }

    public static void main(String[] args) {
        launch(args);
    }

    private static class AIMove {
        private String word;
        private int row;
        private int col;
        private boolean horizontal;
        private int score;

        public AIMove(String word, int row, int col, boolean horizontal, int score) {
            this.word = word;
            this.row = row;
            this.col = col;
            this.horizontal = horizontal;
            this.score = score;
        }

        public String getWord() {
            return word;
        }

        public int getRow() {
            return row;
        }

        public int getCol() {
            return col;
        }

        public boolean isHorizontal() {
            return horizontal;
        }

        public int getScore() {
            return score;
        }
    }
}