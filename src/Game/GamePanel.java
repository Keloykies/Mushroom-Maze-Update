
package Game;

import javax.swing.*;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.util.ArrayList;
import java.util.List;

import Algorithms.BFS;
import Algorithms.DFS;
import Algorithms.AStar;
import Entities.Player;
import Maze.Maze;
import Maze.MazeGenerator;
import Sounds.SoundManager;

public class GamePanel extends JPanel {

    // ==========================================
    // COLORS
    // ==========================================

    private static final Color DARK_GREEN = new Color(19, 35, 27);
    private static final Color PANEL_GREEN = new Color(29, 49, 37);
    private static final Color BUTTON_GREEN = new Color(55, 125, 65);
    private static final Color GOLD = new Color(255, 210, 80);
    private static final Color TEXT_COLOR = new Color(239, 245, 232);
    private static final Color CREAM = new Color(255, 244, 210);
    private static final Color VISITED_BLUE = new Color(40, 120, 255);
    private static final Color PATH_YELLOW = new Color(255, 210, 40);
    private static final Color COMPLETED_GREEN = new Color(55, 170, 85);

    // ==========================================
    // BENCHMARK SETTINGS
    // ==========================================

    private static final int BENCHMARK_WARMUP_RUNS = 5;
    private static final int BENCHMARK_MEASURED_RUNS = 100;

    // ==========================================
    // IMAGES
    // ==========================================

    private Image backgroundGrass;
    private Image wallSquare;
    private Image wallRectangle;
    private Image grass;
    private Image door;

    private Image player;
    private Image idleImage;
    private Image walkingLeft;
    private Image walkingRight;
    private Image smileImage;

    private Image completeLogo;

    private boolean facingLeft = false;

    // ==========================================
    // VICTORY POPUP
    // ==========================================

    private JWindow victoryWindow;
    private Timer victoryTimer;

    private long victoryStartTime;

    private static final int VICTORY_DURATION = 3000;
    private static final int VICTORY_ANIMATION_DURATION = 350;

    // ==========================================
    // MAZE DATA
    // ==========================================

    private Maze maze;
    private Player playerEntity;

    private String selectedMode;
    private int mazeSize;

    private boolean won = false;

    // ==========================================
    // ALGORITHM COMPARISON
    // ==========================================

    private SwingWorker<List<AlgorithmComparisonView.ComparisonData>, Void>
        comparisonWorker;

    private AlgorithmComparisonView comparisonView;

    private JPanel centerPanel;

    // ==========================================
    // MANUAL PLAY STATISTICS
    // ==========================================

    private ArrayList<Point> manualVisitedCells = new ArrayList<>();

    private int manualPathLength = 0;

    private long manualStartTime = 0;
    private long manualElapsedNanos = 0;

    private boolean manualPaused = false;
    private boolean manualStarted = false;

    private Timer manualStatsTimer;

    // ==========================================
    // MOVEMENT
    // ==========================================

    private Timer movementTimer;

    private boolean upPressed;
    private boolean downPressed;
    private boolean leftPressed;
    private boolean rightPressed;

    // ==========================================
    // ALGORITHM ANIMATION
    // ==========================================

    private Timer algorithmTimer;

    private ArrayList<Point> visitedCells = new ArrayList<>();
    private ArrayList<Point> solutionPath = new ArrayList<>();

    private int visitedIndex = 0;
    private int pathIndex = 0;

    private boolean solverFinished = false;
    private boolean solverPaused = false;

    // ==========================================
    // UI COMPONENTS
    // ==========================================

    private JPanel navigationBar;
    private JPanel statisticsPanel;
    private JPanel legendPanel;

    private MazeCanvas mazeCanvas;

    private JButton backButton;
    private JButton autoStartButton;
    private JButton changeMazeButton;

    private JComboBox<String> speedSelector;

    private JLabel modeLabel;
    private JLabel statusLabel;

    private JLabel visitedValue;
    private JLabel pathValue;
    private JLabel timeValue;

    private JLabel speedLabel;

    private JProgressBar solverProgressBar;

    private Runnable onBack;

    private double executionTime = 0;

    // ==========================================
    // CONSTRUCTOR
    // ==========================================

    public GamePanel(Runnable onBack) {

        this.onBack = onBack;

        setLayout(new BorderLayout());
        setBackground(DARK_GREEN);
        setFocusable(true);

        backgroundGrass = loadImage("/Assets/Background_Grass.png");
        wallSquare = loadImage("/Assets/Wall_Square.png");
        wallRectangle = loadImage("/Assets/Wall_Rectangle.png");
        grass = loadImage("/Assets/Grass.png");
        door = loadImage("/Assets/Door.png");

        idleImage = loadImage("/Assets/Idle.png");
        walkingLeft = loadImage("/Assets/Walking_Left.png");
        walkingRight = loadImage("/Assets/Walking_Right.png");

        smileImage = loadImage("/Assets/Smile.png");

        completeLogo = loadImage("/Assets/COMPLETE.png");

        player = idleImage;

        createNavigationBar();
        createMazeArea();
        createStatisticsPanel();

        algorithmTimer = new Timer(35, e -> animateSolver());

        manualStatsTimer = new Timer(1000, e -> {

            if ("Manual Play".equals(selectedMode)
                    && manualStarted
                    && !manualPaused
                    && !won) {

                updateManualStopwatch();
            }
        });

        setupControls();
        setupKeyboardListener();

        updateAnimationSpeed();
    }

    // ==========================================
    // IMAGE LOADER
    // ==========================================

    private Image loadImage(String path) {

        java.net.URL resource = getClass().getResource(path);

        if (resource == null) {
            System.out.println("Missing image: " + path);
            return null;
        }

        return new ImageIcon(resource).getImage();
    }

    // ==========================================
    // NAVIGATION BAR
    // ==========================================

