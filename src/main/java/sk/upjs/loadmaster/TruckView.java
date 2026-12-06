package sk.upjs.loadmaster;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.List;

// Kreslenie plánu nakládky: pohľad zhora a pohľad zboku.
// Farba krabice = číslo zastávky.
public class TruckView {

    private static final Color[] STOP_COLORS = {
            Color.web("#4e79a7"), Color.web("#f28e2b"), Color.web("#59a14f"), Color.web("#e15759"),
            Color.web("#76b7b2"), Color.web("#edc948"), Color.web("#b07aa1"), Color.web("#9c755f")
    };

    private static final int MARGIN = 30;

    // Farby pre svetlý / tmavý režim
    private static boolean darkMode = false;

    public static void setDarkMode(boolean dark) {
        darkMode = dark;
    }

    private static Color areaColor() {
        if (darkMode) {
            return Color.web("#262c36");
        }
        return Color.web("#eef1f5");
    }

    private static Color lineColor() {
        if (darkMode) {
            return Color.web("#8fb3ff");
        }
        return Color.web("#1f3864");
    }

    private static Color redColor() {
        if (darkMode) {
            return Color.web("#ff6b6b");
        }
        return Color.web("#c00000");
    }

    public static Color getStopColor(int stop) {
        return STOP_COLORS[(stop - 1) % STOP_COLORS.length];
    }

    // Pohľad zhora: vodorovne dĺžka (kabína vľavo, dvere vpravo), zvisle šírka
    public static void drawTopView(Canvas canvas, Truck truck, List<Placement> placements) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double scale = getScale(canvas, truck.getLength(), truck.getWidth());
        drawTruckOutline(g, canvas, truck.getLength(), truck.getWidth(), scale, "Pohľad zhora");

        // Kreslíme od najnižších po najvyššie, aby bola navrchu vidieť horná krabica
        for (int level = 0; level <= truck.getHeight(); level++) {
            for (int i = 0; i < placements.size(); i++) {
                Placement p = placements.get(i);
                if (p.getZ() == level) {
                    double x = MARGIN + p.getX() * scale;
                    double y = MARGIN + p.getY() * scale;
                    drawBox(g, x, y, p.getLength() * scale, p.getWidth() * scale, p);
                }
            }
        }
    }

    // Pohľad zboku: vodorovne dĺžka, zvisle výška (podlaha dole)
    public static void drawSideView(Canvas canvas, Truck truck, List<Placement> placements) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double scale = getScale(canvas, truck.getLength(), truck.getHeight());
        drawTruckOutline(g, canvas, truck.getLength(), truck.getHeight(), scale, "Pohľad zboku");

        // Kreslíme od zadnej steny k prednej (podľa y), aby bližšie krabice prekryli vzdialenejšie
        for (int level = truck.getWidth(); level >= 0; level--) {
            for (int i = 0; i < placements.size(); i++) {
                Placement p = placements.get(i);
                if (p.getY() == level) {
                    double x = MARGIN + p.getX() * scale;
                    double y = MARGIN + (truck.getHeight() - p.getZ() - p.getHeight()) * scale;
                    drawBox(g, x, y, p.getLength() * scale, p.getHeight() * scale, p);
                }
            }
        }
    }

    // Červená čiara = ťažisko nákladu, sivé krúžky = nápravy (ak sú pod nákladným priestorom)
    public static void drawCenterOfGravity(Canvas canvas, Truck truck, double cogX) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double scale = getScale(canvas, truck.getLength(), truck.getHeight());
        double floorY = MARGIN + truck.getHeight() * scale;

        // nápravy
        g.setFill(darkMode ? Color.web("#9aa3ad") : Color.web("#555555"));
        int[] axles = {truck.getFrontAxle(), truck.getRearAxle()};
        for (int i = 0; i < axles.length; i++) {
            if (axles[i] >= 0 && axles[i] <= truck.getLength()) {
                double ax = MARGIN + axles[i] * scale;
                g.fillOval(ax - 9, floorY + 2, 18, 18);
            }
        }

        // ťažisko
        double x = MARGIN + cogX * scale;
        g.setStroke(redColor());
        g.setLineWidth(2);
        g.setLineDashes(6, 4);
        g.strokeLine(x, MARGIN, x, floorY);
        g.setLineDashes(null);
        g.setFill(redColor());
        g.fillPolygon(new double[]{x - 7, x + 7, x}, new double[]{floorY + 12, floorY + 12, floorY}, 3);
        g.setFont(Font.font(11));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.TOP);
        g.fillText("ťažisko", x, floorY + 13);
    }

    private static double getScale(Canvas canvas, int realWidth, int realHeight) {
        double scaleX = (canvas.getWidth() - 2 * MARGIN) / realWidth;
        double scaleY = (canvas.getHeight() - 2 * MARGIN) / realHeight;
        return Math.min(scaleX, scaleY);
    }

    private static void drawTruckOutline(GraphicsContext g, Canvas canvas, int realWidth, int realHeight,
                                         double scale, String title) {
        g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());

        double w = realWidth * scale;
        double h = realHeight * scale;

        g.setFill(areaColor());
        g.fillRect(MARGIN, MARGIN, w, h);
        g.setStroke(lineColor());
        g.setLineWidth(2);
        g.strokeRect(MARGIN, MARGIN, w, h);

        // kabína vľavo, dvere vpravo
        g.setFill(lineColor());
        g.fillRect(MARGIN - 8, MARGIN, 8, h);

        g.setFont(Font.font(12));
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.BOTTOM);
        g.fillText(title, MARGIN, MARGIN - 6);
        g.setTextAlign(TextAlignment.RIGHT);
        g.fillText("kabína ◀   ▶ dvere", MARGIN + w, MARGIN - 6);
    }

    private static void drawBox(GraphicsContext g, double x, double y, double w, double h, Placement p) {
        g.setFill(getStopColor(p.getBox().getStop()));
        g.fillRect(x, y, w, h);
        g.setStroke(Color.WHITE);
        g.setLineWidth(1.5);
        g.strokeRect(x, y, w, h);

        // Krabica, na ktorú sa nesmie ukladať: preškrtnutý roh
        if (!p.getBox().isStackable()) {
            g.strokeLine(x, y, x + Math.min(w, h) / 3, y + Math.min(w, h) / 3);
        }

        // Názov, ak sa zmestí
        if (w > 40 && h > 16) {
            g.setFill(Color.WHITE);
            g.setFont(Font.font(11));
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);
            String text = p.getBox().getName();
            int maxChars = (int) (w / 7);
            if (text.length() > maxChars) {
                text = text.substring(0, Math.max(1, maxChars - 1)) + "…";
            }
            g.fillText(text, x + w / 2, y + h / 2);
        }
    }
}
