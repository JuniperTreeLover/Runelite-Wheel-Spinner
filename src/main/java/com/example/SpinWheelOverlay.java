
package com.example;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.inject.Inject;
import javax.swing.JOptionPane;

import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;

public class SpinWheelOverlay extends Overlay
{
    private static final int WIDTH = 300;
    private static final int HEIGHT = 370;

    private static final int CENTER_X = 150;
    private static final int CENTER_Y = 150;
    private static final int RADIUS = 105;

    private static final Rectangle SPIN_BUTTON =
            new Rectangle(90, 286, 120, 34);

    private static final Rectangle ADD_BUTTON =
            new Rectangle(18, 332, 72, 25);

    private static final Rectangle REMOVE_BUTTON =
            new Rectangle(96, 332, 108, 25);

    private static final Rectangle RESET_BUTTON =
            new Rectangle(210, 332, 72, 25);

    private final Random random = new Random();

    private final Color[] wheelColors =
            {
                    new Color(231, 76, 60),
                    new Color(52, 152, 219),
                    new Color(46, 204, 113),
                    new Color(241, 196, 15),
                    new Color(155, 89, 182),
                    new Color(230, 126, 34),
                    new Color(26, 188, 156),
                    new Color(211, 84, 0),
                    new Color(52, 73, 94),
                    new Color(192, 57, 43)
            };

    @Inject
    private SpinWheelConfig config;

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private ConfigManager configManager;

    private double rotation = 0;
    private double startRotation = 0;
    private double targetRotation = 0;

    private long spinStartTime;
    private long nextSpinTime;

    private boolean spinning = false;
    private boolean roundActive = false;

    private int targetWinnerCount = 1;

    private int lastTickIndex = -1;

    private String winner = "Press SPIN to begin!";

    private final List<String> roundRemaining = new ArrayList<>();
    private final List<String> roundWinners = new ArrayList<>();
    private final List<String> eliminatedEntries = new ArrayList<>();

    // Original wheel entries saved before the first spin.
    private final List<String> originalEntries = new ArrayList<>();

    private final List<ConfettiParticle> confetti =
            new ArrayList<>();

    @Inject
    public SpinWheelOverlay()
    {
        setPosition(OverlayPosition.TOP_LEFT);
    }

    // --------------------------------------------------
    // ENTRY MANAGEMENT
    // --------------------------------------------------

    private List<String> getOptions()
    {
        List<String> entries = new ArrayList<>();

        String configuredEntries = config.wheelEntries();

        if (configuredEntries == null)
        {
            return entries;
        }

        for (String entry : configuredEntries.split(","))
        {
            String trimmed = entry.trim();

            if (!trimmed.isEmpty())
            {
                entries.add(trimmed);
            }
        }

        return entries;
    }

    private void saveOptions(List<String> options)
    {
        configManager.setConfiguration(
                "spinwheel",
                "wheelEntries",
                String.join(", ", options)
        );
    }

    private List<String> getDisplayOptions()
    {
        if (roundActive && !roundRemaining.isEmpty())
        {
            return roundRemaining;
        }

        return getOptions();
    }

    private void resetRound()
    {
        roundActive = false;
        spinning = false;

        roundRemaining.clear();
        roundWinners.clear();
        eliminatedEntries.clear();
        originalEntries.clear();

        rotation = 0;
        startRotation = 0;
        targetRotation = 0;

        spinStartTime = 0;
        nextSpinTime = 0;
        lastTickIndex = -1;

        confetti.clear();
    }

    private void addEntry()
    {
        String name = JOptionPane.showInputDialog(
                null,
                "Enter the name you want to add:",
                "Add Wheel Entry",
                JOptionPane.PLAIN_MESSAGE
        );

        if (name == null || name.trim().isEmpty())
        {
            return;
        }

        name = name.trim();

        List<String> options = getOptions();

        options.add(name);

        saveOptions(options);

        resetRound();

        winner = "Added: " + name;
    }

