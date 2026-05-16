import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.*;
import java.util.List;

public class GamePanel extends JPanel implements KeyListener {

    // World constants
    public static final int TILE = 56; // pixels per grid tile
    public static final int COLS = 22; // grid columns
    public static final int ROWS = 14; // grid rows
    public static final int GAME_W = COLS * TILE; // 1232
    public static final int GAME_H = ROWS * TILE; // 784
    public static final int HUD_H = 80;
    public static final int PANEL_W = GAME_W;
    public static final int PANEL_H = GAME_H + HUD_H;
    private static final Color BG_DARK = new Color(12, 6, 22);
    private static final Color FLOOR_FILL = new Color(32, 15, 48);
    private static final Color FLOOR_LINE = new Color(42, 22, 62);
    private static final Color HUD_BG = new Color(10, 4, 18);
    private static final Color HUD_BORDER = new Color(70, 35, 110);
    private static final Color ACCENT = new Color(170, 90, 255);
    private static final Color ACCENT_DIM = new Color(90, 45, 140);
    private static final Color GREEN_READY = new Color(80, 255, 130);

    // State machine
    private enum State {
        TITLE, PLAYER_SELECT, MENU, HOW_TO_PLAY, HIGH_SCORES, PLAYING, PAUSED, DEAD, LEVEL_COMPLETE, GAME_OVER, WIN
    }

    private State state = State.TITLE;
    private State preMenuState = State.TITLE;
    private int stateTimer = 0;
    private int currentLevel = 0;

    // Screen transition (fade)
    private float fadeAlpha = 0f; // 0 = fully visible, 1 = fully black
    private boolean fadingOut = false; // true = fading to black
    private boolean fadingIn = false; // true = fading from black
    private State fadeTargetState = null; // state to switch to at peak of fade
    private static final float FADE_SPEED = 0.08f;

    // Player profile system
    private PlayerProfile.Profile activeProfile = null;
    private StringBuilder newPlayerNameBuffer = new StringBuilder();
    private boolean playerSelectNewMode = false; // true = typing new name, false = browsing list
    private boolean playerSelectFilterProgress = false; // true = hide 0-progress players
    private int playerSelectScroll = 0; // scroll offset for player list
    private int playerSelectHover = -1; // hovered player index (card highlight)
    private int playerSelectSelected = -1; // clicked/selected player index (stats panel)
    private Rectangle playerSelectNewBtn; // "New Player" button
    private Rectangle playerSelectBackBtn; // "Back" button
    private boolean playerSelectNewHover = false;
    private boolean playerSelectBackHover = false;
    private Rectangle[] playerListButtons = new Rectangle[20]; // slots for player list
    private int levelsCompletedThisRun = 0; // track for profile update

    // Level preview thumbnails
    private final BufferedImage[] levelPreviews = new BufferedImage[DungeonLevel.LEVEL_COUNT];
    private boolean levelPreviewsBuilt = false;

    // Score
    private final ScoreManager score = new ScoreManager();
    private int lastLevelPoints = 0;

    // Menu Music
    private final MusicPlayer music = new MusicPlayer();

    // Button hit-boxes
    private final Rectangle[] titleButtons = new Rectangle[6]; // dynamic: NEW GAME, RESUME, HIGH SCORES, HOW TO PLAY,
                                                               // SOUND, QUIT
    private int[] titleButtonActions = new int[6]; // maps visual index -> action ID
    private int titleButtonCount = 0; // how many buttons are visible
    private final Rectangle[] menuButtons = new Rectangle[DungeonLevel.LEVEL_COUNT];
    private final Rectangle[] pauseButtons = new Rectangle[3];
    private Rectangle menuResetButton; // Reset Progress button on level-select
    private int titleHover = -1;
    private int menuHover = -1;
    private int pauseHover = -1;
    private boolean menuResetHover = false;
    private Rectangle playerDeleteBtn; // delete button on hover in player select
    private boolean playerDeleteHover = false;

    // Game objects
    private DungeonLevel level;
    private Player player;
    private List<LightPulse> pulses;
    private List<Obstacle> obstacles;

    // Off-screen buffers
    private BufferedImage worldBuffer;
    private BufferedImage darknessBuffer;

    // Title screen pulse animation
    private float titlePulseR = 0f;
    private int titlePulseTimer = 0;

    // Screen shake
    private int shakeTimer = 0;
    private int shakeX = 0, shakeY = 0;
    private static final int SHAKE_TICKS = 22;
    private static final int SHAKE_INTENSITY = 7;

    // Bonus items
    private List<BonusItem> bonusItems;

    // Menu back button
    private Rectangle menuBackButton;
    private boolean menuBackHover = false;

    // Blink counter for UI text
    private int blinkTimer = 0;

    // Menu / title animation
    private int menuAnimTimer = 0;
    private static final int STAR_COUNT = 80;
    private final float[] starX = new float[STAR_COUNT];
    private final float[] starY = new float[STAR_COUNT];
    private final float[] starSpd = new float[STAR_COUNT];
    private final float[] starSz = new float[STAR_COUNT];
    private final int[] starAlpha = new int[STAR_COUNT];

