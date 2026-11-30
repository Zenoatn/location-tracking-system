package br.edu.maua.client.passenger;

import br.edu.maua.client.communication.RoutesEtaClient;
import br.edu.maua.client.communication.ServerClient;
import br.edu.maua.client.components.MapPanel;
import br.edu.maua.client.util.AppIcon;
import br.edu.maua.common.protocol.Protocol;
import br.edu.maua.model.ActiveVehicle;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Modern passenger dashboard for Mauá Circular.
 *
 * Keeps the existing server protocol, map panel and Google Routes integration.
 * Replace the existing PassengerWindow.java with this file.
 */
public final class PassengerWindow extends JFrame {

    private static final Color BACKGROUND = new Color(245, 247, 250);
    private static final Color SURFACE = Color.WHITE;
    private static final Color TEXT = new Color(32, 43, 56);
    private static final Color MUTED = new Color(111, 124, 140);
    private static final Color BLUE = new Color(23, 105, 170);
    private static final Color BLUE_LIGHT = new Color(235, 244, 252);
    private static final Color GREEN = new Color(38, 145, 91);
    private static final Color GREEN_LIGHT = new Color(237, 248, 241);
    private static final Color BORDER = new Color(226, 232, 240);
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private final ServerClient client = new ServerClient();
    private final RoutesEtaClient routes = new RoutesEtaClient();

    private final JComboBox<String> location =
            new JComboBox<>(new String[]{"IMT", "ESTAÇÃO", "TODAS"});

    private final JButton schedulesButton = new JButton("Consultar horários");
    private final JLabel arrivalTitle = new JLabel("Carregando informações dos veículos...");
    private final JLabel arrivalDescription = new JLabel(" ");
    private final JLabel waitingTitle = new JLabel("Verificando motoristas...");
    private final JLabel waitingDescription = new JLabel(" ");
    private final JLabel scheduleStatus = new JLabel("Consultando horários...");
    private final JLabel connectionStatus = new JLabel("Conectando ao servidor...");

    private final JPanel scheduleList = new JPanel();
    private final MapPanel map = new MapPanel();

    private final Timer refreshTimer = new Timer(10_000, event -> refresh());

    private boolean requestInFlight;
    private long arrivalGeneration;