    private void removeLastEntry()
    {
        List<String> options = getOptions();

        if (options.isEmpty())
        {
            winner = "No entries to remove!";
            return;
        }

        String removed = options.remove(options.size() - 1);

        saveOptions(options);

        resetRound();

        winner = "Removed: " + removed;
    }

    // --------------------------------------------------
    // RESET WHEEL
    // --------------------------------------------------

    private void resetWheel()
    {
        // Restore the original entries from before the first spin.
        if (!originalEntries.isEmpty())
        {
            saveOptions(originalEntries);
        }

        // Stop any ongoing spin or scheduled spin.
        spinning = false;
        roundActive = false;

        // Restore the original wheel entries.
        roundRemaining.clear();
        roundWinners.clear();
        eliminatedEntries.clear();

        // Reset wheel rotation.
        rotation = 0;
        startRotation = 0;
        targetRotation = 0;

        // Reset spin timing and pointer tracking.
        spinStartTime = 0;
        nextSpinTime = 0;
        lastTickIndex = -1;

        // Clear celebration effects.
        confetti.clear();

        // Clear the saved snapshot.
        originalEntries.clear();

        winner = "Wheel successfully reset!";
    }

    // --------------------------------------------------
    // MOUSE CONTROLS
    // --------------------------------------------------

    public boolean handleClick(Point mousePoint)
    {
        Rectangle bounds = getBounds();

        if (bounds == null || mousePoint == null)
        {
            return false;
        }

        double scale = config.wheelSize() / 100.0;

        int localX = (int) ((mousePoint.x - bounds.x) / scale);
        int localY = (int) ((mousePoint.y - bounds.y) / scale);

        Point localPoint = new Point(localX, localY);

        if (SPIN_BUTTON.contains(localPoint))
        {
            spin();
            return true;
        }

        if (ADD_BUTTON.contains(localPoint))
        {
            if (!spinning)
            {
                addEntry();
            }

            return true;
        }

        if (REMOVE_BUTTON.contains(localPoint))
        {
            if (!spinning)
            {
                removeLastEntry();
            }

            return true;
        }

        if (RESET_BUTTON.contains(localPoint))
        {
            if (!spinning)
            {
                resetWheel();
            }

            return true;
        }

        return false;
    }

    // --------------------------------------------------
    // SPIN SYSTEM
    // --------------------------------------------------

    public void spin()
    {
        if (spinning || roundActive)
        {
            return;
        }

        roundRemaining.clear();
        roundWinners.clear();
        eliminatedEntries.clear();
        originalEntries.clear();

        // Save the complete original wheel before anyone is eliminated.
        originalEntries.addAll(getOptions());

        // Populate the active wheel.
        roundRemaining.addAll(originalEntries);

        if (roundRemaining.size() < 1)
        {
            originalEntries.clear();
            winner = "Add at least 1 entry!";
            return;
        }

        targetWinnerCount = Math.min(
                config.winnersPerRound(),
                roundRemaining.size()
        );

        roundActive = true;

        startNextSpin();
    }

    private void startNextSpin()
    {
        if (roundRemaining.isEmpty())
        {
            finishRound();
            return;
        }

        startRotation = rotation;

        targetRotation = rotation
                + (360 * 6)
                + random.nextDouble() * 360;

        spinStartTime = System.currentTimeMillis();

        spinning = true;

        nextSpinTime = 0;

        lastTickIndex = getPointerIndex(roundRemaining.size());

        playSound(config.spinSoundId());
    }

    private void updateSpin()
    {
        if (spinning)
        {
            long elapsed =
                    System.currentTimeMillis() - spinStartTime;

            long duration =
                    config.spinDuration() * 1000L;

            double progress =
                    Math.min(1.0, (double) elapsed / duration);

            // Smooth deceleration.
            double easedProgress =
                    1.0 - Math.pow(1.0 - progress, 4);

            rotation =
                    startRotation
                            + ((targetRotation - startRotation) * easedProgress);

            // Detect when the pointer crosses into another segment.
            updateTickSound();

            if (progress >= 1.0)
            {
                rotation = normalizeRotation(targetRotation);

                spinning = false;

                finishSpin();
            }
        }
        else if (roundActive
                && nextSpinTime > 0
                && System.currentTimeMillis() >= nextSpinTime)
        {
            startNextSpin();
        }
    }

