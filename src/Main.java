import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

public class Main extends JPanel implements ActionListener, KeyListener {
    // --- Game States ---
    enum State { MENU, PLAYING, PAUSED, GAME_OVER }
    private State state = State.MENU;

    // --- Ball ---
    int ballX = 240, ballY = 160;
    int ballDX = 5, ballDY = 5;         // keep current speed
    final int BALL_SIZE = 22;

    // --- Paddle ---
    int paddleW = 110, paddleH = 12;
    int paddleX;
    int paddleY;
    int paddleSpeed = 10;
    final int PADDLE_W_MIN = 55;
    final int PADDLE_W_MAX = 160;

    // --- Scores / Lives / Levels ---
    int score = 0;
    int highScore = 0;
    int lives = 3;
    int level = 1;

    // --- Hit animation (ring + small pop) ---
    int hitFrames = 0;
    int hitMaxFrames = 12;

    // --- Particles on paddle hit ---
    static class Particle {
        double x, y, vx, vy, life;
        Particle(double x, double y, double vx, double vy, double life) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.life = life;
        }
    }
    ArrayList<Particle> particles = new ArrayList<>();

    // --- Power-ups ---
    enum PowerType { EXPAND, SLOW, LIFE }
    static class PowerUp {
        int x, y, size = 16;
        int dy = 3;
        PowerType type;
        boolean active = true;
        PowerUp(int x, int y, PowerType t) { this.x = x; this.y = y; this.type = t; }
    }
    ArrayList<PowerUp> powerUps = new ArrayList<>();
    int framesSinceLastDrop = 0;
    final int DROP_EVERY_MIN = 240;
    final int DROP_RANDOM_SPREAD = 360;

    // --- Slow effect timer ---
    int slowFrames = 0;

    // --- Timer ---
    Timer timer = new Timer(6, this);
    Random rng = new Random();

    public Main() {
        setPreferredSize(new Dimension(600, 600));
        setFocusable(true);
        addKeyListener(this);
        centerLayout();
        timer.start();
    }

    private void centerLayout() {
        int w = getPreferredSize().width;
        int h = getPreferredSize().height;
        paddleX = (w - paddleW) / 2;
        paddleY = h - 60;
        ballX = w / 2 - BALL_SIZE / 2;
        ballY = h / 3;
    }

    // --- Drawing ---
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        drawBackgroundGradient(g);

        switch (state) {
            case MENU -> drawMenu(g);
            case PLAYING, PAUSED -> {
                drawHUD(g);
                drawBall(g);
                drawPaddle(g);
                drawPowerUps(g);
                drawParticles(g);
                if (state == State.PAUSED) drawPauseOverlay(g);
            }
            case GAME_OVER -> {
                drawHUD(g);
                drawBall(g);
                drawPaddle(g);
                drawPowerUps(g);
                drawParticles(g);
                drawGameOver(g);
            }
        }
    }

    private void drawBackgroundGradient(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        GradientPaint gp = new GradientPaint(0, 0, new Color(18, 30, 48),
                0, getHeight(), new Color(6, 12, 20));
        g2.setPaint(gp);
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
    }

    private void drawHUD(Graphics g) {
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 18));
        g.drawString("Score: " + score, 16, 26);
        g.drawString("High: " + highScore, 140, 26);
        g.drawString("Level: " + level, 260, 26);

        // Lives as hearts
        int x = getWidth() - 120, y = 20;
        for (int i = 0; i < lives; i++) drawHeart(g, x + i * 22, y, 12, new Color(255, 85, 110));
    }

    private void drawHeart(Graphics g, int cx, int cy, int r, Color c) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(c);
        Polygon p = new Polygon();
        for (int a = 0; a < 360; a += 6) {
            double t = Math.toRadians(a);
            double x = 16 * Math.pow(Math.sin(t), 3);
            double y = -(13 * Math.cos(t) - 5 * Math.cos(2*t) - 2 * Math.cos(3*t) - Math.cos(4*t));
            p.addPoint(cx + (int)(x * r / 20.0), cy + (int)(y * r / 20.0));
        }
        g2.fillPolygon(p);
        g2.dispose();
    }

    private void drawMenu(Graphics g) {
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 34));
        drawCentered(g, "Bouncing Ball+", getWidth(), getHeight()/2 - 60);

        g.setFont(new Font("SansSerif", Font.PLAIN, 18));
        drawCentered(g, "High Score: " + highScore, getWidth(), getHeight()/2 - 20);
        drawCentered(g, "Lives, Levels, Power-ups", getWidth(), getHeight()/2 + 8);
        drawCentered(g, "Move with \u2190 / \u2192 or A / D", getWidth(), getHeight()/2 + 34);
        drawCentered(g, "Press Enter to Start", getWidth(), getHeight()/2 + 64);
        drawCentered(g, "Press P to Pause during play", getWidth(), getHeight()/2 + 90);
    }

    private void drawPauseOverlay(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(new Color(0, 0, 0, 160));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 28));
        drawCentered(g2, "Paused", getWidth(), getHeight()/2 - 10);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 16));
        drawCentered(g2, "Press P to resume", getWidth(), getHeight()/2 + 20);
        g2.dispose();
    }

    private void drawGameOver(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(new Color(0, 0, 0, 180));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 30));
        drawCentered(g2, "Game Over", getWidth(), getHeight()/2 - 48);

        g2.setFont(new Font("SansSerif", Font.PLAIN, 18));
        drawCentered(g2, "Final Score: " + score + "   •   High Score: " + highScore, getWidth(), getHeight()/2 - 16);

        drawCentered(g2, "Registrar whispers: you… *may* have lost your degree. Try again!", getWidth(), getHeight()/2 + 10);

        g2.setFont(new Font("SansSerif", Font.PLAIN, 16));
        drawCentered(g2, "Press Enter to play again", getWidth(), getHeight()/2 + 40);
        g2.dispose();
    }

    private void drawCentered(Graphics g, String text, int width, int y) {
        FontMetrics fm = g.getFontMetrics();
        int x = (width - fm.stringWidth(text)) / 2;
        g.drawString(text, x, y);
    }

    private void drawBall(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();

        // soft glow
        int glow = 18;
        g2.setColor(new Color(255, 64, 64, 60));
        g2.fillOval(ballX - glow/2, ballY - glow/2, BALL_SIZE + glow, BALL_SIZE + glow);

        // hit ring + pop
        int drawSize = BALL_SIZE;
        if (hitFrames > 0) {
            drawSize = BALL_SIZE + 4;
            float progress = 1f - (hitFrames / (float) hitMaxFrames);
            int ringRadius = (int) (20 + 50 * progress);
            int cx = ballX + BALL_SIZE/2;
            int cy = ballY + BALL_SIZE/2;
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(new Color(120, 220, 160, 180));
            g2.drawOval(cx - ringRadius, cy - ringRadius, ringRadius*2, ringRadius*2);
        }

        // ball
        g2.setColor(new Color(255, 120, 120));
        g2.fillOval(ballX - (drawSize - BALL_SIZE)/2, ballY - (drawSize - BALL_SIZE)/2, drawSize, drawSize);
        g2.setColor(new Color(255, 255, 255, 90));
        g2.drawOval(ballX, ballY, BALL_SIZE, BALL_SIZE);

        g2.dispose();
    }

    private void drawPaddle(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        GradientPaint gp = new GradientPaint(paddleX, paddleY, new Color(70, 200, 160),
                paddleX, paddleY + paddleH, new Color(40, 140, 120));
        g2.setPaint(gp);
        g2.fillRoundRect(paddleX, paddleY, paddleW, paddleH, 10, 10);
        g2.setColor(new Color(255, 255, 255, 60));
        g2.drawRoundRect(paddleX, paddleY, paddleW, paddleH, 10, 10);
        g2.dispose();
    }

    private void drawPowerUps(Graphics g) {
        for (PowerUp p : powerUps) {
            if (!p.active) continue;
            Graphics2D g2 = (Graphics2D) g.create();
            switch (p.type) {
                case EXPAND -> g2.setColor(new Color(120, 220, 160));
                case SLOW   -> g2.setColor(new Color(180, 150, 255));
                case LIFE   -> g2.setColor(new Color(255, 120, 140));
            }
            g2.fillOval(p.x, p.y, p.size, p.size);
            g2.setColor(new Color(255, 255, 255, 160));
            g2.drawOval(p.x, p.y, p.size, p.size);
            g2.setFont(new Font("SansSerif", Font.BOLD, 10));
            String s = switch (p.type) { case EXPAND -> "E"; case SLOW -> "S"; case LIFE -> "L"; };
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(s, p.x + (p.size - fm.stringWidth(s))/2, p.y + p.size/2 + fm.getAscent()/2 - 2);
            g2.dispose();
        }
    }

    private void drawParticles(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        for (Particle pt : particles) {
            int alpha = (int) Math.max(0, Math.min(255, pt.life * 255));
            g2.setColor(new Color(120, 220, 160, alpha));
            g2.fillOval((int)pt.x, (int)pt.y, 4, 4);
        }
        g2.dispose();
    }

    // --- Game Loop ---
    @Override
    public void actionPerformed(ActionEvent e) {
        if (state == State.MENU || state == State.GAME_OVER || state == State.PAUSED) {
            repaint();
            return;
        }

        updatePaddle();
        updateBall();
        updatePowerUps();
        updateParticles();

        framesSinceLastDrop++;
        if (framesSinceLastDrop > DROP_EVERY_MIN + rng.nextInt(DROP_RANDOM_SPREAD)) {
            spawnPowerUp();
            framesSinceLastDrop = 0;
        }

        if (hitFrames > 0) hitFrames--;
        if (slowFrames > 0) slowFrames--;

        repaint();
    }

    private void updatePaddle() {
        if (leftHeld)  paddleX -= paddleSpeed;
        if (rightHeld) paddleX += paddleSpeed;
        paddleX = Math.max(0, Math.min(paddleX, getWidth() - paddleW));
    }

    private void updateBall() {
        int step = (slowFrames > 0) ? 1 : 0; // tiny slowdown
        ballX += ballDX - step;
        ballY += ballDY - step;

        // Walls
        if (ballX <= 0 || ballX + BALL_SIZE >= getWidth())  ballDX = -ballDX;
        if (ballY <= 0)                                      ballDY = -ballDY;

        // Paddle collision (downward only)
        if (ballDY > 0 &&
                ballY + BALL_SIZE >= paddleY &&
                ballY + BALL_SIZE <= paddleY + paddleH + Math.abs(ballDY) &&
                ballX + BALL_SIZE >= paddleX &&
                ballX <= paddleX + paddleW) {

            ballDY = -ballDY;
            score++;
            hitFrames = hitMaxFrames;
            spawnHitParticles();

            // add a bit of horizontal control
            int hitPoint = (ballX + BALL_SIZE/2) - (paddleX + paddleW/2);
            ballDX += Integer.compare(hitPoint, 0);
            ballDX = clamp(ballDX, -10, 10);

            // Level up every 5 hits
            if (score % 5 == 0) levelUp();
        }

        // Missed → lose a life or game over
        if (ballY > getHeight()) {
            lives--;
            if (lives <= 0) {
                state = State.GAME_OVER;
                if (score > highScore) highScore = score;
            } else {
                resetBall();
            }
        }
    }

    private void updateParticles() {
        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.x += p.vx;
            p.y += p.vy;
            p.vy += 0.05; // slight gravity
            p.life -= 0.03;
            if (p.life <= 0) it.remove();
        }
    }

    private void updatePowerUps() {
        Iterator<PowerUp> it = powerUps.iterator();
        while (it.hasNext()) {
            PowerUp p = it.next();
            if (!p.active) { it.remove(); continue; }
            p.y += p.dy;

            // collected by paddle?
            if (p.y + p.size >= paddleY && p.y <= paddleY + paddleH &&
                    p.x + p.size >= paddleX && p.x <= paddleX + paddleW) {
                applyPower(p.type);
                p.active = false;
                it.remove();
            } else if (p.y > getHeight()) {
                p.active = false;
                it.remove();
            }
        }
    }

    private void spawnPowerUp() {
        PowerType t = switch (rng.nextInt(3)) {
            case 0 -> PowerType.EXPAND;
            case 1 -> PowerType.SLOW;
            default -> PowerType.LIFE;
        };
        int x = 20 + rng.nextInt(Math.max(40, getWidth() - 40));
        int y = 60 + rng.nextInt(Math.max(40, getHeight()/2));
        powerUps.add(new PowerUp(x, y, t));
    }

    private void applyPower(PowerType t) {
        switch (t) {
            case EXPAND -> {
                paddleW = clamp(paddleW + 25, PADDLE_W_MIN, PADDLE_W_MAX);
                score += 2;
            }
            case SLOW -> {
                slowFrames = 400; // ~2.4 seconds at 6ms
                score += 1;
            }
            case LIFE -> {
                lives = Math.min(5, lives + 1);
                score += 3;
            }
        }
    }

    private void levelUp() {
        level++;
        // speed up a little
        ballDX = (ballDX > 0) ? ballDX + 1 : ballDX - 1;
        ballDY = (ballDY > 0) ? ballDY + 1 : ballDY - 1;
        ballDX = clamp(ballDX, -12, 12);
        ballDY = clamp(ballDY, -12, 12);

        // shrink paddle slightly (to a minimum)
        paddleW = Math.max(PADDLE_W_MIN, paddleW - 8);
    }

    private void spawnHitParticles() {
        int cx = ballX + BALL_SIZE/2;
        int cy = ballY + BALL_SIZE/2;
        for (int i = 0; i < 14; i++) {
            double ang = rng.nextDouble() * Math.PI;
            double spd = 2 + rng.nextDouble() * 2.5;
            double vx = Math.cos(ang) * spd * (rng.nextBoolean() ? 1 : -1);
            double vy = -Math.abs(Math.sin(ang) * spd);
            particles.add(new Particle(cx, cy, vx, vy, 1.0));
        }
    }

    private void resetBall() {
        ballX = getWidth()/2 - BALL_SIZE/2;
        ballY = getHeight()/3;
        ballDX = (rng.nextBoolean()? 1 : -1) * Math.max(4, Math.abs(ballDX));
        ballDY = Math.max(4, Math.abs(ballDY));
        slowFrames = 0;
        hitFrames = 0;
    }

    private int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    // --- Input ---
    boolean leftHeld = false, rightHeld = false;

    @Override
    public void keyPressed(KeyEvent e) {
        switch (e.getKeyCode()) {
            case KeyEvent.VK_LEFT, KeyEvent.VK_A -> leftHeld = true;
            case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> rightHeld = true;
            case KeyEvent.VK_ENTER -> {
                if (state == State.MENU) startGame();
                else if (state == State.GAME_OVER) restart();
            }
            case KeyEvent.VK_P -> {
                if (state == State.PLAYING) state = State.PAUSED;
                else if (state == State.PAUSED) state = State.PLAYING;
            }
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        switch (e.getKeyCode()) {
            case KeyEvent.VK_LEFT, KeyEvent.VK_A -> leftHeld = false;
            case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> rightHeld = false;
        }
    }
    @Override public void keyTyped(KeyEvent e) {}

    private void startGame() {
        score = 0; level = 1; lives = 3;
        paddleW = 110;
        particles.clear();
        powerUps.clear();
        framesSinceLastDrop = 0;
        slowFrames = 0;
        state = State.PLAYING;
        resetPositionsForStart();
        requestFocusInWindow();
    }

    private void restart() {
        startGame();
    }

    private void resetPositionsForStart() {
        paddleX = (getWidth() - paddleW)/2;
        paddleY = getHeight() - 60;
        ballX = getWidth()/2 - BALL_SIZE/2;
        ballY = getHeight()/3;
        ballDX = 5; ballDY = 5;   // keep speed
    }

    // --- App bootstrap ---
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Bouncing Ball+ (No Obstacle)");
            Main panel = new Main();
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(panel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

            // keep paddle aligned on resize
            frame.addComponentListener(new ComponentAdapter() {
                @Override public void componentResized(ComponentEvent e) {
                    panel.paddleY = panel.getHeight() - 60;
                }
            });
        });
    }
}
