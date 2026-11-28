package co.edu.unipamplona.logicode.files.infrastructure;

import java.nio.file.Path;

import co.edu.unipamplona.logicode.files.application.BinaryStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

/** Contrato de BinaryStorage con la carpeta local (fuera de Docker y en pruebas). */
class LocalBinaryStorageContractTest extends BinaryStorageContract {

    @TempDir
    Path dir;

    private BinaryStorage storage;

    @BeforeEach
    void setUp() throws Exception {
        storage = new LocalBinaryStorage(dir);
    }

    @Override
    BinaryStorage storage() {
        return storage;
    }
}
