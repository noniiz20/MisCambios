package com.zonak.portal.admin;

import java.time.Instant;

public record DashboardInvoiceActivity(
        String prefijo,
        long numero,
        String estadoDian,
        Instant createdAt,
        Instant updatedAt
) {

    public String documentNumber() {
        return (prefijo == null ? "" : prefijo) + numero;
    }
}