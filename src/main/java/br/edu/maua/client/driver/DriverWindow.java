
package br.edu.maua.client.driver;

import br.edu.maua.client.communication.ServerClient;
import br.edu.maua.client.location.LocationProvider;
import br.edu.maua.client.location.ManualLocationProvider;
import br.edu.maua.client.util.AppIcon;
import br.edu.maua.common.protocol.Protocol;
import br.edu.maua.model.VehicleOption;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Cursor;
import java.util.Objects;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.SwingWorker;
import javax.swing.Timer;

public final class DriverWindow extends JFrame {

    private static final Color BLUE = new Color(0, 76, 153);
    private static final Color DARK_BLUE = new Color(0, 48, 105);
    private static final Color BACKGROUND = new Color(246, 248, 252);
    private static final Color BORDER = new Color(220, 228, 238);
    private static final Color TEXT = new Color(75, 90, 110);

    private final ServerClient client = new ServerClient();

    private final String token;

    private final ManualLocationProvider manualLocation =
            new ManualLocationProvider();

    private final LocationProvider locationProvider;

    private final JComboBox<VehicleOption> vehicles =
            new JComboBox<>();

    private final JComboBox<String> direction =
            new JComboBox<>(new String[]{
                    "Estação Sacomã → IMT",
                    "IMT → Estação Sacomã"
            });

    private final JComboBox<String> waitingLocation =
            new JComboBox<>(new String[]{
                    "IMT",
                    "Estação Sacomã"
            });

    private final JLabel status =
            new JLabel("Carregando estado…");

    private final JButton wait =
            new JButton("Declarar espera");

    private final JButton start =
            new JButton("Iniciar trajeto");

    private final JButton end =
            new JButton("Encerrar trajeto");

    private final JButton cancelWait =
            new JButton("Cancelar espera");

    private final JButton setLocation =
            new JButton("Informar coordenada manual");

    private final Timer locationTimer;

    private String currentStatus;
    private Long currentVehicleId;
    private Long activeTripId;
    private VehicleOption reservedVehicle;

    private boolean locationRequestInFlight;

    public DriverWindow(JsonObject session) {

        super("Mauá Circular — Driver App");

        token = DriverLoginWindow.value(session, "token");

        locationProvider = java.util.ServiceLoader
                .load(LocationProvider.class)
                .findFirst()
                .orElse(manualLocation);

        AppIcon.apply(this, "driver.png");

        currentStatus = DriverLoginWindow.value(
                session, "currentStatus"
        );

        currentVehicleId =
                session.has("currentVehicleId")
                && !session.get("currentVehicleId").isJsonNull()
                ? session.get("currentVehicleId").getAsLong()
                : null;

        if (currentVehicleId != null) {

            reservedVehicle = new VehicleOption(
                    currentVehicleId,
                    DriverLoginWindow.value(
                            session, "currentVehicleIdentification"
                    ),
                    DriverLoginWindow.value(
                            session, "currentVehicleType"
                    )
            );
        }

        activeTripId =
                session.has("activeTripId")
                && !session.get("activeTripId").isJsonNull()
                ? session.get("activeTripId").getAsLong()
                : null;

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 680);
        setMinimumSize(new Dimension(850, 600));
        setLocationRelativeTo(null);

        buildInterface();

        vehicles.setRenderer(
                (ListCellRenderer<? super VehicleOption>)
                (list, value, index, selected, focus) -> {

                    JLabel label = new JLabel(
                            value == null
                            ? "Selecione um veículo"
                            : value.identification()
                              + " — "
                              + typePt(value.type())
                    );

                    label.setBorder(
                            BorderFactory.createEmptyBorder(6, 8, 6, 8)
                    );

                    if (selected) {
                        label.setOpaque(true);
                        label.setBackground(
                                list.getSelectionBackground()
                        );
                        label.setForeground(
                                list.getSelectionForeground()
                        );
                    }

                    return label;
                }
        );

        wait.addActionListener(event -> declareWait());
        start.addActionListener(event -> startTrip());
        end.addActionListener(event -> endTrip());
        cancelWait.addActionListener(event -> cancelWait());
        setLocation.addActionListener(event -> promptLocation());

        setLocation.setEnabled(locationProvider == manualLocation);

