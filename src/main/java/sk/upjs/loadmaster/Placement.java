package sk.upjs.loadmaster;

// Kde presne leží jedna krabica v nákladnom priestore.
// Súradnice sú v cm:
//   x – od kabíny smerom k zadným dverám
//   y – od ľavej steny k pravej
//   z – od podlahy nahor
// length a width môžu byť oproti krabici vymenené, ak ju algoritmus otočil o 90°.
public class Placement {

    private Box box;
    private int x;
    private int y;
    private int z;
    private int length;
    private int width;
    private int height;

    public Placement(Box box, int x, int y, int z, int length, int width, int height) {
        this.box = box;
        this.x = x;
        this.y = y;
        this.z = z;
        this.length = length;
        this.width = width;
        this.height = height;
    }

    public Box getBox() {
        return box;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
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

    // Bol box otočený o 90°?
    public boolean isRotated() {
        return length != box.getLength();
    }
}
