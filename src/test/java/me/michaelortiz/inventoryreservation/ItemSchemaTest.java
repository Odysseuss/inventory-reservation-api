package me.michaelortiz.inventoryreservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@JdbcTest
@Import(TestcontainersConfiguration.class)
public class ItemSchemaTest {
    
    private static final String INVALID_TEXT_REPRESENTATION = "22P02";

    @Autowired
    private JdbcTemplate jdbcTemplate;
    
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void shouldCreateEmptyItemTable() {

        Long result = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM item", Long.class);
        assertThat(result).isZero();
    }

    @Test
    void shouldPersistItem() {
        UUID id = UUID.randomUUID();
        String name = "Test Item";
        int availableQuantity = 10;

        int rowsAffected = insertItem(id, name, availableQuantity);

        assertThat(rowsAffected).isOne();

        Map<String, Object> result =
                jdbcTemplate.queryForMap("SELECT * FROM item where id = ?", id);

        assertThat(result.get("id")).isEqualTo(id);
        assertThat(result.get("name")).isEqualTo(name);
        assertThat(result.get("available_quantity")).isEqualTo(availableQuantity);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 10})
    void shouldAcceptNonNegativeAvailableQuantity(int availableQuantity) {

        UUID id = UUID.randomUUID();
        String name = "Test Item";

        assertThat(insertItem(id, name, availableQuantity)).isOne();
        assertThat(getAvailableQuantity(id)).isEqualTo(availableQuantity);
    }

    @Test
    void shouldRejectNegativeAvailableQuantity() {

        UUID id = UUID.randomUUID();
        String name = "Test Item";
        int availableQuantity = -1;

        assertThatThrownBy(() -> insertItem(id, name, availableQuantity)).isInstanceOf(DataIntegrityViolationException.class)
                .rootCause().hasMessageContaining("non_negative_quantity");
    }
    
    @ParameterizedTest(name = "Should reject null {3}")
    @MethodSource("provideNullValueArguments")
    void shouldRejectNullValues(UUID id, String name, Integer availableQuantity, String nullFieldName) {
        
        assertThatThrownBy(() -> insertItem(id, name, availableQuantity))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause()
                .hasMessageContaining("null value in column \"" + nullFieldName + "\"");
    }
    
    static Stream<Arguments> provideNullValueArguments() {
        
        UUID id = UUID.randomUUID();
        String name = "Test Item";
        Integer availableQuantity = 10;
        
        return Stream.of(
            Arguments.of(null, name, availableQuantity, "id"),
            Arguments.of(id, null, availableQuantity, "name"),
            Arguments.of(id, name, null, "available_quantity"));
    }


    @Test
    void shouldRejectDuplicateId() {
        
        UUID id = UUID.randomUUID();
        String firstName = "Test Item";
        String secondName = "Test Second Item";
        int firstAvailableQuantity = 10;
        int secondAvailableQuantity = 20;
        
        assertThat(insertItem(id, firstName, firstAvailableQuantity)).isOne();
        assertThatThrownBy(() -> insertItem(id, secondName, secondAvailableQuantity))
        .isInstanceOf(DuplicateKeyException.class);
    }

    private int insertItem(UUID id, String name, Integer availableQuantity) {
        return jdbcTemplate.update("INSERT INTO item(id, name, available_quantity) VALUES (?, ?, ?)" ,id, name, availableQuantity);
    }

    @Test
    void shouldRejectInvalidUuid() {
        String name = "Test Item";
        int availableQuantity = 10;

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO item(id, name, available_quantity) VALUES ('not a uuid', ?, ?)", name,
                availableQuantity)).isInstanceOf(DataIntegrityViolationException.class).rootCause()
                        .isInstanceOfSatisfying(SQLException.class,
                                exception -> assertThat(exception.getSQLState())
                                        .isEqualTo(INVALID_TEXT_REPRESENTATION));

    }

    @Test
    void shouldRejectUpdateToNegativeAvailableQuantity() {

        UUID id = UUID.randomUUID();
        String name = "Test Item";
        int originalQuantity = 10;
        int negativeQuantity = -15;
        TransactionTemplate nestedTransactionTemplate = new TransactionTemplate(transactionManager);
        nestedTransactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);


        assertThat(insertItem(id, name, originalQuantity)).isOne();
        assertThatThrownBy(() -> 
            nestedTransactionTemplate.executeWithoutResult(status ->
                jdbcTemplate.update(
                "UPDATE item SET available_quantity = ? WHERE id = ?",
                    negativeQuantity, id)))
            .isInstanceOf(DataIntegrityViolationException.class)
            .rootCause()
            .hasMessageContaining("non_negative_quantity");

        assertThat(getAvailableQuantity(id)).isEqualTo(originalQuantity);

    }

    private @Nullable Integer getAvailableQuantity(UUID id) {
        return jdbcTemplate.queryForObject("SELECT available_quantity FROM item WHERE id = ?",
                Integer.class, id);
    }

}
