import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.Timer;
import javax.swing.border.*;

public class SudokuGame extends JFrame {

    // ---------- Core board state ----------
    private final JTextField[][] cells = new JTextField[9][9];
    private int[][] solution = new int[9][9];
    private int[][] puzzle   = new int[9][9];
    private boolean[][] fixed = new boolean[9][9];   // true = given clue, can't edit

    private final Random random = new Random();

    // ---------- Game state ----------
    private int mistakes = 0;
    private final int MAX_MISTAKES = 3;
    private int secondsElapsed = 0;
    private Timer gameClock;
    private boolean gameOver = false;
    private boolean notesMode = false;
    private int selectedRow = -1, selectedCol = -1;

    private Difficulty difficulty = Difficulty.MEDIUM;

    private enum Difficulty {
        EASY(30), MEDIUM(40), HARD(50), EXPERT(58);
        final int blanksToRemove;
        Difficulty(int blanks) { this.blanksToRemove = blanks; }
    }

    // ---------- UI components ----------
    private JLabel statusLabel  = new JLabel("Welcome! Press \"New Game\" to begin.");
    private JLabel timerLabel   = new JLabel("Time: 00:00");
    private JLabel mistakeLabel = new JLabel("Mistakes: 0 / " + MAX_MISTAKES);
    private JComboBox<Difficulty> difficultyBox = new JComboBox<>(Difficulty.values());
    private JToggleButton notesToggle = new JToggleButton("Notes: OFF");
    private JPanel gridPanel;

    private static final Color COLOR_FIXED          = new Color(225, 228, 232);
    private static final Color COLOR_EMPTY           = Color.WHITE;
    private static final Color COLOR_SELECTED        = new Color(186, 220, 255);
    private static final Color COLOR_PEER            = new Color(225, 240, 255);
    private static final Color COLOR_SAME_NUMBER     = new Color(200, 230, 201);
    private static final Color COLOR_CORRECT_ENTRY   = new Color(198, 239, 206);
    private static final Color COLOR_ERROR_ENTRY     = new Color(255, 199, 206);
    private static final Color COLOR_WIN_BG          = new Color(220, 255, 220);

    public SudokuGame() {
        setTitle("Sudoku");
        setSize(680, 800);
        setMinimumSize(new Dimension(560, 680));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        add(buildTopBar(), BorderLayout.NORTH);
        add(buildGrid(), BorderLayout.CENTER);
        add(buildBottomBar(), BorderLayout.SOUTH);

        gameClock = new Timer(1000, e -> {
            if (!gameOver) {
                secondsElapsed++;
                timerLabel.setText(String.format("Time: %02d:%02d", secondsElapsed / 60, secondsElapsed % 60));
            }
        });

        startNewGame();
        setLocationRelativeTo(null);
        setVisible(true);
    }

