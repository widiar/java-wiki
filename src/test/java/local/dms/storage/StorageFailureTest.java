package local.dms.storage;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StorageFailureTest {
    @TempDir Path root;
    JdbcTemplate db = mock(JdbcTemplate.class);

    @Test
    void rollbackRemovesNewFileAndLeavesExistingFilesUntouched() throws Exception {
        var store = new ImageStore(root, db);
        var other = Files.createFile(root.resolve(UUID.randomUUID().toString()));
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", bytes);
        TransactionSynchronizationManager.initSynchronization();
        try {
            var id = store.save(bytes.toByteArray()).id();
            for (var callback : TransactionSynchronizationManager.getSynchronizations()) {
                callback.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            }
            assertFalse(Files.exists(root.resolve(id.toString())));
            assertTrue(Files.exists(other));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void failedDeleteIsRetriedWithoutDeletingOtherFiles() throws Exception {
        var id = UUID.randomUUID();
        var path = Files.createDirectory(root.resolve(id.toString()));
        var blocker = Files.createFile(path.resolve("block"));
        when(db.queryForList(anyString(), eq(UUID.class))).thenReturn(java.util.List.of(id));
        var cleanup = new ImageCleanup(root, db);
        cleanup.drain();
        verify(db, never()).update(startsWith("DELETE"), eq(id));
        Files.delete(blocker);
        cleanup.drain();
        verify(db).update(startsWith("DELETE"), eq(id));
        assertFalse(Files.exists(path));
    }
}
