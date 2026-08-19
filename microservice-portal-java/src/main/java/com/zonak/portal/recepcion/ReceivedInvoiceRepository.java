package com.zonak.portal.recepcion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReceivedInvoiceRepository {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public ReceivedInvoiceRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public List<ReceivedInvoiceRow> findBySociedad(UUID sociedadId) {
        return jdbcTemplate.query(
                """
                        SELECT i.id,
                               i.prefijo,
                               i.numero,
                               i.uuid_cude,
                               i.estado_dian,
                               i.pdf_s3_url,
                               i.xml_s3_url,
                               i.created_at,
                               i.raw_dian_payload_jsonb::text AS raw_payload,
                               i.totals_jsonb::text AS totals_payload
                        FROM invoices i
                        WHERE i.company_id = ?
                          AND i.emission_point_id IS NULL
                        ORDER BY i.created_at DESC
                        """,
                (rs, rowNum) -> mapRow(rs),
                sociedadId
        );
    }

    private ReceivedInvoiceRow mapRow(ResultSet rs) throws SQLException {
        JsonNode rawPayload = readTree(rs.getString("raw_payload"));
        JsonNode totalsPayload = readTree(rs.getString("totals_payload"));
        String prefijo = safe(rs.getString("prefijo"));
        long numero = rs.getLong("numero");
        OffsetDateTime createdAt = rs.getObject("created_at", OffsetDateTime.class);

        return new ReceivedInvoiceRow(
                rs.getObject("id", UUID.class),
                resolveProveedorName(rawPayload),
                resolveProveedorNit(rawPayload),
                prefijo + numero,
                safe(rs.getString("uuid_cude")),
                resolveTotal(totalsPayload, rawPayload),
                createdAt != null ? createdAt.toLocalDate().format(DATE_FORMAT) : "",
                RecepcionEstadoDian.fromDb(rs.getString("estado_dian")),
                safe(rs.getString("pdf_s3_url")),
                safe(rs.getString("xml_s3_url"))
        );
    }

    private JsonNode readTree(String value) {
        try {
            if (value == null || value.isBlank()) {
                return objectMapper.createObjectNode();
            }
            return objectMapper.readTree(value);
        } catch (Exception ex) {
            return objectMapper.createObjectNode();
        }
    }

    private String resolveProveedorName(JsonNode rawPayload) {
        return firstText(
                nestedText(rawPayload, "proveedor", "razon_social"),
                nestedText(rawPayload, "proveedor", "nombre"),
                nestedText(rawPayload, "supplier", "razon_social"),
                nestedText(rawPayload, "cliente", "razon_social"),
                "Proveedor"
        );
    }

    private String resolveProveedorNit(JsonNode rawPayload) {
        return firstText(
                nestedText(rawPayload, "proveedor", "nit"),
                nestedText(rawPayload, "proveedor", "numero_identificacion"),
                nestedText(rawPayload, "supplier", "nit"),
                nestedText(rawPayload, "cliente", "numero_identificacion"),
                "—"
        );
    }

    private BigDecimal resolveTotal(JsonNode totalsPayload, JsonNode rawPayload) {
        BigDecimal total = decimal(totalsPayload, "total");
        if (total.compareTo(BigDecimal.ZERO) > 0) {
            return total;
        }
        total = decimal(totalsPayload, "totalAmount");
        if (total.compareTo(BigDecimal.ZERO) > 0) {
            return total;
        }
        total = decimal(rawPayload, "total");
        if (total.compareTo(BigDecimal.ZERO) > 0) {
            return total;
        }
        return decimal(rawPayload.path("totals_jsonb"), "total");
    }

    private String text(JsonNode node, String field, String fallback) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull() || value.asText().isBlank()) {
            return fallback;
        }
        return value.asText();
    }

    private String nestedText(JsonNode parent, String objectField, String field) {
        JsonNode node = parent.path(objectField);
        if (node.isMissingNode() || node.isNull()) {
            return "";
        }
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? "" : value.asText();
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return BigDecimal.ZERO;
        }
        try {
            return value.decimalValue().setScale(2, RoundingMode.HALF_UP);
        } catch (Exception ex) {
            return BigDecimal.ZERO;
        }
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
