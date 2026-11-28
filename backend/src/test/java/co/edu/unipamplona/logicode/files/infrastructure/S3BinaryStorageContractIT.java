package co.edu.unipamplona.logicode.files.infrastructure;

import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;

import co.edu.unipamplona.logicode.files.application.BinaryStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Contrato de BinaryStorage con MinIO, la misma imagen de docker-compose.yml. */
@Testcontainers
class S3BinaryStorageContractIT extends BinaryStorageContract {

    @Container
    static final GenericContainer<?> MINIO = new GenericContainer<>("pgsty/minio:RELEASE.2026-08-04T00-00-00Z")
            .withCommand("server", "/data")
            .withEnv("MINIO_ROOT_USER", "logicode")
            .withEnv("MINIO_ROOT_PASSWORD", "clave-de-prueba")
            .withExposedPorts(9000)
            .waitingFor(Wait.forHttp("/minio/health/live").forPort(9000));

    @TempDir
    Path dir;

    private BinaryStorage storage;

    @BeforeEach
    void setUp() throws Exception {
        URI endpoint = URI.create("http://" + MINIO.getHost() + ":" + MINIO.getMappedPort(9000));
        S3ObjectClient client = new S3ObjectClient(endpoint, "logicode", "logicode", "clave-de-prueba", "us-east-1",
                Clock.systemUTC());
        client.ensureBucket();
        storage = new S3BinaryStorage(new LocalBinaryStorage(dir), client);
    }

    @Override
    BinaryStorage storage() {
        return storage;
    }
}
