package sk.upjs.loadmaster;

// Vozidlo a rozmery jeho nákladného priestoru (cm) a maximálna nosnosť (kg).
// Polohy náprav sú v cm od prednej steny nákladného priestoru (záporné číslo = pred ním, pod kabínou).
// Maximálne zaťaženia náprav sú len pre náklad (bez hmotnosti samotného vozidla) – orientačné hodnoty.
public class Truck {

    private String name;
    private int length;
    private int width;
    private int height;
    private double maxWeight;
    private int frontAxle;
    private int rearAxle;
    private double maxFrontAxleLoad;
    private double maxRearAxleLoad;

    public Truck(String name, int length, int width, int height, double maxWeight,
                 int frontAxle, int rearAxle, double maxFrontAxleLoad, double maxRearAxleLoad) {
        this.name = name;
        this.length = length;
        this.width = width;
        this.height = height;
        this.maxWeight = maxWeight;
        this.frontAxle = frontAxle;
        this.rearAxle = rearAxle;
        this.maxFrontAxleLoad = maxFrontAxleLoad;
        this.maxRearAxleLoad = maxRearAxleLoad;
    }

    public double getVolume() {
        return (double) length * width * height / 1_000_000;
    }

    public String getName() {
        return name;
    }

    public int getLength() {
        return length;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public double getMaxWeight() {
        return maxWeight;
    }

    public int getFrontAxle() {
        return frontAxle;
    }

    public int getRearAxle() {
        return rearAxle;
    }

    public double getMaxFrontAxleLoad() {
        return maxFrontAxleLoad;
    }

    public double getMaxRearAxleLoad() {
        return maxRearAxleLoad;
    }

    // Toto sa zobrazí v ComboBoxe
    @Override
    public String toString() {
        return name;
    }
}