        locationTimer = new Timer(
                parseInterval(),
                event -> sendLocation()
        );

        if ("ON_TRIP".equals(currentStatus)
                && activeTripId != null) {
            locationTimer.start();
        }

        addWindowListener(new java.awt.event.WindowAdapter() {

            @Override
            public void windowClosing(
                    java.awt.event.WindowEvent event
            ) {
                locationTimer.stop();
            }
        });

        refreshVehicles();
        refreshControls();
    }

    // =========================================================
    // INTERFACE
    // =========================================================

    private void buildInterface() {

        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setBackground(BACKGROUND);

        root.setBorder(
                BorderFactory.createEmptyBorder(22, 26, 18, 26)
        );

        // HEADER

        JPanel header = new JPanel(
                new BorderLayout(18, 0)
        );

        header.setOpaque(false);

        header.setBorder(
                BorderFactory.createEmptyBorder(8, 0, 20, 0)
        );

        JLabel logo = new JLabel();

        var iconURL = getClass().getResource(
                "/icons/driver.png"
        );

        if (iconURL != null) {

            Image image = new ImageIcon(iconURL)
                    .getImage()
                    .getScaledInstance(
                            76,
                            76,
                            Image.SCALE_SMOOTH
                    );

            logo.setIcon(new ImageIcon(image));
        }

        JPanel titlePanel = new JPanel(
                new GridLayout(2, 1, 0, 5)
        );

        titlePanel.setOpaque(false);

        JLabel title = new JLabel(
                "Mauá Circular — Driver App"
        );

        title.setFont(
                new Font("SansSerif", Font.BOLD, 27)
        );

        title.setForeground(DARK_BLUE);

        JLabel subtitle = new JLabel(
                "Gerencie suas viagens, veículo e localização em tempo real"
        );

        subtitle.setFont(
                new Font("SansSerif", Font.PLAIN, 15)
        );

        subtitle.setForeground(TEXT);

        titlePanel.add(title);
        titlePanel.add(subtitle);

        header.add(logo, BorderLayout.WEST);
        header.add(titlePanel, BorderLayout.CENTER);

        root.add(header, BorderLayout.NORTH);

        // MAIN CONTENT

        JPanel main = new JPanel();

        main.setOpaque(false);

        main.setLayout(
                new BoxLayout(main, BoxLayout.Y_AXIS)
        );

        // CONFIGURATION CARD

        JPanel configuration = new JPanel(
                new GridLayout(2, 3, 14, 10)
        );

        configuration.setOpaque(false);

        configuration.add(new JLabel("Veículo"));
        configuration.add(new JLabel("Sentido da viagem"));
        configuration.add(new JLabel("Local de espera"));

        configuration.add(vehicles);
        configuration.add(direction);
        configuration.add(waitingLocation);

        vehicles.setPreferredSize(
                new Dimension(200, 38)
        );

        direction.setPreferredSize(
                new Dimension(200, 38)
        );

        waitingLocation.setPreferredSize(
                new Dimension(200, 38)
        );

        JPanel configCard = createCard(
                "Configuração da operação",
                configuration
        );

        // TRIP ACTIONS CARD

        JPanel actions = new JPanel(
                new GridLayout(2, 2, 12, 12)
        );

        actions.setOpaque(false);

        styleButton(wait, BLUE);
        styleButton(start, new Color(22, 145, 91));
        styleButton(end, new Color(190, 65, 65));
        styleButton(cancelWait, new Color(95, 110, 130));

        actions.add(wait);
        actions.add(start);
        actions.add(cancelWait);
        actions.add(end);

        JPanel actionsCard = createCard(
                "Gerenciamento da viagem",
                actions
        );

        // LOCATION CARD

        JPanel locationContent = new JPanel(
                new BorderLayout(15, 0)
        );

        locationContent.setOpaque(false);

        JLabel locationDescription = new JLabel(
                "<html><b>Compartilhamento de localização</b><br>"
                + locationProvider.sourceName()
                + "</html>"
        );

        locationDescription.setFont(
                new Font("SansSerif", Font.PLAIN, 14)
        );

        locationDescription.setForeground(DARK_BLUE);

        styleButton(setLocation, BLUE);

        locationContent.add(
                locationDescription,
                BorderLayout.CENTER
        );

        locationContent.add(
                setLocation,
                BorderLayout.EAST
        );

        JPanel locationCard = createCard(
                "Localização",
                locationContent
        );

        main.add(configCard);
        main.add(Box.createVerticalStrut(16));

        main.add(actionsCard);
        main.add(Box.createVerticalStrut(16));

        main.add(locationCard);

        root.add(main, BorderLayout.CENTER);

        // FOOTER

        JPanel footer = new JPanel(
                new BorderLayout()
        );

        footer.setOpaque(false);

        footer.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(
                                1, 0, 0, 0, BORDER
                        ),
                        BorderFactory.createEmptyBorder(
                                12, 2, 0, 2
                        )
                )
        );

        status.setFont(
                new Font("SansSerif", Font.PLAIN, 13)
        );

        status.setForeground(TEXT);

        footer.add(status, BorderLayout.CENTER);

        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private JPanel createCard(
            String title,
            JComponent content
    ) {

        JPanel card = new JPanel(
                new BorderLayout(0, 14)
        );

        card.setBackground(Color.WHITE);

        card.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                BORDER, 1, true
                        ),
                        BorderFactory.createEmptyBorder(
                                18, 20, 18, 20
                        )
                )
        );

        JLabel heading = new JLabel(title);

        heading.setFont(
                new Font("SansSerif", Font.BOLD, 17)
        );

        heading.setForeground(DARK_BLUE);

        card.add(heading, BorderLayout.NORTH);
        card.add(content, BorderLayout.CENTER);

        card.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 180)
        );

        return card;
    }

    private void styleButton(
            JButton button,
            Color color
    ) {

        button.setFont(
                new Font("SansSerif", Font.BOLD, 13)
        );

        button.setForeground(Color.WHITE);
        button.setBackground(color);

        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setOpaque(true);

        button.setCursor(
                new Cursor(Cursor.HAND_CURSOR)
        );

        button.setPreferredSize(
                new Dimension(210, 46)
        );
    }

    // =========================================================
    // VEHICLES
    // =========================================================

    private void refreshVehicles() {

        JsonObject data = new JsonObject();

        data.addProperty("token", token);

        runRequest(
                Protocol.GET_AVAILABLE_VEHICLES,
                data,
                response -> {

                    if (!ok(response)) {
                        return;
                    }

                    JsonArray list = response
                            .getAsJsonObject("data")
                            .getAsJsonArray("vehicles");

                    DefaultComboBoxModel<VehicleOption> model =
                            new DefaultComboBoxModel<>();

                    for (var item : list) {

                        JsonObject v = item.getAsJsonObject();

                        model.addElement(
                                new VehicleOption(
                                        v.get("vehicleId").getAsLong(),
                                        v.get("identification").getAsString(),
                                        DriverLoginWindow.value(v, "type")
                                )
                        );
                    }

                    if (reservedVehicle != null
                            && ("WAITING".equals(currentStatus)
                            || "ON_TRIP".equals(currentStatus))
                            && java.util.stream.IntStream
                                    .range(0, model.getSize())
                                    .noneMatch(i ->
                                            model.getElementAt(i)
                                                    .vehicleId()
                                            == reservedVehicle.vehicleId()
                                    )) {

                        model.addElement(reservedVehicle);
                    }

                    vehicles.setModel(model);

                    if (currentVehicleId != null) {

                        for (int i = 0; i < model.getSize(); i++) {

                            if (model.getElementAt(i).vehicleId()
                                    == currentVehicleId) {

                                vehicles.setSelectedIndex(i);
                            }
                        }
                    }

                    refreshControls();
                }
        );
    }

    // =========================================================
    // WAITING
    // =========================================================

    private void declareWait() {

        VehicleOption vehicle =
                (VehicleOption) vehicles.getSelectedItem();

        if (vehicle == null) {
            return;
        }

        JsonObject data = new JsonObject();

        data.addProperty("token", token);
        data.addProperty("vehicleId", vehicle.vehicleId());

        data.addProperty(
                "waitingLocation",
                waitingLocation.getSelectedIndex() == 0
                        ? "IMT"
                        : "ESTACAO"
        );

        runRequest(
                Protocol.DECLARE_WAIT,
                data,
                response -> {

                    if (ok(response)) {

                        currentStatus = "WAITING";
                        currentVehicleId = vehicle.vehicleId();
                        reservedVehicle = vehicle;

                        status.setText(
                                "Em espera em "
                                + waitingLocation.getSelectedItem()
                                + " com "
                                + vehicle.identification()
                        );

                        refreshVehicles();
                        refreshControls();
                    }
                }
        );
    }

    private void cancelWait() {

        JsonObject data = new JsonObject();

        data.addProperty("token", token);

        runRequest(
                Protocol.CANCEL_WAIT,
                data,
                response -> {

                    if (ok(response)) {

                        currentStatus = "AVAILABLE";
                        currentVehicleId = null;
                        reservedVehicle = null;

                        status.setText("Disponível");

                        refreshVehicles();
                        refreshControls();
                    }
                }
        );
    }

    // =========================================================
    // TRIPS
    // =========================================================

    private void startTrip() {

        VehicleOption vehicle =
                (VehicleOption) vehicles.getSelectedItem();

        if (vehicle == null) {
            return;
        }

        JsonObject data = new JsonObject();

        data.addProperty("token", token);
        data.addProperty("vehicleId", vehicle.vehicleId());

        data.addProperty(
                "direction",
                direction.getSelectedIndex() == 0
                        ? "ESTACAO_TO_IMT"
                        : "IMT_TO_ESTACAO"
        );

        runRequest(
                Protocol.START_TRIP,
                data,
                response -> {

                    if (ok(response)) {

                        JsonObject result =
                                response.getAsJsonObject("data");

                        activeTripId =
                                result.get("tripId").getAsLong();

                        currentStatus = "ON_TRIP";
                        currentVehicleId = vehicle.vehicleId();

                        locationTimer.start();

                        reservedVehicle = vehicle;

                        status.setText(
                                locationProvider.sourceName()
                                + ": informe uma coordenada para iniciar o envio periódico."
                        );

                        promptLocation();

                        refreshVehicles();
                        refreshControls();
                    }
                }
        );
    }

    private void endTrip() {

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Encerrar a viagem e liberar o veículo?",
                "Encerrar trajeto",
                JOptionPane.YES_NO_OPTION
        );

        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        locationTimer.stop();

        JsonObject data = new JsonObject();

        data.addProperty("token", token);
        data.addProperty("tripId", activeTripId);

        runRequest(
                Protocol.END_TRIP,
                data,
                response -> {

                    if (ok(response)) {

                        activeTripId = null;
                        currentStatus = "AVAILABLE";
                        currentVehicleId = null;
                        reservedVehicle = null;

                        status.setText(
                                "Viagem encerrada. Você está disponível."
                        );

                        refreshVehicles();
                        refreshControls();
                    }
                },
                () -> {
                    if ("ON_TRIP".equals(currentStatus)
                            && activeTripId != null) {
                        locationTimer.start();
                    }
                }
        );
    }

    // =========================================================
    // LOCATION
    // =========================================================

    private void promptLocation() {

        JTextField lat = new JTextField(12);
        JTextField lng = new JTextField(12);

        JPanel fields = new JPanel(
                new GridLayout(0, 2, 5, 5)
        );

        fields.add(new JLabel("Latitude"));
        fields.add(lat);

        fields.add(new JLabel("Longitude"));
        fields.add(lng);

        int result = JOptionPane.showConfirmDialog(
                this,
                fields,
                "Coordenada manual",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        try {

            manualLocation.update(
                    Double.parseDouble(lat.getText().trim()),
                    Double.parseDouble(lng.getText().trim())
            );

            status.setText(
                    "Coordenada manual definida. Envio a cada "
                    + parseInterval() / 1000
                    + " segundos durante a viagem."
            );

            if ("ON_TRIP".equals(currentStatus)) {
                sendLocation();
            }

        } catch (RuntimeException exception) {

            JOptionPane.showMessageDialog(
                    this,
                    "Coordenadas inválidas."
            );
        }
    }

    private void sendLocation() {

        if (!"ON_TRIP".equals(currentStatus)
                || activeTripId == null
                || locationRequestInFlight) {
            return;
        }

        var coordinate = locationProvider.currentLocation();

        if (coordinate.isEmpty()) {

            status.setText(
                    "Localização indisponível: informe uma coordenada manual; nenhuma coordenada falsa será enviada."
            );

            return;
        }

        locationRequestInFlight = true;

        JsonObject data = new JsonObject();

        data.addProperty("token", token);
        data.addProperty("tripId", activeTripId);

        data.addProperty(
                "latitude",
                coordinate.get().latitude()
        );

        data.addProperty(
                "longitude",
                coordinate.get().longitude()
        );

        runRequest(
                Protocol.UPDATE_LOCATION,
                data,
                response -> {

                    if (ok(response)) {

                        status.setText(
                                "Localização enviada às "
                                + java.time.LocalTime.now()
                                        .withNano(0)
                        );
                    }
                },
                () -> locationRequestInFlight = false
        );
    }

    // =========================================================
    // CONTROLS
    // =========================================================

    private void refreshControls() {

        boolean hasVehicle =
                vehicles.getSelectedItem() != null;

        boolean available =
                "AVAILABLE".equals(currentStatus);

        boolean waiting =
                "WAITING".equals(currentStatus);

        boolean travelling =
                "ON_TRIP".equals(currentStatus);

        wait.setEnabled(available && hasVehicle);

        start.setEnabled(
                (available || waiting) && hasVehicle
        );

        end.setEnabled(travelling);

        cancelWait.setEnabled(waiting);

        waitingLocation.setEnabled(available);

        vehicles.setEnabled(available);

        direction.setEnabled(available || waiting);

        if (currentStatus != null
                && !travelling
                && status.getText().startsWith("Carregando")) {

            status.setText(
                    switch (currentStatus) {
                        case "WAITING" ->
                                "Estado recuperado: EM ESPERA";
                        case "AVAILABLE" ->
                                "Estado recuperado: DISPONÍVEL";
                        default ->
                                "Estado: " + currentStatus;
                    }
            );
        }

        if (travelling
                && status.getText().startsWith("Carregando")) {

            status.setText(
                    "Viagem ativa recuperada. Localização: informe ou atualize a coordenada manual."
            );
        }
    }

    // =========================================================
    // SERVER COMMUNICATION
    // =========================================================

    private void runRequest(
            String operation,
            JsonObject data,
            java.util.function.Consumer<JsonObject> success
    ) {

        runRequest(
                operation,
                data,
                success,
                () -> { }
        );
    }

    private void runRequest(
            String operation,
            JsonObject data,
            java.util.function.Consumer<JsonObject> success,
            Runnable finished
    ) {

        new SwingWorker<JsonObject, Void>() {

            @Override
            protected JsonObject doInBackground()
                    throws Exception {

                return client.request(
                        DriverLoginWindow.request(operation, data)
                );
            }

            @Override
            protected void done() {

                try {

                    JsonObject response = get();

                    if (ok(response)) {
                        success.accept(response);
                    }

                } catch (Exception e) {

                    status.setText(
                            "Servidor indisponível. A operação pode ser repetida quando a conexão voltar."
                    );

                } finally {

                    finished.run();
                }
            }

        }.execute();
    }

    private boolean ok(JsonObject response) {

        if (Protocol.OK.equals(
                DriverLoginWindow.value(response, "status")
        )) {
            return true;
        }

        JsonObject error = response.has("error")
                ? response.getAsJsonObject("error")
                : new JsonObject();

        status.setText(
                "Operação recusada: "
                + DriverLoginWindow.value(error, "message")
        );

        return false;
    }

    // =========================================================
    // UTILITIES
    // =========================================================

    private static int parseInterval() {

        try {

            return Math.max(
                    1000,
                    Integer.parseInt(
                            System.getenv().getOrDefault(
                                    "LOCATION_UPDATE_INTERVAL_MS",
                                    "5000"
                            )
                    )
            );

        } catch (NumberFormatException e) {

            return 5000;
        }
    }

    private static String typePt(String type) {

        if (type == null) {
            return "tipo não informado";
        }

        return switch (type) {

            case "MICRO_ONIBUS" -> "Micro-ônibus";

            case "ONIBUS", "BUS" -> "Ônibus";

            case "VAN" -> "Van";

            default -> type;
        };
    }
}
