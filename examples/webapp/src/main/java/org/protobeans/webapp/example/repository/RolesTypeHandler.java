package org.protobeans.webapp.example.repository;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedJdbcTypes;

/** Maps the comma-separated roles stored in user_profiles. */
@MappedJdbcTypes(value = JdbcType.VARCHAR, includeNullJdbcType = true)
public class RolesTypeHandler extends BaseTypeHandler<Set<String>> {
    @Override
    public void setNonNullParameter(PreparedStatement statement, int index, Set<String> roles, JdbcType jdbcType)
            throws SQLException {
        statement.setString(index, roles.isEmpty() ? null : String.join(",", roles));
    }

    @Override
    public Set<String> getNullableResult(ResultSet result, String columnName) throws SQLException {
        return parseRoles(result.getString(columnName));
    }

    @Override
    public Set<String> getNullableResult(ResultSet result, int columnIndex) throws SQLException {
        return parseRoles(result.getString(columnIndex));
    }

    @Override
    public Set<String> getNullableResult(CallableStatement statement, int columnIndex) throws SQLException {
        return parseRoles(statement.getString(columnIndex));
    }

    private Set<String> parseRoles(String value) {
        return value == null ? new HashSet<>() : new HashSet<>(Arrays.asList(value.split(",")));
    }
}
