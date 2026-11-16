package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an individual line-item measurement record in a Measurement Book.
 * Maps to table: mb_entries
 */
@Entity
@Table(name = "mb_entries")
public class MbEntry {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mb_id", nullable = false)
    private MeasurementBook measurementBook;

    @Column(name = "folio_page_number", length = 32, nullable = false)
    private String folioPageNumber;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "item_code", length = 64)
    private String itemCode;

    @Column(name = "normalized_item_description", columnDefinition = "TEXT", nullable = false)
    private String normalizedItemDescription;

    @Column(name = "specification_grade", length = 64)
    private String specificationGrade;

    @Column(name = "sor_edition_year")
    private Integer sorEditionYear;

    @Column(name = "region", length = 64)
    private String region;

    @Column(name = "number_of_units", precision = 10, scale = 3, nullable = false)
    private BigDecimal numberOfUnits;

    @Column(name = "length_m", precision = 10, scale = 3)
    private BigDecimal lengthM;

    @Column(name = "breadth_m", precision = 10, scale = 3)
    private BigDecimal breadthM;

    @Column(name = "depth_m", precision = 10, scale = 3)
    private BigDecimal depthM;

    @Column(name = "total_quantity", precision = 12, scale = 3, nullable = false)
    private BigDecimal totalQuantity;

    @Column(name = "unit_of_measure", length = 16, nullable = false)
    private String unitOfMeasure;

    @Column(name = "claimed_rate", precision = 12, scale = 2, nullable = false)
    private BigDecimal claimedRate;

    @Column(name = "total_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal totalAmount;

    @Column(name = "signed_by_je")
    private Boolean signedByJe = true;

    @Column(name = "checked_by_ae")
    private Boolean checkedByAe = false;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public MbEntry() {
    }

    public MbEntry(UUID id, MeasurementBook measurementBook, String folioPageNumber, LocalDate entryDate,
                   String normalizedItemDescription, BigDecimal numberOfUnits, BigDecimal totalQuantity,
                   String unitOfMeasure, BigDecimal claimedRate, BigDecimal totalAmount) {
        this.id = id;
        this.measurementBook = measurementBook;
        this.folioPageNumber = folioPageNumber;
        this.entryDate = entryDate;
        this.normalizedItemDescription = normalizedItemDescription;
        this.numberOfUnits = numberOfUnits;
        this.totalQuantity = totalQuantity;
        this.unitOfMeasure = unitOfMeasure;
        this.claimedRate = claimedRate;
        this.totalAmount = totalAmount;
        this.signedByJe = true;
        this.checkedByAe = false;
        this.createdAt = OffsetDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.signedByJe == null) {
            this.signedByJe = true;
        }
        if (this.checkedByAe == null) {
            this.checkedByAe = false;
        }
        if (this.createdAt == null) {
            this.createdAt = OffsetDateTime.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public MeasurementBook getMeasurementBook() {
        return measurementBook;
    }

    public void setMeasurementBook(MeasurementBook measurementBook) {
        this.measurementBook = measurementBook;
    }

    public String getFolioPageNumber() {
        return folioPageNumber;
    }

    public void setFolioPageNumber(String folioPageNumber) {
        this.folioPageNumber = folioPageNumber;
    }

    public LocalDate getEntryDate() {
        return entryDate;
    }

    public void setEntryDate(LocalDate entryDate) {
        this.entryDate = entryDate;
    }

    public String getItemCode() {
        return itemCode;
    }

    public void setItemCode(String itemCode) {
        this.itemCode = itemCode;
    }

    public String getNormalizedItemDescription() {
        return normalizedItemDescription;
    }

    public void setNormalizedItemDescription(String normalizedItemDescription) {
        this.normalizedItemDescription = normalizedItemDescription;
    }

    public String getSpecificationGrade() {
        return specificationGrade;
    }

    public void setSpecificationGrade(String specificationGrade) {
        this.specificationGrade = specificationGrade;
    }

    public Integer getSorEditionYear() {
        return sorEditionYear;
    }

    public void setSorEditionYear(Integer sorEditionYear) {
        this.sorEditionYear = sorEditionYear;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public BigDecimal getNumberOfUnits() {
        return numberOfUnits;
    }

    public void setNumberOfUnits(BigDecimal numberOfUnits) {
        this.numberOfUnits = numberOfUnits;
    }

    public BigDecimal getLengthM() {
        return lengthM;
    }

    public void setLengthM(BigDecimal lengthM) {
        this.lengthM = lengthM;
    }

    public BigDecimal getBreadthM() {
        return breadthM;
    }

    public void setBreadthM(BigDecimal breadthM) {
        this.breadthM = breadthM;
    }

    public BigDecimal getDepthM() {
        return depthM;
    }

    public void setDepthM(BigDecimal depthM) {
        this.depthM = depthM;
    }

    public BigDecimal getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(BigDecimal totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public void setUnitOfMeasure(String unitOfMeasure) {
        this.unitOfMeasure = unitOfMeasure;
    }

    public BigDecimal getClaimedRate() {
        return claimedRate;
    }

    public void setClaimedRate(BigDecimal claimedRate) {
        this.claimedRate = claimedRate;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Boolean getSignedByJe() {
        return signedByJe;
    }

    public void setSignedByJe(Boolean signedByJe) {
        this.signedByJe = signedByJe;
    }

    public Boolean getCheckedByAe() {
        return checkedByAe;
    }

    public void setCheckedByAe(Boolean checkedByAe) {
        this.checkedByAe = checkedByAe;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MbEntry mbEntry = (MbEntry) o;
        return id != null && Objects.equals(id, mbEntry.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "MbEntry{" +
                "id=" + id +
                ", folioPageNumber='" + folioPageNumber + '\'' +
                ", entryDate=" + entryDate +
                ", itemCode='" + itemCode + '\'' +
                ", numberOfUnits=" + numberOfUnits +
                ", totalQuantity=" + totalQuantity +
                ", unitOfMeasure='" + unitOfMeasure + '\'' +
                ", claimedRate=" + claimedRate +
                ", totalAmount=" + totalAmount +
                ", signedByJe=" + signedByJe +
                ", checkedByAe=" + checkedByAe +
                '}';
    }
}
