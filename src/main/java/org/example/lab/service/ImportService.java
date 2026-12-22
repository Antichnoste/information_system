package org.example.lab.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import java.io.InputStream;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.example.lab.dto.ImportHistoryPageResponse;
import org.example.lab.dto.ImportHumanRequest;
import org.example.lab.model.ImportHistory;
import org.example.lab.repository.ImportFileRepository;

@ApplicationScoped
public class ImportService {
    private static final Logger LOG = Logger.getLogger(ImportService.class.getName());

    @Inject
    ImportFileParser parser;
    @Inject
    ImportFileRepository files; // работа с MinIO
    @Inject
    ImportTransactionService transactions; // работа с PostgreSQL

    public ImportHistoryPageResponse history(String username, int page, int size) {
        return transactions.history(username, page, size);
    }

    public record Download(String filename, byte[] bytes) {}

    public Download download(String username, int id) throws Exception {
        ImportHistory history = transactions.fileForDownload(username, id);
        return new Download(history.originalName, files.get(history.objectKey));
    }

    public ImportHistory upload(String username, String filename, InputStream input) throws Exception {
        ImportHistory pending = null;
        try {
            byte[] bytes = parser.readFile(input);
            List<ImportHumanRequest> records = parser.parse(bytes);

            pending = transactions.start(username, filename);
            LOG.info(pending.objectKey + " PENDING, импорт " + pending.id);
            ImportHistory result = transactions.importHumans(pending.id, bytes, records);
            LOG.info(result.objectKey + " COMMIT, импорт " + result.id);
            return result;
        } catch (Exception error) {
            try {
                if (pending != null) {
                    LOG.warning(pending.objectKey + " Ошибка импорта: " + error);
                    ImportHistory cleanup = transactions.requestCleanup(pending.id, "Не удалось выполнить импорт");
                    if (cleanup != null) {
                        cleanupFile(cleanup);
                    }
                } else if (error instanceof WebApplicationException) {
                    transactions.recordFailure(username, error.getMessage());
                }
            } catch (Exception historyError) {
                LOG.log(Level.WARNING, "Не удалось обновить историю импорта", historyError);
            }
            throw error;
        }
    }

    public void cleanupFile(ImportHistory history) {
        try {
            files.delete(history.objectKey);
            transactions.finishCleanup(history.id);
            LOG.info(history.objectKey + " DELETE выполнен, импорт " + history.id + " FAILED");
        } catch (Exception error) {
            LOG.log(Level.WARNING, history.objectKey + " Повторим очистку по таймеру", error);
        }
    }
}
