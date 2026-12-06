package sk.upjs.loadmaster;

import java.util.ArrayList;
import java.util.List;

// Algoritmus rozmiestnenia nákladu ("bin packing" s kandidátnymi bodmi).
//
// Princíp:
// 1. Krabice zoradíme: najprv tie, ktoré sa vykladajú NAJNESKÔR (najvyššia zastávka),
//    lebo musia byť najhlbšie pri kabíne. Pri rovnakej zastávke ide väčšia krabica skôr.
// 2. Máme zoznam "kandidátnych bodov", kam sa dá krabica položiť. Na začiatku je len roh (0,0,0).
// 3. Pre každú krabicu skúsime všetky body a obe otočenia (normálne a o 90°)
//    a vyberieme najlepšie miesto: čo najbližšie ku kabíne (malé x), potom čo najnižšie (malé z),
//    potom čo najviac vľavo (malé y). Takto sa náklad ukladá po "stenách" od kabíny k dverám.
// 4. Ťažšia krabica sa nesmie položiť na ľahšiu.
// 5. Krabica nesmie byť zatarasená krabicou neskoršej zastávky (pozri isBlocked).
// 6. Po položení krabice pridáme 3 nové body: za ňu, vedľa nej a na ňu.
public class LoadPlanner {

    private List<Placement> placements = new ArrayList<>();
    private List<Box> notPlaced = new ArrayList<>();

    public void plan(List<Box> boxes, Truck truck) {
        placements.clear();
        notPlaced.clear();

        List<Box> order = new ArrayList<>(boxes);
        sortForLoading(order);

        List<int[]> points = new ArrayList<>();
        points.add(new int[]{0, 0, 0});

        for (int i = 0; i < order.size(); i++) {
            Box box = order.get(i);

            int[] bestPoint = null;
            int bestLength = 0;
            int bestWidth = 0;

            for (int p = 0; p < points.size(); p++) {
                int[] point = points.get(p);

                // rotation 0 = normálne, rotation 1 = otočená o 90° (dĺžka a šírka sa vymenia)
                for (int rotation = 0; rotation < 2; rotation++) {
                    int length = box.getLength();
                    int width = box.getWidth();
                    if (rotation == 1) {
                        length = box.getWidth();
                        width = box.getLength();
                    }

                    if (canPlace(box, point[0], point[1], point[2], length, width, truck)
                            && !isBlocked(point[0], point[1], point[2], length, width, box.getHeight(), box.getStop())) {
                        if (bestPoint == null || isBetter(point, bestPoint)) {
                            bestPoint = point;
                            bestLength = length;
                            bestWidth = width;
                        }
                    }
                }
            }

            if (bestPoint == null) {
                notPlaced.add(box);
            } else {
                int x = bestPoint[0];
                int y = bestPoint[1];
                int z = bestPoint[2];
                placements.add(new Placement(box, x, y, z, bestLength, bestWidth, box.getHeight()));

                points.add(new int[]{x + bestLength, y, z});          // za krabicu (k dverám)
                points.add(new int[]{x, y + bestWidth, z});           // vedľa krabice
                points.add(new int[]{x, y, z + box.getHeight()});     // na krabicu
            }
        }
    }

    // Dá sa krabica s týmito rozmermi položiť na bod (x, y, z)?
    private boolean canPlace(Box box, int x, int y, int z, int length, int width, Truck truck) {
        int height = box.getHeight();
        // 1. Musí byť celá vo vnútri nákladného priestoru
        if (x + length > truck.getLength() || y + width > truck.getWidth() || z + height > truck.getHeight()) {
            return false;
        }

        // 2. Nesmie sa prekrývať so žiadnou už položenou krabicou
        for (int i = 0; i < placements.size(); i++) {
            Placement other = placements.get(i);
            if (x < other.getX() + other.getLength() && other.getX() < x + length
                    && y < other.getY() + other.getWidth() && other.getY() < y + width
                    && z < other.getZ() + other.getHeight() && other.getZ() < z + height) {
                return false;
            }
        }

        // 3. Na podlahe (z = 0) je to v poriadku
        if (z == 0) {
            return true;
        }

        // 4. Ak je navrchu, musí celou spodnou plochou ležať na krabiciach,
        //    na ktoré sa dá ukladať (žiadny previs, nič na krehkom tovare)
        int supportedArea = 0;
        for (int i = 0; i < placements.size(); i++) {
            Placement below = placements.get(i);
            if (below.getZ() + below.getHeight() != z) {
                continue; // nekončí presne pod touto krabicou
            }
            int overlapX = Math.min(x + length, below.getX() + below.getLength()) - Math.max(x, below.getX());
            int overlapY = Math.min(y + width, below.getY() + below.getWidth()) - Math.max(y, below.getY());
            if (overlapX > 0 && overlapY > 0) {
                if (!below.getBox().isStackable()) {
                    return false; // pod ňou je krabica, na ktorú sa nesmie ukladať
                }
                if (below.getBox().getWeight() < box.getWeight()) {
                    return false; // ťažká krabica by rozdrvila ľahšiu pod sebou
                }
                supportedArea = supportedArea + overlapX * overlapY;
            }
        }
        return supportedArea >= length * width;
    }

