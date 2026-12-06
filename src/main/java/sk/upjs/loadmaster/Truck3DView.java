package sk.upjs.loadmaster;

import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.transform.Rotate;

import java.util.List;

// 3D pohľad na nákladný priestor.
// Ovládanie: ťahanie myšou = otáčanie, koliesko myši = priblíženie / oddialenie.
//
// Pozor na súradnice: v JavaFX 3D ide os Y smerom DOLE. Preto:
//   x nášho plánu (dĺžka)  -> X v 3D
//   z nášho plánu (výška)  -> -Y v 3D (nahor)
//   y nášho plánu (šírka)  -> Z v 3D
// Pozn.: javafx.scene.shape.Box je 3D kváder, nie naša trieda Box – preto ju píšeme celým menom.
public class Truck3DView {

    private static final double START_ANGLE_X = 25;
    private static final double START_ANGLE_Y = -35;

    private Group content = new Group();     // krabice a obrys vozidla
    private Group world = new Group();       // všetko, čo sa otáča
    private Rotate rotateX = new Rotate(START_ANGLE_X, Rotate.X_AXIS);
    private Rotate rotateY = new Rotate(START_ANGLE_Y, Rotate.Y_AXIS);
    private PerspectiveCamera camera = new PerspectiveCamera(true);

    private double lastMouseX;
    private double lastMouseY;
    private double cameraDistance = 1500;
    private SubScene subScene;
    private boolean darkMode = false;

    public Truck3DView(Pane pane) {
        world.getChildren().add(content);
        world.getTransforms().addAll(rotateX, rotateY);

        // Mäkké osvetlenie: silnejšie rozptýlené svetlo + dve slabšie bodové svetlá z opačných strán,
        // aby žiadna stena nebola úplne čierna a vrchné plochy neboli presvetlené
        AmbientLight ambient = new AmbientLight(Color.web("#a8a8a8"));
        PointLight light1 = new PointLight(Color.web("#707070"));
        light1.setTranslateX(-1500);
        light1.setTranslateY(-2000);
        light1.setTranslateZ(-2000);
        PointLight light2 = new PointLight(Color.web("#505050"));
        light2.setTranslateX(1500);
        light2.setTranslateY(-1000);
        light2.setTranslateZ(2000);

        Group root = new Group(world, ambient, light1, light2);

        camera.setNearClip(1);
        camera.setFarClip(20000);
        camera.setTranslateZ(-cameraDistance);

        subScene = new SubScene(root, 400, 300, true, SceneAntialiasing.BALANCED);
        subScene.setFill(Color.web("#eef1f5"));
        subScene.setCamera(camera);
        subScene.widthProperty().bind(pane.widthProperty());
        subScene.heightProperty().bind(pane.heightProperty());
        pane.getChildren().add(subScene);

        // Otáčanie myšou
        subScene.setOnMousePressed(event -> {
            lastMouseX = event.getSceneX();
            lastMouseY = event.getSceneY();
        });
        subScene.setOnMouseDragged(event -> {
            double dx = event.getSceneX() - lastMouseX;
            double dy = event.getSceneY() - lastMouseY;
            rotateY.setAngle(rotateY.getAngle() + dx * 0.4);
            double newX = rotateX.getAngle() - dy * 0.4;
            // nedovolíme pozerať sa spod podlahy (uhol 0 = zboku, 90 = priamo zhora)
            if (newX < 0) {
                newX = 0;
            }
            if (newX > 90) {
                newX = 90;
            }
            rotateX.setAngle(newX);
            lastMouseX = event.getSceneX();
            lastMouseY = event.getSceneY();
        });

        // Priblíženie kolieskom
        subScene.setOnScroll(event -> {
            cameraDistance = cameraDistance - event.getDeltaY() * 3;
            if (cameraDistance < 200) {
                cameraDistance = 200;
            }
            if (cameraDistance > 6000) {
                cameraDistance = 6000;
            }
            camera.setTranslateZ(-cameraDistance);
        });
    }

    public void setDarkMode(boolean dark) {
        darkMode = dark;
        if (dark) {
            subScene.setFill(Color.web("#1b1f26"));
        } else {
            subScene.setFill(Color.web("#eef1f5"));
        }
    }

