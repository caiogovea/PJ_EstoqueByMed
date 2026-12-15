package br.com.bymed.logistica.audit;

/**
 * Encapsula os dados e o comportamento de `AuditActions` no domínio da aplicação.
 */
public final class AuditActions {
    private AuditActions() {}

    public static final String USER_LOGIN_SUCCESS = "USER_LOGIN_SUCCESS";
    public static final String USER_LOGIN_FAILED = "USER_LOGIN_FAILED";
    public static final String USER_CREATED = "USER_CREATED";
    public static final String USER_UPDATED = "USER_UPDATED";

    public static final String ITEM_CREATED = "ITEM_CREATED";
    public static final String ITEM_UPDATED = "ITEM_UPDATED";
    public static final String ITEM_RECLASSIFIED = "ITEM_RECLASSIFIED";
    public static final String ITEM_DEACTIVATED = "ITEM_DEACTIVATED";

    public static final String CATEGORY_CREATED = "CATEGORY_CREATED";
    public static final String CATEGORY_UPDATED = "CATEGORY_UPDATED";
    public static final String CATEGORY_DEACTIVATED = "CATEGORY_DEACTIVATED";

    public static final String PRODUCT_CREATED = "PRODUCT_CREATED";
    public static final String PRODUCT_UPDATED = "PRODUCT_UPDATED";
    public static final String PRODUCT_DELETED = "PRODUCT_DELETED";

    public static final String NF_ENTRY_CREATED = "NF_ENTRY_CREATED";

    public static final String SALE_IMPORTED = "SALE_IMPORTED";
    public static final String SALE_RESERVED = "SALE_RESERVED";
    public static final String SALE_CONFIRMED = "SALE_CONFIRMED";
    public static final String SALE_CANCELLED = "SALE_CANCELLED";

    public static final String TRANSFER_CREATED = "TRANSFER_CREATED";
    public static final String TRANSFER_CONFIRMED = "TRANSFER_CONFIRMED";
    public static final String TRANSFER_CANCELLED = "TRANSFER_CANCELLED";

    public static final String RESHIPMENT_CREATED = "RESHIPMENT_CREATED";
    public static final String RESHIPMENT_CONFIRMED = "RESHIPMENT_CONFIRMED";
    public static final String RESHIPMENT_CANCELLED = "RESHIPMENT_CANCELLED";

    public static final String INVENTORY_CREATED = "INVENTORY_CREATED";
    public static final String INVENTORY_APPROVED = "INVENTORY_APPROVED";
    public static final String INVENTORY_REJECTED = "INVENTORY_REJECTED";

    public static final String OCCURRENCE_CREATED = "OCCURRENCE_CREATED";
    public static final String OCCURRENCE_UPDATED = "OCCURRENCE_UPDATED";
    public static final String OCCURRENCE_STATUS_CHANGED = "OCCURRENCE_STATUS_CHANGED";

    public static final String RULE_CREATED = "RULE_CREATED";
    public static final String RULE_UPDATED = "RULE_UPDATED";
    public static final String RULE_ACTIVATED = "RULE_ACTIVATED";
    public static final String RULE_DEACTIVATED = "RULE_DEACTIVATED";

    public static final String MOVEMENT_REVERSED = "MOVEMENT_REVERSED";
}
