package ar.leandro.patterns;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "DYNAMO_LOCAL_TESTS", matches = "true")
class DynamoStoreTest {
    @Test void isolatedTableAndConcurrentDuplicate() throws Exception {
        String table = "test-" + UUID.randomUUID();
        try (var client = new PatternsApplication().localClient()) {
            DynamoStore.createLocalTable(client, table);
            try {
                var store = new DynamoStore(client, table);
                ServiceTest.assertOnlyOnce(store, 2);
                var service = new ClassificationService(store);
                for (int i=0; i<2; i++) assertFalse(service.classify(new String[]{"A"}));
                assertEquals(new PatternStore.Counts(1,1), store.counts());
                assertEquals(3, client.scan(b -> b.tableName(table).consistentRead(true)).count().intValue());
            } finally {
                client.deleteTable(b -> b.tableName(table));
            }
        }
    }
}
