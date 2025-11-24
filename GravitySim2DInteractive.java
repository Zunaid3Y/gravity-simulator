import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GravitySim2DInteractive extends JPanel implements ActionListener,
        MouseListener, MouseMotionListener {

    // --- Simulation parameters ---
    private static final double G = 6.674e-3;   // scaled gravitational constant
    private static final double DT = 0.1;       // time step
    private static final int WIDTH = 1000;
    private static final int HEIGHT = 800;

    private static final double SIZE_RATIO = 30000.0; // similar idea to your sizeRatio

    private final List<Body> bodies = new ArrayList<>();
    private final Timer timer;

    // mouse-launch state
    private boolean isDragging = false;
    private double dragStartX, dragStartY;
    private double dragCurrentX, dragCurrentY;

    public GravitySim2DInteractive() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(Color.BLACK);

        initBodies();

        addMouseListener(this);
        addMouseMotionListener(this);

        timer = new Timer(16, this); // ~60 FPS
        timer.start();
    }

    private void initBodies() {
        Random rand = new Random();

        // Big "sun" in the centre
        double sunMass = 8e3;
        double sunDensity = 1400; // arbitrary density
        Body sun = new Body(
                WIDTH / 2.0,
                HEIGHT / 2.0,
                0.0,
                0.0,
                sunMass,
                sunDensity,
                Color.YELLOW,
                true
        );
        bodies.add(sun);

        // Some orbiting planets (like your initial objects)
        for (int i = 0; i < 4; i++) {
            double angle = 2 * Math.PI * i / 4;
            double distance = 150 + rand.nextDouble() * 150;

            double x = WIDTH / 2.0 + distance * Math.cos(angle);
            double y = HEIGHT / 2.0 + distance * Math.sin(angle);

            // Rough circular orbit speed
            double speed = Math.sqrt(G * sun.mass / distance);

            double vx = -speed * Math.sin(angle);
            double vy = speed * Math.cos(angle);

            double mass = 200 + rand.nextDouble() * 400;
            double density = 1000 + rand.nextDouble() * 1000;

            Color color = Color.getHSBColor(rand.nextFloat(), 1.0f, 1.0f);

            Body planet = new Body(
                    x, y, vx, vy,
                    mass, density,
                    color,
                    false
            );
            bodies.add(planet);
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        updatePhysics();
        repaint();
    }

    private void updatePhysics() {
        int n = bodies.size();
        double[] fx = new double[n];
        double[] fy = new double[n];

        // pairwise gravity
        for (int i = 0; i < n; i++) {
            Body bi = bodies.get(i);
            for (int j = i + 1; j < n; j++) {
                Body bj = bodies.get(j);

                double dx = bj.x - bi.x;
                double dy = bj.y - bi.y;
                double distSq = dx * dx + dy * dy;

                double softening = 5.0;
                distSq += softening * softening;

                double dist = Math.sqrt(distSq);
                double force = (G * bi.mass * bj.mass) / distSq;

                double fx_ij = force * dx / dist;
                double fy_ij = force * dy / dist;

                fx[i] += fx_ij;
                fy[i] += fy_ij;
                fx[j] -= fx_ij;
                fy[j] -= fy_ij;
            }
        }

        // integrate + record trails
        for (int i = 0; i < n; i++) {
            Body b = bodies.get(i);
            double ax = fx[i] / b.mass;
            double ay = fy[i] / b.mass;

            b.vx += ax * DT;
            b.vy += ay * DT;

            b.x += b.vx * DT;
            b.y += b.vy * DT;

            // keep a short trail
            b.addTrailPoint(b.x, b.y);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        // draw trails behind bodies
        for (Body b : bodies) {
            g2.setColor(new Color(b.color.getRed(), b.color.getGreen(), b.color.getBlue(), 80));
            for (int i = 1; i < b.trail.size(); i++) {
                Point p1 = b.trail.get(i - 1);
                Point p2 = b.trail.get(i);
                g2.drawLine(p1.x, p1.y, p2.x, p2.y);
            }
        }

        // draw bodies
        for (Body b : bodies) {
            int diameter = (int) (2 * b.radius);
            int drawX = (int) (b.x - b.radius);
            int drawY = (int) (b.y - b.radius);

            if (b.glow) {
                // simple glow: larger, faint circle
                int glowDiameter = (int) (diameter * 2.2);
                int glowX = (int) (b.x - glowDiameter / 2.0);
                int glowY = (int) (b.y - glowDiameter / 2.0);
                g2.setColor(new Color(255, 255, 150, 40));
                g2.fillOval(glowX, glowY, glowDiameter, glowDiameter);
            }

            g2.setColor(b.color);
            g2.fillOval(drawX, drawY, diameter, diameter);
        }

        // draw launch vector if dragging
        if (isDragging) {
            g2.setColor(Color.WHITE);
            g2.drawLine((int) dragStartX, (int) dragStartY,
                        (int) dragCurrentX, (int) dragCurrentY);
            g2.drawString("Drag to set launch velocity",
                    (int) dragStartX + 10, (int) dragStartY - 10);
        }

        g2.dispose();
    }

    // --- Mouse controls to "launch" a new body ---

    @Override
    public void mousePressed(MouseEvent e) {
        isDragging = true;
        dragStartX = e.getX();
        dragStartY = e.getY();
        dragCurrentX = dragStartX;
        dragCurrentY = dragStartY;
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (!isDragging) return;
        isDragging = false;

        dragCurrentX = e.getX();
        dragCurrentY = e.getY();

        double vx = (dragStartX - dragCurrentX) * 0.01; // scale factor
        double vy = (dragStartY - dragCurrentY) * 0.01;

        // new body mass & density similar range as others
        double mass = 300;
        double density = 1200;

        Body launched = new Body(
                dragStartX, dragStartY,
                vx, vy,
                mass, density,
                Color.CYAN,
                false
        );
        bodies.add(launched);
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (!isDragging) return;
        dragCurrentX = e.getX();
        dragCurrentY = e.getY();
    }

    // unused mouse events
    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}
    @Override public void mouseMoved(MouseEvent e) {}

    // --- Body class, inspired by your C++ Object class ---

    private static class Body {
        double x, y;
        double vx, vy;
        double mass;
        double density;
        double radius;
        Color color;
        boolean glow;

        List<Point> trail = new ArrayList<>();

        Body(double x, double y,
             double vx, double vy,
             double mass, double density,
             Color color, boolean glow) {

            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.mass = mass;
            this.density = density;
            this.color = color;
            this.glow = glow;

            // same idea as your radius calc:
            // r = ((3 * m / (4πρ))^(1/3)) / SIZE_RATIO
            double r3 = (3.0 * this.mass / this.density) / (4.0 * Math.PI);
            this.radius = Math.cbrt(r3) / SIZE_RATIO;

            // keep a minimum radius so we can see it
            if (this.radius < 3.0) {
                this.radius = 3.0;
            }
        }

        void addTrailPoint(double x, double y) {
            trail.add(new Point((int) x, (int) y));
            if (trail.size() > 200) {
                trail.remove(0);
            }
        }
    }

    // --- Main ---

    private static void createAndShowGUI() {
        JFrame frame = new JFrame("Gravity Simulator (Interactive 2D Java)");
        GravitySim2DInteractive panel = new GravitySim2DInteractive();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(panel);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(GravitySim2DInteractive::createAndShowGUI);
    }
}