    public PassengerWindow() {
        super("Mauá Circular | Passageiro");

        AppIcon.apply(this, "passenger.png");

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1050, 680));
        setSize(1240, 790);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setBackground(BACKGROUND);
        root.setBorder(new EmptyBorder(22, 26, 16, 26));

        root.add(buildHeader(), BorderLayout.NORTH);
        root.add(buildMainContent(), BorderLayout.CENTER);
        root.add(buildFooter(), BorderLayout.SOUTH);

        setContentPane(root);

        location.addActionListener(event -> {
            if (isShowing()) {
                arrivalGeneration++;
                refresh();
            }
        });

        schedulesButton.addActionListener(event -> loadSchedules());

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent event) {
                refreshTimer.stop();
            }
        });

        refresh();
        refreshTimer.start();
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);

        JPanel identity = new JPanel(new BorderLayout(12, 0));
        identity.setOpaque(false);

        ImageIcon icon = new ImageIcon(
            getClass().getResource("/icons/passenger.png")
        );

        Image scaledIcon = icon.getImage().getScaledInstance(48,48,Image.SCALE_SMOOTH);

        JLabel logo = new JLabel(new ImageIcon(scaledIcon));

        /* 
        logo.setOpaque(true);
        logo.setBackground(BLUE);
        logo.setForeground(Color.WHITE);
        logo.setFont(new Font("Segoe UI", Font.BOLD, 23));
        logo.setPreferredSize(new Dimension(48, 48));
        logo.setBorder(BorderFactory.createLineBorder(BLUE, 1));
        */

        JPanel brandText = new JPanel();
        brandText.setOpaque(false);
        brandText.setLayout(new BoxLayout(brandText, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Mauá Circular");
        title.setFont(new Font("Segoe UI", Font.BOLD, 23));
        title.setForeground(TEXT);

        JLabel subtitle = new JLabel("Acompanhe os veículos e horários do transporte");
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subtitle.setForeground(MUTED);

        brandText.add(title);
        brandText.add(Box.createVerticalStrut(3));
        brandText.add(subtitle);

        identity.add(logo, BorderLayout.WEST);
        identity.add(brandText, BorderLayout.CENTER);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        controls.setOpaque(false);

        JLabel locationLabel = new JLabel("Localização");
        locationLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        locationLabel.setForeground(MUTED);

        location.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        location.setForeground(TEXT);
        location.setBackground(Color.WHITE);
        location.setPreferredSize(new Dimension(135, 38));
        location.setFocusable(false);

        stylePrimaryButton(schedulesButton);

        controls.add(locationLabel);
        controls.add(location);
        controls.add(schedulesButton);

        header.add(identity, BorderLayout.WEST);
        header.add(controls, BorderLayout.EAST);
        return header;
    }

    private JPanel buildMainContent() {
        JPanel content = new JPanel(new BorderLayout(18, 0));
        content.setOpaque(false);

        JPanel mapColumn = new JPanel(new BorderLayout(0, 12));
        mapColumn.setOpaque(false);

        JPanel arrivalCard = createCard();
        arrivalCard.setLayout(new BorderLayout(12, 4));

        JLabel arrivalIcon = new JLabel("●", SwingConstants.CENTER);
        arrivalIcon.setFont(new Font("Segoe UI", Font.BOLD, 20));
        arrivalIcon.setForeground(BLUE);
        arrivalIcon.setPreferredSize(new Dimension(24, 30));

        JPanel arrivalText = new JPanel();
        arrivalText.setOpaque(false);
        arrivalText.setLayout(new BoxLayout(arrivalText, BoxLayout.Y_AXIS));

        arrivalTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        arrivalTitle.setForeground(TEXT);

        arrivalDescription.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        arrivalDescription.setForeground(MUTED);

        arrivalText.add(arrivalTitle);
        arrivalText.add(Box.createVerticalStrut(3));
        arrivalText.add(arrivalDescription);

        arrivalCard.add(arrivalIcon, BorderLayout.WEST);
        arrivalCard.add(arrivalText, BorderLayout.CENTER);

        JPanel mapCard = createCard();
        mapCard.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(
                new Color(218, 225, 233), 1, true),
        new EmptyBorder(4, 4, 4, 4)));
        mapCard.add(map, BorderLayout.CENTER);
        map.setBackground(new Color(235, 240, 245));

        mapColumn.add(arrivalCard, BorderLayout.NORTH);
        mapColumn.add(mapCard, BorderLayout.CENTER);

        JPanel informationColumn = new JPanel();
        informationColumn.setOpaque(false);
        informationColumn.setPreferredSize(new Dimension(315, 100));
        informationColumn.setLayout(new BoxLayout(informationColumn, BoxLayout.Y_AXIS));

        informationColumn.add(buildWaitingCard());
        informationColumn.add(Box.createVerticalStrut(14));
        informationColumn.add(buildUpcomingSchedulesCard());
        informationColumn.add(Box.createVerticalGlue());

        content.add(mapColumn, BorderLayout.CENTER);
        content.add(informationColumn, BorderLayout.EAST);

        return content;
    }

    private JPanel buildWaitingCard() {
        JPanel card = createCard();
        card.setLayout(new BorderLayout(0, 12));

        JPanel heading = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        heading.setOpaque(false);

        JLabel icon = new JLabel("●");
        icon.setForeground(GREEN);
        icon.setFont(new Font("Segoe UI", Font.BOLD, 13));

        JLabel headingText = new JLabel("PONTO DE EMBARQUE");
        headingText.setFont(new Font("Segoe UI", Font.BOLD, 10));
        headingText.setForeground(MUTED);

        heading.add(icon);
        heading.add(headingText);

        JPanel textPanel = new JPanel();
        textPanel.setOpaque(false);
        textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS));

        waitingTitle.setFont(new Font("Segoe UI", Font.BOLD, 15));
        waitingTitle.setForeground(TEXT);

        waitingDescription.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        waitingDescription.setForeground(MUTED);

        textPanel.add(waitingTitle);
        textPanel.add(Box.createVerticalStrut(5));
        textPanel.add(waitingDescription);

        card.add(heading, BorderLayout.NORTH);
        card.add(textPanel, BorderLayout.CENTER);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 145));
        return card;
    }

    private JPanel buildUpcomingSchedulesCard() {
        JPanel card = createCard();
        card.setLayout(new BorderLayout(0, 12));

        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);

        JLabel title = new JLabel("Próximas partidas");
        title.setFont(new Font("Segoe UI", Font.BOLD, 16));
        title.setForeground(TEXT);

        JLabel today = new JLabel("HOJE");
        today.setFont(new Font("Segoe UI", Font.BOLD, 10));
        today.setForeground(BLUE);

        heading.add(title, BorderLayout.WEST);
        heading.add(today, BorderLayout.EAST);

        scheduleList.setOpaque(false);
        scheduleList.setLayout(new BoxLayout(scheduleList, BoxLayout.Y_AXIS));
        showScheduleMessage("Consultando horários...");

        scheduleStatus.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        scheduleStatus.setForeground(MUTED);

        card.add(heading, BorderLayout.NORTH);
        card.add(scheduleList, BorderLayout.CENTER);
        card.add(scheduleStatus, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);

        connectionStatus.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        connectionStatus.setForeground(MUTED);

        JLabel footerText = new JLabel("Transporte Circular Mauá");
        footerText.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        footerText.setForeground(MUTED);

        footer.add(connectionStatus, BorderLayout.WEST);
        footer.add(footerText, BorderLayout.EAST);
        return footer;
    }

    private JPanel createCard() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(SURFACE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1, true),
                new EmptyBorder(16, 16, 16, 16)));
        return panel;
    }

    private void stylePrimaryButton(JButton button) {
        button.setFont(new Font("Segoe UI", Font.BOLD, 12));
        button.setForeground(Color.WHITE);
        button.setBackground(BLUE);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(11, 17, 11, 17));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void refresh() {
        if (requestInFlight) {
            return;
        }

        requestInFlight = true;
        final String selectedLocation = selectedLocation();

        SwingWorker<DashboardSnapshot, Void> worker = new SwingWorker<>() {
            @Override
            protected DashboardSnapshot doInBackground() throws Exception {
                JsonObject vehiclesResponse = client.request(
                        request(Protocol.GET_ACTIVE_VEHICLES, new JsonObject()));
                JsonArray vehicleRows = requireData(vehiclesResponse).getAsJsonArray("vehicles");

                List<ActiveVehicle> vehicles = new ArrayList<>();
                for (var item : vehicleRows) {
                    JsonObject row = item.getAsJsonObject();
                    vehicles.add(new ActiveVehicle(
                            row.get("vehicleId").getAsLong(),
                            stringValue(row, "identification"),
                            stringValue(row, "type"),
                            stringValue(row, "direction"),
                            numberValue(row, "latitude"),
                            numberValue(row, "longitude"),
                            stringValue(row, "recordedAt")));
                }

                JsonObject waitingRequestData = new JsonObject();
                if (!"TODAS".equals(selectedLocation)) {
                    waitingRequestData.addProperty("location",
                            "ESTAÇÃO".equals(selectedLocation) ? "ESTACAO" : "IMT");
                }

                JsonArray waitingDrivers = requireData(client.request(
                        request(Protocol.GET_WAITING_DRIVERS, waitingRequestData)))
                        .getAsJsonArray("drivers");

                JsonArray schedules = new JsonArray();
                String scheduleError = null;

                try {
                    JsonObject scheduleRequestData = new JsonObject();

                    // Mantém a regra da tela anterior:
                    // no IMT são exibidas partidas IMT -> Estação;
                    // na Estação são exibidas partidas Estação -> IMT.
                    if ("IMT".equals(selectedLocation)) {
                        scheduleRequestData.addProperty("direction", "CENTRO");
                    } else if ("ESTAÇÃO".equals(selectedLocation)) {
                        scheduleRequestData.addProperty("direction", "CAMPUS");
                    }

                    scheduleRequestData.addProperty("dayType",
                            dayType(LocalDate.now().getDayOfWeek()));

                    schedules = requireData(client.request(
                            request(Protocol.GET_SCHEDULE, scheduleRequestData)))
                            .getAsJsonArray("schedules");
                } catch (Exception exception) {
                    scheduleError = "Não foi possível consultar os horários.";
                }

                return new DashboardSnapshot(vehicles, waitingDrivers, schedules, scheduleError);
            }

            @Override
            protected void done() {
                requestInFlight = false;

                try {
                    DashboardSnapshot snapshot = get();

                    List<ActiveVehicle> visibleVehicles = snapshot.vehicles().stream()
                            .filter(vehicle -> "TODAS".equals(selectedLocation())
                                    || headsTo(vehicle.getDirection(), selectedLocation()))
                            .toList();

                    updateArrival(visibleVehicles, selectedLocation);
                    updateWaiting(snapshot.waitingDrivers(), selectedLocation);
                    updateUpcomingSchedules(snapshot.schedules(), snapshot.scheduleError());

                    map.refresh(visibleVehicles);

                    connectionStatus.setText("●  Conectado  ·  Atualizado às "
                            + LocalTime.now().format(CLOCK));
                } catch (Exception exception) {
                    arrivalTitle.setText("Não foi possível consultar os veículos.");
                    arrivalDescription.setText("Verifique sua conexão e tente novamente.");
                    waitingTitle.setText("Informações indisponíveis");
                    waitingDescription.setText("Não foi possível consultar os motoristas.");
                    showScheduleMessage("Não foi possível carregar as partidas.");
                    scheduleStatus.setText(" ");
                    connectionStatus.setText("Servidor indisponível · nova tentativa automática");
                    map.showMessage("Mapa e informações temporariamente indisponíveis.");
                }
            }
        };

        worker.execute();
    }

    private void updateArrival(List<ActiveVehicle> vehicles, String selectedLocation) {
        if (vehicles.isEmpty()) {
            arrivalTitle.setText("Nenhum veículo em deslocamento para esta localização");
            arrivalDescription.setText("As informações são atualizadas automaticamente.");
            return;
        }

        boolean routesConfigured = System.getenv("GOOGLE_MAPS_ROUTES_API_KEY") != null
                && !System.getenv("GOOGLE_MAPS_ROUTES_API_KEY").isBlank();

        if (!routesConfigured || (!"TODAS".equals(selectedLocation)
                && coordinatesFor(selectedLocation) == null)) {
            arrivalTitle.setText(vehicles.size() == 1
                    ? typeInPortuguese(vehicles.get(0).getType()) + " "
                            + vehicles.get(0).getIdentification() + " em deslocamento"
                    : vehicles.size() + " veículos em deslocamento");
            arrivalDescription.setText("Estimativa de chegada indisponível.");
            return;
        }

        arrivalTitle.setText("Calculando estimativa de chegada...");
        arrivalDescription.setText(" ");

        long generation = ++arrivalGeneration;

        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                List<ArrivalCandidate> candidates = new ArrayList<>();

                for (ActiveVehicle vehicle : vehicles) {
                    String destination = "TODAS".equals(selectedLocation)
                            ? (headsTo(vehicle.getDirection(), "IMT") ? "IMT" : "ESTAÇÃO")
                            : selectedLocation;

                    String target = coordinatesFor(destination);

                    if (target == null || vehicle.getLatitude() == null
                            || vehicle.getLongitude() == null) {
                        continue;
                    }

                    OptionalLong minutes = routes.estimateMinutes(
                            vehicle.getLatitude(), vehicle.getLongitude(), target);

                    if (minutes.isPresent()) {
                        candidates.add(new ArrivalCandidate(vehicle, minutes.getAsLong(), destination));
                    }
                }

                if (candidates.isEmpty()) {
                    return "Estimativa de chegada indisponível no momento.";
                }

                if ("TODAS".equals(selectedLocation)) {
                    List<String> descriptions = new ArrayList<>();
                    for (ArrivalCandidate candidate : candidates) {
                        descriptions.add(candidate.vehicle().getIdentification()
                                + " → " + candidate.destination() + ": "
                                + candidate.minutes() + " min");
                    }
                    return String.join("   ·   ", descriptions);
                }

                ArrivalCandidate closest = candidates.stream()
                        .min(Comparator.comparingLong(ArrivalCandidate::minutes))
                        .orElseThrow();

                return typeInPortuguese(closest.vehicle().getType()) + " "
                        + closest.vehicle().getIdentification()
                        + " chega em aproximadamente " + closest.minutes() + " min.";
            }

            @Override
            protected void done() {
                try {
                    if (generation == arrivalGeneration
                            && selectedLocation.equals(selectedLocation())) {
                        arrivalTitle.setText("Veículo a caminho");
                        arrivalDescription.setText(get());
                    }
                } catch (Exception exception) {
                    arrivalTitle.setText("Veículo em deslocamento");
                    arrivalDescription.setText("Estimativa de chegada indisponível.");
                }
            }
        }.execute();
    }

    private void updateWaiting(JsonArray drivers, String selectedLocation) {
        List<String> waitingPlaces = new ArrayList<>();

        for (var item : drivers) {
            String place = stringValue(item.getAsJsonObject(), "waitingLocation");
            if (place != null && !waitingPlaces.contains(place)) {
                waitingPlaces.add(place);
            }
        }

        if (waitingPlaces.isEmpty()) {
            waitingTitle.setText("Nenhum motorista aguardando");
            waitingTitle.setForeground(TEXT);
            waitingDescription.setText("Não há espera declarada neste ponto no momento.");
            return;
        }

        waitingTitle.setText("Motorista aguardando");
        waitingTitle.setForeground(GREEN);

        if ("TODAS".equals(selectedLocation)) {
            waitingDescription.setText("Ponto de embarque: "
                    + String.join(", ", waitingPlaces));
        } else {
            waitingDescription.setText("Há motorista aguardando em "
                    + locationName(selectedLocation) + ".");
        }
    }

    private void updateUpcomingSchedules(JsonArray rows, String error) {
        scheduleList.removeAll();

        if (error != null) {
            showScheduleMessage(error);
            scheduleStatus.setText(" ");
            return;
        }

        LocalTime now = LocalTime.now();
        List<JsonObject> upcoming = new ArrayList<>();

        for (var item : rows) {
            JsonObject row = item.getAsJsonObject();
            String departure = stringValue(row, "departureTime");

            if (departure == null) {
                continue;
            }

            try {
                LocalTime departureTime = LocalTime.parse(departure);
                if (departureTime.isAfter(now)) {
                    upcoming.add(row);
                }
            } catch (RuntimeException ignored) {
                // Ignora horários inválidos retornados pelo servidor.
            }
        }

        upcoming.sort(Comparator.comparing(
                row -> LocalTime.parse(stringValue(row, "departureTime"))));

        int displayed = Math.min(3, upcoming.size());

        for (int index = 0; index < displayed; index++) {
            JsonObject row = upcoming.get(index);
            String direction = stringValue(row, "direction");

            boolean toImt = isToImt(direction);
            String route = toImt
                    ? "Estação Sacomã  →  IMT"
                    : "IMT  →  Estação Sacomã";

            addScheduleItem(route,
                    typeInPortuguese(stringValue(row, "type")),
                    stringValue(row, "departureTime"));
        }

        if (displayed == 0) {
            showScheduleMessage("Não há mais partidas programadas para hoje.");
            scheduleStatus.setText("Horários do dia consultados");
        } else {
            scheduleStatus.setText(displayed + " próxima(s) partida(s) · hoje");
        }

        scheduleList.revalidate();
        scheduleList.repaint();
    }

    private void addScheduleItem(String route, String vehicleType, String departureTime) {
        JPanel item = new JPanel(new BorderLayout(8, 4));
        item.setOpaque(false);
        item.setBorder(new EmptyBorder(10, 0, 10, 0));

        JPanel details = new JPanel();
        details.setOpaque(false);
        details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));

        JLabel routeLabel = new JLabel(route);
        routeLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        routeLabel.setForeground(TEXT);

        JLabel typeLabel = new JLabel(vehicleType);
        typeLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        typeLabel.setForeground(MUTED);

        details.add(routeLabel);
        details.add(Box.createVerticalStrut(4));
        details.add(typeLabel);

        String formattedTime = departureTime;
        if (formattedTime != null && formattedTime.length() >= 5) {
            formattedTime = formattedTime.substring(0, 5);
        }

        JLabel timeLabel = new JLabel(Objects.toString(formattedTime, "--:--"));
        timeLabel.setFont(new Font("Segoe UI", Font.BOLD, 17));
        timeLabel.setForeground(BLUE);

        item.add(details, BorderLayout.CENTER);
        item.add(timeLabel, BorderLayout.EAST);

        scheduleList.add(item);
        scheduleList.add(createSeparator());
    }

    private JSeparator createSeparator() {
        JSeparator separator = new JSeparator();
        separator.setForeground(BORDER);
        separator.setBackground(BORDER);
        return separator;
    }

    private void showScheduleMessage(String message) {
        scheduleList.removeAll();

        JLabel label = new JLabel("<html><div style='width:230px'>"
                + message + "</div></html>");
        label.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        label.setForeground(MUTED);
        label.setBorder(new EmptyBorder(8, 0, 8, 0));

        scheduleList.add(label);
        scheduleList.revalidate();
        scheduleList.repaint();
    }

    private void loadSchedules() {
        String selected = selectedLocation();
        JsonObject data = new JsonObject();

        // Mantém a regra da tela anterior para a consulta completa.
        if ("IMT".equals(selected)) {
            data.addProperty("direction", "CENTRO");
        } else if ("ESTAÇÃO".equals(selected)) {
            data.addProperty("direction", "CAMPUS");
        }

        schedulesButton.setEnabled(false);
        schedulesButton.setText("Consultando...");

        new SwingWorker<JsonArray, Void>() {
            @Override
            protected JsonArray doInBackground() throws Exception {
                return requireData(client.request(
                        request(Protocol.GET_SCHEDULE, data))).getAsJsonArray("schedules");
            }

            @Override
            protected void done() {
                schedulesButton.setEnabled(true);
                schedulesButton.setText("Consultar horários");

                try {
                    JsonArray rows = get();

                    DefaultTableModel model = new DefaultTableModel(
                            new Object[]{"Veículo", "Tipo", "Partida", "Origem",
                                "Destino", "Tipo de dia"}, 0) {
                        @Override
                        public boolean isCellEditable(int row, int column) {
                            return false;
                        }
                    };

                    for (var item : rows) {
                        JsonObject row = item.getAsJsonObject();
                        boolean toImt = isToImt(stringValue(row, "direction"));

                        model.addRow(new Object[]{
                            stringValue(row, "identification"),
                            typeInPortuguese(stringValue(row, "type")),
                            stringValue(row, "departureTime"),
                            toImt ? "Estação Sacomã" : "IMT",
                            toImt ? "IMT" : "Estação Sacomã",
                            stringValue(row, "dayType")
                        });
                    }

                    JTable table = new JTable(model);
                    table.setFont(new Font("Segoe UI", Font.PLAIN, 12));
                    table.setRowHeight(29);
                    table.setFillsViewportHeight(true);
                    table.setGridColor(BORDER);
                    table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
                    table.getTableHeader().setBackground(BLUE_LIGHT);

                    JScrollPane scroll = new JScrollPane(table);
                    scroll.setPreferredSize(new Dimension(720, 330));

                    JOptionPane.showMessageDialog(
                            PassengerWindow.this,
                            scroll,
                            "Horários · " + selected,
                            JOptionPane.PLAIN_MESSAGE);

                } catch (Exception exception) {
                    JOptionPane.showMessageDialog(
                            PassengerWindow.this,
                            "Não foi possível consultar os horários.",
                            "Erro de conexão",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private String selectedLocation() {
        return Objects.toString(location.getSelectedItem(), "IMT");
    }

    private static String locationName(String selected) {
        return "IMT".equals(selected) ? "Instituto Mauá" : "Estação Sacomã";
    }

    private static String dayType(DayOfWeek day) {
        return switch (day) {
            case SATURDAY -> "SATURDAY";
            case SUNDAY -> "SUNDAY";
            default -> "WEEKDAY";
        };
    }

    private static boolean isToImt(String direction) {
        return "CAMPUS".equals(direction)
                || "ESTACAO_TO_IMT".equals(direction)
                || "TO_IMT".equals(direction);
    }

    private static boolean headsTo(String direction, String place) {
        if ("IMT".equals(place)) {
            return isToImt(direction);
        }

        return "CENTRO".equals(direction)
                || "IMT_TO_ESTACAO".equals(direction)
                || "TO_ESTACAO".equals(direction);
    }

    private static String coordinatesFor(String place) {
        String prefix = "IMT".equals(place) ? "MAP_IMT" : "MAP_ESTACAO";

        try {
            double latitude = Double.parseDouble(System.getenv(prefix + "_LAT"));
            double longitude = Double.parseDouble(System.getenv(prefix + "_LNG"));

            if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                    || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
                return null;
            }

            return latitude + "," + longitude;
        } catch (Exception exception) {
            return null;
        }
    }

    private JsonObject requireData(JsonObject response) throws java.io.IOException {
        if (Protocol.OK.equals(stringValue(response, Protocol.STATUS))) {
            return response.getAsJsonObject(Protocol.DATA);
        }

        throw new java.io.IOException("O servidor não conseguiu concluir a consulta.");
    }

    private static JsonObject request(String operation, JsonObject data) {
        JsonObject request = new JsonObject();
        request.addProperty(Protocol.REQUEST_ID, UUID.randomUUID().toString());
        request.addProperty(Protocol.OPERATION, operation);
        request.add(Protocol.DATA, data);
        return request;
    }

    private static String stringValue(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull()
                ? object.get(key).getAsString()
                : null;
    }

    private static Double numberValue(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull()
                ? object.get(key).getAsDouble()
                : null;
    }

    private static String typeInPortuguese(String type) {
        if (type == null) {
            return "Veículo";
        }

        return switch (type) {
            case "MICRO_ONIBUS" -> "Micro-ônibus";
            case "ONIBUS", "BUS" -> "Ônibus";
            case "VAN" -> "Van";
            default -> type;
        };
    }

    private record DashboardSnapshot(
            List<ActiveVehicle> vehicles,
            JsonArray waitingDrivers,
            JsonArray schedules,
            String scheduleError) {
    }

    private record ArrivalCandidate(
            ActiveVehicle vehicle,
            long minutes,
            String destination) {
    }
}