    private void finishSpin()
    {
        if (roundRemaining.isEmpty())
        {
            finishRound();
            return;
        }

        int winningIndex =
                getPointerIndex(roundRemaining.size());

        String selectedWinner =
                roundRemaining.get(winningIndex);

        roundWinners.add(selectedWinner);

        winner = selectedWinner;

        // Remove the winner from the temporary round list.
        roundRemaining.remove(winningIndex);

        // Permanently eliminate the winner if enabled.
        if (config.eliminateWinner())
        {
            eliminatedEntries.add(selectedWinner);

            saveOptions(roundRemaining);
        }

        // Start the winner celebration.
        createConfetti();

        // Play winner sound.
        playSound(config.winnerSoundId());

        // Check whether the round has finished.
        if (roundWinners.size() >= targetWinnerCount
                || roundRemaining.isEmpty())
        {
            finishRound();
        }
        else
        {
            winner = "Winner "
                    + roundWinners.size()
                    + "/"
                    + targetWinnerCount
                    + ": "
                    + selectedWinner;

            // Automatically start the next winner's spin shortly.
            nextSpinTime = System.currentTimeMillis() + 1200;
        }
    }

    private void finishRound()
    {
        roundActive = false;
        spinning = false;

        nextSpinTime = 0;

        if (roundWinners.size() == 1)
        {
            winner = "Winner: " + roundWinners.get(0);
        }
        else
        {
            winner = "Winners: " + String.join(", ", roundWinners);
        }
    }

    // --------------------------------------------------
    // POINTER AND WINNER CALCULATION
    // --------------------------------------------------

    private double normalizeRotation(double value)
    {
        double result = value % 360;

        if (result < 0)
        {
            result += 360;
        }

        return result;
    }

    private int getPointerIndex(int entryCount)
    {
        if (entryCount <= 0)
        {
            return 0;
        }

        double segmentAngle = 360.0 / entryCount;

        // Reverse the rotation direction to match the visual wheel.
        double pointerAngle = normalizeRotation(-rotation);

        // Calculate which segment is directly underneath the pointer.
        int index = (int) Math.floor(
                (pointerAngle + segmentAngle / 2.0) / segmentAngle
        );

        return index % entryCount;
    }

    // --------------------------------------------------
    // SOUND SYSTEM
    // --------------------------------------------------

    private void playSound(int soundId)
    {
        if (soundId <= 0)
        {
            return;
        }

        clientThread.invoke(() ->
                client.playSoundEffect(soundId)
        );
    }

    private void updateTickSound()
    {
        if (!spinning || roundRemaining.size() < 2)
        {
            return;
        }

        int currentIndex =
                getPointerIndex(roundRemaining.size());

        if (currentIndex != lastTickIndex)
        {
            lastTickIndex = currentIndex;

            playSound(config.tickSoundId());
        }
    }

    // --------------------------------------------------
    // CONFETTI SYSTEM
    // --------------------------------------------------

    private void createConfetti()
    {
        confetti.clear();

        for (int i = 0; i < 75; i++)
        {
            double vx = (random.nextDouble() - 0.5) * 7;

            double vy = -random.nextDouble() * 7 - 2;

            Color color = wheelColors[
                    random.nextInt(wheelColors.length)
                    ];

            confetti.add(
                    new ConfettiParticle(
                            CENTER_X + random.nextInt(80) - 40,
                            CENTER_Y,
                            vx,
                            vy,
                            color,
                            4 + random.nextInt(5)
                    )
            );
        }
    }

    private void updateConfetti(Graphics2D graphics)
    {
        for (int i = confetti.size() - 1; i >= 0; i--)
        {
            ConfettiParticle particle = confetti.get(i);

            particle.x += particle.vx;
            particle.y += particle.vy;

            particle.vy += 0.18;
            particle.life--;

            if (particle.life <= 0 || particle.y > HEIGHT)
            {
                confetti.remove(i);
                continue;
            }

            graphics.setColor(particle.color);

            graphics.fillRect(
                    (int) particle.x,
                    (int) particle.y,
                    particle.size,
                    particle.size * 2
            );
        }
    }

