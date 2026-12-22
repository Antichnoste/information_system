package org.example.lab.service;

import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import org.example.lab.model.ImportHistory;

@Singleton
@Startup
public class ImportCleanupService {
    @Inject
    ImportTransactionService transactions;
    @Inject
    ImportService imports;

    @Schedule(hour = "*", minute = "*", second = "0", persistent = false)
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void cleanup() {
        for (ImportHistory history : transactions.claimUnfinished()) {
            imports.cleanupFile(history);
        }
    }
}