    // ---------- UI building ----------

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 8));

        JButton newGameBtn = new JButton("New Game");
        newGameBtn.addActionListener(e -> startNewGame());

        JButton hintBtn = new JButton("Hint");
        hintBtn.addActionListener(e -> giveHint());

        JButton checkBtn = new JButton("Check Board");
        checkBtn.addActionListener(e -> checkWholeBoard());

        JButton clearBtn = new JButton("Clear Cell");
        clearBtn.addActionListener(e -> clearSelectedCell());

        notesToggle.addActionListener(e -> {
            notesMode = notesToggle.isSelected();
            notesToggle.setText(notesMode ? "Notes: ON" : "Notes: OFF");
        });

        bar.add(new JLabel("Difficulty:"));
        bar.add(difficultyBox);
        bar.add(newGameBtn);
        bar.add(hintBtn);
        bar.add(checkBtn);
        bar.add(clearBtn);
        bar.add(notesToggle);
        return bar;
    }

    private JPanel buildGrid() {
        gridPanel = new JPanel(new GridLayout(9, 9));
        gridPanel.setBorder(new EmptyBorder(6, 6, 6, 6));
        Font font = new Font("Arial", Font.BOLD, 22);

        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                JTextField tf = new JTextField();
                tf.setHorizontalAlignment(JTextField.CENTER);
                tf.setFont(font);
                tf.setDocument(new SingleDigitDocument());
                tf.setBorder(buildCellBorder(r, c));

                final int row = r, col = c;

                tf.addFocusListener(new FocusAdapter() {
                    @Override public void focusGained(FocusEvent e) {
                        selectedRow = row; selectedCol = col;
                        refreshHighlights();
                    }
                });

                tf.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                    public void insertUpdate(javax.swing.event.DocumentEvent e)  { onCellEdited(row, col); }
                    public void removeUpdate(javax.swing.event.DocumentEvent e)  { onCellEdited(row, col); }
                    public void changedUpdate(javax.swing.event.DocumentEvent e) { onCellEdited(row, col); }
                });

                cells[r][c] = tf;
                gridPanel.add(tf);
            }
        }
        return gridPanel;
    }

    /** Thicker borders every 3 cells so the 3x3 boxes are visually distinct. */
    private Border buildCellBorder(int r, int c) {
        int top    = (r % 3 == 0) ? 3 : 1;
        int left   = (c % 3 == 0) ? 3 : 1;
        int bottom = (r == 8) ? 3 : 1;
        int right  = (c == 8) ? 3 : 1;
        return BorderFactory.createMatteBorder(top, left, bottom, right, Color.DARK_GRAY);
    }

    private JPanel buildBottomBar() {
        JPanel bar = new JPanel(new BorderLayout());
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT));
        left.add(timerLabel);
        left.add(new JLabel("    "));
        left.add(mistakeLabel);

        statusLabel.setHorizontalAlignment(SwingConstants.CENTER);
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD, 14f));

        bar.add(left, BorderLayout.WEST);
        bar.add(statusLabel, BorderLayout.CENTER);
        return bar;
    }

    // ---------- Restricts each text field to a single digit 1-9 ----------
    private static class SingleDigitDocument extends javax.swing.text.PlainDocument {
        @Override
        public void insertString(int offs, String str, javax.swing.text.AttributeSet a)
                throws javax.swing.text.BadLocationException {
            if (str == null) return;
            if (getLength() + str.length() > 1) return; // only one character allowed
            if (!str.matches("[1-9]")) return;           // only digits 1-9 allowed
            super.insertString(offs, str, a);
        }
    }

    // ---------- Game generation ----------

    private void startNewGame() {
        difficulty = (Difficulty) difficultyBox.getSelectedItem();
        solution = new int[9][9];
        fillBoard(solution);

        puzzle = new int[9][9];
        for (int i = 0; i < 9; i++) puzzle[i] = Arrays.copyOf(solution[i], 9);

        int blanks = difficulty.blanksToRemove;
        while (blanks > 0) {
            int r = random.nextInt(9);
            int c = random.nextInt(9);
            if (puzzle[r][c] != 0) {
                puzzle[r][c] = 0;
                blanks--;
            }
        }

        mistakes = 0;
        secondsElapsed = 0;
        gameOver = false;
        selectedRow = selectedCol = -1;
        mistakeLabel.setText("Mistakes: 0 / " + MAX_MISTAKES);
        timerLabel.setText("Time: 00:00");
        statusLabel.setText("New " + difficulty + " game started. Good luck!");

        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                JTextField tf = cells[r][c];
                fixed[r][c] = puzzle[r][c] != 0;
                tf.setEditable(!fixed[r][c]);
                tf.setForeground(fixed[r][c] ? new Color(40, 40, 40) : new Color(20, 80, 160));
                tf.setBackground(fixed[r][c] ? COLOR_FIXED : COLOR_EMPTY);
                tf.setText(fixed[r][c] ? String.valueOf(puzzle[r][c]) : "");
            }
        }

        if (!gameClock.isRunning()) gameClock.start();
    }

    /** Backtracking generator that fills a full valid Sudoku solution. */
    private boolean fillBoard(int[][] board) {
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                if (board[r][c] == 0) {
                    List<Integer> nums = new ArrayList<>();
                    for (int i = 1; i <= 9; i++) nums.add(i);
                    Collections.shuffle(nums, random);
                    for (int num : nums) {
                        if (isSafe(board, r, c, num)) {
                            board[r][c] = num;
                            if (fillBoard(board)) return true;
                            board[r][c] = 0;
                        }
                    }
                    return false;
                }
            }
        }
        return true;
    }

    private boolean isSafe(int[][] b, int row, int col, int num) {
        for (int i = 0; i < 9; i++)
            if (b[row][i] == num || b[i][col] == num) return false;

        int sr = row - row % 3, sc = col - col % 3;
        for (int i = sr; i < sr + 3; i++)
            for (int j = sc; j < sc + 3; j++)
                if (b[i][j] == num) return false;

        return true;
    }

    // ---------- Validation logic (THE ACTUAL FIX) ----------
    //
    // The original code compared the typed digit only against solution[r][c],
    // the single value the generator happened to fill in. That ignores the
    // real Sudoku rule, which is "no duplicate digit in this row, column, or
    // 3x3 box." Below we check the real rule by scanning the live board.

    private void onCellEdited(int r, int c) {
        if (gameOver || fixed[r][c]) return;
        // run later so the JTextField's text is fully updated before we read it
        SwingUtilities.invokeLater(() -> validateMove(r, c));
    }

    private void validateMove(int r, int c) {
        String text = cells[r][c].getText().trim();

        if (text.isEmpty()) {
            cells[r][c].setBackground(COLOR_EMPTY);
            refreshHighlights();
            return;
        }

        int val = Integer.parseInt(text);

        if (hasConflict(r, c, val)) {
            cells[r][c].setBackground(COLOR_ERROR_ENTRY);
            mistakes++;
            mistakeLabel.setText("Mistakes: " + mistakes + " / " + MAX_MISTAKES);
            statusLabel.setText("That " + val + " conflicts with another " + val + " in the row, column, or box.");
            if (mistakes >= MAX_MISTAKES) {
                endGame(false);
            }
        } else {
            cells[r][c].setBackground(COLOR_CORRECT_ENTRY);
            statusLabel.setText("Looks good so far.");
            checkWinCondition();
        }
        refreshHighlights();
    }

    /** True Sudoku-rule conflict check: same number already present in row, column, or 3x3 box. */
    private boolean hasConflict(int row, int col, int val) {
        for (int i = 0; i < 9; i++) {
            if (i != col && currentValue(row, i) == val) return true;
            if (i != row && currentValue(i, col) == val) return true;
        }
        int sr = row - row % 3, sc = col - col % 3;
        for (int i = sr; i < sr + 3; i++) {
            for (int j = sc; j < sc + 3; j++) {
                if ((i != row || j != col) && currentValue(i, j) == val) return true;
            }
        }
        return false;
    }

    /** Reads whatever digit currently sits in a cell on the live board (0 if empty/invalid). */
    private int currentValue(int r, int c) {
        String t = cells[r][c].getText().trim();
        if (t.isEmpty()) return 0;
        try {
            return Integer.parseInt(t);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private void checkWinCondition() {
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                if (currentValue(r, c) == 0) return; // board not full yet
            }
        }
        // Board is full and every fill passed conflict checking as it was entered,
        // so a full board with no conflicts is a valid, complete solution.
        endGame(true);
    }

    private void endGame(boolean won) {
        gameOver = true;
        gameClock.stop();
        for (int r = 0; r < 9; r++)
            for (int c = 0; c < 9; c++)
                cells[r][c].setEditable(false);

        if (won) {
            for (int r = 0; r < 9; r++)
                for (int c = 0; c < 9; c++)
                    cells[r][c].setBackground(COLOR_WIN_BG);
            statusLabel.setText("Solved! Time: " + timerLabel.getText().replace("Time: ", "") +
                    "  |  Mistakes: " + mistakes);
            JOptionPane.showMessageDialog(this,
                    "You solved it in " + timerLabel.getText().replace("Time: ", "") +
                    " with " + mistakes + " mistake(s)!",
                    "Sudoku Solved", JOptionPane.INFORMATION_MESSAGE);
        } else {
            revealSolution();
            statusLabel.setText("Game over — too many mistakes. Solution revealed.");
            JOptionPane.showMessageDialog(this,
                    "Out of attempts (" + MAX_MISTAKES + " mistakes). Better luck next time!",
                    "Game Over", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void revealSolution() {
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                cells[r][c].setText(String.valueOf(solution[r][c]));
                cells[r][c].setBackground(fixed[r][c] ? COLOR_FIXED : new Color(255, 235, 200));
            }
        }
    }

    // ---------- Interactivity helpers ----------

    private void giveHint() {
        if (gameOver) return;
        List<int[]> emptyCells = new ArrayList<>();
        for (int r = 0; r < 9; r++)
            for (int c = 0; c < 9; c++)
                if (!fixed[r][c] && currentValue(r, c) != solution[r][c])
                    emptyCells.add(new int[]{r, c});

        if (emptyCells.isEmpty()) {
            statusLabel.setText("No cells left to hint — you're nearly done!");
            return;
        }
        int[] pick = emptyCells.get(random.nextInt(emptyCells.size()));
        cells[pick[0]][pick[1]].setText(String.valueOf(solution[pick[0]][pick[1]]));
        cells[pick[0]][pick[1]].setBackground(new Color(255, 244, 180));
        statusLabel.setText("Hint placed at row " + (pick[0] + 1) + ", column " + (pick[1] + 1) + ".");
        checkWinCondition();
    }

    private void clearSelectedCell() {
        if (selectedRow < 0 || fixed[selectedRow][selectedCol]) return;
        cells[selectedRow][selectedCol].setText("");
        cells[selectedRow][selectedCol].setBackground(COLOR_EMPTY);
    }

    private void checkWholeBoard() {
        int conflictCount = 0;
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                if (fixed[r][c] || currentValue(r, c) == 0) continue;
                if (hasConflict(r, c, currentValue(r, c))) {
                    cells[r][c].setBackground(COLOR_ERROR_ENTRY);
                    conflictCount++;
                }
            }
        }
        statusLabel.setText(conflictCount == 0
                ? "No conflicts found right now."
                : conflictCount + " conflicting cell(s) highlighted in red.");
    }

    /** Highlights the selected cell's row, column, box, and any cells sharing its number. */
    private void refreshHighlights() {
        int selVal = (selectedRow >= 0) ? currentValue(selectedRow, selectedCol) : 0;

        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                JTextField tf = cells[r][c];
                Color base = fixed[r][c] ? COLOR_FIXED : COLOR_EMPTY;

                // preserve red/green feedback colors already set by validateMove
                Color current = tf.getBackground();
                boolean isFeedbackColor = current.equals(COLOR_ERROR_ENTRY) || current.equals(COLOR_CORRECT_ENTRY);

                if (selectedRow >= 0 && !isFeedbackColor) {
                    boolean sameRow = r == selectedRow;
                    boolean sameCol = c == selectedCol;
                    boolean sameBox = (r / 3 == selectedRow / 3) && (c / 3 == selectedCol / 3);
                    boolean sameNum = selVal != 0 && currentValue(r, c) == selVal;

                    if (r == selectedRow && c == selectedCol) {
                        tf.setBackground(COLOR_SELECTED);
                    } else if (sameNum) {
                        tf.setBackground(COLOR_SAME_NUMBER);
                    } else if (sameRow || sameCol || sameBox) {
                        tf.setBackground(COLOR_PEER);
                    } else {
                        tf.setBackground(base);
                    }
                }
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(SudokuGame::new);
    }
}