    // Constructor
    public GamePanel() {
        setPreferredSize(new Dimension(PANEL_W, PANEL_H));
        setBackground(BG_DARK);
        setFocusable(true);
        addKeyListener(this);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                handleMousePress(e.getX(), e.getY());
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                handleMouseMove(e.getX(), e.getY());
            }
        });

        worldBuffer = new BufferedImage(GAME_W, GAME_H, BufferedImage.TYPE_INT_ARGB);
        darknessBuffer = new BufferedImage(GAME_W, GAME_H, BufferedImage.TYPE_INT_ARGB);
        java.util.Random rng = new java.util.Random(42);
        for (int i = 0; i < STAR_COUNT; i++) {
            starX[i] = rng.nextFloat() * PANEL_W;
            starY[i] = rng.nextFloat() * PANEL_H;
            starSpd[i] = 0.15f + rng.nextFloat() * 0.55f;
            starSz[i] = 1f + rng.nextFloat() * 2.2f;
            starAlpha[i] = 50 + rng.nextInt(160);
        }
    }

    /** Called by Main after the frame is visible to kick-off the game loop. */
    public void startGame() {
        music.start(); // begin ambient menu music
        javax.swing.Timer t = new javax.swing.Timer(16, e -> {
            update();
            repaint();
        });
        t.start();
    }

    // Initialisation
    private void initLevel(int lvl) {
        level = DungeonLevel.createLevel(lvl);
        player = new Player(
                level.getPlayerStartX() * TILE + TILE / 2f,
                level.getPlayerStartY() * TILE + TILE / 2f);
        pulses = new ArrayList<>();
        obstacles = level.getAllObstacles();

        // Fire a starting ping so the player isn't completely blind
        pulses.add(new LightPulse(player.getX(), player.getY(), 280, 3.5f, 0.007f, false));

        // Populate bonus items (hearts + stars) per level
        bonusItems = new ArrayList<>();
        switch (lvl) {
            case 0 -> bonusItems.add(new BonusItem(9, 6, BonusItem.Type.EXTRA_LIFE));
            case 1 -> {
                bonusItems.add(new BonusItem(9, 4, BonusItem.Type.SCORE_BOOST));
                bonusItems.add(new BonusItem(9, 7, BonusItem.Type.EXTRA_LIFE));
            }
            case 2 -> {
                bonusItems.add(new BonusItem(6, 6, BonusItem.Type.EXTRA_LIFE));
                bonusItems.add(new BonusItem(13, 3, BonusItem.Type.SCORE_BOOST));
            }
            case 3 -> {
                bonusItems.add(new BonusItem(9, 6, BonusItem.Type.EXTRA_LIFE));
                bonusItems.add(new BonusItem(3, 9, BonusItem.Type.SCORE_BOOST));
                bonusItems.add(new BonusItem(15, 9, BonusItem.Type.SCORE_BOOST));
            }
            case 4 -> {
                bonusItems.add(new BonusItem(9, 6, BonusItem.Type.EXTRA_LIFE));
                bonusItems.add(new BonusItem(9, 6, BonusItem.Type.SCORE_BOOST));
            }
            case 5 -> {
                bonusItems.add(new BonusItem(9, 6, BonusItem.Type.EXTRA_LIFE));
                bonusItems.add(new BonusItem(9, 6, BonusItem.Type.EXTRA_LIFE));
            }
        }
        // Remove any bonus item that sits on a wall tile
        bonusItems.removeIf(b -> !level.isTileWalkable(b.getTileX(), b.getTileY()));

        score.startLevel();
        shakeTimer = 0;
        shakeX = 0;
        shakeY = 0;
        state = State.PLAYING;
        stateTimer = 0;
    }

    // Update (logic)
    private void update() {
        blinkTimer++;

        // Screen transition fade logic
        if (fadingOut) {
            fadeAlpha += FADE_SPEED;
            if (fadeAlpha >= 1f) {
                fadeAlpha = 1f;
                fadingOut = false;
                fadingIn = true;
                if (fadeTargetState != null) {
                    state = fadeTargetState;
                    fadeTargetState = null;
                }
            }
            return; // don't update game during fade-out
        }
        if (fadingIn) {
            fadeAlpha -= FADE_SPEED;
            if (fadeAlpha <= 0f) {
                fadeAlpha = 0f;
                fadingIn = false;
            }
        }

        switch (state) {
            case TITLE, PLAYER_SELECT, MENU, HOW_TO_PLAY, HIGH_SCORES -> updateTitle();
            case PLAYING -> updatePlaying();
            case DEAD -> updateDead();
            case LEVEL_COMPLETE -> updateLevelComplete();
            case PAUSED, GAME_OVER, WIN -> {
                /* wait for key */ }
        }

        // Screen shake
        if (shakeTimer > 0) {
            shakeTimer--;
            shakeX = (shakeTimer > 0) ? (int) ((Math.random() - 0.5) * SHAKE_INTENSITY * 2) : 0;
            shakeY = (shakeTimer > 0) ? (int) ((Math.random() - 0.5) * SHAKE_INTENSITY * 2) : 0;
        }
    }

    private void updateTitle() {
        menuAnimTimer++;
        titlePulseTimer++;
        if (titlePulseTimer > 80) {
            titlePulseTimer = 0;
            titlePulseR = 0f;
        }
        titlePulseR += 3.5f;
    }

    private void updatePlaying() {
        // Advance sonar pulses (remove dead ones)
        pulses.removeIf(p -> !p.isAlive());
        pulses.forEach(LightPulse::update);

        // Update player
        player.update();

        // Update all obstacles (only MovingGhost does real work)
        for (Obstacle o : obstacles)
            o.update();

        // Update bonus items + check pickups
        for (BonusItem b : bonusItems) {
            b.update();
            if (b.isCollectedBy(player.getTileX(), player.getTileY())) {
                b.collect();
                if (b.getType() == BonusItem.Type.EXTRA_LIFE) {
                    player.addLife(); // grants +1 life (capped in Player)
                    SoundFX.extraLife();
                } else {
                    score.addBonus(1000); // instant score bonus
                    SoundFX.scoreBoost();
                }
            }
        }

        // Score tick
        score.tick();

        // Collision checks
        checkCollisions();

        // Did player reach the exit?
        if (player.getTileX() == level.getExitX() &&
                player.getTileY() == level.getExitY()) {
            lastLevelPoints = score.levelComplete(currentLevel);
            SoundFX.levelComplete();
            levelsCompletedThisRun++;
            // Update active profile progress
            if (activeProfile != null) {
                PlayerProfile.setHighestLevel(activeProfile.id,
                        Math.min(currentLevel + 1, DungeonLevel.LEVEL_COUNT - 1));
                PlayerProfile.incrementCompleted(activeProfile.id);
                PlayerProfile.setLevelBest(activeProfile.id, currentLevel, lastLevelPoints);
                PlayerProfile.updateHighScore(activeProfile.id, score.getScore());
                activeProfile = PlayerProfile.load(activeProfile.id);
            }
            state = State.LEVEL_COMPLETE;
            stateTimer = 90;
        }
    }

    private void updateDead() {
        stateTimer--;
        if (stateTimer <= 0) {
            if (player.getLives() <= 0) {
                if (activeProfile != null) {
                    PlayerProfile.updateHighScore(activeProfile.id, score.getScore());
                    activeProfile = PlayerProfile.load(activeProfile.id);
                }
                state = State.GAME_OVER;
            } else {
                // Respawn at level start
                player.respawn(
                        level.getPlayerStartX() * TILE + TILE / 2f,
                        level.getPlayerStartY() * TILE + TILE / 2f);
                pulses.clear();
                pulses.add(new LightPulse(player.getX(), player.getY(), 280, 3.5f, 0.007f, false));
                state = State.PLAYING;
            }
        }
    }

    private void updateLevelComplete() {
        stateTimer--;
        if (stateTimer <= 0) {
            currentLevel++;
            if (currentLevel >= DungeonLevel.LEVEL_COUNT) {
                state = State.WIN;
            } else {
                initLevel(currentLevel);
            }
        }
    }

    // Collision
    private void checkCollisions() {
        if (player.isInvincible())
            return;

        int px = player.getTileX();
        int py = player.getTileY();

        // Spike check (tile-based)
        if (level.getTile(px, py) == 2) {
            killPlayer();
            return;
        }

        // Ghost check (pixel distance)
        for (Obstacle o : obstacles) {
            if (o instanceof MovingGhost ghost) {
                double dx = player.getX() - ghost.getCenterX();
                double dy = player.getY() - ghost.getCenterY();
                if (dx * dx + dy * dy < (TILE * 0.72) * (TILE * 0.72)) {
                    killPlayer();
                    return;
                }
            }
        }
    }

    private void killPlayer() {
        player.loseLife();
        SoundFX.hit();
        shakeTimer = SHAKE_TICKS;
        // Death flash pulse
        pulses.add(new LightPulse(player.getX(), player.getY(), 320, 6f, 0.025f, true));
        state = State.DEAD;
        stateTimer = 60;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        switch (state) {
            case TITLE -> renderTitle(g2);
            case PLAYER_SELECT -> renderPlayerSelect(g2);
            case MENU -> renderMenu(g2);
            case HOW_TO_PLAY -> renderHowToPlay(g2);
            case HIGH_SCORES -> renderHighScores(g2);
            case WIN -> renderWin(g2);
            default -> {
                renderGame(g2);
                renderHUD(g2);
                if (state == State.DEAD)
                    renderDeadOverlay(g2);
                if (state == State.LEVEL_COMPLETE)
                    renderLevelCompleteOverlay(g2);
                if (state == State.GAME_OVER)
                    renderGameOverOverlay(g2);
                if (state == State.PAUSED)
                    renderPauseOverlay(g2);
            }
        }

        // Fade overlay (drawn on top of everything)
        if (fadeAlpha > 0f) {
            int a = Math.min(255, (int) (fadeAlpha * 255));
            g2.setColor(new Color(0, 0, 0, a));
            g2.fillRect(0, 0, PANEL_W, PANEL_H);
        }
    }

    // Two-pass game renderer
    private void renderGame(Graphics2D g2) {

        // PASS 1: Draw the world into worldBuffer
        Graphics2D wg = worldBuffer.createGraphics();
        wg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Background
        wg.setColor(BG_DARK);
        wg.fillRect(0, 0, GAME_W, GAME_H);

        // Floor tiles (walkable non-wall cells)
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                if (level.isTileWalkable(col, row)) {
                    int tx = col * TILE, ty = row * TILE;
                    wg.setColor(FLOOR_FILL);
                    wg.fillRect(tx, ty, TILE, TILE);
                    wg.setColor(FLOOR_LINE);
                    wg.drawRect(tx, ty, TILE - 1, TILE - 1);
                }
            }
        }

        // Exit portal
        drawExitPortal(wg);

        // Bonus items (rendered above floor, below obstacles)
        for (BonusItem b : bonusItems)
            b.render(wg);

        // All obstacles (Wall, Spike, MovingGhost) via polymorphic render()
        for (Obstacle o : obstacles)
            o.render(wg);

        // Player
        player.render(wg);

        wg.dispose();

        // PASS 2: Build darkness mask with sonar holes
        Graphics2D dg = darknessBuffer.createGraphics();

        // Fill with fully opaque black
        dg.setComposite(AlphaComposite.Src);
        dg.setColor(Color.BLACK);
        dg.fillRect(0, 0, GAME_W, GAME_H);

        // Switch to DstOut: drawn alpha punches holes in the black layer
        dg.setComposite(AlphaComposite.DstOut);

        // Permanent tiny glow around the player (so they're always barely visible)
        float[] pf = { 0f, 0.4f, 1f };
        Color[] pc = {
                new Color(255, 255, 255, 110),
                new Color(255, 255, 255, 40),
                new Color(255, 255, 255, 0)
        };
        try {
            RadialGradientPaint playerGlow = new RadialGradientPaint(
                    new Point2D.Float(player.getX(), player.getY()),
                    TILE * 0.9f, pf, pc);
            dg.setPaint(playerGlow);
            float gr = TILE * 0.9f;
            dg.fillOval((int) (player.getX() - gr), (int) (player.getY() - gr),
                    (int) (gr * 2), (int) (gr * 2));
        } catch (Exception ignored) {
        }

        // Sonar pulses cut their holes
        for (LightPulse pulse : pulses)
            pulse.renderToMask(dg);

        dg.dispose();

        // PASS 3: Composite onto the screen (with shake offset)
        g2.translate(shakeX, shakeY);
        g2.drawImage(worldBuffer, 0, 0, null);
        g2.drawImage(darknessBuffer, 0, 0, null);
        g2.translate(-shakeX, -shakeY);
    }

    // Exit portal rendering
    private void drawExitPortal(Graphics2D g) {
        float pulse = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 400.0));
        float pulse2 = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 250.0));
        int ex = level.getExitX() * TILE;
        int ey = level.getExitY() * TILE;
        int cx = ex + TILE / 2;
        int cy = ey + TILE / 2;

        // Layer 1: Large outer radial glow
        // (breathes)
        int glowR = (int) (TILE * 0.9 + TILE * 0.25 * pulse);
        try {
            float[] dist = { 0f, 0.4f, 1f };
            Color[] cols = {
                    new Color(0, 255, 140, (int) (70 + 50 * pulse)),
                    new Color(0, 200, 100, (int) (30 + 20 * pulse)),
                    new Color(0, 150, 80, 0)
            };
            RadialGradientPaint glow = new RadialGradientPaint(
                    new java.awt.geom.Point2D.Float(cx, cy), glowR, dist, cols);
            g.setPaint(glow);
            g.fillOval(cx - glowR, cy - glowR, glowR * 2, glowR * 2);
        } catch (Exception ignored) {
        }

        // Layer 2: Pulsing ring border
        int ringR = TILE / 2 - 4;
        g.setColor(new Color(0, 255, 150, (int) (100 + 80 * pulse2)));
        g.setStroke(new BasicStroke(2.5f + 1.5f * pulse));
        g.drawOval(cx - ringR, cy - ringR, ringR * 2, ringR * 2);
        g.setStroke(new BasicStroke(1f));

        // Layer 3: Portal disc (gradient fill)
        int discR = TILE / 2 - 8;
        try {
            float[] dist = { 0f, 0.6f, 1f };
            Color[] cols = {
                    new Color(180, 255, 220, 240),
                    new Color(0, 210, 120, 220),
                    new Color(0, 150, 80, 180)
            };
            RadialGradientPaint disc = new RadialGradientPaint(
                    new java.awt.geom.Point2D.Float(cx, cy), discR, dist, cols);
            g.setPaint(disc);
            g.fillOval(cx - discR, cy - discR, discR * 2, discR * 2);
        } catch (Exception ignored) {
            g.setColor(new Color(0, 200, 110, 220));
            g.fillOval(cx - discR, cy - discR, discR * 2, discR * 2);
        }

        // Layer 4: Bright core pulse
        int coreR = (int) (discR * 0.45 + discR * 0.12 * pulse);
        g.setColor(new Color(200, 255, 230, (int) (180 + 75 * pulse)));
        g.fillOval(cx - coreR, cy - coreR, coreR * 2, coreR * 2);

        // Layer 5: Orbiting sparkles
        double t = System.currentTimeMillis() / 800.0;
        for (int i = 0; i < 4; i++) {
            double angle = t + i * Math.PI / 2;
            int sr = ringR - 2;
            int sx = cx + (int) (sr * Math.cos(angle));
            int sy = cy + (int) (sr * Math.sin(angle));
            int sa = (int) (150 + 100 * Math.sin(t * 3 + i));
            g.setColor(new Color(200, 255, 220, Math.min(255, sa)));
            g.fillOval(sx - 2, sy - 2, 5, 5);
        }

        // Layer 6: Exit arrow symbol
        g.setColor(new Color(255, 255, 255, (int) (200 + 55 * pulse)));
        g.setFont(new Font("Monospaced", Font.BOLD, 16));
        FontMetrics fm = g.getFontMetrics();
        String sym = "\u2B06"; // upward arrow
        g.drawString(sym, cx - fm.stringWidth(sym) / 2, cy + 6);
    }

    // HUD
    private void renderHUD(Graphics2D g) {
        int hudY = GAME_H;

        // Background
        g.setColor(HUD_BG);
        g.fillRect(0, hudY, PANEL_W, HUD_H);
        g.setColor(HUD_BORDER);
        g.fillRect(0, hudY, PANEL_W, 2);

        // Lives
        g.setColor(ACCENT);
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        g.drawString("LIVES:", 18, hudY + 26);

        for (int i = 0; i < player.getLives(); i++) {
            drawMiniHeart(g, 85 + i * 32, hudY + 14);
        }

        // Level
        String lvlText = "LEVEL " + (currentLevel + 1) + " / " + DungeonLevel.LEVEL_COUNT;
        g.setColor(ACCENT);
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        int lw = g.getFontMetrics().stringWidth(lvlText);
        g.drawString(lvlText, PANEL_W / 2 - lw / 2, hudY + 26);

        // Sonar cooldown bar
        g.setColor(ACCENT_DIM);
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        g.drawString("SONAR:", PANEL_W - 210, hudY + 26);

        int barX = PANEL_W - 140, barY = hudY + 13, barW = 122, barH = 16;
        float frac = player.getSonarCooldownFraction();
        boolean ready = frac >= 1.0f;

        // Bar background
        g.setColor(new Color(22, 10, 38));
        g.fillRoundRect(barX, barY, barW, barH, 6, 6);
        g.setColor(ACCENT_DIM);
        g.drawRoundRect(barX, barY, barW, barH, 6, 6);

        // Fill
        if (ready) {
            g.setColor(GREEN_READY);
        } else {
            g.setColor(new Color(90, 40, 190));
        }
        int fillW = Math.max(0, (int) (barW * frac) - 2);
        g.fillRoundRect(barX + 1, barY + 1, fillW, barH - 2, 5, 5);

        // Ready label
        if (ready) {
            g.setColor(GREEN_READY);
            g.setFont(new Font("Monospaced", Font.BOLD, 11));
            g.drawString("READY!", barX + barW / 2 - 18, barY + 12);
        }

        // Controls hint + live score
        g.setColor(ACCENT_DIM);
        g.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g.drawString("ARROWS/WASD: Move    SPACE: Ping    P: Pause    R: Menu", 18, hudY + HUD_H - 10);
        String scoreStr = "SCORE: " + score.getScore();
        g.setColor(new Color(255, 220, 60));
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.drawString(scoreStr, PANEL_W - 18 - g.getFontMetrics().stringWidth(scoreStr), hudY + HUD_H - 10);
    }

    private void drawMiniHeart(Graphics2D g, int x, int y) {
        // Simple bat-wing "life" icon
        g.setColor(new Color(210, 130, 255));
        g.fillOval(x, y, 14, 11);
        g.setColor(new Color(180, 100, 240));
        int[] lx = { x, x - 8, x - 6, x + 3 };
        int[] ly = { y + 5, y + 2, y + 10, y + 10 };
        g.fillPolygon(lx, ly, 4);
        int[] rx = { x + 14, x + 22, x + 20, x + 11 };
        int[] ry = { y + 5, y + 2, y + 10, y + 10 };
        g.fillPolygon(rx, ry, 4);
    }

    // Overlays
    private void renderDeadOverlay(Graphics2D g) {
        // Translucent red wash
        g.setColor(new Color(180, 0, 0, 80));
        g.fillRect(0, 0, GAME_W, GAME_H);

        // "STRUCK!" text
        if ((blinkTimer / 8) % 2 == 0) {
            drawCentredText(g, "STRUCK!", GAME_W / 2, GAME_H / 2 - 10,
                    new Font("Monospaced", Font.BOLD, 48), new Color(255, 80, 80));
        }
    }

    private void renderLevelCompleteOverlay(Graphics2D g) {
        g.setColor(new Color(0, 180, 80, 90));
        g.fillRect(0, 0, GAME_W, GAME_H);

        drawCentredText(g, "LEVEL CLEAR!", GAME_W / 2, GAME_H / 2 - 30,
                new Font("Monospaced", Font.BOLD, 46), new Color(100, 255, 160));
        drawCentredText(g, "+ " + lastLevelPoints + " pts", GAME_W / 2, GAME_H / 2 + 10,
                new Font("Monospaced", Font.BOLD, 28), new Color(255, 230, 80));
        drawCentredText(g, "Descending deeper...", GAME_W / 2, GAME_H / 2 + 48,
                new Font("Monospaced", Font.PLAIN, 20), new Color(150, 255, 200));
    }

    private void renderGameOverOverlay(Graphics2D g) {
        // Dark vignette
        g.setColor(new Color(0, 0, 0, 180));
        g.fillRect(0, 0, PANEL_W, PANEL_H);

        drawCentredText(g, "THE DARK CONSUMES YOU", PANEL_W / 2, PANEL_H / 2 - 60,
                new Font("Monospaced", Font.BOLD, 36), new Color(220, 60, 60));
        drawCentredText(g, "GAME OVER", PANEL_W / 2, PANEL_H / 2,
                new Font("Monospaced", Font.BOLD, 54), new Color(255, 80, 80));
        drawCentredText(g, "Score: " + score.getScore(), PANEL_W / 2, PANEL_H / 2 + 52,
                new Font("Monospaced", Font.BOLD, 22), new Color(220, 170, 255));

        if ((blinkTimer / 25) % 2 == 0) {
            drawCentredText(g, "Press ENTER to continue", PANEL_W / 2, PANEL_H / 2 + 106,
                    new Font("Monospaced", Font.PLAIN, 16), new Color(200, 120, 255));
        }
    }

    // Pause overlay
    private void renderPauseOverlay(Graphics2D g) {
        // Dim the game
        g.setColor(new Color(0, 0, 0, 160));
        g.fillRect(0, 0, PANEL_W, PANEL_H);

        // Panel
        int pw = 340, ph = 260;
        int px = PANEL_W / 2 - pw / 2, py = PANEL_H / 2 - ph / 2;
        g.setColor(new Color(15, 8, 28, 230));
        g.fillRoundRect(px, py, pw, ph, 18, 18);
        g.setColor(new Color(120, 60, 200));
        g.drawRoundRect(px, py, pw, ph, 18, 18);

        drawCentredText(g, "PAUSED", PANEL_W / 2, py + 48,
                new Font("Monospaced", Font.BOLD, 32), new Color(200, 130, 255));

        String[] labels = { "RESUME  (P)", "RESTART", "MAIN MENU" };
        for (int i = 0; i < 3; i++) {
            int bw = 220, bh = 38;
            int bx = PANEL_W / 2 - bw / 2;
            int by = py + 80 + i * 52;
            pauseButtons[i] = new Rectangle(bx, by, bw, bh);

            boolean hover = (pauseHover == i);
            g.setColor(hover ? new Color(150, 80, 240) : new Color(40, 18, 70));
            g.fillRoundRect(bx, by, bw, bh, 10, 10);
            g.setColor(hover ? new Color(220, 170, 255) : new Color(120, 60, 200));
            g.drawRoundRect(bx, by, bw, bh, 10, 10);
            drawCentredText(g, labels[i], PANEL_W / 2, by + 26,
                    new Font("Monospaced", Font.BOLD, 15),
                    hover ? Color.WHITE : new Color(200, 130, 255));
        }
    }

    // Title / Main-menu screen
    private void renderTitle(Graphics2D g) {
        g.setColor(BG_DARK);
        g.fillRect(0, 0, PANEL_W, PANEL_H);

        // Aurora blobs
        float t = menuAnimTimer * 0.018f;
        drawAuroraBlob(g, (int) (PANEL_W * 0.22 + Math.sin(t) * 90), (int) (PANEL_H * 0.38 + Math.cos(t * 0.7) * 70),
                190, 80, 20, 180, 180);
        drawAuroraBlob(g, (int) (PANEL_W * 0.78 + Math.cos(t * 0.8) * 70),
                (int) (PANEL_H * 0.55 + Math.sin(t * 0.6) * 60), 160, 20, 80, 170, 160);
        drawAuroraBlob(g, (int) (PANEL_W * 0.5 + Math.sin(t * 1.2) * 60),
                (int) (PANEL_H * 0.15 + Math.cos(t * 0.9) * 50), 120, 50, 210, 145, 150);
        drawAuroraBlob(g, (int) (PANEL_W * 0.3 + Math.cos(t * 0.5) * 80),
                (int) (PANEL_H * 0.80 + Math.sin(t * 0.7) * 40), 90, 30, 150, 130, 140);

        // Scanlines
        g.setColor(new Color(0, 0, 0, 24));
        for (int y = 0; y < PANEL_H; y += 3)
            g.fillRect(0, y, PANEL_W, 1);

        drawStars(g);

        // LEFT COLUMN: BAT + TITLE
        int leftCX = PANEL_W / 4;

        // Sonar rings around bat
        float pulse = (float) (0.5 + 0.5 * Math.sin(menuAnimTimer * 0.045));
        for (int i = 4; i >= 0; i--) {
            float r = titlePulseR - i * 65;
            if (r < 4)
                continue;
            float alpha = Math.max(0f, 1f - r / 480f);
            g.setColor(new Color(160, 80, 255, (int) (55 * alpha)));
            g.setStroke(new BasicStroke(1.6f - i * 0.25f));
            g.drawOval(leftCX - (int) r, 185 - (int) r, (int) (r * 2), (int) (r * 2));
        }
        g.setStroke(new BasicStroke(1f));

        // Radial glow behind bat
        drawAuroraBlob(g, leftCX, 185, 140, 60, 255, (int) (60 + 40 * pulse), 110);

        drawTitleBat(g, leftCX, 185);

        // Title text with neon glow
        int titleY = 316;
        Font titleFont = new Font("Monospaced", Font.BOLD, 50);
        FontMetrics tfm = g.getFontMetrics(titleFont);
        int tW = tfm.stringWidth("ECHO-LOCATION");
        int titleX = leftCX - tW / 2;
        for (int d = 7; d >= 1; d--) {
            g.setColor(new Color(180, 70, 255, 8 + d * 5));
            g.setFont(titleFont);
            g.drawString("ECHO-LOCATION", titleX + d / 2, titleY + d / 2);
        }
        g.setFont(titleFont);
        g.setColor(new Color(220, 155, 255));
        g.drawString("ECHO-LOCATION", titleX, titleY);

        // Animated shimmer line under title
        float sh = (float) (0.5 + 0.5 * Math.sin(menuAnimTimer * 0.04));
        g.setColor(new Color((int) (120 + 80 * sh), 50, (int) (190 + 65 * sh)));
        g.fillRect(titleX, titleY + 7, tW, 2);

        drawCentredText(g, "The Dark Dungeon", leftCX, titleY + 32,
                new Font("Monospaced", Font.ITALIC, 16), new Color(140, 90, 210));


        // Animated bouncing dots
        for (int i = -2; i <= 2; i++) {
            float da = (float) (0.35 + 0.65 * Math.sin(menuAnimTimer * 0.08 + i * 0.9));
            int dotA = Math.max(0, Math.min(255, (int) (190 * da)));
            g.setColor(new Color(170, 85, 255, dotA));
            g.fillOval(leftCX + i * 20 - 3, titleY + 72, 7, 7);
        }

        // ANIMATED VERTICAL DIVIDER
        int divX = PANEL_W / 2;
        for (int y = 55; y < PANEL_H - 55; y += 4) {
            float da = (float) (0.25 + 0.75 * Math.sin(menuAnimTimer * 0.035 + y * 0.012));
            int divA = Math.max(0, Math.min(255, (int) (90 * da)));
            g.setColor(new Color(110, 50, 185, divA));
            g.fillRect(divX, y, 1, 3);
        }

        // RIGHT COLUMN: BUTTONS (dynamic based on profile count)
        int rightCX = divX + (PANEL_W - divX) / 2;
        int profileCount = PlayerProfile.getProfileCount();

        // Build visible button list: action IDs:
        // 0=NEW GAME, 1=RESUME GAME, 2=HIGH SCORES, 3=HOW TO PLAY, 4=SOUND, 5=QUIT
        List<Integer> visActions = new ArrayList<>();
        List<String> visLabels = new ArrayList<>();
        List<Color> visLC = new ArrayList<>();
        List<Color> visGC = new ArrayList<>();

        visActions.add(0);
        visLabels.add("\u25ba  NEW GAME");
        visLC.add(new Color(220, 170, 255));
        visGC.add(new Color(190, 85, 255));

        if (PlayerProfile.hasAnyProgress()) {
            visActions.add(1);
            visLabels.add("\u21bb  RESUME GAME");
            visLC.add(new Color(130, 255, 180));
            visGC.add(new Color(50, 220, 120));
        }
        if (profileCount >= 3) {
            visActions.add(2);
            visLabels.add("\u2605  HIGH SCORES");
            visLC.add(new Color(160, 120, 255));
            visGC.add(new Color(95, 145, 255));
        }
        visActions.add(3);
        visLabels.add("\u003f  HOW TO PLAY");
        visLC.add(new Color(160, 120, 255));
        visGC.add(new Color(255, 200, 55));

        visActions.add(4);
        visLabels.add(music.isEnabled() ? "\u266a  SOUND   ON" : "\u266a  SOUND   OFF");
        visLC.add(new Color(160, 120, 255));
        visGC.add(new Color(55, 230, 185));

        visActions.add(5);
        visLabels.add("\u2715  QUIT");
        visLC.add(new Color(185, 105, 115));
        visGC.add(new Color(255, 90, 115));

        titleButtonCount = visActions.size();
        int bw = (PANEL_W - divX) - 80, bh = 52, gap = 10;
        int btnStartY = PANEL_H / 2 - (titleButtonCount * (bh + gap)) / 2 + 8;

        drawCentredText(g, "M A I N   M E N U", rightCX, btnStartY - 22,
                new Font("Monospaced", Font.BOLD, 13), new Color(120, 65, 200));
        g.setColor(new Color(85, 38, 135));
        g.fillRect(rightCX - bw / 2, btnStartY - 10, bw, 1);

        for (int j = 0; j < titleButtons.length; j++)
            titleButtons[j] = null;

        for (int i = 0; i < titleButtonCount; i++) {
            int bx = rightCX - bw / 2;
            int by = btnStartY + i * (bh + gap);
            titleButtons[i] = new Rectangle(bx, by, bw, bh);
            titleButtonActions[i] = visActions.get(i);
            boolean hover = (titleHover == i);
            Color bc = visGC.get(i);

            if (hover)
                drawAuroraBlob(g, bx + bw / 2, by + bh / 2, bc.getRed(), bc.getGreen(), bc.getBlue(), 50, bw / 2 + 18);

            g.setColor(hover ? new Color(bc.getRed() / 5 + 8, bc.getGreen() / 5 + 4, bc.getBlue() / 5 + 14)
                    : new Color(13, 5, 26));
            g.fillRoundRect(bx, by, bw, bh, 14, 14);

            if (hover) {
                g.setColor(new Color(255, 255, 255, 18));
                g.fillRoundRect(bx + 2, by + 2, bw - 4, bh / 2 - 4, 12, 12);
            }

            float ba = hover ? 1f : 0.5f + 0.4f * (float) Math.sin(menuAnimTimer * 0.05 + i * 1.1);
            g.setColor(hover ? bc : new Color(bc.getRed() / 2, bc.getGreen() / 2, bc.getBlue() / 2, (int) (195 * ba)));
            g.setStroke(new BasicStroke(hover ? 2.2f : 1.5f));
            g.drawRoundRect(bx, by, bw, bh, 14, 14);
            g.setStroke(new BasicStroke(1f));

            g.setColor(new Color(bc.getRed(), bc.getGreen(), bc.getBlue(), hover ? 235 : 105));
            g.fillRoundRect(bx + 3, by + 8, 4, bh - 16, 4, 4);

            if (visActions.get(i) == 4) {
                g.setFont(new Font("Monospaced", Font.BOLD, 16));
                FontMetrics fm = g.getFontMetrics();
                String prefix = "\u266a  SOUND   ";
                String status = music.isEnabled() ? "ON" : "OFF";
                int tw2 = fm.stringWidth(prefix + status);
                g.setColor(hover ? Color.WHITE : visLC.get(i));
                g.drawString(prefix, bx + bw / 2 - tw2 / 2, by + bh / 2 + 6);
                g.setColor(music.isEnabled() ? new Color(75, 255, 145) : new Color(255, 90, 90));
                g.drawString(status, bx + bw / 2 - tw2 / 2 + fm.stringWidth(prefix), by + bh / 2 + 6);
            } else {
                drawCentredText(g, visLabels.get(i), bx + bw / 2, by + bh / 2 + 6,
                        new Font("Monospaced", Font.BOLD, 16), hover ? Color.WHITE : visLC.get(i));
            }
        }

        g.setColor(new Color(85, 38, 135));
        g.fillRect(rightCX - bw / 2, btnStartY + titleButtonCount * (bh + gap) + 5, bw, 1);
        drawCentredText(g, "Mouse \u2022 Click",
                rightCX, btnStartY + titleButtonCount * (bh + gap) + 20,
                new Font("Monospaced", Font.PLAIN, 11), new Color(65, 32, 100));
    }

    /** Draws a soft radial glow blob at (cx,cy) with given RGB and radius. */
    private void drawAuroraBlob(Graphics2D g, int cx, int cy, int r, int gr, int b, int alpha, int radius) {
        try {
            float[] fr = { 0f, 1f };
            Color[] cr = { new Color(r, gr, b, alpha), new Color(0, 0, 0, 0) };
            g.setPaint(new java.awt.RadialGradientPaint(cx, cy, radius, fr, cr));
            g.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);
        } catch (Exception ignored) {
        }
    }

    /** Draws a large bat logo centred at (cx, cy). */
    private void drawTitleBat(Graphics2D g, int cx, int cy) {
        // Sonar circle behind bat
        g.setColor(new Color(80, 35, 130, 40));
        g.fillOval(cx - 52, cy - 52, 104, 104);
        g.setColor(new Color(100, 50, 170, 80));
        g.drawOval(cx - 52, cy - 52, 104, 104);

        // Wings
        g.setColor(new Color(110, 60, 190));
        int[] lx = { cx - 10, cx - 55, cx - 44, cx - 8 };
        int[] ly = { cy - 2, cy - 22, cy + 20, cy + 14 };
        g.fillPolygon(lx, ly, 4);
        int[] rx = { cx + 10, cx + 55, cx + 44, cx + 8 };
        int[] ry = { cy - 2, cy - 22, cy + 20, cy + 14 };
        g.fillPolygon(rx, ry, 4);

        // Wing highlight
        g.setColor(new Color(160, 100, 240, 80));
        g.drawPolygon(lx, ly, 4);
        g.drawPolygon(rx, ry, 4);

        // Body
        g.setColor(new Color(155, 90, 240));
        g.fillOval(cx - 20, cy - 18, 40, 30);

        // Ears
        g.setColor(new Color(175, 110, 255));
        g.fillPolygon(new int[] { cx - 16, cx - 10, cx - 4 }, new int[] { cy - 18, cy - 38, cy - 18 }, 3);
        g.fillPolygon(new int[] { cx + 4, cx + 10, cx + 16 }, new int[] { cy - 18, cy - 38, cy - 18 }, 3);

        // Eyes
        g.setColor(new Color(255, 80, 80));
        g.fillOval(cx - 12, cy - 10, 8, 8);
        g.fillOval(cx + 4, cy - 10, 8, 8);
        g.setColor(new Color(255, 200, 200));
        g.fillOval(cx - 11, cy - 10, 4, 4);
        g.fillOval(cx + 5, cy - 10, 4, 4);
    }

    private void drawTitleRings(Graphics2D g) {
        float cx = PANEL_W / 2f;
        float cy = PANEL_H / 2f - 60;
        for (int i = 0; i < 5; i++) {
            float r = titlePulseR - i * 70;
            if (r < 2)
                continue;
            float alpha = Math.max(0f, 1f - r / 500f);
            g.setStroke(new BasicStroke(Math.max(0.3f, 1.5f - i * 0.2f)));
            int ra = Math.max(0, Math.min(255, (int) (55 * alpha)));
            g.setColor(new Color(140, 70, 220, ra));
            g.drawOval((int) (cx - r), (int) (cy - r), (int) (r * 2), (int) (r * 2));
        }
        g.setStroke(new BasicStroke(1f));
    }

    private void drawStars(Graphics2D g) {
        for (int i = 0; i < STAR_COUNT; i++) {
            starY[i] -= starSpd[i];
            if (starY[i] < 0) {
                starY[i] = PANEL_H;
                starX[i] = (float) (Math.random() * PANEL_W);
            }
            float tw = (float) (0.5 + 0.5 * Math.sin(menuAnimTimer * 0.08 + i * 0.45));
            int sa = Math.max(0, Math.min(255, (int) (starAlpha[i] * tw)));
            g.setColor(new Color(190, 160, 255, sa));
            int s = Math.max(1, (int) starSz[i]);
            g.fillOval((int) starX[i], (int) starY[i], s, s);
        }
    }

    // Win screen
    private void renderWin(Graphics2D g) {
        g.setColor(BG_DARK);
        g.fillRect(0, 0, PANEL_W, PANEL_H);

        drawStars(g);
        g.setColor(new Color(0, 0, 0, 18));
        for (int y = 0; y < PANEL_H; y += 3)
            g.fillRect(0, y, PANEL_W, 1);

        drawCentredText(g, "YOU ESCAPED!", PANEL_W / 2, PANEL_H / 2 - 80,
                new Font("Monospaced", Font.BOLD, 52), GREEN_READY);
        drawCentredText(g, "The bat soared into moonlight.", PANEL_W / 2, PANEL_H / 2 - 30,
                new Font("Monospaced", Font.PLAIN, 20), new Color(180, 255, 210));
        drawCentredText(g, "Final Score: " + score.getScore(), PANEL_W / 2, PANEL_H / 2 + 15,
                new Font("Monospaced", Font.BOLD, 26), new Color(255, 230, 80));
        int hs = activeProfile != null ? activeProfile.highScore : score.getHighScore();
        drawCentredText(g, "High Score:  " + hs, PANEL_W / 2, PANEL_H / 2 + 50,
                new Font("Monospaced", Font.BOLD, 20), new Color(200, 130, 255));

        if ((blinkTimer / 25) % 2 == 0) {
            drawCentredText(g, "Press ENTER to continue", PANEL_W / 2, PANEL_H / 2 + 105,
                    new Font("Monospaced", Font.BOLD, 16), new Color(200, 130, 255));
        }
    }

    // Input
    @Override
    public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode();

        // Ignore input during fade transitions
        if (fadingOut || fadingIn)
            return;

        // Universal: R = return to title & restart music
        if (k == KeyEvent.VK_R && state != State.TITLE && state != State.PLAYER_SELECT) {
            score.reset();
            currentLevel = 0;
            music.start();
            startFadeTo(State.TITLE);
            return;
        }

        // TITLE screen
        if (state == State.TITLE) {
            if (k == KeyEvent.VK_ENTER || k == KeyEvent.VK_SPACE) {
                if (PlayerProfile.getProfileCount() == 0) {
                    playerSelectNewMode = true;
                    newPlayerNameBuffer = new StringBuilder();
                } else {
                    playerSelectNewMode = false;
                }
                playerSelectScroll = 0;
                playerSelectSelected = -1;
                startFadeTo(State.PLAYER_SELECT);
            } else if (k == KeyEvent.VK_ESCAPE)
                System.exit(0);
            return;
        }

        // PLAYER_SELECT (name entry / resume)
        if (state == State.PLAYER_SELECT) {
            if (playerSelectNewMode) {
                // Typing a new player name
                if (k == KeyEvent.VK_ENTER) {
                    String name = newPlayerNameBuffer.toString().trim();
                    if (!name.isEmpty()) {
                        PlayerProfile.Profile p = PlayerProfile.createProfile(name);
                        if (p != null) {
                            activeProfile = p;
                            PlayerProfile.setActiveProfile(p.id);
                            PlayerProfile.touch(p.id);
                            // Sync ScoreManager with profile data
                            score.reset();
                            score.setHighestUnlockedLevel(p.highestLevel);
                            levelsCompletedThisRun = 0;
                            currentLevel = 0;
                            startFadeTo(State.MENU);
                        }
                    }
                } else if (k == KeyEvent.VK_BACK_SPACE) {
                    if (newPlayerNameBuffer.length() > 0)
                        newPlayerNameBuffer.deleteCharAt(newPlayerNameBuffer.length() - 1);
                } else if (k == KeyEvent.VK_ESCAPE) {
                    playerSelectNewMode = false;
                }
            } else {
                if (k == KeyEvent.VK_ESCAPE || k == KeyEvent.VK_BACK_SPACE) {
                    startFadeTo(State.TITLE);
                }
            }
            return;
        }

        // MENU (level select)
        if (state == State.MENU) {
            if (k == KeyEvent.VK_ESCAPE || k == KeyEvent.VK_BACK_SPACE) {
                startFadeTo(State.TITLE);
            } else if (k == KeyEvent.VK_ENTER || k == KeyEvent.VK_SPACE) {
                score.reset();
                currentLevel = 0;
                music.stop();
                initLevel(0);
            }
            return;
        }

        // HOW TO PLAY / HIGH SCORES
        if (state == State.HOW_TO_PLAY || state == State.HIGH_SCORES) {
            if (k == KeyEvent.VK_ESCAPE || k == KeyEvent.VK_ENTER
                    || k == KeyEvent.VK_BACK_SPACE)
                startFadeTo(State.TITLE);
            return;
        }

        // Pause toggle (P or ESC while playing)
        if (k == KeyEvent.VK_P || (k == KeyEvent.VK_ESCAPE && state == State.PLAYING)) {
            if (state == State.PLAYING) {
                preMenuState = state;
                state = State.PAUSED;
            } else if (state == State.PAUSED) {
                state = preMenuState;
            }
            return;
        }

        // PAUSED
        if (state == State.PAUSED) {
            if (k == KeyEvent.VK_ESCAPE)
                state = preMenuState; // resume
            return;
        }

        // GAME OVER / WIN
        if (state == State.GAME_OVER || state == State.WIN) {
            if (k == KeyEvent.VK_ENTER || k == KeyEvent.VK_ESCAPE) {
                score.reset();
                currentLevel = 0;
                music.start();
                startFadeTo(State.TITLE);
            }
            return;
        }

        if (state != State.PLAYING)
            return;

        // PLAYING movement & ping
        switch (k) {
            case KeyEvent.VK_LEFT, KeyEvent.VK_A -> tryMove(-1, 0);
            case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> tryMove(1, 0);
            case KeyEvent.VK_UP, KeyEvent.VK_W -> tryMove(0, -1);
            case KeyEvent.VK_DOWN, KeyEvent.VK_S -> tryMove(0, 1);
            case KeyEvent.VK_SPACE -> firePing();
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
    }

    @Override
    public void keyTyped(KeyEvent e) {
        if (state == State.PLAYER_SELECT && playerSelectNewMode) {
            char c = e.getKeyChar();
            if (newPlayerNameBuffer.length() < 12 && (Character.isLetterOrDigit(c) || c == ' ')) {
                newPlayerNameBuffer.append(c);
            }
        }
    }

    // Movement helpers
    private void tryMove(int dx, int dy) {
        int nx = player.getTileX() + dx;
        int ny = player.getTileY() + dy;
        if (level.isTileWalkable(nx, ny)) {
            player.moveTo(nx, ny);
        }
    }

    private void firePing() {
        if (!player.canPing())
            return;
        player.usePing();
        score.recordPing();
        SoundFX.ping();
        pulses.add(new LightPulse(
                player.getX(), player.getY(),
                380f, 4.2f, 0.007f, false));
    }

    // Utility
    private void drawCentredText(Graphics2D g, String text, int cx, int cy,
            Font font, Color colour) {
        g.setFont(font);
        g.setColor(colour);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, cx - fm.stringWidth(text) / 2, cy);
    }

    // Screen fade transition helper
    /** Begin a fade-to-black, then switch to the target state and fade in. */
    private void startFadeTo(State target) {
        if (fadingOut || fadingIn)
            return; // already transitioning
        fadingOut = true;
        fadeAlpha = 0f;
        fadeTargetState = target;
    }

    // Player Select / Resume screen
    private List<PlayerProfile.Profile> getDisplayProfiles() {
        List<PlayerProfile.Profile> all = PlayerProfile.loadAll();
        if (!playerSelectFilterProgress)
            return all;
        List<PlayerProfile.Profile> filtered = new ArrayList<>();
        for (PlayerProfile.Profile p : all) {
            if (p.highestLevel > 0 || p.levelsCompleted > 0 || p.highScore > 0 || p.totalScore > 0) {
                filtered.add(p);
            }
        }
        return filtered;
    }

    private void renderPlayerSelect(Graphics2D g) {
        g.setColor(BG_DARK);
        g.fillRect(0, 0, PANEL_W, PANEL_H);
        drawStars(g);

        // Scanlines
        g.setColor(new Color(0, 0, 0, 18));
        for (int y = 0; y < PANEL_H; y += 3)
            g.fillRect(0, y, PANEL_W, 1);

        // Aurora
        float t = menuAnimTimer * 0.018f;
        drawAuroraBlob(g, (int) (PANEL_W * 0.3 + Math.sin(t) * 60), (int) (PANEL_H * 0.3 + Math.cos(t * 0.7) * 40),
                140, 60, 220, 120, 160);
        drawAuroraBlob(g, (int) (PANEL_W * 0.7 + Math.cos(t * 0.6) * 50),
                (int) (PANEL_H * 0.6 + Math.sin(t * 0.5) * 50),
                100, 40, 180, 100, 140);

        // Title
        drawCentredText(g, "SELECT  PLAYER", PANEL_W / 2, 68,
                new Font("Monospaced", Font.BOLD, 34), new Color(200, 130, 255));
        g.setColor(new Color(80, 40, 120));
        g.fillRect(PANEL_W / 2 - 200, 76, 400, 1);
        drawCentredText(g, "Choose a profile to resume or create a new one",
                PANEL_W / 2, 98,
                new Font("Monospaced", Font.PLAIN, 12), ACCENT_DIM);

        List<PlayerProfile.Profile> profiles = getDisplayProfiles();

        // NEW PLAYER mode (typing)
        if (playerSelectNewMode) {
            int pw = 480, ph = 240;
            int px = PANEL_W / 2 - pw / 2, py = PANEL_H / 2 - ph / 2;
            g.setColor(new Color(15, 8, 28, 240));
            g.fillRoundRect(px, py, pw, ph, 18, 18);
            g.setColor(new Color(120, 60, 200));
            g.drawRoundRect(px, py, pw, ph, 18, 18);

            drawCentredText(g, "\u2605 NEW PLAYER \u2605", PANEL_W / 2, py + 45,
                    new Font("Monospaced", Font.BOLD, 24), GREEN_READY);
            drawCentredText(g, "ENTER YOUR NAME", PANEL_W / 2, py + 78,
                    new Font("Monospaced", Font.BOLD, 14), new Color(200, 130, 255));

            // Input box
            int ibw = 300, ibh = 44;
            int ibx = PANEL_W / 2 - ibw / 2, iby = py + 95;
            g.setColor(new Color(22, 10, 38));
            g.fillRoundRect(ibx, iby, ibw, ibh, 8, 8);
            g.setColor(new Color(120, 60, 200));
            g.drawRoundRect(ibx, iby, ibw, ibh, 8, 8);

            String display = newPlayerNameBuffer.toString();
            if ((blinkTimer / 20) % 2 == 0)
                display += "_";
            g.setFont(new Font("Monospaced", Font.BOLD, 24));
            g.setColor(Color.WHITE);
            g.drawString(display, ibx + 15, iby + ibh / 2 + 8);

            drawCentredText(g, "Max 12 characters", PANEL_W / 2, iby + ibh + 20,
                    new Font("Monospaced", Font.PLAIN, 11), ACCENT_DIM);
            drawCentredText(g, "ENTER to start  \u2022  ESC to cancel", PANEL_W / 2, py + ph - 25,
                    new Font("Monospaced", Font.PLAIN, 13), new Color(130, 80, 200));
            return;
        }

        // LAYOUT: Two columns
        int leftX = 60;
        int rightX = PANEL_W / 2 + 30;
        int topY = 120;

        // LEFT: Saved players list
        int cardW = PANEL_W / 2 - 90;
        int listY = topY;
        int listH = PANEL_H - listY - 75;
        int cardH = 62, cardGap = 8;
        int maxVisible = listH / (cardH + cardGap);

        // Clear list button hitboxes
        for (int j = 0; j < playerListButtons.length; j++)
            playerListButtons[j] = null;
        playerDeleteBtn = null;

        if (profiles.isEmpty()) {
            drawCentredText(g, "No saved players yet", leftX + cardW / 2, listY + 80,
                    new Font("Monospaced", Font.BOLD, 20), new Color(70, 35, 110));
            drawCentredText(g, "Go back and click NEW GAME", leftX + cardW / 2, listY + 115,
                    new Font("Monospaced", Font.PLAIN, 13), ACCENT_DIM);
            drawCentredText(g, "to create your first player!", leftX + cardW / 2, listY + 135,
                    new Font("Monospaced", Font.PLAIN, 13), ACCENT_DIM);
        } else {
            // Section label
            g.setColor(new Color(80, 40, 120));
            g.fillRect(leftX, listY - 8, cardW, 1);
            drawCentredText(g, "SAVED PLAYERS  (" + profiles.size() + ")", leftX + cardW / 2, listY + 10,
                    new Font("Monospaced", Font.BOLD, 12), ACCENT_DIM);
            drawCentredText(g, "Click a player to resume", leftX + cardW / 2, listY + 28,
                    new Font("Monospaced", Font.PLAIN, 11), new Color(60, 30, 95));

            int cardY = listY + 38;
            for (int i = playerSelectScroll; i < profiles.size() && i < playerSelectScroll + maxVisible; i++) {
                PlayerProfile.Profile p = profiles.get(i);
                int cy = cardY + (i - playerSelectScroll) * (cardH + cardGap);
                if (i < playerListButtons.length) {
                    playerListButtons[i] = new Rectangle(leftX, cy, cardW, cardH);
                }

                boolean hover = (playerSelectHover == i);
                boolean selected = (playerSelectSelected == i);
                boolean active = hover || selected;

                // Card background
                if (selected)
                    drawAuroraBlob(g, leftX + cardW / 2, cy + cardH / 2, 80, 255, 130, 25, cardW / 2);
                else if (hover)
                    drawAuroraBlob(g, leftX + cardW / 2, cy + cardH / 2, 170, 85, 255, 30, cardW / 2);
                g.setColor(selected ? new Color(15, 40, 25) : (hover ? new Color(40, 18, 65) : new Color(18, 8, 32)));
                g.fillRoundRect(leftX, cy, cardW, cardH, 10, 10);
                g.setColor(selected ? GREEN_READY : (hover ? ACCENT : new Color(70, 35, 110)));
                g.setStroke(new BasicStroke(selected ? 2f : 1f));
                g.drawRoundRect(leftX, cy, cardW, cardH, 10, 10);
                g.setStroke(new BasicStroke(1f));

                // Player name
                g.setFont(new Font("Monospaced", Font.BOLD, 15));
                g.setColor(active ? Color.WHITE : new Color(200, 140, 255));
                g.drawString(p.name, leftX + 14, cy + 22);

                // Progress info
                int highLvl = p.highestLevel + 1;
                g.setFont(new Font("Monospaced", Font.PLAIN, 11));
                g.setColor(active ? new Color(180, 220, 255) : new Color(100, 65, 150));
                g.drawString("Lvl " + highLvl + "/" + DungeonLevel.LEVEL_COUNT +
                        "  \u2022  Completed: " + p.levelsCompleted +
                        "  \u2022  Best: " + p.highScore, leftX + 14, cy + 42);

                // Resume arrow on selected (click again to resume)
                if (selected) {
                    g.setColor(GREEN_READY);
                    g.setFont(new Font("Monospaced", Font.BOLD, 18));
                    g.drawString("\u25BA", leftX + cardW - 28, cy + 35);
                }

                // Last played (right-aligned)
                if (p.lastPlayed > 0) {
                    long ago = System.currentTimeMillis() - p.lastPlayed;
                    String timeStr;
                    if (ago < 60_000)
                        timeStr = "just now";
                    else if (ago < 3_600_000)
                        timeStr = (ago / 60_000) + "m ago";
                    else if (ago < 86_400_000)
                        timeStr = (ago / 3_600_000) + "h ago";
                    else
                        timeStr = (ago / 86_400_000) + "d ago";
                    g.setFont(new Font("Monospaced", Font.PLAIN, 10));
                    g.setColor(new Color(80, 50, 120));
                    int tw = g.getFontMetrics().stringWidth(timeStr);
                    g.drawString(timeStr, leftX + cardW - tw - 10, cy + 15);
                }
            }

            // Scroll indicators
            if (playerSelectScroll > 0) {
                drawCentredText(g, "\u25B2 more above", leftX + cardW / 2, listY + 12,
                        new Font("Monospaced", Font.PLAIN, 10), ACCENT_DIM);
            }
            if (playerSelectScroll + maxVisible < profiles.size()) {
                drawCentredText(g, "\u25BC more below", leftX + cardW / 2, PANEL_H - 80,
                        new Font("Monospaced", Font.PLAIN, 10), ACCENT_DIM);
            }
        }

        // RIGHT: Player info panel (only shown on hover)
        int rpw = PANEL_W / 2 - 90, rph = PANEL_H - topY - 75;
        g.setColor(new Color(15, 8, 28, 200));
        g.fillRoundRect(rightX, topY, rpw, rph, 14, 14);
        g.setColor(new Color(70, 35, 110));
        g.drawRoundRect(rightX, topY, rpw, rph, 14, 14);

        if (playerSelectSelected >= 0 && playerSelectSelected < profiles.size()) {
            PlayerProfile.Profile hoveredP = profiles.get(playerSelectSelected);

            int rcx = rightX + rpw / 2;
            int rStartY = topY + 35;

            drawCentredText(g, "PLAYER INFO", rcx, rStartY,
                    new Font("Monospaced", Font.BOLD, 13), ACCENT_DIM);
            g.setColor(new Color(70, 35, 110));
            g.fillRect(rcx - rpw / 3, rStartY + 6, rpw * 2 / 3, 1);

            drawCentredText(g, hoveredP.name, rcx, rStartY + 40,
                    new Font("Monospaced", Font.BOLD, 28), new Color(220, 155, 255));

            // Stats
            int sy = rStartY + 75;
            int lineH = 34;

            String[][] stats = {
                    { "Levels Unlocked",
                            Math.min(hoveredP.highestLevel + 1, DungeonLevel.LEVEL_COUNT) + " / "
                                    + DungeonLevel.LEVEL_COUNT },
                    { "Levels Completed", String.valueOf(hoveredP.levelsCompleted) },
                    { "High Score", String.valueOf(hoveredP.highScore) },
                    { "Total Score", String.valueOf(hoveredP.totalScore) },
            };

            for (String[] stat : stats) {
                g.setFont(new Font("Monospaced", Font.BOLD, 13));
                g.setColor(new Color(150, 100, 210));
                g.drawString(stat[0], rightX + 25, sy);
                g.setFont(new Font("Monospaced", Font.BOLD, 14));
                g.setColor(new Color(255, 220, 60));
                int sw = g.getFontMetrics().stringWidth(stat[1]);
                g.drawString(stat[1], rightX + rpw - 25 - sw, sy);
                g.setColor(new Color(40, 20, 60));
                g.fillRect(rightX + 20, sy + 8, rpw - 40, 1);
                sy += lineH;
            }

            // Progress bar
            sy += 10;
            drawCentredText(g, "PROGRESS", rcx, sy,
                    new Font("Monospaced", Font.BOLD, 12), ACCENT_DIM);
            sy += 14;
            int pbarW = rpw - 60, pbarH = 18;
            int pbarX = rightX + 30, pbarY = sy;
            float progress = (float) (hoveredP.highestLevel + 1) / DungeonLevel.LEVEL_COUNT;
            if (progress > 1f)
                progress = 1f;

            g.setColor(new Color(22, 10, 38));
            g.fillRoundRect(pbarX, pbarY, pbarW, pbarH, 8, 8);
            g.setColor(new Color(60, 30, 100));
            g.drawRoundRect(pbarX, pbarY, pbarW, pbarH, 8, 8);

            int fillW = (int) (pbarW * progress);
            if (fillW > 2) {
                Color barCol = progress >= 1f ? GREEN_READY : ACCENT;
                g.setColor(barCol);
                g.fillRoundRect(pbarX + 1, pbarY + 1, fillW - 2, pbarH - 2, 6, 6);
            }
            drawCentredText(g, (int) (progress * 100) + "%", rcx, pbarY + 14,
                    new Font("Monospaced", Font.BOLD, 11),
                    progress >= 1f ? GREEN_READY : new Color(200, 160, 255));

            // Delete button at bottom of right panel
            int dbw = 160, dbh = 36;
            int dbx = rcx - dbw / 2, dby = topY + rph - dbh - 15;
            playerDeleteBtn = new Rectangle(dbx, dby, dbw, dbh);

            boolean dh = playerDeleteHover;
            g.setColor(dh ? new Color(60, 12, 12) : new Color(25, 8, 15));
            g.fillRoundRect(dbx, dby, dbw, dbh, 8, 8);
            g.setColor(dh ? new Color(255, 90, 90) : new Color(120, 50, 60));
            g.drawRoundRect(dbx, dby, dbw, dbh, 8, 8);
            drawCentredText(g, "\u2715 Delete Player", rcx, dby + 24,
                    new Font("Monospaced", Font.BOLD, 13),
                    dh ? new Color(255, 120, 120) : new Color(150, 65, 75));

        } else {
            // Empty state
            int rcx = rightX + rpw / 2;
            drawCentredText(g, "PLAYER INFO", rcx, topY + rph / 2 - 40,
                    new Font("Monospaced", Font.BOLD, 20), new Color(50, 25, 80));
            drawCentredText(g, "Click a player to", rcx, topY + rph / 2,
                    new Font("Monospaced", Font.PLAIN, 13), ACCENT_DIM);
            drawCentredText(g, "see their stats", rcx, topY + rph / 2 + 22,
                    new Font("Monospaced", Font.PLAIN, 13), ACCENT_DIM);
            drawCentredText(g, "Click again to resume", rcx, topY + rph / 2 + 48,
                    new Font("Monospaced", Font.PLAIN, 12), new Color(80, 255, 130, 120));
        }

        // Bottom buttons row: Back + Create New
        int bbw = 200, bbh = 40, btnGap = 20;
        int totalBtnW = bbw * 2 + btnGap;
        int btnRowX = PANEL_W / 2 - totalBtnW / 2;
        int bby = PANEL_H - 60;

        // Back button
        int bbx = btnRowX;
        playerSelectBackBtn = new Rectangle(bbx, bby, bbw, bbh);
        boolean bhover = playerSelectBackHover;
        g.setColor(bhover ? new Color(50, 22, 88) : new Color(18, 8, 32));
        g.fillRoundRect(bbx, bby, bbw, bbh, 10, 10);
        g.setColor(bhover ? new Color(150, 80, 240) : new Color(70, 35, 110));
        g.drawRoundRect(bbx, bby, bbw, bbh, 10, 10);
        drawCentredText(g, "\u2190  Back to Title", bbx + bbw / 2, bby + 26,
                new Font("Monospaced", Font.BOLD, 14),
                bhover ? Color.WHITE : new Color(160, 100, 240));

        // Create New Player button
        int nbx = btnRowX + bbw + btnGap;
        playerSelectNewBtn = new Rectangle(nbx, bby, bbw, bbh);
        boolean nhover = playerSelectNewHover;
        g.setColor(nhover ? new Color(22, 50, 38) : new Color(10, 28, 20));
        g.fillRoundRect(nbx, bby, bbw, bbh, 10, 10);
        g.setColor(nhover ? new Color(80, 240, 150) : new Color(35, 110, 70));
        g.drawRoundRect(nbx, bby, bbw, bbh, 10, 10);
        drawCentredText(g, "\u271A  New Player", nbx + bbw / 2, bby + 26,
                new Font("Monospaced", Font.BOLD, 14),
                nhover ? Color.WHITE : new Color(100, 200, 140));
    }

    // Level preview thumbnail builder
    private void buildLevelPreviews() {
        if (levelPreviewsBuilt)
            return;
        for (int i = 0; i < DungeonLevel.LEVEL_COUNT; i++) {
            DungeonLevel lv = DungeonLevel.createLevel(i);
            int[][] grid = lv.getGrid();
            int tw = 5, th = 5; // pixels per tile in thumbnail
            int imgW = COLS * tw, imgH = ROWS * th;
            BufferedImage img = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D tg = img.createGraphics();

            // Background
            tg.setColor(new Color(12, 6, 22));
            tg.fillRect(0, 0, imgW, imgH);

            for (int row = 0; row < ROWS; row++) {
                for (int col = 0; col < COLS; col++) {
                    int tile = grid[row][col];
                    int px = col * tw, py = row * th;
                    switch (tile) {
                        case 1 -> { // Wall
                            tg.setColor(new Color(70, 35, 110));
                            tg.fillRect(px, py, tw, th);
                        }
                        case 2 -> { // Spike
                            tg.setColor(new Color(180, 60, 60, 180));
                            tg.fillRect(px, py, tw, th);
                        }
                        case 4 -> { // Player start
                            tg.setColor(new Color(80, 200, 255));
                            tg.fillRect(px, py, tw, th);
                        }
                        case 5 -> { // Exit
                            tg.setColor(new Color(80, 255, 130));
                            tg.fillRect(px, py, tw, th);
                        }
                        default -> { // Floor
                            tg.setColor(new Color(28, 14, 42));
                            tg.fillRect(px, py, tw, th);
                        }
                    }
                }
            }

            // Draw ghost start positions as purple dots
            for (Obstacle o : lv.getAllObstacles()) {
                if (o instanceof MovingGhost ghost) {
                    tg.setColor(new Color(210, 130, 255, 200));
                    tg.fillOval(o.getTileX() * tw, o.getTileY() * th, tw + 1, th + 1);
                }
            }

            tg.dispose();
            levelPreviews[i] = img;
        }
        levelPreviewsBuilt = true;
    }

    /** Draw a mini-map preview at the given screen position. */
    private void drawLevelPreview(Graphics2D g, int lvlIndex, int cx, int cy) {
        if (lvlIndex < 0 || lvlIndex >= DungeonLevel.LEVEL_COUNT)
            return;
        BufferedImage img = levelPreviews[lvlIndex];
        if (img == null)
            return;

        int pw = img.getWidth() + 8, ph = img.getHeight() + 8;
        int px = cx - pw / 2, py = cy - ph / 2;

        // Shadow + panel
        g.setColor(new Color(0, 0, 0, 150));
        g.fillRoundRect(px + 3, py + 3, pw, ph, 8, 8);
        g.setColor(new Color(18, 8, 32, 240));
        g.fillRoundRect(px, py, pw, ph, 8, 8);
        g.setColor(new Color(120, 60, 200));
        g.drawRoundRect(px, py, pw, ph, 8, 8);

        g.drawImage(img, px + 4, py + 4, null);
    }

    // Level-select menu (with lock system)
    private void renderMenu(Graphics2D g) {
        buildLevelPreviews(); // lazy-init thumbnails

        g.setColor(BG_DARK);
        g.fillRect(0, 0, PANEL_W, PANEL_H);

        // Subtle background stars (no orange sonar rings)
        drawStars(g);

        // Scanlines
        g.setColor(new Color(0, 0, 0, 18));
        for (int y = 0; y < PANEL_H; y += 3)
            g.fillRect(0, y, PANEL_W, 1);

        drawCentredText(g, "SELECT LEVEL", PANEL_W / 2, 70,
                new Font("Monospaced", Font.BOLD, 34), new Color(200, 130, 255));
        if (activeProfile != null) {
            drawCentredText(g, "Playing as: " + activeProfile.name, PANEL_W / 2, 98,
                    new Font("Monospaced", Font.BOLD, 14), new Color(80, 255, 130));
        }
        int hs = activeProfile != null ? activeProfile.highScore : score.getHighScore();
        drawCentredText(g, "High Score: " + hs, PANEL_W / 2, 118,
                new Font("Monospaced", Font.PLAIN, 13), ACCENT_DIM);

        int highest = score.getHighestUnlockedLevel(); // index of highest unlocked level

        int cols = 3;
        int bw = 240, bh = 80;
        int gapX = 24, gapY = 20;
        int totalW = cols * bw + (cols - 1) * gapX;
        int rows = (DungeonLevel.LEVEL_COUNT + cols - 1) / cols;
        int totalH = rows * bh + (rows - 1) * gapY;
        int startX = PANEL_W / 2 - totalW / 2;
        int startY = PANEL_H / 2 - totalH / 2 - 20; // vertically centred (nudged up slightly for buttons below)

        Color[] borderUnlocked = {
                new Color(80, 255, 130), new Color(80, 255, 130),
                new Color(255, 220, 60), new Color(255, 140, 40),
                new Color(255, 70, 70), new Color(220, 40, 200)
        };

        for (int i = 0; i < DungeonLevel.LEVEL_COUNT; i++) {
            int col = i % cols;
            int row = i / cols;
            int bx = startX + col * (bw + gapX);
            int by = startY + row * (bh + gapY);
            menuButtons[i] = new Rectangle(bx, by, bw, bh);

            boolean unlocked = (i <= highest);
            boolean hover = (menuHover == i) && unlocked;
            Color border = unlocked ? borderUnlocked[i] : new Color(55, 28, 88);

            if (hover) {
                g.setColor(new Color(border.getRed(), border.getGreen(), border.getBlue(), 55));
                g.fillRoundRect(bx - 3, by - 3, bw + 6, bh + 6, 14, 14);
            }

            g.setColor(unlocked
                    ? (hover ? new Color(45, 20, 78) : new Color(20, 8, 38))
                    : new Color(14, 6, 26));
            g.fillRoundRect(bx, by, bw, bh, 12, 12);
            g.setColor(hover ? border
                    : (unlocked
                            ? new Color(border.getRed() / 2, border.getGreen() / 2, border.getBlue() / 2)
                            : new Color(45, 22, 68)));
            g.drawRoundRect(bx, by, bw, bh, 12, 12);

            if (unlocked) {
                drawCentredText(g, "LEVEL " + (i + 1), bx + bw / 2, by + 24,
                        new Font("Monospaced", Font.BOLD, 18),
                        hover ? Color.WHITE : new Color(200, 130, 255));
                drawCentredText(g, new String[] { "EASY", "EASY", "MEDIUM", "HARD", "VERY HARD", "EXTREME" }[i],
                        bx + bw / 2, by + 44,
                        new Font("Monospaced", Font.BOLD, 11), border);
                // Per-level best score
                int best = activeProfile != null ? PlayerProfile.getLevelBest(activeProfile.id, i)
                        : score.getLevelBestScore(i);
                String bestStr = best > 0 ? "Best: " + best : "Not completed";
                drawCentredText(g, bestStr, bx + bw / 2, by + 64,
                        new Font("Monospaced", Font.PLAIN, 11),
                        best > 0 ? new Color(255, 220, 60, 180) : new Color(80, 45, 120));
            } else {
                // Lock icon (text-based)
                drawCentredText(g, "\uD83D\uDD12  LEVEL " + (i + 1), bx + bw / 2, by + 30,
                        new Font("Monospaced", Font.BOLD, 16), new Color(70, 35, 100));
                drawCentredText(g, "Complete Level " + i + " to unlock",
                        bx + bw / 2, by + 55,
                        new Font("Monospaced", Font.PLAIN, 10), new Color(60, 30, 90));
            }
        }

        // Level preview thumbnail (shown on hover)
        if (menuHover >= 0 && menuHover < DungeonLevel.LEVEL_COUNT) {
            // Draw preview centred below the button grid
            int previewCY = startY + totalH + 52;
            drawLevelPreview(g, menuHover, PANEL_W / 2, previewCY);
        }

        // Bottom buttons row: Back + Reset
        int bbw = 200, bbh = 40, btnGap = 20;
        int totalBtnW = bbw * 2 + btnGap;
        int btnRowX = PANEL_W / 2 - totalBtnW / 2;
        int bby = PANEL_H - 65;

        // Back button
        int bbx = btnRowX;
        menuBackButton = new Rectangle(bbx, bby, bbw, bbh);

        boolean bhover = menuBackHover;
        g.setColor(bhover ? new Color(50, 22, 88) : new Color(18, 8, 32));
        g.fillRoundRect(bbx, bby, bbw, bbh, 10, 10);
        g.setColor(bhover ? new Color(150, 80, 240) : new Color(70, 35, 110));
        g.drawRoundRect(bbx, bby, bbw, bbh, 10, 10);
        drawCentredText(g, "\u2190  Main Menu", bbx + bbw / 2, bby + 26,
                new Font("Monospaced", Font.BOLD, 14),
                bhover ? Color.WHITE : new Color(160, 100, 240));

        // Reset Progress button
        int rbx = btnRowX + bbw + btnGap;
        menuResetButton = new Rectangle(rbx, bby, bbw, bbh);

        boolean rhover = menuResetHover;
        g.setColor(rhover ? new Color(80, 18, 18) : new Color(28, 8, 12));
        g.fillRoundRect(rbx, bby, bbw, bbh, 10, 10);
        g.setColor(rhover ? new Color(255, 90, 90) : new Color(110, 35, 45));
        g.drawRoundRect(rbx, bby, bbw, bbh, 10, 10);
        drawCentredText(g, "\u21BA  Reset Progress", rbx + bbw / 2, bby + 26,
                new Font("Monospaced", Font.BOLD, 14),
                rhover ? new Color(255, 130, 130) : new Color(180, 70, 70));

        drawCentredText(g, "ESC / Backspace also goes back",
                PANEL_W / 2, PANEL_H - 12,
                new Font("Monospaced", Font.PLAIN, 11), new Color(50, 25, 80));
    }

    // How to Play screen
    private void renderHowToPlay(Graphics2D g) {
        g.setColor(BG_DARK);
        g.fillRect(0, 0, PANEL_W, PANEL_H);
        drawStars(g);
        g.setColor(new Color(0, 0, 0, 18));
        for (int y = 0; y < PANEL_H; y += 3)
            g.fillRect(0, y, PANEL_W, 1);

        drawCentredText(g, "HOW TO PLAY", PANEL_W / 2, 90,
                new Font("Monospaced", Font.BOLD, 36), new Color(200, 130, 255));
        g.setColor(new Color(80, 40, 120));
        g.fillRect(PANEL_W / 2 - 220, 98, 440, 1);

        String[][] lines = {
                { "You are a BAT in a pitch-black dungeon.", "" },
                { "SPACE", "Fire a Sonar Ping - reveals surroundings" },
                { "W,A,S,D / ARROWS", "Move the Player" },
                { "GHOSTS", "Avoid them! Red eyes track you" },
                { "SPIKES", "Static hazards, do not touch" },
                { "EXIT PORTAL", "The green glowing circle - reach it to advance" },
                { "HEARTS / STARS", "Extra lives and score boosts" },
                { "SONAR BAR", "Recharges over ~1.5 s; green = READY" },
                { "SCORE", "+500 per level, +time bonus, -20 per extra ping" },
        };

        int y = 145;
        for (String[] row : lines) {
            if (row[1].isEmpty()) {
                drawCentredText(g, row[0], PANEL_W / 2, y,
                        new Font("Monospaced", Font.ITALIC, 14), new Color(160, 100, 240));
                y += 26;
            } else {
                g.setFont(new Font("Monospaced", Font.BOLD, 14));
                g.setColor(new Color(220, 170, 255));
                g.drawString(row[0], PANEL_W / 2 - 210, y);
                g.setFont(new Font("Monospaced", Font.PLAIN, 13));
                g.setColor(new Color(150, 100, 210));
                g.drawString(row[1], PANEL_W / 2 - 20, y);
                y += 38;
            }
        }

        if ((blinkTimer / 22) % 2 == 0) {
            drawCentredText(g, "ESC or ENTER to go back", PANEL_W / 2, PANEL_H - 25,
                    new Font("Monospaced", Font.BOLD, 14), GREEN_READY);
        }
    }

    // High Scores screen
    private void renderHighScores(Graphics2D g) {
        g.setColor(BG_DARK);
        g.fillRect(0, 0, PANEL_W, PANEL_H);
        drawStars(g);
        g.setColor(new Color(0, 0, 0, 18));
        for (int y = 0; y < PANEL_H; y += 3)
            g.fillRect(0, y, PANEL_W, 1);

        drawCentredText(g, "HIGH SCORES", PANEL_W / 2, 80,
                new Font("Monospaced", Font.BOLD, 36), new Color(200, 130, 255));
        g.setColor(new Color(80, 40, 120));
        g.fillRect(PANEL_W / 2 - 200, 88, 400, 1);

        // Pull rankings from player profiles, sorted by high score
        List<PlayerProfile.Profile> allProfiles = PlayerProfile.loadAll();
        allProfiles.sort((a, b) -> Integer.compare(b.highScore, a.highScore));

        if (allProfiles.size() < 3) {
            drawCentredText(g, "Need 3+ players!", PANEL_W / 2, PANEL_H / 2 - 30,
                    new Font("Monospaced", Font.BOLD, 28), new Color(80, 40, 120));
            drawCentredText(g, "Create at least 3 player profiles",
                    PANEL_W / 2, PANEL_H / 2 + 10,
                    new Font("Monospaced", Font.PLAIN, 14), ACCENT_DIM);
            drawCentredText(g, "to unlock high scores",
                    PANEL_W / 2, PANEL_H / 2 + 35,
                    new Font("Monospaced", Font.PLAIN, 14), ACCENT_DIM);
        } else {
            // Table header
            int tableX = PANEL_W / 2 - 220;
            int tableY = 115;
            int rowH = 42;

            g.setFont(new Font("Monospaced", Font.BOLD, 13));
            g.setColor(ACCENT_DIM);
            g.drawString("RANK", tableX, tableY);
            g.drawString("NAME", tableX + 75, tableY);
            g.drawString("LEVELS", tableX + 260, tableY);
            g.drawString("SCORE", tableX + 370, tableY);

            g.setColor(new Color(60, 30, 100));
            g.fillRect(tableX, tableY + 5, 440, 1);

            // Table rows
            for (int i = 0; i < allProfiles.size() && i < 10; i++) {
                PlayerProfile.Profile p = allProfiles.get(i);
                int ry = tableY + 28 + i * rowH;

                // Highlight top 3
                Color rankColor;
                if (i == 0)
                    rankColor = new Color(255, 220, 60); // Gold
                else if (i == 1)
                    rankColor = new Color(200, 200, 220); // Silver
                else if (i == 2)
                    rankColor = new Color(210, 140, 80); // Bronze
                else
                    rankColor = new Color(150, 100, 210);

                // Row highlight for top 3
                if (i < 3) {
                    g.setColor(new Color(rankColor.getRed(), rankColor.getGreen(), rankColor.getBlue(), 12));
                    g.fillRoundRect(tableX - 10, ry - 14, 460, rowH - 4, 6, 6);
                }

                // Rank
                g.setFont(new Font("Monospaced", Font.BOLD, 16));
                g.setColor(rankColor);
                g.drawString(String.format("#%d", i + 1), tableX, ry);

                // Name
                g.setFont(new Font("Monospaced", Font.BOLD, 15));
                g.setColor(i < 3 ? rankColor : new Color(200, 160, 255));
                g.drawString(p.name, tableX + 75, ry);

                // Levels completed
                g.setFont(new Font("Monospaced", Font.PLAIN, 13));
                g.setColor(new Color(130, 90, 180));
                g.drawString(p.levelsCompleted + " done", tableX + 260, ry);

                // High Score
                g.setFont(new Font("Monospaced", Font.BOLD, 16));
                g.setColor(i == 0 ? new Color(255, 220, 60) : new Color(220, 180, 255));
                String scoreStr = String.valueOf(p.highScore);
                int sw = g.getFontMetrics().stringWidth(scoreStr);
                g.drawString(scoreStr, tableX + 440 - sw, ry);

                // Subtle separator
                g.setColor(new Color(40, 20, 65));
                g.fillRect(tableX, ry + 12, 440, 1);
            }
        }

        if ((blinkTimer / 22) % 2 == 0) {
            drawCentredText(g, "ESC or ENTER to go back", PANEL_W / 2, PANEL_H - 25,
                    new Font("Monospaced", Font.BOLD, 14), GREEN_READY);
        }
    }

    // Mouse handling
    private void handleMouseMove(int mx, int my) {
        titleHover = -1;
        menuHover = -1;
        pauseHover = -1;
        menuBackHover = false;
        menuResetHover = false;
        playerSelectNewHover = false;
        playerSelectBackHover = false;
        playerSelectHover = -1;
        playerDeleteHover = false;
        if (state == State.TITLE) {
            for (int i = 0; i < titleButtonCount; i++) {
                if (titleButtons[i] != null && titleButtons[i].contains(mx, my)) {
                    titleHover = i;
                    break;
                }
            }
        } else if (state == State.PLAYER_SELECT) {
            if (!playerSelectNewMode) {
                if (playerSelectBackBtn != null && playerSelectBackBtn.contains(mx, my)) {
                    playerSelectBackHover = true;
                } else if (playerSelectNewBtn != null && playerSelectNewBtn.contains(mx, my)) {
                    playerSelectNewHover = true;
                } else if (playerDeleteBtn != null && playerDeleteBtn.contains(mx, my)) {
                    playerDeleteHover = true;
                } else {
                    List<PlayerProfile.Profile> profiles = getDisplayProfiles();
                    for (int i = 0; i < profiles.size() && i < playerListButtons.length; i++) {
                        if (playerListButtons[i] != null && playerListButtons[i].contains(mx, my)) {
                            playerSelectHover = i;
                            break;
                        }
                    }
                }
            }
        } else if (state == State.MENU) {
            // Back button
            if (menuBackButton != null && menuBackButton.contains(mx, my)) {
                menuBackHover = true;
            } else if (menuResetButton != null && menuResetButton.contains(mx, my)) {
                menuResetHover = true;
            } else {
                for (int i = 0; i < menuButtons.length; i++) {
                    if (menuButtons[i] != null && menuButtons[i].contains(mx, my)
                            && i <= score.getHighestUnlockedLevel()) {
                        menuHover = i;
                        break;
                    }
                }
            }
        } else if (state == State.PAUSED) {
            for (int i = 0; i < pauseButtons.length; i++) {
                if (pauseButtons[i] != null && pauseButtons[i].contains(mx, my)) {
                    pauseHover = i;
                    break;
                }
            }
        }
    }

    private void handleMousePress(int mx, int my) {
        if (fadingOut || fadingIn)
            return; // ignore during transitions

        if (state == State.TITLE) {
            for (int i = 0; i < titleButtonCount; i++) {
                if (titleButtons[i] != null && titleButtons[i].contains(mx, my)) {
                    int action = titleButtonActions[i];
                    switch (action) {
                        case 0 -> {
                            // NEW GAME: go to name entry or player list
                            if (PlayerProfile.getProfileCount() == 0) {
                                playerSelectNewMode = true;
                                newPlayerNameBuffer = new StringBuilder();
                            } else {
                                playerSelectNewMode = false;
                            }
                            playerSelectFilterProgress = false;
                            playerSelectScroll = 0;
                            playerSelectSelected = -1;
                            startFadeTo(State.PLAYER_SELECT);
                        }
                        case 1 -> {
                            // RESUME GAME: go to player list (filtered by progress)
                            playerSelectNewMode = false;
                            playerSelectFilterProgress = true;
                            newPlayerNameBuffer = new StringBuilder();
                            playerSelectScroll = 0;
                            playerSelectSelected = -1;
                            startFadeTo(State.PLAYER_SELECT);
                        }
                        case 2 -> startFadeTo(State.HIGH_SCORES);
                        case 3 -> startFadeTo(State.HOW_TO_PLAY);
                        case 4 -> music.toggle();
                        case 5 -> System.exit(0);
                    }
                    titleHover = -1;
                    return;
                }
            }
        } else if (state == State.PLAYER_SELECT) {
            if (playerSelectNewMode)
                return; // ignore clicks when typing
            // Back button
            if (playerSelectBackBtn != null && playerSelectBackBtn.contains(mx, my)) {
                playerSelectSelected = -1;
                startFadeTo(State.TITLE);
                return;
            }
            // New Player button
            if (playerSelectNewBtn != null && playerSelectNewBtn.contains(mx, my)) {
                playerSelectNewMode = true;
                newPlayerNameBuffer = new StringBuilder();
                return;
            }
            // Delete button (shown when a player is selected)
            if (playerDeleteBtn != null && playerDeleteBtn.contains(mx, my) && playerSelectSelected >= 0) {
                List<PlayerProfile.Profile> delProfiles = getDisplayProfiles();
                if (playerSelectSelected < delProfiles.size()) {
                    PlayerProfile.Profile dp = delProfiles.get(playerSelectSelected);
                    PlayerProfile.deleteProfile(dp.id);
                    if (activeProfile != null && activeProfile.id == dp.id) {
                        activeProfile = null;
                    }
                    playerSelectSelected = -1;
                    playerDeleteBtn = null;
                }
                return;
            }
            // Player list items: single click = select (show stats), double click = resume
            List<PlayerProfile.Profile> profiles = getDisplayProfiles();
            for (int i = 0; i < profiles.size() && i < playerListButtons.length; i++) {
                if (playerListButtons[i] != null && playerListButtons[i].contains(mx, my)) {
                    if (playerSelectSelected == i) {
                        // Double-click (already selected) â†’ resume as this player
                        PlayerProfile.Profile p = profiles.get(i);
                        activeProfile = p;
                        PlayerProfile.setActiveProfile(p.id);
                        PlayerProfile.touch(p.id);
                        score.reset();
                        score.setHighestUnlockedLevel(p.highestLevel);
                        levelsCompletedThisRun = 0;
                        currentLevel = 0;
                        playerSelectSelected = -1;
                        startFadeTo(State.MENU);
                    } else {
                        // First click â†’ select and show stats
                        playerSelectSelected = i;
                    }
                    return;
                }
            }
            // Clicked outside any card/button â†’ deselect
            playerSelectSelected = -1;
        } else if (state == State.MENU) {
            // Back button click
            if (menuBackButton != null && menuBackButton.contains(mx, my)) {
                startFadeTo(State.TITLE);
                menuBackHover = false;
                return;
            }
            // Reset Progress button click
            if (menuResetButton != null && menuResetButton.contains(mx, my)) {
                score.resetAll(); // Clear temporary session scores and fallback progression
                if (activeProfile != null) {
                    PlayerProfile.resetProgress(activeProfile.id);
                    activeProfile = PlayerProfile.load(activeProfile.id);
                }
                menuResetHover = false;
                // Fade back to MENU to immediately refresh locks and UI
                startFadeTo(State.MENU);
                return;
            }
            // Level button click
            for (int i = 0; i < menuButtons.length; i++) {
                if (menuButtons[i] != null && menuButtons[i].contains(mx, my)
                        && i <= score.getHighestUnlockedLevel()) {
                    score.reset();
                    currentLevel = i;
                    music.stop();
                    initLevel(currentLevel);
                    menuHover = -1;
                    return;
                }
            }
        } else if (state == State.HOW_TO_PLAY || state == State.HIGH_SCORES) {
            startFadeTo(State.TITLE);
        } else if (state == State.PAUSED) {
            for (int i = 0; i < pauseButtons.length; i++) {
                if (pauseButtons[i] != null && pauseButtons[i].contains(mx, my)) {
                    switch (i) {
                        case 0 -> state = preMenuState;
                        case 1 -> {
                            score.reset();
                            initLevel(currentLevel);
                        }
                        case 2 -> {
                            score.reset();
                            currentLevel = 0;
                            music.start();
                            startFadeTo(State.TITLE);
                        }
                    }
                    pauseHover = -1;
                    return;
                }
            }
        }
    }
}
