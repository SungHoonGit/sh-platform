package com.shplatform.companyinsight.domain.sync;

import com.shplatform.companyinsight.domain.profile.CompanyProfileService;
import com.shplatform.companyinsight.domain.fsc.FinanceService;
import com.shplatform.companyinsight.domain.geocode.GeocodingService;
import com.shplatform.companyinsight.domain.kcomwel.EmploymentInsuranceService;
import com.shplatform.companyinsight.domain.nps.NpsImportService;
import com.shplatform.companyinsight.domain.nts.NtsStatusService;
import com.shplatform.companyinsight.domain.opendart.OpenDartProfileService;
import java.time.Year;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Daily automatic data refresh chain (OpenDART -> FSC -> NTS -> insurance -> finance -> geocode). */
@Component
@ConditionalOnProperty(name = "company-insight.sync.enabled", havingValue = "true", matchIfMissing = true)
public class AutoSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(AutoSyncScheduler.class);

    private final OpenDartProfileService openDartProfileService;
    private final CompanyProfileService companyProfileService;
    private final NtsStatusService ntsStatusService;
    private final EmploymentInsuranceService employmentInsuranceService;
    private final FinanceService financeService;
    private final GeocodingService geocodingService;
    private final NpsImportService npsImportService;
    private final int openDartLimit;
    private final int profileLimit;
    private final int ntsLimit;
    private final int employmentLimit;
    private final int financeLimit;
    private final int geocodeLimit;
    private final int npsHistoryMonths;
    private final int npsHistoryLimit;

    public AutoSyncScheduler(
            OpenDartProfileService openDartProfileService,
            CompanyProfileService companyProfileService,
            NtsStatusService ntsStatusService,
            EmploymentInsuranceService employmentInsuranceService,
            FinanceService financeService,
            GeocodingService geocodingService,
            NpsImportService npsImportService,
            @Value("${company-insight.sync.opendart-limit:200}") int openDartLimit,
            @Value("${company-insight.sync.profile-limit:100}") int profileLimit,
            @Value("${company-insight.sync.nts-limit:2000}") int ntsLimit,
            @Value("${company-insight.sync.employment-insurance-limit:200}") int employmentLimit,
            @Value("${company-insight.sync.finance-limit:100}") int financeLimit,
            @Value("${company-insight.sync.geocode-limit:200}") int geocodeLimit,
            @Value("${company-insight.sync.nps-history-months:12}") int npsHistoryMonths,
            @Value("${company-insight.sync.nps-history-limit:100}") int npsHistoryLimit) {
        this.openDartProfileService = openDartProfileService;
        this.companyProfileService = companyProfileService;
        this.ntsStatusService = ntsStatusService;
        this.employmentInsuranceService = employmentInsuranceService;
        this.financeService = financeService;
        this.geocodingService = geocodingService;
        this.npsImportService = npsImportService;
        this.openDartLimit = openDartLimit;
        this.profileLimit = profileLimit;
        this.ntsLimit = ntsLimit;
        this.employmentLimit = employmentLimit;
        this.financeLimit = financeLimit;
        this.geocodeLimit = geocodeLimit;
        this.npsHistoryMonths = npsHistoryMonths;
        this.npsHistoryLimit = npsHistoryLimit;
    }

    @Scheduled(cron = "${company-insight.sync.cron:0 0 3 * * *}", zone = "Asia/Seoul")
    public void runDaily() {
        log.info("auto sync start");
        run("opendart", () -> {
            if (openDartLimit > 0) openDartProfileService.syncProfiles(openDartLimit);
        });
        run("profile", () -> {
            if (profileLimit > 0) companyProfileService.syncProfiles(profileLimit);
        });
        run("nts", () -> {
            if (ntsLimit > 0) ntsStatusService.syncStatus(ntsLimit);
        });
        run("employment-insurance", () -> {
            if (employmentLimit > 0) employmentInsuranceService.sync(employmentLimit);
        });
        run("finance", () -> {
            if (financeLimit > 0) {
                financeService.syncFinance(String.valueOf(Year.now().minusYears(1).getValue()), financeLimit);
            }
        });
        run("geocode", () -> {
            if (geocodeLimit > 0) geocodingService.geocodePending(geocodeLimit);
        });
        run("nps-history", () -> {
            if (npsHistoryLimit > 0) npsImportService.importHistory(npsHistoryMonths, npsHistoryLimit);
        });
        log.info("auto sync done");
    }

    private void run(String name, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            log.warn("auto sync {} failed: {}", name, ex.toString());
        }
    }
}
