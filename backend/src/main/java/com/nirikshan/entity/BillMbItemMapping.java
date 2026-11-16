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
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an allocation-aware M:N reconciliation link between a Bill line item
 * and a Measurement Book entry. Accommodates partial running-bill allocations and multi-to-multi references.
 * Maps to table: bill_mb_item_mappings
 */
@Entity
@Table(name = "bill_mb_item_mappings")
public class BillMbItemMapping {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_item_id", nullable = false)
    private BillItem billItem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mb_entry_id", nullable = false)
    private MbEntry mbEntry;

    @Column(name = "contributing_quantity", precision = 12, scale = 3, nullable = false)
    private BigDecimal contributingQuantity;

    @Column(name = "contributing_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal contributingAmount;

    @Column(name = "reconciliation_notes", columnDefinition = "TEXT")
    private String reconciliationNotes;

    public BillMbItemMapping() {
    }

    public BillMbItemMapping(UUID id, BillItem billItem, MbEntry mbEntry,
                             BigDecimal contributingQuantity, BigDecimal contributingAmount) {
        this.id = id;
        this.billItem = billItem;
        this.mbEntry = mbEntry;
        this.contributingQuantity = contributingQuantity;
        this.contributingAmount = contributingAmount;
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public BillItem getBillItem() {
        return billItem;
    }

    public void setBillItem(BillItem billItem) {
        this.billItem = billItem;
    }

    public MbEntry getMbEntry() {
        return mbEntry;
    }

    public void setMbEntry(MbEntry mbEntry) {
        this.mbEntry = mbEntry;
    }

    public BigDecimal getContributingQuantity() {
        return contributingQuantity;
    }

    public void setContributingQuantity(BigDecimal contributingQuantity) {
        this.contributingQuantity = contributingQuantity;
    }

    public BigDecimal getContributingAmount() {
        return contributingAmount;
    }

    public void setContributingAmount(BigDecimal contributingAmount) {
        this.contributingAmount = contributingAmount;
    }

    public String getReconciliationNotes() {
        return reconciliationNotes;
    }

    public void setReconciliationNotes(String reconciliationNotes) {
        this.reconciliationNotes = reconciliationNotes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BillMbItemMapping that = (BillMbItemMapping) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "BillMbItemMapping{" +
                "id=" + id +
                ", contributingQuantity=" + contributingQuantity +
                ", contributingAmount=" + contributingAmount +
                '}';
    }
}
