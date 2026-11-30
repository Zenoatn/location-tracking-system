package br.edu.maua.server.services;

import br.edu.maua.common.security.CryptoUtil;
import br.edu.maua.datamanager.DatabaseConnection;
import br.edu.maua.model.UserSession;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Restricted CRUD operations for the administration screen. */
public class AdminDataService {

    private static final Map<String, String> TABLE_LABELS = Map.of(
            "users", "Usuários",
            "vehicles", "Veículos",
            "trips", "Viagens",
            "locations", "Localizações",
            "schedules", "Horários");
    private static final Set<String> HIDDEN_COLUMNS = Set.of("password_hash");

    private final SessionRegistry sessions;

    public AdminDataService() {
        this(SessionRegistry.getInstance());
    }

    AdminDataService(SessionRegistry sessions) {
        this.sessions = sessions;
    }

    public JsonObject listTables(String token) throws OperationException, SQLException {
        requireAdmin(token);
        JsonArray tables = new JsonArray();
        try (Connection connection = DatabaseConnection.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            for (Map.Entry<String, String> table : TABLE_LABELS.entrySet()) {
                JsonObject item = new JsonObject();
                item.addProperty("name", table.getKey());
                item.addProperty("label", table.getValue());
                JsonArray columns = new JsonArray();
                try (ResultSet result = metadata.getColumns(connection.getCatalog(), null,
                        table.getKey(), null)) {
                    while (result.next()) {
                        String name = result.getString("COLUMN_NAME");
                        if (HIDDEN_COLUMNS.contains(name)) continue;
                        JsonObject column = new JsonObject();
                        column.addProperty("name", name);
                        column.addProperty("type", result.getString("TYPE_NAME").toUpperCase());
                        column.addProperty("nullable",
                                result.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls);
                        column.addProperty("writable", !name.equals("id") && !name.equals("created_at"));
                        String defaultValue = result.getString("COLUMN_DEF");
                        column.addProperty("defaulted", defaultValue != null
                                || "YES".equalsIgnoreCase(result.getString("IS_AUTOINCREMENT")));
                        columns.add(column);
                    }
                }
                item.add("columns", columns);
                tables.add(item);
            }
        }
        JsonObject response = new JsonObject();
        response.add("tables", tables);
        return response;
    }

    public JsonObject listRecords(String token, String tableName)
            throws OperationException, SQLException {
        requireAdmin(token);
        String table = requireTable(tableName);
        JsonArray columns = new JsonArray();
        JsonArray rows = new JsonArray();
        try (Connection connection = DatabaseConnection.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT * FROM " + table + " ORDER BY id DESC")) {
            ResultSetMetaData metadata = result.getMetaData();
            for (int index = 1; index <= metadata.getColumnCount(); index++) {
                String name = metadata.getColumnLabel(index);
                if (!HIDDEN_COLUMNS.contains(name)) columns.add(name);
            }
            while (result.next()) {
                JsonObject row = new JsonObject();
                for (int index = 1; index <= metadata.getColumnCount(); index++) {
                    String name = metadata.getColumnLabel(index);
                    if (HIDDEN_COLUMNS.contains(name)) continue;
                    Object value = result.getObject(index);
                    row.add(name, value == null ? JsonNull.INSTANCE
                            : com.google.gson.JsonParser.parseString(
                                    new com.google.gson.Gson().toJson(normalize(value))));
                }
                rows.add(row);
            }
        }
        JsonObject response = new JsonObject();
        response.add("columns", columns);
        response.add("rows", rows);
        return response;
    }

    public void createRecord(String token, String tableName, JsonObject values)
            throws OperationException, SQLException, GeneralSecurityException {
        requireAdmin(token);
        String table = requireTable(tableName);
        Map<String, ColumnInfo> columns = columns(table);
        Map<String, JsonElement> cleanValues = writableValues(table, values, columns);
        if ("users".equals(table)) {
            JsonElement password = cleanValues.remove("password");
            if (password == null || password.isJsonNull() || password.getAsString().length() < 10) {
                throw new OperationException("VALIDATION_ERROR", "A senha deve ter ao menos 10 caracteres.");
            }
            char[] secret = password.getAsString().toCharArray();
            try {
                cleanValues.put("password_hash", new com.google.gson.JsonPrimitive(CryptoUtil.hashPassword(secret)));
            } finally {
                java.util.Arrays.fill(secret, '\0');
            }
        }
        insert(table, cleanValues, columns);
    }

