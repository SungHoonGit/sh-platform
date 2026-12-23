package com.shplatform.companyinsight.infrastructure.region;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "legal_districts")
public class LegalDistrictEntity {

    @Id
    @Column(name = "region_cd", length = 10)
    private String regionCd;

    @Column(name = "sido_cd", length = 10)
    private String sidoCd;

    @Column(name = "sgg_cd", length = 10)
    private String sggCd;

    @Column(name = "umd_cd", length = 10)
    private String umdCd;

    @Column(name = "ri_cd", length = 10)
    private String riCd;

    @Column(name = "locatadd_nm", length = 200)
    private String locataddNm;

    @Column(name = "locallow_nm", length = 100)
    private String locallowNm;

    @Column(name = "locathigh_cd", length = 10)
    private String locathighCd;

    @Column(name = "locat_order")
    private Integer locatOrder;

    @Column(name = "locat_rm", length = 500)
    private String locatRm;

    @Column(name = "adpt_de", length = 8)
    private String adptDe;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    protected LegalDistrictEntity() {}

    public LegalDistrictEntity(String regionCd, String sidoCd, String sggCd, String umdCd, String riCd,
                               String locataddNm, String locallowNm, String locathighCd, Integer locatOrder,
                               String locatRm, String adptDe) {
        this.regionCd = regionCd;
        this.sidoCd = sidoCd;
        this.sggCd = sggCd;
        this.umdCd = umdCd;
        this.riCd = riCd;
        this.locataddNm = locataddNm;
        this.locallowNm = locallowNm;
        this.locathighCd = locathighCd;
        this.locatOrder = locatOrder;
        this.locatRm = locatRm;
        this.adptDe = adptDe;
        this.updatedAt = LocalDateTime.now();
    }

    public String getRegionCd() { return regionCd; }
    public String getSidoCd() { return sidoCd; }
    public String getSggCd() { return sggCd; }
    public String getUmdCd() { return umdCd; }
    public String getRiCd() { return riCd; }
    public String getLocataddNm() { return locataddNm; }
    public String getLocallowNm() { return locallowNm; }
    public String getLocathighCd() { return locathighCd; }
    public Integer getLocatOrder() { return locatOrder; }
    public String getLocatRm() { return locatRm; }
    public String getAdptDe() { return adptDe; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