    private void createNavigationBar() {

        navigationBar = new JPanel(new BorderLayout());
        navigationBar.setBackground(DARK_GREEN);

        navigationBar.setBorder(
            BorderFactory.createEmptyBorder(12, 20, 12, 20)
        );

        navigationBar.setPreferredSize(new Dimension(1000, 75));

        JPanel leftPanel = new JPanel(
            new FlowLayout(FlowLayout.LEFT, 12, 0)
        );

        leftPanel.setOpaque(false);

        backButton = createButton("BACK", 85, 38);

        backButton.addActionListener(e -> {

            if (comparisonWorker != null
                    && !comparisonWorker.isDone()) {
                return;
            }

            if (comparisonView != null
                    && comparisonView.isRunning()) {
                return;
            }

            stopTimers();
            onBack.run();
        });

        JLabel gameTitle = new JLabel("MUSHROOM MAZE");

        gameTitle.setFont(
            new Font("Arial Rounded MT Bold", Font.BOLD, 17)
        );

        gameTitle.setForeground(GOLD);

        leftPanel.add(backButton);
        leftPanel.add(gameTitle);

        JPanel rightPanel = new JPanel(
            new FlowLayout(FlowLayout.RIGHT, 8, 0)
        );

        rightPanel.setOpaque(false);

        modeLabel = new JLabel("GAME MODE");
        modeLabel.setFont(new Font("Arial", Font.BOLD, 11));
        modeLabel.setForeground(TEXT_COLOR);

        speedLabel = new JLabel("SPEED:");
        speedLabel.setFont(new Font("Arial", Font.BOLD, 11));
        speedLabel.setForeground(GOLD);

        speedSelector = new JComboBox<>(
            new String[]{"SLOW", "NORMAL", "FAST"}
        );

        speedSelector.setSelectedItem("NORMAL");
        speedSelector.setFont(new Font("Arial", Font.BOLD, 11));

        speedSelector.setUI(
            new javax.swing.plaf.basic.BasicComboBoxUI() {

                @Override
                protected JButton createArrowButton() {

                    JButton arrowButton = new JButton("▼");

                    arrowButton.setFont(
                        new Font("Arial", Font.BOLD, 10)
                    );

                    arrowButton.setForeground(CREAM);
                    arrowButton.setBackground(PANEL_GREEN);

                    arrowButton.setBorderPainted(false);
                    arrowButton.setFocusPainted(false);
                    arrowButton.setContentAreaFilled(false);
                    arrowButton.setOpaque(false);

                    return arrowButton;
                }
            }
        );

        speedSelector.setBackground(PANEL_GREEN);
        speedSelector.setForeground(TEXT_COLOR);
        speedSelector.setFocusable(false);

        speedSelector.setPreferredSize(new Dimension(90, 35));

        speedSelector.addActionListener(e -> {
            SoundManager.playClick();
            updateAnimationSpeed();
        });

        autoStartButton = createButton("AUTO START", 115, 38);

        autoStartButton.addActionListener(e -> {

            if ("Manual Play".equals(selectedMode)) {

                handleManualButton();

            } else if ("Algorithm Comparison".equals(selectedMode)) {

                runAlgorithmComparison();

            } else {

                handleSolverButton();
            }
        });

        changeMazeButton = createButton("CHANGE MAZE", 115, 38);

        changeMazeButton.addActionListener(e -> changeMaze());

        rightPanel.add(modeLabel);
        rightPanel.add(speedLabel);
        rightPanel.add(speedSelector);
        rightPanel.add(autoStartButton);
        rightPanel.add(changeMazeButton);

        navigationBar.add(leftPanel, BorderLayout.WEST);
        navigationBar.add(rightPanel, BorderLayout.EAST);

        add(navigationBar, BorderLayout.NORTH);
    }

    // ==========================================
    // BUTTON DESIGN
    // ==========================================

