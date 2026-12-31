package ar.leandro.patterns;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

final class DynamoStore implements PatternStore {
    private final DynamoDbClient db;
    private final String table;

    DynamoStore(DynamoDbClient db, String table) {
        this.db = db;
        this.table = table;
    }

    static void createLocalTable(DynamoDbClient db, String table) {
        try {
            db.createTable(b -> b.tableName(table).billingMode(BillingMode.PAY_PER_REQUEST)
                .attributeDefinitions(AttributeDefinition.builder().attributeName("pk")
                    .attributeType(ScalarAttributeType.S).build())
                .keySchema(KeySchemaElement.builder().attributeName("pk").keyType(KeyType.HASH).build()));
        } catch (ResourceInUseException exists) {
            // Local restarts reuse the existing table. Never truncate it.
        }
        try (var waiter = db.waiter()) {
            waiter.waitUntilTableExists(b -> b.tableName(table)).matched().response().orElseThrow();
        }
    }

    private static Map<String, AttributeValue> key(String id) {
        return Map.of("pk", AttributeValue.builder().s(id).build());
    }

    @Override public void recordOnce(MatrixClassifier.Result result) {
        String id = "matrix#" + result.key();
        var insert = Put.builder().tableName(table)
            .item(Map.of("pk", key(id).get("pk"), "mutant", AttributeValue.builder().bool(result.mutant()).build()))
            .conditionExpression("attribute_not_exists(pk)").build();
        var increment = Update.builder().tableName(table).key(key("total"))
            .updateExpression("ADD #counter :one")
            .expressionAttributeNames(Map.of("#counter", result.mutant() ? "mutants" : "humans"))
            .expressionAttributeValues(Map.of(":one", AttributeValue.builder().n("1").build())).build();
        var tx = TransactWriteItemsRequest.builder().transactItems(
            TransactWriteItem.builder().put(insert).build(),
            TransactWriteItem.builder().update(increment).build()).build();
        for (int attempt = 0; ; attempt++) {
            try {
                db.transactWriteItems(tx);
                return;
            } catch (TransactionCanceledException e) {
                // A consistent read also covers a lost response followed by a retry.
                if (!read(id).isEmpty()) return;
                boolean conflict = e.cancellationReasons().stream()
                    .anyMatch(reason -> "TransactionConflict".equals(reason.code()));
                if (!conflict || attempt >= 4) throw new Unavailable(e);
                try {
                    Thread.sleep(ThreadLocalRandom.current().nextLong(10L, 30L << attempt));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new Unavailable(interrupted);
                }
            } catch (SdkException e) {
                throw new Unavailable(e);
            }
        }
    }

    private Map<String, AttributeValue> read(String pk) {
        try {
            return db.getItem(b -> b.tableName(table).key(key(pk)).consistentRead(true)).item();
        } catch (SdkException e) {
            throw new Unavailable(e);
        }
    }

    @Override public Counts counts() {
        var item = read("total");
        return new Counts(count(item,"mutants"), count(item,"humans"));
    }

    private static long count(Map<String, AttributeValue> item, String field) {
        return item.containsKey(field) ? Long.parseLong(item.get(field).n()) : 0;
    }
}