    private static class ConfettiParticle
    {
        private double x;
        private double y;

        private final double vx;
        private double vy;

        private final Color color;

        private final int size;

        private int life = 100;

        private ConfettiParticle(
                double x,
                double y,
                double vx,
                double vy,
                Color color,
                int size
        )
        {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.color = color;
            this.size = size;
        }
    }

    // --------------------------------------------------
    // MAIN RENDER
    // --------------------------------------------------

    @Override
    public Dimension render(Graphics2D graphics)
    {
        updateSpin();

        double scale = config.wheelSize() / 100.0;

        Graphics2D g = (Graphics2D) graphics.create();

        g.scale(scale, scale);

        g.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        // Background.
        g.setColor(new Color(35, 35, 35, 240));

        g.fillRoundRect(
                0,
                0,
                WIDTH,
                HEIGHT,
                18,
                18
        );

        // Title.
        g.setColor(Color.WHITE);

        g.setFont(new Font("Arial", Font.BOLD, 15));

        String prompt = config.wheelPrompt();

        if (prompt == null || prompt.trim().isEmpty())
        {
            prompt = "SPIN THE WHEEL";
        }

        FontMetrics titleMetrics = g.getFontMetrics();

        g.drawString(
                prompt,
                (WIDTH - titleMetrics.stringWidth(prompt)) / 2,
                23
        );

        // Wheel.
        drawWheel(g);

        // Winner information.
        g.setColor(Color.WHITE);

        g.setFont(new Font("Arial", Font.BOLD, 12));

        String displayWinner = spinning
                ? "Spinning..."
                : winner;

        if (displayWinner.length() > 38)
        {
            displayWinner =
                    displayWinner.substring(0, 35) + "...";
        }

        g.drawString(displayWinner, 15, 275);

        // Round progress.
        if (roundActive)
        {
            g.setColor(new Color(255, 215, 0));

            g.drawString(
                    "Selected: "
                            + roundWinners.size()
                            + "/"
                            + targetWinnerCount,
                    205,
                    275
            );
        }

        // Spin button.
        drawButton(
                g,
                SPIN_BUTTON,
                spinning ? "SPINNING..." : "SPIN",
                new Color(39, 174, 96)
        );

        // Entry management buttons.
        drawButton(
                g,
                ADD_BUTTON,
                "ADD",
                new Color(52, 152, 219)
        );

        drawButton(
                g,
                REMOVE_BUTTON,
                "REMOVE LAST",
                new Color(192, 57, 43)
        );

        drawButton(
                g,
                RESET_BUTTON,
                "RESET",
                new Color(142, 68, 173)
        );

        // Confetti celebration.
        updateConfetti(g);

        g.dispose();

        return new Dimension(
                (int) Math.ceil(WIDTH * scale),
                (int) Math.ceil(HEIGHT * scale)
        );
    }

    // --------------------------------------------------
    // BUTTON DRAWING
    // --------------------------------------------------

    private void drawButton(
            Graphics2D graphics,
            Rectangle bounds,
            String text,
            Color color
    )
    {
        graphics.setColor(color);

        graphics.fillRoundRect(
                bounds.x,
                bounds.y,
                bounds.width,
                bounds.height,
                8,
                8
        );

        graphics.setColor(Color.WHITE);

        graphics.setFont(
                new Font("Arial", Font.BOLD, 11)
        );

        FontMetrics metrics = graphics.getFontMetrics();

        graphics.drawString(
                text,
                bounds.x
                        + (bounds.width - metrics.stringWidth(text)) / 2,
                bounds.y + 17
        );
    }

    // --------------------------------------------------
    // WHEEL DRAWING
    // --------------------------------------------------

