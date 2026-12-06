package sk.upjs.loadmaster;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.canvas.Canvas;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

public class MainController {

    // --- tmavý / svetlý režim ---
    @FXML private Button themeButton;
    private boolean darkMode = false;

    // --- výber vozidla ---
    @FXML private ComboBox<Truck> truckComboBox;
    @FXML private Label truckInfoLabel;

    // --- formulár na pridanie krabice ---
    @FXML private TextField nameField;
    @FXML private TextField lengthField;
    @FXML private TextField widthField;
    @FXML private TextField heightField;
    @FXML private TextField weightField;
    @FXML private TextField stopField;
    @FXML private CheckBox stackableCheckBox;

    // --- tabuľka nákladu ---
    @FXML private TableView<Box> boxTable;
    @FXML private TableColumn<Box, String> nameColumn;
    @FXML private TableColumn<Box, Integer> lengthColumn;
    @FXML private TableColumn<Box, Integer> widthColumn;
    @FXML private TableColumn<Box, Integer> heightColumn;
    @FXML private TableColumn<Box, Double> weightColumn;
    @FXML private TableColumn<Box, Integer> stopColumn;
    @FXML private TableColumn<Box, String> stackableColumn;

    // --- súhrn ---
    @FXML private Label countLabel;
    @FXML private Label weightLabel;
    @FXML private Label volumeLabel;
    @FXML private Label tooBigLabel;

    // --- plán nakládky ---
    @FXML private Pane topPane;
    @FXML private Pane sidePane;
    @FXML private Canvas topCanvas;
    @FXML private Canvas sideCanvas;
    @FXML private Label floorLabel;
    @FXML private Label ldmLabel;
    @FXML private Label notPlacedLabel;
    @FXML private Label cogLabel;
    @FXML private Label frontAxleLabel;
    @FXML private Label rearAxleLabel;
    @FXML private HBox legendBox;

    // --- 3D pohľad ---
    @FXML private Pane view3dPane;
    private Truck3DView view3d;

    private LoadPlanner planner = new LoadPlanner();

    private ObservableList<Box> boxes = FXCollections.observableArrayList();

    // Spustí sa automaticky po načítaní FXML
    @FXML
    private void initialize() {
        // Prednastavené typy vozidiel
        // názov, dĺžka, šírka, výška, nosnosť, predná náprava, zadná náprava, max. predná, max. zadná (orientačne)
        truckComboBox.getItems().add(new Truck("Dodávka do 3,5 t", 420, 205, 190, 1200, -90, 280, 500, 900));
        truckComboBox.getItems().add(new Truck("Nákladné auto 12 t", 720, 245, 260, 5500, -150, 450, 2200, 4000));
        truckComboBox.getItems().add(new Truck("Kamión s návesom 13,6 m", 1360, 245, 270, 24000, 120, 1050, 11000, 18000));
        truckComboBox.getSelectionModel().select(0);

        // Prepojenie stĺpcov s getrami v triede Box (napr. "length" -> getLength())
        nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
        lengthColumn.setCellValueFactory(new PropertyValueFactory<>("length"));
        widthColumn.setCellValueFactory(new PropertyValueFactory<>("width"));
        heightColumn.setCellValueFactory(new PropertyValueFactory<>("height"));
        weightColumn.setCellValueFactory(new PropertyValueFactory<>("weight"));
        stopColumn.setCellValueFactory(new PropertyValueFactory<>("stop"));
        stackableColumn.setCellValueFactory(new PropertyValueFactory<>("stackableText"));

        // Hmotnosť v tabuľke rovnako ako v súhrne: s čiarkou a bez ",0" pri celých číslach
        weightColumn.setCellFactory(column -> new TableCell<Box, Double>() {
            @Override
            protected void updateItem(Double weight, boolean empty) {
                super.updateItem(weight, empty);
                if (empty || weight == null) {
                    setText(null);
                } else {
                    setText(formatWeight(weight));
                }
            }
        });

        // Riadok s krabicou, ktorá sa nezmestí do vybraného vozidla, bude červený
        boxTable.setRowFactory(table -> new TableRow<Box>() {
            @Override
            protected void updateItem(Box box, boolean empty) {
                super.updateItem(box, empty);
                getStyleClass().removeAll("too-big", "not-placed");
                if (empty || box == null) {
                    return;
                }
                if (!box.fitsInto(truckComboBox.getValue())) {
                    getStyleClass().add("too-big");
                } else if (planner.getNotPlaced().contains(box)) {
                    getStyleClass().add("not-placed");
                }
            }
        });

        boxTable.setItems(boxes);

        // Plátno sa natiahne na veľkosť panela a pri zmene veľkosti okna sa plán prekreslí
        topCanvas.widthProperty().bind(topPane.widthProperty());
        topCanvas.heightProperty().bind(topPane.heightProperty());
        sideCanvas.widthProperty().bind(sidePane.widthProperty());
        sideCanvas.heightProperty().bind(sidePane.heightProperty());
        topCanvas.widthProperty().addListener((observable, oldValue, newValue) -> drawPlan());
        topCanvas.heightProperty().addListener((observable, oldValue, newValue) -> drawPlan());
        sideCanvas.widthProperty().addListener((observable, oldValue, newValue) -> drawPlan());
        sideCanvas.heightProperty().addListener((observable, oldValue, newValue) -> drawPlan());

        view3d = new Truck3DView(view3dPane);
        view3d.resetView(truckComboBox.getValue());

        stackableCheckBox.setSelected(true);
        stopField.setText("1");

        updateSummary();
    }

