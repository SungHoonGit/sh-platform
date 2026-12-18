package com.shplatform.companyinsight.domain.sync;

import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunEntity;
import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunRepository;
import java.time.LocalDateTime;
import java.util.function.Function;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SyncRunServiceImpl implements SyncRunService {

    private static final Logger log = LoggerFactory.getLogger(SyncRunServiceImpl.class);
    private static final int MESSAGE_MAX = 1000;

    private final IngestionRunRepository repository;

    public SyncRunServiceImpl(IngestionRunRepository repository) {
        this.repository = repository;
    }

    @Override
    public <T> T execute(String sourceCode, String runType, Supplier<T> action, Function<T, RunCounts> counts) {
        IngestionRunEntity run = new IngestionRunEntity();
        run.setSourceCode(sourceCode);
        run.setRunType(runType);
        run.setStatus("RUNNING");
        run.setStartedAt(LocalDateTime.now());
        run = repository.save(run);

        try {
            T result = action.get();
            RunCounts c = counts.apply(result);
            if (c != null) {
                run.setTotalCount(c.total());
                run.setSuccessCount(c.success());
                run.setFailCount(c.fail());
                run.setMessage(truncate(c.message()));
                run.setStatus(status(c));
            } else {
                run.setStatus("SUCCESS");
            }
            run.setEndedAt(LocalDateTime.now());
            repository.save(run);
            return result;
        } catch (RuntimeException ex) {
            run.setStatus("FAILED");
            run.setEndedAt(LocalDateTime.now());
            run.setMessage(truncate(ex.getClass().getSimpleName() + ": " + ex.getMessage()));
            repository.save(run);
            log.warn("sync run failed source={} type={}: {}", sourceCode, runType, ex.toString());
            throw ex;
        }
    }

    private String status(RunCounts counts) {
        int fail = counts.fail() == null ? 0 : counts.fail();
        int success = counts.success() == null ? 0 : counts.success();
        if (fail <= 0) return "SUCCESS";
        return success > 0 ? "PARTIAL" : "FAILED";
    }

    private String truncate(String message) {
        if (message == null) return null;
        return message.length() > MESSAGE_MAX ? message.substring(0, MESSAGE_MAX) : message;
    }
}
