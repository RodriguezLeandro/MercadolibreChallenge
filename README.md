# API de clasificación de matrices

**Java 21 · Spring Boot · DynamoDB · JUnit 5**

El desafío de ingreso a Mercado Libre en 2022 pedía clasificar matrices de caracteres y contabilizar cada matriz una sola vez. Esta revisión parte de la [entrega original](https://github.com/RodriguezLeandro/MercadolibreChallenge/tree/fae4244b31452167f5a3e1daa36e34c5bc57e776). Es un ejercicio de selección con datos ficticios.

**La decisión central** fue separar el resultado de una consulta de su efecto en las estadísticas. Dos clientes pueden recibir la misma clasificación sin generar dos altas, aunque lleguen al mismo tiempo.

[Algoritmo](Mercadolibre-Challenge/src/main/java/ar/leandro/patterns/MatrixClassifier.java) · [Transacción](Mercadolibre-Challenge/src/main/java/ar/leandro/patterns/DynamoStore.java) · [Pruebas](Mercadolibre-Challenge/src/test/java/ar/leandro/patterns/) · [Contrato OpenAPI](openapi.yaml)

## Probar en local

Con JDK 21 y acceso a Maven Central, desde la raíz del repositorio, ejecutá los siguientes comandos. En Windows reemplazá `./mvnw` por `.\mvnw.cmd`.

```bash
cd Mercadolibre-Challenge
./mvnw clean verify
./mvnw spring-boot:run
```

El modo predeterminado usa memoria y empieza vacío en cada arranque. En otra terminal ejecutá dos veces el POST y consultá las estadísticas.

```bash
curl -i http://localhost:5000/mutant -H 'Content-Type: application/json' -d '{"dna":["AAAA","CCCC","TCTG","GTAC"]}'
curl http://localhost:5000/stats
```

Con una base nueva se espera un único registro tras ambos envíos.

```json
{"count_mutant_dna":1,"count_human_dna":0,"ratio":0.0}
```

## Cómo verificar el resultado

- La [prueba HTTP](Mercadolibre-Challenge/src/test/java/ar/leandro/patterns/ApiFlowTest.java) arranca Spring Boot en un puerto aleatorio. Envía el ejemplo dos veces, comprueba los contadores y verifica que se rechacen campos desconocidos.
- La [prueba del clasificador](Mercadolibre-Challenge/src/test/java/ar/leandro/patterns/MatrixClassifierTest.java) contrasta 12.000 matrices reproducibles con una referencia independiente. Agrupa celdas por fila, columna y ecuación de diagonal, y busca bloques completos en cada línea.
- La [prueba de persistencia](Mercadolibre-Challenge/src/test/java/ar/leandro/patterns/DynamoStoreTest.java) usa dos escrituras concurrentes en DynamoDB Local. Se ejecuta en [GitHub Actions](https://github.com/RodriguezLeandro/MercadolibreChallenge/actions/workflows/verify.yml) y se habilita localmente con los comandos de persistencia.

## Contrato y límites

| Entrada de POST /mutant | Respuesta | Efecto de la primera solicitud |
| --- | --- | --- |
| Al menos dos bloques | 200 | Sumar un mutante |
| Cero o un bloque | 403 por consigna | Sumar un humano |
| Matriz inválida o JSON mal formado | 400 | Ninguna escritura |
| Fallo del almacén | 503 | La escritura podría haberse confirmado. Reintentar es seguro |

`GET /stats` devuelve la razón mutantes/humanos. Si el denominador es cero se devuelve 0. El estado básico está en `GET /actuator/health`.

La matriz debe ser cuadrada, con lado de 1 a 1024 y símbolos A, C, G o T en mayúsculas. Se valida completa antes de clasificarla. Cada grupo de cuatro iguales suma una coincidencia. Cinco iguales contiguos suman una, ocho suman dos. Se permiten cruces de líneas distintas. Se recorren filas, columnas y las dos diagonales desde los bordes hasta la segunda coincidencia. El costo total es O(n²) en tiempo y O(1) en memoria auxiliar para una entrada ya deserializada.

## Persistencia y concurrencia

```bash
# Desde Mercadolibre-Challenge, con Docker Compose
docker compose up -d
DYNAMO_LOCAL_TESTS=true ./mvnw clean verify
./mvnw spring-boot:run -Dspring-boot.run.profiles=dynamo
# Al terminar, detener la aplicación y ejecutar docker compose down
```

El perfil `dynamo` inicializa la tabla local en el puerto 8000. La prueba de integración crea una tabla de nombre aleatorio en loopback y borra exclusivamente esa tabla. El perfil opcional `aws` requiere región y credenciales del entorno, además de una tabla previamente creada con clave de partición `pk` de tipo String. No se usan datos del almacenamiento de 2022. Ambos perfiles son excluyentes.

La clave de cada matriz deriva de sus caracteres en orden de filas mediante SHA-256. Una transacción combina un alta condicional con el incremento del contador. Tras una cancelación se consulta la clave con consistencia fuerte y se reintentan conflictos transitorios con espera limitada. El ítem agregado permite consultar estadísticas con una lectura sin recorrer la tabla. Ese ítem puede limitar la tasa de escritura. Antes de fragmentar contadores mediría p95, errores y conflictos bajo carga concurrente.

## Qué cambió desde 2022

- El caso de una sola secuencia pasó a ser una prueba de regresión. Se cuentan dos coincidencias incluso en la misma dirección.
- Se distinguen datos inválidos, clasificación negativa y errores de almacenamiento.
- La aplicación valida e identifica cada matriz antes de enviar una orden de escritura. La capa de negocio se puede probar sin Spring.
- La verificación de CI ejecuta pruebas de servicio, HTTP y DynamoDB Local y conserva informes de Surefire y JaCoCo. La cobertura se consulta en `target/site/jacoco/index.html` después de la ejecución.

El objetivo de tráfico alto del enunciado requiere una prueba de carga separada. No se afirma una capacidad de producción medida.
