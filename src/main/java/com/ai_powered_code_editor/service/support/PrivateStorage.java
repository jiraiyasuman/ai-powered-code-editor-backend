package com.ai_powered_code_editor.service.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;

@Component
public class PrivateStorage {
    private static final Logger log = LoggerFactory.getLogger(PrivateStorage.class);
    private final Path root;
    public PrivateStorage(@Value("${app.storage.private-directory:./private-storage}") String directory) throws IOException {
        root = Path.of(directory).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }
    private Path path(String key) {
        return root.resolve(UUID.fromString(key).toString());
    }
    public String write(byte[] content) {
        if (!TransactionSynchronizationManager.isSynchronizationActive())
            throw new IllegalStateException("Storage write requires a service transaction");
        String key = UUID.randomUUID().toString();
        boolean created = false;
        try (var output = Files.newOutputStream(path(key), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            created = true; output.write(content);
        } catch (IOException ex) {
            if (created) remove(key);
            throw new IllegalStateException("Private storage write failed", ex);
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) remove(key);
            }
        });
        return key;
    }
    public byte[] read(String key) {
        try { return Files.readAllBytes(path(key)); }
        catch (IOException ex) { throw new IllegalStateException("Private storage read failed", ex); }
    }
    public void deleteAfterCommit(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { remove(key); }
        });
    }
    private void remove(String key) {
        try { Files.deleteIfExists(path(key)); }
        catch (IOException ex) { log.warn("Private object cleanup failed; reconciliation required"); }
    }
}