    // Poradie vykládky: krabica nesmie byť "zatarasená".
    // Ak by medzi ňou a dverami (väčšie x) stála krabica s neskoršou zastávkou
    // v tom istom "pruhu" (prekrýva sa v šírke aj výške), na zastávke by sa k nej nedalo dostať.
    private boolean isBlocked(int x, int y, int z, int length, int width, int height, int stop) {
        for (int i = 0; i < placements.size(); i++) {
            Placement other = placements.get(i);
            if (other.getBox().getStop() <= stop) {
                continue; // vykladá sa skôr alebo naraz – neprekáža
            }
            boolean closerToDoor = other.getX() >= x + length;
            boolean sameLaneY = y < other.getY() + other.getWidth() && other.getY() < y + width;
            boolean sameLaneZ = z < other.getZ() + other.getHeight() && other.getZ() < z + height;
            if (closerToDoor && sameLaneY && sameLaneZ) {
                return true;
            }
        }
        return false;
    }

    // Je bod a lepší ako bod b? Poradie: menšie x, potom menšie z, potom menšie y.
    private boolean isBetter(int[] a, int[] b) {
        if (a[0] != b[0]) {
            return a[0] < b[0];
        }
        if (a[2] != b[2]) {
            return a[2] < b[2];
        }
        return a[1] < b[1];
    }

    // Jednoduché triedenie (bubble sort): najvyššia zastávka prvá, pri rovnakej zastávke väčší objem prvý
    private void sortForLoading(List<Box> list) {
        for (int i = 0; i < list.size() - 1; i++) {
            for (int j = 0; j < list.size() - 1 - i; j++) {
                Box a = list.get(j);
                Box b = list.get(j + 1);
                boolean swap = false;
                if (a.getStop() < b.getStop()) {
                    swap = true;
                } else if (a.getStop() == b.getStop() && a.getVolume() < b.getVolume()) {
                    swap = true;
                }
                if (swap) {
                    list.set(j, b);
                    list.set(j + 1, a);
                }
            }
        }
    }

    public List<Placement> getPlacements() {
        return placements;
    }

    public List<Box> getNotPlaced() {
        return notPlaced;
    }

    // Koľko % podlahy je zakrytých krabicami položenými priamo na podlahu
    public double getFloorUsagePercent(Truck truck) {
        double floorArea = 0;
        for (int i = 0; i < placements.size(); i++) {
            Placement p = placements.get(i);
            if (p.getZ() == 0) {
                floorArea = floorArea + p.getLength() * p.getWidth();
            }
        }
        return floorArea / ((double) truck.getLength() * truck.getWidth()) * 100;
    }

    // Celková hmotnosť naplánovaného nákladu
    public double getPlacedWeight() {
        double total = 0;
        for (int i = 0; i < placements.size(); i++) {
            total = total + placements.get(i).getBox().getWeight();
        }
        return total;
    }

    // Ťažisko nákladu v pozdĺžnom smere: vzdialenosť od prednej steny v cm.
    // Vážený priemer stredov krabíc: súčet (hmotnosť × stred) / celková hmotnosť
    public double getCenterOfGravityX() {
        double total = getPlacedWeight();
        if (total == 0) {
            return 0;
        }
        double sum = 0;
        for (int i = 0; i < placements.size(); i++) {
            Placement p = placements.get(i);
            double middle = p.getX() + p.getLength() / 2.0;
            sum = sum + p.getBox().getWeight() * middle;
        }
        return sum / total;
    }

    // Zaťaženie zadnej nápravy nákladom – pravidlo páky:
    // čím je ťažisko bližšie k zadnej náprave, tým viac hmotnosti nesie ona.
    public double getRearAxleLoad(Truck truck) {
        double total = getPlacedWeight();
        double distance = truck.getRearAxle() - truck.getFrontAxle();
        double rear = total * (getCenterOfGravityX() - truck.getFrontAxle()) / distance;
        if (rear < 0) {
            rear = 0;
        }
        if (rear > total) {
            rear = total;
        }
        return rear;
    }

    public double getFrontAxleLoad(Truck truck) {
        return getPlacedWeight() - getRearAxleLoad(truck);
    }

    // Ložné metre (LDM) – ako ďaleko od kabíny siaha náklad, v metroch.
    // V doprave sa podľa nich často platí cena.
    public double getLoadingMeters() {
        int maxX = 0;
        for (int i = 0; i < placements.size(); i++) {
            Placement p = placements.get(i);
            if (p.getX() + p.getLength() > maxX) {
                maxX = p.getX() + p.getLength();
            }
        }
        return maxX / 100.0;
    }
}
