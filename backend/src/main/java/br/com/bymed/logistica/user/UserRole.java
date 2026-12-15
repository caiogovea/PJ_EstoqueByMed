
package br.com.bymed.logistica.user;

/**
 * Enumera os valores permitidos para `UserRole`.
 */
public enum UserRole {

    ADMINISTRADOR,
    ADMINISTRATIVO,
    OPERACIONAL,
    GESTOR;

    public static UserRole fromValue(String value) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Perfil do usuário não informado.");
        }

        return UserRole.valueOf(
                value.trim().toUpperCase());
    }

    public String getValue() {
        return name().toLowerCase();
    }
}