    public void updateRecord(String token, String tableName, long id, JsonObject values)
            throws OperationException, SQLException, GeneralSecurityException {
        requireAdmin(token);
        String table = requireTable(tableName);
        if (id <= 0) throw new OperationException("VALIDATION_ERROR", "Identificador inválido.");
        Map<String, ColumnInfo> columns = columns(table);
        Map<String, JsonElement> cleanValues = writableValues(table, values, columns);
        if ("users".equals(table)) {
            JsonElement password = cleanValues.remove("password");
            if (password != null && !password.isJsonNull() && !password.getAsString().isBlank()) {
                if (password.getAsString().length() < 10) {
                    throw new OperationException("VALIDATION_ERROR", "A senha deve ter ao menos 10 caracteres.");
                }
                char[] secret = password.getAsString().toCharArray();
                try {
                    cleanValues.put("password_hash",
                            new com.google.gson.JsonPrimitive(CryptoUtil.hashPassword(secret)));
                } finally {
                    java.util.Arrays.fill(secret, '\0');
                }
            }
        }
        if (cleanValues.isEmpty()) {
            throw new OperationException("VALIDATION_ERROR", "Informe ao menos um campo para atualizar.");
        }
        String assignments = String.join(", ", cleanValues.keySet().stream()
                .map(name -> name + " = ?").toList());
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE " + table + " SET " + assignments + " WHERE id = ?")) {
            int index = 1;
            for (Map.Entry<String, JsonElement> value : cleanValues.entrySet()) {
                setValue(statement, index++, columns.get(value.getKey()), value.getValue());
            }
            statement.setLong(index, id);
            if (statement.executeUpdate() == 0) {
                throw new OperationException("NOT_FOUND", "O registro não foi encontrado.");
            }
        }
    }

    public void deleteRecord(String token, String tableName, long id)
            throws OperationException, SQLException {
        requireAdmin(token);
        String table = requireTable(tableName);
        if (id <= 0) throw new OperationException("VALIDATION_ERROR", "Identificador inválido.");
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM " + table + " WHERE id = ?")) {
            statement.setLong(1, id);
            if (statement.executeUpdate() == 0) {
                throw new OperationException("NOT_FOUND", "O registro não foi encontrado.");
            }
        }
    }

    private void insert(String table, Map<String, JsonElement> values, Map<String, ColumnInfo> columns)
            throws SQLException, OperationException {
        if (values.isEmpty()) throw new OperationException("VALIDATION_ERROR", "Informe os campos do registro.");
        String names = String.join(", ", values.keySet());
        String placeholders = String.join(", ", java.util.Collections.nCopies(values.size(), "?"));
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO " + table + " (" + names + ") VALUES (" + placeholders + ")")) {
            int index = 1;
            for (Map.Entry<String, JsonElement> value : values.entrySet()) {
                setValue(statement, index++, columns.get(value.getKey()), value.getValue());
            }
            statement.executeUpdate();
        }
    }

    private Map<String, JsonElement> writableValues(String table, JsonObject input,
            Map<String, ColumnInfo> columns) throws OperationException {
        if (input == null) throw new OperationException("VALIDATION_ERROR", "Campos ausentes.");
        Map<String, JsonElement> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : input.entrySet()) {
            String name = entry.getKey();
            if (HIDDEN_COLUMNS.contains(name)) {
                throw new OperationException("VALIDATION_ERROR", "Campo não permitido: " + name);
            }
            if ("users".equals(table) && "password".equals(name)) {
                result.put(name, entry.getValue());
                continue;
            }
            ColumnInfo column = columns.get(name);
            if (column == null || !column.writable()) {
                throw new OperationException("VALIDATION_ERROR", "Campo não permitido: " + name);
            }
            result.put(name, entry.getValue());
        }
        return result;
    }

    private Map<String, ColumnInfo> columns(String table) throws SQLException {
        Map<String, ColumnInfo> columns = new LinkedHashMap<>();
        try (Connection connection = DatabaseConnection.getConnection();
             ResultSet result = connection.getMetaData().getColumns(connection.getCatalog(), null, table, null)) {
            while (result.next()) {
                String name = result.getString("COLUMN_NAME");
                if (HIDDEN_COLUMNS.contains(name)) {
                    columns.put("password", new ColumnInfo(Types.VARCHAR, true, true));
                    columns.put(name, new ColumnInfo(Types.VARCHAR, false, true));
                } else {
                    columns.put(name, new ColumnInfo(result.getInt("DATA_TYPE"),
                            result.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls,
                            !name.equals("id") && !name.equals("created_at")));
                }
            }
        }
        return columns;
    }

    private void setValue(PreparedStatement statement, int index, ColumnInfo column, JsonElement value)
            throws SQLException, OperationException {
        if (column == null) throw new OperationException("VALIDATION_ERROR", "Campo não reconhecido.");
        if (value == null || value.isJsonNull()) {
            if (!column.nullable()) {
                throw new OperationException("VALIDATION_ERROR", "Este campo não pode ficar vazio.");
            }
            statement.setNull(index, column.sqlType());
            return;
        }
        try {
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) {
                statement.setBoolean(index, value.getAsBoolean());
            } else if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                statement.setBigDecimal(index, value.getAsBigDecimal());
            } else {
                statement.setString(index, value.getAsString());
            }
        } catch (RuntimeException exception) {
            throw new OperationException("VALIDATION_ERROR", "O valor informado não é válido.");
        }
    }

    private String requireTable(String table) throws OperationException {
        if (table == null || !TABLE_LABELS.containsKey(table)) {
            throw new OperationException("VALIDATION_ERROR", "Tabela não permitida.");
        }
        return table;
    }

    private UserSession requireAdmin(String token) throws OperationException {
        UserSession session = sessions.find(token);
        if (session == null) {
            throw new OperationException("UNAUTHORIZED", "Faça login novamente para administrar os dados.");
        }
        if (!"ADMIN".equals(session.getRole())) {
            throw new OperationException("FORBIDDEN", "A administração é restrita a contas ADMIN.");
        }
        return session;
    }

    private Object normalize(Object value) {
        if (value instanceof java.sql.Timestamp timestamp) return timestamp.toInstant().toString();
        if (value instanceof java.sql.Time time) return time.toString();
        if (value instanceof java.sql.Date date) return date.toLocalDate().toString();
        if (value instanceof byte[] bytes) return java.util.Base64.getEncoder().encodeToString(bytes);
        return value;
    }

    private record ColumnInfo(int sqlType, boolean nullable, boolean writable) { }
}
