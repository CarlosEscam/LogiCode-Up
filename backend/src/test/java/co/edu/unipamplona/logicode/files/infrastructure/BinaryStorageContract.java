package co.edu.unipamplona.logicode.files.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import co.edu.unipamplona.logicode.files.application.BinaryStorage;
import org.junit.jupiter.api.Test;

/**
 * Contrato del puerto BinaryStorage (guía 7 de Software III): las mismas pruebas para la carpeta local y para MinIO.
 * Cada implementación solo dice cómo se crea.
 */
abstract class BinaryStorageContract {

    abstract BinaryStorage storage();

    private BinaryStorage.StagedFile stage(String text, long max) throws Exception {
        return storage().stage(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), max);
    }

    @Test
    void whatIsCommittedIsReadBackExactlyWithItsSizeAndSha256() throws Exception {
        BinaryStorage.StagedFile staged = stage("Algoritmo suma\nFinAlgoritmo\n", 1_000);
        assertThat(staged.size()).isEqualTo(28);
        assertThat(staged.sha256()).isEqualTo(java.util.HexFormat.of().formatHex(java.security.MessageDigest
                .getInstance("SHA-256").digest("Algoritmo suma\nFinAlgoritmo\n".getBytes(StandardCharsets.UTF_8))));
        String key = storage().commit(staged);
        storage().discard(staged);
        try (InputStream in = storage().open(key).getInputStream()) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("Algoritmo suma\nFinAlgoritmo\n");
        }
    }

    @Test
    void theSameContentTwiceGetsTwoDifferentRandomKeys() throws Exception {
        BinaryStorage.StagedFile a = stage("igual", 100);
        BinaryStorage.StagedFile b = stage("igual", 100);
        assertThat(a.sha256()).isEqualTo(b.sha256());
        assertThat(storage().commit(a)).isNotEqualTo(storage().commit(b));
    }

    @Test
    void aFileOverTheLimitIsRejectedWhileReading() {
        assertThatThrownBy(() -> stage("x".repeat(101), 100)).isInstanceOf(BinaryStorage.TooLargeException.class);
    }

    @Test
    void deletingTwiceDoesNotFailAndTheFileIsGone() throws Exception {
        String key = storage().commit(stage("borrar", 100));
        storage().delete(key);
        assertThatCode(() -> storage().delete(key)).doesNotThrowAnyException();
        assertThatThrownBy(() -> storage().open(key)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Falta en el almacenamiento");
    }
}
