package org.example.lab.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.example.lab.dto.ImportHistoryPageResponse;
import org.example.lab.dto.ImportHistoryResponse;
import org.example.lab.dto.ImportHumanRequest;
import org.example.lab.exception.GlobalExceptionHandler;
import org.example.lab.model.AppUser;
import org.example.lab.model.Car;
import org.example.lab.model.HumanBeing;
import org.example.lab.model.ImportHistory;
import org.example.lab.model.ImportStatus;
import org.example.lab.model.UserRole;
import org.example.lab.realtime.UpdateResource;
import org.example.lab.repository.AppUserRepository;
import org.example.lab.repository.CarRepository;
import org.example.lab.repository.CoordinatesRepository;
import org.example.lab.repository.HumanRepository;
import org.example.lab.repository.ImportFileRepository;
import org.example.lab.repository.ImportHistoryRepository;

@ApplicationScoped
@Transactional
public class ImportTransactionService {
    private static final Logger LOG = Logger.getLogger(ImportTransactionService.class.getName());

    @Inject
    ImportFileRepository files;
    @Inject
    AppUserRepository users;
    @Inject
    CoordinatesService coordinates;
    @Inject
    CoordinatesRepository coordinatesRepository;
    @Inject
    CarRepository cars;
    @Inject
    HumanRepository humans;
    @Inject
    ImportHistoryRepository historyRepository;
    @Inject
    Event<UpdateResource> changes;

    public ImportHistoryPageResponse history(String username, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new WebApplicationException(GlobalExceptionHandler.response(400,
                    "Номер страницы должен быть от 0, размер — от 1 до 100, смещение — не больше 2147483647"));
        }

        AppUser user = requireUser(username);
        Long userId = (user.getRole() == UserRole.ADMIN) ? null : user.getId();
        long total = historyRepository.count(userId);
        List<ImportHistoryResponse> items = new ArrayList<>();
        if ((long) page * size < total) {
            for (ImportHistory history : historyRepository.findPage(userId, page, size)) {
                items.add(new ImportHistoryResponse(
                        history.id,
                        history.status,
                        history.user.getUsername(),
                        history.status == ImportStatus.SUCCESS ? history.addedCount : null,
                        history.status == ImportStatus.FAILED ? history.errorMessage : null,
                        history.status == ImportStatus.SUCCESS ? history.originalName : null));
            }
        }
        return new ImportHistoryPageResponse(items, total, page, size);
    }

    public ImportHistory fileForDownload(String username, int id) {
        AppUser user = requireUser(username);
        ImportHistory history = historyRepository.findById(id);
        if (history == null || history.status != ImportStatus.SUCCESS) {
            throw new WebApplicationException(GlobalExceptionHandler.response(404, "Файл импорта не найден"));
        }
        if (user.getRole() != UserRole.ADMIN && !user.getId().equals(history.user.getId())) {
            throw new WebApplicationException(GlobalExceptionHandler.response(403, "Недостаточно прав"));
        }
        return history;
    }

    public ImportHistory start(String username, String filename) {
        ImportHistory history = new ImportHistory();
        history.user = requireUser(username);
        history.status = ImportStatus.PENDING;
        history.originalName = filename;
        history.objectKey = UUID.randomUUID().toString();
        historyRepository.save(history);
        return history;
    }

    @Transactional(rollbackOn = Exception.class)
    public ImportHistory importHumans(int id, byte[] bytes, List<ImportHumanRequest> records) throws Exception {
        coordinatesRepository.useSerializableIsolation();
        
        // Блокировка защищает активный импорт от очистки до конца транзакции.
        ImportHistory history = historyRepository.lock(id);
        if (history.status != ImportStatus.PENDING) {
            throw new IllegalStateException("Импорт уже завершён или передан на очистку");
        }

        LOG.info(history.objectKey + " Начало PUT");
        files.put(history.objectKey, bytes);
        LOG.info(history.objectKey + " PUT выполнен");

        if (Files.exists(Path.of("/demo/fail-after-put"))) {
            throw new RuntimeException("DEMO_AFTER_PUT");
        }

        for (ImportHumanRequest input : records) {
            HumanBeing human = new HumanBeing();
            human.name = input.name;
            human.coordinates = coordinates.findOrCreate(input.coordinates.x, input.coordinates.y);
            human.realHero = input.realHero;
            human.hasToothpick = input.hasToothpick;
            if (input.car != null) {
                Car car = new Car();
                car.name = input.car.name;
                car.cool = input.car.cool;
                car.color = input.car.color;
                cars.save(car);
                human.car = car;
            }
            human.mood = input.mood;
            human.impactSpeed = input.impactSpeed;
            human.soundtrackName = input.soundtrackName;
            human.minutesOfWaiting = input.minutesOfWaiting;
            human.weaponType = input.weaponType;
            humans.save(human);
        }

        history.status = ImportStatus.SUCCESS;
        history.addedCount = records.size();
        changes.fire(UpdateResource.ALL);
        return history;
    }

    public ImportHistory requestCleanup(int id, String message) {
        ImportHistory history = historyRepository.lock(id);
        if (history.status != ImportStatus.PENDING) {
            return null;
        }
        history.status = ImportStatus.CLEANUP;
        history.errorMessage = message;
        return history;
    }

    public List<ImportHistory> claimUnfinished() {
        List<ImportHistory> unfinished = historyRepository.lockForCleanup();
        for (ImportHistory history : unfinished) {
            if (history.status == ImportStatus.PENDING) {
                history.status = ImportStatus.CLEANUP;
                history.errorMessage = "Импорт прерван";
            }
        }
        return unfinished;
    }

    public void finishCleanup(int id) {
        ImportHistory history = historyRepository.lock(id);
        if (history.status == ImportStatus.CLEANUP) {
            history.status = ImportStatus.FAILED;
            history.objectKey = null;
        }
    }

    public void recordFailure(String username, String message) {
        ImportHistory history = new ImportHistory();
        history.user = requireUser(username);
        history.status = ImportStatus.FAILED;
        history.errorMessage = message.substring(0, Math.min(message.length(), 255));
        historyRepository.save(history);
    }

    private AppUser requireUser(String username) {
        AppUser user = users.findByUsername(username);
        if (user == null) {
            String message = "Войдите в систему";
            throw new WebApplicationException(message, GlobalExceptionHandler.response(401, message));
        }
        return user;
    }
}