    @FXML
    private void onTruckChanged() {
        updateSummary();
        if (view3d != null) { // pri štarte sa volá skôr, ako 3D pohľad existuje
            view3d.resetView(truckComboBox.getValue());
        }
        boxTable.refresh(); // prekreslí riadky, aby sa obnovilo červené zvýraznenie

        // Zoznam krabíc, ktoré sa do nového vozidla nezmestia
        Truck truck = truckComboBox.getValue();
        String tooBigNames = "";
        for (int i = 0; i < boxes.size(); i++) {
            if (!boxes.get(i).fitsInto(truck)) {
                tooBigNames = tooBigNames + "\n• " + boxes.get(i).getName();
            }
        }
        if (!tooBigNames.isEmpty()) {
            showError("Tieto položky sa nezmestia do vozidla „" + truck.getName() + "“:" + tooBigNames
                    + "\n\nOdstráň ich alebo vyber väčšie vozidlo.");
        }
    }

    @FXML
    private void onAddBox() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            showError("Zadaj názov krabice.");
            return;
        }

        int length;
        int width;
        int height;
        double weight;
        int stop;
        try {
            length = Integer.parseInt(lengthField.getText().trim());
            width = Integer.parseInt(widthField.getText().trim());
            height = Integer.parseInt(heightField.getText().trim());
            weight = Double.parseDouble(weightField.getText().trim().replace(',', '.'));
            stop = Integer.parseInt(stopField.getText().trim());
        } catch (NumberFormatException e) {
            showError("Rozmery, hmotnosť a zastávka musia byť čísla.");
            return;
        }

        if (length <= 0 || width <= 0 || height <= 0 || weight <= 0 || stop <= 0) {
            showError("Všetky čísla musia byť väčšie ako 0.");
            return;
        }

        // Kontrola, či sa krabica vôbec zmestí do vozidla (zatiaľ bez otáčania)
        Box box = new Box(name, length, width, height, weight, stop, stackableCheckBox.isSelected());
        if (!box.fitsInto(truckComboBox.getValue())) {
            showError("Krabica je väčšia ako nákladný priestor vozidla.");
            return;
        }

        boxes.add(box);
        clearForm();
        updateSummary();
    }

    // Naplní ukážkový náklad (rozvoz pre 3 zastávky) a vyberie nákladné auto 12 t
    @FXML
    private void onDemoData() {
        boxes.clear();
        boxes.add(new Box("Paleta – nápoje", 120, 80, 140, 520, 1, false));
        boxes.add(new Box("Paleta – nápoje 2", 120, 80, 140, 520, 1, false));
        boxes.add(new Box("Elektronika", 60, 40, 40, 15.5, 1, false));
        boxes.add(new Box("Paleta – drogéria", 120, 80, 110, 280, 2, true));
        boxes.add(new Box("Paleta – drogéria 2", 120, 80, 110, 280, 2, true));
        boxes.add(new Box("Oblečenie", 80, 60, 60, 40, 2, true));
        boxes.add(new Box("Oblečenie 2", 80, 60, 60, 40, 2, true));
        boxes.add(new Box("Rozmerný stroj", 200, 120, 150, 650, 3, false));
        boxes.add(new Box("Paleta – stavebniny", 120, 100, 90, 900, 3, true));
        boxes.add(new Box("Pneumatiky", 100, 100, 80, 200, 3, true));
        boxes.add(new Box("Chladnička", 70, 70, 180, 85, 3, false));
        boxes.add(new Box("Práčka", 60, 60, 85, 70, 3, false));

        truckComboBox.getSelectionModel().select(1); // spustí aj onTruckChanged
        updateSummary();
        boxTable.refresh();
    }

    @FXML
    private void onRemoveBox() {
        Box selected = boxTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Najprv vyber krabicu v tabuľke.");
            return;
        }
        boxes.remove(selected);
        updateSummary();
    }

    @FXML
    private void onClearAll() {
        boxes.clear();
        updateSummary();
    }

    // Prepočíta súhrn: počet, celková hmotnosť a objem oproti kapacite vozidla
    private void updateSummary() {
        Truck truck = truckComboBox.getValue();

        double totalWeight = 0;
        double totalVolume = 0;
        int tooBigCount = 0;
        for (int i = 0; i < boxes.size(); i++) {
            totalWeight = totalWeight + boxes.get(i).getWeight();
            totalVolume = totalVolume + boxes.get(i).getVolume();
            if (!boxes.get(i).fitsInto(truck)) {
                tooBigCount++;
            }
        }

        double weightPercent = totalWeight / truck.getMaxWeight() * 100;
        double volumePercent = totalVolume / truck.getVolume() * 100;

        truckInfoLabel.setText(String.format("Priestor: %d × %d × %d cm  |  objem %.1f m³  |  nosnosť %.0f kg",
                truck.getLength(), truck.getWidth(), truck.getHeight(), truck.getVolume(), truck.getMaxWeight()));
        countLabel.setText("Počet kusov: " + boxes.size());
        weightLabel.setText(String.format("Hmotnosť: %s / %.0f kg (%.1f %%)", formatWeight(totalWeight), truck.getMaxWeight(), weightPercent));
        volumeLabel.setText(String.format("Objem: %.2f / %.1f m³ (%.1f %%)", totalVolume, truck.getVolume(), volumePercent));

        // Červená farba, ak je vozidlo preťažené.
        // Najprv triedu "warning" odstránime, aby sa nepridala viackrát.
        weightLabel.getStyleClass().removeAll("warning");
        volumeLabel.getStyleClass().removeAll("warning");
        if (totalWeight > truck.getMaxWeight()) {
            weightLabel.getStyleClass().add("warning");
        }
        if (totalVolume > truck.getVolume()) {
            volumeLabel.getStyleClass().add("warning");
        }

        // Naplánujeme rozmiestnenie a prekreslíme plán
        planner.plan(boxes, truck);
        drawPlan();
        if (view3d != null) {
            view3d.update(truck, planner.getPlacements());
        }
        floorLabel.setText(String.format("Využitie podlahy: %.1f %%", planner.getFloorUsagePercent(truck)));
        ldmLabel.setText(String.format("Ložné metre: %.2f m", planner.getLoadingMeters()));
        updateAxleLabels(truck);

        // Krabice, ktoré sa zmestia samostatne, ale už pre ne nezostalo miesto
        int notPlacedCount = planner.getNotPlaced().size() - tooBigCount;
        if (notPlacedCount > 0) {
            notPlacedLabel.setText("Nevošlo sa do plánu: " + notPlacedCount + " ks");
        } else {
            notPlacedLabel.setText("");
        }
        boxTable.refresh();

        // Počet krabíc, ktoré sa do vozidla nezmestia (zobrazí sa len ak nejaké sú)
        if (tooBigCount > 0) {
            tooBigLabel.setText("Nezmestí sa: " + tooBigCount + " ks");
        } else {
            tooBigLabel.setText("");
        }
    }

    // Prepína tmavý a svetlý režim: pridá alebo odoberie súbor dark.css,
    // ktorý prekryje farby zo style.css. Plátna a 3D scénu treba prekresliť zvlášť.
    @FXML
    private void onToggleTheme() {
        darkMode = !darkMode;
        Scene scene = themeButton.getScene();
        String darkCss = getClass().getResource("dark.css").toExternalForm();
        if (darkMode) {
            scene.getStylesheets().add(darkCss);
            themeButton.setText("☀  Svetlý režim");
        } else {
            scene.getStylesheets().remove(darkCss);
            themeButton.setText("☾  Tmavý režim");
        }
        TruckView.setDarkMode(darkMode);
        view3d.setDarkMode(darkMode);
        updateSummary(); // prekreslí plán aj 3D pohľad
    }

    @FXML
    private void onReset3dView() {
        view3d.resetView(truckComboBox.getValue());
    }

    // Ťažisko a zaťaženie náprav, červenou ak je náprava preťažená
    private void updateAxleLabels(Truck truck) {
        if (planner.getPlacements().isEmpty()) {
            cogLabel.setText("Ťažisko: –");
            frontAxleLabel.setText("");
            rearAxleLabel.setText("");
            return;
        }
        double cog = planner.getCenterOfGravityX();
        double cogPercent = cog / truck.getLength() * 100;
        double front = planner.getFrontAxleLoad(truck);
        double rear = planner.getRearAxleLoad(truck);

        cogLabel.setText(String.format("Ťažisko: %.2f m od kabíny (%.0f %%)", cog / 100, cogPercent));
        frontAxleLabel.setText(String.format("Predná náprava: %.0f / %.0f kg", front, truck.getMaxFrontAxleLoad()));
        rearAxleLabel.setText(String.format("Zadná náprava: %.0f / %.0f kg", rear, truck.getMaxRearAxleLoad()));

        frontAxleLabel.getStyleClass().removeAll("warning");
        rearAxleLabel.getStyleClass().removeAll("warning");
        if (front > truck.getMaxFrontAxleLoad()) {
            frontAxleLabel.getStyleClass().add("warning");
        }
        if (rear > truck.getMaxRearAxleLoad()) {
            rearAxleLabel.getStyleClass().add("warning");
        }
    }

    // Nakreslí oba pohľady a legendu farieb podľa zastávok
    private void drawPlan() {
        Truck truck = truckComboBox.getValue();
        if (truck == null || topCanvas.getWidth() == 0) {
            return;
        }
        TruckView.drawTopView(topCanvas, truck, planner.getPlacements());
        TruckView.drawSideView(sideCanvas, truck, planner.getPlacements());
        if (!planner.getPlacements().isEmpty()) {
            TruckView.drawCenterOfGravity(sideCanvas, truck, planner.getCenterOfGravityX());
        }

        // Legenda: zastávky, ktoré sú v náklade, od najmenšej
        legendBox.getChildren().clear();
        int maxStop = 0;
        for (int i = 0; i < boxes.size(); i++) {
            if (boxes.get(i).getStop() > maxStop) {
                maxStop = boxes.get(i).getStop();
            }
        }
        for (int stop = 1; stop <= maxStop; stop++) {
            boolean used = false;
            for (int i = 0; i < boxes.size(); i++) {
                if (boxes.get(i).getStop() == stop) {
                    used = true;
                }
            }
            if (used) {
                Rectangle colorSquare = new Rectangle(14, 14, TruckView.getStopColor(stop));
                Label label = new Label("Zastávka " + stop, colorSquare);
                legendBox.getChildren().add(label);
            }
        }
    }

    // 250.0 -> "250", 15.5 -> "15,5"
    private String formatWeight(double weight) {
        if (weight == Math.floor(weight)) {
            return String.format("%.0f", weight);
        }
        return String.format("%.1f", weight);
    }

    private void clearForm() {
        nameField.clear();
        lengthField.clear();
        widthField.clear();
        heightField.clear();
        weightField.clear();
        nameField.requestFocus();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Chyba");
        alert.setHeaderText(null);
        alert.setContentText(message);
        // okno sa prispôsobí dĺžke textu, aby sa text neorezal
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alert.showAndWait();
    }
}
