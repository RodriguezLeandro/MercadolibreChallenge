package ar.leandro.patterns;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@SpringBootApplication
public class PatternsApplication {
    public static void main(String[] args) {
        SpringApplication.run(PatternsApplication.class, args);
    }

    @Bean ClassificationService service(PatternStore store) { return new ClassificationService(store); }

    @Bean @Profile("!dynamo & !aws")
    PatternStore demo() { return new MemoryStore(); }

    @Bean @Profile("dynamo & !aws")
    DynamoDbClient localClient() {
        return DynamoDbClient.builder()
            .region(Region.US_EAST_1)
            .endpointOverride(URI.create("http://127.0.0.1:8000"))
            .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("local", "local")))
            .build();
    }

    @Bean @Profile("aws & !dynamo")
    DynamoDbClient cloudClient() { return DynamoDbClient.create(); }

    @Bean @Profile("dynamo & !aws")
    PatternStore local(DynamoDbClient client, @Value("${patterns.table}") String table) {
        DynamoStore.createLocalTable(client, table);
        return new DynamoStore(client, table);
    }

    @Bean @Profile("aws & !dynamo")
    PatternStore cloud(DynamoDbClient client, @Value("${patterns.table}") String table) {
        return new DynamoStore(client, table);
    }
}
