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
 * Entity representing an individual claimed line item within a Milestone/Running Bill.
 * Maps to table: bill_items
 */
@Entity
@Table(name = "bill_items")
public class BillItem {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id", nullable = false)
    private MilestoneBill bill;

    @Column(name = "item_sequence", nullable = false)
    private Integer itemSequence;

    @Column(name = "description", columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(name = "claimed_quantity", precision = 12, scale = 3, nullable = false)
    private BigDecimal claimedQuantity;

    @Column(name = "rate", precision = 12, scale = 2, nullable = false)
    private BigDecimal rate;

    @Column(name = "claimed_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal claimedAmount;

    public BillItem() {
    }

    public BillItem(UUID id, MilestoneBill bill, Integer itemSequence, String description,
                    BigDecimal claimedQuantity, BigDecimal rate, BigDecimal claimedAmount) {
        this.id = id;
        this.bill = bill;
        this.itemSequence = itemSequence;
        this.description = description;
        this.claimedQuantity = claimedQuantity;
        this.rate = rate;
        this.claimedAmount = claimedAmount;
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

    public MilestoneBill getBill() {
        return bill;
    }

    public void setBill(MilestoneBill bill) {
        this.bill = bill;
    }

    public Integer getItemSequence() {
        return itemSequence;
    }

    public void setItemSequence(Integer itemSequence) {
        this.itemSequence = itemSequence;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getClaimedQuantity() {
        return claimedQuantity;
    }

    public void setClaimedQuantity(BigDecimal claimedQuantity) {
        this.claimedQuantity = claimedQuantity;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public void setRate(BigDecimal rate) {
        this.rate = rate;
    }

    public BigDecimal getClaimedAmount() {
        return claimedAmount;
    }

    public void setClaimedAmount(BigDecimal claimedAmount) {
        this.claimedAmount = claimedAmount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BillItem billItem = (BillItem) o;
        return id != null && Objects.equals(id, billItem.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "BillItem{" +
                "id=" + id +
                ", itemSequence=" + itemSequence +
                ", claimedQuantity=" + claimedQuantity +
                ", rate=" + rate +
                ", claimedAmount=" + claimedAmount +
                '}';
    }
}
