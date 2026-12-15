
package br.com.bymed.logistica.user;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Encapsula os dados e o comportamento de `UserRoleConverter` no domínio da aplicação.
 */
@Converter
public class UserRoleConverter
        implements AttributeConverter<UserRole, String> {

    @Override
    public String convertToDatabaseColumn(UserRole role) {

        if (role == null) {
            return null;
        }

        return role.getValue();
    }

    @Override
    public UserRole convertToEntityAttribute(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return UserRole.fromValue(value);
    }
}
