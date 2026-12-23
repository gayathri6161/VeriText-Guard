package com.veritextguard.config;

import com.veritextguard.service.StorageReconciliationService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Deterministic startup storage reconciliation running after bootstrap admin (@Order(1)),
 * sample corpus seeding (@Order(2)), and processing job recovery (@Order(3)).
 */
@Component
@Order(4)
public class StorageReconciliationRunner implements ApplicationRunner {

    private final StorageReconciliationService storageReconciliationService;

    public StorageReconciliationRunner(StorageReconciliationService storageReconciliationService) {
        this.storageReconciliationService = storageReconciliationService;
    }

    @Override
    public void run(ApplicationArguments args) {
        storageReconciliationService.reconcileDeletedAndStaleFiles();
    }
}