    private JButton createButton(String text, int width, int height) {

        JButton button = new JButton(text);

        button.setPreferredSize(new Dimension(width, height));

        button.setFont(
            new Font("Arial Rounded MT Bold", Font.BOLD, 11)
        );

        button.setBackground(BUTTON_GREEN);
        button.setForeground(Color.WHITE);

        button.setFocusPainted(false);
        button.setBorderPainted(true);
        button.setOpaque(true);

        button.setBorder(
            BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GOLD, 1),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)
            )
        );

        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        button.setFocusable(false);

        button.addMouseListener(
            new java.awt.event.MouseAdapter() {

                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    button.setBackground(new Color(77, 151, 86));
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    button.setBackground(BUTTON_GREEN);
                }
            }
        );

        return button;
    }

    // ==========================================
    // UPDATE ANIMATION SPEED
    // ==========================================

    private void updateAnimationSpeed() {

        if (speedSelector == null) {
            return;
        }

        String selectedSpeed =
            (String) speedSelector.getSelectedItem();

        int delay;

        if ("SLOW".equals(selectedSpeed)) {
            delay = 150;
        } else if ("FAST".equals(selectedSpeed)) {
            delay = 5;
        } else {
            delay = 35;
        }

        if (algorithmTimer != null) {
            algorithmTimer.setDelay(delay);
            algorithmTimer.setInitialDelay(delay);
        }

        if (comparisonView != null) {
            comparisonView.setAnimationDelay(delay);
        }
    }

    // ==========================================
    // MAZE AREA
    // ==========================================

    private void createMazeArea() {

        centerPanel = new JPanel(new BorderLayout());

        centerPanel.setBackground(DARK_GREEN);

        centerPanel.setBorder(
            BorderFactory.createEmptyBorder(10, 20, 5, 20)
        );

        mazeCanvas = new MazeCanvas();

        comparisonView = new AlgorithmComparisonView();

        centerPanel.add(mazeCanvas, BorderLayout.CENTER);

        add(centerPanel, BorderLayout.CENTER);
    }

    // ==========================================
    // SWITCH BETWEEN NORMAL AND COMPARISON VIEW
    // ==========================================

    private void showComparisonView(boolean show) {

        centerPanel.removeAll();

        if (show) {

            centerPanel.add(
                comparisonView,
                BorderLayout.CENTER
            );

        } else {

            centerPanel.add(
                mazeCanvas,
                BorderLayout.CENTER
            );
        }

        if (statisticsPanel != null) {
            statisticsPanel.setVisible(!show);
        }

        centerPanel.revalidate();
        centerPanel.repaint();

        revalidate();
        repaint();
    }

    // ==========================================
    // STATISTICS PANEL
    // ==========================================

    private void createStatisticsPanel() {

        statisticsPanel = new JPanel(new BorderLayout());

        statisticsPanel.setBackground(DARK_GREEN);

        statisticsPanel.setBorder(
            BorderFactory.createEmptyBorder(5, 20, 8, 20)
        );

        statusLabel = new JLabel("Ready to explore the maze!");

        statusLabel.setFont(new Font("Arial", Font.BOLD, 12));
        statusLabel.setForeground(GOLD);
        statusLabel.setHorizontalAlignment(SwingConstants.CENTER);

        JPanel statusPanel = new JPanel(new BorderLayout(0, 8));

        statusPanel.setOpaque(false);

        statusPanel.setBorder(
            BorderFactory.createEmptyBorder(3, 0, 8, 0)
        );

        statusPanel.add(statusLabel, BorderLayout.NORTH);

        solverProgressBar = new JProgressBar(0, 100);

        solverProgressBar.setValue(0);
        solverProgressBar.setStringPainted(true);
        solverProgressBar.setString("0%");

        solverProgressBar.setFont(new Font("Arial", Font.BOLD, 10));

        solverProgressBar.setForeground(VISITED_BLUE);
        solverProgressBar.setBackground(PANEL_GREEN);

        solverProgressBar.setBorderPainted(false);

        solverProgressBar.setPreferredSize(new Dimension(100, 16));
        solverProgressBar.setVisible(false);

        statusPanel.add(solverProgressBar, BorderLayout.SOUTH);

        JPanel cardsPanel = new JPanel(
            new GridLayout(1, 3, 12, 0)
        );

        cardsPanel.setOpaque(false);

        visitedValue = createStatValue("0");
        pathValue = createStatValue("0");
        timeValue = createStatValue("00:00:00");

        cardsPanel.add(
            createStatCard("VISITED CELLS", visitedValue)
        );

        cardsPanel.add(
            createStatCard("PATH LENGTH", pathValue)
        );

        cardsPanel.add(
            createStatCard("EXECUTION TIME", timeValue)
        );

        legendPanel = new JPanel(
            new FlowLayout(FlowLayout.CENTER, 18, 8)
        );

        legendPanel.setOpaque(false);

        addLegend(legendPanel, VISITED_BLUE, "Visited");
        addLegend(legendPanel, PATH_YELLOW, "Solution Path");
        addLegend(legendPanel, new Color(110, 150, 85), "Open Path");

        statisticsPanel.add(statusPanel, BorderLayout.NORTH);
        statisticsPanel.add(cardsPanel, BorderLayout.CENTER);
        statisticsPanel.add(legendPanel, BorderLayout.SOUTH);

        statisticsPanel.setPreferredSize(
            new Dimension(1000, 155)
        );

        add(statisticsPanel, BorderLayout.SOUTH);
    }

    // ==========================================
    // CREATE STATISTICS VALUE
    // ==========================================

    private JLabel createStatValue(String value) {

        JLabel label = new JLabel(value);

        label.setFont(
            new Font("Arial Rounded MT Bold", Font.BOLD, 17)
        );

        label.setForeground(GOLD);
        label.setHorizontalAlignment(SwingConstants.CENTER);

        return label;
    }

    // ==========================================
    // CREATE STATISTICS CARD
    // ==========================================

    private JPanel createStatCard(String title, JLabel value) {

        JPanel card = new JPanel(new BorderLayout());

        card.setBackground(PANEL_GREEN);

        card.setBorder(
            BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(77, 111, 78), 1),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
            )
        );

        JLabel titleLabel = new JLabel(title);

        titleLabel.setFont(new Font("Arial", Font.BOLD, 10));
        titleLabel.setForeground(new Color(190, 211, 190));
        titleLabel.setHorizontalAlignment(SwingConstants.CENTER);

        card.add(titleLabel, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);

        return card;
    }

    // ==========================================
    // ADD LEGEND
    // ==========================================

    private void addLegend(JPanel panel, Color color, String text) {

        JPanel item = new JPanel(
            new FlowLayout(FlowLayout.LEFT, 5, 0)
        );

        item.setOpaque(false);

        JPanel colorBox = new JPanel();

        colorBox.setPreferredSize(new Dimension(12, 12));
        colorBox.setBackground(color);

        colorBox.setBorder(
            BorderFactory.createLineBorder(Color.WHITE, 1)
        );

        JLabel label = new JLabel(text);

        label.setFont(new Font("Arial", Font.PLAIN, 10));
        label.setForeground(TEXT_COLOR);

        item.add(colorBox);
        item.add(label);

        panel.add(item);
    }

    // ==========================================
    // SOLVER BUTTON
    // ==========================================

    private void handleSolverButton() {

        if (maze == null) {
            return;
        }

        if (algorithmTimer.isRunning()) {

            algorithmTimer.stop();
            solverPaused = true;

            autoStartButton.setText("RESUME");

            statusLabel.setText(
                "Solver paused. Press RESUME to continue."
            );

        } else if (solverPaused) {

            solverPaused = false;

            algorithmTimer.start();

            autoStartButton.setText("PAUSE");

            statusLabel.setText(
                "Solver resumed. Continuing exploration..."
            );

        } else {

            if ("BFS Solver".equals(selectedMode)) {

                runBFS();

            } else if ("DFS Solver".equals(selectedMode)) {

                runDFS();

            } else if ("A* Solver".equals(selectedMode)) {

                runAStar();
            }
        }
    }

    // ==========================================
    // MANUAL PLAY BUTTON
    // ==========================================

    private void handleManualButton() {

        if (maze == null || won) {
            return;
        }

        if (manualPaused) {
            resumeManualPlay();
        } else {
            pauseManualPlay();
        }
    }

    // ==========================================
    // PAUSE MANUAL PLAY
    // ==========================================

    private void pauseManualPlay() {

        if (manualPaused || won) {
            return;
        }

        movementTimer.stop();
        manualStatsTimer.stop();

        upPressed = false;
        downPressed = false;
        leftPressed = false;
        rightPressed = false;

        if (manualStarted && manualStartTime > 0) {

            manualElapsedNanos +=
                System.nanoTime() - manualStartTime;

            manualStartTime = 0;

            updateManualStopwatch();
        }

        manualPaused = true;

        player = idleImage;

        autoStartButton.setText("RESUME");

        statusLabel.setText(
            "Game paused. Press RESUME to continue."
        );

        mazeCanvas.repaint();
    }

    // ==========================================
    // RESUME MANUAL PLAY
    // ==========================================

    private void resumeManualPlay() {

        if (!manualPaused || won) {
            return;
        }

        manualPaused = false;

        if (manualStarted) {
            manualStartTime = System.nanoTime();
            manualStatsTimer.start();
        }

        autoStartButton.setText("PAUSE");

        statusLabel.setText(
            "Manual Play resumed. Find the exit!"
        );

        requestFocusInWindow();
    }

    // ==========================================
    // MANUAL STOPWATCH
    // ==========================================

    private void updateManualStopwatch() {

        long elapsed = manualElapsedNanos;

        if (manualStartTime > 0) {
            elapsed += System.nanoTime() - manualStartTime;
        }

        long elapsedSeconds = elapsed / 1_000_000_000L;

        long hours = elapsedSeconds / 3600;
        long minutes = (elapsedSeconds % 3600) / 60;
        long seconds = elapsedSeconds % 60;

        timeValue.setText(
            String.format("%02d:%02d:%02d", hours, minutes, seconds)
        );
    }

    // ==========================================
    // GAME INITIALIZATION
    // ==========================================

    public void startGame(String mode, int size) {

        stopTimers();

        selectedMode = mode;
        mazeSize = size;

        changeMaze();

        SwingUtilities.invokeLater(() -> requestFocusInWindow());
    }

    // ==========================================
    // CHANGE MAZE
    // ==========================================

    private void changeMaze() {

        if (comparisonWorker != null
                && !comparisonWorker.isDone()) {
            return;
        }

        stopTimers();

        solverPaused = false;
        solverFinished = false;

        statusLabel.setText("Ready to explore the maze!");

        autoStartButton.setText("AUTO START");

        maze = MazeGenerator.generateMaze(mazeSize, mazeSize);

        playerEntity = new Player(maze);

        boolean isComparison =
            "Algorithm Comparison".equals(selectedMode);

        comparisonView.setMaze(maze);

        showComparisonView(isComparison);

        statisticsPanel.setVisible(!isComparison);

        facingLeft = false;
        player = idleImage;

        won = false;

        visitedCells.clear();
        solutionPath.clear();

        visitedIndex = 0;
        pathIndex = 0;

        executionTime = 0;

        manualVisitedCells.clear();

        manualPathLength = 0;

        manualStartTime = 0;
        manualElapsedNanos = 0;

        manualPaused = false;
        manualStarted = false;

        visitedValue.setText("0");
        pathValue.setText("0");

        timeValue.setText("00:00:00");

        solverProgressBar.setValue(0);
        solverProgressBar.setString("0%");
        solverProgressBar.setForeground(VISITED_BLUE);

        speedSelector.setSelectedItem("NORMAL");

        updateAnimationSpeed();

        boolean isSolver =
            "BFS Solver".equals(selectedMode) ||
            "DFS Solver".equals(selectedMode) ||
            "A* Solver".equals(selectedMode);

        boolean isManual = "Manual Play".equals(selectedMode);

        autoStartButton.setVisible(
            isSolver || isManual || isComparison
        );

        if (isManual) {

            autoStartButton.setText("PAUSE");

        } else if (isComparison) {

            autoStartButton.setText("RUN COMPARISON");

        } else {

            autoStartButton.setText("AUTO START");
        }

        speedSelector.setVisible(isSolver || isComparison);
        speedLabel.setVisible(isSolver || isComparison);

        solverProgressBar.setVisible(isSolver);

        modeLabel.setText(
            selectedMode + "  |  " + mazeSize + " x " + mazeSize
        );

        autoStartButton.setEnabled(true);
        changeMazeButton.setEnabled(true);
        backButton.setEnabled(true);

        mazeCanvas.repaint();
        comparisonView.repaint();

        revalidate();

        SwingUtilities.invokeLater(() -> requestFocusInWindow());
    }

    // ==========================================
    // STOP TIMERS
    // ==========================================

    private void stopTimers() {

        if (movementTimer != null) {
            movementTimer.stop();
        }

        if (algorithmTimer != null) {
            algorithmTimer.stop();
        }

        if (manualStatsTimer != null) {
            manualStatsTimer.stop();
        }

        if (comparisonView != null) {
            comparisonView.stopAnimations();
        }

        if (victoryTimer != null) {
            victoryTimer.stop();
            victoryTimer = null;
        }

        if (victoryWindow != null) {
            victoryWindow.dispose();
            victoryWindow = null;
        }

        upPressed = false;
        downPressed = false;
        leftPressed = false;
        rightPressed = false;

        if (!won) {
            player = idleImage;
        }
    }

    // ==========================================
    // MOVEMENT TIMER
    // ==========================================

    private void setupControls() {

        movementTimer = new Timer(130, e -> {

            if (maze == null || playerEntity == null
                    || won || manualPaused
                    || "Algorithm Comparison".equals(selectedMode)) {
                return;
            }

            int rowChange = 0;
            int colChange = 0;

            if (upPressed) {
                rowChange = -1;
            } else if (downPressed) {
                rowChange = 1;
            } else if (leftPressed) {
                colChange = -1;
            } else if (rightPressed) {
                colChange = 1;
            }

            if (rowChange != 0 || colChange != 0) {
                movePlayer(rowChange, colChange);
            }
        });
    }

    // ==========================================
    // KEYBOARD CONTROLS
    // ==========================================

    private void setupKeyboardListener() {

        bindMovementKey(
            KeyEvent.VK_UP, "MOVE_UP",
            () -> upPressed = true,
            () -> upPressed = false
        );

        bindMovementKey(
            KeyEvent.VK_DOWN, "MOVE_DOWN",
            () -> downPressed = true,
            () -> downPressed = false
        );

        bindMovementKey(
            KeyEvent.VK_LEFT, "MOVE_LEFT",
            () -> leftPressed = true,
            () -> leftPressed = false
        );

        bindMovementKey(
            KeyEvent.VK_RIGHT, "MOVE_RIGHT",
            () -> rightPressed = true,
            () -> rightPressed = false
        );

        bindMovementKey(
            KeyEvent.VK_W, "MOVE_W",
            () -> upPressed = true,
            () -> upPressed = false
        );

        bindMovementKey(
            KeyEvent.VK_S, "MOVE_S",
            () -> downPressed = true,
            () -> downPressed = false
        );

        bindMovementKey(
            KeyEvent.VK_A, "MOVE_A",
            () -> leftPressed = true,
            () -> leftPressed = false
        );

        bindMovementKey(
            KeyEvent.VK_D, "MOVE_D",
            () -> rightPressed = true,
            () -> rightPressed = false
        );
    }

    private void bindMovementKey(
        int keyCode,
        String name,
        Runnable onPress,
        Runnable onRelease
    ) {

        InputMap inputMap = getInputMap(
            JComponent.WHEN_IN_FOCUSED_WINDOW
        );

        ActionMap actionMap = getActionMap();

        inputMap.put(
            KeyStroke.getKeyStroke(keyCode, 0, false),
            name + "_PRESSED"
        );

        inputMap.put(
            KeyStroke.getKeyStroke(keyCode, 0, true),
            name + "_RELEASED"
        );

        actionMap.put(
            name + "_PRESSED",
            new AbstractAction() {

                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {

                    if (maze == null || playerEntity == null
                            || won || manualPaused
                            || "Algorithm Comparison".equals(selectedMode)) {
                        return;
                    }

                    if (algorithmTimer.isRunning()) {

                        algorithmTimer.stop();

                        solverPaused = false;
                        solverFinished = false;

                        autoStartButton.setText("AUTO START");

                        statusLabel.setText(
                            "Manual control activated."
                        );
                    }

                    onPress.run();

                    if (!movementTimer.isRunning()) {

                        int rowChange = 0;
                        int colChange = 0;

                        if (upPressed) {
                            rowChange = -1;
                        } else if (downPressed) {
                            rowChange = 1;
                        } else if (leftPressed) {
                            colChange = -1;
                        } else if (rightPressed) {
                            colChange = 1;
                        }

                        if (rowChange != 0 || colChange != 0) {
                            movePlayer(rowChange, colChange);
                        }

                        if (!won && !manualPaused) {
                            movementTimer.start();
                        }
                    }
                }
            }
        );

        actionMap.put(
            name + "_RELEASED",
            new AbstractAction() {

                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {

                    onRelease.run();

                    if (!upPressed && !downPressed
                            && !leftPressed && !rightPressed) {

                        movementTimer.stop();

                        if (!won) {
                            player = idleImage;
                        }

                        mazeCanvas.repaint();
                    }
                }
            }
        );
    }

    // ==========================================
    // PLAYER MOVEMENT
    // ==========================================

    private void movePlayer(int rowChange, int colChange) {

        if (maze == null || playerEntity == null
                || won || manualPaused
                || "Algorithm Comparison".equals(selectedMode)) {
            return;
        }

        boolean moved = playerEntity.move(
            maze,
            rowChange,
            colChange
        );

        if (moved) {

            SoundManager.playMove();

            if ("Manual Play".equals(selectedMode)
                    && !manualStarted
                    && !manualPaused) {

                manualStarted = true;
                manualStartTime = System.nanoTime();
                manualStatsTimer.start();
            }

            if ("Manual Play".equals(selectedMode)) {

                Point currentCell = new Point(
                    playerEntity.getRow(),
                    playerEntity.getCol()
                );

                manualPathLength++;

                if (!manualVisitedCells.contains(currentCell)) {
                    manualVisitedCells.add(currentCell);
                }

                visitedValue.setText(
                    String.valueOf(manualVisitedCells.size())
                );

                pathValue.setText(
                    String.valueOf(manualPathLength)
                );
            }

            if (playerEntity.hasReachedExit(maze)) {

                upPressed = false;
                downPressed = false;
                leftPressed = false;
                rightPressed = false;

                winGame();

                mazeCanvas.repaint();
                return;
            }

            if (!won) {

                if (colChange < 0) {
                    facingLeft = true;
                    player = walkingLeft;

                } else if (colChange > 0) {
                    facingLeft = false;
                    player = walkingRight;

                } else {
                    player = idleImage;
                }
            }

            mazeCanvas.repaint();
        }
    }

    // ==========================================
    // RESET SOLVER BEFORE A NEW RUN
    // ==========================================

    private void resetSolverRunState() {

        stopTimers();

        won = false;

        solverPaused = false;
        solverFinished = false;

        visitedCells.clear();
        solutionPath.clear();

        visitedIndex = 0;
        pathIndex = 0;

        playerEntity.reset(maze);

        player = idleImage;
        facingLeft = false;

        visitedValue.setText("0");
        pathValue.setText("0");
        timeValue.setText("0.0000 ms");

        executionTime = 0;

        solverProgressBar.setValue(0);
        solverProgressBar.setString("0%");
        solverProgressBar.setForeground(VISITED_BLUE);

        autoStartButton.setText("AUTO START");

        statusLabel.setText("Preparing a new solver run...");

        mazeCanvas.repaint();
    }

    // ==========================================
    // BENCHMARK BFS
    // ==========================================

    private double benchmarkBFS(Maze targetMaze) {

        // Warm-up runs
        for (int i = 0; i < BENCHMARK_WARMUP_RUNS; i++) {
            BFS.findPath(targetMaze, false);
        }

        long totalTime = 0;

        // Measured runs
        for (int i = 0; i < BENCHMARK_MEASURED_RUNS; i++) {

            long startTime = System.nanoTime();

            BFS.findPath(targetMaze, false);

            long endTime = System.nanoTime();

            totalTime += endTime - startTime;
        }

        return (totalTime / (double) BENCHMARK_MEASURED_RUNS)
                / 1_000_000.0;
    }

    // ==========================================
    // BENCHMARK DFS
    // ==========================================

    private double benchmarkDFS(Maze targetMaze) {

        // Warm-up runs
        for (int i = 0; i < BENCHMARK_WARMUP_RUNS; i++) {
            DFS.findPath(targetMaze, false);
        }

        long totalTime = 0;

        // Measured runs
        for (int i = 0; i < BENCHMARK_MEASURED_RUNS; i++) {

            long startTime = System.nanoTime();

            DFS.findPath(targetMaze, false);

            long endTime = System.nanoTime();

            totalTime += endTime - startTime;
        }

        return (totalTime / (double) BENCHMARK_MEASURED_RUNS)
                / 1_000_000.0;
    }

    // ==========================================
    // BENCHMARK A*
    // ==========================================

    private double benchmarkAStar(Maze targetMaze) {

        // Warm-up runs
        for (int i = 0; i < BENCHMARK_WARMUP_RUNS; i++) {
            AStar.findPath(targetMaze, false);
        }

        long totalTime = 0;

        // Measured runs
        for (int i = 0; i < BENCHMARK_MEASURED_RUNS; i++) {

            long startTime = System.nanoTime();

            AStar.findPath(targetMaze, false);

            long endTime = System.nanoTime();

            totalTime += endTime - startTime;
        }

        return (totalTime / (double) BENCHMARK_MEASURED_RUNS)
                / 1_000_000.0;
    }

    // ==========================================
    // RUN BFS
    // ==========================================

    private void runBFS() {

        if (!"BFS Solver".equals(selectedMode) || maze == null
                || playerEntity == null) {
            return;
        }

        resetSolverRunState();

        autoStartButton.setText("PAUSE");

        statusLabel.setText(
            "BFS is benchmarking and preparing the maze..."
        );

        executionTime = benchmarkBFS(maze);

        // Actual result used for animation
        BFS.SearchResult result = BFS.findPath(maze, false);

        visitedCells = result.getVisitedOrder();
        solutionPath = result.getPath();

        updateStatistics();

        startSolverAnimation();
    }

    // ==========================================
    // RUN DFS
    // ==========================================

    private void runDFS() {

        if (!"DFS Solver".equals(selectedMode) || maze == null
                || playerEntity == null) {
            return;
        }

        resetSolverRunState();

        autoStartButton.setText("PAUSE");

        statusLabel.setText(
            "DFS is benchmarking and preparing the maze..."
        );

        executionTime = benchmarkDFS(maze);

        // Actual result used for animation
        DFS.SearchResult result = DFS.findPath(maze, false);

        visitedCells = result.getVisitedOrder();
        solutionPath = result.getPath();

        updateStatistics();

        startSolverAnimation();
    }

    // ==========================================
    // RUN A*
    // ==========================================

    private void runAStar() {

        if (!"A* Solver".equals(selectedMode) || maze == null
                || playerEntity == null) {
            return;
        }

        resetSolverRunState();

        autoStartButton.setText("PAUSE");

        statusLabel.setText(
            "A* is benchmarking and preparing the maze..."
        );

        executionTime = benchmarkAStar(maze);

        // Actual result used for animation
        AStar.SearchResult result = AStar.findPath(maze, false);

        visitedCells = result.getVisitedOrder();
        solutionPath = result.getPath();

        updateStatistics();

        startSolverAnimation();
    }

    // ==========================================
    // ALGORITHM COMPARISON
    // ==========================================

    private void runAlgorithmComparison() {

        if (!"Algorithm Comparison".equals(selectedMode)
                || maze == null
                || comparisonView == null
                || (comparisonWorker != null && !comparisonWorker.isDone())
                || comparisonView.isRunning()) {

            return;
        }

        final Maze comparisonMaze = maze;

        stopTimers();

        autoStartButton.setEnabled(false);
        changeMazeButton.setEnabled(false);
        backButton.setEnabled(false);

        autoStartButton.setText("COMPARING...");

        statusLabel.setText(
            "Preparing BFS, DFS, and A* on the same maze..."
        );

        comparisonWorker =
            new SwingWorker<List<AlgorithmComparisonView.ComparisonData>, Void>() {

            @Override
            protected List<AlgorithmComparisonView.ComparisonData>
            doInBackground() {

                ArrayList<AlgorithmComparisonView.ComparisonData> results =
                    new ArrayList<>();

                // ======================================
                // BFS
                // ======================================

                double bfsTime = benchmarkBFS(comparisonMaze);

                BFS.SearchResult bfsResult =
                    BFS.findPath(comparisonMaze, false);

                results.add(
                    new AlgorithmComparisonView.ComparisonData(
                        "BFS",
                        bfsTime,
                        bfsResult.getVisitedOrder(),
                        bfsResult.getPath()
                    )
                );

                // ======================================
                // DFS
                // ======================================

                double dfsTime = benchmarkDFS(comparisonMaze);

                DFS.SearchResult dfsResult =
                    DFS.findPath(comparisonMaze, false);

                results.add(
                    new AlgorithmComparisonView.ComparisonData(
                        "DFS",
                        dfsTime,
                        dfsResult.getVisitedOrder(),
                        dfsResult.getPath()
                    )
                );

                // ======================================
                // A*
                // ======================================

                double aStarTime = benchmarkAStar(comparisonMaze);

                AStar.SearchResult aStarResult =
                    AStar.findPath(comparisonMaze, false);

                results.add(
                    new AlgorithmComparisonView.ComparisonData(
                        "A*",
                        aStarTime,
                        aStarResult.getVisitedOrder(),
                        aStarResult.getPath()
                    )
                );

                return results;
            }

            @Override
            protected void done() {

                try {

                    List<AlgorithmComparisonView.ComparisonData> results =
                        get();

                    if (!isDisplayable()) {
                        return;
                    }

                    statusLabel.setText(
                        "BFS, DFS, and A* are now solving the maze!"
                    );

                    comparisonView.startComparison(
                        results,
                        () -> finishAlgorithmComparison(results)
                    );

                } catch (Exception ex) {

                    ex.printStackTrace();

                    JOptionPane.showMessageDialog(
                        GamePanel.this,
                        "Unable to complete algorithm comparison:\n"
                        + ex.getMessage(),
                        "Comparison Error",
                        JOptionPane.ERROR_MESSAGE
                    );

                    autoStartButton.setEnabled(true);
                    changeMazeButton.setEnabled(true);
                    backButton.setEnabled(true);

                    autoStartButton.setText("RUN COMPARISON");

                    statusLabel.setText(
                        "Algorithm comparison encountered an error."
                    );

                } finally {

                    comparisonWorker = null;
                }
            }
        };

        comparisonWorker.execute();
    }

    // ==========================================
    // FINISH ALGORITHM COMPARISON
    // ==========================================

    private void finishAlgorithmComparison(
        List<AlgorithmComparisonView.ComparisonData> results
    ) {

        if (results == null || results.isEmpty()) {
            return;
        }

        AlgorithmComparisonView.ComparisonData fastest =
            results.get(0);

        for (AlgorithmComparisonView.ComparisonData result : results) {

            if (result.executionTime < fastest.executionTime) {
                fastest = result;
            }
        }

        visitedValue.setText(
            String.valueOf(fastest.visited.size())
        );

        pathValue.setText(
            String.valueOf(
                Math.max(0, fastest.path.size() - 1)
            )
        );

        timeValue.setText(
            String.format("%.4f ms", fastest.executionTime)
        );

        statusLabel.setText(
            "Comparison completed! Fastest: "
            + fastest.algorithm
        );

        autoStartButton.setEnabled(true);
        changeMazeButton.setEnabled(true);
        backButton.setEnabled(true);

        autoStartButton.setText("RUN COMPARISON");
    }

    // ==========================================
    // UPDATE ALGORITHM STATISTICS
    // ==========================================

    private void updateStatistics() {

        visitedValue.setText("0");
        pathValue.setText("0");

        timeValue.setText(
            String.format("%.4f ms", executionTime)
        );
    }

    // ==========================================
    // START SOLVER ANIMATION
    // ==========================================

    private void startSolverAnimation() {

        visitedIndex = 0;
        pathIndex = 0;

        solverFinished = false;
        solverPaused = false;

        autoStartButton.setText("PAUSE");

        solverProgressBar.setForeground(VISITED_BLUE);
        solverProgressBar.setValue(0);
        solverProgressBar.setString("0%");

        if (visitedCells.isEmpty() && solutionPath.isEmpty()) {

            solverFinished = true;

            autoStartButton.setText("AUTO START");

            statusLabel.setText("No solution was found.");

            mazeCanvas.repaint();

            return;
        }

        statusLabel.setText(
            selectedMode + " is exploring the maze..."
        );

        algorithmTimer.start();
    }

    // ==========================================
    // ANIMATE BFS / DFS / A*
    // ==========================================

    private void animateSolver() {

        if (playerEntity == null || maze == null) {
            algorithmTimer.stop();
            return;
        }

        // PHASE 1: VISITED CELLS

        if (visitedIndex < visitedCells.size()) {

            solverProgressBar.setForeground(VISITED_BLUE);

            visitedIndex++;

            visitedValue.setText(String.valueOf(visitedIndex));

            statusLabel.setText(
                selectedMode + " is exploring... Visited: " + visitedIndex
            );
        }

        // PHASE 2: SOLUTION PATH

        else if (pathIndex < solutionPath.size()) {

            solverProgressBar.setForeground(PATH_YELLOW);

            Point current = solutionPath.get(pathIndex);

            int previousCol = playerEntity.getCol();

            boolean moved = playerEntity.moveTo(
                maze,
                current.x,
                current.y
            );

            if (moved) {

                SoundManager.playMove();

                int currentCol = playerEntity.getCol();

                if (currentCol < previousCol) {

                    facingLeft = true;
                    player = walkingLeft;

                } else if (currentCol > previousCol) {

                    facingLeft = false;
                    player = walkingRight;

                } else {

                    player = idleImage;
                }
            }

            pathIndex++;

            pathValue.setText(String.valueOf(pathIndex));

            statusLabel.setText(
                selectedMode + " is following the solution... "
                + pathIndex + "/" + solutionPath.size()
            );
        }

        // UPDATE LIVE PROGRESS

        int totalSteps = visitedCells.size() + solutionPath.size();

        int completedSteps = visitedIndex + pathIndex;

        int progress = totalSteps == 0
            ? 0
            : (int) (completedSteps * 100.0 / totalSteps);

        solverProgressBar.setValue(progress);
        solverProgressBar.setString(progress + "%");

        // PHASE 3: COMPLETION

        if (visitedIndex >= visitedCells.size()
                && pathIndex >= solutionPath.size()) {

            algorithmTimer.stop();

            solverFinished = true;
            solverPaused = false;

            player = idleImage;

            solverProgressBar.setForeground(COMPLETED_GREEN);
            solverProgressBar.setValue(100);
            solverProgressBar.setString("100%");

            autoStartButton.setText("AUTO START");

            statusLabel.setText(
                selectedMode + " completed successfully!"
            );

            mazeCanvas.repaint();

            if (!solutionPath.isEmpty()
                    && playerEntity.hasReachedExit(maze)) {

                winGame();
            }
        }

        mazeCanvas.repaint();
    }

    // ==========================================
    // BLUR BACKGROUND
    // ==========================================

    private BufferedImage blurImage(BufferedImage original) {

        float[] matrix = {
            1, 4, 6, 4, 1,
            4, 16, 24, 16, 4,
            6, 24, 36, 24, 6,
            4, 16, 24, 16, 4,
            1, 4, 6, 4, 1
        };

        for (int i = 0; i < matrix.length; i++) {
            matrix[i] /= 256f;
        }

        Kernel kernel = new Kernel(5, 5, matrix);

        ConvolveOp blur = new ConvolveOp(
            kernel,
            ConvolveOp.EDGE_NO_OP,
            null
        );

        BufferedImage blurred = new BufferedImage(
            original.getWidth(),
            original.getHeight(),
            BufferedImage.TYPE_INT_RGB
        );

        blur.filter(original, blurred);

        return blurred;
    }

    // ==========================================
    // SHOW VICTORY POPUP
    // ==========================================

    private void showVictoryPopup() {

        if (completeLogo == null) {
            System.out.println("Missing image: /Assets/COMPLETE.png");
            return;
        }

        if (!isShowing() || getWidth() <= 0 || getHeight() <= 0) {
            System.out.println("Game panel is not visible.");
            return;
        }

        try {

            int panelWidth = getWidth();
            int panelHeight = getHeight();

            BufferedImage screenshot = new BufferedImage(
                panelWidth,
                panelHeight,
                BufferedImage.TYPE_INT_RGB
            );

            Graphics2D screenshotGraphics = screenshot.createGraphics();

            printAll(screenshotGraphics);

            screenshotGraphics.dispose();

            BufferedImage blurredBackground = blurImage(screenshot);

            Window owner = SwingUtilities.getWindowAncestor(this);

            victoryWindow = new JWindow(owner);

            victoryWindow.setSize(panelWidth, panelHeight);
            victoryWindow.setLocation(getLocationOnScreen());

            JComponent overlay = new JComponent() {

                @Override
                protected void paintComponent(Graphics g) {

                    super.paintComponent(g);

                    Graphics2D g2 = (Graphics2D) g.create();

                    g2.setRenderingHint(
                        RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR
                    );

                    g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    g2.drawImage(
                        blurredBackground,
                        0,
                        0,
                        getWidth(),
                        getHeight(),
                        this
                    );

                    g2.setColor(new Color(0, 0, 0, 115));

                    g2.fillRect(
                        0,
                        0,
                        getWidth(),
                        getHeight()
                    );

                    long elapsed = System.currentTimeMillis()
                        - victoryStartTime;

                    float progress = Math.min(
                        1f,
                        elapsed / (float) VICTORY_ANIMATION_DURATION
                    );

                    float eased = 1f - (float) Math.pow(1f - progress, 3);

                    float scale = 0.75f + (0.30f * eased);

                    int originalWidth = completeLogo.getWidth(this);
                    int originalHeight = completeLogo.getHeight(this);

                    if (originalWidth > 0 && originalHeight > 0) {

                        int maxWidth = (int) (getWidth() * 0.65);
                        int maxHeight = (int) (getHeight() * 0.70);

                        double fitScale = Math.min(
                            maxWidth / (double) originalWidth,
                            maxHeight / (double) originalHeight
                        );

                        int logoWidth = (int) (
                            originalWidth * fitScale * scale
                        );

                        int logoHeight = (int) (
                            originalHeight * fitScale * scale
                        );

                        int logoX = (getWidth() - logoWidth) / 2;
                        int logoY = (getHeight() - logoHeight) / 2;

                        g2.drawImage(
                            completeLogo,
                            logoX,
                            logoY,
                            logoWidth,
                            logoHeight,
                            this
                        );
                    }

                    g2.dispose();
                }
            };

            overlay.setOpaque(false);

            victoryWindow.setContentPane(overlay);

            victoryStartTime = System.currentTimeMillis();

            victoryWindow.setVisible(true);

            victoryTimer = new Timer(16, e -> {

                long elapsed = System.currentTimeMillis()
                    - victoryStartTime;

                if (elapsed >= VICTORY_DURATION) {

                    victoryTimer.stop();

                    victoryWindow.dispose();

                    victoryTimer = null;
                    victoryWindow = null;

                    requestFocusInWindow();

                } else {

                    overlay.repaint();
                }
            });

            victoryTimer.start();

        } catch (Exception ex) {

            System.out.println(
                "Unable to display victory popup: " + ex.getMessage()
            );
        }
    }

    // ==========================================
    // VICTORY
    // ==========================================

    private void winGame() {

        if ("Algorithm Comparison".equals(selectedMode)) {
            return;
        }

        if (won) {
            return;
        }

        won = true;

        SoundManager.playVictory();

        movementTimer.stop();
        algorithmTimer.stop();
        manualStatsTimer.stop();

        upPressed = false;
        downPressed = false;
        leftPressed = false;
        rightPressed = false;

        if ("Manual Play".equals(selectedMode)
                && manualStarted
                && manualStartTime > 0) {

            manualElapsedNanos +=
                System.nanoTime() - manualStartTime;

            manualStartTime = 0;

            updateManualStopwatch();
        }

        manualPaused = false;

        if (smileImage != null) {
            player = smileImage;
        } else {
            System.out.println("Smile.png could not be loaded!");
            player = idleImage;
        }

        statusLabel.setText(
            "Congratulations! Maze completed!"
        );

        mazeCanvas.repaint();
        mazeCanvas.revalidate();

        showVictoryPopup();
    }

    // ==========================================
    // MAZE CANVAS
    // ==========================================

    private class MazeCanvas extends JPanel {

        public MazeCanvas() {

            setBackground(new Color(35, 57, 39));

            setBorder(
                BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(
                        new Color(116, 151, 95), 2
                    ),
                    BorderFactory.createEmptyBorder(5, 5, 5, 5)
                )
            );
        }

        @Override
        protected void paintComponent(Graphics g) {

            super.paintComponent(g);

            Graphics2D g2 = (Graphics2D) g.create();

            g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            );

            if (backgroundGrass != null) {

                g2.drawImage(
                    backgroundGrass,
                    0, 0,
                    getWidth(),
                    getHeight(),
                    this
                );
            }

            if (maze == null) {
                g2.dispose();
                return;
            }

            drawMaze(g2);

            g2.dispose();
        }

        // ======================================
        // DRAW MAZE
        // ======================================

        private void drawMaze(Graphics2D g2) {

            int margin = 20;

            int availableWidth = getWidth() - margin * 2;
            int availableHeight = getHeight() - margin * 2;

            int tileSize = Math.min(
                availableWidth / maze.getCols(),
                availableHeight / maze.getRows()
            );

            tileSize = Math.min(tileSize, 48);
            tileSize = Math.max(tileSize, 1);

            int mazeWidth = tileSize * maze.getCols();
            int mazeHeight = tileSize * maze.getRows();

            int startX = (getWidth() - mazeWidth) / 2;
            int startY = (getHeight() - mazeHeight) / 2;

            // DRAW FLOOR AND WALLS

            for (int row = 0; row < maze.getRows(); row++) {

                for (int col = 0; col < maze.getCols(); col++) {

                    int x = startX + col * tileSize;
                    int y = startY + row * tileSize;

                    if (grass != null) {

                        g2.drawImage(
                            grass,
                            x, y,
                            tileSize, tileSize,
                            this
                        );

                    } else {

                        g2.setColor(new Color(110, 150, 85));

                        g2.fillRect(
                            x, y,
                            tileSize, tileSize
                        );
                    }

                    if (maze.getCell(row, col) == Maze.WALL) {

                        Image wallImage =
                            (row + col) % 2 == 0
                            ? wallSquare
                            : wallRectangle;

                        if (wallImage != null) {

                            g2.drawImage(
                                wallImage,
                                x, y,
                                tileSize, tileSize,
                                this
                            );

                        } else {

                            g2.setColor(new Color(70, 90, 65));

                            g2.fillRect(
                                x, y,
                                tileSize, tileSize
                            );
                        }
                    }

                    g2.setColor(new Color(0, 0, 0, 35));

                    g2.drawRect(
                        x, y,
                        tileSize, tileSize
                    );
                }
            }

            // VISITED CELLS

            for (int i = 0; i < visitedIndex; i++) {

                Point point = visitedCells.get(i);

                int x = startX + point.y * tileSize;
                int y = startY + point.x * tileSize;

                g2.setColor(new Color(40, 120, 255, 150));

                g2.fillRect(
                    x, y,
                    tileSize, tileSize
                );
            }

            // SOLUTION PATH

            for (int i = 0; i < pathIndex; i++) {

                Point point = solutionPath.get(i);

                int x = startX + point.y * tileSize;
                int y = startY + point.x * tileSize;

                g2.setColor(new Color(255, 210, 40, 190));

                g2.fillRect(
                    x, y,
                    tileSize, tileSize
                );
            }

            // EXIT DOOR

            int exitX = startX + maze.getExitCol() * tileSize;
            int exitY = startY + maze.getExitRow() * tileSize;

            if (door != null) {

                g2.drawImage(
                    door,
                    exitX, exitY,
                    tileSize, tileSize,
                    this
                );
            }

            // PLAYER

            if (playerEntity != null) {

                int playerX =
                    startX + playerEntity.getCol() * tileSize;

                int playerY =
                    startY + playerEntity.getRow() * tileSize;

                Image currentPlayerImage =
                    (won && smileImage != null)
                    ? smileImage
                    : player;

                if (currentPlayerImage != null) {

                    g2.drawImage(
                        currentPlayerImage,
                        playerX, playerY,
                        tileSize, tileSize,
                        this
                    );
                }
            }
        }
    }
}