    // Vráti pohľad do pôvodnej polohy
    public void resetView(Truck truck) {
        rotateX.setAngle(START_ANGLE_X);
        rotateY.setAngle(START_ANGLE_Y);
        cameraDistance = truck.getLength() * 1.6 + 400;
        camera.setTranslateZ(-cameraDistance);
    }

    // Prekreslí nákladný priestor a všetky krabice
    public void update(Truck truck, List<Placement> placements) {
        content.getChildren().clear();

        // Posunieme celý náklad tak, aby bol stred nákladného priestoru v bode (0,0,0)
        // – potom sa otáča okolo svojho stredu.
        content.setTranslateX(-truck.getLength() / 2.0);
        content.setTranslateY(truck.getHeight() / 2.0);
        content.setTranslateZ(-truck.getWidth() / 2.0);

        drawTruck(truck);

        for (int i = 0; i < placements.size(); i++) {
            Placement p = placements.get(i);
            // o 2 cm menšie, aby boli medzi krabicami vidieť medzery
            javafx.scene.shape.Box cube = new javafx.scene.shape.Box(
                    p.getLength() - 2, p.getHeight() - 2, p.getWidth() - 2);
            // Box v JavaFX má stred v bode translate, preto pridávame polovicu rozmeru
            cube.setTranslateX(p.getX() + p.getLength() / 2.0);
            cube.setTranslateY(-(p.getZ() + p.getHeight() / 2.0));
            cube.setTranslateZ(p.getY() + p.getWidth() / 2.0);

            Color color = TruckView.getStopColor(p.getBox().getStop());
            PhongMaterial material = new PhongMaterial(color);
            material.setSpecularColor(Color.web("#202020")); // takmer bez lesku
            cube.setMaterial(material);
            content.getChildren().add(cube);
        }
    }

    // Podlaha, kabína a hrany nákladného priestoru
    private void drawTruck(Truck truck) {
        int length = truck.getLength();
        int width = truck.getWidth();
        int height = truck.getHeight();

        // podlaha
        javafx.scene.shape.Box floor = new javafx.scene.shape.Box(length, 4, width);
        floor.setTranslateX(length / 2.0);
        floor.setTranslateY(2);
        floor.setTranslateZ(width / 2.0);
        floor.setMaterial(new PhongMaterial(darkMode ? Color.web("#3a4250") : Color.web("#c3cbd5")));
        content.getChildren().add(floor);

        // kabína (tmavý blok pred prednou stenou)
        javafx.scene.shape.Box cabin = new javafx.scene.shape.Box(120, height * 0.8, width);
        cabin.setTranslateX(-60 - 10);
        cabin.setTranslateY(-height * 0.4);
        cabin.setTranslateZ(width / 2.0);
        cabin.setMaterial(new PhongMaterial(Color.web("#3b5b9a")));
        content.getChildren().add(cabin);

        // 12 hrán kvádra ako tenké tyčky
        PhongMaterial edgeMaterial = new PhongMaterial(darkMode ? Color.web("#8fb3ff") : Color.web("#1f3864"));
        double t = 3; // hrúbka hrany
        double[] ys = {0, -height};
        double[] zs = {0, width};
        double[] xs = {0, length};
        // hrany v smere dĺžky
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                addEdge(length, t, t, length / 2.0, ys[i], zs[j], edgeMaterial);
            }
        }
        // hrany v smere šírky
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                addEdge(t, t, width, xs[i], ys[j], width / 2.0, edgeMaterial);
            }
        }
        // zvislé hrany
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                addEdge(t, height, t, xs[i], -height / 2.0, zs[j], edgeMaterial);
            }
        }
    }

    private void addEdge(double w, double h, double d, double x, double y, double z, PhongMaterial material) {
        javafx.scene.shape.Box edge = new javafx.scene.shape.Box(w, h, d);
        edge.setTranslateX(x);
        edge.setTranslateY(y);
        edge.setTranslateZ(z);
        edge.setMaterial(material);
        content.getChildren().add(edge);
    }
}
