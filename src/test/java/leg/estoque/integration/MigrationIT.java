package leg.estoque.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Se o contexto sobe, o Flyway aplicou as migrations e o Hibernate (ddl-auto=validate)
 * confirmou que as entidades batem com o schema. Estes testes só deixam isso explícito.
 */
class MigrationIT extends AbstractIntegrationTest {

    @Test
    @DisplayName("Flyway: todas as migrations devem ter sido aplicadas com sucesso")
    void migrations_aplicadasComSucesso() {
        Integer total = jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history", Integer.class);
        Integer falhas = jdbc.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE success = false", Integer.class);

        assertTrue(total != null && total >= 1, "Nenhuma migration registrada no flyway_schema_history");
        assertEquals(0, falhas);
    }

    @Test
    @DisplayName("Schema: tabelas principais devem existir")
    void tabelasPrincipais_devemExistir() {
        for (String tabela : new String[]{"users", "produtos"}) {
            Integer existe = jdbc.queryForObject(
                    "SELECT count(*) FROM information_schema.tables "
                            + "WHERE table_schema = 'public' AND table_name = ?",
                    Integer.class, tabela);

            assertEquals(1, existe, "Tabela não encontrada: " + tabela);
        }
    }
}