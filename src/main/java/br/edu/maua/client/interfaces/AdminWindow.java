package br.edu.maua.client.interfaces;

import br.edu.maua.client.communication.ServerClient;
import br.edu.maua.client.util.AppIcon;
import br.edu.maua.common.protocol.Protocol;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

/** Generic Swing administration view for the project's five MySQL tables. */
public class AdminWindow extends JFrame {

    private final ServerClient serverClient = new ServerClient();
    private final String sessionToken;
    private final JComboBox<TableInfo> tableSelector = new JComboBox<>();
    private final DefaultTableModel model = new DefaultTableModel() {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable recordsTable = new JTable(model);
    private final JLabel status = new JLabel("Carregando tabelas...");
    private boolean loadingTables;

    public AdminWindow(String sessionToken) {
        this.sessionToken = sessionToken;

        AppIcon.apply(this, "db.png");
        setTitle("Administração de dados");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1000, 650);
        setLocationRelativeTo(null);
        buildWindow();
        loadTables();
    }

    private void buildWindow() {
        setLayout(new BorderLayout(8, 8));
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 8));
        toolbar.setBorder(BorderFactory.createEmptyBorder(4, 8, 0, 8));
        toolbar.add(new JLabel("Tabela:"));
        tableSelector.setPrototypeDisplayValue(new TableInfo("schedules", "Localizações", List.of()));
        tableSelector.addActionListener(event -> {
            if (!loadingTables && tableSelector.getSelectedItem() != null) loadRecords();
        });
        toolbar.add(tableSelector);

        JButton refresh = new JButton("Atualizar lista");
        refresh.addActionListener(event -> loadRecords());
        JButton create = new JButton("Adicionar");
        create.addActionListener(event -> editRecord(null));
        JButton update = new JButton("Editar selecionado");
        update.addActionListener(event -> editSelected());
        JButton delete = new JButton("Excluir selecionado");
        delete.addActionListener(event -> deleteSelected());
        toolbar.add(refresh);
        toolbar.add(create);
        toolbar.add(update);
        toolbar.add(delete);

        recordsTable.setFillsViewportHeight(true);
        recordsTable.setAutoCreateRowSorter(true);
        add(toolbar, BorderLayout.NORTH);
        add(new JScrollPane(recordsTable), BorderLayout.CENTER);
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEADING));
        footer.add(status);
        add(footer, BorderLayout.SOUTH);
    }

    private void loadTables() {
        JsonObject data = new JsonObject();
        data.addProperty("token", sessionToken);
        request(Protocol.GET_ADMIN_TABLES, data, response -> {
            loadingTables = true;
            tableSelector.removeAllItems();
            JsonArray tables = response.getAsJsonObject(Protocol.DATA).getAsJsonArray("tables");
            for (JsonElement element : tables) {
                JsonObject table = element.getAsJsonObject();
                List<ColumnInfo> columns = new ArrayList<>();
                for (JsonElement columnElement : table.getAsJsonArray("columns")) {
                    JsonObject column = columnElement.getAsJsonObject();
                    columns.add(new ColumnInfo(column.get("name").getAsString(),
                            column.get("type").getAsString(),
                            column.get("nullable").getAsBoolean(),
                            column.get("writable").getAsBoolean(),
                            column.get("defaulted").getAsBoolean()));
                }
                tableSelector.addItem(new TableInfo(table.get("name").getAsString(),
                        table.get("label").getAsString(), columns));
            }
            loadingTables = false;
            if (tableSelector.getItemCount() > 0) loadRecords();
        });
    }

    private void loadRecords() {
        TableInfo table = selectedTable();
        if (table == null) return;
        status.setText("Carregando " + table.label() + "...");
        JsonObject data = new JsonObject();
        data.addProperty("token", sessionToken);
        data.addProperty("table", table.name());
        request(Protocol.ADMIN_LIST_RECORDS, data, response -> {
            JsonObject result = response.getAsJsonObject(Protocol.DATA);
            JsonArray columns = result.getAsJsonArray("columns");
            JsonArray rows = result.getAsJsonArray("rows");
            model.setColumnCount(0);
            List<String> names = new ArrayList<>();
            for (JsonElement column : columns) {
                String name = column.getAsString();
                names.add(name);
                model.addColumn(name);
            }
            model.setRowCount(0);
            for (JsonElement rowElement : rows) {
                JsonObject row = rowElement.getAsJsonObject();
                Object[] values = new Object[names.size()];
                for (int index = 0; index < names.size(); index++) {
                    JsonElement value = row.get(names.get(index));
                    values[index] = value == null || value.isJsonNull() ? "" : display(value);
                }
                model.addRow(values);
            }
            status.setText("Exibindo " + rows.size() + " registros.");
        });
    }

    private void editSelected() {
        int viewRow = recordsTable.getSelectedRow();
        if (viewRow < 0) {
            showMessage("Selecione um registro para editar.", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int row = recordsTable.convertRowIndexToModel(viewRow);
        String id = model.getValueAt(row, model.findColumn("id")).toString();
        editRecord(row, Long.parseLong(id));
    }

    private void editRecord(Integer row) {
        editRecord(row, null);
    }

    private void editRecord(Integer row, Long recordId) {
        TableInfo table = selectedTable();
        if (table == null) return;
        boolean creating = row == null;
        List<ColumnInfo> editable = table.columns().stream().filter(ColumnInfo::writable)
                .filter(column -> !creating || !column.defaulted()).toList();
        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 6));
        List<FieldInput> inputs = new ArrayList<>();
        for (ColumnInfo column : editable) {
            JsonElement currentValue = null;
            if (!creating) {
                int index = model.findColumn(column.name());
                Object cell = model.getValueAt(row, index);
                if (cell != null && !cell.toString().isBlank()) {
                    currentValue = new com.google.gson.JsonPrimitive(cell.toString());
                }
            }
            JComponentInput input = makeInput(column, currentValue);
            fields.add(new JLabel(label(column.name())));
            fields.add(input.component());
            inputs.add(new FieldInput(column, input));
        }
        if ("users".equals(table.name())) {
            JPasswordField password = new JPasswordField(20);
            fields.add(new JLabel(creating ? "Senha (mínimo 10 caracteres)" : "Nova senha (opcional)"));
            fields.add(password);
            inputs.add(new FieldInput(new ColumnInfo("password", "PASSWORD", true, true, false),
                    new JComponentInput(password, password)));
        }

        JScrollPane scroll = new JScrollPane(fields);
        scroll.setPreferredSize(new java.awt.Dimension(540, Math.min(560, Math.max(240, inputs.size() * 48))));
        int choice = JOptionPane.showConfirmDialog(this, scroll,
                (creating ? "Adicionar em " : "Editar ") + table.label(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;

        JsonObject values = new JsonObject();
        try {
            for (FieldInput field : inputs) {
                JsonElement value = field.input().read(field.column());
                if ("password".equals(field.column().name()) && value.isJsonNull() && !creating) continue;
                values.add(field.column().name(), value);
            }
        } catch (IllegalArgumentException exception) {
            showMessage(exception.getMessage(), JOptionPane.ERROR_MESSAGE);
            return;
        }
        JsonObject data = new JsonObject();
        data.addProperty("token", sessionToken);
        data.addProperty("table", table.name());
        data.add("values", values);
        String operation = Protocol.ADMIN_CREATE_RECORD;
        if (!creating) {
            data.addProperty("id", recordId);
            operation = Protocol.ADMIN_UPDATE_RECORD;
        }
        request(operation, data, response -> loadRecords());
    }

    private JComponentInput makeInput(ColumnInfo column, JsonElement value) {
        if ("active".equals(column.name()) || column.type().equals("BOOLEAN")
                || column.type().equals("BOOL") || column.type().equals("BIT")) {
            JCheckBox checkbox = new JCheckBox();
            checkbox.setSelected(value != null && !value.isJsonNull()
                    && ("true".equalsIgnoreCase(display(value)) || "1".equals(display(value))));
            return new JComponentInput(checkbox, checkbox);
        }
        if ("role".equals(column.name())) {
            JComboBox<String> role = new JComboBox<>(new String[] {"DRIVER", "ADMIN"});
            if (value != null && !value.isJsonNull()) role.setSelectedItem(display(value));
            return new JComponentInput(role, role);
        }
        JTextField field = new JTextField(value == null || value.isJsonNull() ? "" : display(value), 22);
        return new JComponentInput(field, field);
    }

    private void deleteSelected() {
        int viewRow = recordsTable.getSelectedRow();
        if (viewRow < 0) {
            showMessage("Selecione um registro para excluir.", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int row = recordsTable.convertRowIndexToModel(viewRow);
        long id = Long.parseLong(model.getValueAt(row, model.findColumn("id")).toString());
        TableInfo table = selectedTable();
        int choice = JOptionPane.showConfirmDialog(this,
                "Excluir o registro " + id + " de " + table.label() + "?",
                "Confirmar exclusão", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        JsonObject data = new JsonObject();
        data.addProperty("token", sessionToken);
        data.addProperty("table", table.name());
        data.addProperty("id", id);
        request(Protocol.ADMIN_DELETE_RECORD, data, response -> loadRecords());
    }

    private void request(String operation, JsonObject data, java.util.function.Consumer<JsonObject> onSuccess) {
        data.addProperty("requestId", UUID.randomUUID().toString());
        data.addProperty("operation", operation);
        JsonObject request = new JsonObject();
        request.addProperty(Protocol.REQUEST_ID, data.get("requestId").getAsString());
        request.addProperty(Protocol.OPERATION, operation);
        data.remove("requestId");
        data.remove("operation");
        request.add(Protocol.DATA, data);
        new SwingWorker<JsonObject, Void>() {
            @Override
            protected JsonObject doInBackground() throws Exception {
                return serverClient.request(request);
            }

            @Override
            protected void done() {
                try {
                    JsonObject response = get();
                    if (!Protocol.OK.equals(response.has(Protocol.STATUS)
                            ? response.get(Protocol.STATUS).getAsString() : "")) {
                        showMessage(serverError(response), JOptionPane.ERROR_MESSAGE);
                        status.setText("A operação não foi concluída.");
                        return;
                    }
                    onSuccess.accept(response);
                } catch (Exception exception) {
                    status.setText("Servidor indisponível.");
                    showMessage("Não foi possível se comunicar com o servidor: " + exception.getMessage(),
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private String serverError(JsonObject response) {
        if (response.has(Protocol.ERROR)) {
            JsonObject error = response.getAsJsonObject(Protocol.ERROR);
            if (error.has(Protocol.MESSAGE)) return error.get(Protocol.MESSAGE).getAsString();
        }
        return "O servidor não conseguiu concluir a operação.";
    }

    private String display(JsonElement value) {
        if (value.isJsonPrimitive()) return value.getAsString();
        return value.toString();
    }

    private String label(String name) {
        return switch (name) {
            case "driver_id" -> "ID do motorista";
            case "vehicle_id" -> "ID do veículo";
            case "trip_id" -> "ID da viagem";
            case "departure_time" -> "Horário de saída";
            case "day_type" -> "Tipo de dia";
            case "start_time" -> "Início";
            case "end_time" -> "Fim";
            case "recorded_at" -> "Registrado em";
            case "identification" -> "Identificação";
            case "description" -> "Descrição";
            case "latitude" -> "Latitude";
            case "longitude" -> "Longitude";
            case "direction" -> "Direção";
            default -> name;
        };
    }

    private TableInfo selectedTable() {
        return (TableInfo) tableSelector.getSelectedItem();
    }

    private void showMessage(String message, int kind) {
        JOptionPane.showMessageDialog(this, message, "Administração de dados", kind);
    }

    private record TableInfo(String name, String label, List<ColumnInfo> columns) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record ColumnInfo(String name, String type, boolean nullable, boolean writable,
            boolean defaulted) { }

    private record FieldInput(ColumnInfo column, JComponentInput input) { }

    private record JComponentInput(java.awt.Component component, Object editor) {
        JsonElement read(ColumnInfo column) {
            if (editor instanceof JCheckBox checkbox) {
                return new com.google.gson.JsonPrimitive(checkbox.isSelected());
            }
            if (editor instanceof JComboBox<?> combo) {
                return new com.google.gson.JsonPrimitive(combo.getSelectedItem().toString());
            }
            if (editor instanceof JPasswordField password) {
                char[] secret = password.getPassword();
                password.setText("");
                try {
                    return secret.length == 0 ? JsonNull.INSTANCE
                            : new com.google.gson.JsonPrimitive(new String(secret));
                } finally {
                    java.util.Arrays.fill(secret, '\0');
                }
            }
            String value = ((JTextField) editor).getText().trim();
            if (value.isEmpty() && column.nullable()) return JsonNull.INSTANCE;
            return new com.google.gson.JsonPrimitive(value);
        }
    }
}