    private void drawWheel(Graphics2D graphics)
    {
        List<String> options = getDisplayOptions();

        if (options.isEmpty())
        {
            graphics.setColor(Color.WHITE);

            graphics.drawString(
                    "Add entries to begin!",
                    85,
                    CENTER_Y
            );

            return;
        }

        if (options.size() == 1)
        {
            graphics.setColor(Color.WHITE);

            graphics.drawString(
                    "Add another entry to spin!",
                    65,
                    CENTER_Y
            );

            return;
        }

        Graphics2D wheelGraphics =
                (Graphics2D) graphics.create();

        wheelGraphics.rotate(
                Math.toRadians(rotation),
                CENTER_X,
                CENTER_Y
        );

        double segmentAngle = 360.0 / options.size();

        for (int i = 0; i < options.size(); i++)
        {
            double startAngle =
                    90 + segmentAngle / 2.0 - i * segmentAngle;

            Arc2D.Double segment = new Arc2D.Double(
                    CENTER_X - RADIUS,
                    CENTER_Y - RADIUS,
                    RADIUS * 2,
                    RADIUS * 2,
                    startAngle,
                    -segmentAngle,
                    Arc2D.PIE
            );

            wheelGraphics.setColor(
                    wheelColors[i % wheelColors.length]
            );

            wheelGraphics.fill(segment);

            wheelGraphics.setColor(Color.WHITE);

            wheelGraphics.draw(segment);

            drawSegmentName(
                    wheelGraphics,
                    options.get(i),
                    90 - i * segmentAngle,
                    options.size()
            );
        }

        wheelGraphics.dispose();

        // Outer border.
        graphics.setColor(Color.WHITE);

        graphics.drawOval(
                CENTER_X - RADIUS,
                CENTER_Y - RADIUS,
                RADIUS * 2,
                RADIUS * 2
        );

        // Fixed pointer.
        Polygon pointer = new Polygon();

        pointer.addPoint(
                CENTER_X,
                CENTER_Y - RADIUS + 15
        );

        pointer.addPoint(
                CENTER_X - 12,
                CENTER_Y - RADIUS - 8
        );

        pointer.addPoint(
                CENTER_X + 12,
                CENTER_Y - RADIUS - 8
        );

        graphics.setColor(Color.WHITE);

        graphics.fillPolygon(pointer);

        graphics.setColor(Color.BLACK);

        graphics.drawPolygon(pointer);

        // Center hub.
        graphics.setColor(Color.WHITE);

        graphics.fillOval(
                CENTER_X - 9,
                CENTER_Y - 9,
                18,
                18
        );

        graphics.setColor(Color.BLACK);

        graphics.drawOval(
                CENTER_X - 9,
                CENTER_Y - 9,
                18,
                18
        );
    }

    private void drawSegmentName(
            Graphics2D graphics,
            String name,
            double angle,
            int segmentCount
    )
    {
        double radians = Math.toRadians(angle);

        int textRadius = RADIUS * 60 / 100;

        int x = CENTER_X
                + (int) (Math.cos(radians) * textRadius);

        int y = CENTER_Y
                - (int) (Math.sin(radians) * textRadius);

        int fontSize = segmentCount > 12
                ? 8
                : segmentCount > 8 ? 9 : 11;

        Graphics2D textGraphics =
                (Graphics2D) graphics.create();

        textGraphics.setFont(
                new Font("Arial", Font.BOLD, fontSize)
        );

        FontMetrics metrics = textGraphics.getFontMetrics();

        String displayName = name;

        int maxWidth = segmentCount > 8 ? 45 : 65;

        while (displayName.length() > 3
                && metrics.stringWidth(displayName) > maxWidth)
        {
            displayName = displayName.substring(
                    0,
                    displayName.length() - 1
            );
        }

        if (!displayName.equals(name))
        {
            displayName += "...";
        }

        int textWidth = metrics.stringWidth(displayName);

        textGraphics.setColor(Color.BLACK);

        textGraphics.drawString(
                displayName,
                x - textWidth / 2 + 1,
                y + 1
        );

        textGraphics.setColor(Color.WHITE);

        textGraphics.drawString(
                displayName,
                x - textWidth / 2,
                y
        );

        textGraphics.dispose();
    }
}
