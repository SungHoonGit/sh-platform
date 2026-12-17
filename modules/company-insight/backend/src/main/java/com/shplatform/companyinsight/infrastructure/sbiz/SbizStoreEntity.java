package com.shplatform.companyinsight.infrastructure.sbiz;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "sbiz_stores")
public class SbizStoreEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bizes_id", nullable = false, length = 30)
    private String bizesId;

    @Column(name = "bizes_nm", nullable = false, length = 200)
    private String bizesNm;

    @Column(name = "brch_nm", length = 100)
    private String brchNm;

    @Column(name = "inds_lcls_cd", length = 10)
    private String indsLclsCd;

    @Column(name = "inds_lcls_nm", length = 50)
    private String indsLclsNm;

    @Column(name = "inds_mcls_cd", length = 10)
    private String indsMclsCd;

    @Column(name = "inds_mcls_nm", length = 50)
    private String indsMclsNm;

    @Column(name = "inds_scls_cd", length = 10)
    private String indsSclsCd;

    @Column(name = "inds_scls_nm", length = 100)
    private String indsSclsNm;

    @Column(name = "ksic_cd", length = 10)
    private String ksicCd;

    @Column(name = "ksic_nm", length = 100)
    private String ksicNm;

    @Column(name = "ctprvn_cd", length = 5)
    private String ctprvnCd;

    @Column(name = "ctprvn_nm", length = 30)
    private String ctprvnNm;

    @Column(name = "signgu_cd", length = 10)
    private String signguCd;

    @Column(name = "signgu_nm", length = 30)
    private String signguNm;

    @Column(name = "adong_cd", length = 15)
    private String adongCd;

    @Column(name = "adong_nm", length = 30)
    private String adongNm;

    @Column(name = "lno_adr", length = 500)
    private String lnoAdr;

    @Column(name = "rdnm_adr", length = 500)
    private String rdnmAdr;

    @Column(name = "new_zipcd", length = 10)
    private String newZipcd;

    @Column(name = "lat")
    private BigDecimal lat;

    @Column(name = "lon")
    private BigDecimal lon;

    @Column(name = "stdr_ym", length = 6)
    private String stdrYm;

    @Column(name = "collected_at", nullable = false)
    private LocalDateTime collectedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getBizesId() { return bizesId; }
    public String getBizesNm() { return bizesNm; }
    public String getLat() { return lat == null ? null : lat.toPlainString(); }
    public String getLon() { return lon == null ? null : lon.toPlainString(); }

    public void setBizesId(String bizesId) { this.bizesId = bizesId; }
    public void setBizesNm(String bizesNm) { this.bizesNm = bizesNm; }
    public void setBrchNm(String brchNm) { this.brchNm = brchNm; }
    public void setIndsLclsCd(String indsLclsCd) { this.indsLclsCd = indsLclsCd; }
    public void setIndsLclsNm(String indsLclsNm) { this.indsLclsNm = indsLclsNm; }
    public void setIndsMclsCd(String indsMclsCd) { this.indsMclsCd = indsMclsCd; }
    public void setIndsMclsNm(String indsMclsNm) { this.indsMclsNm = indsMclsNm; }
    public void setIndsSclsCd(String indsSclsCd) { this.indsSclsCd = indsSclsCd; }
    public void setIndsSclsNm(String indsSclsNm) { this.indsSclsNm = indsSclsNm; }
    public void setKsicCd(String ksicCd) { this.ksicCd = ksicCd; }
    public void setKsicNm(String ksicNm) { this.ksicNm = ksicNm; }
    public void setCtprvnCd(String ctprvnCd) { this.ctprvnCd = ctprvnCd; }
    public void setCtprvnNm(String ctprvnNm) { this.ctprvnNm = ctprvnNm; }
    public void setSignguCd(String signguCd) { this.signguCd = signguCd; }
    public void setSignguNm(String signguNm) { this.signguNm = signguNm; }
    public void setAdongCd(String adongCd) { this.adongCd = adongCd; }
    public void setAdongNm(String adongNm) { this.adongNm = adongNm; }
    public void setLnoAdr(String lnoAdr) { this.lnoAdr = lnoAdr; }
    public void setRdnmAdr(String rdnmAdr) { this.rdnmAdr = rdnmAdr; }
    public void setNewZipcd(String newZipcd) { this.newZipcd = newZipcd; }
    public void setLat(BigDecimal lat) { this.lat = lat; }
    public void setLon(BigDecimal lon) { this.lon = lon; }
    public void setStdrYm(String stdrYm) { this.stdrYm = stdrYm; }
    public void setCollectedAt(LocalDateTime collectedAt) { this.collectedAt = collectedAt; }
}
